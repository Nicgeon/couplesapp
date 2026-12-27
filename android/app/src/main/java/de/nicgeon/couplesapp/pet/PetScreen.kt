package de.nicgeon.couplesapp.pet

import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.core.i18n.tPlural
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PetEvent
import de.nicgeon.couplesapp.core.network.PetHistoryItem
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/**
 * Die Haustiere für die Startseite (nur bei verknüpftem Partner): hält die Live-Verbindung offen und liefert die gecachten Tiere in der Reihenfolge ihres Einzugs
 * (leer, solange sie noch laden oder nicht ladbar sind). Name und Tierart des ersten wählt man nach dem Verknüpfen in der Einrichtung (siehe onboarding/), weitere
 * ziehen über den Shop ein. Details, Aktionen und Einstellungen leben im [PetDetailScreen] (eigener Tab).
 */
@Composable
fun rememberHomePets(viewModel: AppViewModel, token: String): List<PetResponse> {
    val petRepository = viewModel.petRepository
    val apiClient = viewModel.apiClient
    val scope = rememberCoroutineScope()

    // Live-Push vom Partner: nur den Cache aktualisieren; die Pose rechnet sich neu, sobald die frischen Werte im Cache landen
    LaunchedEffect(token) {
        connectPetSocketWithBackoff(apiClient, token) { event -> scope.launch { petRepository.cachePetUpdate(token, event) } }
    }

    val petFlow = remember(petRepository, token) { petRepository.observePets(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    return petResource.data.orEmpty()
}

/** Eigener Tab (Bottom-Navigation bleibt sichtbar): hält Zustand und Live-Verbindung, den Inhalt zeichnet [PetDetailContent]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetDetailScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val pairingRepository = viewModel.pairingRepository
    val petRepository = viewModel.petRepository
    val apiClient = viewModel.apiClient
    val scope = rememberCoroutineScope()

    val petFlow = remember(petRepository, token) { petRepository.observePets(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val pets = petResource.data.orEmpty()
    // Welches Tier die Seite zeigt: das angetippte, sonst eines, das euch braucht. Einmal gewählt, bleibt es (auch wenn es nach dem Füttern niemanden mehr braucht)
    LaunchedEffect(pets.isEmpty()) { if (pets.isNotEmpty() && pets.none { it.id == viewModel.shownPetId }) viewModel.shownPetId = shownPet(pets, null)?.id }
    val pet = shownPet(pets, viewModel.shownPetId)
    val petId = pet?.id?.takeIf { it.isNotEmpty() }

    // Für live nachtickende Abklingzeit-Anzeigen, ohne dafür extra einen
    // Netzwerk-Refresh anzustoßen - die Werte selbst kommen weiter aus dem Cache.
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = Instant.now()
        }
    }

    // Live-Push vom Partner: Cache aktualisieren. Aktion, Beschäftigt-Sperre und Pose kommen aus dem Zustand
    // des Servers (activity/activityEndsAt), nicht aus lokalen Timern.
    LaunchedEffect(token) {
        connectPetSocketWithBackoff(apiClient, token) { event ->
            scope.launch { petRepository.cachePetUpdate(token, event) }
        }
    }

    val partnerStatusFlow = remember(pairingRepository, token) { pairingRepository.observePartnerStatus(token) }
    val partnerStatusResource by partnerStatusFlow.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatusResource.data as? de.nicgeon.couplesapp.core.network.PartnerStatus.Found)?.partner
        ?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)

    // Verlauf neu laden, sobald sich am Tier etwas getan hat
    var history by remember { mutableStateOf<List<PetHistoryItem>>(emptyList()) }
    LaunchedEffect(petId) { history = emptyList() }
    LaunchedEffect(token, petId, pet?.canFeedAgainAt, pet?.canPlayAgainAt, pet?.canPetAgainAt, pet?.status) {
        petRepository.history(token, petId).onSuccess { history = it }
    }

    val streak = de.nicgeon.couplesapp.streak.rememberStreak(apiClient, token, pet?.status)
    val lureStage = de.nicgeon.couplesapp.streak.plantStage(streak?.current ?: 0)
    var showLureSheet by remember { mutableStateOf(false) }
    var lureBusy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var actionStatusText by remember { mutableStateOf("") }

    // Jede Handlung läuft über den Server; ein Fehler (Wartezeit, beschäftigt, offline) steht unter den Kacheln
    fun act(call: suspend () -> Result<*>) = scope.launch {
        actionStatusText = ""
        call().onFailure { actionStatusText = it.message ?: "" }
    }

    val look = LocalShopLook.current
    androidx.compose.runtime.CompositionLocalProvider(
        LocalShopLook provides (pet?.let { look.forPet(it.first, it.coat, it.outfit) } ?: look)
    ) { PetDetailContent(
        pets = pets, onPick = { viewModel.shownPetId = it; actionStatusText = "" }, coupleLook = look,
        pet = pet, loading = petResource is Resource.Loading, partnerName = partnerName, history = history, now = now,
        lureStage = lureStage, streakDays = streak?.current, lureBusy = lureBusy, actionStatusText = actionStatusText,
        onBack = onBack, onSettings = { showSettings = true },
        onFeed = { act { petRepository.feed(token, petId) } },
        onPlay = { act { petRepository.play(token, petId) } },
        onPat = { act { petRepository.pat(token, petId) } },
        onLure = { showLureSheet = true }
    ) }

    if (pet != null) {
        if (showLureSheet) {
            LureSheet(
                petName = pet.name,
                days = streak?.current ?: 0,
                onDismiss = { showLureSheet = false },
                onConfirm = {
                    showLureSheet = false
                    lureBusy = true
                    scope.launch {
                        actionStatusText = ""
                        petRepository.lure(token, petId).onFailure { actionStatusText = it.message ?: "" }
                        lureBusy = false
                    }
                }
            )
        }

        if (showSettings) {
            PetSettingsDialog(
                initialName = pet.name,
                initialSpecies = pet.species,
                title = t(R.string.pet_haustier_einstellungen),
                confirmLabel = t(R.string.common_speichern),
                dismissLabel = t(R.string.common_abbrechen),
                onDismiss = { showSettings = false },
                onSave = { name, species ->
                    scope.launch {
                        if (species != pet.species) petRepository.updateSpecies(token, species, petId)
                        if (name != pet.name) petRepository.updateName(token, name, petId)
                    }
                    showSettings = false
                }
            )
        }
    }
}

/**
 * Hält wie MoodLiveEffect (mood/MoodScreen.kt) eine Live-WebSocket-Verbindung
 * offen und ruft [onEvent] pro Push auf - mit steigender Pause statt fester
 * Wiederholrate, damit eine dauerhaft schlechte Verbindung nicht ständig neu
 * anklopft. Von rememberHomePet und PetDetailScreen genutzt, damit die Schleife
 * nicht doppelt existiert.
 */
private suspend fun CoroutineScope.connectPetSocketWithBackoff(
    apiClient: ApiClient,
    token: String,
    onEvent: (PetEvent) -> Unit
) {
    var backoffMillis = 1000L
    while (isActive) {
        try {
            apiClient.connectPetSocket(token, onEvent)
            backoffMillis = 1000L // Verbindung stand zwischendurch - beim nächsten Abbruch wieder von vorne
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Verbindung verloren - unten wird mit steigender Pause erneut versucht.
            if (e.message?.contains("401") == true) apiClient.refreshToken(token)
        }
        delay(backoffMillis)
        backoffMillis = (backoffMillis * 2).coerceAtMost(8000L)
    }
}

/** Name + Tierart ändern - sowohl fürs Zahnrad als auch (parametrisiert) fürs einmalige Onboarding nach dem Pairing. */
@Composable
private fun PetSettingsDialog(
    initialName: String,
    initialSpecies: String,
    title: String,
    confirmLabel: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onSave: (name: String, species: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var species by remember { mutableStateOf(initialSpecies) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SpeciesCard("cat", t(R.string.pet_katze), species == "cat", Modifier.weight(1f)) { species = "cat" }
                    SpeciesCard("dog", t(R.string.pet_hund), species == "dog", Modifier.weight(1f)) { species = "dog" }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(t(R.string.pet_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(dismissLabel) }
                    androidx.compose.material3.Button(
                        onClick = { onSave(name, species) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(confirmLabel) }
                }
            }
        }
    }
}

/** Auswahlkarte mit dem gezeichneten Tier statt Emoji; die gewählte Karte bekommt den Akzentrahmen. */
@Composable
internal fun SpeciesCard(species: String, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(vertical = 14.dp)
    ) {
        Image(
            painter = painterResource(poseDrawable(species, PetPose.IDLE)),
            contentDescription = null,
            modifier = Modifier.size(84.dp)
        )
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** "Ben füttert gerade …", solange die Aktion läuft. */
internal fun activityText(pet: PetResponse, partnerName: String, now: Instant): String? {
    val ends = pet.activityEndsAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    if (!ends.isAfter(now) || pet.status == "AWAY") return null
    val mine = pet.activityBy == "me"
    return when (pet.activity) {
        "FEED" -> if (mine) t(R.string.pet_act_feed_me) else t(R.string.pet_act_feed_partner, partnerName)
        "PLAY" -> if (mine) t(R.string.pet_act_play_me) else t(R.string.pet_act_play_partner, partnerName)
        "PAT" -> if (mine) t(R.string.pet_act_pat_me) else t(R.string.pet_act_pat_partner, partnerName)
        else -> null
    }
}

/** Farben der Hinweise je Zustand (Entwurf: Haustier weggelaufen / hungrig / traurig, hell und dunkel). */
internal class PetTone(val bg: Color, val line: Color, val iconBg: Color, val iconFg: Color, val title: Color, val text: Color, val chipBg: Color, val chipText: Color)

@Composable
internal fun petTone(status: String): PetTone? {
    val dark = CouplesTheme.extras.isDark
    return when (status) {
        "HUNGRY" -> if (dark) PetTone(Color(0xFF3A2F2A), Color(0xFF6B5338), Color(0xFFF2B75B), Color(0xFF3A2410), Color(0xFFFBE3B8), Color(0xFFE3CBA4), Color(0xFF5A4528), Color(0xFFFBE3B8))
        else PetTone(Color(0xFFFFF3DD), Color(0xFFF0D3A0), Color(0xFFE9A23B), Color(0xFF3A2410), Color(0xFF6B4310), Color(0xFF7A5826), Color(0xFFFBE3B8), Color(0xFF6B4310))
        "SAD" -> if (dark) PetTone(Color(0xFF2B2552), Color(0xFF4B4290), Color(0xFF8F78E0), Color(0xFF17102E), Color(0xFFE4DBFF), Color(0xFFBDB1E4), Color(0xFF3A3278), Color(0xFFE4DBFF))
        else PetTone(Color(0xFFEFEAFC), Color(0xFFD2C6F2), Color(0xFF7A52D6), Color(0xFFFFFFFF), Color(0xFF3F2886), Color(0xFF5A4B8A), Color(0xFFE0D6F8), Color(0xFF3F2886))
        "AWAY" -> if (dark) PetTone(Color(0xFF3A2440), Color(0xFF6B3F66), Color(0xFFE58AAE), Color(0xFF2E0F20), Color(0xFFFFD9E8), Color(0xFFE0B5C8), Color(0xFF5A2F55), Color(0xFFFFD9E8))
        else PetTone(Color(0xFFFCE8F0), Color(0xFFF0BDD2), Color(0xFFC95585), Color(0xFFFFFFFF), Color(0xFF7A1F47), Color(0xFF8A4560), Color(0xFFF8D3E2), Color(0xFF7A1F47))
        else -> null
    }
}

/** Hinweiskarte: länger niemand da (hungrig, traurig) oder das Tier ist weg. */
@Composable
internal fun NoticeCard(status: String, petName: String, tone: PetTone) {
    val (title, text) = when (status) {
        "HUNGRY" -> t(R.string.pet_notice_hungry_title, petName) to t(R.string.pet_notice_hungry, petName)
        "SAD" -> t(R.string.pet_notice_sad_title, petName) to t(R.string.pet_notice_sad, petName)
        else -> t(R.string.pet_notice_away_title, petName) to t(R.string.pet_notice_away, petName)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(tone.bg)
            .border(1.5.dp, tone.line, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tone.iconBg), contentAlignment = Alignment.Center) {
            Icon(
                when (status) { "HUNGRY" -> Icons.Filled.Restaurant; "SAD" -> Icons.Filled.NightsStay; else -> Icons.AutoMirrored.Filled.DirectionsRun },
                contentDescription = null, tint = tone.iconFg, modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tone.title)
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = tone.text)
        }
    }
}

/** Das Lockmittel: Stöckchen mit der obersten Stufe der Pflanze (Entwurf: Haustier weggelaufen). */
@Composable
internal fun LureCard(stage: Int, currentDays: Int?, busy: Boolean, onLure: () -> Unit) {
    val empty = stage < 1
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    de.nicgeon.couplesapp.streak.StickImage(stage.coerceAtLeast(1), Modifier.size(64.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(t(R.string.pet_lure_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (empty) t(R.string.pet_lure_empty) else t(R.string.pet_lure_line, stageName(stage), currentDays ?: 0, de.nicgeon.couplesapp.streak.plantStageStart(stage) - 1),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(onClick = onLure, enabled = !empty && !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(t(R.string.pet_lure_title))
            }
        }
    }
}

@Composable
private fun stageName(stage: Int): String = when (stage) {
    1 -> t(R.string.pet_piece_1)
    2 -> t(R.string.pet_piece_2)
    3 -> t(R.string.pet_piece_3)
    4 -> t(R.string.pet_piece_4)
    5 -> t(R.string.pet_piece_5)
    else -> t(R.string.pet_piece_6)
}

/** Bestätigung vor dem Locken: Pflanze vorher und nachher, was es kostet (Entwurf: Stöckchen Bestätigung). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LureSheet(petName: String, days: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val stage = de.nicgeon.couplesapp.streak.plantStage(days)
    val after = de.nicgeon.couplesapp.streak.plantStageStart(stage) - 1
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(t(R.string.pet_lure_sheet_title), style = MaterialTheme.typography.headlineSmall)
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    de.nicgeon.couplesapp.streak.PlantImage(days, Modifier.width(88.dp))
                    Text(tPlural(R.plurals.unit_days, days), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.padding(horizontal = 12.dp).size(28.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    de.nicgeon.couplesapp.streak.PlantImage(after, Modifier.width(88.dp))
                    Text(tPlural(R.plurals.unit_days, after), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Text(
                t(R.string.pet_lure_sheet_text, stageName(stage), petName, tPlural(R.plurals.unit_days, after)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.OutlinedButton(onClick = onDismiss, shape = CircleShape, modifier = Modifier.weight(1f).height(52.dp)) { Text(t(R.string.common_abbrechen)) }
                Button(onClick = onConfirm, shape = CircleShape, modifier = Modifier.weight(1.4f).height(52.dp)) { Text(t(R.string.pet_lure_confirm)) }
            }
        }
    }
}

internal fun historyText(item: PetHistoryItem, partnerName: String, petName: String): String {
    val mine = item.by == "me"
    return when (item.kind) {
        "pet_feed" -> if (mine) t(R.string.pet_hist_feed_me, petName) else t(R.string.pet_hist_feed_partner, partnerName, petName)
        "pet_play" -> if (mine) t(R.string.pet_hist_play_me, petName) else t(R.string.pet_hist_play_partner, partnerName, petName)
        "pet_pat" -> if (mine) t(R.string.pet_hist_pat_me, petName) else t(R.string.pet_hist_pat_partner, partnerName, petName)
        "pet_lure" -> if (mine) t(R.string.pet_hist_lure_me, petName) else t(R.string.pet_hist_lure_partner, partnerName, petName)
        "pet_away" -> t(R.string.pet_hist_away, petName)
        "pet_returned" -> t(R.string.pet_hist_returned, petName)
        "pet_grew" -> t(R.string.pet_hist_grew, petName)
        "pet_adopted" -> if (mine) t(R.string.pet_hist_adopted_me, petName) else t(R.string.pet_hist_adopted_partner, partnerName, petName)
        else -> item.kind
    }
}

internal fun agoText(at: String, now: Instant): String {
    val time = runCatching { Instant.parse(at) }.getOrNull() ?: return ""
    val minutes = Duration.between(time, now).toMinutes().coerceAtLeast(0)
    return when {
        minutes < 1 -> t(R.string.pet_ago_now)
        minutes < 60 -> t(R.string.pet_ago_minutes, minutes)
        minutes < 60 * 24 -> t(R.string.pet_ago_hours, minutes / 60)
        else -> t(R.string.pet_ago_days, minutes / (60 * 24))
    }
}
