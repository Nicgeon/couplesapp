package de.nicgeon.couplesapp.adventure

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.dreams.DayPicker
import de.nicgeon.couplesapp.dreams.DreamsLogic
import de.nicgeon.couplesapp.dreams.LivedContent
import de.nicgeon.couplesapp.memories.AuthImage
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val NEW = "new"

/**
 * Die Abenteuer-Karten (Roadmap Punkt 23): lädt die Seite beim Öffnen und bei jeder Abenteuer-Meldung neu (auch der stillen), schickt die Schritte
 * (merken, vorschlagen, annehmen, doch nicht, Termin, erlebt) und hält Blätter und den Pass. Die Seiten selbst sind rein (`AdventurePages.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdventureScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val partnerStatus by remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)

    var overview by remember { mutableStateOf<AdventuresOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showPass by rememberSaveable { mutableStateOf(false) }
    // Offene Blätter: Kennung der Karte bzw. des Abenteuers, NEW für eine neue eigene Karte
    var openCard by rememberSaveable { mutableStateOf<String?>(null) }
    var openAdventure by rememberSaveable { mutableStateOf<String?>(null) }
    var livedFor by rememberSaveable { mutableStateOf<String?>(null) }
    var planFor by rememberSaveable { mutableStateOf<String?>(null) }
    var ownFor by rememberSaveable { mutableStateOf<String?>(null) }
    var photos by remember { mutableStateOf<List<String>>(emptyList()) }
    val today = LocalDate.now()

    fun accept(o: AdventuresOverview) { overview = o; viewModel.adventureWaiting = AdventureLogic.waitingForMe(o).size }
    suspend fun reload() {
        api.adventures(token).onSuccess { accept(it); loadError = "" }.onFailure { if (overview == null) loadError = it.userMessage() }
    }
    LaunchedEffect(token) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.ADVENTURE) reload() } }
    LaunchedEffect(livedFor) {
        if (livedFor != null && photos.isEmpty()) api.photos(token, limit = 12).onSuccess { r -> photos = r.items.map { it.id } }
    }

    /** Eine Anfrage: bei Erfolg die neue Übersicht übernehmen und [onOk], sonst die Meldung des Servers zeigen. */
    fun act(call: suspend () -> Result<AdventuresOverview>, onOk: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { accept(it); onOk() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }
    val photo: @Composable (String, Modifier) -> Unit = { id, m -> AuthImage(api, token, id, thumb = true, modifier = m) }

    BackHandler(enabled = showPass) { showPass = false }

    val o = overview
    if (o == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (loadError.isEmpty()) Text(t(R.string.points_loading), style = MaterialTheme.typography.bodyLarge)
            else {
                Text(t(R.string.points_error, loadError), style = MaterialTheme.typography.bodyMedium)
                PillButton(t(R.string.points_retry), modifier = Modifier.padding(top = 12.dp)) { scope.launch { reload() } }
            }
            PillButton(t(R.string.common_zurueck), tonal = true, modifier = Modifier.padding(top = 12.dp)) { onBack() }
        }
        return
    }

    // Karte des Zeitraums: läuft sie schon als Abenteuer, gelten die Schritte für dieses, sonst entsteht ein neues
    fun propose(card: HandCard) = act({
        val id = card.adventureId
        if (id != null && card.status == "saved") api.adventureAction(token, id, "propose") else api.addAdventure(token, AdventureRequest(card = card.key, propose = true))
    }, { openCard = null })
    fun save(card: HandCard) = act({
        val id = card.adventureId
        if (id != null && card.status == "saved") api.adventureAction(token, id, "drop") else api.addAdventure(token, AdventureRequest(card = card.key))
    })

    if (showPass) {
        PassPage(o, partnerName, today, photo, onOpen = { error = ""; openAdventure = it.id }, onBack = { showPass = false })
    } else {
        AdventurePage(
            o, partnerName, today, busy, error,
            AdventureActions(
                onBack = onBack, onOpenCard = { error = ""; openCard = it.key }, onPropose = ::propose, onSave = ::save,
                onOpen = { error = ""; openAdventure = it.id },
                onAccept = { a -> act({ api.adventureAction(token, a.id, "accept") }) },
                onDecline = { a -> act({ api.adventureAction(token, a.id, "drop") }) },
                onPass = { showPass = true }, onOwn = { error = ""; ownFor = NEW }
            )
        )
    }

    o.hand.firstOrNull { it.key == openCard }?.let { card ->
        ModalBottomSheet(onDismissRequest = { openCard = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            CardSheetContent(card, partnerName, busy, error, onPropose = { propose(card) }, onSave = { save(card) })
        }
    }
    (o.active + o.lived).firstOrNull { it.id == openAdventure }?.let { a ->
        ModalBottomSheet(onDismissRequest = { openAdventure = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            AdventureSheetContent(
                a, partnerName, today, o.points, busy, error,
                AdventureSheetActions(
                    onPropose = { act({ api.adventureAction(token, a.id, "propose") }, { openAdventure = null }) },
                    onAccept = { act({ api.adventureAction(token, a.id, "accept") }) },
                    onDrop = { act({ api.adventureAction(token, a.id, "drop") }, { openAdventure = null }) },
                    onPlan = { error = ""; planFor = a.id },
                    onLived = { error = ""; openAdventure = null; livedFor = a.id },
                    onReopen = { act({ api.adventureAction(token, a.id, "reopen") }) },
                    onEdit = { error = ""; openAdventure = null; ownFor = a.id }
                )
            )
        }
    }
    (o.active + o.lived).firstOrNull { it.id == livedFor }?.let { a ->
        ModalBottomSheet(onDismissRequest = { livedFor = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            val initial = a.livedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
            LivedContent(a.title, t(R.string.adventure_lived_note, o.points, partnerName), today, photos, busy, error, photo, onSave = { day, photoId ->
                act({ api.adventureDay(token, a.id, "lived", day.toString(), photoId) }, { livedFor = null })
            }, initialDay = initial)
        }
    }
    (o.active + o.lived).firstOrNull { it.id == planFor }?.let { a ->
        val initial = DreamsLogic.daysUntil(a.planDate, today)?.takeIf { it >= 0 }?.let { today.plusDays(it.toLong()) } ?: today.plusDays(7)
        DayPicker(initial, today, future = true, onPick = { day -> act({ api.adventureDay(token, a.id, "plan", day.toString()) }) }, onDismiss = { planFor = null })
    }
    ownFor?.let { id ->
        val initial = o.active.firstOrNull { it.id == id && it.own }
        ModalBottomSheet(onDismissRequest = { ownFor = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            OwnCardContent(initial, o.titleMax, partnerName, busy, error) { title, category, duration, cost, propose ->
                val body = AdventureRequest(title = title, category = category, duration = duration, cost = cost, propose = propose)
                act({ if (initial == null) api.addAdventure(token, body) else api.editAdventure(token, initial.id, body) }, { ownFor = null })
            }
        }
    }
}
