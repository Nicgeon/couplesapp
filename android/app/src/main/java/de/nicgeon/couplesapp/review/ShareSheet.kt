package de.nicgeon.couplesapp.review

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.memories.PhotoLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Teilen-Blatt des Rückblicks: Bild (Karte) oder PDF (Brief). „Antworten und Foto einschließen“ ist standardmäßig aus, damit nichts
 * Privates versehentlich nach außen geht. Die Datei entsteht auf dem Gerät und geht über das Android-Teilen-Menü; nichts wird hochgeladen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(viewModel: AppViewModel, token: String, week: ReviewWeek, myName: String, partnerName: String, startWithPdf: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdf by remember { mutableStateOf(startWithPdf) }
    var includePrivate by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t(R.string.share_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(t(R.string.review_week_number, week.weekIndex), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            ShareOption(t(R.string.share_image), t(R.string.share_image_sub), Icons.Outlined.Image, selected = !pdf) { pdf = false }
            ShareOption(t(R.string.share_pdf), t(R.string.share_pdf_sub), Icons.Outlined.PictureAsPdf, selected = pdf) { pdf = true }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.share_private), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(t(R.string.share_private_hint), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.size(12.dp))
                Switch(checked = includePrivate, onCheckedChange = { includePrivate = it })
            }
            if (error.isNotEmpty()) Text(error, color = scheme.error, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = {
                    busy = true; error = ""
                    scope.launch {
                        val file = runCatching {
                            val featured = week.photos.featured
                            val photo: Bitmap? = if (includePrivate && featured != null) PhotoLoader.load(context, viewModel.apiClient, token, featured.id, thumb = false, maxSide = 1600) else null
                            withContext(Dispatchers.Default) {
                                if (pdf) ReviewExport.pdf(context, week, myName, partnerName, includePrivate, photo)
                                else ReviewExport.card(context, week, myName, partnerName, includePrivate, photo)
                            }
                        }.getOrNull()
                        busy = false
                        if (file == null) { error = t(R.string.share_error); return@launch }
                        shareFile(context, file, if (pdf) "application/pdf" else "image/png")
                        onDismiss()
                    }
                },
                enabled = !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (busy) t(R.string.share_busy) else t(R.string.share_go), fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ShareOption(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp), color = if (selected) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(2.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = scheme.onPrimaryContainer)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (selected) scheme.primary else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(14.dp))
            }
        }
    }
}

private fun shareFile(context: Context, file: java.io.File, mime: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, t(R.string.share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
