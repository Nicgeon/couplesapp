package de.nicgeon.couplesapp.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import de.nicgeon.couplesapp.pet.poseLabel

/**
 * Startseite als Liste (Konto > Darstellung > Startseite): dieselben Ziele wie in der Wohnzimmer-Szene,
 * aber als ruhige Zeilen mit allem Wichtigen im Klartext.
 */
@Composable
fun RoomList(
    state: RoomState,
    onMood: () -> Unit,
    onPet: () -> Unit,
    onQuiz: () -> Unit,
    onVouchers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = CouplesTheme.extras
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Stimmung: zwei Zeilen, die Farbe zeigt die Stimmungsfamilie
        ListCard(
            description = "Stimmung. Du: ${state.myMoodLabel}. ${state.partnerName}: ${state.partnerMoodLabel}. Tippen zum Ändern.",
            onClick = onMood
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Text("Stimmung", style = MaterialTheme.typography.titleMedium)
                MoodLine("Du", state.myMoodLabel, state.myMoodId, extras.isDark)
                MoodLine(state.partnerName.substringBefore('@'), state.partnerMoodLabel, state.partnerMoodId, extras.isDark)
            }
        }
        ListLink(
            title = "Haustier",
            subtitle = state.petName?.let { "$it · ${poseLabel(state.petPose)}" } ?: "Lädt …",
            icon = Icons.Outlined.Pets,
            onClick = onPet
        )
        ListLink(title = "Quiz", subtitle = "Beantwortet Fragen und vergleicht", icon = Icons.AutoMirrored.Outlined.HelpOutline, onClick = onQuiz)
        ListLink(title = "Gutscheine", subtitle = "Verschenken, einlösen, bestätigen", icon = Icons.Outlined.ConfirmationNumber, onClick = onVouchers)
    }
}

@Composable
private fun ListCard(description: String, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ListLink(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    ListCard(description = "$title. $subtitle", onClick = onClick) {
        Box(
            modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MoodLine(who: String, label: String, moodId: String?, dark: Boolean) {
    val family = moodFamilyOf(moodId)
    val color: Color = when {
        family == null -> MaterialTheme.colorScheme.outlineVariant
        dark -> family.dark
        else -> family.light
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_lightbulb),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(who, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(72.dp), maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
