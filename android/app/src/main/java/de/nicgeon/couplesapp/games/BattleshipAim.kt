package de.nicgeon.couplesapp.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/**
 * Zielen ohne Fingerzeig auf das Feld: Spalte (Buchstabe) und Reihe (Zahl) lassen sich mit je zwei Knöpfen verschieben, darunter sagt eine Zeile,
 * was auf dem gewählten Feld bekannt ist. Das ist die Bedienung für Bildschirmleser, Schalterzugriff und Sprachsteuerung; die Seite zeigt sie nur,
 * solange ein solcher Dienst an ist (`rememberAssistiveTech`). Das Feld [cell] gehört dem Aufrufer, [onAim] bekommt das neue Zielfeld.
 */
@Composable
internal fun AimPad(cell: Int, state: BattleshipRules.AimState, enabled: Boolean, onAim: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(t(R.string.games_ship_aim_heading), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
        Row(Modifier.widthIn(max = 340.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
            AimAxis(
                label = t(R.string.games_ship_aim_col), value = BattleshipRules.columnName(cell),
                less = AimStep(Icons.AutoMirrored.Filled.ArrowBack, t(R.string.games_ship_aim_col_less)),
                more = AimStep(Icons.AutoMirrored.Filled.ArrowForward, t(R.string.games_ship_aim_col_more)),
                enabled = enabled, onLess = { onAim(BattleshipRules.aimMoved(cell, -1, 0)) }, onMore = { onAim(BattleshipRules.aimMoved(cell, 1, 0)) }
            )
            AimAxis(
                label = t(R.string.games_ship_aim_row), value = BattleshipRules.rowName(cell),
                less = AimStep(Icons.Filled.ArrowUpward, t(R.string.games_ship_aim_row_less)),
                more = AimStep(Icons.Filled.ArrowDownward, t(R.string.games_ship_aim_row_more)),
                enabled = enabled, onLess = { onAim(BattleshipRules.aimMoved(cell, 0, -1)) }, onMore = { onAim(BattleshipRules.aimMoved(cell, 0, 1)) }
            )
        }
        // Die Ansage kommt bei jedem Schritt von selbst (liveRegion), damit man nicht erst das Feld suchen muss
        Text(
            t(R.string.games_ship_aim_status, BattleshipRules.cellName(cell), aimStateText(state)),
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

private class AimStep(val icon: ImageVector, val description: String)

@Composable
private fun AimAxis(label: String, value: String, less: AimStep, more: AimStep, enabled: Boolean, onLess: () -> Unit, onMore: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NudgeButton(less.icon, less.description, enabled = enabled, onClick = onLess)
            Text(
                value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 28.dp).semantics { contentDescription = "$label $value" }
            )
            NudgeButton(more.icon, more.description, enabled = enabled, onClick = onMore)
        }
    }
}

@Composable
internal fun aimStateText(state: BattleshipRules.AimState): String = t(
    when (state) {
        BattleshipRules.AimState.FREE -> R.string.games_ship_aim_free
        BattleshipRules.AimState.MISS -> R.string.games_ship_aim_miss
        BattleshipRules.AimState.HIT -> R.string.games_ship_aim_hit
        BattleshipRules.AimState.SUNK -> R.string.games_ship_aim_sunk
    }
)
