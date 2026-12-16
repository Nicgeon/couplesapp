package de.nicgeon.couplesapp.about

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.BuildConfig
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.BricolageFamily
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/**
 * Seite „Über“ (Entwurf „Kleine Punkte“): Wortbild mit Version und Aktualisierung, die Einrichtung noch einmal, Schriften, Bibliotheken und die
 * eigene Lizenz. Die Lizenztexte öffnen sich als Blatt aus der App selbst ([LicenseSheet]); Links öffnen die Seite des Projekts im Browser.
 */
@Composable
fun AboutScreen(onBack: () -> Unit, onRestartTour: () -> Unit = {}, update: de.nicgeon.couplesapp.update.UpdateController? = null) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    var license by rememberSaveable { mutableStateOf<OssLicense?>(null) }
    // Auf der Seite „Über“ wird immer frisch gefragt
    androidx.compose.runtime.LaunchedEffect(update) { update?.refresh(force = true) }
    val open: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck))
            }
            Spacer(Modifier.width(4.dp))
            Text(t(R.string.common_ueber), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }

        AboutCard(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = t(R.string.common_couples_app) + ", " + t(R.string.about_version_line, BuildConfig.VERSION_NAME)
                }
            ) {
                AppLogo(64.dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Wordmark()
                    Text(t(R.string.about_version_line, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (update != null) {
                HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                val newer = update.available?.version
                if (newer != null) {
                    de.nicgeon.couplesapp.update.UpdateSection(newer, update.phase, onUpdate = { update.start(context) })
                } else {
                    if (update.checkedOk) CurrentLine()
                    TextAction(Icons.Outlined.Refresh, t(R.string.update_check)) { update.refresh(force = true) }
                }
            } else Spacer(Modifier.height(12.dp))
        }

        AboutCard(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
            LinkRow(t(R.string.onboarding_restart), t(R.string.onboarding_restart_hint), Icons.AutoMirrored.Filled.KeyboardArrowRight, last = true, onClick = onRestartTour)
        }

        AboutCard(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
            CardTitle(t(R.string.about_fonts_title))
            OpenSource.fonts.forEachIndexed { i, font ->
                LinkRow(font.name, t(font.role) + " · " + font.copyright, Icons.AutoMirrored.Filled.OpenInNew, last = i == OpenSource.fonts.lastIndex) { open(font.url) }
            }
            TextAction(Icons.Outlined.Description, t(R.string.about_read_license, t(OssLicense.OFL.title))) { license = OssLicense.OFL }
        }

        AboutCard(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
            CardTitle(t(R.string.about_libs_title))
            Text(t(R.string.about_libs_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
            OpenSource.libraries.forEachIndexed { i, lib ->
                LinkRow(t(lib.name), lib.license.short + " · " + lib.by, Icons.AutoMirrored.Filled.OpenInNew, last = i == OpenSource.libraries.lastIndex) { open(lib.url) }
            }
            TextAction(Icons.Outlined.Description, t(R.string.about_read_license, t(OssLicense.APACHE_2.title))) { license = OssLicense.APACHE_2 }
        }

        AboutCard(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
            CardTitle(t(R.string.about_own_title))
            Text(t(R.string.about_own_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            TextAction(Icons.Outlined.Description, t(R.string.about_read_license, t(OssLicense.MIT.title))) { license = OssLicense.MIT }
        }
    }

    license?.let { which -> LicenseSheet(which) { license = null } }
}

/** Das App-Logo (Hintergrund und Vordergrund des adaptiven Symbols) als abgerundetes Quadrat. */
@Composable
fun AppLogo(size: Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f))) {
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.fillMaxSize())
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

/** Das Wortbild: „Couples“ in der Titelschrift mit einem kleinen Herz oben rechts. */
@Composable
fun Wordmark() {
    val rose = CouplesTheme.extras.rose
    Row(verticalAlignment = Alignment.Top) {
        Text(
            "Couples", fontFamily = BricolageFamily, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 32.sp,
            letterSpacing = (-0.4).sp, color = MaterialTheme.colorScheme.onSurface
        )
        Canvas(Modifier.padding(start = 2.dp, top = 3.dp).size(12.dp, 11.dp)) {
            // Herz im Raster 32 × 29 (dieselbe Form wie im Logo)
            val k = size.width / 32f
            val p = Path().apply {
                moveTo(16f * k, 28f * k)
                cubicTo(-2f * k, 16f * k, -2f * k, 2f * k, 8f * k, 1f * k)
                cubicTo(12.5f * k, 0.6f * k, 15f * k, 3f * k, 16f * k, 5.5f * k)
                cubicTo(17f * k, 3f * k, 19.5f * k, 0.6f * k, 24f * k, 1f * k)
                cubicTo(34f * k, 2f * k, 34f * k, 16f * k, 16f * k, 28f * k)
                close()
            }
            drawPath(p, rose)
        }
    }
}

@Composable
private fun AboutCard(padding: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) { Column(padding, content = content) }
}

@Composable
private fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
}

/** „Du hast die neueste Version“ mit einem Häkchen im Salbei-Ton. */
@Composable
private fun CurrentLine() {
    val extras = CouplesTheme.extras
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(extras.sage.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = extras.sage, modifier = Modifier.size(18.dp))
        }
        Text(t(R.string.update_current), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Eine Zeile mit Titel, Unterzeile und Zeichen rechts; die ganze Zeile ist die Tippfläche (mindestens 48 dp). */
@Composable
private fun LinkRow(title: String, sub: String, icon: ImageVector, last: Boolean, onClick: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        if (!last) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Eine Aktion als Text in der Primärfarbe mit Zeichen davor, 48 dp hoch. */
@Composable
private fun TextAction(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    }
}

/** Der Lizenztext aus der App (Rohdatei), als Blatt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LicenseSheet(license: OssLicense, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(license) { runCatching { context.resources.openRawResource(license.raw).bufferedReader().use { it.readText() } }.getOrDefault("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LicenseSheetContent(license, text, onDismiss, Modifier.verticalScroll(rememberScrollState()))
    }
}

/** Inhalt des Lizenzblatts (rein, für den Render-Prüfstand): Titel, wofür sie gilt, der Text, Hinweis „ohne Netz“. */
@Composable
fun LicenseSheetContent(license: OssLicense, text: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp)) {
                Text(t(license.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Text(t(license.note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = t(R.string.about_close)) }
        }
        Text(
            text.trim(), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(16.dp)
        )
        Text(t(R.string.about_license_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
