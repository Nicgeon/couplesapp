package de.nicgeon.couplesapp.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.about.AppLogo
import de.nicgeon.couplesapp.about.Wordmark
import de.nicgeon.couplesapp.core.i18n.t

/** Kopf der Anmeldung: Logo und Wortbild, beim ersten Schritt mit der Zeile „Eine ruhige App für zwei.“ */
@Composable
fun AuthHeader(showTagline: Boolean) {
    Column(
        Modifier.padding(top = 24.dp).semantics(mergeDescendants = true) { contentDescription = t(R.string.common_couples_app) },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppLogo(52.dp)
            Wordmark()
        }
        if (showTagline) Text(t(R.string.auth_tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Der Satz zu einem Fehler der Prüfung. */
fun serverProblemText(problem: ServerAddress.Check): String? = when (problem) {
    ServerAddress.Check.OK -> null
    ServerAddress.Check.OFFLINE -> t(R.string.auth_server_err_offline)
    ServerAddress.Check.NOT_COUPLES -> t(R.string.auth_server_err_not_couples)
    ServerAddress.Check.HTTPS_ONLY -> t(R.string.account_url_https_only)
    ServerAddress.Check.INVALID -> t(R.string.auth_server_err_invalid)
}

/**
 * Erster Schritt (rein, für den Render-Prüfstand): Frage, kurze Erklärung, Feld mit Platzhalter „https://“, „Weiter“ (während der Prüfung
 * „Prüfe Verbindung …“), darunter der Weg zur Anleitung für einen eigenen Server. Ein Fehler steht rot unter dem Feld und wird vorgelesen.
 */
@Composable
fun ServerStepContent(
    value: String, onValueChange: (String) -> Unit, busy: Boolean, problem: ServerAddress.Check?,
    onContinue: () -> Unit, onHelp: () -> Unit, modifier: Modifier = Modifier
) {
    val tones = de.nicgeon.couplesapp.core.theme.softTones()
    val error = problem?.let { serverProblemText(it) }
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                t(R.string.auth_server_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() }
            )
            Text(t(R.string.auth_server_text), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(t(R.string.common_server_adresse)) },
                placeholder = { Text("https://") },
                singleLine = true,
                enabled = !busy,
                isError = error != null,
                trailingIcon = if (error != null) {
                    { Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                } else null,
                supportingText = when {
                    error != null -> { { Text(error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
                    ServerAddress.addsScheme(value) -> { { Text(t(R.string.auth_server_hint_https)) } }
                    else -> null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { onContinue() }),
                modifier = Modifier.fillMaxWidth()
            )
            // Während der Prüfung bleibt der Knopf in seiner Farbe (mit Kreisel); ein zweites Tippen tut nichts
            Button(
                onClick = { if (!busy) onContinue() },
                enabled = value.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { if (busy) contentDescription = t(R.string.auth_server_checking) }
            ) {
                if (busy) {
                    // Bei „Bewegung reduzieren“ ohne drehenden Kreisel, nur der Text
                    if (!de.nicgeon.couplesapp.games.reduceMotion()) {
                        CircularProgressIndicator(Modifier.size(18.dp).padding(end = 0.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Text(t(R.string.auth_server_checking), modifier = Modifier.padding(start = 10.dp))
                } else Text(t(R.string.auth_server_continue))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = t(R.string.auth_server_help_title), onClick = onHelp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tones.tealSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Build, contentDescription = null, tint = tones.tealInk, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.auth_server_help_title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                    Text(t(R.string.auth_server_help_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** Über der Anmeldung: mit welchem Server die App spricht, und „Ändern“ zurück zum ersten Schritt. */
@Composable
fun ConnectedChip(host: String, onChange: () -> Unit, modifier: Modifier = Modifier) {
    val tones = de.nicgeon.couplesapp.core.theme.softTones()
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tones.sageSoft).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = tones.sage, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = t(R.string.auth_connected_to) + " " + host }) {
            Text(t(R.string.auth_connected_to).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(host, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.auth_change_server)) }
    }
}
