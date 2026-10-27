package de.nicgeon.couplesapp.games

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import kotlin.math.floor

/** Ein laufendes Ziehen: welches Schiff, wo man es gefasst hat (in Kästchen vom Kopf aus), und wo es gerade läge. */
private data class Drag(val index: Int, val grabX: Int, val grabY: Int, val candidate: Ship, val fits: Boolean)

/**
 * Die eigene Flotte aufstellen. Schiffe lassen sich mit dem Finger ziehen (sie rasten auf Kästchen ein, passt die Stelle nicht, springt das Schiff zurück);
 * ein Tipp wählt ein Schiff, ein zweiter dreht es. Für Bildschirmleser und genaues Setzen gibt es unter dem Feld Schiff-Auswahl und Pfeile.
 * Die Flotte gehört dem Aufrufer ([ships], [onChange]); [resetKey] ändert sich, wenn er sie neu würfelt (die Auswahl fällt dann weg).
 */
@Composable
internal fun FleetEditor(ships: List<Ship>, onChange: (List<Ship>) -> Unit, haptics: GameHaptics, resetKey: Int, modifier: Modifier = Modifier, initialSelected: Int? = null) {
    var selected by rememberSaveable(resetKey) { mutableStateOf(initialSelected) }
    var dragState by remember { mutableStateOf<Drag?>(null) }
    var noRoom by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(ships)
    val onFleet by rememberUpdatedState(onChange)
    val feel by rememberUpdatedState(haptics)
    val n = BattleshipRules.SIZE

    val dragging = dragState
    val shown = if (dragging != null) ships.filterIndexed { i, _ -> i != dragging.index } else ships
    val selectedShip = selected?.let { ships.getOrNull(it) }?.takeIf { dragging == null }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SeaGrid(
            ships = shown, myShots = emptyMap(), sunk = emptyList(), incoming = emptySet(), target = null, enabled = false,
            description = t(R.string.games_ship_editor_cd, ships.size),
            selected = selectedShip, ghost = dragging?.candidate, ghostOk = dragging?.fits ?: true,
            modifier = modifier
                // Ziehen: ein Schiff fassen, über das Feld führen, loslassen. Tippen und Scrollen auf freiem Wasser bleiben unberührt (dort wird nichts verbraucht).
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val cell = this.size.width / n.toFloat()
                        val cx = floor(down.position.x / cell).toInt(); val cy = floor(down.position.y / cell).toInt()
                        val index = BattleshipRules.shipAt(current, cy * n + cx) ?: return@awaitEachGesture
                        val start = current[index]
                        val moved = awaitTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() } ?: return@awaitEachGesture
                        selected = index; noRoom = false
                        feel.tick()
                        var state = Drag(index, cx - start.x, cy - start.y, start, true)
                        dragState = state
                        drag(moved.id) { pointer ->
                            pointer.consume()
                            val tx = floor(pointer.position.x / cell).toInt(); val ty = floor(pointer.position.y / cell).toInt()
                            val candidate = start.copy(x = tx - state.grabX, y = ty - state.grabY)
                            if (candidate.x != state.candidate.x || candidate.y != state.candidate.y) feel.tick()
                            state = state.copy(candidate = candidate, fits = BattleshipRules.place(current, index, candidate) != null)
                            dragState = state
                        }
                        dragState = null
                        val landed = BattleshipRules.place(current, index, state.candidate)
                        when {
                            landed != null && state.candidate != start -> { onFleet(landed); feel.confirm() }
                            landed == null -> { noRoom = true; feel.reject() }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val cell = this.size.width / n.toFloat()
                        val hit = BattleshipRules.shipAt(current, floor(offset.y / cell).toInt().coerceIn(0, n - 1) * n + floor(offset.x / cell).toInt().coerceIn(0, n - 1))
                        noRoom = false
                        when {
                            hit == null -> selected = null
                            hit != selected -> { selected = hit; feel.tick() }
                            else -> BattleshipRules.rotated(current, hit)?.let { onFleet(it); feel.tick() } ?: run { noRoom = true; feel.reject() }
                        }
                    }
                }
        )

        // Schiff wählen: für Bildschirmleser und wenn Schiffe übereinander liegen würden (die Zahl ist die Länge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
            ships.forEachIndexed { i, ship ->
                val label = shipLabel(ship)
                FilterChip(
                    selected = selected == i, onClick = { selected = if (selected == i) null else i; noRoom = false },
                    label = { Text("${ship.len}") },
                    leadingIcon = { Icon(Icons.Filled.DirectionsBoat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = label }
                )
            }
        }

        val chosen = selected?.let { ships.getOrNull(it) }
        if (chosen != null) {
            val index = selected!!
            Text(
                t(R.string.games_ship_selected, shipLabel(chosen)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                fun tryMove(next: List<Ship>?) { if (next != null) { onFleet(next); noRoom = false; feel.tick() } else { noRoom = true; feel.reject() } }
                NudgeButton(Icons.AutoMirrored.Filled.ArrowBack, t(R.string.games_ship_left)) { tryMove(BattleshipRules.shifted(current, index, -1, 0)) }
                NudgeButton(Icons.Filled.ArrowUpward, t(R.string.games_ship_up)) { tryMove(BattleshipRules.shifted(current, index, 0, -1)) }
                NudgeButton(Icons.Filled.ArrowDownward, t(R.string.games_ship_down)) { tryMove(BattleshipRules.shifted(current, index, 0, 1)) }
                NudgeButton(Icons.AutoMirrored.Filled.ArrowForward, t(R.string.games_ship_right)) { tryMove(BattleshipRules.shifted(current, index, 1, 0)) }
                NudgeButton(Icons.Filled.RotateRight, t(R.string.games_ship_rotate)) { tryMove(BattleshipRules.rotated(current, index)) }
            }
        }
        if (noRoom) Text(t(R.string.games_ship_no_room), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun NudgeButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(52.dp)) { Icon(icon, contentDescription = description) }
}

/** „Schiff mit 4 Feldern, B3, waagerecht“ für Bildschirmleser und die Zeile unter dem Feld. */
@Composable
private fun shipLabel(ship: Ship): String =
    t(R.string.games_ship_label, ship.len, BattleshipRules.cellName(ship.y * BattleshipRules.SIZE + ship.x), t(if (ship.horizontal) R.string.games_ship_horizontal else R.string.games_ship_vertical))
