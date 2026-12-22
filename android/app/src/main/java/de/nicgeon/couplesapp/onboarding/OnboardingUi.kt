package de.nicgeon.couplesapp.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/**
 * Rahmen jedes Schritts der Einrichtung (Entwurf „Einrichtung“): oben Zurück, „Schritt N von M“ und Überspringen, darunter die Punkte,
 * dann Titel und Inhalt (scrollt), unten fest der Weiter-Knopf. Nichts bewegt sich: die Punkte springen, sie blenden nicht über.
 *
 * [quietPrimary] macht den unteren Knopf leise (nur Rand): für „Später …“, wenn die eigentliche Handlung im Inhalt steht, sonst tippt man beim Überfliegen daneben.
 *
 * [position] ist (Schritt, Gesamt) im Rundgang, sonst null: dann steht [label] oben (zum Beispiel „Neues Gerät“) oder nichts.
 */
@Composable
fun OnboardingShell(
    position: Pair<Int, Int>?,
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onSkip: (() -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
    onBack: (() -> Unit)? = null,
    skipLabel: String = t(R.string.onboarding_skip),
    primaryEnabled: Boolean = true,
    quietPrimary: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck))
                }
            }
            val stepText = position?.let { (n, total) -> t(R.string.onboarding_step_of, n, total) } ?: label.orEmpty()
            Text(
                stepText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
            )
            Box(Modifier.widthIn(min = 48.dp), contentAlignment = Alignment.CenterEnd) {
                if (onSkip != null) TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(skipLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (position != null) {
            Dots(position.first - 1, position.second)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (title.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            }
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp)) {
            val big = Modifier.fillMaxWidth().height(54.dp)
            if (quietPrimary) OutlinedButton(onClick = onPrimary, enabled = primaryEnabled, shape = CircleShape, modifier = big) {
                Text(primaryLabel, style = MaterialTheme.typography.titleMedium)
            } else Button(onClick = onPrimary, enabled = primaryEnabled, shape = CircleShape, modifier = big) {
                Text(primaryLabel, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Fortschrittspunkte: der aktuelle ist ein langer Strich, erledigte tragen die Hauptfarbe. Für den Bildschirmleser steht der Text „Schritt N von M“ oben. */
@Composable
private fun Dots(current: Int, total: Int) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { i ->
            val on = i <= current
            Box(
                Modifier.width(if (i == current) 22.dp else 8.dp).height(8.dp).clip(CircleShape)
                    .background(if (on) scheme.primary else scheme.outlineVariant)
            )
        }
    }
}

/** Hinweiszeile mit Info-Symbol (Erklärung zu dem, was gleich passiert). */
@Composable
fun InfoNote(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}
