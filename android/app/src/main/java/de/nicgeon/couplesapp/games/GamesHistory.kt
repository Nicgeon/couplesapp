package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.ui.EqualTiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Das Datum einer Partie für die Liste („20. Okt. 2026“), in der Zeit des Geräts; unlesbare Angaben bleiben, wie sie sind. */
fun historyDate(iso: String, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String = runCatching {
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(Instant.parse(iso).atZone(zone))
}.getOrDefault(iso)

/** Der Spielstand zwischen den beiden über alle Partien dieser Art: „Du 3 : 2 Ben“. */
@Composable
internal fun scoreLine(won: Int, lost: Int, partnerName: String): String = t(R.string.games_history_score, won, partnerName, lost)

/** Die Zeile für die Übersicht: „12 Partien gespielt · Du 5 : 4 Ben“. */
@Composable
internal fun historySummary(totals: GameTotals, partnerName: String): String =
    tPlural(R.plurals.games_history_played, totals.played) + " · " + scoreLine(totals.won, totals.lost, partnerName)

/**
 * Der Verlauf aller zu Ende gespielten Partien (Minispiele > Verlauf): oben die Summen, dann je Spiel der Spielstand zwischen euch, dann die letzten
 * Partien mit Datum und Ausgang. Die Daten holt [GamesHistoryScreen]; diese Ansicht ist rein (Render-Test).
 */
@Composable
internal fun GamesHistoryContent(
    totals: GameTotals, items: List<GameHistoryItem>, hasMore: Boolean, partnerName: String, loading: Boolean, error: String,
    onBack: () -> Unit, onMore: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(t(R.string.games_section_history), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
            Spacer(Modifier.width(48.dp))
        }
        if (error.isNotEmpty()) {
            Surface(shape = MaterialTheme.shapes.medium, color = scheme.errorContainer) {
                Text(error, style = MaterialTheme.typography.bodyMedium, color = scheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
            }
        }
        if (totals.played == 0 && items.isEmpty()) {
            if (!loading && error.isEmpty()) Text(t(R.string.games_history_empty), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
            else if (loading) Text(t(R.string.games_loading), color = scheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
            return@Column
        }
        // Die Summen als vier gleich große Kacheln
        EqualTiles(modifier = Modifier.fillMaxWidth(), gap = 10.dp, minHeight = 88.dp) {
            StatTile(totals.played.toString(), t(R.string.games_history_stat_played))
            StatTile(totals.won.toString(), t(R.string.games_history_stat_won))
            StatTile(totals.lost.toString(), t(R.string.games_history_stat_lost, partnerName))
            StatTile(totals.noWinner.toString(), t(R.string.games_history_stat_none))
        }
        if (totals.kinds.isNotEmpty()) {
            SectionHeading(t(R.string.games_history_by_kind))
            totals.kinds.forEach { k ->
                val kind = GameKind.fromWire(k.kind) ?: return@forEach
                HistoryRow(kind, t(kind.title), t(R.string.games_history_kind_line, k.played, scoreLine(k.won, k.lost, partnerName)))
            }
        }
        if (items.isNotEmpty()) {
            SectionHeading(t(R.string.games_history_recent))
            items.forEach { item ->
                val kind = GameKind.fromWire(item.kind) ?: return@forEach
                HistoryRow(kind, t(kind.title), t(resultText(item.result), partnerName) + " · " + historyDate(item.finishedAt, AppLocale.locale()))
            }
            if (hasMore) TextButton(onClick = onMore, enabled = !loading, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.games_history_more)) }
        }
        Spacer(Modifier.size(8.dp))
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 6.dp).semantics { heading() })
}

@Composable
private fun StatTile(value: String, label: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $value" }
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = scheme.primary)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}

/** Eine Zeile mit dem Logo des Spiels, dem Namen und einer Zeile darunter. */
@Composable
private fun HistoryRow(kind: GameKind, title: String, detail: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GameLogo(kind, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Die Seite „Verlauf“ der Minispiele: holt die erste Seite und weitere auf Wunsch (Summen kommen mit jeder Antwort). */
@Composable
internal fun GamesHistoryScreen(api: ApiClient, token: String, partnerName: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<GameHistoryItem>() }
    var totals by remember { mutableStateOf(GameTotals()) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(token) {
        api.gameHistory(token).onSuccess { items.clear(); items.addAll(it.items); totals = it.totals; hasMore = it.hasMore; error = "" }
            .onFailure { if (it is CancellationException) throw it; error = it.userMessage().ifEmpty { "?" } }
        loading = false
    }
    GamesHistoryContent(
        totals = totals, items = items, hasMore = hasMore, partnerName = partnerName, loading = loading, error = error, onBack = onBack,
        onMore = {
            loading = true
            scope.launch {
                api.gameHistory(token, before = items.lastOrNull()?.finishedAt).onSuccess { items.addAll(it.items); totals = it.totals; hasMore = it.hasMore; error = "" }
                    .onFailure { if (it is CancellationException) throw it; error = it.userMessage() }
                loading = false
            }
        }
    )
}
