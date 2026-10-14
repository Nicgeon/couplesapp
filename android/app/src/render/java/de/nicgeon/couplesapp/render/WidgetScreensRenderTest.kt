package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.account.WidgetsPage
import de.nicgeon.couplesapp.widget.ConfigScreen
import de.nicgeon.couplesapp.widget.WidgetInput
import de.nicgeon.couplesapp.widget.WidgetKind
import de.nicgeon.couplesapp.widget.WidgetSettings
import de.nicgeon.couplesapp.widget.sampleSnapshot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime

/** Die Seiten rund um die Widgets in der App: Einrichten (je Widget) und Konto > Widgets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class WidgetScreensRenderTest : RenderTestBase() {
    private val now = LocalDateTime.of(2026, 10, 14, 10, 30)

    private fun config(name: String, dark: Boolean, kind: WidgetKind, lang: String = "de") = render(name, dark, 390, 844, frames = 40, lang = lang) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ConfigScreen(kind, WidgetInput(sampleSnapshot(now, "Ben"), "Anna", now, dark), WidgetSettings(), onClose = {}, onDone = {})
        }
    }

    @Test fun configTouchLight() = config("wcfg_touch_light", false, WidgetKind.TOUCH)
    @Test fun configTouchDark() = config("wcfg_touch_dark", true, WidgetKind.TOUCH)
    @Test fun configCountdownLight() = config("wcfg_countdown_light", false, WidgetKind.COUNTDOWN)
    @Test fun configCountdownDark() = config("wcfg_countdown_dark", true, WidgetKind.COUNTDOWN)
    @Test fun configQuestionLight() = config("wcfg_question_light", false, WidgetKind.QUESTION)
    @Test fun configQuestionDark() = config("wcfg_question_dark", true, WidgetKind.QUESTION, lang = "en")
    @Test fun configPetLight() = config("wcfg_pet_light", false, WidgetKind.PET)

    @Test fun pageLight() = render("wpage_light", false, 390, 844, frames = 40) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { WidgetsPage(onBack = {}) } }
    @Test fun pageDark() = render("wpage_dark", true, 390, 844, frames = 40) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { WidgetsPage(onBack = {}) } }
}
