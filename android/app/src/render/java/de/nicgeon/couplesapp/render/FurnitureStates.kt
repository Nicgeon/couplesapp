package de.nicgeon.couplesapp.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import de.nicgeon.couplesapp.thanks.paperColor

// Entwurf „Lebendige Möbel“: Zustände von Pinnwand, Rucksack, Gläsern, Teelicht, Geschenk und Spielbrett. Nur für den Render-Prüfstand,
// bis der Entwurf freigegeben ist; danach wandern die Zeichnungen in die Szenen.

internal class FurnColors(val dark: Boolean) {
    val wood = if (dark) Color(0xFF8A5C3C) else Color(0xFFB8895A)
    val woodDark = if (dark) Color(0xFF4A2F22) else Color(0xFF8C6238)
    val cork = if (dark) Color(0xFFA87A4A) else Color(0xFFDDAE73)
    val corkDot = if (dark) Color(0xFF8E6338) else Color(0xFFC99A60)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val honey = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    val sage = if (dark) Color(0xFF8CC4A0) else Color(0xFF4F8A66)
    val teal = if (dark) Color(0xFF6FCFD3) else Color(0xFF2F9FA6)
    val dusk = if (dark) Color(0xFF9DAEEA) else Color(0xFF5B6FB5)
    val lilac = if (dark) Color(0xFFB79CFF) else Color(0xFF7A52D6)
    val ink = if (dark) Color(0xFFF1ECFF) else Color(0xFF251B3A)
    val sub = if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D)
    val paperA = if (dark) 0.92f else 1f
}

/** Ton je Art eines Traums (Pinnwand) und Papier des Zettels. */
private fun dreamTone(c: FurnColors, cat: String) = when (cat) {
    "travel" -> c.dusk; "exp" -> c.honey; "home" -> c.sage; "learn" -> c.lilac; "family" -> c.rose; else -> c.teal
}
private fun dreamPaper(cat: String, dark: Boolean) = paperColor(
    when (cat) { "travel" -> "sky"; "exp" -> "honey"; "home" -> "sage"; "learn" -> "lilac"; "family" -> "rose"; else -> "sky" }, dark
)

private fun DrawScope.rrect(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 0f, alpha: Float = 1f) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r), alpha = alpha)

private fun heartPath(cx: Float, cy: Float, r: Float) = Path().apply {
    moveTo(cx, cy + r * 1.2f)
    cubicTo(cx - r * 1.8f, cy, cx - r, cy - r * 1.2f, cx, cy - r * 0.3f)
    cubicTo(cx + r, cy - r * 1.2f, cx + r * 1.8f, cy, cx, cy + r * 1.2f)
    close()
}

private fun starPath(cx: Float, cy: Float, r: Float) = Path().apply {
    for (i in 0 until 10) {
        val a = Math.toRadians(-90.0 + i * 36.0)
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = cx + (rr * Math.cos(a)).toFloat(); val y = cy + (rr * Math.sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun DrawScope.text(s: String, x: Float, y: Float, size: Float, color: Color, bold: Boolean = true) = drawIntoCanvas { cv ->
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb(); textSize = size; textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
    }
    cv.nativeCanvas.drawText(s, x, y, p)
}

// ------------------------------------------------------------------------------------------------ Pinnwand (120 x 62)

/**
 * [dreams]: Arten der offenen Träume (höchstens sechs Zettel), [planned]: welcher davon einen Termin hat (Kalenderzettel und türkiser Pin),
 * [lived]: erlebte als Polaroid (höchstens zwei), [goal]: ein Zielzettel, [cheer]: Stern auf dem Zielzettel (0 bis 1, wächst ein),
 * [yearTalk]: Rosette fürs Jahresgespräch, [swing]: Pendeln des neuesten Zettels in Grad, [arrive]: wie weit er schon angekommen ist.
 */
internal data class BoardLook(
    val dreams: List<String> = emptyList(), val planned: Int = -1, val lived: Int = 0, val goal: Boolean = false, val cheer: Float = 0f,
    val yearTalk: Boolean = false, val swing: Float = 0f, val arrive: Float = 1f
)

private val NOTE_SPOTS = listOf(Triple(9f, 8f, -5f), Triple(36f, 10f, 4f), Triple(63f, 8f, -3f), Triple(10f, 33f, 4f), Triple(37f, 34f, -4f), Triple(64f, 33f, 3f))
private const val NOTE_W = 23f
private const val NOTE_H = 18f

internal fun DrawScope.drawBoardDyn(dark: Boolean, b: BoardLook) {
    val c = FurnColors(dark)
    rrect(Color.Black, 2f, 4f, 120f, 62f, 7f, alpha = if (dark) 0.3f else 0.12f)
    rrect(c.wood, 0f, 0f, 120f, 62f, 7f)
    rrect(c.cork, 5f, 5f, 110f, 52f, 4f)
    for ((dx, dy) in listOf(12f to 10f, 30f to 52f, 56f to 14f, 80f to 54f, 104f to 12f, 94f to 38f, 38f to 40f, 14f to 40f)) drawCircle(c.corkDot, 1.2f, Offset(dx, dy))
    val empty = b.dreams.isEmpty() && b.lived == 0 && !b.goal
    if (empty) {
        // Leer: ein gestrichelter Platz mit Plus und drei lose steckende Pins
        val dash = Stroke(1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
        drawRoundRect(c.woodDark.copy(alpha = 0.55f), Offset(46f, 17f), Size(28f, 24f), CornerRadius(3f), style = dash)
        drawLine(c.woodDark.copy(alpha = 0.6f), Offset(60f, 24f), Offset(60f, 34f), 2f, StrokeCap.Round)
        drawLine(c.woodDark.copy(alpha = 0.6f), Offset(55f, 29f), Offset(65f, 29f), 2f, StrokeCap.Round)
        for ((p, col) in listOf((20f to 16f) to c.rose, (96f to 20f) to c.honey, (88f to 46f) to c.sage)) {
            drawCircle(Color.Black.copy(alpha = 0.15f), 2.8f, Offset(p.first + 0.8f, p.second + 1f)); drawCircle(col, 2.6f, Offset(p.first, p.second))
        }
    }
    // Zettel der Träume, dann der Zielzettel im nächsten freien Platz
    val shown = b.dreams.take(if (b.lived > 0) 5 else 6)
    val slots = shown.size + (if (b.goal) 1 else 0)
    for (i in 0 until slots) {
        val spot = if (b.lived > 0 && i >= 2) NOTE_SPOTS[if (i == 2) 3 else if (i == 3) 4 else i + 1].let { it } else NOTE_SPOTS[i]
        val (x, y, rot0) = spot
        val isGoal = i == shown.size
        val newest = !isGoal && i == shown.lastIndex
        val rot = rot0 + if (newest) b.swing else 0f
        val alpha = if (newest) b.arrive else 1f
        val cat = if (isGoal) "goal" else shown[i]
        val pin = Offset(x + NOTE_W / 2f, y + 1.8f)
        withTransform({ rotate(rot, pin) }) {
            val paper = if (isGoal) paperColor("honey", dark) else dreamPaper(cat, dark)
            val tone = if (isGoal) c.honey else dreamTone(c, cat)
            rrect(Color.Black, x + 0.8f, y + 1.2f, NOTE_W, NOTE_H, 2f, alpha = 0.10f * alpha)
            rrect(paper, x, y, NOTE_W, NOTE_H, 2f, alpha = c.paperA * alpha)
            if (isGoal) {
                // Zielscheibe
                drawCircle(tone.copy(alpha = alpha), 5.5f, Offset(x + 11.5f, y + 10.5f), style = Stroke(1.4f))
                drawCircle(tone.copy(alpha = alpha), 2.6f, Offset(x + 11.5f, y + 10.5f), style = Stroke(1.4f))
                drawCircle(tone.copy(alpha = alpha), 0.9f, Offset(x + 11.5f, y + 10.5f))
            } else {
                for ((j, w) in listOf(15f, 11f, 13f).withIndex()) drawLine(tone.copy(alpha = 0.75f * alpha), Offset(x + 4f, y + 7f + j * 3.6f), Offset(x + 4f + w, y + 7f + j * 3.6f), 1.3f, StrokeCap.Round)
            }
            if (!isGoal && i == b.planned) {
                // Kalenderzettel: Termin steht
                rrect(Color.White, x + NOTE_W - 8f, y + NOTE_H - 7f, 10f, 10f, 1.5f, alpha = alpha)
                rrect(c.teal, x + NOTE_W - 8f, y + NOTE_H - 7f, 10f, 3.2f, 1.5f, alpha = alpha)
                drawLine(c.teal.copy(alpha = alpha), Offset(x + NOTE_W - 5.5f, y + NOTE_H - 1.6f), Offset(x + NOTE_W - 0.5f, y + NOTE_H - 1.6f), 1.2f, StrokeCap.Round)
            }
            if (isGoal && b.cheer > 0f) {
                val k = b.cheer
                drawPath(starPath(x + NOTE_W - 1f, y + 2f, 5.2f * k), Color(0xFFF2C94C))
                drawPath(starPath(x + NOTE_W - 1f, y + 2f, 5.2f * k), Color(0xFFB9741A), style = Stroke(0.8f))
            }
            val pinColor = if (!isGoal && i == b.planned) c.teal else if (isGoal) c.honey else dreamTone(c, cat)
            drawCircle(Color.Black.copy(alpha = 0.18f * alpha), 2.6f, Offset(pin.x + 0.6f, pin.y + 0.9f))
            drawCircle(pinColor.copy(alpha = alpha), 2.6f, pin)
            drawCircle(Color.White.copy(alpha = 0.5f * alpha), 0.8f, Offset(pin.x - 0.8f, pin.y - 0.8f))
        }
    }
    // Erlebte Träume als Polaroids rechts
    for (i in 0 until b.lived.coerceAtMost(2)) {
        val (x, y, rot) = if (i == 0) Triple(88f, 7f, 5f) else Triple(66f, 30f, -6f)
        withTransform({ rotate(rot, Offset(x + 11f, y + 12f)) }) {
            rrect(Color.Black, x + 0.8f, y + 1.2f, 22f, 25f, 1.5f, alpha = 0.12f)
            rrect(Color.White, x, y, 22f, 25f, 1.5f, alpha = c.paperA)
            if (i == 0) {
                rrect(Color(0xFFBFD8F0), x + 2.5f, y + 2.5f, 17f, 15f)
                drawCircle(Color(0xFFFBE7A8), 2.6f, Offset(x + 15f, y + 6.5f))
                drawPath(Path().apply { moveTo(x + 2.5f, y + 17.5f); lineTo(x + 8f, y + 11f); lineTo(x + 12f, y + 14f); lineTo(x + 19.5f, y + 9f); lineTo(x + 19.5f, y + 17.5f); close() }, Color(0xFF4F8A66))
            } else {
                rrect(Color(0xFFF6C9A8), x + 2.5f, y + 2.5f, 17f, 15f)
                drawCircle(Color(0xFFF2A93B), 3.2f, Offset(x + 11f, y + 13f))
                rrect(Color(0xFF5B6FB5), x + 2.5f, y + 13f, 17f, 4.5f)
            }
            drawPath(heartPath(x + 11f, y + 21.2f, 1.6f), c.rose)
            drawCircle(c.lilac, 2.4f, Offset(x + 11f, y + 1.5f))
        }
    }
    if (b.yearTalk) {
        // Rosette oben in der Mitte: das Jahresgespräch ist dran
        drawPath(Path().apply { moveTo(56.5f, 3f); lineTo(53.5f, 10f); lineTo(56f, 8.8f); lineTo(57.5f, 10.5f); close() }, c.rose)
        drawPath(Path().apply { moveTo(63.5f, 3f); lineTo(66.5f, 10f); lineTo(64f, 8.8f); lineTo(62.5f, 10.5f); close() }, c.rose)
        drawCircle(c.rose, 6.6f, Offset(60f, 1f))
        drawCircle(Color.White.copy(alpha = 0.9f), 4.6f, Offset(60f, 1f), style = Stroke(0.9f))
        drawPath(heartPath(60f, 0.6f, 2.1f), Color.White)
    }
}

// ------------------------------------------------------------------------------------------------ Rucksack (52 x 66)

internal enum class PackMode { SLACK, WAITING, PACKED }

/** [days]: Tage bis zum Termin (Anhänger), [patches]: Aufnäher je erlebter Art, [sway]: Wippen in Grad (um die Bodenmitte). */
internal data class PackLook(val mode: PackMode, val days: Int? = null, val patches: List<String> = emptyList(), val sway: Float = 0f)

private fun adventureTone(c: FurnColors, cat: String) = when (cat) {
    "learn" -> c.lilac; "outdoor" -> c.sage; "cook" -> c.honey; "culture" -> c.dusk; "thrill" -> c.rose; else -> c.teal
}

internal fun DrawScope.drawPackDyn(dark: Boolean, p: PackLook) {
    val c = FurnColors(dark)
    val body = if (dark) Color(0xFFC98A2E) else Color(0xFFE9A23B)
    val shade = if (dark) Color(0xFF8E5F1C) else Color(0xFFB9741A)
    val strap = if (dark) Color(0xFF6B4430) else Color(0xFF8E5F3A)
    val pocket = if (dark) Color(0xFFE9A23B) else Color(0xFFF3BA5D)
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(2f, 60f), Size(52f, 10f))
    rotate(p.sway, Offset(29f, 66f)) {
        when (p.mode) {
            PackMode.SLACK -> {
                // Eingesunken: nichts drin, die Klappe hängt, kein Gepäck oben
                drawPath(Path().apply { moveTo(20f, 36f); cubicTo(20f, 27f, 38f, 27f, 38f, 36f) }, strap, style = Stroke(4f))
                drawPath(Path().apply {
                    moveTo(8f, 66f); lineTo(50f, 66f); cubicTo(54f, 52f, 52f, 40f, 44f, 36f); lineTo(14f, 36f); cubicTo(6f, 40f, 4f, 52f, 8f, 66f); close()
                }, body)
                drawPath(Path().apply { moveTo(13f, 36f); lineTo(45f, 36f); cubicTo(46f, 44f, 40f, 50f, 29f, 50f); cubicTo(18f, 50f, 12f, 44f, 13f, 36f); close() }, pocket)
                drawPath(Path().apply { moveTo(13f, 36f); lineTo(45f, 36f); cubicTo(46f, 44f, 40f, 50f, 29f, 50f); cubicTo(18f, 50f, 12f, 44f, 13f, 36f); close() }, shade, style = Stroke(1.6f))
                drawLine(shade, Offset(14f, 58f), Offset(22f, 56f), 1.4f, StrokeCap.Round)
                drawLine(shade, Offset(36f, 57f), Offset(44f, 59f), 1.4f, StrokeCap.Round)
            }
            else -> {
                val packed = p.mode == PackMode.PACKED
                val w = if (packed) 48f else 42f; val x0 = if (packed) 5f else 8f
                drawPath(Path().apply { moveTo(18f, 18f); cubicTo(18f, 6f, 38f, 6f, 38f, 18f) }, strap, style = Stroke(4f))
                if (p.mode == PackMode.WAITING) {
                    // Die Karte des Vorschlags steckt heraus, rosé markiert
                    rotate(-14f, Offset(12f, 16f)) {
                        drawRoundRect(Color.White, Offset(2f, 2f), Size(20f, 27f), CornerRadius(3f))
                        drawRoundRect(Color(0xFFDDD2EE), Offset(2f, 2f), Size(20f, 27f), CornerRadius(3f), style = Stroke(1.5f))
                        drawRoundRect(Color(0xFFD9547E), Offset(5f, 5f), Size(14f, 10f), CornerRadius(2f))
                        drawLine(Color(0xFFB9AEDB), Offset(5f, 19f), Offset(19f, 19f), 1.4f)
                        drawLine(Color(0xFFB9AEDB), Offset(5f, 23f), Offset(15f, 23f), 1.4f)
                    }
                }
                if (packed) {
                    // Flasche seitlich
                    rrect(c.teal, 47f, 30f, 8f, 20f, 3f)
                    rrect(Color.White, 48.5f, 27f, 5f, 4f, 1.5f, alpha = 0.9f)
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(49.5f, 33f), Offset(49.5f, 46f), 1.2f)
                }
                drawRoundRect(body, Offset(x0, 16f), Size(w, 50f), CornerRadius(if (packed) 16f else 13f))
                drawLine(shade, Offset(x0, 35f), Offset(x0 + w, 35f), 2.5f)
                drawRoundRect(pocket, Offset(16f, 42f), Size(26f, 17f), CornerRadius(6f))
                drawRoundRect(shade, Offset(16f, 42f), Size(26f, 17f), CornerRadius(6f), style = Stroke(2f))
                drawRoundRect(shade, Offset(25f, 29f), Size(8f, 10f), CornerRadius(2f))
                // Isomatte oben (gepackt: dazu ein Schlafsack)
                if (packed) {
                    drawRoundRect(c.dusk, Offset(9f, 1f), Size(40f, 10f), CornerRadius(5f))
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(14f, 6f), Offset(44f, 6f), 1.2f)
                }
                drawRoundRect(Color(0xFF5FA77C), Offset(11f, 9f), Size(36f, 9f), CornerRadius(4.5f))
                drawLine(Color(0xFF3F7A57), Offset(15f, 13.5f), Offset(43f, 13.5f), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
            }
        }
        // Aufnäher je erlebter Art
        val spots = listOf(14f to 24f, 44f to 24f, 12f to 52f, 46f to 52f, 29f to 63f, 29f to 22f)
        val base = if (p.mode == PackMode.SLACK) 12f else 0f
        p.patches.take(6).forEachIndexed { i, cat ->
            val (px, py) = spots[i]
            val y = if (p.mode == PackMode.SLACK) maxOf(py, 40f) + base * 0f else py
            drawCircle(Color.White, 5.2f, Offset(px, y))
            drawCircle(adventureTone(c, cat), 4.2f, Offset(px, y))
            drawCircle(Color.White.copy(alpha = 0.85f), 3.2f, Offset(px, y), style = Stroke(0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.2f, 1.2f))))
        }
        // Anhänger mit den Tagen bis zum Termin
        if (p.mode == PackMode.PACKED && p.days != null) {
            drawLine(c.sub, Offset(38f, 12f), Offset(44f, 22f), 1f)
            rotate(-8f, Offset(44f, 22f)) {
                rrect(Color.White, 38f, 21f, 15f, 12f, 2.5f)
                drawRoundRect(c.teal, Offset(38f, 21f), Size(15f, 12f), CornerRadius(2.5f), style = Stroke(1.1f))
                text(p.days.toString(), 45.5f, 30.6f, 8.5f, if (dark) Color(0xFF1B717C) else Color(0xFF1B717C))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Dankbarkeitsglas (48 x 62)

private val JAR_SPOTS = listOf(
    Triple(7f to 47f, "rose", -15f), Triple(19f to 48f, "honey", 10f), Triple(30f to 46f, "sage", -8f),
    Triple(10f to 40f, "lilac", 12f), Triple(22f to 40f, "sky", -5f), Triple(31f to 38f, "rose", 9f),
    Triple(7f to 32f, "honey", 6f), Triple(18f to 32f, "sage", -11f), Triple(29f to 30f, "lilac", 4f),
    Triple(12f to 24f, "sky", -7f), Triple(24f to 24f, "rose", 12f), Triple(17f to 17f, "honey", -4f)
)

/** [papers]: Zettel im Glas (höchstens zwölf), [unread]: einer lehnt außen, [drop]: der oberste fällt gerade (0 = oben, 1 = liegt). */
internal fun DrawScope.drawJarDyn(dark: Boolean, papers: Int, unread: Boolean, drop: Float = 1f) {
    val glass = if (dark) Color(0x47C9D6F0) else Color(0xB3FFFFFF)
    val stroke = if (dark) Color(0xFF7C70B8) else Color(0xFFB9AEDB)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val cork = Color(0xFFC9955C); val corkEdge = Color(0xFF9A6B3A)
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(1f, 57f), Size(44f, 6f))
    drawRoundRect(glass, Offset(4f, 20f), Size(38f, 40f), CornerRadius(9f))
    val n = papers.coerceIn(0, JAR_SPOTS.size)
    for (i in 0 until n) {
        val (pos, color, tilt) = JAR_SPOTS[i]
        var (x, y) = pos
        if (i == n - 1 && drop < 1f) y = 4f + (y - 4f) * (1f - (1f - drop) * (1f - drop))
        rotate(tilt, Offset(x + 6f, y + 4f)) {
            drawRoundRect(paperColor(color, dark), Offset(x, y), Size(12f, 8f), CornerRadius(1.5f))
            drawRoundRect(stroke, Offset(x, y), Size(12f, 8f), CornerRadius(1.5f), style = Stroke(0.7f))
        }
    }
    if (n >= 3) drawPath(heartPath(29f, 55.5f, 2.5f), rose)
    drawRoundRect(stroke, Offset(4f, 20f), Size(38f, 40f), CornerRadius(9f), style = Stroke(1.5f))
    drawLine(Color.White.copy(alpha = if (dark) 0.35f else 0.85f), Offset(8f, 25f), Offset(8f, 53f), 2f)
    drawRoundRect(glass, Offset(9f, 13f), Size(28f, 8f), CornerRadius(3f))
    drawRoundRect(stroke, Offset(9f, 13f), Size(28f, 8f), CornerRadius(3f), style = Stroke(1.5f))
    // Korken: hebt sich, solange ein Zettel hineinfällt
    val lift = if (drop < 1f) (if (drop < 0.15f) drop / 0.15f else if (drop > 0.85f) (1f - drop) / 0.15f else 1f) else 0f
    rotate(-18f * lift, Offset(11f, 14f)) {
        translate(0f, -5f * lift) {
            drawRoundRect(cork, Offset(11f, 4f), Size(24f, 10f), CornerRadius(3f))
            drawRoundRect(corkEdge, Offset(11f, 4f), Size(24f, 10f), CornerRadius(3f), style = Stroke(1.2f))
        }
    }
    // Schleife
    val k = 0.34f; val bx = 23f; val by = 17f
    drawPath(Path().apply {
        moveTo(bx, by); cubicTo(bx - 10f * k, by - 14f * k, bx - 30f * k, by - 12f * k, bx - 26f * k, by); cubicTo(bx - 23f * k, by + 9f * k, bx - 8f * k, by + 4f * k, bx, by); close()
        moveTo(bx, by); cubicTo(bx + 10f * k, by - 14f * k, bx + 30f * k, by - 12f * k, bx + 26f * k, by); cubicTo(bx + 23f * k, by + 9f * k, bx + 8f * k, by + 4f * k, bx, by); close()
    }, rose)
    drawCircle(rose, 6f * k, Offset(bx, by))
    if (unread) {
        rotate(12f, Offset(42f, 44f)) {
            drawRoundRect(paperColor("rose", dark), Offset(36f, 34f), Size(13f, 18f), CornerRadius(2f))
            drawRoundRect(rose, Offset(36f, 34f), Size(13f, 18f), CornerRadius(2f), style = Stroke(1.2f))
            drawPath(heartPath(42.5f, 43f, 2.6f), rose)
        }
    }
}

// ------------------------------------------------------------------------------------------------ Ideenglas (60 x 56, Ursprung wie drawIdeaJar)

internal fun DrawScope.drawIdeaJarDyn(dark: Boolean, ideas: Int, label: String) {
    val glass = (if (dark) Color(0xFF6F8FB5) else Color(0xFFDDEFF5)).copy(alpha = 0.55f)
    val glassEdge = if (dark) Color(0xFF9DBBDD) else Color(0xFF9CC9D8)
    val lid = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    val ink = if (dark) Color(0xFF5A3A10) else Color(0xFF7A4A10)
    val paper = if (dark) Color(0xFFF1E8D6) else Color(0xFFFFFBF1)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFB8325F)
    val notes = if (dark) listOf(Color(0xFFEBA3BA), Color(0xFFF2C979), Color(0xFF9FD1B5), Color(0xFFAEB9EE))
    else listOf(Color(0xFFF9B4C8), Color(0xFFFFD98A), Color(0xFFBFE3CF), Color(0xFFC9D2F5))
    drawOval(Color.Black.copy(alpha = if (dark) 0.38f else 0.20f), Offset(30f, 62.5f), Size(60f, 11f))
    val body = Path().apply {
        moveTo(34f, 22f); quadraticBezierTo(30f, 28f, 30f, 40f); lineTo(30f, 62f); quadraticBezierTo(30f, 68f, 38f, 68f)
        lineTo(82f, 68f); quadraticBezierTo(90f, 68f, 90f, 62f); lineTo(90f, 40f); quadraticBezierTo(90f, 28f, 86f, 22f); close()
    }
    drawPath(body, glass)
    // Von unten nach oben: so viele Zettel wie offene Ideen (höchstens zehn)
    val spots = listOf(-20f to 60f, 20f to 60f, -12f to 43f, 12f to 44f, 0f to 37f, -21f to 51f, 21f to 51f, -6f to 30f, 16f to 31f, -18f to 32f)
    val rots = listOf(-14f, 8f, -6f, 18f, -12f, 10f, -20f, 6f, 14f, -8f)
    for (i in 0 until ideas.coerceIn(0, spots.size)) {
        val (dx, y) = spots[i]
        withTransform({ translate(60f + dx, y); rotate(rots[i], Offset.Zero) }) {
            drawRoundRect(notes[i % 4], Offset(-8f, -6f), Size(16f, 12f), CornerRadius(1.5f))
            drawLine(ink.copy(alpha = 0.35f), Offset(-5f, -2f), Offset(5f, -2f), 1f, StrokeCap.Round)
            drawLine(ink.copy(alpha = 0.35f), Offset(-5f, 2f), Offset(2f, 2f), 1f, StrokeCap.Round)
        }
    }
    drawPath(body, glassEdge, style = Stroke(2f))
    drawPath(Path().apply { moveTo(36f, 30f); quadraticBezierTo(34f, 44f, 35f, 60f) }, Color.White.copy(alpha = 0.6f), style = Stroke(3f, cap = StrokeCap.Round))
    drawRoundRect(lid, Offset(33f, 12f), Size(54f, 11f), CornerRadius(3.5f))
    drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(33f, 12f), Size(54f, 3.5f), CornerRadius(1.7f))
    drawRoundRect(Color(0xFFC98A2E).copy(alpha = 0.6f), Offset(33f, 19.5f), Size(54f, 3.5f), CornerRadius(1.7f))
    rotate(-3f, Offset(60f, 55f)) {
        drawRoundRect(paper, Offset(46f, 49f), Size(28f, 13f), CornerRadius(2f))
        drawIntoCanvas { cv ->
            val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = ink.toArgb(); textSize = 10f; textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create("cursive", android.graphics.Typeface.BOLD)
            }
            cv.nativeCanvas.drawText(label, 60f, 58.6f, pt)
        }
    }
    if (ideas == 0) drawPath(heartPath(60f, 44f, 1.6f), rose.copy(alpha = 0.5f))
}

// ------------------------------------------------------------------------------------------------ Teelicht (24 x 34)

/** [left]: Anteil der Zeit, der noch bleibt (1 = gerade angezündet, Wachs voll), [sway]: Neigung der Flamme in Grad. */
internal fun DrawScope.drawCandleDyn(dark: Boolean, lit: Boolean, left: Float, sway: Float = 0f) {
    val wax = if (dark) Color(0xFFEDE3D3) else Color(0xFFFFF8EC)
    val rim = if (dark) Color(0xFFE7A9BD) else Color(0xFFF2B8C9)
    val glass = if (dark) Color(0x33C9D6F0) else Color(0x66FFFFFF)
    val glassEdge = if (dark) Color(0xFF7C70B8) else Color(0xFFB9AEDB)
    val base = if (dark) Color(0xFF6B4430) else Color(0xFF8E5F3A)
    val glow = Color(0xFFFFD27A)
    val top = 18f + (1f - left.coerceIn(0f, 1f)) * 8f
    if (lit) drawCircle(
        androidx.compose.ui.graphics.Brush.radialGradient(listOf(glow.copy(alpha = if (dark) 0.42f else 0.34f), glow.copy(alpha = 0f)), center = Offset(12f, top - 6f), radius = 22f),
        radius = 22f, center = Offset(12f, top - 6f)
    )
    drawRoundRect(base, Offset(2f, 31f), Size(20f, 3f), CornerRadius(1.5f))
    drawRoundRect(glass, Offset(3f, 14f), Size(18f, 18f), CornerRadius(3f))
    drawRoundRect(wax, Offset(5f, top), Size(14f, 30f - top), CornerRadius(2f))
    drawRoundRect(rim, Offset(5f, top), Size(14f, 2.4f), CornerRadius(1.2f))
    drawRoundRect(glassEdge, Offset(3f, 14f), Size(18f, 18f), CornerRadius(3f), style = Stroke(1.2f))
    drawLine(Color(0xFF4A3426), Offset(12f, top + 0.2f), Offset(12f, top - 3.2f), strokeWidth = 1.2f)
    if (lit) rotate(sway, Offset(12f, top - 3f)) {
        translate(0f, top - 18f) {
            drawPath(Path().apply {
                moveTo(12f, 3f); cubicTo(14.8f, 6.6f, 15.6f, 9.6f, 15.2f, 11.6f); cubicTo(14.8f, 13.6f, 13.4f, 14.8f, 12f, 14.8f)
                cubicTo(10.6f, 14.8f, 9.2f, 13.6f, 8.8f, 11.6f); cubicTo(8.4f, 9.6f, 9.2f, 6.6f, 12f, 3f); close()
            }, Color(0xFFF2A93B))
            drawPath(Path().apply {
                moveTo(12f, 7.6f); cubicTo(13.4f, 9.4f, 13.8f, 11f, 13.5f, 12.2f); cubicTo(13.2f, 13.3f, 12.6f, 13.9f, 12f, 13.9f)
                cubicTo(11.4f, 13.9f, 10.8f, 13.3f, 10.5f, 12.2f); cubicTo(10.2f, 11f, 10.6f, 9.4f, 12f, 7.6f); close()
            }, Color(0xFFFFE6A3))
        }
    }
    drawLine(Color.White.copy(alpha = if (dark) 0.25f else 0.7f), Offset(5.4f, 16.5f), Offset(5.4f, 27f), strokeWidth = 1f)
}

// ------------------------------------------------------------------------------------------------ Geschenke auf dem Tisch (Gutscheine)

/** Ein Geschenk (40 x 38 wie auf dem Tisch), [open]: der Deckel ist gehoben und ein Gutschein schaut heraus. */
private fun DrawScope.gift(c: FurnColors, x: Float, y: Float, k: Float, box: Color, lid: Color, open: Boolean = false) {
    withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) {
        rrect(Color.Black, 1f, 36f, 40f, 3f, 1.5f, alpha = 0.14f)
        if (open) {
            // Gutschein schaut heraus
            rotate(-8f, Offset(20f, 10f)) {
                rrect(Color.White, 8f, -2f, 24f, 16f, 2f)
                rrect(c.sage, 8f, -2f, 24f, 4f, 2f)
                drawLine(c.sub, Offset(12f, 7f), Offset(26f, 7f), 1.2f, StrokeCap.Round)
            }
        }
        rrect(box, 0f, 12f, 40f, 26f, 3f); rrect(Color.White, 16f, 12f, 8f, 26f, alpha = 0.5f)
        val lidY = if (open) -6f else 2f
        rotate(if (open) -16f else 0f, Offset(0f, lidY + 12f)) {
            rrect(lid, -3f, lidY, 46f, 12f, 3f); rrect(Color.White, 16f, lidY, 8f, 12f, alpha = 0.5f)
            drawPath(Path().apply {
                moveTo(20f, lidY); cubicTo(12f, lidY - 12f, 0f, lidY - 4f, 10f, lidY + 2f)
                moveTo(20f, lidY); cubicTo(28f, lidY - 12f, 40f, lidY - 4f, 30f, lidY + 2f)
            }, c.rose, style = Stroke(3f, cap = StrokeCap.Round))
        }
    }
}

/** [count]: offene Gutscheine (0 bis 3), [confirm]: einer wartet auf Bestätigung. Ursprung: Mitte des Läufers auf der Tischplatte. */
internal fun DrawScope.drawGiftsDyn(dark: Boolean, count: Int, confirm: Boolean) {
    val c = FurnColors(dark)
    when (count.coerceIn(0, 3)) {
        0 -> {
            // Kein offener Gutschein: ein Briefumschlag liegt flach auf dem Läufer
            rrect(Color.Black, -15f, 31f, 32f, 4f, 2f, alpha = 0.12f)
            rrect(if (dark) Color(0xFFEDE8FA) else Color.White, -16f, 20f, 32f, 13f, 2f)
            drawPath(Path().apply { moveTo(-16f, 20f); lineTo(0f, 28f); lineTo(16f, 20f) }, c.sub.copy(alpha = 0.6f), style = Stroke(1.1f))
            drawPath(heartPath(0f, 27.5f, 1.8f), c.rose)
        }
        1 -> gift(c, -24f, -2f, 1.2f, c.rose, c.honey, open = confirm)
        2 -> { gift(c, -34f, 2f, 1.05f, c.sage, c.rose); gift(c, -6f, 8f, 0.9f, c.rose, c.honey, open = confirm) }
        else -> { gift(c, -40f, 6f, 0.95f, c.sage, c.rose); gift(c, 2f, 10f, 0.85f, c.dusk, c.honey); gift(c, -34f, -23f, 0.8f, c.rose, c.honey, open = confirm) }
    }
}

// ------------------------------------------------------------------------------------------------ Spielbrett (wie auf dem Tisch)

internal enum class BoardGame { IDLE, INVITE, MY_TURN, THEIR_TURN }

/** [hop]: Höhe des schwebenden Steins (0 bis 1) bei „du bist dran“. Ursprung wie im Tisch (95, 622). */
internal fun DrawScope.drawGameBoardDyn(dark: Boolean, state: BoardGame, hop: Float = 0.6f) {
    val c = FurnColors(dark)
    drawPath(Path().apply { moveTo(25f, 10f); lineTo(64f, 10f); lineTo(70.5f, 30f); lineTo(18.5f, 30f); close() }, c.dusk)
    for (r in 0 until 4) for (col in 0 until 4) {
        val w = 9.2f + r * 0.8f
        val x0 = 26f - r * 1.6f + col * w
        val y0 = 11f + r * 4.7f
        drawPath(Path().apply { moveTo(x0 + 0.4f, y0); lineTo(x0 + w - 0.4f, y0); lineTo(x0 + w - 0.2f, y0 + 4.5f); lineTo(x0 + 0.2f, y0 + 4.5f); close() },
            if ((r + col) % 2 == 0) c.rose else c.honey, alpha = 0.92f)
    }
    val rosePiece = Color(0xFFD9547E); val violet = Color(0xFF7A52D6)
    when (state) {
        BoardGame.IDLE -> {
            // Ruhe: die Steine stehen ordentlich am Rand
            for (i in 0 until 3) { drawCircle(rosePiece, 3.2f, Offset(74f + i * 0f, 26f - i * 5f)) }
            for (i in 0 until 3) { drawCircle(violet, 3.2f, Offset(81f, 26f - i * 5f)) }
        }
        BoardGame.INVITE -> {
            drawCircle(rosePiece, 4f, Offset(36f, 17f)); drawCircle(violet, 4.4f, Offset(52f, 25f))
            // Umschlag mit Herzsiegel lehnt am Brett
            rotate(-10f, Offset(78f, 20f)) {
                rrect(Color.Black, 69f, 12f, 22f, 15f, 2f, alpha = 0.12f)
                rrect(if (dark) Color(0xFFEDE8FA) else Color.White, 68f, 10f, 22f, 15f, 2f)
                drawPath(Path().apply { moveTo(68f, 10f); lineTo(79f, 18f); lineTo(90f, 10f) }, c.sub.copy(alpha = 0.6f), style = Stroke(1f))
                drawCircle(c.rose, 3.2f, Offset(79f, 18f)); drawPath(heartPath(79f, 17.8f, 1.3f), Color.White)
            }
        }
        BoardGame.MY_TURN -> {
            drawCircle(rosePiece, 4f, Offset(36f, 17f))
            // Der eigene Stein schwebt über dem Brett und wartet auf den Zug
            val lift = 4f + 6f * hop
            drawOval(Color.Black.copy(alpha = 0.18f - 0.08f * hop), Offset(47f - 3f * (1f - hop * 0.3f), 24f), Size(10f - 2f * hop, 3f))
            drawCircle(violet, 4.4f, Offset(52f, 25f - lift)); drawCircle(Color.White, 1.2f, Offset(50.8f, 23.8f - lift), alpha = 0.5f)
        }
        BoardGame.THEIR_TURN -> {
            drawCircle(rosePiece, 4f, Offset(36f, 17f)); drawCircle(violet, 4.4f, Offset(52f, 25f))
            // Sanduhr neben dem Brett: die andere Person ist dran
            withTransform({ translate(78f, 12f) }) {
                rrect(c.woodDark, -5f, 0f, 10f, 2f, 1f); rrect(c.woodDark, -5f, 16f, 10f, 2f, 1f)
                drawPath(Path().apply { moveTo(-4f, 2f); lineTo(4f, 2f); lineTo(0.8f, 9f); lineTo(4f, 16f); lineTo(-4f, 16f); lineTo(-0.8f, 9f); close() }, Color.White.copy(alpha = 0.8f))
                drawPath(Path().apply { moveTo(-2.5f, 16f); lineTo(2.5f, 16f); lineTo(0f, 12f); close() }, c.honey)
                drawPath(Path().apply { moveTo(-2.4f, 4f); lineTo(2.4f, 4f); lineTo(0f, 7.5f); close() }, c.honey)
            }
        }
    }
}
