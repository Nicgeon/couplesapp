package de.nicgeon.couplesapp.render

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.home.RoomState
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.pet.PetPose
import org.junit.Rule
import java.io.File
import kotlin.math.roundToInt

/**
 * Render-Prüfstand: zeichnet Szenen und Bildschirme ohne Emulator als PNG (Robolectric, native Grafik).
 * Wird nur mit `./gradlew -PrenderTest …` mitgebaut (siehe app/build.gradle.kts und CLAUDE.md); die Bilder landen in `app/build/render`.
 * Fenstergröße und Dichte kommen aus `@Config(qualifiers = …)` der jeweiligen Testklasse, deshalb braucht jede Fenstergröße eine eigene Klasse.
 */
abstract class RenderTestBase {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** Zeichnet [content] in ein Fenster von [widthDp] × [heightDp] und schreibt es nach `<render.out>/<name>.png`. */
    protected fun render(name: String, dark: Boolean, widthDp: Int, heightDp: Int, frames: Int = 2, lang: String = "de", content: @Composable () -> Unit) {
        AppLocale.init(ApplicationProvider.getApplicationContext())
        // Die Entwürfe sind deutsch, deshalb ist Deutsch Standard; mit lang = "en" lässt sich die englische Fassung prüfen
        AppLocale.setLanguage(ApplicationProvider.getApplicationContext(), lang)
        // Die Uhr bleibt stehen, bis wir sie selbst vorstellen: Endlos-Animationen laufen sonst weiter
        rule.mainClock.autoAdvance = false
        rule.setContent { CouplesTheme(darkTheme = dark) { Box(Modifier.size(widthDp.dp, heightDp.dp)) { content() } } }
        repeat(frames) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()

        // `captureToImage` läuft unter Robolectric in ein Timeout, deshalb wird die Fensterwurzel von Hand gezeichnet
        val density = rule.activity.resources.displayMetrics.density
        val bitmap = Bitmap.createBitmap((widthDp * density).roundToInt(), (heightDp * density).roundToInt(), Bitmap.Config.ARGB_8888)
        rule.activity.window.decorView.draw(Canvas(bitmap))
        val dir = File(System.getProperty("render.out") ?: "build/render").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

/** Beispielzustand der Startseite (alles gefüllt, offene Frage des Tages, neuer Rückblick). */
fun sampleState(
    dark: Boolean, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY,
    countdown: CountdownCalendar = CountdownCalendar.Next("Urlaub", "plane", 17, false),
    deco: AnniversaryDeco = AnniversaryDeco(),
    species: String = "cat", pose: PetPose = PetPose.IDLE
) = RoomState(
    myMoodId = "HAPPY", partnerMoodId = "IN_LOVE", myMoodLabel = "Glücklich", partnerMoodLabel = "Verliebt", partnerName = "Ben",
    petSpecies = species, petName = "Mimi", petPose = pose, timeOfDay = time,
    streakDays = 12, plantWilt = 0, dailyOpen = true, reviewNew = true, countdown = countdown, deco = deco
)
