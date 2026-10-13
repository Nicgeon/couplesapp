package de.nicgeon.couplesapp.home

import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

/** Was man durch die Tür im Nachbarraum sieht. */
internal enum class DoorHint { KITCHEN, LIVING }

/** Die Tür sitzt in der Mitte der Rückwand und steht mit dem Fuß auf der Fußleiste (Entwurfskoordinaten, siehe Blatt „Wohnzimmer und Küche“). */
internal const val DOOR_X0 = 158f
internal const val DOOR_W = 80f
internal const val DOOR_Y0 = 240f
internal const val DOOR_YB = 566f

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Durchgang in der Rückwand mit Zarge, Blick in den Nachbarraum und einem offen stehenden Türblatt, das man im Profil sieht:
 * schmale Holzkante mit Scharnieren und goldenem Knauf. Die freie Kante steht näher am Betrachter, ist also höher und weiter links.
 */
internal fun DrawScope.drawDoorway(dark: Boolean, hint: DoorHint) {
    val x0 = DOOR_X0; val w = DOOR_W; val y0 = DOOR_Y0; val yb = DOOR_YB
    val casing = if (dark) Color(0xFF4A3E7C) else Color.White
    val casingS = if (dark) Color(0xFF3A2F66) else Color(0xFFE2D8F2)
    val glowA = if (dark) Color(0xFFFFD58A) else Color(0xFFFFF6DC)
    val glowB = if (dark) Color(0xFFE0A24A) else Color(0xFFFFE3AA)
    val leaf = if (dark) Color(0xFF8A5C3C) else Color(0xFFB8895A)
    val edge = if (dark) Color(0xFF4A2F22) else Color(0xFF8C6238)
    val hi = if (dark) Color(0xFFB88650) else Color(0xFFE3BC8E)
    val brass = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)

    // Lichtstreifen auf dem Boden vor der Tür
    drawPath(
        Path().apply { moveTo(x0, yb); lineTo(x0 + w, yb); lineTo(x0 + w + 34f, yb + 84f); lineTo(x0 - 34f, yb + 84f); close() },
        Brush.verticalGradient(listOf(glowA.copy(alpha = if (dark) 0.35f else 0.55f), glowA.copy(alpha = 0f)), startY = yb, endY = yb + 84f)
    )
    // Zarge
    rr(casing, x0 - 8f, y0 - 9f, w + 16f, yb - y0 + 9f, 4f)
    rr(Color.Black, x0 - 8f, y0 - 9f, w + 16f, 5f, 2.5f, alpha = 0.06f)
    // Blick in den Nachbarraum
    clipRect(x0, y0, x0 + w, yb) {
        when (hint) {
            DoorHint.KITCHEN -> {
                val t1 = if (dark) Color(0xFF5A4A9C) else Color(0xFFF3E6F7)
                val t2 = if (dark) Color(0xFF4A3C8C) else Color(0xFFE1D0EE)
                val cab = if (dark) Color(0xFFC98A2E) else Color(0xFFE9A23B)
                val counter = if (dark) Color(0xFFEFE6D3) else Color(0xFFFFFBF1)
                val sky = if (dark) Color(0xFF1B1544) else Color(0xFFBBD6F4)
                rr(t1, x0, y0, w, yb - y0)
                var y = y0 + 150f; var j = 0
                while (y < yb - 72f) {
                    for (i in 0 until 4) rr(if ((i + j) % 2 == 0) t1 else t2, x0 + i * 20f, y, 20f, 20f)
                    y += 20f; j++
                }
                rr(cab, x0, yb - 72f, w, 72f)
                rr(Color.Black, x0 + 4f, yb - 62f, 32f, 54f, 3f, alpha = 0.14f)
                rr(Color.Black, x0 + 44f, yb - 62f, 32f, 54f, 3f, alpha = 0.14f)
                rr(counter, x0, yb - 78f, w, 8f)
                rr(sky, x0 + 46f, y0 + 60f, 26f, 60f, 3f)
            }
            DoorHint.LIVING -> {
                val wall = if (dark) Color(0xFF4A3C8C) else Color(0xFFEADFF7)
                val floor = if (dark) Color(0xFF5A4668) else Color(0xFFE2C4A4)
                val ch = if (dark) Color(0xFF8A6FE0) else Color(0xFF7A52D6)
                val lamp = if (dark) Color(0xFFF28BA8) else Color(0xFFE88AA8)
                rr(wall, x0, y0, w, yb - y0)
                ellipse(lamp, x0 + 40f, y0 + 60f, 46f, 60f, alpha = 0.25f)
                rr(floor, x0, yb - 50f, w, 50f)
                rr(ch, x0 + 10f, yb - 96f, 48f, 60f, 14f)
                rr(ch, x0 + 4f, yb - 70f, 60f, 30f, 8f)
                rr(Color.White, x0 + 14f, yb - 62f, 40f, 14f, 5f, alpha = 0.18f)
            }
        }
        // warmes Licht aus dem Nachbarraum und etwas Tiefe an Laibung und Sturz
        drawRect(
            Brush.verticalGradient(
                listOf(glowA.copy(alpha = if (dark) 0.34f else 0.55f), glowB.copy(alpha = if (dark) 0.26f else 0.38f)),
                startY = y0, endY = yb
            ),
            Offset(x0, y0), Size(w, yb - y0)
        )
        rr(Color.Black, x0, y0, 7f, yb - y0, alpha = 0.12f)
        rr(Color.Black, x0, y0, w, 9f, alpha = 0.10f)
    }
    rr(casingS, x0 - 8f, yb - 3f, w + 16f, 5f, 2f)

    // Türblatt im Profil: Scharnierseite an der linken Zarge, freie Kante näher am Betrachter
    val fx = x0 - 15f; val ft = y0 - 26f; val fb = yb + 16f
    fun pt(u: Float, v: Float) = Offset(lerp(x0, fx, u), lerp(lerp(y0, ft, u), lerp(yb, fb, u), v))
    fun quad(u0: Float, u1: Float, v0: Float, v1: Float) = Path().apply {
        val a = pt(u0, v0); val b = pt(u1, v0); val c = pt(u1, v1); val d = pt(u0, v1)
        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
    }
    ellipse(Color.Black, fx + 4f, fb + 2f, 26f, 4.5f, alpha = if (dark) 0.4f else 0.22f)
    drawPath(quad(0f, 1f, 0f, 1f), Brush.horizontalGradient(listOf(leaf, hi), startX = fx, endX = x0))
    drawPath(quad(0.14f, 0.86f, 0.06f, 0.44f), Color.Black, alpha = 0.12f)
    drawPath(quad(0.14f, 0.86f, 0.52f, 0.94f), Color.Black, alpha = 0.12f)
    drawPath(quad(0.86f, 1f, 0f, 1f), edge)
    drawLine(Color.White.copy(alpha = 0.3f), pt(0.02f, 0.02f), pt(0.02f, 0.98f), 1.6f, StrokeCap.Round)
    rr(brass, x0 - 3f, y0 + 40f, 6f, 16f, 1.5f)
    rr(brass, x0 - 3f, yb - 56f, 6f, 16f, 1.5f)
    val k = pt(0.86f, 0.52f)
    rr(brass, k.x - 2f, k.y - 1.6f, 9f, 3.2f, 1.6f)
    drawCircle(brass, 5.2f, Offset(k.x + 8f, k.y))
    drawCircle(Color.White.copy(alpha = 0.6f), 1.7f, Offset(k.x + 6.3f, k.y - 1.7f))
    ellipse(Color.Black, k.x + 3f, k.y + 8f, 6f, 1.5f, alpha = 0.15f)
}

/** Kleines Schild über der Tür mit dem Namen des Nachbarraums. */
internal fun DrawScope.drawDoorSign(dark: Boolean, label: String, typeface: Typeface?) {
    val surface = if (dark) Color(0xFF251C42) else Color.White
    val line = if (dark) Color(0xFF3F3270) else Color(0xFFDDD2EE)
    val ink = if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.toArgb(); textSize = 12f; textAlign = android.graphics.Paint.Align.CENTER
        this.typeface = typeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isFakeBoldText = typeface == null
    }
    val textW = paint.measureText(label)
    val w = textW + 26f; val h = 24f
    val cx = DOOR_X0 + DOOR_W / 2f; val top = DOOR_Y0 - 40f
    rr(Color.Black, cx - w / 2f, top + 2f, w, h, h / 2f, alpha = 0.10f)
    rr(line, cx - w / 2f, top, w, h, h / 2f)
    rr(surface, cx - w / 2f + 1f, top + 1f, w - 2f, h - 2f, (h - 2f) / 2f)
    drawIntoCanvas { c -> c.nativeCanvas.drawText(label, cx, top + h / 2f + 4.3f, paint) }
}
