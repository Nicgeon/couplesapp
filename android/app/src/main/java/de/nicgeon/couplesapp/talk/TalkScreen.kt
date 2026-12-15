package de.nicgeon.couplesapp.talk

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.CountdownBody
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.countdown.COUNTDOWN_DEFAULT_REMIND
import de.nicgeon.couplesapp.dreams.DayPicker
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.points.FilledPill
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Höchstlänge eines Countdown-Titels (wie im Backend). */
private const val COUNTDOWN_TITLE_MAX = 60

/**
 * Das Wochengespräch (Roadmap Punkt 22): lädt das Gespräch der Woche [week] (null = das gerade offene), speichert den Entwurf beim Schreiben von selbst
 * (kurz nach der letzten Änderung und beim Verlassen), versiegelt und zeigt je nach Stand Schreiben, Warten, die offenen Briefe oder „noch nicht /
 * nicht mehr offen“. Lädt bei jeder Meldung zum Wochengespräch nach. Die Seiten selbst sind rein (`TalkPages.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TalkScreen(viewModel: AppViewModel, token: String, week: String?, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val partnerStatus by remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myInitial = (viewModel.displayName?.trim().orEmpty().ifEmpty { viewModel.email.orEmpty() }).firstOrNull()?.uppercase().orEmpty()

    var talk by remember { mutableStateOf<WeekTalk?>(null) }
    var loadError by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<TalkDraft?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showMine by rememberSaveable { mutableStateOf(false) }
    var dateState by remember { mutableStateOf(TalkDateState()) }
    var chooseDate by remember { mutableStateOf(false) }
    var planFor by remember { mutableStateOf<String?>(null) }

    fun accept(w: WeekTalk) {
        talk = w
        if (draft == null) draft = TalkLogic.draftOf(w.mine)
        // Die Heute-Karte kennt nur das gerade offene Gespräch
        if (week == null || viewModel.weekTalk?.week == w.week) viewModel.weekTalk = w
    }
    suspend fun reload() {
        api.weekTalk(token, week ?: talk?.week).onSuccess { accept(it); loadError = "" }.onFailure { if (talk == null) loadError = it.userMessage() }
    }
    LaunchedEffect(token, week) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.WEEK_TALK) reload() } }

    val current = talk
    val stage = current?.let { TalkLogic.stage(it) }
    val writing = current != null && (stage == TalkStage.WRITE || (stage == TalkStage.WAITING && editing))

    // Entwurf von selbst speichern: kurz nach der letzten Änderung (ein versiegelter Brief bleibt dabei versiegelt)
    LaunchedEffect(draft, writing) {
        val d = draft ?: return@LaunchedEffect
        val w = talk ?: return@LaunchedEffect
        if (!writing || !TalkLogic.changed(d, w.mine)) return@LaunchedEffect
        if (w.mineSealed && !TalkLogic.canSeal(d)) return@LaunchedEffect
        delay(1500)
        // Während des Versiegelns zählt nur dessen Antwort
        api.saveWeekTalk(token, TalkLogic.request(w.week, d, seal = false)).onSuccess { saved -> if (!busy) { talk = saved; if (week == null) viewModel.weekTalk = saved } }
    }

    // Beim Verlassen den letzten Stand sichern, egal auf welchem Weg (Zurück, Leiste, Meldung): im Scope des ViewModels, damit die Anfrage
    // die Seite überlebt. Während des Versiegelns nicht, dessen Antwort zählt.
    val latest by rememberUpdatedState(LeaveState(draft, talk, writing, busy))
    DisposableEffect(token) {
        onDispose {
            val (d, w, wr, b) = latest
            if (wr && !b && d != null && w != null && TalkLogic.changed(d, w.mine) && (!w.mineSealed || TalkLogic.canSeal(d))) {
                viewModel.viewModelScope.launch { api.saveWeekTalk(token, TalkLogic.request(w.week, d, seal = false)) }
            }
        }
    }
    fun back() { if (editing && stage == TalkStage.WAITING) editing = false else onBack() }
    BackHandler { back() }

    if (current == null || stage == null) {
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

    fun seal() {
        val d = draft ?: return
        if (busy) return
        scope.launch {
            busy = true; error = ""
            api.saveWeekTalk(token, TalkLogic.request(current.week, d, seal = true))
                .onSuccess { accept(it); editing = false }
                .onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }

    /** Das Date auf die Date-Ideen setzen: in die erste Liste der Art „dates“ (fehlt sie, wird sie angelegt); was schon draufsteht, kommt nicht doppelt. */
    fun toIdeas() {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            runCatching {
                val lists = api.sharedLists(token).getOrThrow().lists
                val id = lists.firstOrNull { it.kind == "dates" }?.id ?: api.createList(token, "dates", t(R.string.talk_ideas_list), false).getOrThrow().id
                val existing = api.sharedList(token, id).getOrThrow().items.map { it.text.trim().lowercase() }.toSet()
                TalkLogic.dates(current).filter { it.lowercase() !in existing }.forEach { api.addListItem(token, id, it.take(200)).getOrThrow() }
            }.onSuccess { dateState = dateState.copy(onIdeas = true) }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }

    /** Ein Date als Termin: ein Countdown mit dem Plan als Titel. */
    fun plan(title: String, day: LocalDate) {
        scope.launch {
            busy = true; error = ""
            api.createCountdown(token, CountdownBody(title.take(COUNTDOWN_TITLE_MAX), day.toString(), "heart", false, COUNTDOWN_DEFAULT_REMIND))
                .onSuccess { dateState = dateState.copy(planned = true) }
                .onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }

    when {
        writing -> TalkWritePage(current, draft ?: TalkDraft(), partnerName, busy, error, onDraft = { draft = it }, onSeal = ::seal, onBack = ::back)
        stage == TalkStage.WAITING -> TalkWaitPage(partnerName, onEdit = if (current.open) ({ error = ""; draft = TalkLogic.draftOf(current.mine); editing = true }) else null, onBack = onBack)
        stage == TalkStage.OPEN -> TalkOpenPage(
            current, partnerName, myInitial, showMine, dateState, busy, error,
            onToggleMine = { showMine = !showMine }, onIdeas = ::toIdeas,
            onPlan = {
                val dates = TalkLogic.dates(current)
                if (dates.size > 1) chooseDate = true else planFor = dates.firstOrNull()
            },
            onBack = onBack
        )
        else -> TalkNotOpenPage(soon = stage == TalkStage.SOON, onBack = onBack)
    }

    if (chooseDate) {
        ModalBottomSheet(onDismissRequest = { chooseDate = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            TalkChooseDate(TalkLogic.dates(current)) { picked -> chooseDate = false; planFor = picked }
        }
    }
    planFor?.let { title ->
        val today = LocalDate.now()
        DayPicker(today.plusDays(6), today, future = true, onPick = { plan(title, it) }, onDismiss = { planFor = null })
    }
}

/** Welches der beiden Dates einen Termin bekommt. */
@Composable
internal fun TalkChooseDate(dates: List<String>, onPick: (String) -> Unit) {
    var chosen by remember { mutableStateOf(dates.firstOrNull()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(t(R.string.talk_plan_which), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        dates.forEach { d ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected = chosen == d, role = Role.RadioButton) { chosen = d },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = chosen == d, onClick = null)
                Text(d, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
            }
        }
        FilledPill(t(R.string.talk_plan), Icons.Outlined.Event, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = chosen != null) { chosen?.let(onPick) }
    }
}

/** Was das Sichern beim Verlassen braucht (der Stand im Moment des Verlassens). */
private data class LeaveState(val draft: TalkDraft?, val talk: WeekTalk?, val writing: Boolean, val busy: Boolean)
