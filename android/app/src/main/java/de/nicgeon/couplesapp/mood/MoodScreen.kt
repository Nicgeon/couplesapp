package de.nicgeon.couplesapp.mood

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.MoodResponse
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.theme.MoodColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private data class MoodOption(val id: String, val label: String)

// Muss zu den ALLOWED_MOODS im Backend (MoodRoutes.kt) passen.
private val MOOD_OPTIONS = listOf(
    MoodOption("HAPPY", "Happy"),
    MoodOption("IN_LOVE", "Verliebt"),
    MoodOption("EXCITED", "Aufgeregt"),
    MoodOption("NEUTRAL", "Neutral"),
    MoodOption("TIRED", "Müde"),
    MoodOption("STRESSED", "Gestresst"),
    MoodOption("SAD", "Traurig"),
    MoodOption("ANGRY", "Wütend"),
    MoodOption("SICK", "Krank")
)

private fun moodOptionFor(id: String): MoodOption =
    MOOD_OPTIONS.firstOrNull { it.id == id } ?: MoodOption(id, id)

@Composable
fun MoodSection(apiClient: ApiClient, token: String) {
    val scope = rememberCoroutineScope()
    var myMood by remember { mutableStateOf<String?>(null) }
    var partnerMoodStatus by remember { mutableStateOf<MoodStatus>(MoodStatus.Loading) }
    var actionText by remember { mutableStateOf("") }

    fun refreshPartnerMood() {
        scope.launch {
            partnerMoodStatus = MoodStatus.Loading
            partnerMoodStatus = apiClient.partnerMood(token)
        }
    }

    LaunchedEffect(Unit) { refreshPartnerMood() }

    // Hält eine Live-Verbindung offen: sobald der Partner seine Stimmung
    // ändert, kommt das SOFORT hier an - kein manuelles "Aktualisieren"
    // mehr nötig. Bricht die Verbindung ab (Server-Neustart, Netzwerkwechsel,
    // ...), wird nach 5 Sekunden automatisch erneut verbunden.
    LaunchedEffect(Unit) {
        while (isActive) {
            try {
                apiClient.connectMoodSocket(token) { updatedMood ->
                    partnerMoodStatus = MoodStatus.Found(updatedMood)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e // Screen wurde verlassen o.ä. - sauber abbrechen, nicht erneut versuchen.
            } catch (e: Exception) {
                // Verbindung verloren (Server-Neustart, Netzwerkwechsel, ...) -
                // unten wird nach kurzer Pause automatisch erneut verbunden.
            }
            delay(5000)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Wie fühlst du dich?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        MoodGrid(selected = myMood) { moodId ->
            scope.launch {
                actionText = "Speichere ..."
                apiClient.setMood(token, moodId)
                    .onSuccess {
                        myMood = it.mood
                        actionText = ""
                    }
                    .onFailure { actionText = "Fehler: ${it.message}" }
            }
        }

        Spacer(Modifier.height(28.dp))
        Text(
            "Stimmung deines Partners",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        PartnerMoodCard(status = partnerMoodStatus)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { refreshPartnerMood() }) {
            Text("Aktualisieren")
        }

        if (actionText.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(actionText)
        }
    }
}

@Composable
private fun PartnerMoodCard(status: MoodStatus) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (status) {
                is MoodStatus.Loading -> Text("Lade ...")
                is MoodStatus.NotSet -> Text("Partner hat noch keine Stimmung gesetzt")
                is MoodStatus.Found -> PartnerMoodRow(status.mood)
                is MoodStatus.Error -> Text("Fehler: ${status.message}")
            }
        }
    }
}

@Composable
private fun PartnerMoodRow(mood: MoodResponse) {
    val option = moodOptionFor(mood.mood)
    val moodColor = MoodColors[option.id] ?: MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.TipsAndUpdates,
            contentDescription = option.label,
            tint = moodColor,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(option.label, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun MoodGrid(selected: String?, onSelect: (String) -> Unit) {
    Column {
        MOOD_OPTIONS.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                rowItems.forEach { option ->
                    MoodOptionCard(
                        option = option,
                        isSelected = option.id == selected,
                        onClick = { onSelect(option.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodOptionCard(
    option: MoodOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val moodColor = MoodColors[option.id] ?: MaterialTheme.colorScheme.primary

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                moodColor.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(2.dp, moodColor)
        } else {
            null
        },
        modifier = Modifier.size(76.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.TipsAndUpdates,
                contentDescription = option.label,
                tint = if (isSelected) moodColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                option.label,
                fontSize = 11.sp,
                color = if (isSelected) moodColor else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
