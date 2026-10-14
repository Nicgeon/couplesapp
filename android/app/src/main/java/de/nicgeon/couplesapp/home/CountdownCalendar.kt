@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package de.nicgeon.couplesapp.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.countdown.SymbolTone
import de.nicgeon.couplesapp.countdown.drawSymbol
import de.nicgeon.couplesapp.countdown.symbolOf
import kotlin.math.roundToInt

// Abreißkalender an der Wohnzimmerwand (Entwurf „Abreißkalender mit Countdown“): ein Blatt im Block, oben das Band mit „Noch“, in der Mitte die Zahl,
// unten der Name in Handschrift, rechts oben das Symbol des Termins. Violett bis dahin, honigfarben am Tag davor, rosé am Tag selbst, grau und leer ohne Termin.
// Gezeichnet im Raster 0..80 × 0..96 (Entwurfseinheiten der Szene); nichts blinkt oder bewegt sich.

/** Größe des Kalenders in Entwurfseinheiten und sein Platz an der Wand (rechts, unter dem Bilderrahmen, über dem Sessel). */
internal const val CAL_X = 296f
internal const val CAL_Y = 346f
internal const val CAL_W = 80f
internal const val CAL_H = 96f

private val NumberFont = FontFamily(Font(R.font.bricolage_grotesque, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))))
private val LabelFont = FontFamily(
    Font(R.font.figtree, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.figtree, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800)))
)
private val HandFont = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))

/** Die Texte auf dem Blatt; aus den Ressourcen, damit der Sprachwechsel greift. */
internal class CalendarTexts(val headIn: String, val headTomorrow: String, val headToday: String, val headNew: String, val unitDay: String, val unitDays: String, val newName: String)

/** Alles, was zum Zeichnen des Blatts gebraucht wird: Textmesser, Schriften und Texte. */
internal class CalendarKit(val measurer: TextMeasurer, val texts: CalendarTexts)

@Composable
internal fun rememberCalendarKit(): CalendarKit {
    val measurer = rememberTextMeasurer(cacheSize = 16)
    return remember(measurer) {
        CalendarKit(
            measurer,
            CalendarTexts(
                t(R.string.countdown_cal_head_in), t(R.string.countdown_cal_head_tomorrow), t(R.string.countdown_cal_head_today), t(R.string.countdown_cal_head_new),
                t(R.string.countdown_cal_unit_day), t(R.string.countdown_cal_unit_days), t(R.string.countdown_cal_new_name)
            )
        )
    }
}

/** Wie [rememberCalendarKit], aber ohne Komposition (Widgets, Hintergrund): der Textmesser löst die Schriften über den Kontext auf. */
internal fun createCalendarKit(context: android.content.Context): CalendarKit {
    val measurer = TextMeasurer(
        androidx.compose.ui.text.font.createFontFamilyResolver(context), androidx.compose.ui.unit.Density(context),
        androidx.compose.ui.unit.LayoutDirection.Ltr, 16
    )
    return CalendarKit(
        measurer,
        CalendarTexts(
            t(R.string.countdown_cal_head_in), t(R.string.countdown_cal_head_tomorrow), t(R.string.countdown_cal_head_today), t(R.string.countdown_cal_head_new),
            t(R.string.countdown_cal_unit_day), t(R.string.countdown_cal_unit_days), t(R.string.countdown_cal_new_name)
        )
    )
}

private class CalPalette(
    val shadow: Float, val stack: Color, val stack2: Color, val sheet: Color, val ring: Color, val ringBar: Color,
    val violet: Pair<Color, Color>, val honey: Pair<Color, Color>, val rose: Pair<Color, Color>, val grey: Pair<Color, Color>, val confetti: List<Color>
)

private val INK = Color(0xFF4B2F94)
private val SUB = Color(0xFF7C6FA3)

private val LightCal = CalPalette(
    0.18f, Color(0xFFC9B6E6), Color(0xFFDBCBF0), Color(0xFFFFFFFF), Color(0xFF2A1F4A), Color(0xFFCFC3EA),
    Color(0xFF7A52D6) to Color(0xFFFFFFFF), Color(0xFFE9A23B) to Color(0xFF4A2E08), Color(0xFFD9547E) to Color(0xFFFFFFFF), Color(0xFFC9BEDF) to Color(0xFF4B2F94),
    listOf(Color(0xFFD9547E), Color(0xFFE9A23B), Color(0xFF5FA77C), Color(0xFF7A52D6), Color(0xFF5B6FB5))
)
private val DarkCal = CalPalette(
    0.35f, Color(0xFF3A2C6E), Color(0xFF4A3A86), Color(0xFFF1ECFF), Color(0xFF1A1230), Color(0xFF6B5BA8),
    Color(0xFFB79CFF) to Color(0xFF241A4D), Color(0xFFF2B75B) to Color(0xFF3A2410), Color(0xFFF28BA8) to Color(0xFF3A1024), Color(0xFF5A4B8E) to Color(0xFFF1ECFF),
    listOf(Color(0xFFF28BA8), Color(0xFFF2B75B), Color(0xFF8CC4A0), Color(0xFFB79CFF), Color(0xFF9DAEEA))
)

/** Die fünf Festfarben (Rosé, Honig, Salbei, Violett, Dämmerblau) für Konfetti, Wimpel und Hüte, im hellen und dunklen Thema. */
internal fun festiveColors(dark: Boolean): List<Color> = (if (dark) DarkCal else LightCal).confetti

/** Farbe des Symbol-Abzeichens: dunkle, auf beiden Hintergründen tragende Töne (weißes Symbol darauf). */
private fun badgeColor(tone: SymbolTone): Color = when (tone) {
    SymbolTone.ROSE -> Color(0xFFB8325F)
    SymbolTone.HONEY -> Color(0xFFB9741A)
    SymbolTone.DUSK -> Color(0xFF4A5CA6)
    SymbolTone.SAGE -> Color(0xFF3F8A5F)
    SymbolTone.PRIMARY -> Color(0xFF6A44C4)
}

private val bandPath: Path by lazy { PathParser().parsePathString("M4 13a5 5 0 0 1 5-5h54a5 5 0 0 1 5 5v13h-64z").toPath() }
private val curlPath: Path by lazy { PathParser().parsePathString("M68 70l-12 14h9a3 3 0 0 0 3-3z").toPath() }

/** Zeichenstellen für Konfetti auf dem Blatt am Tag selbst: x, y, Drehung. */
private val SHEET_CONFETTI = listOf(Triple(12f, 31f, 20f), Triple(58f, 33f, -25f), Triple(20f, 58f, -15f), Triple(53f, 56f, 30f), Triple(30f, 30f, 10f), Triple(45f, 62f, -20f))

/** Konfetti über der Szene am Tag selbst: feststehend, nichts bewegt sich oder blinkt. x, y, Drehung in Entwurfskoordinaten der Szene. */
internal val ROOM_CONFETTI = listOf(
    Triple(30f, 190f, 20f), Triple(92f, 250f, -25f), Triple(150f, 215f, 15f), Triple(236f, 205f, -20f), Triple(300f, 296f, 30f),
    Triple(352f, 330f, -10f), Triple(276f, 318f, 25f), Triple(330f, 270f, 5f), Triple(60f, 330f, 35f), Triple(196f, 330f, -30f)
)

internal fun DrawScope.drawRoomConfetti(dark: Boolean) {
    val colors = (if (dark) DarkCal else LightCal).confetti
    ROOM_CONFETTI.forEachIndexed { i, (x, y, r) ->
        withTransform({ rotate(r, Offset(x + 2.5f, y + 4f)) }) { rr(colors[i % colors.size], x, y, 5f, 8f, 1.5f, alpha = 0.85f) }
    }
}

private fun DrawScope.calText(
    kit: CalendarKit, text: String, cx: Float, baseline: Float, size: Float, family: FontFamily, weight: FontWeight, color: Color, spacing: Float = 0f, maxWidth: Float = 0f
) {
    val style = TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.toSp(), letterSpacing = spacing.toSp(), color = color)
    val constraints = if (maxWidth > 0f) Constraints(maxWidth = maxWidth.roundToInt()) else Constraints()
    val layout = kit.measurer.measure(text, style, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = constraints, layoutDirection = layoutDirection, density = this)
    drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, baseline - layout.firstBaseline))
}

/** Wie [calText], aber verkleinert die Schrift, bis der Text in [maxWidth] passt (Schild „n Jahre“, wenn die Zahl groß wird). */
internal fun DrawScope.fitText(kit: CalendarKit, text: String, cx: Float, baseline: Float, size: Float, family: FontFamily, weight: FontWeight, color: Color, maxWidth: Float) {
    fun measure(px: Float) = kit.measurer.measure(
        text, TextStyle(fontFamily = family, fontWeight = weight, fontSize = px.toSp(), color = color), softWrap = false, maxLines = 1, layoutDirection = layoutDirection, density = this
    )
    var px = size
    var layout = measure(px)
    if (layout.size.width > maxWidth) { px = size * maxWidth / layout.size.width; layout = measure(px) }
    drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, baseline - layout.firstBaseline))
}

internal val NumberFontFamily get() = NumberFont

/**
 * Zeichnet den Kalender im Raster 0..80 × 0..96 an der aktuellen Stelle. [face] ist der Zustand: ein Termin (n Tage, morgen, heute), leer („Neu“)
 * oder [CountdownCalendar.Hidden] (nichts).
 */
internal fun DrawScope.drawCountdownCalendar(e: CouplesExtras, face: CountdownCalendar, kit: CalendarKit) {
    if (face is CountdownCalendar.Hidden) return
    val p = if (e.isDark) DarkCal else LightCal
    val next = face as? CountdownCalendar.Next
    val days = next?.days ?: 0
    val band = when {
        next == null -> p.grey
        days == 0 -> p.rose
        days == 1 -> p.honey
        else -> p.violet
    }
    val texts = kit.texts
    val head = when { next == null -> texts.headNew; days == 0 -> texts.headToday; days == 1 -> texts.headTomorrow; else -> texts.headIn }
    val tone = next?.let { symbolOf(it.icon).tone }
    val badge = tone?.let { badgeColor(it) }

    withTransform({ rotate(3f, Offset(40f, 50f)) }) {
        rr(Color.Black, 11f, 17.5f, 64f, 76f, 5f, alpha = p.shadow)
        rr(p.stack, 11f, 12f, 64f, 76f, 5f)
        rr(p.stack2, 7f, 10f, 64f, 76f, 5f)
        rr(p.sheet, 4f, 8f, 64f, 76f, 5f)
        drawPath(bandPath, band.first)
        rr(Color.White, 4f, 8f, 64f, 9f, 5f, alpha = 0.16f)
        drawCircle(p.ring, 3.6f, Offset(22f, 8f)); drawCircle(p.ring, 3.6f, Offset(50f, 8f))
        rr(p.ringBar, 20.4f, 1f, 3.2f, 8f, 1.6f); rr(p.ringBar, 48.4f, 1f, 3.2f, 8f, 1.6f)
        calText(kit, head, 36f, 22.4f, 7.4f, LabelFont, FontWeight.ExtraBold, band.second, spacing = 1.4f)

        when {
            next == null -> {
                drawPath(Path().apply { moveTo(36f, 36f); lineTo(36f, 56f); moveTo(26f, 46f); lineTo(46f, 46f) }, SUB, style = Stroke(3.2f, cap = StrokeCap.Round))
                drawRoundRect(
                    SUB, Offset(10f, 31f), androidx.compose.ui.geometry.Size(52f, 30f), androidx.compose.ui.geometry.CornerRadius(8f), alpha = 0.7f,
                    style = Stroke(1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
                )
            }
            days == 0 -> {
                SHEET_CONFETTI.forEachIndexed { i, (x, y, r) ->
                    withTransform({ rotate(r, Offset(x + 1.5f, y + 2.5f)) }) { rr(p.confetti[i % p.confetti.size], x, y, 3f, 5f, 1f) }
                }
                withTransform({ translate(24f, 30f) }) { drawSymbol(next.icon, badge!!, 2.2f) }
            }
            else -> {
                val num = if (days == 1) "1" else days.toString()
                val size = when (num.length) { 1 -> 34f; 2 -> 30f; 3 -> 24f; 4 -> 19f; 5 -> 16f; else -> 13f }
                calText(kit, num, 36f, if (num.length < 3) 55f else 53f, size, NumberFont, FontWeight.ExtraBold, INK)
                calText(kit, if (days == 1) texts.unitDay else texts.unitDays, 36f, 64f, 6.6f, LabelFont, FontWeight.Bold, SUB, spacing = 1.3f)
            }
        }
        drawLine(INK.copy(alpha = 0.16f), Offset(17f, 68.2f), Offset(55f, 68.2f), 1.2f, StrokeCap.Round)
        calText(kit, next?.name ?: texts.newName, 36f, 77.5f, 11.5f, HandFont, FontWeight.Bold, if (next == null) SUB else INK, maxWidth = 56f)
        drawPath(curlPath, p.stack2)
    }

    // Symbol des Termins als Abzeichen am Rand des Blatts (bei „heute“ steht es groß im Blatt)
    if (next != null && days >= 1 && badge != null) {
        drawCircle(badge, 11f, Offset(70f, 22f), alpha = 0.22f)
        drawCircle(badge, 8f, Offset(70f, 22f))
        drawCircle(e.wall, 8f, Offset(70f, 22f), style = Stroke(2f))
        withTransform({ translate(64.2f, 16.2f); scale(0.48f, 0.48f, pivot = Offset.Zero) }) { drawSymbol(next.icon, Color.White, 2.6f) }
    }
}
