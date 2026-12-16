package de.nicgeon.couplesapp.notify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.adventure.BACKPACK_H
import de.nicgeon.couplesapp.adventure.BACKPACK_W
import de.nicgeon.couplesapp.adventure.drawBackpack
import de.nicgeon.couplesapp.core.theme.couplesExtras
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.drawGameLogo
import de.nicgeon.couplesapp.home.drawLamp
import de.nicgeon.couplesapp.home.lampLook
import de.nicgeon.couplesapp.offline.drawTeaLight
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.points.drawPiggy
import de.nicgeon.couplesapp.thanks.JAR_H
import de.nicgeon.couplesapp.thanks.JAR_W
import de.nicgeon.couplesapp.thanks.drawThanksJar
import de.nicgeon.couplesapp.touch.drawTouchIcon
import de.nicgeon.couplesapp.widget.WidgetArt
import kotlin.math.roundToInt

/**
 * Was die Bilder einer Mitteilung brauchen; alles aus der Meldung selbst (Art, Aktion, Gefühl der anderen Person) und dem, was die App ohnehin weiß
 * (eigene Stimmung, Haustier). [badge] ist die Initiale der anderen Person, [partnerName] steht unter ihrer Lampe im großen Bild.
 */
data class NotifArtInput(
    val area: NotifArea,
    val action: String? = null,
    val gameKind: String? = null,
    val partnerMood: String? = null,
    val myMood: String? = null,
    val petSpecies: String? = null,
    val petLook: ShopLook = ShopLook.Default,
    val petPhase: Int = de.nicgeon.couplesapp.pet.PetPhase.ADULT,
    val days: Int? = null,
    val badge: String? = null,
    val partnerName: String? = null
)

/**
 * Die Bilder der Mitteilungen (Roadmap Punkt 30): rechts ein kleines Bild, das die App selbst zeichnet (Lampe in der Farbe des Gefühls, Kuss, Logo
 * des Spiels, Haustier, Kalender mit den Tagen, Glas …), mit der Initiale der anderen Person, wenn es um sie geht; aufgeklappt ein großes Bild bei
 * Stimmung (beide Lampen), Berührung und Countdown. Dieselben Zeichnungen wie Szene und Widgets, auf einem festen Grund je Bereich, damit sie im hellen
 * und dunklen Schatten gleich aussehen. Nichts bewegt sich. Prüfung: `NotifArtRenderTest`.
 */
internal object NotifArt {
    /** Kantenlänge des kleinen Bildes in dp: Android zeigt es mit 40 bis 48 dp, etwas mehr bleibt auf jeder Dichte scharf. */
    const val LARGE_DP = 64f
    /** Das große Bild in Bildpunkten (2 : 1, wie Android es aufgeklappt zeigt). */
    const val BIG_W = 720
    const val BIG_H = 360

    private val ROSE = Color(0xFFD9547E)
    private val HONEY = Color(0xFFE9A23B)
    private val NIGHT_INK = Color(0xFFF1ECFF)

    fun largeIcon(context: Context, input: NotifArtInput): Bitmap? = runCatching {
        val px = (LARGE_DP * context.resources.displayMetrics.density).roundToInt().coerceIn(96, 256)
        val inner = innerImage(context, input, px)
        WidgetArt.bitmap(px, px) {
            drawRoundRect(Color(input.area.tile), Offset.Zero, size, CornerRadius(px * 0.22f))
            if (inner != null) {
                val (image, box) = inner
                drawImage(image.asImageBitmap(), dstOffset = IntOffset(box.left, box.top), dstSize = IntSize(box.width, box.height))
            } else {
                drawTileArt(context, input)
            }
            input.badge?.let { drawBadge(context, it) }
        }
    }.getOrNull()

    /** Ein Ausschnitt in Bildpunkten. */
    private data class Box(val left: Int, val top: Int, val width: Int, val height: Int)

    /** Zeichnungen, die als eigenes Bild entstehen (Kuss und Herzen, Haustier) und mittig in die Kachel kommen. */
    private fun innerImage(context: Context, input: NotifArtInput, px: Int): Pair<Bitmap, Box>? = when (input.area) {
        NotifArea.TOUCH, NotifArea.HUG, NotifArea.JOINED -> {
            val kind = touchKind(input)
            val image = touchBitmap(kind, (px * 0.62f).roundToInt())
            image to centered(px, image.width, image.height)
        }
        NotifArea.PET -> input.petSpecies?.let { species ->
            val size = (px * 0.84f).roundToInt()
            val image = WidgetArt.petBitmap(context, species, petPose(input.action), input.petLook, false, size, input.petPhase)
            image to Box((px - size) / 2, (px - size) / 2 + (px * 0.04f).roundToInt(), size, size)
        }
        else -> null
    }

    private fun centered(px: Int, w: Int, h: Int) = Box((px - w) / 2, (px - h) / 2, w, h)

    /** Die Berührung als Bild in der Breite [widthPx]; Kuss als Lippen, Anstupsen und Gedanke wie im Berühren-Blatt, Umarmung als zwei Herzen. */
    private fun touchBitmap(kind: String, widthPx: Int): Bitmap {
        val h = (widthPx * de.nicgeon.couplesapp.touch.touchIconAspect(kind)).roundToInt()
        return WidgetArt.bitmap(widthPx, h) { drawTouchIcon(kind, ROSE) }
    }

    private fun touchKind(input: NotifArtInput): String = when {
        input.area == NotifArea.HUG || input.area == NotifArea.JOINED -> "hug"
        input.action in NotifLook.TOUCH_BACK -> input.action!!
        else -> "kiss"
    }

    /** Die Pose des Haustiers zur Meldung: hungrig und traurig müde, weggelaufen leer, sonst je nach Handlung der anderen Person. */
    fun petPose(action: String?): PetPose = when (action) {
        "hungry", "sad" -> PetPose.SLEEPY
        "left" -> PetPose.AWAY
        "feed" -> PetPose.EATING
        "play" -> PetPose.PLAYING
        else -> PetPose.HAPPY
    }

    private fun DrawScope.drawTileArt(context: Context, input: NotifArtInput) {
        val w = size.width
        when (input.area) {
            NotifArea.MOOD, NotifArea.GESTURE -> drawLampAt(input.partnerMood, w / 2f, 0f, w * 0.7f, w * 0.18f)
            NotifArea.GAME, NotifArea.QUIZ -> {
                val kind = input.gameKind?.let { GameKind.fromWire(it) }
                if (kind != null) {
                    // Das Logo bringt seine eigene Kachel mit: es füllt das Bild bis auf einen schmalen Rand
                    val inset = w * 0.08f
                    translate(inset, inset) { drawGameLogo(kind, false, w - 2 * inset) }
                } else drawGlyph(context, input.area, 0.56f)
            }
            NotifArea.COUNTDOWN, NotifArea.ANNIVERSARY -> drawCalendar(context, Offset(w * 0.2f, w * 0.16f), Size(w * 0.6f, w * 0.68f), input.days)
            NotifArea.THANKS -> {
                val k = w * 0.74f / JAR_H
                translate((w - JAR_W * k) / 2f, (w - JAR_H * k) / 2f) { scale(k, k, pivot = Offset.Zero) { drawThanksJar(false, true) } }
            }
            NotifArea.ADVENTURE -> {
                val k = w * 0.7f / BACKPACK_H
                translate((w - BACKPACK_W * k) / 2f, (w - BACKPACK_H * k) / 2f) { scale(k, k, pivot = Offset.Zero) { drawBackpack(false, de.nicgeon.couplesapp.home.PackView(packed = true, card = true)) } }
            }
            NotifArea.POINTS -> {
                val k = w * 0.76f / 110f
                translate((w - 110f * k) / 2f, (w - 88f * k) / 2f) { scale(k, k, pivot = Offset.Zero) { drawPiggy(false, coin = true) } }
            }
            NotifArea.OFFLINE -> drawTeaLight(w / 2f, w * 0.82f, w * 0.62f / 34f, lit = true, dark = true)
            NotifArea.PHOTO -> drawPolaroids(w)
            else -> drawGlyph(context, input.area, 0.56f)
        }
    }

    /** Ein kleiner Stapel Sofortbilder mit gezeichnetem Motiv (Hügel und Sonne), nie das Foto selbst; das oberste liegt fast gerade. */
    private fun DrawScope.drawPolaroids(w: Float) {
        val tints = listOf(Color(0xFF7A8DD1), Color(0xFFF2B75B), Color(0xFF9DAEEA))
        val angles = listOf(-3f, 7f, -10f)
        val cw = w * 0.5f
        val ch = w * 0.58f
        val l = (w - cw) / 2f
        val top = (w - ch) / 2f
        for (i in 2 downTo 0) {
            withTransform({ rotate(angles[i], pivot = Offset(w / 2f, w / 2f)) }) {
                drawRoundRect(Color.White, Offset(l, top), Size(cw, ch), CornerRadius(w * 0.03f))
                drawRoundRect(Color(0xFFB9AEDB), Offset(l, top), Size(cw, ch), CornerRadius(w * 0.03f), style = Stroke(w * 0.012f))
                val pl = l + cw * 0.12f
                val pt = top + cw * 0.12f
                val pw = cw * 0.76f
                val ph = ch * 0.58f
                drawRect(tints[i], Offset(pl, pt), Size(pw, ph))
                val hills = androidx.compose.ui.graphics.Path().apply {
                    moveTo(pl, pt + ph); lineTo(pl + pw * 0.35f, pt + ph * 0.5f); lineTo(pl + pw * 0.55f, pt + ph * 0.72f)
                    lineTo(pl + pw * 0.72f, pt + ph * 0.55f); lineTo(pl + pw, pt + ph); close()
                }
                drawPath(hills, Color.White.copy(alpha = 0.7f))
                drawCircle(Color(0xFFFFF3D0), radius = pw * 0.1f, center = Offset(pl + pw * 0.74f, pt + ph * 0.28f))
            }
        }
    }

    /** Das Symbol des Bereichs (die Vektorgrafik der Statusleiste) in seiner Farbe, mittig. */
    private fun DrawScope.drawGlyph(context: Context, area: NotifArea, part: Float) {
        val drawable = ContextCompat.getDrawable(context, area.icon)?.mutate() ?: return
        val s = (size.width * part).roundToInt()
        val l = ((size.width - s) / 2f).roundToInt()
        val t = ((size.height - s) / 2f).roundToInt()
        drawable.setTint(area.colorInt)
        drawable.setBounds(l, t, l + s, t + s)
        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
    }

    /**
     * Eine Pendelleuchte in der Farbe des Gefühls (aus ohne Gefühl), mittig bei [cx], oben bei [top], [width] breit, an einem Kabel der Länge [cord].
     * Die Lampe belegt im Entwurf x 14 bis 98 und y 34 bis 104.
     */
    private fun DrawScope.drawLampAt(moodId: String?, cx: Float, top: Float, width: Float, cord: Float) {
        val e = couplesExtras(true)
        val look = lampLook(moodId, e)
        val unit = width / 84f
        val cordUnits = cord / unit
        withTransform({ translate(cx - width / 2f, top); scale(unit, unit, pivot = Offset.Zero); translate(-14f, -(34f - cordUnits)) }) {
            clipRect(14f, 34f - cordUnits, 98f, 104f) { drawLamp(e, look.shade, look.on) }
        }
    }

    /** Ein Kalenderblatt mit türkisem Kopf und der Zahl der Tage (am Tag selbst ein Herz). */
    private fun DrawScope.drawCalendar(context: Context, at: Offset, sz: Size, days: Int?) {
        val teal = Color(0xFF2F9FA6)
        val r = CornerRadius(sz.width * 0.14f)
        drawRoundRect(Color.White, at, sz, r)
        drawRoundRect(teal, at, sz, r, style = Stroke(sz.width * 0.06f))
        drawRoundRect(teal, at, Size(sz.width, sz.height * 0.26f), r)
        drawRect(teal, Offset(at.x, at.y + sz.height * 0.13f), Size(sz.width, sz.height * 0.13f))
        val ringR = sz.width * 0.05f
        listOf(0.3f, 0.7f).forEach { drawCircle(Color.White, ringR, Offset(at.x + sz.width * it, at.y + sz.height * 0.1f)) }
        val label = when {
            days == null -> null
            days <= 0 -> "♥"
            else -> days.toString()
        } ?: return
        val font = runCatching { ResourcesCompat.getFont(context, R.font.bricolage_grotesque) }.getOrNull()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF1B717C).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(font ?: Typeface.DEFAULT, Typeface.BOLD)
            textSize = sz.height * if (label.length > 1) 0.5f else 0.56f
        }
        val cy = at.y + sz.height * 0.63f - (paint.ascent() + paint.descent()) / 2f
        drawIntoCanvas { it.nativeCanvas.drawText(label, at.x + sz.width / 2f, cy, paint) }
    }

    /** Die Initiale der anderen Person: Honig mit weißem Rand, unten rechts. */
    private fun DrawScope.drawBadge(context: Context, letter: String) {
        val w = size.width
        val r = w * 0.2f
        val c = Offset(w - r - w * 0.015f, w - r - w * 0.015f)
        drawCircle(Color.White, r, c)
        drawCircle(HONEY, r - w * 0.035f, c)
        val font = runCatching { ResourcesCompat.getFont(context, R.font.figtree) }.getOrNull()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(font ?: Typeface.DEFAULT, Typeface.BOLD)
            textSize = r * 1.05f
        }
        drawIntoCanvas { it.nativeCanvas.drawText(letter, c.x, c.y - (paint.ascent() + paint.descent()) / 2f, paint) }
    }

    // ---------------------------------------------------------------- großes Bild

    /** Das große Bild aufgeklappt; null, wenn die Meldung keines hat (siehe [NotifLook.hasBigPicture]) oder das Zeichnen scheitert. */
    fun bigPicture(context: Context, input: NotifArtInput): Bitmap? = runCatching {
        when (input.area) {
            NotifArea.MOOD -> WidgetArt.bitmap(BIG_W, BIG_H) { drawMoodPicture(context, input) }
            NotifArea.TOUCH -> {
                val kind = touchKind(input)
                val icon = touchBitmap(kind, (BIG_H * 0.62f).roundToInt())
                WidgetArt.bitmap(BIG_W, BIG_H) {
                    drawRect(Color(NotifArea.TOUCH.tile))
                    // Zwei leise Herzen im Hintergrund, die Berührung groß in der Mitte
                    drawCircle(ROSE.copy(alpha = 0.10f), BIG_H * 0.42f, Offset(BIG_W / 2f, BIG_H / 2f))
                    drawImage(icon.asImageBitmap(), dstOffset = IntOffset((BIG_W - icon.width) / 2, (BIG_H - icon.height) / 2), dstSize = IntSize(icon.width, icon.height))
                }
            }
            NotifArea.COUNTDOWN, NotifArea.ANNIVERSARY -> WidgetArt.bitmap(BIG_W, BIG_H) {
                drawRect(Color(NotifArea.COUNTDOWN.tile))
                val h = BIG_H * 0.72f
                val w = h * 0.88f
                drawCalendar(context, Offset((BIG_W - w) / 2f, (BIG_H - h) / 2f), Size(w, h), input.days)
            }
            else -> null
        }
    }.getOrNull()

    /** Beide Lampen nebeneinander, darunter „Du · glücklich“ und „Ben · verliebt“. */
    private fun DrawScope.drawMoodPicture(context: Context, input: NotifArtInput) {
        drawRect(Color(NotifArea.MOOD.tile))
        val lampW = BIG_W * 0.36f
        drawLampAt(input.myMood, BIG_W * 0.29f, 0f, lampW, BIG_H * 0.1f)
        drawLampAt(input.partnerMood, BIG_W * 0.71f, 0f, lampW, BIG_H * 0.1f)
        val font = runCatching { ResourcesCompat.getFont(context, R.font.figtree) }.getOrNull()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NIGHT_INK.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(font ?: Typeface.DEFAULT, Typeface.BOLD)
            textSize = BIG_H * 0.085f
        }
        val me = moodLine(de.nicgeon.couplesapp.core.i18n.t(R.string.notif_big_you), input.myMood)
        val partner = moodLine(input.partnerName ?: de.nicgeon.couplesapp.core.i18n.t(R.string.push_partner_fallback), input.partnerMood)
        val y = BIG_H * 0.9f
        drawIntoCanvas {
            it.nativeCanvas.drawText(fit(me, paint, BIG_W * 0.42f), BIG_W * 0.29f, y, paint)
            it.nativeCanvas.drawText(fit(partner, paint, BIG_W * 0.42f), BIG_W * 0.71f, y, paint)
        }
    }

    private fun moodLine(who: String, mood: String?): String {
        val label = de.nicgeon.couplesapp.mood.knownMoodLabel(mood)?.lowercase(java.util.Locale.ROOT)
        return if (label != null) de.nicgeon.couplesapp.core.i18n.t(R.string.notif_big_who_mood, who, label) else who
    }

    /** Kürzt einen Text mit „…“, bis er in [maxWidth] passt. */
    private fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }
}
