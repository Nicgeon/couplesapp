package de.nicgeon.couplesapp.offline

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/** Übernimmt einen neuen Stand: im ViewModel ablegen und die Ruhe auf diesem Handy danach richten. */
internal fun AppViewModel.acceptOffline(context: android.content.Context, o: OfflineOverview) {
    offline = o
    OfflineQuiet.sync(context, o)
    viewModelScope.launch { OfflineQuiet.showRunning(context) }
}

/** Dasselbe für Stellen außerhalb des Pakets (Startseite, Verteiler). */
fun acceptOfflineState(viewModel: AppViewModel, context: android.content.Context, o: OfflineOverview) = viewModel.acceptOffline(context, o)

/**
 * Die Seite „Zusammen offline“ (Roadmap Punkt 29): lädt beim Öffnen und bei jeder Meldung dazu (auch der stillen), tickt die Minuten alle zehn
 * Sekunden ohne Bewegung und lädt neu, wenn die Zeit um ist. Die Seiten selbst sind rein (`OfflinePages.kt`).
 */
@Composable
fun OfflineScreen(viewModel: AppViewModel, token: String, partnerName: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Instant.now()) }
    var selected by rememberSaveable { mutableStateOf(60) }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    var seen by remember { mutableStateOf(OfflineQuiet.seenDone(context)) }

    suspend fun reload() {
        api.offline(token).onSuccess { viewModel.acceptOffline(context, it); now = Instant.now(); loadError = "" }
            .onFailure { if (viewModel.offline == null) loadError = it.userMessage() }
    }
    fun act(call: suspend () -> Result<OfflineOverview>, done: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { viewModel.acceptOffline(context, it); now = Instant.now(); done() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }

    LaunchedEffect(token) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.OFFLINE) reload() } }
    val o = viewModel.offline
    val stage = OfflineLogic.stage(o, now)
    // Die Minuten laufen ohne Bewegung weiter; ist die Zeit um, holt die Seite den Stand neu (dann steht „Danach“ da)
    LaunchedEffect(stage, o?.invite?.id) {
        if (stage == OfflineStage.IDLE) return@LaunchedEffect
        while (true) {
            delay(10_000)
            now = Instant.now()
            if (OfflineLogic.stage(viewModel.offline, now) != stage) { reload(); break }
        }
    }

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

    OfflinePage(
        stage, o, partnerName, OfflineLogic.minutesLeft(o.running, now), OfflineLogic.doneToShow(o, seen, now), selected, busy, error,
        onBack = onBack, onSelect = { selected = it },
        onAsk = { act({ api.askOffline(token, selected) }) },
        onWithdraw = { o.invite?.let { inv -> act({ api.endOffline(token, inv.id) }) } },
        onAccept = { o.invite?.let { inv -> act({ api.acceptOffline(token, inv.id) }) } },
        onDecline = { o.invite?.let { inv -> act({ api.declineOffline(token, inv.id) }) } },
        onEnd = { confirmEnd = true },
        onDoneSeen = { o.last?.id?.let { OfflineQuiet.markDoneSeen(context, it); seen = it } }
    )

    // Früher beenden gilt für beide: einmal nachfragen, damit ein versehentlicher Tipp die Zeit nicht beendet
    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text(t(R.string.offline_end_confirm_title)) },
        text = { Text(t(R.string.offline_end_confirm_text, partnerName)) },
        confirmButton = {
            TextButton(onClick = {
                confirmEnd = false
                o.running?.let { run -> act({ api.endOffline(token, run.id) }) { OfflineQuiet.stop(context) } }
            }) { Text(t(R.string.offline_end_confirm_yes)) }
        },
        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text(t(R.string.offline_end_confirm_no)) } }
    )
}

/** Das Blatt an der Kerze, wenn nichts offen ist: Dauer wählen und fragen; danach öffnet sich die Seite. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineStartSheet(viewModel: AppViewModel, token: String, partnerName: String, onDismiss: () -> Unit, onAsked: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(60) }
    LaunchedEffect(token) { api.offline(token).onSuccess { viewModel.acceptOffline(context, it) } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            OfflineStartContent(
                partnerName, viewModel.offline?.minutes ?: listOf(30, 60, 90), selected, busy, error, viewModel.offline?.declined == true,
                onSelect = { selected = it },
                onAsk = {
                    if (!busy) scope.launch {
                        busy = true; error = ""
                        api.askOffline(token, selected).onSuccess { viewModel.acceptOffline(context, it); onAsked() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
                        busy = false
                    }
                }
            )
        }
    }
}

/** Die Frage an mich oben auf der Startseite: „Bin dabei“ beginnt die Zeit, „Nicht jetzt“ lässt die Karte verschwinden. */
@Composable
fun OfflineInviteHost(viewModel: AppViewModel, token: String, invite: OfflineInvite, partnerName: String, onStarted: () -> Unit, modifier: Modifier = Modifier) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember(invite.id) { mutableStateOf(false) }
    var error by remember(invite.id) { mutableStateOf("") }
    fun act(call: suspend () -> Result<OfflineOverview>, done: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { viewModel.acceptOffline(context, it); done() }.onFailure {
                error = t(R.string.points_error, it.userMessage())
                api.offline(token).onSuccess { o -> viewModel.acceptOffline(context, o) }
            }
            busy = false
        }
    }
    OfflineInviteCard(
        partnerName, invite.minutes, busy, error,
        onAccept = { act({ api.acceptOffline(token, invite.id) }, onStarted) },
        onDecline = { act({ api.declineOffline(token, invite.id) }) },
        modifier = modifier
    )
}
