package de.nicgeon.couplesapp.games

import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.ui.rememberAssistiveTech
import kotlin.random.Random

/**
 * Schiffe versenken auf einer Karte in Türkis: erst die Flotte aufstellen und „Bereit“ sagen, dann abwechselnd schießen (ein Tipp zielt, das Feld wird grün,
 * ein zweiter Tipp darauf feuert; wer trifft, schießt noch einmal). Neue Schüsse
 * erscheinen mit Bewegung (Treffer wachsen, Wasser wirft einen Ring), darüber steht für einen Augenblick „Treffer!“ oder „Versenkt!“; unter dem Feld zeigen
 * Chips, welche Schiffe schon unten liegen. Das Ende besiegelt das Siegel.
 */
@Composable
internal fun BattleshipBoard(c: GameCtx, aimPad: Boolean = rememberAssistiveTech(), initialTarget: Int? = null) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.BATTLESHIP
    val phase = c.state.str("phase") ?: "setup"
    val myShips = BattleshipRules.parse(c.state.arr("myShips"))
    val ready = c.state.arr("ready")?.map { it.toString() == "true" } ?: listOf(false, false)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (phase == "setup") {
            GameCardFrame(kind, padding = PaddingValues(horizontal = 12.dp, vertical = 26.dp)) {
                if (ready.getOrElse(c.seat) { false } && myShips != null) {
                    Text(t(R.string.games_ship_wait_setup, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    SeaGrid(ships = myShips, myShots = emptyMap(), sunk = emptyList(), incoming = emptySet(), target = null, enabled = false, description = t(R.string.games_ship_my_fleet), modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth())
                } else {
                    // Die Flotte liegt zuerst zufällig; man kann sie ziehen, drehen oder neu würfeln. Gespeichert wird sie als Zahlen, damit sie eine Drehung des Geräts übersteht
                    var codes by rememberSaveable { mutableStateOf(ArrayList(BattleshipRules.encode(BattleshipRules.randomFleet(Random(Random.nextLong()))))) }
                    val fleet = remember(codes) { BattleshipRules.decode(codes) }
                    var shuffles by remember { mutableStateOf(0) }
                    Text(t(R.string.games_ship_setup), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    FleetEditor(
                        ships = fleet, onChange = { codes = ArrayList(BattleshipRules.encode(it)) }, haptics = c.haptics, resetKey = shuffles,
                        modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        GhostButton(t(R.string.games_ship_shuffle), Modifier.weight(1f)) { codes = ArrayList(BattleshipRules.encode(BattleshipRules.randomFleet(Random(Random.nextLong())))); shuffles++; c.haptics.tick() }
                        ToneButton(t(R.string.games_ship_ready), kind.tone, Modifier.weight(1f), enabled = !c.busy) { c.send(move("type" to "ready", "ships" to BattleshipRules.toJson(fleet))) }
                    }
                }
            }
            return@Column
        }

        val myShotList = c.state.objs("myShots").mapNotNull { o -> o.int("cell")?.let { it to (o.bool("hit") == true) } }
        val shots = myShotList.toMap()
        val sunk = c.state.arr("sunk")?.let { BattleshipRules.parse(it) } ?: emptyList()
        val enemy = BattleshipRules.parse(c.state.arr("enemyShips"))
        val theirList = c.state.ints("theirShots")
        val incoming = theirList.toSet()
        // Der letzte Schuss auf jeder Seite bleibt mit einem Ring markiert (er kommt aus dem Stand des Servers, gilt also auch nach dem Wiederöffnen)
        val myLast = myShotList.lastOrNull()?.first
        val theirLast = theirList.lastOrNull()
        var target by remember { mutableStateOf(initialTarget) }
        val hits = shots.values.count { it }
        val fresh = rememberFreshProgress(shots.keys)
        val freshIncoming = rememberFreshProgress(incoming)
        val callout = rememberShotCallout(shots, sunk.size)
        val myShipCells = remember(myShips) { myShips?.flatMap { it.cells }?.toSet() ?: emptySet() }
        val theirHits = incoming.count { it in myShipCells }
        val afloat = myShips?.count { ship -> !ship.cells.all { it in incoming } } ?: BattleshipRules.FLEET.size
        val sunkCells = remember(sunk) { sunk.flatMap { it.cells }.toSet() }
        // Beim Warten tauscht das Feld: die eigene Flotte groß, darauf die Schüsse des anderen in diesem Zug nummeriert
        val waiting = c.game.isActive && !c.myTurn
        val theirTurn = BattleshipRules.turnShots(theirList, myShipCells, ongoing = waiting)
        val streak = BattleshipRules.trailingHits(myShotList.map { it.second })

        // Mit Bedienhilfe beginnt das Zielen von selbst beim letzten Schuss; „Feuer!“ sagt dann, wohin es geht
        val aiming = aimPad && c.game.isActive
        LaunchedEffect(aiming, c.myTurn, target, shots.keys) { if (aiming && c.myTurn && target == null) target = BattleshipRules.nearFree(shots.keys, myLast) }
        val armed = target?.takeIf { c.myTurn && c.game.isActive && it !in shots }
        val fire = { cell: Int -> c.send(move("type" to "fire", "x" to cell % BattleshipRules.SIZE, "y" to cell / BattleshipRules.SIZE)); target = null }
        // Mein letzter Schuss war ein Treffer und ich bin noch dran: der Zusatzschuss
        val again = c.myTurn && c.game.isActive && streak > 0
        val enemyDescription = t(R.string.games_ship_enemy_cd, c.partnerName, shots.size, hits, sunk.size, BattleshipRules.FLEET.size) + shotReport(
            shots.filterValues { it }.keys, shots.filterValues { !it }.keys, R.string.games_ship_enemy_hits, R.string.games_ship_enemy_misses
        ) + (myLast?.let { " " + t(R.string.games_ship_last_cd, BattleshipRules.cellName(it)) } ?: "")
        val fleetDescription = t(R.string.games_ship_my_fleet_cd, incoming.size) + shotReport(
            incoming.filter { it in myShipCells }.toSet(), incoming.filter { it !in myShipCells }.toSet(), R.string.games_ship_my_hits, R.string.games_ship_my_misses
        )
        val turnReport = theirTurn.joinToString(", ") { cell -> t(if (cell in myShipCells) R.string.games_ship_shot_hit else R.string.games_ship_shot_miss, BattleshipRules.cellName(cell)) }

        if (c.game.isFinished) ResultSeal(c, kind)
        if (waiting) {
            GameCardFrame(kind, padding = PaddingValues(horizontal = 10.dp, vertical = 26.dp)) {
                Text(
                    if (theirTurn.isEmpty()) t(R.string.games_ship_their_aiming, c.partnerName)
                    else t(R.string.games_ship_their_turn, c.partnerName, tPlural(R.plurals.games_ship_shots, theirTurn.size), tPlural(R.plurals.games_ship_hits, theirTurn.count { it in myShipCells })),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                Spacer(Modifier.height(10.dp))
                SeaGrid(
                    ships = myShips ?: emptyList(), myShots = emptyMap(), sunk = emptyList(), incoming = incoming, target = null, enabled = false, last = theirLast,
                    labels = true, seq = theirTurn.withIndex().associate { (i, cell) -> cell to i + 1 },
                    description = fleetDescription + (if (turnReport.isEmpty()) "" else " " + t(R.string.games_ship_turn_cd, c.partnerName, turnReport)),
                    modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(), shotProgress = freshIncoming
                )
                if (theirTurn.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    TurnChips(theirTurn, myShipCells)
                }
            }
            GameCardFrame(kind, radius = 24.dp, padding = PaddingValues(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SeaGrid(
                        ships = enemy ?: sunk, myShots = shots, sunk = sunk, incoming = emptySet(), target = null, enabled = false, last = myLast,
                        description = enemyDescription, modifier = Modifier.width(150.dp), shotProgress = fresh
                    )
                    Column(Modifier.weight(1f)) {
                        Text(t(R.string.games_ship_enemy, c.partnerName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(t(R.string.games_ship_stats, hits, sunk.size, BattleshipRules.FLEET.size) + ". " + t(R.string.games_ship_big_on_turn), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
            }
            return@Column
        }
        GameCardFrame(kind, padding = PaddingValues(horizontal = 10.dp, vertical = 26.dp)) {
            // Über dem Feld steht, was der nächste Tipp tut: erst zielen, dann (am grünen Feld) feuern; nach einem Treffer die laufende Serie
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    when {
                        !c.game.isActive -> t(R.string.games_ship_enemy, c.partnerName)
                        armed != null && !aiming -> t(R.string.games_ship_armed, BattleshipRules.cellName(armed))
                        again -> t(R.string.games_ship_again)
                        aiming -> t(R.string.games_ship_hint_aim)
                        else -> t(R.string.games_ship_hint)
                    },
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = if (armed != null && !aiming) shipTargetInk() else scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false)
                )
                if (again && streak >= 2 && (armed == null || aiming)) ToneChip(t(R.string.games_ship_streak, streak), LogoTone.HONEY, filled = false)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.widthIn(max = 340.dp).fillMaxWidth()) {
                SeaGrid(
                    ships = enemy ?: sunk, myShots = shots, sunk = sunk, incoming = emptySet(), target = target, enabled = c.myTurn, last = myLast, labels = true,
                    description = enemyDescription, modifier = Modifier.fillMaxWidth(), shotProgress = fresh
                ) { cell ->
                    // Erster Tipp zielt (das Feld wird grün), ein zweiter Tipp auf dasselbe Feld feuert
                    if (cell in shots) return@SeaGrid
                    if (cell == armed) { if (!c.busy) fire(cell) } else { target = cell; c.haptics.tick() }
                }
                callout?.let { (text, id) -> ShotCallout(text, id, Modifier.align(Alignment.TopStart).padding(start = 26.dp, top = 22.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            FleetPips(sunk.map { it.len })
            if (aiming) {
                Spacer(Modifier.height(14.dp))
                val aim = target ?: BattleshipRules.nearFree(shots.keys, myLast)
                AimPad(aim, BattleshipRules.aimState(aim, shots, sunkCells), enabled = c.myTurn, onAim = { target = it })
                // Mit Bedienhilfe feuert ein Knopf direkt unter den Pfeilen (das Feld selbst ist für den Bildschirmleser nur ein Bild)
                Spacer(Modifier.height(12.dp))
                ToneButton(
                    armed?.let { t(R.string.games_ship_fire_at, BattleshipRules.cellName(it)) } ?: t(R.string.games_ship_fire), kind.tone, Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Send, enabled = armed != null && !c.busy, minHeight = 56.dp
                ) { armed?.let(fire) }
            }
        }
        GameCardFrame(kind, radius = 24.dp, padding = PaddingValues(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SeaGrid(
                    ships = myShips ?: emptyList(), myShots = emptyMap(), sunk = emptyList(), incoming = incoming, target = null, enabled = false, last = theirLast,
                    description = fleetDescription, modifier = Modifier.width(150.dp), shotProgress = freshIncoming
                )
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.games_ship_mine), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    // Was der andere im letzten Zug getroffen hat, steht hier, sobald ich wieder dran bin
                    if (c.game.isActive && turnReport.isNotEmpty()) {
                        Text(t(R.string.games_ship_their_last, c.partnerName, turnReport), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(t(R.string.games_ship_my_fleet_stats, theirHits, c.partnerName, afloat), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Die Schüsse des anderen in diesem Zug als Chips: Nummer, Feld, Treffer oder Wasser. */
@Composable
private fun TurnChips(cells: List<Int>, myShipCells: Set<Int>) {
    val scheme = MaterialTheme.colorScheme
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()
    ) {
        cells.forEachIndexed { i, cell ->
            val text = t(if (cell in myShipCells) R.string.games_ship_shot_hit else R.string.games_ship_shot_miss, BattleshipRules.cellName(cell))
            Row(
                Modifier.background(scheme.surfaceVariant, CircleShape).padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(20.dp).background(scheme.onSurface, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = scheme.surface, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                Text(text, color = scheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Der Zusatz für den Bildschirmleser am Feld: auf welchen Feldern (A1, B3 …) Treffer und Wasser liegen; leer, solange noch nichts gefallen ist. */
@Composable
private fun shotReport(hitCells: Set<Int>, missCells: Set<Int>, @androidx.annotation.StringRes hitsRes: Int, @androidx.annotation.StringRes missesRes: Int): String {
    fun names(cells: Set<Int>) = cells.sorted().joinToString(", ") { BattleshipRules.cellName(it) }
    val hits = if (hitCells.isEmpty()) "" else " " + t(hitsRes, names(hitCells))
    val misses = if (missCells.isEmpty()) "" else " " + t(missesRes, names(missCells))
    return hits + misses
}

/** Welche Meldung zu meinem letzten Schuss gehört: „Versenkt!“, wenn ein Schiff hinzugekommen ist, sonst „Treffer!“; nach dem ersten Laden, nie beim Öffnen. */
@Composable
private fun rememberShotCallout(shots: Map<Int, Boolean>, sunkCount: Int): Pair<String, Int>? {
    val reduce = reduceMotion()
    var previous by remember { mutableStateOf<Pair<Set<Int>, Int>?>(null) }
    var callout by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var id by remember { mutableStateOf(0) }
    val hitText = t(R.string.games_ship_hit_callout)
    val sunkText = t(R.string.games_ship_sunk_callout)
    LaunchedEffect(shots, sunkCount) {
        val before = previous
        previous = shots.keys to sunkCount
        if (before == null) return@LaunchedEffect
        val newCells = shots.keys - before.first
        val text = when {
            sunkCount > before.second -> sunkText
            newCells.any { shots[it] == true } -> hitText
            else -> null
        }
        if (text != null) {
            id++
            callout = text to id
            kotlinx.coroutines.delay(if (reduce) 2_000 else 1_600)
            if (callout?.second == id) callout = null
        }
    }
    return callout
}

/** Die Meldung über dem Feld: wächst kurz auf (mit „Weniger Bewegung“ steht sie ruhig da). */
@Composable
private fun ShotCallout(text: String, id: Int, modifier: Modifier = Modifier) {
    val reduce = reduceMotion()
    val grow = androidx.compose.runtime.remember(id) { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0.5f) }
    androidx.compose.runtime.LaunchedEffect(id) { if (!reduce) grow.animateTo(1f, androidx.compose.animation.core.tween(320, easing = CardMotion.Overshoot)) }
    Box(modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }.semantics { liveRegion = LiveRegionMode.Polite }) { ToneChip(text, LogoTone.EMBER) }
}

/** Die Flotte als Chips: je Schiff ein Symbol mit seiner Länge, versenkte voll in Glutfarbe und durchgekreuzt. */
@Composable
private fun FleetPips(sunkLengths: List<Int>) {
    val sunkCount = sunkLengths.size
    // Versenkt ist das Schiff mit der passenden Länge, nicht einfach das nächste von links (sonst stünde beim 2er der 5er durchgestrichen)
    val done = BattleshipRules.sunkPips(sunkLengths)
    val dark = de.nicgeon.couplesapp.core.theme.CouplesTheme.extras.isDark
    val scheme = MaterialTheme.colorScheme
    val fire = LogoTone.EMBER.ink(dark)
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = t(R.string.games_ship_fleet_cd, sunkCount, BattleshipRules.FLEET.size) },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BattleshipRules.FLEET.forEachIndexed { i, len ->
            val isDone = done[i]
            val bg = if (isDone) fire else scheme.surfaceVariant
            val fg = if (isDone) onColorFor(fire) else scheme.onSurfaceVariant
            Row(Modifier.background(bg, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Icons.Filled.DirectionsBoat, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
                Text(if (isDone) "$len \u2715" else "$len", color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Ein Feld aus 10 × 10 Kästchen. [ships] sind meine (oder, am Ende, die aufgedeckten) Schiffe, [myShots] meine Schüsse (Feld → Treffer?),
 * [sunk] die versenkten Schiffe des Gegners, [incoming] die Schüsse des Gegners auf mein Feld. Tippen wählt ein Kästchen ([onTap]), solange [enabled].
 */
@Composable
internal fun SeaGrid(
    ships: List<Ship>, myShots: Map<Int, Boolean>, sunk: List<Ship>, incoming: Set<Int>, target: Int?, enabled: Boolean, description: String,
    modifier: Modifier = Modifier, selected: Ship? = null, ghost: Ship? = null, ghostOk: Boolean = true, shotProgress: (Int) -> Float = { 1f }, last: Int? = null,
    labels: Boolean = false, seq: Map<Int, Int> = emptyMap(), onTap: (Int) -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    // Meer und Schiffe haben eigene Töne (blau und grau), damit man sie in jedem Thema gut unterscheidet; ein Treffer ist rot, Wasser ein heller Punkt
    val dark = de.nicgeon.couplesapp.core.theme.CouplesTheme.extras.isDark
    val water = if (dark) Color(0xFF21395C) else Color(0xFFD3E6F8)
    val line = if (dark) Color(0xFF35557F) else Color(0xFFA9C7E8)
    val shipColor = if (dark) Color(0xFF9DB6D6) else Color(0xFF4F6A8A)
    val hitColor = LogoTone.EMBER.ink(dark)
    val hitMark = onColorFor(hitColor)
    val shipCells = remember(ships) { ships.flatMap { it.cells }.toSet() }
    val sunkCells = remember(sunk) { sunk.flatMap { it.cells }.toSet() }
    val targetFill = if (dark) Color(0xFF6FD39A) else Color(0xFF2E9E5E)
    val targetRing = if (dark) Color(0xFFCFF0DA) else Color(0xFF24543A)
    val lastRing = if (dark) Color(0xFFFFE08A) else Color(0xFF8A5A00)
    val targetMark = onColorFor(targetFill)
    // Die Geste lebt länger als eine Komposition: ohne das sähe sie beim zweiten Tipp noch das Ziel von vorher (so feuerte der Doppeltipp nie)
    val currentOnTap by androidx.compose.runtime.rememberUpdatedState(onTap)
    // Koordinaten am Rand (A–J oben, 1–10 links), damit man über Felder reden kann; der Rand wächst mit der Schrift
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant)
    val seqStyle = androidx.compose.ui.text.TextStyle(fontWeight = FontWeight.ExtraBold, color = scheme.surface)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val inset = if (!labels) 0f else with(density) { maxOf(16.dp.toPx(), measurer.measure("10", labelStyle).size.width + 5.dp.toPx()) }
    Canvas(
        modifier.aspectRatio(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).semantics { contentDescription = description }
            .pointerInput(enabled, inset) { if (enabled) detectTapGestures { off ->
                val cell = (size.width - inset) / BattleshipRules.SIZE.toFloat()
                if (off.x < inset || off.y < inset) return@detectTapGestures
                val x = ((off.x - inset) / cell).toInt().coerceIn(0, BattleshipRules.SIZE - 1)
                val y = ((off.y - inset) / cell).toInt().coerceIn(0, BattleshipRules.SIZE - 1)
                currentOnTap(y * BattleshipRules.SIZE + x)
            } }
    ) {
        val n = BattleshipRules.SIZE
        val g = size.width - inset
        val cell = g / n
        if (labels) for (k in 0 until n) {
            val col = measurer.measure(BattleshipRules.columnName(k), labelStyle)
            drawText(col, topLeft = Offset(inset + k * cell + (cell - col.size.width) / 2, (inset - col.size.height) / 2))
            val row = measurer.measure("${k + 1}", labelStyle)
            drawText(row, topLeft = Offset((inset - row.size.width) / 2, inset + k * cell + (cell - row.size.height) / 2))
        }
        translate(inset, inset) {
        drawRoundRect(water, size = Size(g, g), cornerRadius = CornerRadius(12.dp.toPx()))
        for (i in 0 until n * n) {
            val x = (i % n) * cell
            val y = (i / n) * cell
            val isShip = i in shipCells
            if (isShip) drawRoundRect(shipColor, Offset(x + cell * 0.08f, y + cell * 0.08f), Size(cell * 0.84f, cell * 0.84f), CornerRadius(cell * 0.2f))
            if (i in sunkCells) drawRoundRect(hitColor, Offset(x + cell * 0.08f, y + cell * 0.08f), Size(cell * 0.84f, cell * 0.84f), CornerRadius(cell * 0.2f), style = Stroke(cell * 0.12f))
            val shot = myShots[i]
            val pr = shotProgress(i).coerceAtLeast(0f)
            if (shot == true) {
                drawCircle(hitColor, cell * 0.3f * pr, Offset(x + cell / 2, y + cell / 2))
                val m = hitMark.copy(alpha = pr.coerceIn(0f, 1f))
                drawLine(m, Offset(x + cell * 0.32f, y + cell * 0.32f), Offset(x + cell * 0.68f, y + cell * 0.68f), cell * 0.1f)
                drawLine(m, Offset(x + cell * 0.68f, y + cell * 0.32f), Offset(x + cell * 0.32f, y + cell * 0.68f), cell * 0.1f)
            } else if (shot == false) {
                drawMiss(x, y, cell, pr, line)
            }
            if (i in incoming) {
                if (isShip) {
                    // Treffer auf meine Flotte: derselbe Kreis mit Kreuz wie meine Treffer, damit man sie auch im großen Feld sofort sieht
                    drawCircle(hitColor, cell * 0.3f * pr, Offset(x + cell / 2, y + cell / 2))
                    val m = hitMark.copy(alpha = pr.coerceIn(0f, 1f))
                    drawLine(m, Offset(x + cell * 0.32f, y + cell * 0.32f), Offset(x + cell * 0.68f, y + cell * 0.68f), cell * 0.1f)
                    drawLine(m, Offset(x + cell * 0.68f, y + cell * 0.32f), Offset(x + cell * 0.32f, y + cell * 0.68f), cell * 0.1f)
                } else drawMiss(x, y, cell, pr, line)
            }
        }
        for (k in 0..n) {
            drawLine(line, Offset(k * cell, 0f), Offset(k * cell, g), 1.dp.toPx())
            drawLine(line, Offset(0f, k * cell), Offset(g, k * cell), 1.dp.toPx())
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
        // Der letzte Schuss: ein ruhiger Ring um das Kästchen, damit man weiß, wo man zuletzt war
        last?.let { l ->
            val x = (l % n) * cell; val y = (l / n) * cell
            drawRoundRect(lastRing, Offset(x + 1.dp.toPx(), y + 1.dp.toPx()), Size(cell - 2.dp.toPx(), cell - 2.dp.toPx()), CornerRadius(cell * 0.24f), style = Stroke(2.dp.toPx()))
        }
        // Das Ziel leuchtet grün (ruhig, ohne Blinken), mit Fadenkreuz in der Mitte
        target?.let { t ->
            val x = (t % n) * cell; val y = (t / n) * cell
            drawRoundRect(targetFill, Offset(x + 1.5.dp.toPx(), y + 1.5.dp.toPx()), Size(cell - 3.dp.toPx(), cell - 3.dp.toPx()), CornerRadius(cell * 0.2f))
            drawRoundRect(targetRing, Offset(x + 1.5.dp.toPx(), y + 1.5.dp.toPx()), Size(cell - 3.dp.toPx(), cell - 3.dp.toPx()), CornerRadius(cell * 0.2f), style = Stroke(2.5.dp.toPx()))
            val c = Offset(x + cell / 2, y + cell / 2)
            drawCircle(targetMark, cell * 0.2f, c, style = Stroke(cell * 0.07f))
            drawLine(targetMark, Offset(c.x - cell * 0.32f, c.y), Offset(c.x + cell * 0.32f, c.y), cell * 0.07f)
            drawLine(targetMark, Offset(c.x, c.y - cell * 0.32f), Offset(c.x, c.y + cell * 0.32f), cell * 0.07f)
        }
        // Die Schüsse des anderen in diesem Zug, nummeriert (kleine Marke oben rechts im Kästchen)
        seq.forEach { (cellIdx, number) ->
            val centre = Offset((cellIdx % n) * cell + cell * 0.8f, (cellIdx / n) * cell + cell * 0.2f)
            drawCircle(scheme.onSurface, cell * 0.21f, centre)
            val txt = measurer.measure("$number", seqStyle.copy(fontSize = with(density) { (cell * 0.26f).toSp() }))
            drawText(txt, topLeft = Offset(centre.x - txt.size.width / 2f, centre.y - txt.size.height / 2f))
        }
        }
    }
}

/** Die Schrift für „Noch einmal tippen“: dasselbe Grün wie das Ziel, in einem Ton, der auf der Karte gut lesbar ist. */
@Composable
private fun shipTargetInk(): Color = if (de.nicgeon.couplesapp.core.theme.CouplesTheme.extras.isDark) LogoTone.SAGE.ink(true) else Color(0xFF2B5E41)

/** Ein Fehlschuss: ein heller Punkt, und beim Einschlagen läuft ein Ring nach außen (verblasst dabei). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiss(x: Float, y: Float, cell: Float, progress: Float, ring: Color) {
    val centre = Offset(x + cell / 2, y + cell / 2)
    drawCircle(Color.White.copy(alpha = 0.95f), cell * 0.12f, centre)
    if (progress < 1f) drawCircle(Color.White.copy(alpha = 0.8f * (1f - progress.coerceIn(0f, 1f))), cell * (0.12f + 0.4f * progress.coerceIn(0f, 1f)), centre, style = Stroke(cell * 0.06f))
}

/** Die Größe eines Schiffs als Rechteck ([cell] = Kästchen, [inset] = Rand ringsum). */
private fun shipBox(ship: Ship, cell: Float, inset: Float): Size =
    Size((if (ship.horizontal) ship.len else 1) * cell - inset, (if (ship.horizontal) 1 else ship.len) * cell - inset)
