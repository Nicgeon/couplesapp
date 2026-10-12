package de.nicgeon.couplesapp.mood

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.rememberCoroutineScope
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
import de.nicgeon.couplesapp.core.theme.MoodColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t

internal data class MoodOption(val id: String, @androidx.annotation.StringRes val labelRes: Int) {
    /** Text in der gewählten Sprache; bei einem unbekannten Stimmungs-Code (neuere Server-Version) der Code selbst. */
    val label: String get() = if (labelRes == 0) id else t(labelRes)
}

// Muss zu den ALLOWED_MOODS im Backend (MoodRoutes.kt) passen. internal statt
// private, damit das Mood-Widget (widget/MoodWidget.kt) dieselbe Liste nutzt
// statt sie ein zweites Mal zu pflegen.
internal val MOOD_OPTIONS = listOf(
    MoodOption("HAPPY", R.string.mood_happy),
    MoodOption("AMAZING", R.string.mood_grossartig),
    MoodOption("EXCITED", R.string.mood_aufgeregt),
    MoodOption("PLAYFUL", R.string.mood_verspielt),
    MoodOption("IN_LOVE", R.string.mood_verliebt),
    MoodOption("FLIRTY", R.string.mood_flirty),
    MoodOption("CUDDLY", R.string.mood_kuschelig),
    MoodOption("CUTE", R.string.mood_niedlich),
    MoodOption("GRATEFUL", R.string.mood_dankbar),
    MoodOption("PROUD", R.string.mood_stolz),
    MoodOption("RELAXED", R.string.mood_relaxed),
    MoodOption("OKAY", R.string.mood_okay),
    MoodOption("NEUTRAL", R.string.mood_neutral),
    MoodOption("TIRED", R.string.common_muede),
    MoodOption("BORED", R.string.mood_gelangweilt),
    MoodOption("STRESSED", R.string.mood_gestresst),
    MoodOption("ANXIOUS", R.string.mood_aengstlich),
    MoodOption("LONELY", R.string.mood_einsam),
    MoodOption("SAD", R.string.mood_traurig),
    MoodOption("ANGRY", R.string.mood_wuetend),
    MoodOption("SICK", R.string.mood_krank)
)

private fun moodOptionFor(id: String): MoodOption =
    MOOD_OPTIONS.firstOrNull { it.id == id } ?: MoodOption(id, 0)

private fun colorFor(id: String): Color = MoodColors[id] ?: Color.Gray

/** Anzeigename einer Stimmung; ohne Stimmung ein Gedankenstrich. */
internal fun moodLabelFor(id: String?): String = id?.let { moodOptionFor(it).label } ?: "–"

/**
 * Hält eine Live-Verbindung offen: sobald der Partner seine Stimmung
 * ändert, kommt das SOFORT hier an und landet im Cache (nicht nur in
 * lokalem State) - kein manuelles Aktualisieren nötig. Steigende Pause
 * statt fester 5s, damit eine dauerhaft schlechte Verbindung nicht
 * ständig neu anklopft.
 */
@Composable
internal fun MoodLiveEffect(apiClient: ApiClient, token: String, moodRepository: MoodRepository) {
    val scope = rememberCoroutineScope()
    // Mit dem Token als Schlüssel: Nach einer Erneuerung verbindet sich der Socket mit dem neuen Token
    LaunchedEffect(token) {
        var backoffMillis = 1000L
        while (isActive) {
            try {
                apiClient.connectMoodSocket(token) { updatedMood ->
                    scope.launch { moodRepository.cachePartnerMood(updatedMood) }
                }
                backoffMillis = 1000L // Verbindung stand zwischendurch - beim nächsten Abbruch wieder von vorne
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Verbindung verloren - unten wird mit steigender Pause erneut versucht.
                if (e.message?.contains("401") == true) apiClient.refreshToken(token)
            }
            delay(backoffMillis)
            backoffMillis = (backoffMillis * 2).coerceAtMost(8000L)
        }
    }
}

/** Auswahl "Wie fühlst du dich?" als Bottom-Sheet; schließt sich selbst nach der Wahl über [onDismiss]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoodPickerSheet(currentMood: String?, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Text(
                t(R.string.mood_wie_fuehlst_du_dich),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(20.dp))
            MoodGrid(selected = currentMood, onSelect = onSelect)
            Spacer(Modifier.height(24.dp))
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
        shape = MaterialTheme.shapes.medium,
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
