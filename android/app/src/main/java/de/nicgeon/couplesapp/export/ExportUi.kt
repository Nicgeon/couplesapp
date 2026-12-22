package de.nicgeon.couplesapp.export

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.QuestionMark
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import de.nicgeon.couplesapp.core.ui.tonalButtonColors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.MoodOnColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.SettingsCard
import de.nicgeon.couplesapp.account.formatSize
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.ExportException
import de.nicgeon.couplesapp.core.network.ExportSummary
import kotlinx.coroutines.launch

/** Alles, was die Karte zeigt und tut; zustandslos, damit der Render-Prüfstand jeden Zustand zeichnen kann. */
class ExportCardActions(
    val onPhotos: (Boolean) -> Unit = {}, val onWhatsInside: () -> Unit = {}, val onCreate: () -> Unit = {}, val onCreateWithoutPhotos: () -> Unit = {},
    val onCancel: () -> Unit = {}, val onSave: () -> Unit = {}, val onShare: () -> Unit = {}, val onDiscard: () -> Unit = {}
)

@Composable
fun ExportCard(state: ExportState, summary: ExportSummary?, photos: Boolean, online: Boolean, freeBytes: Long, actions: ExportCardActions, modifier: Modifier = Modifier) {
    when (state) {
        is ExportState.Done -> DoneCard(state, actions, modifier)
        is ExportState.Building -> BuildingCard(state, actions, modifier)
        else -> ReadyCard(state, summary, photos, online, freeBytes, actions, modifier)
    }
}

// ---------------------------------------------------------------- Farben (Salbei für „fertig“, Honig für Hinweise wie im Entwurf)
@Composable private fun sage(): Color = CouplesTheme.extras.sage
@Composable private fun onSage(): Color = if (CouplesTheme.extras.isDark) MoodOnColor else Color.White
@Composable private fun sageSoft(): Color = lerp(MaterialTheme.colorScheme.surface, sage(), if (CouplesTheme.extras.isDark) 0.20f else 0.18f)
@Composable private fun honeySoft(): Color = lerp(MaterialTheme.colorScheme.surface, CouplesTheme.extras.honey, if (CouplesTheme.extras.isDark) 0.22f else 0.24f)
@Composable private fun honeyInk(): Color = if (CouplesTheme.extras.isDark) CouplesTheme.extras.honey else lerp(CouplesTheme.extras.honey, MoodOnColor, 0.55f)

// ---------------------------------------------------------------- Bausteine
@Composable
private fun Badge(icon: ImageVector, container: Color, tint: Color, size: Int = 48) {
    Box(Modifier.size(size.dp).background(container, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.5f).dp))
    }
}

@Composable
private fun HeaderRow(icon: ImageVector, container: Color, tint: Color, title: String, subtitle: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
        Badge(icon, container, tint)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun BigButton(label: String, icon: ImageVector?, enabled: Boolean = true, tonal: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val m = modifier.fillMaxWidth().height(52.dp)
    val content: @Composable () -> Unit = {
        if (icon != null) { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.size(9.dp)) }
        Text(label, fontWeight = FontWeight.Bold)
    }
    if (tonal) FilledTonalButton(onClick = onClick, enabled = enabled, shape = CircleShape, colors = tonalButtonColors(), modifier = m) { content() }
    else Button(onClick = onClick, enabled = enabled, shape = CircleShape, modifier = m) { content() }
}

@Composable
private fun Notice(icon: ImageVector, container: Color, tint: Color, title: String, text: String, border: Color? = null) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.5.dp, border ?: MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Badge(icon, container, tint, 42)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

private fun photoSizeText(summary: ExportSummary, withPhotos: Boolean): String =
    if (withPhotos) tPlural(R.plurals.export_photos_size, summary.photos, formatSize(summary.estimateBytes))
    else t(R.string.export_photos_off_size, formatSize(summary.estimateBytesWithoutPhotos))

// ---------------------------------------------------------------- bereit (und die Zustände dazu)
@Composable
private fun ReadyCard(state: ExportState, summary: ExportSummary?, photos: Boolean, online: Boolean, freeBytes: Long, actions: ExportCardActions, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val hasPhotos = (summary?.photos ?: 0) > 0
    val withPhotos = photos && hasPhotos
    val needed = summary?.let { if (withPhotos) it.estimateBytes else it.estimateBytesWithoutPhotos } ?: 0L
    val missing = ExportMath.missingBytes(needed, freeBytes)
    val wait = summary?.retryAfterSec ?: 0L
    SettingsCard(modifier) {
        HeaderRow(Icons.Filled.Download, scheme.primaryContainer, scheme.onPrimaryContainer, t(R.string.export_title), t(R.string.export_sub))
        if (summary != null && hasPhotos) {
            Row(
                Modifier.fillMaxWidth().background(scheme.background, RoundedCornerShape(18.dp)).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.export_photos), style = MaterialTheme.typography.titleSmall)
                    Text(photoSizeText(summary, photos), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Switch(checked = photos, onCheckedChange = actions.onPhotos, modifier = Modifier.semantics { contentDescription = t(R.string.export_photos) })
            }
        } else if (summary != null) {
            Text(t(R.string.export_photos_none), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = actions.onWhatsInside),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(t(R.string.export_whats_inside), color = scheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.primary)
        }
        when {
            state is ExportState.Failed -> Notice(
                Icons.Filled.Warning, scheme.errorContainer, scheme.error, t(R.string.export_err_title), t(R.string.export_err_conn), border = scheme.error
            )
            !online -> Notice(Icons.Filled.Info, scheme.primaryContainer, scheme.onPrimaryContainer, t(R.string.export_offline_title), t(R.string.export_offline_text))
            wait > 0 -> Notice(Icons.Filled.Info, honeySoft(), honeyInk(), t(R.string.export_soon_title), t(R.string.export_soon_text, ExportController.waitText(wait)))
            missing > 0 -> Notice(Icons.Filled.Warning, honeySoft(), honeyInk(), t(R.string.export_space_title), t(R.string.export_space_text, formatSize(missing)))
        }
        val blocked = !online || wait > 0
        when {
            missing > 0 && withPhotos && !blocked -> BigButton(t(R.string.export_create_no_photos), Icons.Filled.Download, onClick = actions.onCreateWithoutPhotos)
            state is ExportState.Failed -> BigButton(t(R.string.export_retry), Icons.Filled.Download, onClick = actions.onCreate)
            else -> BigButton(t(R.string.export_create), Icons.Filled.Download, enabled = !blocked && missing == 0L, onClick = actions.onCreate)
        }
    }
}

// ---------------------------------------------------------------- wird erstellt
@Composable
private fun BuildingCard(state: ExportState.Building, actions: ExportCardActions, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val progress = ExportMath.progress(state.received, state.total)
    SettingsCard(modifier) {
        HeaderRow(Icons.Filled.Download, scheme.primaryContainer, scheme.onPrimaryContainer, t(R.string.export_title), t(R.string.export_sub))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StepRow(done = true, now = false, label = t(R.string.export_step_collected), extra = "")
            StepRow(
                done = false, now = true, label = t(R.string.export_step_download),
                extra = if (state.total > 0) t(R.string.export_loaded_of, formatSize(state.received), formatSize(state.total)) else t(R.string.export_loaded, formatSize(state.received))
            )
            // Ohne Bewegung: eine feste Leiste, kein Hin- und Herlaufen; mit bekannter Größe füllt sie sich
            LinearProgressIndicator(
                progress = { progress ?: 0f },
                modifier = Modifier.fillMaxWidth().padding(start = 36.dp).height(8.dp).semantics {
                    contentDescription = t(R.string.export_cd_progress, ((progress ?: 0f) * 100).toInt())
                    if (progress != null) progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                },
                trackColor = scheme.surfaceVariant, strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            StepRow(done = false, now = false, label = t(R.string.export_step_saved), extra = "")
        }
        Text(t(R.string.export_keep_open), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        OutlinedButton(onClick = actions.onCancel, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(t(R.string.common_abbrechen), fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun StepRow(done: Boolean, now: Boolean, label: String, extra: String) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.heightIn(min = 28.dp)) {
        if (done) Box(Modifier.size(24.dp).background(sage(), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = onSage(), modifier = Modifier.size(15.dp))
        } else Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(2.5.dp, if (now) scheme.primary else scheme.outlineVariant), modifier = Modifier.size(24.dp)) {}
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (now) FontWeight.Bold else FontWeight.Normal, color = if (done || now) scheme.onSurface else scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------- fertig
@Composable
private fun DoneCard(state: ExportState.Done, actions: ExportCardActions, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val created = remember(state.modifiedAt) { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT, AppLocale.locale()).format(java.util.Date(state.modifiedAt)) }
    SettingsCard(modifier, containerColor = sageSoft()) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(Icons.Filled.Check, sage(), onSage())
            Column(Modifier.weight(1f)) {
                Text(t(R.string.export_done_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
                Text(t(R.string.export_done_sub), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        Surface(shape = RoundedCornerShape(18.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant)) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text(state.file.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(t(R.string.export_file_info, formatSize(state.bytes), created), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(t(R.string.export_save), Icons.Filled.Download, modifier = Modifier.weight(1f), onClick = actions.onSave)
            BigButton(t(R.string.export_share), Icons.Filled.Share, tonal = true, modifier = Modifier.weight(1f), onClick = actions.onShare)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(t(R.string.export_privacy), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        TextButton(onClick = actions.onDiscard, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.export_remove), fontWeight = FontWeight.Bold) }
    }
}

// ---------------------------------------------------------------- „Was ist drin?“
private class ContentRow(val icon: ImageVector, val title: Int, val sub: Int)

private val CONTENT_ROWS = listOf(
    ContentRow(Icons.Outlined.Person, R.string.export_c_account, R.string.export_c_account_sub),
    ContentRow(Icons.Outlined.FavoriteBorder, R.string.export_c_moods, R.string.export_c_moods_sub),
    ContentRow(Icons.Outlined.ChatBubbleOutline, R.string.export_c_daily, R.string.export_c_daily_sub),
    ContentRow(Icons.Outlined.QuestionMark, R.string.export_c_quiz, R.string.export_c_quiz_sub),
    ContentRow(Icons.Outlined.ListAlt, R.string.export_c_lists, R.string.export_c_lists_sub),
    ContentRow(Icons.Outlined.CalendarMonth, R.string.export_c_countdowns, R.string.export_c_countdowns_sub),
    ContentRow(Icons.Outlined.Pets, R.string.export_c_pet, R.string.export_c_pet_sub),
    ContentRow(Icons.Outlined.TouchApp, R.string.export_c_activity, R.string.export_c_activity_sub),
    ContentRow(Icons.Outlined.Image, R.string.export_c_photos, R.string.export_c_photos_sub)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportContentsSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { ExportContents() }
}

@Composable
fun ExportContents() {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text(t(R.string.export_contents_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        Text(t(R.string.export_contents_sub), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        CONTENT_ROWS.forEachIndexed { i, row ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(row.icon, scheme.primaryContainer, scheme.onPrimaryContainer, 42)
                Column(Modifier.weight(1f)) {
                    Text(t(row.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(t(row.sub), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            if (i < CONTENT_ROWS.lastIndex) androidx.compose.material3.HorizontalDivider(color = scheme.outlineVariant)
        }
        Surface(shape = RoundedCornerShape(20.dp), color = scheme.primaryContainer, modifier = Modifier.padding(top = 14.dp)) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                Text(t(R.string.export_contents_note), style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
            }
        }
    }
}

// ---------------------------------------------------------------- Passwort bestätigen
/**
 * Blatt „Passwort bestätigen“. [onSubmit] prüft das Passwort beim Server und gibt einen Fehlertext zurück (null: angenommen, das Blatt schließt sich).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPasswordSheet(onDismiss: () -> Unit, onSubmit: suspend (String) -> String?) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Scrollt, damit „Exportieren“ bei offener Tastatur erreichbar bleibt
        Column(Modifier.verticalScroll(rememberScrollState())) { ExportPassword(onDismiss, onSubmit) }
    }
}

@Composable
fun ExportPassword(onDismiss: () -> Unit, onSubmit: suspend (String) -> String?) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(Icons.Filled.Lock, scheme.primaryContainer, scheme.onPrimaryContainer, 46)
            Text(t(R.string.export_pw_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        }
        Text(t(R.string.export_pw_text), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        OutlinedTextField(
            value = password, onValueChange = { password = it; error = "" }, label = { Text(t(R.string.common_passwort)) }, singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), isError = error.isNotEmpty(),
            supportingText = { if (error.isNotEmpty()) Text(error) },
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = t(if (visible) R.string.export_pw_hide else R.string.export_pw_show))
                }
            },
            shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()
        )
        BigButton(if (busy) t(R.string.export_pw_checking) else t(R.string.export_create), Icons.Filled.Download, enabled = password.isNotEmpty() && !busy) {
            busy = true
            scope.launch {
                val message = onSubmit(password)
                busy = false
                if (message == null) onDismiss() else error = message
            }
        }
        TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen), fontWeight = FontWeight.Bold) }
    }
}
