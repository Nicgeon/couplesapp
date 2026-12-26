@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package de.nicgeon.couplesapp.countdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.CountdownBody
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private fun toMillisUtc(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun fromMillisUtc(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun SheetLabel(text: String) {
    Text(
        text.uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
    )
}

/** Anzeige des Datums mit „in 17 Tagen“; antippen öffnet die Datumswahl (nur Anzeige, wenn [onClick] null ist). */
@Composable
private fun DateRow(text: String, hint: String?, onClick: (() -> Unit)?, trailing: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).border(1.5.dp, scheme.outlineVariant, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.titleMedium, fontSize = 16.5.sp)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun SoftChip(text: String) {
    Text(
        text, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

/** Die acht Symbole zur Wahl, in zwei Reihen, damit jede Tippfläche mindestens 48 dp misst. */
@Composable
private fun SymbolPicker(selected: String, onSelect: (String) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        COUNTDOWN_ICONS.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { key ->
                    val spec = symbolOf(key)
                    val tone = symbolColor(spec.tone)
                    val on = key == selected
                    Box(
                        Modifier.size(64.dp).selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(key) })
                            .semantics { contentDescription = t(spec.label) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(tone.copy(alpha = 0.16f))
                                .then(if (on) Modifier.border(2.5.dp, primary, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) { SymbolIcon(key, 26.dp, tone) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchCard(title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).border(1.5.dp, scheme.outlineVariant, shape)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 14.dp, vertical = 10.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(Icons.Outlined.Repeat, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun RemindChip(text: String, selected: Boolean, locked: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val on = t(R.string.countdown_state_on)
    val off = t(R.string.countdown_state_off)
    Surface(
        shape = CircleShape, color = if (selected) scheme.primary else scheme.surface,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        border = BorderStroke(1.5.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp).clip(CircleShape)
            .toggleable(value = selected, enabled = !locked, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { stateDescription = if (locked) t(R.string.countdown_state_always) else if (selected) on else off }
    ) {
        Row(Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            if (locked) { Spacer(Modifier.width(6.dp)); Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
        }
    }
}

@Composable
private fun RemindChips(selected: Set<Int>, onToggle: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        RemindChip(t(R.string.countdown_remind_day0), selected = true, locked = true) {}
        COUNTDOWN_REMIND_OPTIONS.forEach { days ->
            val label = when (days) { 1 -> t(R.string.countdown_remind_d1); 7 -> t(R.string.countdown_remind_d7); else -> t(R.string.countdown_remind_d30) }
            RemindChip(label, selected = days in selected) { onToggle(days) }
        }
    }
}

@Composable
private fun DatePickerSheet(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = toMillisUtc(initial))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { onPick(fromMillisUtc(it)) }; onDismiss() }) { Text(t(R.string.common_uebernehmen)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(R.string.common_abbrechen)) } }
    ) { DatePicker(state = state) }
}

/**
 * Blatt zum Anlegen ([initial] = null) und Bearbeiten eines eigenen Countdowns: Name, Datum, Symbol, jährlich, Erinnerungen.
 * [onSave] und [onDelete] liefern eine Fehlermeldung oder null; bei null schließt der Aufrufer das Blatt.
 */
/** Verweis auf das Abenteuer oder den Traum, zu dem dieser Countdown gehört (sein Termin wird dort gesetzt). */
@Composable
private fun LinkRow(kind: String, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val label = t(if (kind == "dream") R.string.countdown_link_dream else R.string.countdown_link_adventure)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.secondaryContainer)
            .clickable(role = Role.Button, onClick = onOpen).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.onSecondaryContainer, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = scheme.onSecondaryContainer)
    }
}

@Composable
internal fun CountdownEditSheet(
    initial: CountdownView?, today: LocalDate, partnerName: String,
    onDismiss: () -> Unit, onSave: suspend (CountdownBody) -> String?, onDelete: (suspend () -> String?)? = null, onOpenLink: (() -> Unit)? = null
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        CountdownEditForm(initial, today, partnerName, onSave, onDelete, onOpenLink)
    }
}

/** Der Inhalt des Blatts ohne die Hülle, damit er sich im Render-Prüfstand zeigen lässt (Blätter öffnen ein eigenes Fenster). */
@Composable
internal fun CountdownEditForm(
    initial: CountdownView?, today: LocalDate, partnerName: String,
    onSave: suspend (CountdownBody) -> String?, onDelete: (suspend () -> String?)? = null, onOpenLink: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initial?.item?.title.orEmpty()) }
    var date by remember { mutableStateOf(initial?.date) }
    var icon by remember { mutableStateOf(initial?.item?.icon?.takeIf { it in COUNTDOWN_ICONS } ?: "heart") }
    var yearly by remember { mutableStateOf(initial?.item?.yearly ?: false) }
    var remind by remember { mutableStateOf((initial?.item?.remind ?: COUNTDOWN_DEFAULT_REMIND).toSet()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val chosen = date

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            if (initial == null) t(R.string.countdown_new) else t(R.string.countdown_edit),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold
        )
        initial?.item?.linkKind?.let { kind ->
            if (onOpenLink != null) LinkRow(kind, onOpenLink)
        }
        OutlinedTextField(
            title, { title = it.take(COUNTDOWN_MAX_TITLE) }, label = { Text(t(R.string.countdown_name_label)) },
            placeholder = { Text(t(R.string.countdown_name_hint)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )
        DateRow(chosen?.let { longDate(it) } ?: t(R.string.countdown_date_pick), null, onClick = { picking = true }) {
            // Bei jährlichen Terminen zählt das nächste Mal, nicht das (oft längst vergangene) erste Datum
            if (chosen != null) SoftChip(relativeDays(CountdownCalc.daysLeft(CountdownCalc.nextOccurrence(chosen, yearly, today), today)))
        }
        SheetLabel(t(R.string.countdown_symbol))
        SymbolPicker(icon) { icon = it }
        SwitchCard(t(R.string.countdown_yearly_title), t(R.string.countdown_yearly_sub), yearly) { yearly = it }
        SheetLabel(t(R.string.countdown_remind))
        RemindChips(remind) { d -> remind = if (d in remind) remind - d else remind + d }
        Text(t(R.string.countdown_remind_hint, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = {
                val d = chosen ?: return@Button
                busy = true; error = ""
                scope.launch {
                    error = onSave(CountdownBody(title.trim(), d.toString(), icon, yearly, remind.sorted())).orEmpty()
                    busy = false
                }
            },
            enabled = title.isNotBlank() && chosen != null && !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text(t(R.string.countdown_save), fontWeight = FontWeight.Bold) }
        if (onDelete != null) {
            TextButton(onClick = { confirmDelete = true }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(t(R.string.countdown_delete), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (picking) DatePickerSheet(chosen ?: today, onDismiss = { picking = false }) { date = it }
    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false }, title = { Text(t(R.string.countdown_delete_title)) }, text = { Text(t(R.string.countdown_delete_text)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; busy = true; scope.launch { error = onDelete().orEmpty(); busy = false } }) {
                    Text(t(R.string.countdown_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

/**
 * Blatt des Standard-Countdowns „Jahrestag“: Datum und Wiederholung stehen fest (das Datum legt das Paar unter Konto > Paar fest), nur die
 * Erinnerungen lassen sich ändern.
 */
@Composable
internal fun AnniversarySheet(
    view: CountdownView, partnerName: String, decoOn: Boolean,
    onDismiss: () -> Unit, onChangeDate: () -> Unit, onSave: suspend (List<Int>) -> String?
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        AnniversaryForm(view, partnerName, decoOn, onChangeDate, onSave)
    }
}

/** Hinweis im Jahrestag-Blatt: das Zuhause schmückt sich rund um den Jahrestag (oder: die Dekoration ist ausgeschaltet und wo man sie einschaltet). */
@Composable
private fun DecoNote(on: Boolean) {
    val dark = CouplesTheme.extras.isDark
    val bg = if (dark) Color(0xFF3A2F2A) else Color(0xFFFFF3DD)
    val fg = if (dark) Color(0xFFFBE3B8) else Color(0xFF6B4310)
    val accent = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.Celebration, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(t(if (on) R.string.countdown_deco_title else R.string.countdown_deco_off_title), color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(t(if (on) R.string.countdown_deco_text else R.string.countdown_deco_off_text), color = fg, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
internal fun AnniversaryForm(view: CountdownView, partnerName: String, decoOn: Boolean, onChangeDate: () -> Unit, onSave: suspend (List<Int>) -> String?) {
    val scope = rememberCoroutineScope()
    var remind by remember { mutableStateOf(view.item.remind.toSet()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val sub = listOfNotNull(anniversaryNumber(view.years), relativeDays(view.days)).joinToString(" · ")

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SymbolTile("ring", 52.dp)
            Column {
                Text(t(R.string.countdown_anniversary), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(t(R.string.countdown_anniversary_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DateRow(longDate(view.next), sub, onClick = null) {
            TextButton(onClick = onChangeDate, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.countdown_anniv_change), fontWeight = FontWeight.Bold) }
        }
        Text(t(R.string.countdown_anniv_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchCard(t(R.string.countdown_anniv_yearly_title), t(R.string.countdown_anniv_yearly_sub), checked = true, enabled = false) {}
        SheetLabel(t(R.string.countdown_remind))
        RemindChips(remind) { d -> remind = if (d in remind) remind - d else remind + d }
        Text(t(R.string.countdown_remind_hint, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DecoNote(decoOn)
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { busy = true; error = ""; scope.launch { error = onSave(remind.sorted()).orEmpty(); busy = false } },
            enabled = !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text(t(R.string.countdown_save), fontWeight = FontWeight.Bold) }
    }
}
