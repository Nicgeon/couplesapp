package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Ein Tipp des Wörter-Duells: das Wort (beim Gegner bis zum Ende „?????“) und je Buchstabe `c`, `p` oder `a`. */
data class WordleGuess(val word: String, val feedback: String)


/** Die Farben der Rückmeldung; zusätzlich steht ein Zeichen in der Kachel, damit sie auch ohne Farben lesbar ist. */
internal val WORDLE_GREEN = Color(0xFF3E8E5A)
internal val WORDLE_AMBER = Color(0xFFD9A21B)

/** Wörter-Duell: beide raten dasselbe Wort aus fünf Buchstaben, abwechselnd, jeder höchstens sechsmal. */
@Composable
internal fun WordleBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val length = c.state.int("length") ?: 5
    val maxGuesses = c.state.int("maxGuesses") ?: 6
    val mine = c.state.objs("mine").map { WordleGuess(it.str("w").orEmpty(), it.str("f").orEmpty()) }
    val theirs = c.state.objs("theirs").map { WordleGuess(it.str("w").orEmpty(), it.str("f").orEmpty()) }
    val target = c.state.str("target")
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t(R.string.games_wordle_hint, length, maxGuesses), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Column(Modifier.widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0 until maxGuesses) {
                val g = mine.getOrNull(row)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until length) WordleTile(g?.word?.getOrNull(col), g?.feedback?.getOrNull(col), Modifier.weight(1f))
                }
            }
        }
        if (target != null) {
            Surface(shape = MaterialTheme.shapes.large, color = scheme.secondaryContainer) {
                Text(t(R.string.games_wordle_target, target), style = MaterialTheme.typography.titleMedium, color = scheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
        if (c.game.isActive) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.filter { ch -> ch.isLetter() }.take(length).uppercase() }, singleLine = true, enabled = c.myTurn,
                label = { Text(t(R.string.games_wordle_input)) }, shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { c.send(move("word" to text)); text = "" }, enabled = c.myTurn && text.length == length, shape = CircleShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text(t(R.string.games_wordle_guess)) }
        }
        // Die Tipps des Gegners nur als Farben (die Wörter würden beim Raten helfen)
        if (theirs.isNotEmpty()) {
            Text(t(R.string.games_wordle_theirs, c.partnerName, theirs.size), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.semantics { contentDescription = t(R.string.games_wordle_theirs_cd, c.partnerName, theirs.size) }) {
                theirs.forEach { g ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.clearAndSetSemantics { }) {
                        g.feedback.forEach { f -> Box(Modifier.size(18.dp).background(feedbackColor(f), RoundedCornerShape(4.dp))) }
                    }
                }
            }
        }
    }
}

@Composable
private fun feedbackColor(f: Char): Color = when (f) { 'c' -> WORDLE_GREEN; 'p' -> WORDLE_AMBER; else -> MaterialTheme.colorScheme.surfaceVariant }

@Composable
private fun WordleTile(letter: Char?, feedback: Char?, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val filled = feedback != null && letter != null
    val bg = if (filled) feedbackColor(feedback!!) else scheme.surface
    val fg = if (filled && feedback != 'a') Color.White else scheme.onSurface
    val mark = when (feedback) { 'c' -> "✓"; 'p' -> "~"; else -> "" }
    Surface(
        shape = RoundedCornerShape(10.dp), color = bg, border = BorderStroke(1.dp, if (filled) bg else scheme.outlineVariant),
        modifier = modifier.aspectRatio(1f).semantics {
            contentDescription = if (!filled) t(R.string.games_wordle_tile_empty) else t(R.string.games_wordle_tile_cd, letter.toString(), t(when (feedback) { 'c' -> R.string.games_wordle_right; 'p' -> R.string.games_wordle_elsewhere; else -> R.string.games_wordle_absent }))
        }
    ) {
        Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
            Text(letter?.toString().orEmpty(), color = fg, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            if (mark.isNotEmpty()) Text(mark, color = fg, fontSize = 11.sp, modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 1.dp))
        }
    }
}
