package de.nicgeon.couplesapp.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.points.drawAccessory
import de.nicgeon.couplesapp.points.drawCoin
import de.nicgeon.couplesapp.points.drawPiggy
import kotlin.math.roundToInt

// Sparschwein auf dem Teppich und gekauftes Zubehör im Wohnzimmer (Entwurf „Punkte – Wohnzimmer“). Entwurfskoordinaten wie die Szene (390 x 768).

/** Das Sparschwein steht am linken Rand des Teppichs; die Tippfläche umfasst Schwein und Stand-Marke. */
internal const val PIGGY_X = 22f
internal const val PIGGY_Y = 644f
internal const val PIGGY_OBJ_W = 112f
internal const val PIGGY_OBJ_H = 106f

/** Zeichnet das Sparschwein mit der Marke („Münze 120“) darüber. [points] null = noch nicht geladen: nur das Schwein. */
internal fun DrawScope.drawPiggyWithTag(extras: CouplesExtras, points: Int?, kit: CalendarKit) {
    withTransform({ translate(0f, 18f) }) { drawPiggy(extras.isDark, coin = false) }
    if (points == null) return
    val text = if (points < 0) "−${-points}" else points.toString()
    val style = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14f.toSp(), color = if (extras.isDark) Color(0xFFF1ECFF) else Color(0xFF251B3A))
    val layout = kit.measurer.measure(text, style, softWrap = false, maxLines = 1, overflow = TextOverflow.Clip, constraints = Constraints(), layoutDirection = layoutDirection, density = this)
    val textW = layout.size.width.toFloat()
    val w = textW + 15f + 8f + 14f
    val x = (PIGGY_OBJ_W - w) / 2f
    val bg = if (extras.isDark) Color(0xFF251C42) else Color.White
    drawRoundRect(Color.Black, Offset(x, 4f), Size(w, 22f), CornerRadius(11f), alpha = 0.10f)
    drawRoundRect(bg, Offset(x, 2f), Size(w, 22f), CornerRadius(11f))
    drawRoundRect(if (extras.isDark) Color(0xFF3F3270) else Color(0xFFDDD2EE), Offset(x, 2f), Size(w, 22f), CornerRadius(11f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
    drawCoin(x + 14f, 13f, 7.5f)
    drawText(layout, topLeft = Offset(x + 14f + 12f, 13f - layout.size.height / 2f))
}

private val ROSY_RUG_LIGHT = Color(0xFFF1B3C8) to Color(0xFFD9547E)
private val ROSY_RUG_DARK = Color(0xFF6E3550) to Color(0xFFF28BA8)

/** Farben des rosa Teppichs (Füllung und Ring) im jeweiligen Thema. */
internal fun rosyRugColors(dark: Boolean): Pair<Color, Color> = if (dark) ROSY_RUG_DARK else ROSY_RUG_LIGHT

/** Das Kissen fürs Tier liegt hinter dem Haustier im Sessel. */
@Composable
internal fun RoomCushionLayer(items: Set<String>, extras: CouplesExtras, s: Float, originX: Float, originY: Float) {
    if ("cushion" !in items) return
    Canvas(Modifier.fillMaxSize()) {
        withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) {
            // Sitzfläche des Sessels: das Kissen liegt vorn, das Tier sitzt darauf
            withTransform({ translate(CHAIR_X + 70f - 60f * 0.95f, 556f - 51f * 0.95f); scale(0.95f, 0.95f, pivot = Offset.Zero) }) {
                drawAccessory("cushion", extras.isDark, extras.violet)
            }
        }
    }
}

/** Alles andere Zubehör: Lichterkette an der Decke, Kerzen auf dem Regal, Rahmen an der Wand, Kaktus auf dem Fensterbrett, Monstera und Ball am Boden. */
@Composable
internal fun RoomAccessoriesLayer(items: Set<String>, extras: CouplesExtras, s: Float, originX: Float, originY: Float) {
    if (items.isEmpty()) return
    Canvas(Modifier.fillMaxSize()) {
        withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) {
            val dark = extras.isDark
            fun place(key: String, x: Float, y: Float, k: Float) {
                if (key in items) withTransform({ translate(x, y); scale(k, k, pivot = Offset.Zero) }) { drawAccessory(key, dark, extras.rose) }
            }
            if ("lights" in items) drawRoomLights(dark)
            place("frames", 195f - 61f * 0.9f, 162f - 20f * 0.9f, 0.9f)
            // Kerzen auf der Oberkante des Regals (x 14..126, y 380), der Kaktus auf dem Fensterbrett neben der Streak-Pflanze
            place("candles", 70f - 60f * 0.55f, 384f - 74f * 0.55f, 0.55f)
            place("cactus", 104f - 62f * 0.5f, WINDOW_SILL_Y + 1f - 78f * 0.5f, 0.5f)
            place("monstera", 270f, 744f - 82f, 1.0f)
            place("ball", 190f - 60f * 0.45f, 728f - 48f * 0.45f, 0.45f)
        }
    }
}

/** Eine Lichterkette quer unter der Decke: ein durchhängender Faden mit bunten Glühbirnen. */
private fun DrawScope.drawRoomLights(dark: Boolean) {
    val wire = if (dark) Color(0xFF8E83AB) else Color(0xFF7C709A)
    val path = androidx.compose.ui.graphics.Path().apply { moveTo(-4f, 10f); quadraticTo(195f, 40f, 394f, 10f) }
    drawPath(path, wire, alpha = 0.7f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.4f))
    val colors = listOf(Color(0xFFF2B75B), Color(0xFFF28BA8), Color(0xFFB79CFF), Color(0xFF8CC4A0))
    for (i in 0..12) {
        val x = 14f + i * 30f
        val u = (x - 195f) / 195f
        // Punkt auf der Kurve: y = 10 + 2 * 0.5 * (1 - u^2) * 30 (die Kontrollhöhe 40 ergibt 25 in der Mitte)
        val y = 10f + 15f * (1f - u * u)
        drawCircle(colors[i % colors.size].copy(alpha = 0.25f), 7f, Offset(x, y + 4f))
        drawCircle(colors[i % colors.size], 3.6f, Offset(x, y + 4f))
    }
}
