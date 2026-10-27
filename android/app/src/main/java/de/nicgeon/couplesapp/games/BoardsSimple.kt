package de.nicgeon.couplesapp.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Der Stand „Du 3 : 2 Ben“ als Text (für die Spiele, die noch keine Münzen haben). */
@Composable
internal fun Scoreboard(mine: Int, theirs: Int, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = t(R.string.games_score_cd, mine, partnerName, theirs) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(t(R.string.common_du), style = MaterialTheme.typography.titleMedium, color = scheme.primary, fontWeight = FontWeight.Bold)
        Text("  $mine : $theirs  ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
        Text(partnerName, style = MaterialTheme.typography.titleMedium, color = scheme.tertiary, fontWeight = FontWeight.Bold)
    }
}

/** Die Siege der Reihe als Münzen unter dem Brett (aus dem Verlauf), mit einer Zeile, was sie zählen. */
@Composable
private fun SeriesTokens(c: GameCtx, kind: GameKind) {
    val series = c.series ?: return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScoreTokens(series.first, series.second, c.partnerName, kind.tone, size = 52.dp)
        Text(t(R.string.games_series_caption), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Eine kleine farbige Marke, etwa das X oder O, das ich spiele. */
@Composable
private fun MarkChip(text: String, color: Color) {
    Text(text, color = onColorFor(color), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.background(color, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp).clearAndSetSemantics { })
}

// ------------------------------------------------------------------ Tic-Tac-Toe

/** Tic-Tac-Toe: das Brett auf einer Karte in Violett, X in Rosé, O in Honig. Neue Zeichen werden gezeichnet, die Gewinnreihe wird durchgezogen. */
@Composable
internal fun TicTacToeBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    val reduce = reduceMotion()
    val colors = GameKind.TICTACTOE.tone.cardColors()
    val xColor = LogoTone.ROSE.ink(dark)
    val oColor = LogoTone.HONEY.ink(dark)
    val board = c.state.ints("board").takeIf { it.size == 9 } ?: List(9) { 0 }
    val lineList = c.state.ints("line")
    val line = lineList.toSet()
    val last = c.state.int("last")
    val myMark = c.seat + 1
    val myLetter = if (c.seat == 0) "X" else "O"
    val plate = lerp(scheme.surface, colors.wash, 0.55f)
    val gridColor = lerp(plate, colors.edge, 0.45f)
    val sweep = remember { Animatable(if (lineList.isNotEmpty() || reduce) 1f else 0f) }
    LaunchedEffect(lineList.isNotEmpty()) { if (lineList.isNotEmpty() && sweep.value < 1f) sweep.animateTo(1f, tween(460, easing = LinearOutSlowInEasing)) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GameCardFrame(GameKind.TICTACTOE, padding = PaddingValues(horizontal = 10.dp, vertical = 26.dp)) {
            Row(
                Modifier.semantics(mergeDescendants = true) { contentDescription = t(R.string.games_ttt_you, myLetter) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(t(R.string.games_ttt_you, "").trim(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                MarkChip(myLetter, if (c.seat == 0) xColor else oColor)
            }
            Spacer12()
            Box(Modifier.widthIn(max = 318.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(plate)) {
                Canvas(Modifier.matchParentSize()) {
                    val cell = size.width / 3f
                    val inset = 16.dp.toPx()
                    for (k in 1..2) {
                        drawLine(gridColor, Offset(k * cell, inset), Offset(k * cell, size.height - inset), 4.dp.toPx(), StrokeCap.Round)
                        drawLine(gridColor, Offset(inset, k * cell), Offset(size.width - inset, k * cell), 4.dp.toPx(), StrokeCap.Round)
                    }
                }
                Column(Modifier.matchParentSize()) {
                    for (row in 0..2) Row(Modifier.weight(1f).fillMaxWidth()) {
                        for (col in 0..2) {
                            val i = row * 3 + col
                            TttCell(
                                board[i], i in line, i == last, enabled = board[i] == 0 && c.myTurn && c.game.isActive, index = i, xColor = xColor, oColor = oColor,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) { c.send(move("cell" to i)) }
                        }
                    }
                }
                if (lineList.size >= 2) Canvas(Modifier.matchParentSize().clearAndSetSemantics { }) {
                    val cell = size.width / 3f
                    fun centre(i: Int) = Offset((i % 3) * cell + cell / 2f, (i / 3) * cell + cell / 2f)
                    val a = centre(lineList.first())
                    val b = centre(lineList.last())
                    drawLine(colors.edge.copy(alpha = 0.9f), a, Offset(a.x + (b.x - a.x) * sweep.value, a.y + (b.y - a.y) * sweep.value), 12.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        SeriesTokens(c, GameKind.TICTACTOE)
        if (c.game.isFinished) ResultSeal(c, GameKind.TICTACTOE)
    }
}

@Composable
private fun Spacer12() = androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))

@Composable
private fun TttCell(value: Int, winning: Boolean, last: Boolean, enabled: Boolean, index: Int, xColor: Color, oColor: Color, modifier: Modifier, onClick: () -> Unit) {
    val colors = GameKind.TICTACTOE.tone.cardColors()
    val markName = when (value) { 1 -> "X"; 2 -> "O"; else -> t(R.string.games_cell_empty) }
    Box(
        modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = t(R.string.games_ttt_cell_cd, index + 1, markName) },
        contentAlignment = Alignment.Center
    ) {
        if (winning) Box(Modifier.fillMaxSize().padding(5.dp).background(colors.wash, RoundedCornerShape(14.dp)).border(2.5.dp, colors.edge, RoundedCornerShape(14.dp)))
        TttMark(value, xColor, oColor, Modifier.fillMaxSize().padding(22.dp))
        if (last) Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(10.dp).background(colors.edge, CircleShape).clearAndSetSemantics { })
    }
}

/** Ein Zeichen: X sind zwei Striche, O ein Kreis; ein neues wird in 0,34 s gezeichnet und federt dabei etwas auf (mit „Weniger Bewegung“ steht es sofort da). */
@Composable
private fun TttMark(value: Int, xColor: Color, oColor: Color, modifier: Modifier) {
    val reduce = reduceMotion()
    val p = remember { Animatable(if (value != 0 || reduce) 1f else 0f) }
    LaunchedEffect(value) {
        when {
            value == 0 -> p.snapTo(0f)
            reduce -> p.snapTo(1f)
            p.value < 1f -> p.animateTo(1f, tween(340, easing = CardMotion.Overshoot))
        }
    }
    if (value == 0) return
    Canvas(modifier.clearAndSetSemantics { }) {
        val progress = p.value.coerceIn(0f, 1f)
        val width = size.minDimension * 0.17f
        scale(0.65f + 0.35f * p.value, pivot = center) {
            if (value == 1) {
                val r = size.minDimension / 2f - width / 2f
                val first = (progress * 2f).coerceAtMost(1f)
                val second = (progress * 2f - 1f).coerceAtLeast(0f)
                val a = Offset(center.x - r, center.y - r)
                val b = Offset(center.x + r, center.y + r)
                drawLine(xColor, a, Offset(a.x + (b.x - a.x) * first, a.y + (b.y - a.y) * first), width, StrokeCap.Round)
                if (second > 0f) {
                    val c1 = Offset(center.x + r, center.y - r)
                    val c2 = Offset(center.x - r, center.y + r)
                    drawLine(xColor, c1, Offset(c1.x + (c2.x - c1.x) * second, c1.y + (c2.y - c1.y) * second), width, StrokeCap.Round)
                }
            } else {
                val r = size.minDimension / 2f - width / 2f
                drawArc(oColor, -90f, 360f * progress, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(width, cap = StrokeCap.Round))
            }
        }
    }
}

// ------------------------------------------------------------------ Vier gewinnt

/** Ein Stein fällt: schnell, wird immer schneller und federt unten kurz zurück. */
private val DropEasing = Easing { x ->
    if (x < 0.74f) { val u = x / 0.74f; u * u } else { val u = (x - 0.74f) / 0.26f; 1f - 0.09f * sin(u * PI.toFloat()) }
}

/**
 * Vier gewinnt: die Blende (Rand der Karte) hat Löcher, dahinter fallen die Steine. Rot (Rosé) wirft, wer eingeladen hat, Gelb (Honig) trägt einen Punkt,
 * damit man die Steine auch ohne Farben unterscheidet. Neue Steine fallen von oben ein; die Gewinnreihe bekommt einen Ring.
 */
@Composable
internal fun ConnectFourBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    val reduce = reduceMotion()
    val colors = GameKind.CONNECT4.tone.cardColors()
    val red = LogoTone.ROSE.ink(dark)
    val yellow = LogoTone.HONEY.ink(dark)
    val cols = 7
    val rows = 6
    val board = c.state.ints("board").takeIf { it.size == cols * rows } ?: List(cols * rows) { 0 }
    val line = c.state.ints("line").toSet()
    val last = c.state.int("last")
    val face = scheme.surface
    val scope = rememberCoroutineScope()
    val drops = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    var previous by remember { mutableStateOf<List<Int>?>(null) }
    LaunchedEffect(board) {
        val before = previous
        previous = board
        if (before == null || reduce) return@LaunchedEffect
        board.forEachIndexed { i, v ->
            if (v != 0 && before.getOrElse(i) { 0 } == 0) {
                val a = Animatable(0f)
                drops[i] = a
                scope.launch { a.animateTo(1f, tween(280 + 55 * (i / cols), easing = DropEasing)); drops.remove(i) }
            }
        }
    }
    val myColor = if (c.seat == 0) red else yellow

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GameCardFrame(GameKind.CONNECT4, padding = PaddingValues(horizontal = 8.dp, vertical = 26.dp)) {
            Row(
                Modifier.semantics(mergeDescendants = true) { contentDescription = t(R.string.games_c4_you, t(if (c.seat == 0) R.string.games_c4_red else R.string.games_c4_yellow)) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(t(R.string.games_c4_you, "").trim(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                MarkChip(t(if (c.seat == 0) R.string.games_c4_red else R.string.games_c4_yellow), myColor)
            }
            // Über jeder Spalte ein Pfeil, solange ich einwerfen darf
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                val cw = (maxWidth - 14.dp) / cols
                Row(Modifier.fillMaxWidth().padding(horizontal = 7.dp).height(26.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (col in 0 until cols) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (c.myTurn && c.game.isActive && board[col] == 0) Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = colors.edge, modifier = Modifier.size(18.dp))
                    }
                }
                Box(
                    Modifier.padding(top = 26.dp).fillMaxWidth().height(cw * rows + 14.dp).clip(RoundedCornerShape(20.dp)).background(face)
                ) {
                    Canvas(Modifier.matchParentSize().clearAndSetSemantics { }) {
                        val pad = 7.dp.toPx()
                        val cell = (size.width - 2 * pad) / cols
                        for (i in board.indices) {
                            val v = board[i]
                            if (v == 0) continue
                            val row = i / cols
                            val x = pad + (i % cols) * cell + cell / 2f
                            val drop = drops[i]?.value ?: 1f
                            val y = pad + row * cell + cell / 2f - (1f - drop) * (row + 1) * cell
                            drawCircle(if (v == 1) red else yellow, cell * 0.38f, Offset(x, y))
                            if (v == 2) drawCircle(Color.Black.copy(alpha = 0.22f), cell * 0.13f, Offset(x, y))
                        }
                    }
                    // Die Blende: Rand der Karte mit Löchern, durch die man die Steine sieht
                    Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.clearAndSetSemantics { }) {
                        val pad = 7.dp.toPx()
                        val cell = (size.width - 2 * pad) / cols
                        drawRoundRect(colors.edge, cornerRadius = CornerRadius(20.dp.toPx()))
                        for (i in board.indices) {
                            val x = pad + (i % cols) * cell + cell / 2f
                            val y = pad + (i / cols) * cell + cell / 2f
                            drawCircle(Color.Black, cell * 0.38f, Offset(x, y), blendMode = BlendMode.Clear)
                            drawCircle(colors.ink.copy(alpha = 0.35f), cell * 0.38f, Offset(x, y), style = Stroke(2.dp.toPx()))
                            if (i in line) drawCircle(colors.ink, cell * 0.46f, Offset(x, y), style = Stroke(3.5.dp.toPx()))
                            if (i == last && i !in line) drawCircle(colors.ink, cell * 0.1f, Offset(x, y))
                        }
                    }
                    Row(Modifier.matchParentSize().padding(horizontal = 7.dp)) {
                        for (col in 0 until cols) Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .clickable(enabled = board[col] == 0 && c.myTurn && c.game.isActive, role = Role.Button, onClick = { c.send(move("col" to col)) })
                                .semantics { contentDescription = t(R.string.games_c4_column_cd, col + 1) }
                        )
                    }
                }
            }
        }
        SeriesTokens(c, GameKind.CONNECT4)
        if (c.game.isFinished) ResultSeal(c, GameKind.CONNECT4)
    }
}

// ------------------------------------------------------------------ Memory

private fun symbolIcon(name: String): ImageVector = when (name) {
    "heart" -> Icons.Filled.Favorite
    "star" -> Icons.Filled.Star
    "moon" -> Icons.Filled.NightsStay
    "sun" -> Icons.Filled.WbSunny
    "flower" -> Icons.Filled.LocalFlorist
    "cat" -> Icons.Filled.Pets
    "cake" -> Icons.Filled.Cake
    else -> Icons.Filled.VpnKey
}

private fun symbolTone(name: String): LogoTone = when (name) {
    "heart" -> LogoTone.ROSE
    "star" -> LogoTone.HONEY
    "moon" -> LogoTone.DUSK
    "sun" -> LogoTone.EMBER
    "flower" -> LogoTone.PLUM
    "cat" -> LogoTone.TEAL
    "cake" -> LogoTone.ROSE
    else -> LogoTone.SAGE
}

private fun symbolName(name: String): Int = when (name) {
    "heart" -> R.string.games_symbol_heart
    "star" -> R.string.games_symbol_star
    "moon" -> R.string.games_symbol_moon
    "sun" -> R.string.games_symbol_sun
    "flower" -> R.string.games_symbol_flower
    "cat" -> R.string.games_symbol_cat
    "cake" -> R.string.games_symbol_cake
    else -> R.string.games_symbol_key
}

/**
 * Memory: Karten, die sich umdrehen (0,36 s, die Karte hebt sich dabei nicht ab, sie dreht sich um ihre Mitte), ein gefundenes Paar springt kurz auf und bekommt
 * einen grünen Rand, zwei Karten, die nicht passen, wackeln und bleiben rot umrandet, bis die nächste Person zieht. Die Punkte stehen als Münzen darüber.
 */
@Composable
internal fun MemoryBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val faces = c.state.arr("faces")?.map { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: List(16) { null }
    val matched = c.state.arr("matched")?.map { it.toString() == "true" } ?: List(faces.size) { false }
    val miss = c.state.ints("miss").toSet()
    val scores = c.state.ints("scores").takeIf { it.size == 2 } ?: listOf(0, 0)
    val photos = c.state.str("deckKind") == "photos"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScoreTokens(scores[c.seat], scores[1 - c.seat], c.partnerName, GameKind.MEMORY.tone)
        GameCardFrame(GameKind.MEMORY, padding = PaddingValues(horizontal = 10.dp, vertical = 26.dp)) {
            Text(
                if (photos) t(R.string.games_memory_photos) else t(R.string.games_memory_symbols), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer12()
            val perRow = 4
            Column(Modifier.widthIn(max = 340.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                faces.chunked(perRow).forEachIndexed { r, rowFaces ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowFaces.forEachIndexed { k, face ->
                            val i = r * perRow + k
                            MemoryCard(
                                i, face, found = matched.getOrElse(i) { false }, missed = i in miss, photos = photos, enabled = face == null && c.myTurn && c.game.isActive,
                                photo = c.photo, modifier = Modifier.weight(1f)
                            ) { c.send(move("i" to i)) }
                        }
                    }
                }
            }
        }
        if (c.game.isFinished) ResultSeal(c, GameKind.MEMORY)
    }
}

@Composable
private fun MemoryCard(
    index: Int, face: String?, found: Boolean, missed: Boolean, photos: Boolean, enabled: Boolean,
    photo: (@Composable (String, Modifier) -> Unit)?, modifier: Modifier, onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    val reduce = reduceMotion()
    val tone = GameKind.MEMORY.tone.cardColors()
    val up = face != null
    val rotation = remember { Animatable(if (up) 180f else 0f) }
    val pop = remember { Animatable(1f) }
    val shake = remember { Animatable(0f) }
    var seenFound by remember { mutableStateOf(found) }
    var seenMissed by remember { mutableStateOf(missed) }
    LaunchedEffect(up) {
        val target = if (up) 180f else 0f
        if (reduce) rotation.snapTo(target) else rotation.animateTo(target, tween(360, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(found) {
        if (found && !seenFound && !reduce) {
            delay(380)
            pop.animateTo(1.14f, tween(140, easing = LinearOutSlowInEasing))
            pop.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
        seenFound = found
    }
    LaunchedEffect(missed) {
        if (missed && !seenMissed && !reduce) {
            delay(380)
            for (x in listOf(6f, -6f, 5f, -4f, 0f)) shake.animateTo(x, tween(60))
        }
        seenMissed = missed
    }
    val symbol = face?.takeIf { !photos }
    val shape = RoundedCornerShape(14.dp)
    val sage = goodColor(dark)
    val bad = badColor(dark)
    Box(
        modifier.aspectRatio(0.8f)
            .graphicsLayer {
                rotationY = rotation.value
                cameraDistance = 12f * density
                scaleX = pop.value; scaleY = pop.value
                translationX = shake.value.dp.toPx()
                rotationZ = if (missed && up) -3f else 0f
            }
            .clip(shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = when {
                    face == null -> t(R.string.games_memory_card_hidden_cd, index + 1)
                    photos -> t(R.string.games_memory_card_photo_cd, index + 1)
                    else -> t(R.string.games_memory_card_cd, index + 1, t(symbolName(face)))
                }
            }
    ) {
        if (rotation.value < 90f) {
            // Rückseite: Tönung des Spiels, Punktmuster und das kleine Logo
            Box(Modifier.fillMaxSize().background(tone.wash, shape).border(3.dp, tone.edge, shape), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    var y = 10.dp.toPx()
                    while (y < size.height) {
                        var x = 10.dp.toPx()
                        while (x < size.width) { drawCircle(tone.edge.copy(alpha = 0.35f), 2.dp.toPx(), Offset(x, y)); x += 16.dp.toPx() }
                        y += 16.dp.toPx()
                    }
                }
                GameLogo(GameKind.MEMORY, 30.dp)
            }
        } else {
            // Vorderseite (gespiegelt, weil die Karte um 180° gedreht ist, deshalb noch einmal um 180° zurück)
            val border = when { missed -> bad; found -> sage; else -> tone.edge }
            val bg = when {
                missed -> if (dark) Color(0xFF4A2323) else Color(0xFFFBE3E1)
                found -> if (dark) Color(0xFF1F3A2B) else Color(0xFFDCEFE2)
                else -> scheme.surface
            }
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.background(bg, shape).border(3.dp, border, shape), contentAlignment = Alignment.Center) {
                when {
                    photos && face != null -> photo?.invoke(face, Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(10.dp))) ?: Box(Modifier.fillMaxSize().background(scheme.surfaceVariant))
                    symbol != null -> Icon(symbolIcon(symbol), contentDescription = null, tint = symbolTone(symbol).ink(dark), modifier = Modifier.fillMaxSize(0.52f))
                }
                if (found) Icon(Icons.Filled.Check, contentDescription = null, tint = sage, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp))
            }
        }
    }
}
