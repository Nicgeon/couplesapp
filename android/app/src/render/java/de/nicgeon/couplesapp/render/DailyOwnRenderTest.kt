package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.core.network.OwnQuestion
import de.nicgeon.couplesapp.core.network.OwnQuestions
import de.nicgeon.couplesapp.daily.OwnQuestionsContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Eigene Fragen der Paare: das Blatt leer, mit wartenden Fragen, an der Grenze, hell, dunkel und englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class DailyOwnRenderTest : RenderTestBase() {
    private val some = OwnQuestions(
        mine = listOf(OwnQuestion("1", "Was war dein schönster Moment in diesem Jahr?"), OwnQuestion("2", "Wohin würdest du morgen mit mir reisen?")),
        partnerOpen = 2
    )
    private val full = OwnQuestions(mine = (1..5).map { OwnQuestion("$it", "Frage Nummer $it, die auf ihren Tag wartet?") }, partnerOpen = 1)

    private fun page(name: String, dark: Boolean, state: OwnQuestions?, text: String = "", error: String = "", lang: String = "de") =
        render(name, dark, 390, 844, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) { Sheet(state, text, error) }
        }

    @Composable private fun Sheet(state: OwnQuestions?, text: String, error: String) = OwnQuestionsContent(state, text, {}, false, error, "Ben", {}, {})

    @Test fun emptyLight() = page("daily_own_empty_light", false, OwnQuestions())
    @Test fun someLight() = page("daily_own_some_light", false, some, "Wofür bist du gerade dankbar?")
    @Test fun someDark() = page("daily_own_some_dark", true, some, "Wofür bist du gerade dankbar?")
    @Test fun fullLight() = page("daily_own_full_light", false, full, error = "Du hast schon 5 Fragen vorbereitet. Warte, bis eine gestellt wurde.")
    @Test fun someEnglish() = page("daily_own_some_en", false, some, "What are you grateful for right now?", lang = "en")
}
