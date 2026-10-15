package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.mood.MoodPicker
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Auswahl der Gefühle (Entwurf „Gefühle“): der obere Teil des Blatts im Fenster 390 × 844 dp, hell und dunkel, deutsch und englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class MoodPickerRenderTest : RenderTestBase() {

    @Test fun pickerLight() = render("mood_picker_light", false, 390, 844, frames = 6) { Picker("IN_LOVE") }
    @Test fun pickerDark() = render("mood_picker_dark", true, 390, 844, frames = 6) { Picker("IN_LOVE") }
    @Test fun pickerEnglishLight() = render("mood_picker_en_light", false, 390, 844, frames = 6, lang = "en") { Picker("COZY") }
    @Test fun pickerEmptyDark() = render("mood_picker_empty_dark", true, 390, 844, frames = 6) { Picker(null, recent = emptyList()) }
}

/** Dieselbe Auswahl in voller Länge (Fenster 390 × 2300 dp): alle sechs Bereiche mit allen 43 Gefühlen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h2300dp-xhdpi")
class MoodPickerFullRenderTest : RenderTestBase() {
    @Test fun pickerFullLight() = render("mood_picker_full_light", false, 390, 2300, frames = 6) { Picker("IN_LOVE") }
    @Test fun pickerFullDark() = render("mood_picker_full_dark", true, 390, 2300, frames = 6) { Picker("CURIOUS") }
    @Test fun pickerFullEnglishDark() = render("mood_picker_full_en_dark", true, 390, 2300, frames = 6, lang = "en") { Picker("SAD") }
}

@Composable
private fun Picker(current: String?, recent: List<String> = listOf("IN_LOVE", "COZY", "TIRED", "CURIOUS")) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLow
    Surface(color = bg, modifier = Modifier.fillMaxSize()) {
        MoodPicker(currentMood = current, partnerName = "Ben", recent = recent, reduceMotion = true, background = bg, onSelect = {})
    }
}
