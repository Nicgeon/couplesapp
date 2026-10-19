package de.nicgeon.couplesapp.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.pairing.NICKNAME_MAX
import de.nicgeon.couplesapp.pairing.cleanNickname

/** Die Zeile in Konto > Paar: zeigt den Spitznamen (oder dass es keinen gibt) und öffnet das Blatt. Nur die vergebende Person sieht ihn. */
@Composable
internal fun NicknameRow(partnerName: String, nickname: String?, onClick: () -> Unit) {
    val shown = nickname?.takeIf { it.isNotBlank() }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).semantics(mergeDescendants = true) {
            contentDescription = t(R.string.nick_row_cd, partnerName, shown ?: t(R.string.nick_row_none))
        }.clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(t(R.string.nick_row_label, partnerName), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    shown ?: t(R.string.nick_row_none),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (shown != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Hinweis unter der Zeile: wer den Namen sieht. */
@Composable
internal fun NicknameHint(partnerName: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Text(t(R.string.nick_row_hint, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Das Blatt „Spitzname für …“. [onSave] bekommt den bereinigten Namen, null entfernt ihn. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NicknameSheet(partnerName: String, current: String?, busy: Boolean, error: String, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        NicknameSheetContent(partnerName, current, busy, error, onSave, onDismiss)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NicknameSheetContent(partnerName: String, current: String?, busy: Boolean, error: String, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current.orEmpty()) }
    val cleaned = cleanNickname(text)
    val suggestions = listOf(R.string.nick_s1, R.string.nick_s2, R.string.nick_s3, R.string.nick_s4, R.string.nick_s5).map { t(it) }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(t(R.string.nick_sheet_title, partnerName), style = MaterialTheme.typography.titleLarge)
        Text(t(R.string.nick_sheet_intro, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(NICKNAME_MAX * 2) },
            label = { Text(t(R.string.nick_field)) },
            placeholder = { Text(t(R.string.nick_placeholder)) },
            singleLine = true,
            supportingText = { Text(t(R.string.nick_counter, cleaned.codePointCount(0, cleaned.length), NICKNAME_MAX)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (!busy) onSave(cleaned.ifEmpty { null }) }),
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { s ->
                val selected = cleaned == s
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { text = s }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp)) {
                        Text(s, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface))
                    append(t(R.string.nick_privacy_lead, partnerName))
                    pop()
                    append(" ")
                    append(t(R.string.nick_privacy_rest))
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        PillButton(t(R.string.nick_save), enabled = !busy && cleaned != current.orEmpty().trim()) { onSave(cleaned.ifEmpty { null }) }
        if (!current.isNullOrBlank()) {
            TextButton(onClick = { onSave(null) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(t(R.string.nick_remove), color = MaterialTheme.colorScheme.error)
            }
        } else {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) }
        }
    }
}
