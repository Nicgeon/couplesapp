@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package de.nicgeon.couplesapp.review

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodColorOf
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as JTextStyle

/**
 * Rückblick als Datei zum Teilen: eine Karte (PNG) oder der Brief (PDF). Alles entsteht auf dem Gerät; Antworten und Foto sind nur
 * dabei, wenn [includePrivate] gesetzt ist (Standard im Teilen-Blatt: aus).
 */
object ReviewExport {
    private val ICON_SPROUT = "M12 21v-9M12 12c0-4 3-6 7-6 0 4-3 6-7 6zM12 14c0-3-2-5-6-5 0 3 2 5 6 5z"
    private val ICON_HEART = "M12 20s-7-4.6-7-10a4 4 0 0 1 7-2.4A4 4 0 0 1 19 10c0 5.4-7 10-7 10z"
    private val ICON_CHAT = "M4 5h16v11H9l-5 4z"
    private val ICON_PAW = "M12 20c-2.5 0-5-1.5-5-3.5 0-1.8 2.2-3.5 5-3.5s5 1.7 5 3.5c0 2-2.5 3.5-5 3.5zM6.5 10h.01M9.5 6.5h.01M14.5 6.5h.01M17.5 10h.01"

    private fun sans(context: Context) = FontFamily(
        androidx.compose.ui.text.font.Font(R.font.figtree, FontWeight.Normal, variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(400))),
        androidx.compose.ui.text.font.Font(R.font.figtree, FontWeight.Bold, variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(700)))
    )

    private val display = FontFamily(
        androidx.compose.ui.text.font.Font(R.font.bricolage_grotesque, FontWeight.ExtraBold, variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(800)))
    )

    private class Ctx(context: Context, val density: Density = Density(1f, 1f)) {
        val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
        val scope = CanvasDrawScope()
        val sans = sans(context)
        fun measure(text: AnnotatedString, style: TextStyle, width: Float): TextLayoutResult = measurer.measure(text, style, constraints = Constraints(maxWidth = width.toInt()))
        fun measure(text: String, style: TextStyle, width: Float) = measure(AnnotatedString(text), style, width)
    }

    private fun DrawScope.icon(d: String, x: Float, y: Float, size: Float, color: Color, stroke: Float = 2f) {
        val path = PathParser().parsePathString(d).toPath()
        withTransform({ translate(x, y); scale(size / 24f, size / 24f, pivot = Offset.Zero) }) {
            drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    private fun weekRange(w: ReviewWeek): String = runCatching {
        val f = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppLocale.locale())
        "${f.format(LocalDate.parse(w.weekStart))} – ${f.format(LocalDate.parse(w.weekEnd))}"
    }.getOrDefault("")

    private fun shortRange(w: ReviewWeek): String = runCatching {
        val a = LocalDate.parse(w.weekStart); val b = LocalDate.parse(w.weekEnd)
        "${a.dayOfMonth}.–${b.dayOfMonth}. ${b.month.getDisplayName(JTextStyle.FULL, AppLocale.locale())}".uppercase()
    }.getOrDefault("")

    private fun outFile(context: Context, name: String): File = File(context.cacheDir, "shared").also { it.mkdirs(); it.listFiles()?.forEach { f -> f.delete() } }.let { File(it, name) }

    // ------------------------------------------------------------------------------------------------------------------------
    // Karte (PNG, 1080 x 1440)
    // ------------------------------------------------------------------------------------------------------------------------
    fun card(context: Context, w: ReviewWeek, myName: String, partnerName: String, includePrivate: Boolean, photo: Bitmap?): File {
        val W = 1080; val H = 1440
        val bmp = ImageBitmap(W, H)
        val cv = Ctx(context)
        val canvas = Canvas(bmp)
        val white = Color.White
        cv.scope.draw(cv.density, LayoutDirection.Ltr, canvas, Size(W.toFloat(), H.toFloat())) {
            drawRect(Brush.linearGradient(listOf(Color(0xFF5B3FC4), Color(0xFFB8325F)), Offset.Zero, Offset(W * 0.5f, H.toFloat())), size = size)
            drawCircle(white.copy(alpha = 0.08f), 330f, Offset(990f, 1290f))
            drawText(cv.measure(t(R.string.card_dates_week, shortRange(w), w.weekIndex), TextStyle(color = white.copy(alpha = 0.9f), fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontFamily = cv.sans), 900f), topLeft = Offset(72f, 72f))
            val title = cv.measure(t(R.string.card_title), TextStyle(color = white, fontSize = 92.sp, lineHeight = 96.sp, fontWeight = FontWeight.ExtraBold, fontFamily = display), 900f)
            drawText(title, topLeft = Offset(72f, 130f))
            var y = 130f + title.size.height + 40f
            if (includePrivate && photo != null) {
                val ph = 350f; val pw = 936f
                val r = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(72f, y, 72f + pw, y + ph, CornerRadius(54f))) }
                clipPath(r) {
                    val ib = photo.asImageBitmap()
                    val srcRatio = ib.width.toFloat() / ib.height; val target = pw / ph
                    val (sw, sh) = if (srcRatio > target) (ib.height * target).toInt() to ib.height else ib.width to (ib.width / target).toInt()
                    drawImage(ib, srcOffset = androidx.compose.ui.unit.IntOffset((ib.width - sw) / 2, (ib.height - sh) / 2), srcSize = androidx.compose.ui.unit.IntSize(sw, sh), dstOffset = androidx.compose.ui.unit.IntOffset(72, y.toInt()), dstSize = androidx.compose.ui.unit.IntSize(pw.toInt(), ph.toInt()))
                }
                y += ph + 40f
            }
            val rows = buildList {
                add(Triple(ICON_SPROUT, "${w.daysComplete} / 7", t(R.string.card_row_days)))
                if (w.streak > 0) add(Triple(ICON_HEART, "${w.streak}", t(R.string.card_row_streak)))
                if (w.daily.answered > 0) add(Triple(ICON_CHAT, "${w.daily.answered}", t(R.string.card_row_questions)))
                if (RecapPlan.touchTotal(w) > 0) add(Triple(ICON_HEART, "${RecapPlan.touchTotal(w)}", t(R.string.card_row_touches)))
                if (w.lists.done > 0) add(Triple(ICON_CHAT, "${w.lists.done}", t(R.string.card_row_lists)))
                if (RecapPlan.hasPoints(w)) add(Triple(ICON_HEART, "${w.points.earned}", t(R.string.card_row_points)))
                if (RecapPlan.hasGames(w)) add(Triple(ICON_CHAT, "${w.games.played}", t(R.string.card_row_games)))
                val care = RecapPlan.petTotal(w)
                if (w.pet.name != null && care > 0) add(Triple(ICON_PAW, "$care×", t(R.string.card_row_pet, w.pet.title().orEmpty())))
            }
            val rowH = 128f
            val panelH = rows.size * rowH + 36f
            drawRoundRect(white, Offset(72f, y), Size(936f, panelH), CornerRadius(60f))
            rows.forEachIndexed { i, (ic, n, label) ->
                val ry = y + 18f + i * rowH
                drawRoundRect(Color(0xFFE9E0FA), Offset(108f, ry + 22f), Size(84f, 84f), CornerRadius(28f))
                icon(ic, 126f, ry + 40f, 48f, Color(0xFF4B2F94), 2.2f)
                drawText(cv.measure(label, TextStyle(color = Color(0xFF62577D), fontSize = 38.sp, fontWeight = FontWeight.Bold, fontFamily = cv.sans), 560f), topLeft = Offset(216f, ry + 40f))
                val num = cv.measure(n, TextStyle(color = Color(0xFF251B3A), fontSize = 60.sp, fontWeight = FontWeight.ExtraBold, fontFamily = display, textAlign = TextAlign.End), 300f)
                drawText(num, topLeft = Offset(972f - 300f, ry + 64f - num.size.height / 2f))
                if (i < rows.lastIndex) drawLine(Color(0xFF4B2F94).copy(alpha = 0.1f), Offset(108f, ry + rowH - 2f), Offset(972f, ry + rowH - 2f), 3f)
            }
            drawText(cv.measure("$myName & $partnerName", TextStyle(color = white.copy(alpha = 0.9f), fontSize = 36.sp, fontFamily = cv.sans), 600f), topLeft = Offset(72f, H - 110f))
            val brand = cv.measure("CouplesApp", TextStyle(color = white.copy(alpha = 0.9f), fontSize = 36.sp, fontFamily = cv.sans, textAlign = TextAlign.End), 400f)
            drawText(brand, topLeft = Offset(1008f - 400f, H - 110f))
        }
        val file = outFile(context, "wochenrueckblick-woche-${w.weekIndex}.png")
        file.outputStream().use { bmp.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    // ------------------------------------------------------------------------------------------------------------------------
    // Brief (PDF, A4 in Punkt)
    // ------------------------------------------------------------------------------------------------------------------------
    fun pdf(context: Context, w: ReviewWeek, myName: String, partnerName: String, includePrivate: Boolean, photo: Bitmap?): File {
        val PW = 595; val PH = 842; val M = 44f; val CW = PW - 2 * M
        val cv = Ctx(context)
        val doc = PdfDocument()
        val ink = Color(0xFF3A2A1A); val ink1 = Color(0xFF4B2F94); val ink2 = Color(0xFF1F6B7A); val soft = Color(0xFF7A6650)
        val paper = Color(0xFFFFFBF2); val honey = Color(0xFFE9A23B); val sage = Color(0xFF4F8A66)
        val hand = FontFamily(androidx.compose.ui.text.font.Font(R.font.caveat_medium, FontWeight.Medium), androidx.compose.ui.text.font.Font(R.font.caveat_bold, FontWeight.Bold))
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f
        val pageCount = intArrayOf(0)
        data class Pending(val draw: DrawScope.() -> Unit)
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PW, PH, pageNo).create())
            canvas = Canvas(page!!.canvas)
            y = M + 8f
            cv.scope.draw(cv.density, LayoutDirection.Ltr, canvas!!, Size(PW.toFloat(), PH.toFloat())) { drawRect(paper, size = size) }
        }
        fun draw(block: DrawScope.() -> Unit) = cv.scope.draw(cv.density, LayoutDirection.Ltr, canvas!!, Size(PW.toFloat(), PH.toFloat()), block)
        fun ensure(h: Float) { if (page == null || y + h > PH - M - 16f) newPage() }
        fun text(a: AnnotatedString, style: TextStyle, width: Float = CW, x: Float = M, gap: Float = 6f): Float {
            val l = cv.measure(a, style, width)
            ensure(l.size.height.toFloat())
            draw { drawText(l, topLeft = Offset(x, y)) }
            y += l.size.height + gap
            return l.size.height.toFloat()
        }
        fun text(s: String, style: TextStyle, width: Float = CW, x: Float = M, gap: Float = 6f) = text(AnnotatedString(s), style, width, x, gap)
        val body = TextStyle(color = ink, fontSize = 12.sp, lineHeight = 18.sp, fontFamily = cv.sans)
        val head = TextStyle(color = ink1, fontSize = 20.sp, fontFamily = hand, fontWeight = FontWeight.Bold)
        val handText = { c: Color -> TextStyle(color = c, fontSize = 17.sp, lineHeight = 19.sp, fontFamily = hand, fontWeight = FontWeight.Medium) }

        newPage()
        // Briefmarke und Kopf
        draw {
            drawRoundRect(Color(0xFF7A52D6), Offset(PW - M - 52f, y - 4f), Size(52f, 62f), CornerRadius(3f))
        }
        draw {
            drawText(cv.measure("${w.weekIndex}", TextStyle(color = Color.White, fontSize = 22.sp, fontFamily = display, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center), 52f), topLeft = Offset(PW - M - 52f, y + 6f))
            drawText(cv.measure(t(R.string.letter_stamp_week), TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 7.sp, fontFamily = cv.sans, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), 52f), topLeft = Offset(PW - M - 52f, y + 38f))
        }
        text(t(R.string.letter_greeting, myName, partnerName), TextStyle(color = ink1, fontSize = 30.sp, fontFamily = hand, fontWeight = FontWeight.Bold), width = CW - 70f, gap = 4f)
        val (title, sub) = when {
            w.daysComplete >= 7 -> R.string.review_hero_full_title to R.string.review_hero_full_sub
            w.daysComplete >= 4 -> R.string.review_hero_good_title to R.string.review_hero_good_sub
            w.daysComplete >= 1 -> R.string.review_hero_quiet_title to R.string.review_hero_quiet_sub
            else -> R.string.review_hero_still_title to R.string.review_hero_still_sub
        }
        text(buildAnnotatedString {
            append(t(R.string.letter_intro, w.weekIndex)); append(' ')
            withStyle(SpanStyle(background = Color(0xFFFFE08A), fontWeight = FontWeight.Bold)) { append(t(title)) }
            append(' '); append(t(R.string.letter_intro_was)); append(' '); append(t(sub))
        }, body, width = CW - 70f, gap = 4f)
        text(weekRange(w), TextStyle(color = soft, fontSize = 10.sp, fontFamily = cv.sans), gap = 12f)

        // Pflanze
        text(t(R.string.review_plant_title), head, gap = 4f)
        ensure(46f)
        draw {
            w.days.forEachIndexed { i, d ->
                val cx = M + CW / 14f + i * CW / 7f
                if (d.complete) {
                    drawCircle(sage, 15f, Offset(cx, y + 17f), style = Stroke(1.8f)); icon(ICON_SPROUT, cx - 9f, y + 8f, 18f, sage, 2.2f)
                } else drawCircle(Color(0xFFE8DCC2), 15f, Offset(cx, y + 17f), style = Stroke(1.5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                val dl = cv.measure(java.time.DayOfWeek.of(i + 1).getDisplayName(JTextStyle.SHORT, AppLocale.locale()).take(2), handText(soft), 40f)
                drawText(dl, topLeft = Offset(cx - dl.size.width / 2f, y + 36f))
            }
        }
        y += 62f
        text(buildString {
            append(if (w.daysComplete >= 7) t(R.string.review_plant_full) else t(R.string.review_plant_some, w.daysComplete))
            if (w.streak > 0) { append(' '); append(t(R.string.letter_plant_streak, w.streak)) }
        }, body, gap = 12f)

        // Stimmungen
        if (w.days.any { it.moodMine != null || it.moodPartner != null }) {
            text(t(R.string.review_mood_title), head, gap = 4f)
            ensure(70f)
            draw {
                listOf(myName to { d: de.nicgeon.couplesapp.core.network.ReviewDay -> d.moodMine }, partnerName to { d: de.nicgeon.couplesapp.core.network.ReviewDay -> d.moodPartner }).forEachIndexed { r, (name, pick) ->
                    val ry = y + r * 28f
                    drawText(cv.measure(name, handText(soft), 70f), topLeft = Offset(M, ry + 2f))
                    w.days.forEachIndexed { i, d ->
                        val cx = M + 80f + (CW - 80f) / 14f + i * (CW - 80f) / 7f
                        val c = moodColorOf(pick(d))
                        if (c != null) drawCircle(c, 9f, Offset(cx, ry + 12f)) else drawCircle(Color(0xFFE8DCC2), 9f, Offset(cx, ry + 12f), style = Stroke(1.2f))
                    }
                }
            }
            y += 62f
        }

        // Antworten und Foto: nur mit Zustimmung
        val h = w.daily.highlight
        if (includePrivate && h != null) {
            text(t(R.string.letter_answers), head, gap = 4f)
            text(h.question, TextStyle(color = ink, fontSize = 13.sp, lineHeight = 17.sp, fontFamily = display, fontWeight = FontWeight.ExtraBold), gap = 6f)
            text("$myName: „${h.myAnswer}“", handText(ink1), gap = 4f)
            text("$partnerName: „${h.partnerAnswer}“", handText(ink2), gap = 12f)
        }
        // Das Wochengespräch (nur wenn beide Briefe offen sind): beide Seiten, nur mit Zustimmung
        val talk = w.talk?.takeIf { it.mineSealed && it.partnerSealed && it.partner != null }
        if (includePrivate && talk != null) {
            val mine = talk.mine ?: de.nicgeon.couplesapp.talk.TalkAnswers()
            val theirs = talk.partner ?: de.nicgeon.couplesapp.talk.TalkAnswers()
            text(t(R.string.talk_letter_title), head, gap = 4f)
            text(t(R.string.talk_from_partner, partnerName), body, gap = 2f)
            theirs.thanks.forEach { text("– $it", handText(ink2), gap = 2f) }
            text(t(R.string.talk_mine_title, partnerName), body, gap = 2f)
            mine.thanks.forEach { text("– $it", handText(ink1), gap = 2f) }
            if (mine.wish.isNotBlank()) text(t(R.string.talk_letter_my_wish, mine.wish), body, gap = 2f)
            if (theirs.wish.isNotBlank()) text(t(R.string.talk_letter_partner_wish, partnerName, theirs.wish), body, gap = 2f)
            val dates = de.nicgeon.couplesapp.talk.TalkLogic.dates(talk)
            if (dates.isNotEmpty()) text(t(R.string.talk_letter_dates, dates.joinToString(" · ")), body, gap = 2f)
            y += 10f
        }
        // Die Danke-Zettel der Woche, nur mit Zustimmung
        if (includePrivate && w.thanks.isNotEmpty()) {
            text(t(R.string.letter_thanks_title), head, gap = 4f)
            text(tPlural(R.plurals.thanks_letter_count, w.thanks.size), body, gap = 2f)
            w.thanks.forEach { text("– ${it.text}", handText(if (it.mine) ink1 else ink2), gap = 2f) }
            y += 10f
        }
        if (includePrivate && photo != null) {
            val pw = 300f; val ph = 170f
            ensure(ph + 40f)
            draw {
                withTransform({ rotate(-2f, Offset(M + pw / 2f, y + ph / 2f)) }) {
                    drawRect(Color.White, Offset(M, y), Size(pw + 16f, ph + 32f))
                    val ib = photo.asImageBitmap()
                    val srcRatio = ib.width.toFloat() / ib.height; val target = pw / ph
                    val (sw, sh) = if (srcRatio > target) (ib.height * target).toInt() to ib.height else ib.width to (ib.width / target).toInt()
                    drawImage(ib, srcOffset = androidx.compose.ui.unit.IntOffset((ib.width - sw) / 2, (ib.height - sh) / 2), srcSize = androidx.compose.ui.unit.IntSize(sw, sh), dstOffset = androidx.compose.ui.unit.IntOffset((M + 8f).toInt(), (y + 8f).toInt()), dstSize = androidx.compose.ui.unit.IntSize(pw.toInt(), ph.toInt()))
                }
            }
            y += ph + 46f
        }

        // Haustier
        val pet = w.pet
        if (pet.name != null && RecapPlan.petTotal(w) > 0) {
            text(pet.title().orEmpty(), head, gap = 4f)
            text("${pet.fed}× ${t(R.string.review_pet_fed)}  ·  ${pet.played}× ${t(R.string.review_pet_played)}  ·  ${pet.patted}× ${t(R.string.review_pet_patted)}", body, gap = 4f)
            val story = when {
                pet.luredBy == "me" -> t(R.string.review_pet_lured_me)
                pet.luredBy == "partner" -> t(R.string.review_pet_lured_partner, partnerName)
                pet.away > 0 && pet.returned > 0 -> t(R.string.review_pet_returned)
                else -> null
            }
            story?.let { text(it, body, gap = 4f) }
            y += 8f
        }
        // Kleine Zeichen, Listen, Countdowns: Zahlen immer, Texte (Punkte, Namen der Termine) nur mit Zustimmung
        ReviewTexts.touchStory(w, myName, partnerName)?.let {
            text(t(R.string.review_touch_title), head, gap = 4f)
            text("${w.touches.kiss}× ${t(R.string.review_touch_kiss)}  ·  ${w.touches.hug}× ${t(R.string.review_touch_hug)}  ·  ${w.touches.nudge}× ${t(R.string.review_touch_nudge)}  ·  ${w.touches.think}× ${t(R.string.review_touch_think)}", body, gap = 4f)
            text(it, body, gap = 12f)
        }
        ReviewTexts.pointsStory(w)?.let {
            text(t(R.string.review_points_title), head, gap = 4f)
            text(it, body, gap = 12f)
        }
        ReviewTexts.gamesStory(w, partnerName)?.let {
            text(t(R.string.review_games_title), head, gap = 4f)
            text(it, body, gap = 12f)
        }
        if (w.quizzesFinished > 0) {
            text(t(R.string.common_quiz), head, gap = 4f)
            text(de.nicgeon.couplesapp.core.i18n.tPlural(R.plurals.review_quiz_count, w.quizzesFinished), body, gap = 12f)
        }

        if (w.lists.done > 0) {
            text(t(R.string.review_lists_title), head, gap = 4f)
            text(de.nicgeon.couplesapp.core.i18n.tPlural(R.plurals.review_lists_done, w.lists.done) + ReviewTexts.listKinds(w).takeIf { s -> s.isNotBlank() }?.let { s -> " $s" }.orEmpty(), body, gap = 4f)
            if (includePrivate) w.lists.highlights.forEach { hl ->
                text("– ${hl.text}", handText(ink1), gap = 0f)
                ReviewTexts.highlightNote(hl)?.let { n -> text(n, TextStyle(color = soft, fontSize = 10.sp, fontFamily = cv.sans), x = M + 10f, gap = 2f) }
            }
            y += 8f
        }
        if (RecapPlan.hasCountdown(w)) {
            text(t(R.string.review_countdown_title), head, gap = 4f)
            w.countdowns.reached.forEach { c -> text(if (includePrivate) ReviewTexts.reachedLine(c) else t(R.string.review_countdown_reached_private), body, gap = 4f) }
            if (includePrivate) w.countdowns.next?.let { c -> text(ReviewTexts.nextLine(c), body, gap = 4f) }
            y += 8f
        }

        // P.S. und Gruß
        if (w.starter.isNotBlank()) {
            ensure(120f)
            val q = cv.measure(w.starter, TextStyle(color = ink, fontSize = 15.sp, lineHeight = 19.sp, fontFamily = display, fontWeight = FontWeight.ExtraBold), CW - 32f)
            val boxH = q.size.height + 62f
            draw {
                drawRoundRect(honey, Offset(M, y), Size(CW, boxH), CornerRadius(10f), style = Stroke(1.5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                drawText(cv.measure(t(R.string.letter_ps), TextStyle(color = honey, fontSize = 20.sp, fontFamily = hand, fontWeight = FontWeight.Bold), 100f), topLeft = Offset(M + 14f, y + 6f))
                drawText(q, topLeft = Offset(M + 16f, y + 32f))
            }
            y += boxH + 18f
        }
        ensure(70f)
        text(t(R.string.letter_sign1), TextStyle(color = ink1, fontSize = 22.sp, fontFamily = hand, fontWeight = FontWeight.Bold), gap = 0f)
        text(t(R.string.letter_sign2), TextStyle(color = ink1, fontSize = 26.sp, fontFamily = hand, fontWeight = FontWeight.Bold), gap = 0f)

        // Seitenzahlen nachtragen ist bei PdfDocument nicht möglich: Die Gesamtzahl steht erst am Ende fest, deshalb nur „Seite n“.
        page?.let { doc.finishPage(it) }
        val file = outFile(context, "wochenrueckblick-woche-${w.weekIndex}.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
