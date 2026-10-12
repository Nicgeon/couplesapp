package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.core.i18n.AppLocale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private const val MAX_TITLE = 60
private const val MAX_DESCRIPTION = 400

private fun String.codePointLength(): Int = codePointCount(0, length)

/**
 * Formular zum Verschenken. Das Ergebnis von [onCreate] schließt bei Erfolg der Aufrufer (Done/Unsure);
 * Fehler zeigt dieser Screen unter dem Knopf, damit die Eingaben erhalten bleiben.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoucherCreateScreen(
    partnerLabel: String,
    onBack: () -> Unit,
    onCreate: suspend (VoucherDraft) -> ActionResult
) {
    val scope = rememberCoroutineScope()

    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var emoji by rememberSaveable { mutableStateOf(VOUCHER_EMOJIS.first()) }
    var themeWire by rememberSaveable { mutableStateOf(VoucherTheme.ULTRA.wire) }
    var validUntil by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val theme = VoucherTheme.fromWire(themeWire)
    val titleOk = title.trim().codePointLength() in 2..MAX_TITLE

    val preview = Voucher(
        id = "preview",
        title = title.trim().ifEmpty { t(R.string.voucher_dein_gutschein) },
        description = description.trim(),
        emoji = emoji,
        theme = theme,
        validUntil = validUntil,
        status = VoucherStatus.OPEN,
        createdAt = 0,
        requestedAt = null,
        redeemedAt = null,
        expired = false,
        isGiver = true,
        isRecipient = false,
        can = VoucherCan(redeem = false, withdraw = false, confirm = false, decline = false, cancel = false)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(
                t(R.string.voucher_gutschein_verschenken),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(48.dp))
        }
        Spacer(Modifier.height(12.dp))

        Text(
            t(R.string.voucher_so_sieht_es, partnerLabel),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        VoucherTicket(voucher = preview.copy(isGiver = false, isRecipient = true), partnerLabel = "dir", busy = false, actionsEnabled = false, onAction = {})
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { if (it.codePointLength() <= MAX_TITLE) title = it },
            label = { Text(t(R.string.voucher_was_verschenkst_du_an, partnerLabel)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            supportingText = { Text(t(R.string.voucher_mindestens_2_zeichen, title.trim().codePointLength(), MAX_TITLE)) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VOUCHER_IDEAS.forEach { (textRes, ideaEmoji) ->
                val text = t(textRes)
                SuggestionChip(
                    onClick = {
                        title = text
                        emoji = ideaEmoji
                    },
                    shape = CircleShape,
                    label = { Text("$ideaEmoji $text") }
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= MAX_DESCRIPTION) description = it },
            label = { Text(t(R.string.common_beschreibung_optional)) },
            placeholder = { Text(t(R.string.voucher_details_bedingungen_kleine_liebeserk)) },
            minLines = 2,
            maxLines = 5,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))

        Text(t(R.string.voucher_emoji), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VOUCHER_EMOJIS.forEach { option ->
                val selected = option == emoji
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .border(
                            width = if (selected) 2.5.dp else 0.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = MaterialTheme.shapes.small
                        )
                        .clickable(role = Role.Button) { emoji = option }
                ) { Text(option, fontSize = 22.sp) }
            }
        }
        Spacer(Modifier.height(20.dp))

        Text(t(R.string.voucher_farbe), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        val isDark = CouplesTheme.extras.isDark
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            VoucherTheme.entries.forEach { option ->
                val selected = option == theme
                val look = option.colors(isDark)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(look.soft)
                        .border(
                            width = if (selected) 2.5.dp else 0.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = MaterialTheme.shapes.medium
                        )
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { themeWire = option.wire })
                ) {
                    Text(option.label, style = MaterialTheme.typography.labelLarge, color = look.onSoft, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        Text(t(R.string.voucher_gueltig_bis_optional), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(validUntil?.let { formatLongDay(it) } ?: t(R.string.voucher_datum_festlegen))
            }
            if (validUntil != null) {
                TextButton(onClick = { validUntil = null }) { Text(t(R.string.voucher_entfernen)) }
            }
        }
        Spacer(Modifier.height(24.dp))

        Button(
            enabled = titleOk && !creating,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            onClick = {
                error = null
                creating = true
                scope.launch {
                    val result = onCreate(VoucherDraft(title.trim(), description.trim(), emoji, theme, validUntil))
                    creating = false
                    when (result) {
                        is ActionResult.Failed -> error = result.message
                        is ActionResult.Conflict -> error = result.message
                        else -> Unit // Done/Unsure: der Aufrufer schließt den Screen
                    }
                }
            }
        ) { Text(if (creating) t(R.string.voucher_verschenke) else t(R.string.voucher_verschenken)) }

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDatePicker) {
        // BonBon prüft gegen das UTC-Datum: nie früher als "heute" in UTC UND lokal wählbar machen.
        val minDay = maxOf(LocalDate.now(), LocalDate.now(ZoneOffset.UTC))
        val minMillis = minDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = validUntil
                ?.let { runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull() },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= minMillis
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        validUntil = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text(t(R.string.common_uebernehmen)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(t(R.string.common_abbrechen)) } }
        ) { DatePicker(state = pickerState) }
    }
}

private fun longDateFormat(): DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(AppLocale.locale())

private fun formatLongDay(iso: String): String = runCatching { LocalDate.parse(iso).format(longDateFormat()) }.getOrDefault(iso)
