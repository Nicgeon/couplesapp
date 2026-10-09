package de.nicgeon.couplesapp.voucher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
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
        title = title.trim().ifEmpty { "Dein Gutschein" },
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
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
            Spacer(Modifier.width(4.dp))
            Text("Gutschein verschenken", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))

        VoucherTicket(voucher = preview, partnerLabel = partnerLabel, busy = false, actionsEnabled = false, onAction = {})
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { if (it.codePointLength() <= MAX_TITLE) title = it },
            label = { Text("Was verschenkst du an $partnerLabel?") },
            singleLine = true,
            supportingText = { Text("${title.trim().codePointLength()}/$MAX_TITLE · mindestens 2 Zeichen") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VOUCHER_IDEAS.forEach { (text, ideaEmoji) ->
                SuggestionChip(
                    onClick = {
                        title = text
                        emoji = ideaEmoji
                    },
                    label = { Text("$ideaEmoji $text") }
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= MAX_DESCRIPTION) description = it },
            label = { Text("Beschreibung (optional)") },
            placeholder = { Text("Details, Bedingungen, kleine Liebeserklärung …") },
            minLines = 2,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))

        Text("Emoji", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VOUCHER_EMOJIS.forEach { option ->
                val selected = option == emoji
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape
                        )
                        .border(
                            width = if (selected) 2.dp else 0.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape
                        )
                        .clickable { emoji = option }
                ) { Text(option, fontSize = 22.sp) }
            }
        }
        Spacer(Modifier.height(20.dp))

        Text("Farbe", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            VoucherTheme.entries.forEach { option ->
                val selected = option == theme
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { themeWire = option.wire }) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Brush.linearGradient(listOf(option.base, option.accent)), CircleShape)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(option.label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        Text("Gültig bis (optional)", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(validUntil?.let { formatLongDay(it) } ?: "Datum festlegen")
            }
            if (validUntil != null) {
                TextButton(onClick = { validUntil = null }) { Text("Entfernen") }
            }
        }
        Spacer(Modifier.height(24.dp))

        Button(
            enabled = titleOk && !creating,
            modifier = Modifier.fillMaxWidth(),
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
        ) { Text(if (creating) "Verschenke …" else "Gutschein verschenken") }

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
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Abbrechen") } }
        ) { DatePicker(state = pickerState) }
    }
}

private val longDateFormat: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.GERMAN)

private fun formatLongDay(iso: String): String = runCatching { LocalDate.parse(iso).format(longDateFormat) }.getOrDefault(iso)
