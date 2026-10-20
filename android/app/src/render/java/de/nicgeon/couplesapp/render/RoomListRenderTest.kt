package de.nicgeon.couplesapp.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.home.RoomList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Die Startseite als Liste (Einstellung „Startseite“): jedes Möbel der Szene hat eine Zeile, auch der Countdown. Hohes Fenster, damit die ganze Liste sichtbar ist. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class RoomListRenderTest : RenderTestBase() {
    private fun list(name: String, dark: Boolean, c: CountdownCalendar, lang: String = "de", partner: String = "Ben") = render(name, dark, 390, 1500, lang = lang) {
        Surface(Modifier.size(390.dp, 1500.dp), color = MaterialTheme.colorScheme.background) {
            RoomList(state = sampleState(dark, countdown = c).copy(partnerName = partner), onMood = {}, onPet = {}, onQuiz = {}, onVouchers = {}, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
    }

    @Test fun listNext() = list("roomlist_next_light", false, CountdownCalendar.Next("Urlaub in Italien", "plane", 17, false))
    // Ein langer Anzeigename füllt die Breite der Kachel: der Name steht zentriert und wird gekürzt, nicht links abgeschnitten
    @Test fun listLongName() = list("roomlist_longname_dark", true, CountdownCalendar.Empty, partner = "Claude Testpartner")
    @Test fun listEmpty() = list("roomlist_empty_dark", true, CountdownCalendar.Empty)
}
