package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.MomentItem
import de.nicgeon.couplesapp.goodnews.ComposeActions
import de.nicgeon.couplesapp.goodnews.DraftVideo
import de.nicgeon.couplesapp.goodnews.GoodNewsComposeContent
import de.nicgeon.couplesapp.goodnews.GoodNewsItem
import de.nicgeon.couplesapp.goodnews.GoodNewsListPage
import de.nicgeon.couplesapp.goodnews.GoodNewsLogic
import de.nicgeon.couplesapp.goodnews.GoodNewsOverview
import de.nicgeon.couplesapp.goodnews.GoodNewsReadPage
import de.nicgeon.couplesapp.goodnews.GoodNewsVideo
import de.nicgeon.couplesapp.goodnews.StoryFrame
import de.nicgeon.couplesapp.memories.MomentCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** Gute Nachrichten (Roadmap Punkt 25): Schreib-Blatt (aus der Stimmung und frei, mit Video), Lesen mit Anstößen, Übersicht, Story, Zeitleiste. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1300dp-xhdpi")
class GoodNewsRenderTest : RenderTestBase() {
    private val now = Instant.now()
    private fun ago(minutes: Long) = now.minusSeconds(minutes * 60).toString()
    private val story = GoodNewsVideo(5_000_000, now.plusSeconds(21 * 3600).toString())
    private val items = listOf(
        GoodNewsItem("a", "Ich habe die Stelle bekommen! Ab März bin ich Teamleitung.", "PROUD", mine = false, createdAt = ago(5), video = story),
        GoodNewsItem("b", "Die Wohnung ist zugesagt, wir dürfen sie im Januar anschauen.", "EXCITED", mine = true, createdAt = ago(180), read = true, reply = "Wie schön! Wie feiern wir das? Ich bring Kuchen mit.", replyAt = ago(120)),
        GoodNewsItem("c", "Meine Oma hat angerufen und klang richtig fit.", "HAPPY", mine = true, createdAt = ago(60 * 26), read = true),
        GoodNewsItem("d", "Der Kuchen ist gelungen. Endlich!", null, mine = false, createdAt = ago(60 * 24 * 9), read = true, reply = "Erzähl mir alles! Welches Rezept?")
    )
    private val overview = GoodNewsOverview(items, unread = 1, unanswered = 1, sentToday = 1)
    private val actions = ComposeActions({}, {}, {}, {}, {}, {})
    private val recent: (GoodNewsItem) -> Boolean = { n -> (!n.mine && n.reply == null) || runCatching { java.time.Duration.between(Instant.parse(n.createdAt), now).toDays() < 7 }.getOrDefault(false) }

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1300, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    private fun sheet(name: String, dark: Boolean, lang: String = "de", height: Int = 1100, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) { Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 24.dp)) { content() } }
        }

    @Test fun composeMoodLight() = sheet("goodnews_compose_mood_light", false) {
        GoodNewsComposeContent("PROUD", "Ben", "Ich habe die Stelle bekommen!", 200, DraftVideo.None, 20, false, "", actions)
    }
    @Test fun composeMoodDark() = sheet("goodnews_compose_mood_dark", true) {
        GoodNewsComposeContent("PROUD", "Ben", "", 200, DraftVideo.Ready(14), 20, false, "", actions)
    }
    @Test fun composePreparingLight() = sheet("goodnews_compose_preparing_light", false) {
        GoodNewsComposeContent(null, "Ben", "Rate mal, wer die Prüfung bestanden hat", 200, DraftVideo.Preparing, 20, false, "", actions)
    }
    @Test fun composeEnglishDark() = sheet("goodnews_compose_en_dark", true, "en") {
        GoodNewsComposeContent("HAPPY", "James", "", 200, DraftVideo.Failed("The video couldn’t be prepared. Try another one."), 20, false, "", actions)
    }

    private fun read(item: GoodNewsItem, reply: String, storyHours: Int?) = @Composable {
        GoodNewsReadPage(
            item, "Ben", "A", GoodNewsLogic.metaLine(item, "Ben"), reply, 300, false, "", {}, {}, {}
        ) { if (storyHours != null) StoryFrame(null, storyHours, false, false, "Ben") {} }
    }
    @Test fun readLight() = page("goodnews_read_light", false) { read(items[0], "Wie hat sich das angefühlt? ", 21)() }
    @Test fun readDark() = page("goodnews_read_dark", true) { read(items[0], "", 21)() }
    @Test fun readAnsweredLight() = page("goodnews_read_answered_light", false, height = 900) {
        read(items[0].copy(reply = "Erzähl mir alles! Ich bin so stolz auf dich.", video = null), "", null)()
    }

    @Test fun listLight() = page("goodnews_list_light", false, height = 1600) {
        GoodNewsListPage(overview, "Ben", "A", { GoodNewsLogic.metaLine(it, "Ben") }, recent, "", {}, {}, {})
    }
    @Test fun listDark() = page("goodnews_list_dark", true, height = 1600) {
        GoodNewsListPage(overview, "Ben", "A", { GoodNewsLogic.metaLine(it, "Ben") }, recent, "", {}, {}, {})
    }
    @Test fun listEmptyEnglish() = page("goodnews_list_empty_en", false, "en", height = 700) {
        GoodNewsListPage(GoodNewsOverview(), "James", "A", { "" }, { true }, "", {}, {}, {})
    }

    @Test fun momentsLight() = page("goodnews_moments_light", false, height = 600) { moments() }
    @Test fun momentsDark() = page("goodnews_moments_dark", true, height = 600) { moments() }

    @Composable private fun moments() {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MomentCard(MomentItem("good_news", "2026-12-09", code = "PROUD", text = "Ich habe die Stelle bekommen!", askedBy = "partner", myAnswer = "Wie feiern wir das?"), "Ben", false, {})
            MomentCard(MomentItem("good_news", "2026-12-01", text = "Die Wohnung ist zugesagt.", askedBy = "me"), "Ben", false, {})
        }
    }
}
