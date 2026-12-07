package de.nicgeon.couplesapp.dreams

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.FilledPill
import de.nicgeon.couplesapp.points.IconBadge
import de.nicgeon.couplesapp.points.PointsCard
import de.nicgeon.couplesapp.points.PointsPage
import de.nicgeon.couplesapp.points.SectionTitle
import de.nicgeon.couplesapp.points.TonalIconPill
import de.nicgeon.couplesapp.points.cleanText
import de.nicgeon.couplesapp.points.soft
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun SheetColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) { content() }
}

/** Eine Datumsauswahl: [future] nur ab heute (Termin), sonst nur bis heute (erlebt). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayPicker(initial: LocalDate, today: LocalDate, future: Boolean, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val limit = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = if (future) utcTimeMillis >= limit else utcTimeMillis <= limit
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; onDismiss() }) {
                Text(t(R.string.common_uebernehmen))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(R.string.common_abbrechen)) } }
    ) { DatePicker(state = state) }
}

// ---------------------------------------------------------------------------------------------------------------- Traum ansehen

/** Was das Blatt eines Traums tut. */
internal class DreamSheetActions(
    val onPlan: (LocalDate) -> Unit, val onLived: () -> Unit, val onEdit: () -> Unit, val onDelete: () -> Unit, val onReopen: () -> Unit
)

/** Ein Traum: Horizont, wer ihn angepinnt hat, die drei Stufen (geträumt, geplant, erlebt) und was als Nächstes geht. */
@Composable
internal fun DreamSheetContent(d: Dream, partnerName: String, today: LocalDate, busy: Boolean, error: String, actions: DreamSheetActions) {
    val (icon, tone) = categoryLook(d.category)
    var menu by rememberSaveable { mutableStateOf(false) }
    var pick by rememberSaveable { mutableStateOf(false) }
    SheetColumn {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(icon, tone, size = 44)
            Column(Modifier.weight(1f)) {
                Text(
                    t(DreamsLogic.horizonLabel(d.horizon)) + " · " + if (d.mine) t(R.string.dreams_pinned_by_me) else t(R.string.dreams_pinned_by, partnerName),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(d.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = t(R.string.dreams_more_cd)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(t(R.string.dreams_edit)) }, onClick = { menu = false; actions.onEdit() }, modifier = Modifier.heightIn(min = 48.dp))
                    DropdownMenuItem(text = { Text(t(R.string.dreams_delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; actions.onDelete() }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
        Column(Modifier.padding(top = 4.dp)) {
            val planned = d.status == "plan" || d.status == "lived"
            Step(t(R.string.dreams_step_dream), t(R.string.dreams_step_dream_sub), StepState.DONE)
            Step(
                t(R.string.dreams_step_plan),
                if (d.status == "plan") DreamsLogic.planLine(d, today) ?: t(R.string.dreams_step_plan_sub) else t(R.string.dreams_step_plan_sub),
                if (d.status == "plan") StepState.NOW else if (planned) StepState.DONE else StepState.TODO
            )
            Step(t(R.string.dreams_step_lived), if (d.status == "lived") DreamsLogic.stateLine(d, today) else t(R.string.dreams_step_lived_sub), if (d.status == "lived") StepState.DONE else StepState.TODO, last = true)
        }
        if (d.status == "plan") {
            Text(
                t(R.string.dreams_plan_hint), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(soft(CouplesTheme.extras.honey)).padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
        ErrorLine(error)
        if (d.status == "lived") {
            TonalIconPill(t(R.string.dreams_reopen), Icons.Outlined.Undo, Modifier.fillMaxWidth(), enabled = !busy) { actions.onReopen() }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TonalIconPill(if (d.status == "plan") t(R.string.dreams_plan_change) else t(R.string.dreams_plan), Icons.Outlined.Event, Modifier.weight(1f), enabled = !busy) { pick = true }
                FilledPill(t(R.string.dreams_lived_btn), Icons.Outlined.AutoAwesome, Modifier.weight(1f), enabled = !busy) { actions.onLived() }
            }
        }
    }
    if (pick) {
        val initial = DreamsLogic.daysUntil(d.planDate, today)?.takeIf { it >= 0 }?.let { today.plusDays(it.toLong()) } ?: today.plusDays(14)
        DayPicker(initial, today, future = true, onPick = actions.onPlan, onDismiss = { pick = false })
    }
}

internal enum class StepState { DONE, NOW, TODO }

@Composable
internal fun Step(label: String, sub: String, state: StepState, last: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (state) {
                StepState.DONE -> Box(Modifier.size(28.dp).clip(CircleShape).background(e.sage), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                }
                StepState.NOW -> Surface(shape = CircleShape, color = scheme.surface, border = BorderStroke(3.dp, scheme.primary), modifier = Modifier.size(28.dp)) {}
                StepState.TODO -> Surface(shape = CircleShape, color = androidx.compose.ui.graphics.Color.Transparent, border = BorderStroke(2.5.dp, scheme.outlineVariant), modifier = Modifier.size(28.dp)) {}
            }
            if (!last) Box(Modifier.width(2.dp).height(22.dp).background(scheme.outlineVariant))
        }
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 8.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (state == StepState.NOW) FontWeight.ExtraBold else FontWeight.Bold))
            Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Erlebt

/**
 * „Nordlichter gesehen!“: Tag (heute, gestern oder gewählt) und freiwillig ein Foto aus den Erinnerungen ([photos] sind die neuesten Fotos, [photo] zeichnet
 * eines); danach wird der Traum ein Moment in der Zeitleiste.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LivedSheetContent(
    d: Dream, today: LocalDate, photos: List<String>, busy: Boolean, error: String, partnerName: String,
    photo: @Composable (String, Modifier) -> Unit, onSave: (LocalDate, String?) -> Unit
) = LivedContent(d.title, t(R.string.dreams_lived_note, partnerName), today, photos, busy, error, photo, onSave)

/** Tag und freiwillig ein Foto für etwas Erlebtes ([title]): gemeinsam für Träume und Abenteuer; [note] sagt, was danach passiert. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LivedContent(
    title: String, note: String, today: LocalDate, photos: List<String>, busy: Boolean, error: String,
    photo: @Composable (String, Modifier) -> Unit, onSave: (LocalDate, String?) -> Unit, initialDay: LocalDate = today
) {
    var day by rememberSaveable { mutableStateOf(initialDay.toString()) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var pick by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.parse(day)
    SheetColumn {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = CouplesTheme.extras.honey, modifier = Modifier.size(36.dp))
            Text(t(R.string.dreams_lived_title_one, title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.padding(top = 6.dp))
            Text(t(R.string.dreams_lived_when), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip(t(R.string.wishes_day_today).replaceFirstChar { it.uppercase() }, date == today) { day = today.toString() }
            DayChip(t(R.string.wishes_day_yesterday).replaceFirstChar { it.uppercase() }, date == today.minusDays(1)) { day = today.minusDays(1).toString() }
            val other = date != today && date != today.minusDays(1)
            val shown = date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(de.nicgeon.couplesapp.core.i18n.AppLocale.locale()))
            DayChip(if (other) shown else t(R.string.dreams_pick_day), other) { pick = true }
        }
        if (photos.isNotEmpty()) {
            Text(t(R.string.dreams_photo_label), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                photos.take(3).forEachIndexed { i, id ->
                    val on = chosen == id
                    Box(
                        Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(14.dp))
                            .then(if (on) Modifier.background(MaterialTheme.colorScheme.primary).padding(3.dp) else Modifier)
                            .selectable(selected = on, role = Role.RadioButton) { chosen = if (on) null else id }
                            .semantics { contentDescription = t(R.string.dreams_photo_cd, i + 1) }
                    ) { photo(id, Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(12.dp))) }
                }
            }
        }
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ErrorLine(error)
        FilledPill(t(R.string.dreams_lived_save), Icons.Outlined.Check, Modifier.fillMaxWidth(), enabled = !busy) { onSave(date, chosen) }
    }
    if (pick) DayPicker(date, today, future = false, onPick = { day = it.toString() }, onDismiss = { pick = false })
}

@Composable
private fun DayChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Neuer Traum, Traum ändern

/** Ein Traum anlegen ([initial] null) oder ändern: Text, ungefähr wann, welche Art; beim Anlegen Ideen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DreamEditContent(initial: Dream?, titleMax: Int, busy: Boolean, error: String, onSave: (title: String, horizon: String, category: String) -> Unit, onCancel: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var horizon by rememberSaveable { mutableStateOf(initial?.horizon ?: "year") }
    var category by rememberSaveable { mutableStateOf(initial?.category ?: "exp") }
    val clean = cleanText(title, titleMax)
    SheetColumn {
        Text(if (initial == null) t(R.string.dreams_new) else t(R.string.dreams_edit_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(titleMax * 2) }, label = { Text(t(R.string.dreams_field)) }, singleLine = true,
            supportingText = { Text(t(R.string.points_reason_counter, clean.codePointCount(0, clean.length), titleMax)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        Text(t(R.string.dreams_when), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DreamsLogic.HORIZONS.forEach { h -> DayChip(t(DreamsLogic.horizonLabel(h)), horizon == h) { horizon = h } }
        }
        Text(t(R.string.dreams_kind), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DreamsLogic.CATEGORIES.forEach { c ->
                val (icon, tone) = categoryLook(c)
                val on = category == c
                Column(
                    Modifier.width(54.dp).selectable(selected = on, role = Role.RadioButton) { category = c },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        Modifier.size(50.dp).clip(RoundedCornerShape(18.dp)).background(if (on) MaterialTheme.colorScheme.primary else soft(tone)),
                        contentAlignment = Alignment.Center
                    ) { Icon(icon, contentDescription = null, tint = if (on) MaterialTheme.colorScheme.onPrimary else tone) }
                    Text(t(DreamsLogic.categoryLabel(c)), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (initial == null) {
            Text(t(R.string.wishes_ideas), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DreamsLogic.IDEAS.forEach { res ->
                    Surface(
                        shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { title = t(res) }
                    ) { Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Text(t(res), style = MaterialTheme.typography.labelLarge) } }
                }
            }
        }
        ErrorLine(error)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalIconPill(t(R.string.common_abbrechen), Icons.AutoMirrored.Outlined.ArrowBack, Modifier.weight(1f)) { onCancel() }
            FilledPill(if (initial == null) t(R.string.dreams_pin) else t(R.string.wishes_save), Icons.Outlined.PushPin, Modifier.weight(1f), enabled = clean.isNotEmpty() && !busy) {
                onSave(clean, horizon, category)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Ziel anlegen oder ändern

/** Ein eigenes Ziel anlegen ([initial] null) oder ändern, mit dem nächsten kleinen Schritt; ändern bietet Löschen (und bei Geschafftem „wieder offen“). */
@Composable
internal fun GoalEditContent(
    initial: Goal?, titleMax: Int, stepMax: Int, busy: Boolean, error: String,
    onSave: (title: String, step: String) -> Unit, onDelete: () -> Unit, onReopen: () -> Unit, onCancel: () -> Unit
) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var step by rememberSaveable { mutableStateOf(initial?.step.orEmpty()) }
    val clean = cleanText(title, titleMax)
    val cleanStep = cleanText(step, stepMax)
    SheetColumn {
        Text(if (initial == null) t(R.string.goals_new) else t(R.string.goals_edit_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(titleMax * 2) }, label = { Text(t(R.string.goals_field)) }, singleLine = true,
            supportingText = { Text(t(R.string.points_reason_counter, clean.codePointCount(0, clean.length), titleMax)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step, onValueChange = { step = it.take(stepMax * 2) }, label = { Text(t(R.string.goals_step_field)) },
            supportingText = { Text(t(R.string.goals_step_hint)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth()
        )
        ErrorLine(error)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalIconPill(t(R.string.common_abbrechen), Icons.AutoMirrored.Outlined.ArrowBack, Modifier.weight(1f)) { onCancel() }
            FilledPill(t(R.string.wishes_save), Icons.Outlined.Check, Modifier.weight(1f), enabled = clean.isNotEmpty() && !busy) { onSave(clean, cleanStep) }
        }
        if (initial != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (initial.status == "done") TextButton(onClick = onReopen, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.goals_reopen)) }
                TextButton(onClick = onDelete, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.wishes_delete), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Jahresgespräch

/**
 * Das Jahresgespräch am Jahrestag: das Jahr in drei Zahlen, drei Fragen zum Reden (ohne Eingabe, geredet wird ohne Handy), Träume fürs neue Jahr anhaken
 * ([picked] rücken zu „Dieses Jahr“), dann „Wir haben gesprochen“.
 */
@Composable
internal fun YearTalkPage(
    talk: YearTalk, names: String, candidates: List<Dream>, picked: Set<String>, busy: Boolean, error: String,
    onToggle: (String) -> Unit, onNewDream: () -> Unit, onDone: () -> Unit, onBack: () -> Unit
) {
    val e = CouplesTheme.extras
    PointsPage(title = t(R.string.dreams_talk_title), onBack = onBack) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text(t(R.string.dreams_talk_kicker).uppercase(), style = MaterialTheme.typography.labelSmall)
                Text(
                    if (names.isEmpty()) tPlural(R.plurals.dreams_talk_years, talk.years) else tPlural(R.plurals.dreams_talk_years_names, talk.years, names),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.padding(top = 4.dp)
                )
                Text(t(R.string.dreams_talk_lead), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(talk.lived.toString(), tPlural(R.plurals.dreams_talk_stat_lived, talk.lived), e.sage, Modifier.weight(1f))
            Stat(talk.days.toString(), tPlural(R.plurals.dreams_talk_stat_days, talk.days), e.honey, Modifier.weight(1f))
            Stat(talk.goalsDone.toString(), tPlural(R.plurals.dreams_talk_stat_goals, talk.goalsDone), e.rose, Modifier.weight(1f))
        }
        SectionTitle(t(R.string.dreams_talk_questions))
        PointsCard(padding = 14) {
            listOf(R.string.dreams_talk_q1, R.string.dreams_talk_q2, R.string.dreams_talk_q3).forEachIndexed { i, res ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(t(res), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                }
            }
        }
        SectionTitle(t(R.string.dreams_talk_pin))
        PointsCard(padding = 14) {
            Text(t(R.string.dreams_talk_pin_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            candidates.forEach { d ->
                val on = d.id in picked
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected = on, role = Role.Checkbox) { onToggle(d.id) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(if (on) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                        else Surface(shape = RoundedCornerShape(8.dp), color = androidx.compose.ui.graphics.Color.Transparent, border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.size(24.dp)) {}
                    }
                    Text(d.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                    Text(t(DreamsLogic.horizonLabel(d.horizon)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, enabled = !busy) { onNewDream() },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(t(R.string.dreams_add), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            }
        }
        ErrorLine(error)
        if (talk.done) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                Icon(Icons.Outlined.Forum, contentDescription = null, tint = e.sage)
                Text(t(R.string.dreams_talk_done), style = MaterialTheme.typography.bodyMedium)
            }
        } else FilledPill(t(R.string.dreams_talk_done_btn), Icons.Outlined.Favorite, Modifier.fillMaxWidth(), enabled = !busy) { onDone() }
    }
}

@Composable
private fun Stat(value: String, label: String, tone: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(soft(tone)).padding(vertical = 12.dp, horizontal = 6.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = tone)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
