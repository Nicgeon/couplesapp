package de.nicgeon.couplesapp.quarrel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.goodnews.GoodNewsLogic
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * „Wenn’s knirscht“ (Roadmap Punkt 26): lädt beim Öffnen und bei jeder Meldung dazu (auch der stillen), zeigt die Übersicht, meine laufende Auszeit
 * als „Durchatmen“, einen Satz an mich zum Antworten und „Sanft anfangen“ (das bleibt auf dem Gerät). Die Erinnerung am Ende einer Auszeit stellt
 * [QuarrelReminder] nach dem Stand des Servers. Die Seiten selbst sind rein (`QuarrelPages.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuarrelScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val partnerStatus by remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myName = viewModel.displayName?.trim().orEmpty().ifEmpty { viewModel.email.orEmpty().substringBefore('@') }.ifEmpty { "?" }

    var overview by remember { mutableStateOf<QuarrelOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Instant.now()) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var gentle by rememberSaveable { mutableStateOf(false) }
    var pauseSheet by rememberSaveable { mutableStateOf(false) }
    var reconcileSheet by rememberSaveable { mutableStateOf(false) }
    var minutes by rememberSaveable { mutableStateOf(20) }
    var text by rememberSaveable { mutableStateOf("") }
    // „Sanft anfangen“ hält nur, was gerade auf der Seite steht; nichts davon verlässt das Gerät
    var feeling by rememberSaveable { mutableStateOf<Int?>(null) }
    var because by rememberSaveable { mutableStateOf("") }
    var wish by rememberSaveable { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }

    fun accept(o: QuarrelOverview) {
        overview = o; now = Instant.now()
        viewModel.quarrelWaiting = o.waiting
        QuarrelReminder.sync(context, o)
    }
    suspend fun reload() {
        api.quarrel(token).onSuccess { accept(it); loadError = "" }.onFailure { if (overview == null) loadError = it.userMessage() }
    }
    fun act(call: suspend () -> Result<QuarrelOverview>, done: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { accept(it); done() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }
    fun open(note: ReconcileNote) {
        openId = note.id; error = ""
        if (!note.mine && !note.read) scope.launch { api.readReconcile(token, note.id).onSuccess { accept(it) } }
    }

    LaunchedEffect(token) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.QUARREL) reload() } }
    val o = overview
    val myRunning = QuarrelLogic.running(o?.myPause, now)
    val partnerRunning = QuarrelLogic.running(o?.partnerPause, now)
    // Die Minuten laufen ohne Bewegung weiter (alle 10 Sekunden ein neuer Stand); ist eine Auszeit vorbei, holt die Seite den Stand neu
    LaunchedEffect(myRunning, partnerRunning) {
        if (!myRunning && !partnerRunning) return@LaunchedEffect
        while (true) {
            delay(10_000)
            now = Instant.now()
            if (!QuarrelLogic.running(overview?.myPause, now) && !QuarrelLogic.running(overview?.partnerPause, now)) { reload(); break }
        }
    }
    LaunchedEffect(copied) { if (copied) { delay(2500); copied = false } }
    BackHandler(openId != null || gentle) { if (openId != null) openId = null else gentle = false }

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

    val note = o.notes.firstOrNull { it.id == openId && !it.mine }
    when {
        note != null -> HandPage(
            note, partnerName, partnerName, busy, error, onBack = { openId = null },
            onReply = { key -> act({ api.replyReconcile(token, note.id, key) }) }
        )
        gentle -> GentlePage(
            partnerName, feeling, because, wish, copied,
            onBack = { gentle = false }, onFeeling = { feeling = it }, onBecause = { because = it }, onWish = { wish = it },
            onCopy = { s -> if (s.isNotEmpty()) { clipboard.setText(AnnotatedString(s)); copied = true } },
            onDone = { feeling = null; because = ""; wish = ""; gentle = false }
        )
        myRunning -> BreathePage(
            partnerName, QuarrelLogic.minutesLeft(o.myPause, now), 1f - QuarrelLogic.elapsed(o.myPause, now), busy, error, onBack = onBack,
            onEnd = { act({ api.endQuarrelPause(token) }) { QuarrelReminder.cancel(context, true) } }
        )
        else -> QuarrelMainPage(
            o, partnerName, QuarrelLogic.minutesLeft(o.partnerPause, now), partnerRunning,
            whenOf = { GoodNewsLogic.whenLabel(it.createdAt, now) }, error = error, onBack = onBack,
            onPause = { error = ""; pauseSheet = true },
            onReconcile = { error = ""; reconcileSheet = true },
            onGentle = { gentle = true },
            onOpenNote = { open(it) }
        )
    }

    if (pauseSheet) ModalBottomSheet(onDismissRequest = { pauseSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            PauseSheetContent(
                partnerName, myName, myName.take(1), o.minutes, minutes, busy, error, onSelect = { minutes = it },
                onStart = { act({ api.startQuarrelPause(token, minutes) }) { pauseSheet = false } }
            )
        }
    }
    if (reconcileSheet) ModalBottomSheet(onDismissRequest = { reconcileSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()) {
            ReconcileSheetContent(
                partnerName, text, o.textMax, busy, error, onText = { text = it },
                onSend = { act({ api.sendReconcile(token, QuarrelLogic.clean(text)) }) { text = ""; reconcileSheet = false } }
            )
        }
    }
}
