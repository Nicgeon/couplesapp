package de.nicgeon.couplesapp.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Kacheln in zwei Spalten, **alle** gleich hoch (Konto-Übersicht, Minispiele). Eine eigene Anordnung misst jede Kachel in der Spaltenbreite und
 * gibt dann allen die Höhe der höchsten: längere Texte, größere Schrift oder schmale Geräte machen so keine Kachel größer als die anderen.
 * Die Kacheln selbst füllen ihre Größe (`fillMaxSize()`), eine Mindesthöhe setzt [minHeight].
 */
@Composable
fun EqualTiles(modifier: Modifier = Modifier, gap: Dp = 12.dp, minHeight: Dp = 0.dp, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val columnWidth = ((constraints.maxWidth - gapPx) / 2).coerceAtLeast(0)
        // Jede Kachel darf nur einmal gemessen werden: die natürliche Höhe kommt aus der Intrinsic-Messung
        val rowHeight = maxOf(measurables.maxOfOrNull { it.minIntrinsicHeight(columnWidth) } ?: 0, minHeight.roundToPx())
        val placeables = measurables.map { it.measure(Constraints.fixed(columnWidth, rowHeight)) }
        val rows = (placeables.size + 1) / 2
        layout(constraints.maxWidth, rows * rowHeight + (rows - 1).coerceAtLeast(0) * gapPx) {
            placeables.forEachIndexed { i, pl -> pl.place((i % 2) * (columnWidth + gapPx), (i / 2) * (rowHeight + gapPx)) }
        }
    }
}
