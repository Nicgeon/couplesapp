package de.nicgeon.couplesapp.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.adventure.Adventure
import de.nicgeon.couplesapp.adventure.AdventureActions
import de.nicgeon.couplesapp.adventure.AdventurePage
import de.nicgeon.couplesapp.adventure.AdventureSheetActions
import de.nicgeon.couplesapp.adventure.AdventureSheetContent
import de.nicgeon.couplesapp.adventure.AdventuresOverview
import de.nicgeon.couplesapp.adventure.CardSheetContent
import de.nicgeon.couplesapp.adventure.HandCard
import de.nicgeon.couplesapp.adventure.OwnCardContent
import de.nicgeon.couplesapp.adventure.PassPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Die Abenteuer-Karten: Seite, Vorschlag, Blätter, Pass und eigene Karte; hell, dunkel und englisch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class AdventureRenderTest : RenderTestBase() {
    private val today = LocalDate.now()
    private val hand = listOf(
        HandCard("thrill-1", "Zusammen bouldern", "Eine Schnupperstunde in der Kletterhalle. Schuhe gibt es dort, Mut bringt ihr mit.", "thrill", "short", "some"),
        HandCard("cook-1", "Sushi selbst rollen", "Reis, Nori und was der Kühlschrank hergibt.", "cook", "short", "low", status = "saved", adventureId = "s1"),
        HandCard("outdoor-1", "Sonnenaufgang von oben", "Weckt euch früh, nehmt Thermoskanne und Decke mit.", "outdoor", "half", "free")
    )
    private val handEn = listOf(
        HandCard("thrill-1", "Go bouldering together", "A taster hour at the climbing gym. They have the shoes, you bring the courage.", "thrill", "short", "some"),
        HandCard("cook-1", "Roll your own sushi", "Rice, nori and whatever the fridge has to offer.", "cook", "short", "low"),
        HandCard("outdoor-1", "Sunrise from up high", "Get up early, bring a flask and a blanket.", "outdoor", "half", "free")
    )
    private val proposal = Adventure("p1", "home-1", "Ein Abend ohne Strom", "Kerzen, ein Brettspiel und Geschichten von früher.", "home", "short", "free", "proposed")
    private val planned = Adventure("a1", "culture-1", "Ein Konzert, das keiner kennt", "Eine Band, von der ihr noch nie gehört habt.", "culture", "short", "some", "accepted", planDate = today.plusDays(9).toString())
    private val accepted = Adventure("a2", "learn-1", "Ein Tanzkurs zum Ausprobieren", "", "learn", "short", "some", "accepted")
    private val saved = Adventure("s1", "cook-1", "Sushi selbst rollen", "", "cook", "short", "low", "saved")
    private val own = Adventure("o1", null, "Flohmarkt mit 5 €", "", "outdoor", "half", "low", "saved", own = true, mine = true)
    private val lived = listOf(
        Adventure("l1", "culture-6", "Ein Viertel, das ihr nicht kennt", "", "culture", "half", "free", "lived", livedOn = today.minusDays(5).toString(), photoId = "p1"),
        Adventure("l2", "cook-3", "Brot backen", "", "cook", "half", "low", "lived", livedOn = today.minusDays(20).toString(), photoId = "p2"),
        Adventure("l3", "outdoor-2", "Nachtwanderung mit Stirnlampe", "", "outdoor", "short", "free", "lived", livedOn = today.minusDays(50).toString())
    )
    private val overview = AdventuresOverview(
        cycleStart = today.toString(), nextCycle = today.plusDays(9).toString(), hand = hand,
        active = listOf(proposal, planned, accepted, saved, own), lived = lived, livedTotal = 7,
        stamps = mapOf("outdoor" to 3, "cook" to 2, "culture" to 1, "thrill" to 1)
    )
    private val actions = AdventureActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private val sheetActions = AdventureSheetActions({}, {}, {}, {}, {}, {}, {})
    private val photo: @Composable (String, Modifier) -> Unit = { id, m ->
        Box(m.background(Brush.verticalGradient(if (id == "p1") listOf(Color(0xFF26233A), Color(0xFFD9547E)) else listOf(Color(0xFFFFF3DD), Color(0xFFE9A23B)))))
    }

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 1500, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 3, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    @Test fun mainLight() = page("adventure_light", false) { AdventurePage(overview, "Ben", today, false, "", actions) }
    @Test fun mainDark() = page("adventure_dark", true) { AdventurePage(overview, "Ben", today, false, "", actions) }
    @Test fun mainEnglishEmpty() = page("adventure_en", false, "en", height = 1100) {
        AdventurePage(AdventuresOverview(cycleStart = today.toString(), nextCycle = today.plusDays(1).toString(), hand = handEn), "James", today, false, "", actions)
    }
    @Test fun cardLight() = page("adventure_card_light", false, height = 900) { CardSheetContent(hand[0], "Ben", false, "", {}, {}) }
    @Test fun cardDark() = page("adventure_card_dark", true, height = 900) { CardSheetContent(hand[1], "Ben", false, "", {}, {}) }
    @Test fun plannedLight() = page("adventure_planned_light", false, height = 800) { AdventureSheetContent(planned, "Ben", today, 10, false, "", sheetActions) }
    @Test fun proposedDark() = page("adventure_proposed_dark", true, height = 600) { AdventureSheetContent(proposal, "Ben", today, 10, false, "", sheetActions) }
    @Test fun ownSavedLight() = page("adventure_own_saved_light", false, height = 600) { AdventureSheetContent(own, "Ben", today, 10, false, "", sheetActions) }
    @Test fun passLight() = page("adventure_pass_light", false, height = 1100) { PassPage(overview, "Ben", today, photo, {}, {}) }
    @Test fun passDarkEmpty() = page("adventure_pass_dark", true, height = 900) { PassPage(AdventuresOverview(), "Ben", today, photo, {}, {}) }
    @Test fun ownNewLight() = page("adventure_own_light", false, height = 1000) { OwnCardContent(null, 80, "Ben", false, "") { _, _, _, _, _ -> } }
    @Test fun ownEditDark() = page("adventure_own_dark", true, height = 1000) { OwnCardContent(own, 80, "Ben", false, "") { _, _, _, _, _ -> } }
}
