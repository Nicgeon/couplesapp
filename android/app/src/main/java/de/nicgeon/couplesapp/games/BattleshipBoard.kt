package de.nicgeon.couplesapp.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import kotlin.random.Random

/** Schiffe versenken: erst die Flotte würfeln und „Bereit“ sagen, dann abwechselnd schießen (zielen, dann „Feuer!“). */
@Composable
internal fun BattleshipBoard(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val phase = c.state.str("phase") ?: "setup"
    val myShips = BattleshipRules.parse(c.state.arr("myShips"))
    val ready = c.state.arr("ready")?.map { it.toString() == "true" } ?: listOf(false, false)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (phase == "setup") {
            if (ready.getOrElse(c.seat) { false } && myShips != null) {
                Text(t(R.string.games_ship_wait_setup, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                SeaGrid(ships = myShips, myShots = emptyMap(), sunk = emptyList(), incoming = emptySet(), target = null, enabled = false, description = t(R.string.games_ship_my_fleet), modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth())
            } else {
                // Die Flotte liegt zuerst zufällig; man kann sie ziehen, drehen oder neu würfeln. Gespeichert wird sie als Zahlen, damit sie eine Drehung des Geräts übersteht
                var codes by rememberSaveable { mutableStateOf(ArrayList(BattleshipRules.encode(BattleshipRules.randomFleet(Random(Random.nextLong()))))) }
                val fleet = remember(codes) { BattleshipRules.decode(codes) }
                var shuffles by remember { mutableStateOf(0) }
                Text(t(R.string.games_ship_setup), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                FleetEditor(
                    ships = fleet, onChange = { codes = ArrayList(BattleshipRules.encode(it)) }, haptics = c.haptics, resetKey = shuffles,
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { codes = ArrayList(BattleshipRules.encode(BattleshipRules.randomFleet(Random(Random.nextLong())))); shuffles++; c.haptics.tick() },
                        shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                    ) { Text(t(R.string.games_ship_shuffle)) }
                    Button(onClick = { c.send(move("type" to "ready", "ships" to BattleshipRules.toJson(fleet))) }, enabled = !c.busy, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(t(R.string.games_ship_ready)) }
                }
            }
            return@Column
        }

        val shots = c.state.objs("myShots").mapNotNull { o -> o.int("cell")?.let { it to (o.bool("hit") == true) } }.toMap()
        val sunk = c.state.arr("sunk")?.let { BattleshipRules.parse(it) } ?: emptyList()
        val enemy = BattleshipRules.parse(c.state.arr("enemyShips"))
        val incoming = c.state.ints("theirShots").toSet()
        var target by remember { mutableStateOf<Int?>(null) }
        val hits = shots.values.count { it }

        Text(t(R.string.games_ship_enemy, c.partnerName), style = MaterialTheme.typography.titleMedium)
        SeaGrid(
            ships = enemy ?: sunk, myShots = shots, sunk = sunk, incoming = emptySet(), target = target, enabled = c.myTurn,
            description = t(R.string.games_ship_enemy_cd, c.partnerName, shots.size, hits, sunk.size, BattleshipRules.FLEET.size),
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()
        ) { cell -> if (cell !in shots) target = cell }
        if (c.game.isActive) {
            Text(
                t(R.string.games_ship_stats, hits, sunk.size, BattleshipRules.FLEET.size), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
            )
            Button(
                onClick = { target?.let { cell -> c.send(move("type" to "fire", "x" to cell % BattleshipRules.SIZE, "y" to cell / BattleshipRules.SIZE)); target = null } },
                enabled = c.myTurn && target != null && target !in shots, shape = CircleShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text(target?.let { t(R.string.games_ship_fire_at, BattleshipRules.cellName(it)) } ?: t(R.string.games_ship_fire)) }
        }
        Text(t(R.string.games_ship_mine), style = MaterialTheme.typography.titleMedium)
        SeaGrid(
            ships = myShips ?: emptyList(), myShots = emptyMap(), sunk = emptyList(), incoming = incoming, target = null, enabled = false,
            description = t(R.string.games_ship_my_fleet_cd, incoming.size), modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth()
        )
    }
}

/**
 * Ein Feld aus 10 × 10 Kästchen. [ships] sind meine (oder, am Ende, die aufgedeckten) Schiffe, [myShots] meine Schüsse (Feld → Treffer?),
 * [sunk] die versenkten Schiffe des Gegners, [incoming] die Schüsse des Gegners auf mein Feld. Tippen wählt ein Kästchen ([onTap]), solange [enabled].
 */
@Composable
internal fun SeaGrid(
    ships: List<Ship>, myShots: Map<Int, Boolean>, sunk: List<Ship>, incoming: Set<Int>, target: Int?, enabled: Boolean, description: String,
    modifier: Modifier = Modifier, selected: Ship? = null, ghost: Ship? = null, ghostOk: Boolean = true, onTap: (Int) -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    // Meer und Schiffe haben eigene Töne (blau und grau), damit man sie in jedem Thema gut unterscheidet; ein Treffer ist rot, Wasser ein heller Punkt
    val dark = de.nicgeon.couplesapp.core.theme.CouplesTheme.extras.isDark
    val water = if (dark) Color(0xFF21395C) else Color(0xFFD3E6F8)
    val line = if (dark) Color(0xFF35557F) else Color(0xFFA9C7E8)
    val shipColor = if (dark) Color(0xFF9DB6D6) else Color(0xFF4F6A8A)
    val hitColor = Color(0xFFE0524D)
    val shipCells = remember(ships) { ships.flatMap { it.cells }.toSet() }
    val sunkCells = remember(sunk) { sunk.flatMap { it.cells }.toSet() }
    Canvas(
        modifier.aspectRatio(1f).clipToBounds().semantics { contentDescription = description }
            .pointerInput(enabled) { if (enabled) detectTapGestures { off ->
                val cell = size.width / BattleshipRules.SIZE.toFloat()
                val x = (off.x / cell).toInt().coerceIn(0, BattleshipRules.SIZE - 1)
                val y = (off.y / cell).toInt().coerceIn(0, BattleshipRules.SIZE - 1)
                onTap(y * BattleshipRules.SIZE + x)
            } }
    ) {
        val n = BattleshipRules.SIZE
        val cell = size.width / n
        drawRoundRect(water, cornerRadius = CornerRadius(12.dp.toPx()))
        for (i in 0 until n * n) {
            val x = (i % n) * cell
            val y = (i / n) * cell
            val isShip = i in shipCells
            if (isShip) drawRoundRect(shipColor, Offset(x + cell * 0.08f, y + cell * 0.08f), Size(cell * 0.84f, cell * 0.84f), CornerRadius(cell * 0.2f))
            if (i in sunkCells) drawRoundRect(hitColor, Offset(x + cell * 0.08f, y + cell * 0.08f), Size(cell * 0.84f, cell * 0.84f), CornerRadius(cell * 0.2f), style = Stroke(cell * 0.12f))
            val shot = myShots[i]
            if (shot == true) {
                drawCircle(hitColor, cell * 0.3f, Offset(x + cell / 2, y + cell / 2))
                drawLine(Color.White, Offset(x + cell * 0.32f, y + cell * 0.32f), Offset(x + cell * 0.68f, y + cell * 0.68f), cell * 0.1f)
                drawLine(Color.White, Offset(x + cell * 0.68f, y + cell * 0.32f), Offset(x + cell * 0.32f, y + cell * 0.68f), cell * 0.1f)
            } else if (shot == false) {
                drawCircle(Color.White.copy(alpha = 0.95f), cell * 0.12f, Offset(x + cell / 2, y + cell / 2))
            }
            if (i in incoming) {
                if (isShip) {
                    drawCircle(hitColor, cell * 0.3f, Offset(x + cell / 2, y + cell / 2))
                } else drawCircle(Color.White.copy(alpha = 0.95f), cell * 0.12f, Offset(x + cell / 2, y + cell / 2))
            }
        }
        for (k in 0..n) {
            drawLine(line, Offset(k * cell, 0f), Offset(k * cell, size.height), 1.dp.toPx())
            drawLine(line, Offset(0f, k * cell), Offset(size.width, k * cell), 1.dp.toPx())
        }
        // Beim Aufstellen: das gewählte Schiff mit Rahmen, beim Ziehen das Schiff an der neuen Stelle (Rahmen rot, wenn dort kein Platz ist)
        selected?.let { sh ->
            drawRoundRect(scheme.tertiary, Offset(sh.x * cell + 1.5.dp.toPx(), sh.y * cell + 1.5.dp.toPx()), shipBox(sh, cell, 3.dp.toPx()), CornerRadius(cell * 0.28f), style = Stroke(3.dp.toPx()))
        }
        ghost?.let { sh ->
            val box = shipBox(sh, cell, 4.dp.toPx())
            val at = Offset(sh.x * cell + 2.dp.toPx(), sh.y * cell + 2.dp.toPx())
            drawRoundRect(shipColor.copy(alpha = 0.7f), at, box, CornerRadius(cell * 0.28f))
            drawRoundRect(if (ghostOk) scheme.tertiary else hitColor, at, box, CornerRadius(cell * 0.28f), style = Stroke(3.dp.toPx()))
        }
        target?.let { t ->
            val x = (t % n) * cell; val y = (t / n) * cell
            drawRoundRect(scheme.tertiary, Offset(x + 2.dp.toPx(), y + 2.dp.toPx()), Size(cell - 4.dp.toPx(), cell - 4.dp.toPx()), CornerRadius(cell * 0.2f), style = Stroke(3.dp.toPx()))
        }
    }
}

/** Die Größe eines Schiffs als Rechteck ([cell] = Kästchen, [inset] = Rand ringsum). */
private fun shipBox(ship: Ship, cell: Float, inset: Float): Size =
    Size((if (ship.horizontal) ship.len else 1) * cell - inset, (if (ship.horizontal) 1 else ship.len) * cell - inset)
