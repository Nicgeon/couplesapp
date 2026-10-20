package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Meine Farbe und die des Partners: auf allen Brettern gleich, damit man sich nicht umgewöhnen muss. */
@Composable
internal fun mineColor(): Color = MaterialTheme.colorScheme.primary

@Composable
internal fun theirsColor(): Color = MaterialTheme.colorScheme.tertiary

/** Der Stand „Du 3 : 2 Ben“ über einem Brett. */
@Composable
internal fun Scoreboard(mine: Int, theirs: Int, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = t(R.string.games_score_cd, mine, partnerName, theirs) }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(t(R.string.common_du), style = MaterialTheme.typography.titleMedium, color = mineColor(), fontWeight = FontWeight.Bold)
        Text("  $mine : $theirs  ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
        Text(partnerName, style = MaterialTheme.typography.titleMedium, color = theirsColor(), fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------ Tic-Tac-Toe

@Composable
internal fun TicTacToeBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val board = c.state.ints("board").takeIf { it.size == 9 } ?: List(9) { 0 }
    val line = c.state.ints("line").toSet()
    val last = c.state.int("last")
    val myMark = c.seat + 1
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t(R.string.games_ttt_you, if (c.seat == 0) "X" else "O"), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).background(scheme.surfaceVariant, RoundedCornerShape(22.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0..2) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0..2) {
                    val i = row * 3 + col
                    TttCell(board[i], i in line, i == last, myMark, enabled = board[i] == 0 && c.myTurn, index = i, Modifier.weight(1f).fillMaxHeight()) { c.send(move("cell" to i)) }
                }
            }
        }
    }
}

@Composable
private fun TttCell(value: Int, winning: Boolean, last: Boolean, myMark: Int, enabled: Boolean, index: Int, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = if (value == myMark) mineColor() else theirsColor()
    val markName = when (value) { 1 -> "X"; 2 -> "O"; else -> t(R.string.games_cell_empty) }
    Surface(
        shape = RoundedCornerShape(16.dp), color = if (winning) scheme.primaryContainer else scheme.surface,
        border = if (last) BorderStroke(3.dp, color.copy(alpha = 0.6f)) else null,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = t(R.string.games_ttt_cell_cd, index + 1, markName) }
    ) {
        Canvas(Modifier.fillMaxSize().padding(22.dp)) {
            val stroke = Stroke(width = size.minDimension * 0.14f, cap = StrokeCap.Round)
            when (value) {
                1 -> {
                    drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke.width, StrokeCap.Round)
                }
                2 -> drawCircle(color, radius = size.minDimension / 2f - stroke.width / 2f, style = stroke)
            }
        }
    }
}

// ------------------------------------------------------------------ Vier gewinnt

@Composable
internal fun ConnectFourBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val cols = 7
    val rows = 6
    val board = c.state.ints("board").takeIf { it.size == cols * rows } ?: List(cols * rows) { 0 }
    val line = c.state.ints("line").toSet()
    val last = c.state.int("last")
    val myMark = c.seat + 1
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t(R.string.games_c4_hint), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().background(scheme.secondaryContainer, RoundedCornerShape(20.dp)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (col in 0 until cols) {
                val full = board[col] != 0
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(enabled = !full && c.myTurn, role = Role.Button, onClick = { c.send(move("col" to col)) })
                        .semantics { contentDescription = t(R.string.games_c4_column_cd, col + 1) },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (row in 0 until rows) {
                        val i = row * cols + col
                        val v = board[i]
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(
                                when (v) { 0 -> scheme.surface; myMark -> mineColor(); else -> theirsColor() }
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Mein Stein ist voll, der des Partners trägt einen Punkt: man erkennt ihn auch ohne Farben
                            if (v != 0 && v != myMark) Box(Modifier.fillMaxSize(0.34f).clip(CircleShape).background(scheme.secondaryContainer))
                            // Die Gewinnreihe leuchtet hell, der zuletzt eingeworfene Stein trägt einen hellen Punkt
                            if (i in line) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.4f), CircleShape))
                            else if (i == last) Box(Modifier.fillMaxSize(0.2f).clip(CircleShape).background(Color.White.copy(alpha = 0.8f)))
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Memory

private fun symbolIcon(name: String): ImageVector = when (name) {
    "heart" -> Icons.Outlined.Favorite
    "star" -> Icons.Outlined.Star
    "moon" -> Icons.Outlined.NightsStay
    "sun" -> Icons.Outlined.WbSunny
    "flower" -> Icons.Outlined.LocalFlorist
    "cat" -> Icons.Outlined.Pets
    "cake" -> Icons.Outlined.Cake
    else -> Icons.Outlined.VpnKey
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

@Composable
internal fun MemoryBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val faces = c.state.arr("faces")?.map { (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content } ?: List(16) { null }
    val matched = c.state.arr("matched")?.map { it.toString() == "true" } ?: List(faces.size) { false }
    val miss = c.state.ints("miss").toSet()
    val open = c.state.ints("open").toSet()
    val scores = c.state.ints("scores").takeIf { it.size == 2 } ?: listOf(0, 0)
    val photos = c.state.str("deckKind") == "photos"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Scoreboard(scores[c.seat], scores[1 - c.seat], c.partnerName)
        Text(
            if (photos) t(R.string.games_memory_photos) else t(R.string.games_memory_symbols), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
        )
        val perRow = 4
        Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            faces.chunked(perRow).forEachIndexed { r, rowFaces ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowFaces.forEachIndexed { k, face ->
                        val i = r * perRow + k
                        val up = face != null
                        val found = matched.getOrElse(i) { false }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (up) scheme.surface else scheme.primary,
                            border = BorderStroke(if (i in miss || i in open) 3.dp else 1.dp, if (i in miss) scheme.error else if (i in open) scheme.tertiary else if (found) scheme.primary else scheme.outlineVariant),
                            modifier = Modifier.weight(1f).aspectRatio(0.8f).clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !up && c.myTurn, role = Role.Button, onClick = { c.send(move("i" to i)) })
                                .semantics {
                                    contentDescription = when {
                                        !up -> t(R.string.games_memory_card_hidden_cd, i + 1)
                                        photos -> t(R.string.games_memory_card_photo_cd, i + 1)
                                        else -> t(R.string.games_memory_card_cd, i + 1, t(symbolName(face!!)))
                                    }
                                }
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                when {
                                    !up -> Text("?", style = MaterialTheme.typography.headlineMedium, color = scheme.onPrimary, fontWeight = FontWeight.ExtraBold)
                                    photos -> c.photo?.invoke(face!!, Modifier.fillMaxSize()) ?: Box(Modifier.fillMaxSize().background(scheme.surfaceVariant))
                                    else -> Icon(symbolIcon(face!!), contentDescription = null, tint = if (found) scheme.outline else scheme.primary, modifier = Modifier.fillMaxSize(0.55f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
