package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import kotlinx.serialization.json.JsonObject

/** Eine Frage des Spiels: der Text und die Antworten. */
internal data class KnowQuestion(val prompt: String, val options: List<String>)

internal fun knowQuestions(state: JsonObject): List<KnowQuestion> =
    state.objs("qs").map { q -> KnowQuestion(q.str("p").orEmpty(), q.strings("o")) }

/** Punkte einer Person: wie oft ihr Tipp zur Antwort der anderen passt (dieselbe Zählung wie auf dem Server). */
internal fun knowScore(guess: List<Int>, otherOwn: List<Int>): Int = guess.indices.count { guess[it] == otherOwn.getOrNull(it) }

/** Wer kennt wen besser?: sechs Fragen, jede Person antwortet für sich und tippt, was die andere antwortet; erst wenn beide fertig sind, wird aufgedeckt. */
@Composable
internal fun KnowMeBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val qs = knowQuestions(c.state)
    val mine = c.state.obj("mine")
    val theirs = c.state.obj("theirs")
    val submitted = c.state.arr("submitted")?.map { it.toString() == "true" } ?: listOf(false, false)
    var own by rememberSaveable(qs.size) { mutableStateOf(List(qs.size) { -1 }) }
    var guess by rememberSaveable(qs.size) { mutableStateOf(List(qs.size) { -1 }) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when {
            // Beide fertig: Auswertung
            mine != null && theirs != null -> {
                val scores = c.state.ints("scores").takeIf { it.size == 2 } ?: listOf(0, 0)
                Scoreboard(scores[c.seat], scores[1 - c.seat], c.partnerName)
                Text(t(R.string.games_know_result_hint, qs.size), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                qs.forEachIndexed { i, q ->
                    val myOwn = mine.ints("own").getOrNull(i) ?: -1; val myGuess = mine.ints("guess").getOrNull(i) ?: -1
                    val theirOwn = theirs.ints("own").getOrNull(i) ?: -1; val theirGuess = theirs.ints("guess").getOrNull(i) ?: -1
                    Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(q.prompt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            ResultLine(t(R.string.games_know_you_answered), q.options.getOrNull(myOwn).orEmpty(), c.partnerName, q.options.getOrNull(theirGuess).orEmpty(), theirGuess == myOwn)
                            ResultLine(t(R.string.games_know_they_answered, c.partnerName), q.options.getOrNull(theirOwn).orEmpty(), t(R.string.common_du), q.options.getOrNull(myGuess).orEmpty(), myGuess == theirOwn)
                        }
                    }
                }
            }
            // Ich habe geantwortet, der andere noch nicht
            mine != null -> {
                Text(t(R.string.games_know_waiting, c.partnerName), style = MaterialTheme.typography.titleMedium)
                Text(t(R.string.games_know_waiting_sub), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            // Ich bin dran: sechs Fragen mit je zwei Antworten
            else -> {
                Text(t(R.string.games_know_intro, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                if (submitted.getOrNull(1 - c.seat) == true) Text(t(R.string.games_know_partner_done, c.partnerName), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                qs.forEachIndexed { i, q ->
                    Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${i + 1}. ${q.prompt}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(t(R.string.games_know_mine), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                            OptionChips(q.options, own.getOrElse(i) { -1 }) { o -> own = own.toMutableList().also { it[i] = o } }
                            Text(t(R.string.games_know_theirs, c.partnerName), style = MaterialTheme.typography.labelLarge, color = scheme.tertiary)
                            OptionChips(q.options, guess.getOrElse(i) { -1 }) { o -> guess = guess.toMutableList().also { it[i] = o } }
                        }
                    }
                }
                Button(
                    onClick = { c.send(move("type" to "answer", "own" to own, "guess" to guess)) },
                    enabled = c.myTurn && qs.isNotEmpty() && own.all { it >= 0 } && guess.all { it >= 0 }, shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text(t(R.string.games_know_submit)) }
            }
        }
    }
}

@Composable
private fun OptionChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, text ->
            FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(text, modifier = Modifier.padding(vertical = 6.dp)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
        }
    }
}

/** Eine Zeile der Auswertung: wer was geantwortet hat und was die andere Person getippt hat, mit Haken. */
@Composable
private fun ResultLine(label: String, answer: String, guesser: String, guess: String, right: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$label  $answer", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(
            (if (right) "✓ " else "✗ ") + t(R.string.games_know_guess_line, guesser, guess),
            style = MaterialTheme.typography.bodySmall, color = if (right) scheme.primary else scheme.error
        )
    }
}
