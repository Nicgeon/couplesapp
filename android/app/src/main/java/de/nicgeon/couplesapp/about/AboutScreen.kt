package de.nicgeon.couplesapp.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.BuildConfig
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private data class LicenseEntry(@androidx.annotation.StringRes val assetRes: Int, val pack: String, val author: String, val url: String) {
    val asset: String get() = t(assetRes)
}

private val licenses = listOf(
    LicenseEntry(R.string.about_schrift_titel, "Bricolage Grotesque (SIL OFL 1.1)", "Mathieu Triay", "https://fonts.google.com/specimen/Bricolage+Grotesque"),
    LicenseEntry(R.string.about_schrift_text, "Figtree (SIL OFL 1.1)", "The Figtree Project Authors", "https://fonts.google.com/specimen/Figtree"),
    LicenseEntry(R.string.about_schrift_zettel, "Caveat (SIL OFL 1.1)", "The Caveat Project Authors", "https://fonts.google.com/specimen/Caveat")
)

@Composable
fun AboutScreen(onBack: () -> Unit, onRestartTour: () -> Unit = {}, update: de.nicgeon.couplesapp.update.UpdateController? = null) {
    val uriHandler = LocalUriHandler.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // Auf der Seite „Über“ wird immer frisch gefragt
    androidx.compose.runtime.LaunchedEffect(update) { update?.refresh(force = true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck))
            }
            Spacer(Modifier.width(4.dp))
            Text(t(R.string.common_ueber), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(t(R.string.common_couples_app), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    t(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    t(R.string.about_entwickelt_von_nicgeon),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (update != null) {
                    Spacer(Modifier.height(14.dp))
                    val newer = update.available?.version
                    if (newer != null) {
                        de.nicgeon.couplesapp.update.UpdateSection(newer, update.phase, onUpdate = { update.start(context) })
                    } else {
                        if (update.checkedOk) Text(t(R.string.update_current), style = MaterialTheme.typography.bodyMedium)
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { update.refresh(force = true) },
                            verticalArrangement = Arrangement.Center
                        ) { Text(t(R.string.update_check), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                // Die Einrichtung vom ersten Start noch einmal durchgehen (schreibt nur in dieselben Einstellungen wie Konto)
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = t(R.string.onboarding_restart), onClick = onRestartTour)
                ) {
                    Text(t(R.string.onboarding_restart), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    Text(t(R.string.onboarding_restart_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(t(R.string.about_lizenzen), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(t(R.string.about_fonts), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))

                licenses.forEachIndexed { index, entry ->
                    Text(entry.asset, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        t(R.string.about_von_autor, entry.pack, entry.author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        entry.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { uriHandler.openUri(entry.url) }
                    )
                    if (index != licenses.lastIndex) Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}
