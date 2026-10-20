package de.nicgeon.couplesapp.mood

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.MoodDay
import de.nicgeon.couplesapp.core.network.MoodHistoryResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.MoodOnColor
import de.nicgeon.couplesapp.core.theme.moodColorOf

/** Stimmungsverlauf als eigene Seite: lädt den Verlauf je Zeitraum und zeigt ihn mit [MoodHistoryContent]. */
@Composable
fun MoodHistoryScreen(viewModel: AppViewModel, token: String, partnerName: String, onBack: () -> Unit) {
    var range by rememberSaveable { mutableStateOf(MoodRange.WEEK) }
    var history by remember { mutableStateOf<MoodHistoryResponse?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(token, range) {
        failed = false
        viewModel.apiClient.moodHistory(token, range.days).onSuccess { history = it }.onFailure { failed = true }
    }
    MoodHistoryContent(range, { range = it }, history, failed, partnerName, onBack)
}

/** Der Inhalt der Seite ohne Netz (für den Render-Prüfstand): Zeitraum wählen, zwei Farbstreifen, Zusammenfassung und die Liste Tag für Tag. */
@Composable
internal fun MoodHistoryContent(
    range: MoodRange, onRange: (MoodRange) -> Unit, history: MoodHistoryResponse?, failed: Boolean, partnerName: String, onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val locale = AppLocale.locale()
    val me = t(R.string.common_du)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(
                t(R.string.mood_history_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            Spacer(Modifier.width(48.dp))
        }
        Text(t(R.string.mood_history_sub), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))

        Row(Modifier.semantics { contentDescription = t(R.string.mood_history_range_desc) }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoodRange.entries.forEach { r -> FilterChip(selected = r == range, onClick = { onRange(r) }, label = { Text(t(r.label)) }) }
        }

        if (failed && history == null) {
            Text(t(R.string.mood_history_error), style = MaterialTheme.typography.bodyMedium, color = scheme.error, modifier = Modifier.padding(horizontal = 4.dp))
            return@Column
        }
        val data = history ?: return@Column
        // Beim Wechsel des Zeitraums steht kurz noch der alte Stand da: nur zeigen, was zur Wahl passt
        if (data.days.size != range.days.coerceAtMost(92)) return@Column

        if (data.mineDays + data.partnerDays == 0) {
            Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                Text(t(R.string.mood_history_empty), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(18.dp))
            }
            return@Column
        }

        Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                StripBlock(me, data.days.map { it.mine }, range, data.days)
                StripBlock(partnerName, data.days.map { it.partner }, range, data.days, showLetters = false)
                if (!range.tall) {
                    val from = parseDay(data.from); val to = parseDay(data.to)
                    if (from != null && to != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dayRowLabel(from, locale), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Text(dayRowLabel(to, locale), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }

        SummaryBlock(data, me, partnerName)

        val rows = daysWithEntries(data.days)
        Text(t(R.string.mood_history_days_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() })
        rows.forEach { day -> DayRow(day, me, partnerName, locale) }
    }
}

/** Ein Streifen mit dem Namen darüber; die Woche trägt den Wochentag unter jedem Feld. */
@Composable
private fun StripBlock(name: String, moods: List<String?>, range: MoodRange, days: List<MoodDay>, showLetters: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val gap = if (range.tall) 4.dp else if (range == MoodRange.MONTH) 1.5.dp else 0.5.dp
    val description = t(R.string.mood_history_strip_desc, name, t(range.label), gapCount(moods))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        ColorStrip(moods, gap = gap, height = if (range.tall) 52.dp else 40.dp, corner = if (range.tall) 10.dp else 3.dp, empty = scheme.outlineVariant.copy(alpha = 0.45f), description = description)
        if (range.tall && showLetters) {
            val locale = AppLocale.locale()
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(gap)) {
                days.forEach { d ->
                    Text(
                        parseDay(d.date)?.let { weekdayLetter(it, locale) } ?: "", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Die Tage einer Person als Farbstreifen: jedes Feld im Ton ihres Gefühls (derselbe wie bei den Lampen), leere Tage blass. Die Farben tragen allein nichts:
 * Der Bildschirmleser bekommt [description], die Namen der Gefühle stehen in der Liste darunter.
 */
@Composable
internal fun ColorStrip(moods: List<String?>, gap: Dp, height: Dp, corner: Dp, empty: Color, description: String, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(height).clearAndSetSemantics { contentDescription = description }) {
        val n = moods.size.coerceAtLeast(1)
        val gapPx = gap.toPx()
        val w = (size.width - gapPx * (n - 1)) / n
        moods.forEachIndexed { i, id ->
            drawRoundRect(
                color = moodColorOf(id) ?: empty, topLeft = Offset(i * (w + gapPx), 0f), size = Size(w, size.height),
                cornerRadius = CornerRadius(corner.toPx(), corner.toPx())
            )
        }
    }
}

/** „Am häufigsten“ je Person und die Sätze zu den gemeinsamen Tagen. */
@Composable
private fun SummaryBlock(data: MoodHistoryResponse, me: String, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t(R.string.mood_history_most_often), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            listOf(me to data.mineTop, partnerName to data.partnerTop).forEach { (name, top) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val color = moodColorOf(top?.mood) ?: scheme.outline
                    MoodLampIcon(color, 28.dp)
                    Text(
                        t(R.string.mood_history_top_line, name, top?.let { t(R.string.mood_history_most_often_value, moodLabelFor(it.mood), tPlural(R.plurals.mood_history_days, it.days)) } ?: t(R.string.mood_history_unset)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Text(
                if (data.bothDays == 0) t(R.string.mood_history_none_shared) else tPlural(R.plurals.mood_history_both, data.bothDays) + if (data.sameDays > 0) " " + tPlural(R.plurals.mood_history_same, data.sameDays) else "",
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
            )
        }
    }
}

/** Eine Zeile „Tag für Tag“: das Datum und beide Gefühle als Chips im eigenen Ton, für den Bildschirmleser als ein Satz. */
@Composable
private fun DayRow(day: MoodDay, me: String, partnerName: String, locale: java.util.Locale) {
    val date = parseDay(day.date)?.let { dayRowLabel(it, locale) } ?: day.date
    val unset = t(R.string.mood_history_unset)
    val description = t(R.string.mood_history_day_desc, date, me, day.mine?.let { moodLabelFor(it) } ?: unset, partnerName, day.partner?.let { moodLabelFor(it) } ?: unset)
    Row(
        Modifier.fillMaxWidth().heightIn48().clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(date, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.width(98.dp))
        MoodPill(day.mine, Modifier.weight(1f))
        MoodPill(day.partner, Modifier.weight(1f))
    }
}

private fun Modifier.heightIn48(): Modifier = this.then(Modifier.height(48.dp))

@Composable
private fun MoodPill(id: String?, modifier: Modifier) {
    val color = moodColorOf(id)
    Box(
        modifier.height(34.dp).background(color ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), CircleShape).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            id?.let { moodLabelFor(it) } ?: "–", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = if (color != null) MoodOnColor else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}
