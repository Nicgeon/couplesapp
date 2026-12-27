package de.nicgeon.couplesapp.daily

import de.nicgeon.couplesapp.pairing.shownName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.DailyHistoryItem
import de.nicgeon.couplesapp.core.network.DailyQuestion
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MAX_LEN = 1000

private fun categoryLabel(category: String): String = when (category) {
    "love" -> t(R.string.daily_cat_love)
    "memories" -> t(R.string.daily_cat_memories)
    "future" -> t(R.string.daily_cat_future)
    "fun" -> t(R.string.daily_cat_fun)
    "deep" -> t(R.string.daily_cat_deep)
    "romance" -> t(R.string.daily_cat_romance)
    "growth" -> t(R.string.daily_cat_growth)
    else -> t(R.string.daily_cat_daily)
}

private fun monthLabel(iso: String): String = monthYear(iso)

private fun dateLabel(iso: String, long: Boolean = true): String = runCatching {
    val d = LocalDate.parse(iso)
    if (long) DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(AppLocale.locale()).format(d)
    else DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(AppLocale.locale()).format(d)
}.getOrDefault(iso)

/** Frage des Tages: heute beantworten, danach die Antwort des Partners sehen; unter „Verlauf“ bleibt alles zur Erinnerung. */
@Composable
fun DailyScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
    val partnerName = partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var question by remember { mutableStateOf<DailyQuestion?>(null) }
    var loadError by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var showOwn by remember { mutableStateOf(false) }

    LaunchedEffect(reload, token) {
        api.dailyQuestion(token).onSuccess { question = it; loadError = "" }.onFailure { loadError = it.userMessage() }
    }
    // Antwort oder Reaktion der anderen Person, während die Seite offen ist: neu laden
    LaunchedEffect(token) {
        de.nicgeon.couplesapp.push.PushBus.events.collect { if (it.type == de.nicgeon.couplesapp.push.PushEventType.PARTNER_DAILY) reload++ }
    }
    var reacting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(t(R.string.daily_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            // Eigene Fragen für den Partner schreiben
            IconButton(onClick = { showOwn = true }) { Icon(Icons.Filled.EditNote, contentDescription = t(R.string.daily_own_open)) }
        }
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)
        ) {
            listOf(t(R.string.daily_tab_today), t(R.string.daily_tab_history)).forEachIndexed { i, label ->
                val on = tab == i
                Box(
                    Modifier.weight(1f).height(48.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .selectable(selected = on, role = Role.Tab, onClick = { tab = i }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.titleSmall, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (tab == 0) {
            TodayTab(question, loadError, partnerName,
                onSend = { text, done ->
                    scope.launch {
                        api.answerDaily(token, text).onSuccess { question = it; done("") }.onFailure { done(it.userMessage()) }
                    }
                },
                reacting = reacting,
                onReact = { tapped ->
                    val q = question ?: return@TodayTab
                    // Gleich zeigen, dann beim Server; ein zweiter Tipp auf dieselbe nimmt sie zurück
                    val next = de.nicgeon.couplesapp.gesture.GestureLogic.toggledReaction(q.myReaction, tapped)
                    question = q.copy(myReaction = next)
                    reacting = true
                    scope.launch {
                        api.reactDaily(token, next).onSuccess { question = it }.onFailure { question = q }
                        reacting = false
                    }
                })
        } else {
            HistoryTab(viewModel, token, partnerName, reload)
        }
    }
    if (showOwn) OwnQuestionsSheet(viewModel, token, partnerName, onDismiss = { showOwn = false })
}

@Composable
internal fun TodayTab(
    question: DailyQuestion?, loadError: String, partnerName: String,
    reacting: Boolean = false, onReact: (String) -> Unit = {},
    onSend: (String, (String) -> Unit) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (question == null) {
            Text(
                loadError.ifEmpty { t(R.string.voucher_lade) },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp)
            )
            return@Column
        }
        QuestionCard(question, partnerName)
        var editing by remember(question.day, question.myAnswer) { mutableStateOf(false) }
        var text by remember(question.day, question.myAnswer, editing) { mutableStateOf(question.myAnswer ?: "") }
        var sending by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }

        if (question.myAnswer == null || editing) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(MAX_LEN) },
                placeholder = { Text(t(R.string.daily_answer_hint)) },
                shape = RoundedCornerShape(24.dp), minLines = 4, maxLines = 10, modifier = Modifier.fillMaxWidth()
            )
            Text("${text.length} / $MAX_LEN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End))
            if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Button(
                onClick = { sending = true; error = ""; onSend(text.trim()) { err -> sending = false; error = err; if (err.isEmpty()) editing = false } },
                enabled = text.isNotBlank() && !sending, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (question.myAnswer == null) t(R.string.daily_send) else t(R.string.common_speichern))
            }
            if (question.myAnswer == null && question.partnerAnswered) {
                Notice(Icons.Filled.Lock, t(R.string.daily_partner_answered_title, partnerName), t(R.string.daily_partner_answered_text))
            }
            if (question.myAnswer == null) question.repeat?.let { RepeatBeforeNotice(it.day) }
            if (editing) TextButton(onClick = { editing = false }, modifier = Modifier.align(Alignment.End)) { Text(t(R.string.common_abbrechen)) }
        } else if (question.repeat != null) {
            // Frage von damals: damals und heute nebeneinander statt der Sprechblasen
            RepeatPairs(question, partnerName, onEdit = { editing = true })
            if (question.partnerAnswer != null) de.nicgeon.couplesapp.gesture.ReactionRow(question.myReaction, partnerName, !reacting, onReact)
            question.partnerReaction?.let { de.nicgeon.couplesapp.gesture.ReactionLine(partnerName, it, MaterialTheme.colorScheme.primary) }
            if (question.partnerAnswer == null) Notice(Icons.Filled.Schedule, t(R.string.daily_waiting_title, partnerName), t(R.string.daily_waiting_text))
        } else {
            question.partnerAnswer?.let {
                Bubble(partnerName, it, mine = false)
                // Reaktionen (Roadmap Punkt 27): ein Tipp sagt, dass die Antwort angekommen ist
                de.nicgeon.couplesapp.gesture.ReactionRow(question.myReaction, partnerName, !reacting, onReact)
            }
            Bubble(t(R.string.common_du), question.myAnswer, mine = true, onEdit = { editing = true }, reaction = question.partnerReaction, partnerName = partnerName)
            if (question.partnerAnswer == null) Notice(Icons.Filled.Schedule, t(R.string.daily_waiting_title, partnerName), t(R.string.daily_waiting_text))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QuestionCard(q: DailyQuestion, partnerName: String) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (q.repeat != null) RepeatChip(t(R.string.daily_repeat_label), onSurface = true)
                else Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Text(ownQuestionLabel(q.own, q.askedBy, partnerName) ?: categoryLabel(q.category), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Text(dateLabel(q.day), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(
                q.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, lineHeight = 31.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            q.repeat?.let { r ->
                val first = dateLabel(r.day, long = false)
                val months = repeatMonths(r.day, q.day)
                Text(
                    if (months != null) tPlural(R.plurals.daily_repeat_ago, months, first) else t(R.string.daily_repeat_asked, first),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun Bubble(who: String, text: String, mine: Boolean, onEdit: (() -> Unit)? = null, reaction: String? = null, partnerName: String = "") {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(who, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Surface(
            shape = if (mine) RoundedCornerShape(24.dp, 24.dp, 6.dp, 24.dp) else RoundedCornerShape(24.dp, 24.dp, 24.dp, 6.dp),
            color = if (mine) scheme.primary else scheme.surface,
            border = if (mine) null else BorderStroke(1.dp, scheme.outlineVariant),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Text(text, style = MaterialTheme.typography.bodyLarge, color = if (mine) scheme.onPrimary else scheme.onSurface)
                if (onEdit != null) {
                    Row(
                        Modifier.padding(top = 10.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onEdit),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onPrimary)
                        Text(t(R.string.daily_edit), style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary)
                    }
                }
                // Was die andere Person auf meine Antwort getippt hat
                if (reaction != null) de.nicgeon.couplesapp.gesture.ReactionLine(partnerName, reaction, if (mine) scheme.onPrimary else scheme.onSurface)
            }
        }
    }
}

@Composable
private fun Notice(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String) {
    val dark = CouplesTheme.extras.isDark
    val bg = if (dark) Color(0xFF3A2F2A) else Color(0xFFFFF3DD)
    val line = if (dark) Color(0xFF6B5338) else Color(0xFFF0D3A0)
    val fg = if (dark) Color(0xFFFBE3B8) else Color(0xFF6B4310)
    val iconBg = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(bg).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color(0xFF3A2410), modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = fg)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun HistoryTab(viewModel: AppViewModel, token: String, partnerName: String, reload: Int) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<DailyHistoryItem>() }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var bump by remember { mutableStateOf(0) }

    LaunchedEffect(token, reload, bump) {
        loading = true
        api.dailyHistory(token).onSuccess { items.clear(); items.addAll(it.items); hasMore = it.hasMore }
        loading = false
    }
    if (items.isEmpty() && !loading) {
        Text(t(R.string.daily_history_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(items, key = { _, it -> it.day }) { index, item ->
            val month = monthLabel(item.day)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (index == 0 || monthLabel(items[index - 1].day) != month) {
                    Text(month, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
                }
                HistoryEntry(
                    item, partnerName, expanded == item.day,
                    onToggle = { expanded = if (expanded == item.day) null else item.day },
                    onAnswer = { text -> api.answerPastDaily(token, item.day, text).fold({ null }, { it.userMessage() }) },
                    onAnswered = { bump++ }
                )
            }
        }
        if (hasMore) item(key = "more") {
            TextButton(
                onClick = { scope.launch { api.dailyHistory(token, before = items.lastOrNull()?.day).onSuccess { items.addAll(it.items); hasMore = it.hasMore } } },
                modifier = Modifier.fillMaxWidth()
            ) { Text(t(R.string.memories_load_more)) }
        }
        item(key = "end") { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
internal fun HistoryEntry(
    item: DailyHistoryItem, partnerName: String, open: Boolean, onToggle: () -> Unit,
    onAnswer: suspend (String) -> String? = { null }, onAnswered: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val hidden = item.myAnswer == null && item.partnerAnswered
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (hidden) (if (CouplesTheme.extras.isDark) Color(0xFF3A2F2A) else Color(0xFFFFF3DD)) else scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onToggle)
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(listOfNotNull(dateLabel(item.day), ownQuestionLabel(item.own, item.askedBy, partnerName)).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false))
                if (item.repeatOf != null) RepeatChip(t(R.string.daily_repeat_chip))
            }
            Text(item.text, style = MaterialTheme.typography.titleMedium)
            item.repeatOf?.let { Text(t(R.string.daily_repeat_first, dateLabel(it, long = false)), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
            if (open || item.myAnswer != null) {
                item.myAnswer?.let { Text(t(R.string.daily_history_you, it), style = MaterialTheme.typography.bodyMedium) }
                item.partnerAnswer?.let { Text(t(R.string.daily_history_partner, partnerName, it), style = MaterialTheme.typography.bodyMedium) }
                // Reaktionen als kurze Zeilen (feste Sätze)
                item.partnerReaction?.let { de.nicgeon.couplesapp.gesture.ReactionLine(partnerName, it, scheme.onSurfaceVariant) }
                item.myReaction?.let { de.nicgeon.couplesapp.gesture.ReactionLine(t(R.string.common_du), it, scheme.onSurfaceVariant, mine = true) }
            }
            if (item.myAnswer == null) {
                if (open) {
                    // Nachträglich antworten: wer an diesem Tag noch nicht geantwortet hat, holt es hier nach
                    PastAnswerInput(partnerName, item.partnerAnswered, onAnswer, onAnswered)
                } else if (hidden) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(t(R.string.daily_history_hidden), style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text(t(R.string.daily_history_unanswered), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PastAnswerInput(partnerName: String, partnerAnswered: Boolean, onAnswer: suspend (String) -> String?, onAnswered: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (partnerAnswered) Text(t(R.string.daily_history_answer_hint, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(1000) }, enabled = !busy,
            placeholder = { Text(t(R.string.daily_answer_hint)) }, modifier = Modifier.fillMaxWidth(), minLines = 2
        )
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { busy = true; error = ""; scope.launch { val e = onAnswer(text.trim()); busy = false; if (e == null) { text = ""; onAnswered() } else error = e } },
            enabled = text.isNotBlank() && !busy
        ) { Text(t(R.string.daily_send)) }
    }
}
