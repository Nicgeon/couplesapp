package de.nicgeon.couplesapp.streak

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.StreakResponse
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Lädt den Streak beim Öffnen der Startseite; null, solange unbekannt (offline, noch nicht geladen). */
@Composable
fun rememberStreak(apiClient: ApiClient, token: String, refreshKey: Any? = null): StreakResponse? {
    var streak by remember { mutableStateOf<StreakResponse?>(null) }
    LaunchedEffect(token, refreshKey) {
        apiClient.streak(token).onSuccess { streak = it }
    }
    return streak
}

/** Streak-Blatt: Pflanze, Stand von heute, letzte 14 Tage und was als Nächstes wächst. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakSheet(streak: StreakResponse?, partnerName: String, onDismiss: () -> Unit) {
    val extras = CouplesTheme.extras
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        if (streak == null) {
            // Noch nicht geladen oder nicht erreichbar (z. B. offline, oder das Backend kennt /streak noch nicht)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlantImage(0, Modifier.width(96.dp))
                Text("Streak gerade nicht verfügbar", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Der Stand konnte nicht geladen werden. Prüfe die Verbindung oder versuche es später noch einmal.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@ModalBottomSheet
        }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.background).padding(horizontal = 14.dp).padding(top = 8.dp)
                ) { PlantImage(streak.current, Modifier.width(96.dp)) }
                Column(modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${streak.current} Tage in Folge, Bestwert ${streak.best} Tage"
                }) {
                    Text(streak.current.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp)
                    Text(if (streak.current == 1) "Tag in Folge" else "Tage in Folge", style = MaterialTheme.typography.titleMedium)
                    Text("Bestwert: ${streak.best} ${if (streak.best == 1) "Tag" else "Tage"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TodayCard("Du", streak.todayMine, Modifier.weight(1f))
                TodayCard(partnerName, streak.todayPartner, Modifier.weight(1f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Letzte 14 Tage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val days = streak.recentDays
                val joint = days.map { it.mine && it.partner }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    days.forEachIndexed { i, d ->
                        val both = joint[i]
                        val isToday = i == days.lastIndex
                        val pause = !both && !isToday && i > 0 && joint[i - 1] && joint.getOrNull(i + 1) == true
                        val color = when {
                            both -> MaterialTheme.colorScheme.primary
                            pause -> extras.honey.copy(alpha = 0.6f)
                            d.mine || d.partner -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val shape = RoundedCornerShape(9.dp)
                        Box(
                            modifier = Modifier.weight(1f).height(26.dp).clip(shape).background(if (isToday && !both) MaterialTheme.colorScheme.background else color)
                                .then(if (isToday && !both) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legend("Beide aktiv", MaterialTheme.colorScheme.primary)
                    Legend("Pausentag", extras.honey)
                    Legend("Heute offen", MaterialTheme.colorScheme.outline)
                }
            }

            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val next = daysToNextStage(streak.current)
                    Text(
                        next?.let { (n, what) -> "Noch $n ${if (n == 1) "Tag" else "Tage"} bis $what." } ?: "Die Pflanze ist ausgewachsen.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "Ein Tag zählt, wenn ihr beide eine Stimmung setzt, ein Quiz durchspielt oder das Haustier streichelt. " +
                            if (streak.freezeAvailable) "Eine Pause pro Woche ist frei." else "Die Pause dieser Woche ist schon verbraucht.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayCard(who: String, done: Boolean, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
        border = if (done) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(who, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(if (done) "Heute erledigt" else "Fehlt noch", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun Legend(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(10.dp).height(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
