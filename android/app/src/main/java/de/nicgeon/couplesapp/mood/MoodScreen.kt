package de.nicgeon.couplesapp.mood

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.MoodResponse
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.MoodColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal data class MoodOption(val id: String, val label: String)

// Muss zu den ALLOWED_MOODS im Backend (MoodRoutes.kt) passen. internal statt
// private, damit das Mood-Widget (widget/MoodWidget.kt) dieselbe Liste nutzt
// statt sie ein zweites Mal zu pflegen.
internal val MOOD_OPTIONS = listOf(
    MoodOption("HAPPY", "Happy"),
    MoodOption("AMAZING", "Großartig"),
    MoodOption("EXCITED", "Aufgeregt"),
    MoodOption("PLAYFUL", "Verspielt"),
    MoodOption("IN_LOVE", "Verliebt"),
    MoodOption("FLIRTY", "Flirty"),
    MoodOption("CUDDLY", "Kuschelig"),
    MoodOption("CUTE", "Niedlich"),
    MoodOption("GRATEFUL", "Dankbar"),
    MoodOption("PROUD", "Stolz"),
    MoodOption("RELAXED", "Relaxed"),
    MoodOption("OKAY", "Okay"),
    MoodOption("NEUTRAL", "Neutral"),
    MoodOption("TIRED", "Müde"),
    MoodOption("BORED", "Gelangweilt"),
    MoodOption("STRESSED", "Gestresst"),
    MoodOption("ANXIOUS", "Ängstlich"),
    MoodOption("LONELY", "Einsam"),
    MoodOption("SAD", "Traurig"),
    MoodOption("ANGRY", "Wütend"),
    MoodOption("SICK", "Krank")
)

private fun moodOptionFor(id: String): MoodOption =
    MOOD_OPTIONS.firstOrNull { it.id == id } ?: MoodOption(id, id)

private fun colorFor(id: String): Color = MoodColors[id] ?: Color.Gray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodSection(apiClient: ApiClient, token: String, partnerLabel: String, viewModel: AppViewModel) {
    val scope = rememberCoroutineScope()
    var myMoodStatus by remember { mutableStateOf<MoodStatus>(MoodStatus.Loading) }
    var partnerMoodStatus by remember { mutableStateOf<MoodStatus>(MoodStatus.Loading) }
    var showPicker by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    fun refreshMyMood() {
        scope.launch {
            myMoodStatus = MoodStatus.Loading
            myMoodStatus = apiClient.myMood(token)
        }
    }

    fun refreshPartnerMood() {
        scope.launch {
            partnerMoodStatus = MoodStatus.Loading
            partnerMoodStatus = apiClient.partnerMood(token)
        }
    }

    LaunchedEffect(Unit) {
        refreshMyMood()
        refreshPartnerMood()
    }

    // Tap auf die "Du"-Kachel im Homescreen-Widget hat die App geöffnet und
    // genau dafür diese Anfrage hinterlegt - Auswahl direkt aufklappen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.consumeMoodPickerOpenRequest()) showPicker = true
    }

    // Hält eine Live-Verbindung offen: sobald der Partner seine Stimmung
    // ändert, kommt das SOFORT hier an - kein manuelles Aktualisieren nötig.
    LaunchedEffect(Unit) {
        while (isActive) {
            try {
                apiClient.connectMoodSocket(token) { updatedMood ->
                    partnerMoodStatus = MoodStatus.Found(updatedMood)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Verbindung verloren - unten wird nach kurzer Pause erneut versucht.
            }
            delay(5000)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Eure Stimmung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        // height(IntrinsicSize.Min) + fillMaxHeight auf beiden Kacheln sorgt
        // dafür, dass beide immer gleich hoch sind, auch wenn nur die
        // klickbare "Du"-Kachel den zusätzlichen "Ändern"-Hinweis zeigt.
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.height(IntrinsicSize.Min)
        ) {
            MoodStatusTile(
                title = "Du",
                status = myMoodStatus,
                clickable = true,
                onClick = { showPicker = true },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            MoodStatusTile(
                title = partnerLabel,
                status = partnerMoodStatus,
                clickable = false,
                onClick = {},
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }

    if (showPicker) {
        ModalBottomSheet(
            onDismissRequest = { showPicker = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                Text(
                    "Wie fühlst du dich?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(20.dp))

                val currentMood = (myMoodStatus as? MoodStatus.Found)?.mood?.mood

                MoodGrid(selected = currentMood) { moodId ->
                    scope.launch {
                        apiClient.setMood(token, moodId)
                            .onSuccess {
                                myMoodStatus = MoodStatus.Found(it)
                                showPicker = false
                            }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MoodStatusTile(
    title: String,
    status: MoodStatus,
    clickable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val found = status as? MoodStatus.Found
    val option = found?.let { moodOptionFor(it.mood.mood) }
    val targetColor = option?.let { colorFor(it.id) } ?: MaterialTheme.colorScheme.surfaceVariant
    // Sanfter Übergang statt hartem Umspringen, wenn sich die Stimmung ändert
    // (z.B. durch den Live-Push vom Partner).
    val tileColor by animateColorAsState(targetValue = targetColor, label = "moodTileColor")

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = tileColor.copy(alpha = 0.22f)),
        modifier = modifier.then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Icon(
                painter = painterResource(id = R.drawable.ic_lightbulb),
                contentDescription = option?.label ?: "Keine Stimmung gesetzt",
                tint = if (option != null) tileColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (status) {
                    is MoodStatus.Loading -> "..."
                    is MoodStatus.NotSet -> "–"
                    is MoodStatus.Found -> option?.label ?: status.mood.mood
                    is MoodStatus.Error -> "?"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            if (clickable) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ändern",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MoodGrid(selected: String?, onSelect: (String) -> Unit) {
    Column {
        // 3 pro Reihe statt 4: bei 9 Optionen ergibt das 3 volle Reihen statt
        // einer einsamen letzten Kachel (9 = 4+4+1 vorher).
        MOOD_OPTIONS.chunked(3).forEach { rowItems ->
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
    val moodColor = colorFor(option.id)
    val containerColor by animateColorAsState(
        targetValue = moodColor.copy(alpha = if (isSelected) 0.55f else 0.18f),
        label = "moodOptionContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = moodColor.copy(alpha = if (isSelected) 1f else 0.35f),
        label = "moodOptionBorder"
    )
    val contentColor by animateColorAsState(
        targetValue = moodColor.copy(alpha = if (isSelected) 1f else 0.8f),
        label = "moodOptionContent"
    )

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(width = if (isSelected) 2.dp else 1.dp, color = borderColor),
        modifier = Modifier.size(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_lightbulb),
                contentDescription = option.label,
                tint = contentColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                option.label,
                fontSize = 11.sp,
                color = contentColor,
                textAlign = TextAlign.Center
            )
        }
    }
}
