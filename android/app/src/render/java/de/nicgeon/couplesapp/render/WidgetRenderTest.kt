package de.nicgeon.couplesapp.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.widget.Content
import de.nicgeon.couplesapp.widget.WIDGET_THEME_DARK
import de.nicgeon.couplesapp.widget.WIDGET_THEME_LIGHT
import de.nicgeon.couplesapp.widget.WidgetDaily
import de.nicgeon.couplesapp.widget.WidgetInput
import de.nicgeon.couplesapp.widget.WidgetKind
import de.nicgeon.couplesapp.widget.WidgetPoints
import de.nicgeon.couplesapp.widget.WidgetSettings
import de.nicgeon.couplesapp.widget.WidgetSnapshot
import de.nicgeon.couplesapp.widget.WidgetStreak
import de.nicgeon.couplesapp.widget.sampleSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Die Widgets, wie sie auf dem Startbildschirm aussehen: derselbe Inhalt, den auch das echte Widget zeichnet, wird zu Remote-Views gesetzt, in
 * eine Ansicht geladen und als PNG auf einen Hintergrund gelegt (hell und dunkel, mehrere Größen und Zustände). Erster Eindruck, ersetzt kein Gerät.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xhdpi")
class WidgetRenderTest {
    private val now = LocalDateTime.of(2026, 10, 14, 10, 30)

    private fun input(dark: Boolean, snap: WidgetSnapshot = sampleSnapshot(now, "Ben"), at: LocalDateTime = now) =
        WidgetInput(snap = snap, myName = "Anna", now = at, systemNight = dark, windowTime = true, decoOn = true)

    private fun draw(name: String, kind: WidgetKind, dark: Boolean, w: Int, h: Int, snap: () -> WidgetSnapshot, lang: String = "de", settings: WidgetSettings? = null, feedback: Pair<String, Boolean>? = null, at: LocalDateTime = now) {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        AppLocale.init(app)
        AppLocale.setLanguage(app, lang)
        val data = snap()
        val s = settings ?: WidgetSettings(theme = if (dark) WIDGET_THEME_DARK else WIDGET_THEME_LIGHT)
        val views = runBlocking { GlanceRemoteViews().compose(app, DpSize(w.dp, h.dp)) { kind.Content(input(dark, data, at), s, feedback) }.remoteViews }
        val density = app.resources.displayMetrics.density
        val wPx = (w * density).roundToInt()
        val hPx = (h * density).roundToInt()
        val frame = FrameLayout(app)
        frame.addView(views.apply(app, frame))
        frame.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, wPx, hPx)
        // Auf einem Hintergrund (wie ein Hintergrundbild), damit die runden Ecken zu sehen sind
        val pad = (16 * density).roundToInt()
        val bitmap = Bitmap.createBitmap(wPx + 2 * pad, hPx + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val top = if (dark) Color.parseColor("#0C0820") else Color.parseColor("#C9B3EE")
        val bottom = if (dark) Color.parseColor("#55306F") else Color.parseColor("#FAE0C6")
        canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, bitmap.height.toFloat(), top, bottom, Shader.TileMode.CLAMP) })
        canvas.translate(pad.toFloat(), pad.toFloat())
        frame.draw(canvas)
        val dir = File(System.getProperty("render.out") ?: "build/render").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun both(name: String, kind: WidgetKind, w: Int, h: Int, lang: String = "de", feedback: Pair<String, Boolean>? = null, snap: () -> WidgetSnapshot = { sampleSnapshot(now, "Ben") }) {
        draw("w_${name}_light", kind, false, w, h, snap, lang, feedback = feedback)
        draw("w_${name}_dark", kind, true, w, h, snap, lang, feedback = feedback)
    }

    private val base get() = sampleSnapshot(now, "Ben")
    private fun snap(f: WidgetSnapshot.() -> WidgetSnapshot): () -> WidgetSnapshot = { sampleSnapshot(now, "Ben").f() }

    @Test fun moodWide() = both("mood_wide", WidgetKind.MOOD, 358, 80)
    @Test fun moodTall() = both("mood_tall", WidgetKind.MOOD, 173, 173)
    @Test fun streakSquare() = both("streak_square", WidgetKind.STREAK, 173, 173)
    @Test fun streakWide() = both("streak_wide", WidgetKind.STREAK, 358, 80)
    @Test fun streakWilt() = both("streak_wilt", WidgetKind.STREAK, 173, 173, snap = snap { copy(streak = WidgetStreak(12, 31, 1)) })
    @Test fun streakOffline() = both("streak_offline", WidgetKind.STREAK, 173, 173, snap = snap { copy(offline = true, updatedAt = LocalDateTime.of(2026, 10, 14, 8, 2).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()) })
    @Test fun petSquare() = both("pet_square", WidgetKind.PET, 173, 173)
    @Test fun petWide() = both("pet_wide", WidgetKind.PET, 358, 173)
    @Test fun petHungry() = both("pet_hungry", WidgetKind.PET, 173, 173, snap = snap { copy(pet = pet!!.copy(status = "HUNGRY")) })
    @Test fun petAway() = both("pet_away", WidgetKind.PET, 173, 173, snap = snap { copy(pet = pet!!.copy(status = "AWAY")) })
    /** Valentinstag: das Wohnzimmer geschmückt, das Tier mit Haarreif */
    private val valentine = LocalDateTime.of(2027, 2, 14, 10, 30)
    private fun valentineSnap() = sampleSnapshot(valentine, "Ben").copy(countdowns = emptyList())
    @Test fun roomValentine() = draw("w_room_valentine", WidgetKind.ROOM, false, 358, 358, ::valentineSnap, at = valentine)
    @Test fun petValentine() = draw("w_pet_valentine", WidgetKind.PET, true, 358, 173, ::valentineSnap, at = valentine)
    @Test fun countdownSquare() = both("countdown_square", WidgetKind.COUNTDOWN, 173, 173)
    @Test fun countdownWide() = both("countdown_wide", WidgetKind.COUNTDOWN, 358, 173)
    @Test fun countdownToday() = both(
        "countdown_today", WidgetKind.COUNTDOWN, 173, 173,
        snap = snap { copy(countdowns = listOf(CountdownItem("a", "custom", "Urlaub", LocalDate.of(2026, 10, 14).toString(), icon = "plane"))) }
    )
    @Test fun countdownEmpty() = both("countdown_empty", WidgetKind.COUNTDOWN, 173, 173, snap = snap { copy(countdowns = emptyList()) })
    @Test fun questionSquare() = both("question_square", WidgetKind.QUESTION, 173, 173)
    @Test fun questionWide() = both("question_wide", WidgetKind.QUESTION, 358, 173)
    @Test fun questionBoth() = both("question_both", WidgetKind.QUESTION, 358, 173, snap = snap { copy(daily = WidgetDaily(LocalDate.of(2026, 10, 14).toString(), "Was hat dich diese Woche zum Lächeln gebracht?", mine = true, partner = true)) })
    @Test fun questionWaiting() = both("question_waiting", WidgetKind.QUESTION, 173, 173, snap = snap { copy(daily = WidgetDaily(LocalDate.of(2026, 10, 14).toString(), "Was hat dich diese Woche zum Lächeln gebracht?", mine = true, partner = false)) })
    @Test fun touchWide() = both("touch_wide", WidgetKind.TOUCH, 358, 80)
    @Test fun touchBig() = both("touch_big", WidgetKind.TOUCH, 358, 173)
    @Test fun touchSmall() = both("touch_small", WidgetKind.TOUCH, 173, 80)
    @Test fun touchSent() = both("touch_sent", WidgetKind.TOUCH, 358, 173, feedback = "kiss" to true)
    @Test fun touchSentNudge() = both("touch_sent_nudge", WidgetKind.TOUCH, 358, 80, feedback = "nudge" to true)
    @Test fun touchFailed() = both("touch_failed", WidgetKind.TOUCH, 358, 80, feedback = "think" to false)
    @Test fun touchHug() = both("touch_hug", WidgetKind.TOUCH, 358, 80, snap = snap { this }, lang = "en")
    @Test fun roomAnniversary() = both(
        "room_anniversary", WidgetKind.ROOM, 358, 440,
        snap = snap { copy(countdowns = listOf(CountdownItem("a", "anniversary", "", LocalDate.of(2023, 10, 14).toString(), yearly = true, icon = "ring"))) }
    )
    @Test fun roomSmall() = both("room_small", WidgetKind.ROOM, 358, 250)
    @Test fun room() = both("room", WidgetKind.ROOM, 358, 440)
    @Test fun roomEnglish() = both("room_en", WidgetKind.ROOM, 358, 440, lang = "en")
    @Test fun pointsSquare() = both("points_square", WidgetKind.POINTS, 173, 173, snap = snap { copy(points = WidgetPoints(120)) })
    @Test fun pointsWide() = both("points_wide", WidgetKind.POINTS, 358, 80, snap = snap { copy(points = WidgetPoints(120)) })
    @Test fun pointsThousands() = both("points_thousands", WidgetKind.POINTS, 173, 173, snap = snap { copy(points = WidgetPoints(1250)) })
    @Test fun pointsDebt() = both("points_debt", WidgetKind.POINTS, 173, 173, snap = snap { copy(points = WidgetPoints(-30)) })
    @Test fun pointsEnglish() = both("points_en", WidgetKind.POINTS, 173, 173, lang = "en", snap = snap { copy(points = WidgetPoints(1)) })
    @Test fun pointsLoading() = both("points_loading", WidgetKind.POINTS, 173, 173, snap = snap { copy(points = null) })
    @Test fun notLoggedIn() = both("gate_login", WidgetKind.STREAK, 173, 173, snap = { WidgetSnapshot() })
    @Test fun loading() = both("gate_loading", WidgetKind.PET, 173, 173, snap = { WidgetSnapshot(loggedIn = true) })
    @Test fun noPartner() = both("gate_partner", WidgetKind.MOOD, 358, 80, snap = { WidgetSnapshot(loggedIn = true, hasPartner = false, updatedAt = 1) })
}
