package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Wahrheit oder Pflicht: ein Spiel ohne Sieger. Wer dran ist, wählt, bekommt eine Karte und sagt „erledigt“ oder überspringt (dreimal je Person). */
@Composable
internal fun TruthOrDareBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val phase = c.state.str("phase") ?: "choose"
    val card = c.state.obj("card")
    val done = c.state.ints("done").takeIf { it.size == 2 } ?: listOf(0, 0)
    val skips = c.state.ints("skips").takeIf { it.size == 2 } ?: listOf(0, 0)
    val maxSkips = c.state.int("maxSkips") ?: 3
    val last = c.state.obj("last")
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(t(R.string.games_td_counts, done[c.seat], c.partnerName, done[1 - c.seat]), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)

        if (phase == "choose" && c.game.isActive) {
            if (c.myTurn) {
                Text(t(R.string.games_td_choose), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { c.send(move("type" to "choose", "pick" to "truth")) }, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) { Text(t(R.string.games_td_truth), style = MaterialTheme.typography.titleMedium) }
                    Button(onClick = { c.send(move("type" to "choose", "pick" to "dare")) }, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) { Text(t(R.string.games_td_dare), style = MaterialTheme.typography.titleMedium) }
                }
            } else Text(t(R.string.games_td_wait_choose, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
        }
        if (phase == "do" && card != null) {
            val truth = card.str("type") == "truth"
            Surface(shape = MaterialTheme.shapes.extraLarge, color = if (truth) scheme.primaryContainer else scheme.tertiaryContainer, border = BorderStroke(2.dp, if (truth) scheme.primary else scheme.tertiary)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t(if (truth) R.string.games_td_truth else R.string.games_td_dare), style = MaterialTheme.typography.labelLarge, color = if (truth) scheme.onPrimaryContainer else scheme.onTertiaryContainer)
                    Text(card.str("text").orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = if (truth) scheme.onPrimaryContainer else scheme.onTertiaryContainer)
                }
            }
            if (c.myTurn) {
                Button(onClick = { c.send(move("type" to "done")) }, shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(t(R.string.games_td_done)) }
                OutlinedButton(onClick = { c.send(move("type" to "skip")) }, enabled = skips[c.seat] < maxSkips, shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(t(R.string.games_td_skip, maxSkips - skips[c.seat]))
                }
            } else Text(t(R.string.games_td_wait_do, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
        }
        last?.let { l ->
            val who = if (l.int("seat") == c.seat) t(R.string.common_du) else c.partnerName
            val skipped = l.bool("skipped") == true
            Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(t(if (skipped) R.string.games_td_last_skipped else R.string.games_td_last_done, who, t(if (l.str("type") == "truth") R.string.games_td_truth else R.string.games_td_dare)), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Text(l.str("text").orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
