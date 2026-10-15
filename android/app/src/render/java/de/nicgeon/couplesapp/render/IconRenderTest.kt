package de.nicgeon.couplesapp.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/**
 * App-Logo (Roadmap 14): das adaptive Symbol in den Formen der Hersteller (rund, abgerundet, eckig), in mehreren Größen, einfarbig wie bei
 * „Themed icons“ und das Mitteilungs-Symbol auf hellem und dunklem Grund. Erster Eindruck, ersetzt kein Gerät.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xhdpi")
class IconRenderTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val dens get() = app.resources.displayMetrics.density

    private fun mask(kind: String, size: Float): Path = Path().apply {
        val r = RectF(0f, 0f, size, size)
        when (kind) {
            "circle" -> addOval(r, Path.Direction.CW)
            "squircle" -> addRoundRect(r, size * .34f, size * .34f, Path.Direction.CW)
            else -> addRoundRect(r, size * .12f, size * .12f, Path.Direction.CW)
        }
    }

    private fun Canvas.icon(res: Int, x: Float, y: Float, sizeDp: Int, kind: String, tint: Int? = null) {
        val px = sizeDp * dens
        // Das Symbol ist 108 dp groß, sichtbar bleiben 72 dp in der Mitte: die Maske schneidet entsprechend zu
        val full = px * 108f / 72f
        val d = ContextCompat.getDrawable(app, res)!!.mutate()
        tint?.let { d.colorFilter = PorterDuffColorFilter(it, PorterDuff.Mode.SRC_IN) }
        save()
        translate(x, y)
        clipPath(mask(kind, px))
        translate(-(full - px) / 2, -(full - px) / 2)
        d.setBounds(0, 0, full.roundToInt(), full.roundToInt())
        d.draw(this)
        restore()
    }

    @Test fun launcher() {
        val w = (420 * dens).roundToInt()
        val h = (560 * dens).roundToInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#D9C8F4"))
        val fg = R.drawable.ic_launcher_foreground
        val bg = R.drawable.ic_launcher_background
        val mono = R.drawable.ic_launcher_monochrome
        var y = 16 * dens
        // Reihe 1: Formen, Reihe 2: Größen
        for ((i, kind) in listOf("circle", "squircle", "square").withIndex()) {
            val x = (20 + i * 130) * dens
            c.icon(bg, x, y, 108, kind); c.icon(fg, x, y, 108, kind)
        }
        y += 124 * dens
        var x = 20 * dens
        for (s in listOf(72, 48, 36, 28)) {
            c.icon(bg, x, y, s, "squircle"); c.icon(fg, x, y, s, "squircle"); x += (s + 18) * dens
        }
        y += 90 * dens
        // Themed icon: einfarbig auf farbigem Grund
        x = 20 * dens
        for ((bgc, fgc) in listOf("#D8C9FF" to "#2C1B5A", "#4A3C80" to "#E6DEFF", "#BEE3CB" to "#1E4A33")) {
            val p = Paint().apply { color = Color.parseColor(bgc); isAntiAlias = true }
            c.drawPath(mask("squircle", 72 * dens).also { it.offset(x, y) }, p)
            c.icon(mono, x, y, 72, "squircle", Color.parseColor(fgc)); x += 96 * dens
        }
        y += 96 * dens
        // Mitteilungen: 24 dp, einfarbig
        for ((bgc, fgc) in listOf("#FFFFFF" to "#2C2150", "#2A2050" to "#F1ECFF")) {
            c.drawRect(16 * dens, y, (404) * dens, y + 44 * dens, Paint().apply { color = Color.parseColor(bgc) })
            val d = ContextCompat.getDrawable(app, R.drawable.ic_stat_notify)!!.mutate()
            d.colorFilter = PorterDuffColorFilter(Color.parseColor(fgc), PorterDuff.Mode.SRC_IN)
            val s = (24 * dens).roundToInt(); val ox = (28 * dens).roundToInt(); val oy = (y + 10 * dens).roundToInt()
            d.setBounds(ox, oy, ox + s, oy + s); d.draw(c)
            y += 52 * dens
        }
        // Store-Symbol 512 px: hier nur als große Ansicht
        c.icon(bg, 270 * dens, 330 * dens, 130, "square"); c.icon(fg, 270 * dens, 330 * dens, 130, "square")
        val dir = File(System.getProperty("render.out") ?: "build/render").apply { mkdirs() }
        File(dir, "icon_launcher.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
