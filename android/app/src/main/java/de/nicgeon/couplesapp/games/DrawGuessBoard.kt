package de.nicgeon.couplesapp.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.serialization.json.JsonObject

private val DRAW_TONE = LogoTone.HONEY

/**
 * Zeichnen und Raten: vier Runden, abwechselnd; Wort wählen, auf 16 × 16 Pixeln zeichnen, die andere Person rät in drei Versuchen. Alles außer dem Zeichnen
 * selbst sitzt auf einer Karte in Honigfarbe; das Zeichnen hat den Fokus-Modus ([DrawFocusScreen], im [GameScreen] ohne Rahmen).
 */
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

    // Wenn eine Runde zu Ende gegangen ist, steigen die Punkte an den Münzen auf (beim ersten Laden nicht)
    val lastKey = last?.let { it.str("word").orEmpty() + "|" + round }
    var seen by remember { mutableStateOf(lastKey) }
    var pops by remember { mutableStateOf<Pair<DeltaPop?, DeltaPop?>>(null to null) }
    var popId by remember { mutableIntStateOf(0) }
    LaunchedEffect(lastKey) {
        if (lastKey == seen) return@LaunchedEffect
        seen = lastKey
        val l = last ?: return@LaunchedEffect
        val (mine, theirs) = drawDeltas(l.bool("solved") == true, l.strings("guesses").size, l.int("drawer") ?: 0, c.seat, maxGuesses)
        popId += 2
        pops = (if (mine > 0) DeltaPop(mine, popId) else null) to (if (theirs > 0) DeltaPop(theirs, popId + 1) else null)
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
            PointToken(t(R.string.common_du), scores[c.seat], DRAW_TONE, you = true, pop = pops.first)
            Text(":", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 22.dp))
            PointToken(c.partnerName, scores[1 - c.seat], DRAW_TONE, pop = pops.second)
        }
        if (phase != "over") ToneChip(t(R.string.games_draw_round, minOf(round + 1, rounds), rounds), DRAW_TONE, filled = false)

        when {
            phase == "over" -> OverCard(c, scores)
            phase == "pick" && iDraw -> PickCard(c)
            phase == "pick" -> WaitCard(t(R.string.games_draw_wait_pick, c.partnerName))
            phase == "draw" && iDraw -> DrawFocusScreen(c, onBack = {}, scroll = false)
            phase == "draw" -> WaitCard(t(R.string.games_draw_wait_draw, c.partnerName))
            phase == "guess" -> GuessArea(c, pixels, guesses, maxGuesses)
        }
        // Die letzte Runde bleibt sichtbar: das Wort, ob es erraten wurde, und das Bild
        last?.let { LastRound(it) }
    }
}

/** Eine ruhige Karte mit Symbol und einem Satz, solange die andere Person dran ist. */
@Composable
private fun WaitCard(text: String) {
    val colors = DRAW_TONE.cardColors()
    GameCardFrame(GameKind.DRAW, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp, vertical = 28.dp)) {
        Box(Modifier.size(64.dp).background(colors.wash, CircleShape).border(3.dp, colors.edge, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Brush, contentDescription = null, tint = colors.edge, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Drei Wörter zur Wahl, als breite Felder in der Farbe des Spiels. */
@Composable
private fun PickCard(c: GameCtx) {
    val colors = DRAW_TONE.cardColors()
    GameCardFrame(GameKind.DRAW, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 24.dp)) {
        Text(t(R.string.games_draw_pick), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.size(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            c.state.strings("choices").forEachIndexed { i, word ->
                val shape = CircleShape
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(colors.wash, shape).border(2.dp, colors.edge, shape)
                        .clickable(enabled = c.myTurn, role = Role.Button, onClick = { c.send(move("type" to "pick", "i" to i)) }),
                    contentAlignment = Alignment.Center
                ) { Text(word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            }
        }
    }
}

/** Raten: das Bild groß auf der Karte, darunter die falschen Tipps und das Feld. Wer gezeichnet hat, sieht sein Wort und wartet. */
@Composable
private fun GuessArea(c: GameCtx, pixels: String?, guesses: List<String>, maxGuesses: Int) {
    val scheme = MaterialTheme.colorScheme
    val iDraw = (c.state.int("drawer") ?: 0) == c.seat
    GameCardFrame(GameKind.DRAW, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 30.dp)) {
        Text(
            if (iDraw) t(R.string.games_draw_picture_yours) else t(R.string.games_draw_picture_by, c.partnerName),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant
        )
        Spacer(Modifier.size(10.dp))
        pixels?.let { PixelGrid(it, Modifier.widthIn(max = 300.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)), description = t(R.string.games_draw_picture_cd)) }
        if (iDraw) {
            Spacer(Modifier.size(10.dp))
            Text(t(R.string.games_draw_your_word, c.state.str("word").orEmpty()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
    }
    if (guesses.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        guesses.forEach { WrongChip(it) }
        Text(t(R.string.games_draw_try_of, minOf(guesses.size + 1, maxGuesses), maxGuesses), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
    if (iDraw) Text(t(R.string.games_draw_wait_guess, c.partnerName, maxGuesses - guesses.size), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
    else GuessInput(c, maxGuesses - guesses.size)
}

/** Ein falscher Tipp: roter Rand, kleines Kreuz. */
@Composable
private fun WrongChip(text: String) {
    val dark = CouplesTheme.extras.isDark
    val bad = badColor(dark)
    Row(
        Modifier.background(if (dark) Color(0xFF4A2323) else Color(0xFFFBE3E1), CircleShape).border(1.5.dp, bad, CircleShape).padding(start = 12.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text, fontSize = 14.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
        Icon(Icons.Filled.Close, contentDescription = null, tint = bad, modifier = Modifier.size(14.dp))
    }
}

/** Das Ende der Runde: das Wort, das Bild und ob es erraten wurde. */
@Composable
private fun LastRound(last: JsonObject) {
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    val solved = last.bool("solved") == true
    GameCardFrame(GameKind.DRAW, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 30.dp)) {
        Text(t(R.string.games_draw_word_was), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
        Text(last.str("word").orEmpty(), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        last.str("pixels")?.let {
            Spacer(Modifier.size(10.dp))
            PixelGrid(it, Modifier.widthIn(max = 200.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)), description = t(R.string.games_draw_picture_cd))
        }
        Spacer(Modifier.size(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (solved) Icons.Filled.Check else Icons.Filled.Close, contentDescription = null, tint = if (solved) goodColor(dark) else badColor(dark), modifier = Modifier.size(26.dp))
            Text(
                if (solved) t(R.string.games_draw_last_solved, last.strings("guesses").size) else t(R.string.games_draw_last_missed),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/** Das Ende des Spiels: das Siegel (mit Konfetti beim Sieg) auf der Karte. */
@Composable
private fun OverCard(c: GameCtx, scores: List<Int>) {
    val kind = when (c.game.result) { "win" -> SealKind.WIN; "lose" -> SealKind.LOSE; else -> SealKind.DRAW }
    GameCardFrame(GameKind.DRAW, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 34.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            GameSeal(kind, DRAW_TONE, t(resultText(c.game.result), c.partnerName), sub = t(R.string.games_score_cd, scores[c.seat], c.partnerName, scores[1 - c.seat]))
            if (kind == SealKind.WIN) ConfettiBurst(trigger = c.game.id, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
private fun GuessInput(c: GameCtx, left: Int) {
    val colors = DRAW_TONE.cardColors()
    var text by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(40) }, singleLine = true, enabled = c.myTurn,
            label = { Text(t(R.string.games_draw_guess_label, left)) }, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.edge, unfocusedBorderColor = colors.edge, focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth()
        )
        ToneButton(t(R.string.games_draw_guess), DRAW_TONE, Modifier.fillMaxWidth(), icon = Icons.Filled.Send, enabled = c.myTurn && text.isNotBlank()) {
            c.send(move("type" to "guess", "text" to text.trim())); text = ""
        }
    }
}

/**
 * Das Raster aus 16 × 16 Pixeln. Mit [editable] lässt es sich bemalen (tippen oder, wenn [dragPaints], ziehen; beim Ziehen werden Lücken zwischen zwei
 * Messpunkten mit einer Linie gefüllt), sonst nur ansehen. [outline] zeichnet den dünnen Rand; der Fokus-Modus legt einen eigenen darum.
 */
@Composable
internal fun PixelGrid(
    pixels: String, modifier: Modifier = Modifier, editable: Boolean = false, description: String, outline: Boolean = true, dragPaints: Boolean = true,
    onPaint: (Int) -> Unit = {}, onStrokeStart: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val grid = if (pixels.length == PixelArt.CELLS) pixels else PixelArt.blank()
    val paint by rememberUpdatedState(onPaint)
    val strokeStart by rememberUpdatedState(onStrokeStart)
    Canvas(
        modifier.aspectRatio(1f).semantics { contentDescription = description }
            .pointerInput(editable, dragPaints) {
                if (!editable) return@pointerInput
                fun cell(o: Offset): Int {
                    val w = size.width / PixelArt.SIZE.toFloat()
                    val x = (o.x / w).toInt().coerceIn(0, PixelArt.SIZE - 1)
                    val y = (o.y / w).toInt().coerceIn(0, PixelArt.SIZE - 1)
                    return y * PixelArt.SIZE + x
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    strokeStart()
                    var previous = cell(down.position)
                    paint(previous)
                    if (dragPaints) drag(down.id) { change ->
                        val now = cell(change.position)
                        if (now != previous) {
                            PixelArt.line(previous, now).drop(1).forEach { paint(it) }
                            previous = now
                        }
                        change.consume()
                    }
                }
            }
    ) {
        val w = size.width / PixelArt.SIZE
        for (i in 0 until PixelArt.CELLS) {
            drawRect(PixelArt.colorOf(grid[i]), Offset((i % PixelArt.SIZE) * w, (i / PixelArt.SIZE) * w), Size(w + 0.5f, w + 0.5f))
        }
        // Feines Gitter, damit man die Pixel beim Zeichnen trifft
        if (editable) for (k in 1 until PixelArt.SIZE) {
            drawLine(Color.Black.copy(alpha = 0.08f), Offset(k * w, 0f), Offset(k * w, size.height))
            drawLine(Color.Black.copy(alpha = 0.08f), Offset(0f, k * w), Offset(size.width, k * w))
        }
        if (outline) drawRect(scheme.outline, Offset.Zero, size, style = Stroke(2.dp.toPx()))
    }
}
