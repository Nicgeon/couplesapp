package de.nicgeon.couplesapp.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.mood.knownMoodLabel
import de.nicgeon.couplesapp.notify.NotifArea
import de.nicgeon.couplesapp.notify.NotifArt
import de.nicgeon.couplesapp.notify.NotifArtInput
import de.nicgeon.couplesapp.notify.NotifCopy
import de.nicgeon.couplesapp.notify.NotifLook
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushPayload
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/**
 * Mitteilungen (Roadmap Punkt 30): die Symbole der Statusleiste, die kleinen und großen Bilder und eine nachgebaute Mitteilungsleiste mit Titel,
 * Text, Bereich und Schaltflächen aus der echten Logik (`NotifLook`, `NotifArt`), hell und dunkel, deutsch und englisch. Die Leiste selbst zeichnet
 * Android; das hier zeigt nur, ob Texte passen und die Bilder stimmen. Bilder nach `app/build/render/notif_*.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h900dp-xhdpi")
class NotifRenderTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val dens get() = app.resources.displayMetrics.density

    /** „jetzt“ in der Kopfzeile schreibt Android selbst; hier nur für das Bild. */
    private var nowWord = "jetzt"

    private fun lang(l: String) {
        nowWord = if (l == "en") "now" else "jetzt"
        AppLocale.init(app)
        AppLocale.setLanguage(app, l)
    }

    private fun save(bmp: Bitmap, name: String) {
        val dir = File(System.getProperty("render.out") ?: "build/render").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun ev(json: String): PushEvent = PushPayload.parse(json)!!

    /** Beispiele wie im Entwurf: je Art eine Meldung, mit eigener Stimmung, Haustier und Tagen. */
    private fun samples(): List<PushEvent> = listOf(
        ev("""{"type":"partner_mood","name":"Ben","mood":"IN_LOVE"}"""),
        ev("""{"type":"touch","action":"kiss","name":"Ben"}"""),
        ev("""{"type":"game","action":"invite","kind":"battleship","name":"Ben"}"""),
        ev("""{"type":"game","action":"turn","kind":"connect4","name":"Ben"}"""),
        ev("""{"type":"pet_state","action":"hungry"}"""),
        ev("""{"type":"partner_daily","name":"Ben"}"""),
        ev("""{"type":"countdown","action":"d7","kind":"anniversary"}"""),
        ev("""{"type":"thanks","action":"note","name":"Ben"}"""),
        ev("""{"type":"offline","action":"invite","minutes":"30","name":"Ben"}"""),
        ev("""{"type":"gesture","action":"need","name":"Ben"}"""),
        ev("""{"type":"quarrel","action":"pause","minutes":"20","name":"Ben"}"""),
        ev("""{"type":"good_news","action":"new","name":"Ben"}"""),
        ev("""{"type":"dreams","action":"lived","name":"Ben"}"""),
        ev("""{"type":"adventure","action":"proposed","name":"Ben"}"""),
        ev("""{"type":"points","action":"surprise","name":"Ben"}"""),
        ev("""{"type":"week_talk","action":"sealed","name":"Ben"}"""),
        ev("""{"type":"streak_state","action":"wilt1"}"""),
        ev("""{"type":"photo","action":"added","count":"4","name":"Ben"}"""),
        ev("""{"type":"voucher_received","voucherId":"v1"}"""),
        ev("""{"type":"touch","action":"hug","name":"Ben"}"""),
        ev("""{"type":"pet_state","action":"adopted","pet":"neu","name":"Ben"}"""),
        ev("""{"type":"pet_state","action":"hungry","count":"3"}""")
    )

    private class Shown(val area: NotifArea, val copy: NotifCopy, val name: String?, val large: Bitmap?, val big: Bitmap?, val actions: List<String>, val publicText: String)

    /** Wie `PushHandler.present`, mit festen Werten statt des Zwischenspeichers. */
    private fun show(e: PushEvent): Shown {
        val area = NotifLook.areaOf(e)
        val myMood = if (area == NotifArea.MOOD) "HAPPY" else null
        val petName = if (area == NotifArea.PET) "Mimi" else null
        val sentence = NotifLook.sentenceOf(e, petName)
        val copy = if (e.isCountdown) NotifCopy(e.title(), sentence)
        else NotifLook.layout(sentence, NotifLook.detailOf(e, knownMoodLabel(myMood), if (petName != null) 20 else null), e.name, t(NotifLook.publicTextOf(e)))
        val art = NotifArtInput(
            area, e.action, e.kind?.takeIf { area == NotifArea.GAME }, e.mood ?: if (area == NotifArea.GESTURE) "TIRED" else null, myMood,
            // Ein eben eingezogenes Tier kennt der Zwischenspeicher noch nicht
            petSpecies = if (petName != null && e.action != "adopted") "cat" else null, days = NotifLook.countdownDays(e), badge = NotifLook.badgeOf(e, sentence), partnerName = e.name
        )
        return Shown(
            area, copy, e.name, NotifArt.largeIcon(app, art), if (NotifLook.hasBigPicture(e)) NotifArt.bigPicture(app, art) else null,
            NotifLook.actionsOf(e).map { t(it.label) }, t(NotifLook.publicTextOf(e))
        )
    }

    private fun paint(color: Int, sizeSp: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = sizeSp * dens; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun Canvas.text(s: CharSequence, p: TextPaint, x: Float, y: Float, w: Float, maxLines: Int = 1): Float {
        val layout = StaticLayout.Builder.obtain(s, 0, s.length, p, w.roundToInt().coerceAtLeast(1)).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        save(); translate(x, y); layout.draw(this); restore()
        return layout.height.toFloat()
    }

    private fun Canvas.statIcon(area: NotifArea, cx: Float, cy: Float, r: Float, filled: Boolean = true) {
        if (filled) drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = area.colorInt })
        val d = ContextCompat.getDrawable(app, area.icon)!!.mutate()
        d.setTint(if (filled) Color.WHITE else area.colorInt)
        val s = (r * 1.06f).roundToInt()
        d.setBounds((cx - s / 2f).roundToInt(), (cy - s / 2f).roundToInt(), (cx + s / 2f).roundToInt(), (cy + s / 2f).roundToInt())
        d.draw(this)
    }

    /** Eine Mitteilung wie in der Leiste (Android 12 und neuer): Symbol, Kopfzeile mit Bereich, Titel, Text, Bild rechts, aufgeklappt mit Bild und Schaltflächen. */
    private fun Canvas.card(n: Shown, x: Float, y: Float, w: Float, dark: Boolean, expanded: Boolean): Float {
        val ink = if (dark) Color.parseColor("#ECE6F2") else Color.parseColor("#1D1B20")
        val sub = if (dark) Color.parseColor("#B0A8BC") else Color.parseColor("#5E5868")
        val cardC = if (dark) Color.parseColor("#25212E") else Color.WHITE
        val chip = if (dark) Color.parseColor("#332D3E") else Color.parseColor("#EDE7F3")
        val pad = 14 * dens
        val iconR = 17 * dens
        val large = 46 * dens
        val textX = x + pad + 2 * iconR + 12 * dens
        val textW = x + w - pad - (if (n.large != null) large + 10 * dens else 0f) - textX
        // Höhe vorab
        var h = pad
        h += 16 * dens + 22 * dens
        if (n.copy.text.isNotEmpty()) h += (if (expanded) 20 * dens * (n.copy.bigText.count { it == '\n' } + 1).coerceAtMost(3) + 6 * dens * (n.copy.bigText.length / 34) else 20 * dens)
        if (expanded && n.big != null) h += (w - 2 * pad) / 2f + 10 * dens
        if (expanded && n.actions.isNotEmpty()) h += 46 * dens
        h += pad
        drawRoundRect(RectF(x, y, x + w, y + h), 22 * dens, 22 * dens, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardC })
        statIcon(n.area, x + pad + iconR, y + pad + iconR, iconR)
        // Kopfzeile: Couples · Bereich · jetzt
        val head = android.text.SpannableStringBuilder("Couples")
        val areaLabel = n.area.label.takeIf { it != 0 }?.let { t(it) }
        if (areaLabel != null) {
            head.append(" · ")
            val start = head.length
            head.append(areaLabel)
            head.setSpan(android.text.style.ForegroundColorSpan(n.area.colorInt), start, head.length, 0)
            head.setSpan(android.text.style.StyleSpan(Typeface.BOLD), start, head.length, 0)
        }
        head.append(" · ").append(nowWord)
        var ty = y + pad
        ty += text(head, paint(sub, 12f), textX, ty, textW)
        val title = android.text.SpannableString(n.copy.title).apply {
            NotifLook.nameRange(n.copy.title, n.name)?.let { setSpan(android.text.style.StyleSpan(Typeface.BOLD), it.first, it.last + 1, 0) }
        }
        ty += 2 * dens + text(title, paint(ink, 15f), textX, ty + 2 * dens, textW)
        if (n.copy.text.isNotEmpty()) ty += text(if (expanded) n.copy.bigText else n.copy.text, paint(sub, 14f), textX, ty + 2 * dens, textW, if (expanded) 4 else 1) + 2 * dens
        n.large?.let {
            if (!(expanded && n.big != null)) drawBitmap(it, null, RectF(x + w - pad - large, y + pad + 4 * dens, x + w - pad, y + pad + 4 * dens + large), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        if (expanded && n.big != null) {
            val bw = w - 2 * pad
            val top = ty + 10 * dens
            val clip = android.graphics.Path().apply { addRoundRect(RectF(x + pad, top, x + pad + bw, top + bw / 2f), 16 * dens, 16 * dens, android.graphics.Path.Direction.CW) }
            save(); clipPath(clip); drawBitmap(n.big, null, RectF(x + pad, top, x + pad + bw, top + bw / 2f), Paint(Paint.FILTER_BITMAP_FLAG)); restore()
            ty = top + bw / 2f
        }
        if (expanded && n.actions.isNotEmpty()) {
            var ax = textX
            val ay = ty + 10 * dens
            n.actions.forEach { a ->
                val p = paint(n.area.colorInt, 13.5f, bold = true)
                val aw = p.measureText(a) + 28 * dens
                drawRoundRect(RectF(ax, ay, ax + aw, ay + 36 * dens), 18 * dens, 18 * dens, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chip })
                drawText(a, ax + 14 * dens, ay + 23 * dens, p)
                ax += aw + 6 * dens
            }
        }
        return h
    }

    private fun shade(name: String, dark: Boolean, l: String, expanded: Boolean, from: Int, to: Int) {
        lang(l)
        val shown = samples().subList(from, to).map(::show)
        val w = (390 * dens).roundToInt()
        val bmp = Bitmap.createBitmap(w, (1800 * dens).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(if (dark) Color.parseColor("#0E0C14") else Color.parseColor("#E8E2EE"))
        var y = 12 * dens
        shown.forEach { y += c.card(it, 12 * dens, y, w - 24 * dens, dark, expanded) + 8 * dens }
        save(Bitmap.createBitmap(bmp, 0, 0, w, (y + 4 * dens).roundToInt().coerceAtMost(bmp.height)), name)
    }

    @Test fun shadeLight() = shade("notif_shade_light", false, "de", false, 0, 20)
    @Test fun shadePets() = shade("notif_shade_pets", false, "de", false, 20, 22)
    @Test fun shadeDark() = shade("notif_shade_dark", true, "de", false, 0, 20)
    @Test fun shadeEn() = shade("notif_shade_en", false, "en", false, 0, 20)
    @Test fun expandedLight() = shade("notif_expanded_light", false, "de", true, 0, 9)
    @Test fun expandedDark() = shade("notif_expanded_dark", true, "de", true, 0, 9)
    @Test fun expandedEn() = shade("notif_expanded_en", true, "en", true, 0, 9)

    /** Sperrbildschirm: nur Symbol, Farbe und die neutrale Kurzfassung. */
    @Test fun lockScreen() {
        lang("de")
        val shown = samples().map(::show)
        val w = (390 * dens).roundToInt()
        val bmp = Bitmap.createBitmap(w, ((shown.size * 64 + 24) * dens).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#120E1E"))
        var y = 12 * dens
        shown.forEach { n ->
            c.drawRoundRect(RectF(12 * dens, y, w - 12 * dens, y + 56 * dens), 22 * dens, 22 * dens, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) })
            c.statIcon(n.area, 12 * dens + 14 * dens + 17 * dens, y + 28 * dens, 17 * dens)
            c.text("Couples", paint(Color.argb(180, 241, 236, 255), 12f), 70 * dens, y + 9 * dens, 280 * dens)
            c.text(n.publicText, paint(Color.parseColor("#F1ECFF"), 14.5f, bold = true), 70 * dens, y + 26 * dens, 300 * dens)
            y += 64 * dens
        }
        save(bmp, "notif_lock")
    }

    /** Die Symbole der Statusleiste: weiß auf der Farbe der Art und einfarbig auf hellem und dunklem Grund, in Originalgröße (24 dp) und groß. */
    @Test fun statusIcons() {
        lang("de")
        val areas = NotifArea.entries.distinctBy { it.icon }
        val w = (390 * dens).roundToInt()
        val bmp = Bitmap.createBitmap(w, ((areas.size * 52 + 16) * dens).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        c.drawRect(260 * dens, 0f, w.toFloat(), bmp.height.toFloat(), Paint().apply { color = Color.parseColor("#1D1B20") })
        var y = 8 * dens
        areas.forEach { a ->
            c.statIcon(a, 30 * dens, y + 22 * dens, 20 * dens)
            c.text(t(a.label.takeIf { it != 0 } ?: R.string.app_name), paint(Color.BLACK, 13f), 60 * dens, y + 14 * dens, 120 * dens)
            listOf(190 to Color.parseColor("#1D1B20"), 280 to Color.WHITE).forEach { (x, color) ->
                val d = ContextCompat.getDrawable(app, a.icon)!!.mutate(); d.setTint(color)
                val s = (24 * dens).roundToInt(); val ox = (x * dens).roundToInt(); val oy = (y + 10 * dens).roundToInt()
                d.setBounds(ox, oy, ox + s, oy + s); d.draw(c)
                val big = (40 * dens).roundToInt(); val bx = ox + (40 * dens).roundToInt()
                d.setBounds(bx, oy - (8 * dens).roundToInt(), bx + big, oy - (8 * dens).roundToInt() + big); d.draw(c)
            }
            y += 52 * dens
        }
        save(bmp, "notif_status_icons")
    }

    /** Alle kleinen Bilder nebeneinander, mit und ohne Initiale. */
    @Test fun largeIcons() {
        lang("de")
        val inputs = NotifArea.entries.map { a ->
            NotifArtInput(
                a, action = when (a) { NotifArea.PET -> "hungry"; NotifArea.TOUCH -> "kiss"; else -> null },
                gameKind = if (a == NotifArea.GAME) "battleship" else null, partnerMood = "IN_LOVE",
                petSpecies = if (a == NotifArea.PET) "cat" else null, days = if (a == NotifArea.COUNTDOWN) 7 else if (a == NotifArea.ANNIVERSARY) 0 else null,
                badge = if (a in setOf(NotifArea.MOOD, NotifArea.TOUCH, NotifArea.GAME, NotifArea.THANKS, NotifArea.DAILY, NotifArea.PHOTO)) "B" else null
            )
        }
        val cell = 92 * dens
        val cols = 4
        val rows = (inputs.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap((cols * cell).roundToInt(), (rows * cell).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#F4F0F8"))
        inputs.forEachIndexed { i, input ->
            val x = (i % cols) * cell; val y = (i / cols) * cell
            NotifArt.largeIcon(app, input)?.let { c.drawBitmap(it, null, RectF(x + 10 * dens, y + 6 * dens, x + 74 * dens, y + 70 * dens), Paint(Paint.FILTER_BITMAP_FLAG)) }
            c.text(input.area.name.lowercase(), paint(Color.DKGRAY, 10f), x + 6 * dens, y + 72 * dens, cell - 8 * dens)
        }
        save(bmp, "notif_large_icons")
    }

    /** Die großen Bilder: Stimmung mit beiden Lampen (auch ohne eigene Stimmung und mit langem Namen), Berührungen, Countdown, Jahrestag. */
    @Test fun bigPictures() {
        lang("de")
        val inputs = listOf(
            NotifArtInput(NotifArea.MOOD, partnerMood = "IN_LOVE", myMood = "HAPPY", partnerName = "Ben"),
            NotifArtInput(NotifArea.MOOD, partnerMood = "TIRED", myMood = null, partnerName = "Maximiliane-Sophie"),
            NotifArtInput(NotifArea.TOUCH, action = "kiss"),
            NotifArtInput(NotifArea.TOUCH, action = "nudge"),
            NotifArtInput(NotifArea.TOUCH, action = "think"),
            NotifArtInput(NotifArea.COUNTDOWN, days = 30),
            NotifArtInput(NotifArea.ANNIVERSARY, days = 0)
        )
        val w = NotifArt.BIG_W / 2
        val h = NotifArt.BIG_H / 2
        val bmp = Bitmap.createBitmap(w * 2 + 12, (h + 6) * ((inputs.size + 1) / 2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        inputs.forEachIndexed { i, input ->
            val x = (i % 2) * (w + 12f); val y = (i / 2) * (h + 6f)
            NotifArt.bigPicture(app, input)?.let { c.drawBitmap(it, null, RectF(x, y, x + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG)) }
        }
        save(bmp, "notif_big_pictures")
    }
}
