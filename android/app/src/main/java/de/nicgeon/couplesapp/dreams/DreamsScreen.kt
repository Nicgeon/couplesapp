package de.nicgeon.couplesapp.dreams

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import de.nicgeon.couplesapp.memories.AuthImage
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val NEW = "new"

/**
 * Die Pinnwand (Roadmap Punkt 21): lädt Träume und Ziele beim Öffnen und bei jeder Pinnwand-Meldung neu (auch der stillen), hält Reiter und Blätter und
 * zeigt auf Wunsch das Jahresgespräch. Die Seiten selbst sind rein (`PinboardPage`, `YearTalkPage`, die Blätter in `DreamsSheets.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DreamsScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val partnerStatus by remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myName = viewModel.displayName?.trim().orEmpty()
    val myInitial = (myName.ifEmpty { viewModel.email.orEmpty() }).firstOrNull()?.uppercase() ?: "?"
    val partnerInitial = partnerName.firstOrNull()?.uppercase() ?: "?"

    var tab by rememberSaveable { mutableIntStateOf(PIN_TAB_DREAMS) }
    var dreams by remember { mutableStateOf<DreamsOverview?>(null) }
    var goals by remember { mutableStateOf<GoalsOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showTalk by rememberSaveable { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    // Offene Blätter: Kennung des Traums oder Ziels, NEW für ein neues
    var openDream by rememberSaveable { mutableStateOf<String?>(null) }
    var livedFor by rememberSaveable { mutableStateOf<String?>(null) }
    var editDream by rememberSaveable { mutableStateOf<String?>(null) }
    var editGoal by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var photos by remember { mutableStateOf<List<String>>(emptyList()) }
    val today = LocalDate.now()

    fun accept(o: DreamsOverview) { dreams = o; viewModel.yearTalk = o.yearTalk }
    suspend fun reload() {
        api.dreams(token).onSuccess { accept(it); loadError = "" }.onFailure { loadError = it.userMessage() }
        api.goals(token).onSuccess { goals = it }
    }
    LaunchedEffect(token) {
        if (viewModel.consumeYearTalkRequest()) showTalk = true
        reload()
    }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.DREAMS) reload() } }
    LaunchedEffect(livedFor) {
        if (livedFor != null && photos.isEmpty()) api.photos(token, limit = 12).onSuccess { r -> photos = r.items.map { it.id } }
    }

    /** Eine Anfrage: bei Erfolg das Ergebnis übernehmen und [onOk], sonst die Meldung des Servers zeigen. */
    fun <T> act(call: suspend () -> Result<T>, apply: (T) -> Unit, onOk: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { apply(it); onOk() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }
    val dreamAct: (suspend () -> Result<DreamsOverview>, () -> Unit) -> Unit = { call, ok -> act(call, ::accept, ok) }
    val goalAct: (suspend () -> Result<GoalsOverview>, () -> Unit) -> Unit = { call, ok -> act(call, { goals = it }, ok) }
    val photo: @Composable (String, Modifier) -> Unit = { id, m -> AuthImage(api, token, id, thumb = true, modifier = m) }

    BackHandler(enabled = showTalk) { showTalk = false }

    val d = dreams
    val g = goals
    if (d == null || g == null) {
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

    if (showTalk) {
        val names = if (myName.isEmpty()) "" else t(R.string.points_names, myName, partnerName)
        YearTalkPage(
            d.yearTalk, names, DreamsLogic.talkCandidates(d.dreams), picked, busy, error,
            onToggle = { id -> picked = if (id in picked) picked - id else picked + id },
            onNewDream = { error = ""; editDream = NEW },
            onDone = {
                act({
                    // Angehakte Träume rücken zu „Dieses Jahr“, danach gilt das Gespräch als geführt
                    picked.forEach { id -> api.editDream(token, id, DreamRequest(horizon = "year")) }
                    api.yearTalkDone(token)
                }, ::accept, onOk = { picked = emptySet() })
            },
            onBack = { showTalk = false }
        )
    } else {
        PinboardPage(
            tab, d, g, partnerName, myInitial, partnerInitial, today, busy, error,
            PinboardActions(
                onBack = onBack, onTab = { tab = it; error = "" }, onNewDream = { error = ""; editDream = NEW }, onOpenDream = { error = ""; openDream = it.id },
                onYearTalk = { showTalk = true }, onNewGoal = { error = ""; editGoal = NEW }, onEditGoal = { error = ""; editGoal = it.id },
                onGoalDone = { goal -> goalAct({ api.goalAction(token, goal.id, "done") }, {}) },
                onCheer = { goal, kind -> goalAct({ api.cheerGoal(token, goal.id, kind) }, {}) }
            ),
            photo
        )
    }

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    d.dreams.firstOrNull { it.id == openDream }?.let { dream ->
        ModalBottomSheet(onDismissRequest = { openDream = null }, sheetState = sheet) {
            DreamSheetContent(
                dream, partnerName, today, busy, error,
                DreamSheetActions(
                    onPlan = { date -> dreamAct({ api.planDream(token, dream.id, date.toString()) }, {}) },
                    onLived = { error = ""; openDream = null; livedFor = dream.id },
                    onEdit = { error = ""; openDream = null; editDream = dream.id },
                    onDelete = { openDream = null; confirmDelete = dream.id },
                    onReopen = { dreamAct({ api.reopenDream(token, dream.id) }, { openDream = null }) }
                )
            )
        }
    }
    d.dreams.firstOrNull { it.id == livedFor }?.let { dream ->
        ModalBottomSheet(onDismissRequest = { livedFor = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            LivedSheetContent(dream, today, photos, busy, error, partnerName, photo) { date, photoId ->
                dreamAct({ api.livedDream(token, dream.id, date.toString(), photoId) }, { livedFor = null })
            }
        }
    }
    editDream?.let { id ->
        val initial = d.dreams.firstOrNull { it.id == id }
        ModalBottomSheet(onDismissRequest = { editDream = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            DreamEditContent(initial, d.titleMax, busy, error, onSave = { title, horizon, category ->
                val body = DreamRequest(title, category, horizon)
                dreamAct({ if (initial == null) api.addDream(token, body) else api.editDream(token, initial.id, body) }, { editDream = null })
            }, onCancel = { editDream = null })
        }
    }
    editGoal?.let { id ->
        val initial = (g.mine + g.done).firstOrNull { it.id == id && it.mine }
        ModalBottomSheet(onDismissRequest = { editGoal = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            GoalEditContent(
                initial, g.titleMax, g.stepMax, busy, error,
                onSave = { title, step -> goalAct({ if (initial == null) api.addGoal(token, GoalRequest(title, step)) else api.editGoal(token, initial.id, GoalRequest(title, step)) }, { editGoal = null }) },
                onDelete = { initial?.let { goal -> goalAct({ api.deleteGoal(token, goal.id) }, { editGoal = null }) } },
                onReopen = { initial?.let { goal -> goalAct({ api.goalAction(token, goal.id, "reopen") }, { editGoal = null }) } },
                onCancel = { editGoal = null }
            )
        }
    }
    confirmDelete?.let { id ->
        val dream = d.dreams.firstOrNull { it.id == id }
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(t(R.string.dreams_delete_title)) },
            text = { Text(t(R.string.dreams_delete_text, dream?.title.orEmpty(), partnerName)) },
            confirmButton = { TextButton(onClick = { dreamAct({ api.deleteDream(token, id) }, { confirmDelete = null }) }) { Text(t(R.string.dreams_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}
