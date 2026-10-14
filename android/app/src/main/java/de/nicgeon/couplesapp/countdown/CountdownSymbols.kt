package de.nicgeon.couplesapp.countdown

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Farbfamilie eines Symbols; die Töne folgen dem Theme (Rosé, Honig, Dämmerblau, Salbei, Hauptfarbe). */
internal enum class SymbolTone { ROSE, HONEY, DUSK, SAGE, PRIMARY }

/**
 * Zeichnung eines Symbols im 24er Raster (Linien, runde Enden), wie im Entwurf. [dashed] ist der Index eines Teilpfads, der gestrichelt
 * gezeichnet wird (die Abrisslinie des Tickets).
 */
internal class SymbolSpec(val tone: SymbolTone, @param:StringRes val label: Int, val paths: List<String>, val dashed: Int = -1)

internal val SYMBOLS: Map<String, SymbolSpec> = mapOf(
    "heart" to SymbolSpec(SymbolTone.ROSE, R.string.countdown_icon_heart, listOf("M12 20s-7-4.6-7-10a4 4 0 0 1 7-2.4A4 4 0 0 1 19 10c0 5.4-7 10-7 10z")),
    "ring" to SymbolSpec(SymbolTone.HONEY, R.string.countdown_icon_ring, listOf("M6.5 15a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0-11 0z", "M9 6.5 12 3l3 3.5-3 2.6z")),
    "plane" to SymbolSpec(SymbolTone.DUSK, R.string.countdown_icon_plane, listOf("M21 3 3 11l7 3 3 7z", "M10 14 21 3")),
    "gift" to SymbolSpec(
        SymbolTone.ROSE, R.string.countdown_icon_gift,
        listOf("M5 9h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z", "M12 9v12M3 13h18", "M12 9c-2-5-6-3-4 0M12 9c2-5 6-3 4 0")
    ),
    "cake" to SymbolSpec(
        SymbolTone.HONEY, R.string.countdown_icon_cake,
        listOf("M4 20h16M5 20v-6a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v6", "M5 16c2 1.5 3 1.5 5 0s3-1.5 5 0 3 1.5 4 0", "M12 12V8.5M12 5.5v.01")
    ),
    "home" to SymbolSpec(SymbolTone.SAGE, R.string.countdown_icon_home, listOf("M4 11.5 12 5l8 6.5", "M6 10v9h12v-9")),
    "ticket" to SymbolSpec(
        SymbolTone.PRIMARY, R.string.countdown_icon_ticket,
        listOf("M3 7.5h18v3.2a1.8 1.8 0 0 0 0 3.6v3.2H3v-3.2a1.8 1.8 0 0 0 0-3.6z", "M14 8.5v7"), dashed = 1
    ),
    "star" to SymbolSpec(SymbolTone.HONEY, R.string.countdown_icon_star, listOf("M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.9L12 16.9 6.8 19.7l1-5.9-4.3-4.1 5.9-.8z"))
)

/** Das Symbol für [icon]; unbekannte Namen (ein neueres Backend) fallen aufs Herz zurück. */
internal fun symbolOf(icon: String): SymbolSpec = SYMBOLS[icon] ?: SYMBOLS.getValue("heart")

private val parsedPaths: Map<String, List<Path>> by lazy {
    SYMBOLS.mapValues { (_, spec) -> spec.paths.map { PathParser().parsePathString(it).toPath() } }
}

/** Zeichnet das Symbol im 24er Raster an der aktuellen Stelle (Skalierung und Verschiebung kommen vom Aufrufer). */
internal fun DrawScope.drawSymbol(icon: String, color: Color, strokeWidth: Float = 2.2f) {
    val spec = symbolOf(icon)
    val key = if (SYMBOLS.containsKey(icon)) icon else "heart"
    val solid = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val dashed = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f, 1.8f)))
    parsedPaths.getValue(key).forEachIndexed { i, path -> drawPath(path, color, style = if (i == spec.dashed) dashed else solid) }
}

@Composable
internal fun symbolColor(tone: SymbolTone): Color {
    val e = CouplesTheme.extras
    return when (tone) {
        SymbolTone.ROSE -> e.rose
        SymbolTone.HONEY -> e.honey
        SymbolTone.DUSK -> e.dusk
        SymbolTone.SAGE -> e.sage
        SymbolTone.PRIMARY -> MaterialTheme.colorScheme.primary
    }
}

/** Ein Symbol als Bild-Element (rein dekorativ; der Zeilentext trägt die Bedeutung für den Bildschirmleser). */
@Composable
internal fun SymbolIcon(icon: String, size: Dp, tint: Color = symbolColor(symbolOf(icon).tone), strokeWidth: Float = 2.2f, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { scale(this.size.width / 24f, pivot = Offset.Zero) { drawSymbol(icon, tint, strokeWidth) } }
}

/** Abgerundete Kachel mit getöntem Grund und dem Symbol darin (Zeilen, Held-Karte). [dim] nimmt ihr die Farbe für Vergangenes. */
@Composable
internal fun SymbolTile(icon: String, size: Dp = 48.dp, dim: Boolean = false, modifier: Modifier = Modifier) {
    val color = symbolColor(symbolOf(icon).tone)
    Box(
        modifier.size(size).alpha(if (dim) 0.55f else 1f).clip(RoundedCornerShape(size * 0.32f)).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) { SymbolIcon(icon, size * 0.5f, color) }
}
