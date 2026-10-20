package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import kotlinx.serialization.json.JsonObject

/** Zeichnen und Raten: vier Runden, abwechselnd; Wort wählen, auf 16 × 16 Pixeln zeichnen, die andere Person rät in drei Versuchen. */
@Composable
internal fun DrawGuessBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val phase = c.state.str("phase") ?: "pick"
    val round = c.state.int("round") ?: 0
    val rounds = c.state.int("rounds") ?: 4
    val drawer = c.state.int("drawer") ?: 0
    val iDraw = drawer == c.seat
    val scores = c.state.ints("scores").takeIf { it.size == 2 } ?: listOf(0, 0)
    val last = c.state.obj("last")
    val pixels = c.state.str("pixels")
    val guesses = c.state.strings("guesses")
    val maxGuesses = c.state.int("maxGuesses") ?: 3
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Scoreboard(scores[c.seat], scores[1 - c.seat], c.partnerName)
        if (phase != "over") Text(t(R.string.games_draw_round, minOf(round + 1, rounds), rounds), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)

        when {
            phase == "pick" && iDraw -> {
                Text(t(R.string.games_draw_pick), style = MaterialTheme.typography.titleMedium)
                c.state.strings("choices").forEachIndexed { i, word ->
                    OutlinedButton(onClick = { c.send(move("type" to "pick", "i" to i)) }, enabled = c.myTurn, shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(word, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            phase == "pick" -> Text(t(R.string.games_draw_wait_pick, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            phase == "draw" && iDraw -> DrawEditor(c, c.state.str("word").orEmpty())
            phase == "draw" -> Text(t(R.string.games_draw_wait_draw, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            phase == "guess" -> {
                if (iDraw) Text(t(R.string.games_draw_your_word, c.state.str("word").orEmpty()), style = MaterialTheme.typography.titleMedium)
                pixels?.let { PixelGrid(it, Modifier.widthIn(max = 340.dp).fillMaxWidth(), description = t(R.string.games_draw_picture_cd)) }
                if (guesses.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    guesses.forEach { Text("✗  $it", style = MaterialTheme.typography.bodyLarge, color = scheme.error) }
                }
                if (iDraw) Text(t(R.string.games_draw_wait_guess, c.partnerName, maxGuesses - guesses.size), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                else GuessInput(c, maxGuesses - guesses.size)
            }
        }
        // Die letzte Runde bleibt sichtbar: das Wort, ob es erraten wurde, und das Bild
        last?.let { LastRound(it, c) }
    }
}

@Composable
private fun LastRound(last: JsonObject, c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val solved = last.bool("solved") == true
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t(R.string.games_draw_last_title), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            Text(last.str("word").orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(if (solved) t(R.string.games_draw_last_solved, last.strings("guesses").size) else t(R.string.games_draw_last_missed), style = MaterialTheme.typography.bodyMedium, color = if (solved) scheme.primary else scheme.error)
            last.str("pixels")?.let { PixelGrid(it, Modifier.widthIn(max = 200.dp).fillMaxWidth(), description = t(R.string.games_draw_picture_cd)) }
        }
    }
}

@Composable
private fun GuessInput(c: GameCtx, left: Int) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(40) }, singleLine = true, enabled = c.myTurn,
            label = { Text(t(R.string.games_draw_guess_label, left)) }, shape = MaterialTheme.shapes.medium,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { c.send(move("type" to "guess", "text" to text.trim())); text = "" }, enabled = c.myTurn && text.isNotBlank(), shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(t(R.string.games_draw_guess))
        }
    }
}

/** Das Zeichenblatt mit Palette: tippen oder ziehen malt, „Leeren“ beginnt neu, „Fertig“ schickt das Bild ab. */
@Composable
private fun DrawEditor(c: GameCtx, word: String) {
    var pixels by rememberSaveable { mutableStateOf(PixelArt.blank()) }
    var color by rememberSaveable { mutableStateOf('1') }
    Text(t(R.string.games_draw_your_word, word), style = MaterialTheme.typography.titleMedium)
    PixelGrid(
        pixels, Modifier.widthIn(max = 340.dp).fillMaxWidth(), editable = c.myTurn, description = t(R.string.games_draw_canvas_cd)
    ) { index -> pixels = PixelArt.paint(pixels, index, color) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        PALETTE.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ch ->
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(PixelArt.colorOf(ch))
                            .then(if (ch == color) Modifier.background(Color.Transparent) else Modifier)
                            .clickable(role = Role.RadioButton, onClick = { color = ch })
                            .semantics { contentDescription = t(if (ch == PixelArt.BLANK) R.string.games_draw_eraser else R.string.games_draw_color, PixelArt.DIGITS.indexOf(ch)) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (ch == color) Box(Modifier.size(20.dp).clip(CircleShape).background(if (ch == '1' || ch == '6' || ch == '7') Color.White else Color.Black))
                    }
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { pixels = PixelArt.blank() }, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(t(R.string.games_draw_clear)) }
        Button(
            onClick = { c.send(move("type" to "draw", "pixels" to pixels)) }, enabled = c.myTurn && PixelArt.isValid(pixels),
            shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 52.dp)
        ) { Text(t(R.string.games_draw_done)) }
    }
}

/** Das Raster aus 16 × 16 Pixeln. Mit [onPaint] lässt es sich bemalen (tippen oder ziehen), sonst nur ansehen. */
@Composable
internal fun PixelGrid(pixels: String, modifier: Modifier = Modifier, editable: Boolean = false, description: String, onPaint: (Int) -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    val grid = if (pixels.length == PixelArt.CELLS) pixels else PixelArt.blank()
    Canvas(
        modifier.aspectRatio(1f).semantics { contentDescription = description }
            .pointerInput(editable) {
                if (editable) {
                    fun cell(o: Offset): Int {
                        val w = size.width / PixelArt.SIZE.toFloat()
                        val x = (o.x / w).toInt().coerceIn(0, PixelArt.SIZE - 1)
                        val y = (o.y / w).toInt().coerceIn(0, PixelArt.SIZE - 1)
                        return y * PixelArt.SIZE + x
                    }
                    detectTapGestures { onPaint(cell(it)) }
                }
            }
            .pointerInput(editable) {
                if (editable) detectDragGestures(onDragStart = { }, onDrag = { change, _ ->
                    val w = size.width / PixelArt.SIZE.toFloat()
                    val x = (change.position.x / w).toInt().coerceIn(0, PixelArt.SIZE - 1)
                    val y = (change.position.y / w).toInt().coerceIn(0, PixelArt.SIZE - 1)
                    onPaint(y * PixelArt.SIZE + x)
                })
            }
    ) {
        val w = size.width / PixelArt.SIZE
        for (i in 0 until PixelArt.CELLS) {
            drawRect(PixelArt.colorOf(grid[i]), Offset((i % PixelArt.SIZE) * w, (i / PixelArt.SIZE) * w), Size(w + 0.5f, w + 0.5f))
        }
        // Feines Gitter und Rahmen, damit man die Pixel beim Zeichnen trifft
        if (editable) for (k in 1 until PixelArt.SIZE) {
            drawLine(Color.Black.copy(alpha = 0.08f), Offset(k * w, 0f), Offset(k * w, size.height))
            drawLine(Color.Black.copy(alpha = 0.08f), Offset(0f, k * w), Offset(size.width, k * w))
        }
        drawRect(scheme.outline, Offset.Zero, size, style = Stroke(2.dp.toPx()))
    }
}
