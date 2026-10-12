package de.nicgeon.couplesapp.pet

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
 * Zustand des Haustiers für die Wohnzimmer-Szene auf dem Start-Tab (nur bei verknüpftem Partner): hält die
 * Live-Verbindung offen, liefert das gecachte Tier (null, solange es noch lädt oder nicht ladbar ist) und
 * zeigt direkt nach dem Pairing einmalig den Onboarding-Dialog für Name und Tierart. Details, Aktionen und
 * Einstellungen leben im [PetDetailScreen] (eigener Tab).
 */
@Composable
fun rememberHomePet(viewModel: AppViewModel, token: String): PetResponse? {
    val petRepository = viewModel.petRepository
    val apiClient = viewModel.apiClient
    val scope = rememberCoroutineScope()

    // Live-Push vom Partner: hier nur den Cache aktualisieren, keine Reaktionspose (die Szene zeigt bewusst
    // nur die Basis-Laune) - basePose() rechnet aber sofort neu, sobald die frischen Werte im Cache landen.
    LaunchedEffect(Unit) {
        connectPetSocketWithBackoff(apiClient, token) { event ->
            scope.launch { petRepository.cachePetUpdate(event.pet) }
        }
    }

    val petFlow = remember(petRepository, token) { petRepository.observePet(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val pet = petResource.data ?: return null

    // Direkt nach dem Pairing einmalig Name/Tierart abfragen - danach nie
    // wieder ungefragt, jederzeit über den Detail-Screen erreichbar.
    if (!viewModel.petOnboardingShown) {
        PetSettingsDialog(
            initialName = pet.name,
            initialSpecies = pet.species,
            title = t(R.string.pet_waehlt_euer_gemeinsames_haustier),
            confirmLabel = t(R.string.pet_los_geht_s),
            dismissLabel = t(R.string.pet_spaeter),
            onDismiss = { viewModel.markPetOnboardingShown() },
            onSave = { name, species ->
                scope.launch {
                    if (species != pet.species) petRepository.updateSpecies(token, species)
                    if (name != pet.name) petRepository.updateName(token, name)
                }
                viewModel.markPetOnboardingShown()
            }
        )
    }
    return pet
}

/** Eigener Tab (Bottom-Navigation bleibt sichtbar) mit Statuswerten, Laune und den drei Pflege-Aktionen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetDetailScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val pairingRepository = viewModel.pairingRepository
    val petRepository = viewModel.petRepository
    val apiClient = viewModel.apiClient
    val scope = rememberCoroutineScope()

    val petFlow = remember(petRepository, token) { petRepository.observePet(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val pet = petResource.data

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
    LaunchedEffect(Unit) {
        connectPetSocketWithBackoff(apiClient, token) { event ->
            scope.launch { petRepository.cachePetUpdate(event.pet) }
        }
    }

    val partnerStatusFlow = remember(pairingRepository, token) { pairingRepository.observePartnerStatus(token) }
    val partnerStatusResource by partnerStatusFlow.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatusResource.data as? de.nicgeon.couplesapp.core.network.PartnerStatus.Found)?.partner
        ?.let { it.displayName ?: it.email }?.substringBefore('@') ?: t(R.string.common_partner)

    // Verlauf neu laden, sobald sich am Tier etwas getan hat
    var history by remember { mutableStateOf<List<PetHistoryItem>>(emptyList()) }
    LaunchedEffect(token, pet?.canFeedAgainAt, pet?.canPlayAgainAt, pet?.canPetAgainAt, pet?.status) {
        petRepository.history(token).onSuccess { history = it }
    }

    var showSettings by remember { mutableStateOf(false) }
    var actionStatusText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck))
            }
            Text(
                t(R.string.common_haustier),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Filled.Settings, contentDescription = t(R.string.pet_haustier_einstellungen))
            }
        }
        Spacer(Modifier.height(8.dp))

        if (pet == null && petResource is Resource.Loading) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(t(R.string.pet_lade_haustier))
            }
        } else if (pet == null) {
            Text(
                t(R.string.pet_haustier_konnte_nicht_geladen_werden),
                modifier = Modifier.padding(8.dp)
            )
        } else {
            val pose = displayPose(pet, now)
            val away = pet.status == "AWAY"
            val busyUntil = pet.busyUntil?.let { runCatching { Instant.parse(it) }.getOrNull() }?.takeIf { it.isAfter(now) }

            PetScene(pet = pet, pose = pose)
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(pet.name, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                    Text(
                        t(R.string.pet_euer_gemeinsames_haustier),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        poseLabel(pose),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            activityText(pet, partnerName, now)?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp))
            }
            statusNotice(pet, now)?.let { notice ->
                Spacer(Modifier.height(12.dp))
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(16.dp))
                }
            }
            Spacer(Modifier.height(16.dp))

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    PetStatBar(label = t(R.string.pet_hunger), value = pet.hunger, color = CouplesTheme.extras.honey)
                    Spacer(Modifier.height(16.dp))
                    PetStatBar(label = t(R.string.pet_verspieltheit), value = pet.happiness, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetActionButton(
                    label = t(R.string.pet_fuettern),
                    remaining = actionBlock(pet.canFeedAgainAt, busyUntil, away, now),
                    primary = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            actionStatusText = ""
                            petRepository.feed(token).onFailure { actionStatusText = it.message ?: "" }
                        }
                    }
                )
                PetActionButton(
                    label = t(R.string.pet_spielen),
                    remaining = actionBlock(pet.canPlayAgainAt, busyUntil, away, now),
                    primary = false,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            actionStatusText = ""
                            petRepository.play(token).onFailure { actionStatusText = it.message ?: "" }
                        }
                    }
                )
                PetActionButton(
                    label = t(R.string.pet_streicheln),
                    remaining = actionBlock(pet.canPetAgainAt, busyUntil, away, now),
                    primary = false,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            actionStatusText = ""
                            petRepository.pat(token).onFailure { actionStatusText = it.message ?: "" }
                        }
                    }
                )
            }

            if (actionStatusText.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(actionStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))

            if (history.isNotEmpty()) {
                Text(t(R.string.pet_history_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        history.take(8).forEach { item ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(historyText(item, partnerName, pet.name), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(12.dp))
                                Text(agoText(item.at, now), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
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
                            if (species != pet.species) petRepository.updateSpecies(token, species)
                            if (name != pet.name) petRepository.updateName(token, name)
                        }
                        showSettings = false
                    }
                )
            }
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
        }
        delay(backoffMillis)
        backoffMillis = (backoffMillis * 2).coerceAtMost(8000L)
    }
}

/** Zimmerecke mit dem Haustier in der Szene der Detail-Seite. */
@Composable
private fun PetScene(pet: PetResponse, pose: PetPose) {
    PetCorner(species = pet.species, description = "${pet.name}, ${poseLabel(pose)}", pose = pose)
}

/**
 * Zimmerecke mit dem Haustier: Wand, Boden und Teppich in den Farben der Wohnzimmer-Szene, das Tier sitzt im
 * Lampenlicht auf dem Teppich. Auch auf der Quiz-Warteseite genutzt.
 */
@Composable
internal fun PetCorner(
    species: String,
    description: String,
    pose: PetPose,
    modifier: Modifier = Modifier,
    height: Dp = 270.dp,
    petSize: Dp = 210.dp
) {
    val extras = CouplesTheme.extras
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(MaterialTheme.shapes.large)
            .background(extras.wall)
    ) {
        val floorHeight = height * 0.37f
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(floorHeight).background(extras.floor))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = floorHeight).fillMaxWidth().height(8.dp).background(extras.baseboard))
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 30.dp, end = 30.dp, bottom = 14.dp)
                .fillMaxWidth()
                .height(floorHeight * 0.76f)
                .clip(CircleShape)
                .background(extras.rug)
        )
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = height * 0.13f)
                .size(petSize + 10.dp)
                .background(Brush.radialGradient(listOf(extras.honey.copy(alpha = if (extras.isDark) 0.28f else 0.25f), Color.Transparent)))
        )
        // Farben stecken in den Vektorgrafiken (drawable / drawable-night), daher kein Tönen
        Image(
            painter = painterResource(poseDrawable(species, pose)),
            contentDescription = description,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .size(petSize)
        )
    }
}

@Composable
private fun PetActionButton(label: String, remaining: String?, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val enabled = remaining == null
        val shape = CircleShape
        val height = Modifier.fillMaxWidth().height(52.dp)
        if (primary) {
            Button(onClick = onClick, enabled = enabled, shape = shape, modifier = height) { Text(label, maxLines = 1) }
        } else {
            FilledTonalButton(onClick = onClick, enabled = enabled, shape = shape, modifier = height) { Text(label, maxLines = 1) }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            remaining ?: t(R.string.pet_ready),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PetStatBar(label: String, value: Int, color: Color) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                "$value / 100",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(value.coerceIn(0, 100) / 100f)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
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
private fun SpeciesCard(species: String, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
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

/** Null, sobald die Abklingzeit vorbei ist - lässt den Button wieder aktiv werden. */
private fun remainingCooldownText(canAgainAt: String?, now: Instant): String? {
    val target = canAgainAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    val remaining = Duration.between(now, target)
    if (remaining.isNegative || remaining.isZero) return null
    val minutes = remaining.toMinutes()
    val seconds = remaining.minusMinutes(minutes).seconds
    return if (minutes > 0) t(R.string.pet_cooldown_min, minutes + 1) else t(R.string.pet_cooldown_sec, seconds)
}


/** Grund, warum eine Aktion gerade nicht geht (Text unter dem Knopf), sonst null. */
private fun actionBlock(canAgainAt: String?, busyUntil: Instant?, away: Boolean, now: Instant): String? = when {
    away -> t(R.string.pet_away_short)
    busyUntil != null -> t(R.string.pet_busy_short)
    else -> remainingCooldownText(canAgainAt, now)
}

/** "Ben füttert gerade …", solange die Aktion läuft. */
private fun activityText(pet: PetResponse, partnerName: String, now: Instant): String? {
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

/** Hinweis, wenn sich länger niemand gekümmert hat oder das Tier weg ist. */
private fun statusNotice(pet: PetResponse, now: Instant): String? = when (pet.status) {
    "HUNGRY" -> t(R.string.pet_notice_hungry, pet.name)
    "SAD" -> t(R.string.pet_notice_sad, pet.name)
    "AWAY" -> t(R.string.pet_notice_away, pet.name)
    else -> null
}

private fun historyText(item: PetHistoryItem, partnerName: String, petName: String): String {
    val mine = item.by == "me"
    return when (item.kind) {
        "pet_feed" -> if (mine) t(R.string.pet_hist_feed_me) else t(R.string.pet_hist_feed_partner, partnerName)
        "pet_play" -> if (mine) t(R.string.pet_hist_play_me) else t(R.string.pet_hist_play_partner, partnerName)
        "pet_pat" -> if (mine) t(R.string.pet_hist_pat_me) else t(R.string.pet_hist_pat_partner, partnerName)
        "pet_away" -> t(R.string.pet_hist_away, petName)
        "pet_returned" -> t(R.string.pet_hist_returned, petName)
        else -> item.kind
    }
}

private fun agoText(at: String, now: Instant): String {
    val time = runCatching { Instant.parse(at) }.getOrNull() ?: return ""
    val minutes = Duration.between(time, now).toMinutes().coerceAtLeast(0)
    return when {
        minutes < 1 -> t(R.string.pet_ago_now)
        minutes < 60 -> t(R.string.pet_ago_minutes, minutes)
        minutes < 60 * 24 -> t(R.string.pet_ago_hours, minutes / 60)
        else -> t(R.string.pet_ago_days, minutes / (60 * 24))
    }
}
