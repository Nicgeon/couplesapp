package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.thanks.DrawContent
import de.nicgeon.couplesapp.thanks.ThanksActions
import de.nicgeon.couplesapp.thanks.ThanksNote
import de.nicgeon.couplesapp.thanks.ThanksOverview
import de.nicgeon.couplesapp.thanks.ThanksPage
import de.nicgeon.couplesapp.thanks.UnfoldContent
import de.nicgeon.couplesapp.thanks.WeekThanks
import de.nicgeon.couplesapp.thanks.WeekThanksSection
import de.nicgeon.couplesapp.thanks.WriteContent
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** Das Dankbarkeitsglas: Glas in der Küche (mit und ohne neuen Zettel), Seite, Auffalten, Ziehen, Schreiben, Wochen-Zettel; hell, dunkel, englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1300dp-xhdpi")
class ThanksRenderTest : RenderTestBase() {
    private val now = Instant.now()
    private fun ago(days: Long) = now.minusSeconds(days * 86_400 + 600).toString()
    private val notes = listOf(
        ThanksNote("n0", "", "rose", mine = false, createdAt = ago(0)),
        ThanksNote("n1", "Danke, dass du mich heute so früh zum Bahnhof gebracht hast.", "sky", mine = false, createdAt = ago(1), read = true, heart = true),
        ThanksNote("n2", "Deine Suppe hat meinen ganzen Tag gerettet.", "rose", mine = true, createdAt = ago(2), read = true, heart = true),
        ThanksNote("n3", "Danke fürs Zuhören gestern Abend.", "sage", mine = false, createdAt = ago(3), read = true),
        ThanksNote("n4", "Du hast heute so schön gelacht.", "lilac", mine = true, createdAt = ago(4)),
        ThanksNote("n5", "Danke für den Kaffee ans Bett.", "honey", mine = true, createdAt = ago(40), read = true)
    )
    private val overview = ThanksOverview(notes, unread = 1, writtenToday = 1)
    private val notesEn = listOf(
        ThanksNote("e1", "Thank you for driving me to the station so early today.", "sky", mine = false, createdAt = ago(1), read = true),
        ThanksNote("e2", "Your soup saved my whole day.", "rose", mine = true, createdAt = ago(2), read = true, heart = true)
    )
    private val actions = ThanksActions({}, {}, {}, {}, {}, {})
    private val day: (String) -> String = { de.nicgeon.couplesapp.thanks.ThanksLogic.dayLabel(it) }

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1300, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    private fun kitchen(name: String, dark: Boolean, unread: Int, tags: Boolean = false) = render(name, dark, 390, 768) {
        val shown = if (tags) de.nicgeon.couplesapp.home.ROOM_TAGS.filter { it.room == 1 }.map { it.id }.toSet() else emptySet()
        KitchenScene(state = sampleState(dark, if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY).copy(thanksUnread = unread, tags = shown), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})
    }

    @Test fun kitchenLight() = kitchen("thanks_kitchen_light", false, 0)
    @Test fun kitchenLightNew() = kitchen("thanks_kitchen_light_new", false, 1)
    @Test fun kitchenDarkNew() = kitchen("thanks_kitchen_dark_new", true, 2)
    @Test fun kitchenTagsLight() = kitchen("thanks_kitchen_tags_light", false, 1, tags = true)
    @Test fun kitchenTagsDark() = kitchen("thanks_kitchen_tags_dark", true, 0, tags = true)

    @Test fun mainLight() = page("thanks_light", false) { ThanksPage(overview, "Ben", "A", day, false, "", actions) }
    @Test fun mainDark() = page("thanks_dark", true) { ThanksPage(overview, "Ben", "A", day, false, "", actions) }
    @Test fun mainEnglish() = page("thanks_en", false, "en", height = 1000) { ThanksPage(ThanksOverview(notesEn, writtenToday = 10), "James", "A", day, false, "", actions) }
    @Test fun emptyDark() = page("thanks_empty_dark", true, height = 800) { ThanksPage(ThanksOverview(), "Ben", "A", day, false, "", actions) }

    @Test fun unfoldLight() = page("thanks_unfold_light", false, height = 700) {
        UnfoldContent(ThanksNote("u", "Danke, dass du heute für mich eingekauft hast, obwohl du selbst so müde warst.", "honey", createdAt = ago(0), read = true), "Ben", "heute", false, "") {}
    }
    @Test fun unfoldDark() = page("thanks_unfold_dark", true, height = 700) {
        UnfoldContent(ThanksNote("u", "Danke fürs Zuhören.", "lilac", createdAt = ago(0), read = true, heart = true), "Ben", "heute", false, "") {}
    }
    @Test fun drawLight() = page("thanks_draw_light", false, height = 700) { DrawContent(notes[5], "Ben", "A", "28. Okt.", true) {} }
    @Test fun writeLight() = page("thanks_write_light", false, height = 1000) {
        WriteContent(140, "Ben", false, "", initialText = "Danke, dass du mir heute den Rücken freigehalten hast", initialColor = "rose") { _, _ -> }
    }
    @Test fun writeDarkEnglish() = page("thanks_write_dark_en", true, "en", height = 1000) { WriteContent(140, "James", false, "") { _, _ -> } }
    @Test fun weekLight() = page("thanks_week_light", false, height = 600) {
        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            WeekThanksSection(
                listOf(WeekThanks("Danke, dass du mich so früh zum Bahnhof gebracht hast.", "sky", false, "2026-12-08", true), WeekThanks("Deine Suppe hat meinen Tag gerettet.", "rose", true, "2026-12-07", true)),
                "Ben", "A"
            )
        }
    }
}
