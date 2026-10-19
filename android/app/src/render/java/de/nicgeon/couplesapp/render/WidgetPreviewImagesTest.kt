package de.nicgeon.couplesapp.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.widget.Content
import de.nicgeon.couplesapp.widget.WIDGET_THEME_LIGHT
import de.nicgeon.couplesapp.widget.WidgetInput
import de.nicgeon.couplesapp.widget.WidgetKind
import de.nicgeon.couplesapp.widget.WidgetPoints
import de.nicgeon.couplesapp.widget.WidgetSettings
import de.nicgeon.couplesapp.widget.sampleSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Erzeugt die Vorschaubilder fürs Widget-Auswahlmenü des Startbildschirms (`android:previewImage`): jedes Widget in seiner Standardgröße, hell, mit den
 * Beispieldaten der Vorschauen, mit runden Ecken und durchsichtigem Rand, deutsch und englisch. Die Bilder landen in `<render.out>/widget_preview/<sprache>/`
 * und werden von Hand nach `res/drawable-nodpi` (englisch) und `res/drawable-de-nodpi` (deutsch) kopiert, siehe CLAUDE.md.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xhdpi")
class WidgetPreviewImagesTest {
    private val now = LocalDateTime.of(2026, 10, 14, 10, 30)

    /** Standardgröße in dp je Widget (Zellen des Startbildschirms, siehe `res/xml/<widget>_widget_info.xml`). */
    private val sizes = mapOf(
        WidgetKind.MOOD to (320 to 80), WidgetKind.STREAK to (160 to 160), WidgetKind.PET to (160 to 160), WidgetKind.COUNTDOWN to (160 to 160),
        WidgetKind.QUESTION to (320 to 160), WidgetKind.TOUCH to (320 to 80), WidgetKind.ROOM to (320 to 330), WidgetKind.POINTS to (160 to 160)
    )

    private fun draw(kind: WidgetKind, lang: String) {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        AppLocale.init(app)
        AppLocale.setLanguage(app, lang)
        val (w, h) = sizes.getValue(kind)
        val snap = sampleSnapshot(now, "Ben").copy(points = WidgetPoints(120))
        val input = WidgetInput(snap = snap, myName = "Anna", now = now, systemNight = false, windowTime = true, decoOn = true)
        val settings = WidgetSettings(theme = WIDGET_THEME_LIGHT)
        val views = runBlocking { GlanceRemoteViews().compose(app, DpSize(w.dp, h.dp)) { kind.Content(input, settings, null) }.remoteViews }
        val density = app.resources.displayMetrics.density
        val wPx = (w * density).roundToInt()
        val hPx = (h * density).roundToInt()
        val frame = FrameLayout(app)
        frame.addView(views.apply(app, frame))
        frame.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, wPx, hPx)
        val bitmap = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        frame.draw(Canvas(bitmap))
        // Runde Ecken (28 dp, wie das Widget selbst) und durchsichtig davor; den Rand zeichnet der Startbildschirm nicht mit
        val rounded = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rounded)
        val radius = 28f * density
        canvas.drawPath(Path().apply { addRoundRect(RectF(0f, 0f, wPx.toFloat(), hPx.toFloat()), radius, radius, Path.Direction.CW) }, Paint(Paint.ANTI_ALIAS_FLAG))
        canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) })
        val dir = File(System.getProperty("render.out") ?: "build/render", "widget_preview/$lang").apply { mkdirs() }
        File(dir, "widget_preview_${kind.name.lowercase()}.png").outputStream().use { rounded.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun german() = WidgetKind.entries.forEach { draw(it, "de") }
    @Test fun english() = WidgetKind.entries.forEach { draw(it, "en") }
}
