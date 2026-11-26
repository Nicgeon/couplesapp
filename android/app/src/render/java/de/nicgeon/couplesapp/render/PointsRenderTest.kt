package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.points.FulfillSheetContent
import de.nicgeon.couplesapp.points.PointEntry
import de.nicgeon.couplesapp.points.PointRules
import de.nicgeon.couplesapp.points.PointsActions
import de.nicgeon.couplesapp.points.PointsMainPage
import de.nicgeon.couplesapp.points.PointsOverview
import de.nicgeon.couplesapp.points.PointsWeek
import de.nicgeon.couplesapp.points.RulesPage
import de.nicgeon.couplesapp.points.ShopActions
import de.nicgeon.couplesapp.points.ShopItem
import de.nicgeon.couplesapp.points.ShopOverview
import de.nicgeon.couplesapp.points.ShopPage
import de.nicgeon.couplesapp.points.WISHES_TAB_MINE
import de.nicgeon.couplesapp.points.WISHES_TAB_PARTNER
import de.nicgeon.couplesapp.points.Wish
import de.nicgeon.couplesapp.points.WishesActions
import de.nicgeon.couplesapp.points.WishesOverview
import de.nicgeon.couplesapp.points.WishesPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Das gemeinsame Sparschwein: Hauptseite, Shop, Wunschzettel (beide Reiter, Blatt „Erfüllen“) und Regeln, hell, dunkel und englisch; dazu das Wohnzimmer mit Sparschwein und Zubehör. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class PointsRenderTest : RenderTestBase() {
    private val rules = PointRules()
    private val now = Instant.now()
    private fun ago(hours: Long) = now.minus(hours, ChronoUnit.HOURS).toString()

    private val history = listOf(
        PointEntry("1", "activity", 10, ref = "streak:2026-10-19", createdAt = ago(1)),
        PointEntry("2", "activity", 6, ref = "daily:2026-10-19", createdAt = ago(5)),
        PointEntry("3", "activity", 6, ref = "game:g1", reason = "connect4", createdAt = ago(22)),
        PointEntry("4", "purchase", -40, ref = "item:lights", byPartner = true, createdAt = ago(26)),
        PointEntry("5", "activity", 10, ref = "quiz:q1", createdAt = ago(50)),
        PointEntry("6", "purchase", -35, ref = "gift:x", createdAt = ago(54)),
        // Aus der Zeit vor dem Sparschwein: bleibt im Verlauf lesbar
        PointEntry("7", "gift", 20, reason = "Danke fürs Kochen", byPartner = true, createdAt = ago(400))
    )
    private val week = PointsWeek(48, days = 5, daily = 3, games = 2)
    private fun overview(balance: Int = 205, w: PointsWeek = week, h: List<PointEntry> = history) = PointsOverview(balance, h, rules, listOf("lights", "ball"), week = w)
    private val items = listOf("monstera" to 60, "lights" to 40, "candles" to 25, "frames" to 35, "cushion" to 30, "ball" to 15, "cactus" to 20)
        .map { (k, p) -> ShopItem(k, p, owned = k in setOf("candles", "ball"), boughtByMe = k == "ball") }
    private val shop = ShopOverview(205, items, rules)
    private val noActions = PointsActions({}, {}, {}, {})

    private val wishes = WishesOverview(
        mine = listOf(Wish("m1", "Gemeinsam kochen, was Neues", true, createdAt = ago(30)), Wish("m2", "Ein Abend ohne Handys", true, createdAt = ago(100))),
        partner = listOf(
            Wish("p1", "Frühstück ans Bett", false, createdAt = ago(75)), Wish("p2", "Zusammen in die Sauna", false, createdAt = ago(24 * 8)),
            Wish("p3", "Du suchst den Film aus", false, createdAt = ago(24 * 15))
        ),
        fulfilled = listOf(
            Wish("f1", "Massage", false, "fulfilled", fulfilledByMe = true, fulfilledAt = ago(30)),
            Wish("f2", "Spaziergang mit Eis", false, "fulfilled", voucher = true, fulfilledByMe = true, fulfilledAt = ago(24 * 9)),
            Wish("f3", "Blumen", true, "fulfilled", fulfilledByMe = false, fulfilledAt = ago(50))
        )
    )
    private val wishActions = WishesActions({}, {}, {}, { _, _ -> }, {}, {})

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 844, content: @androidx.compose.runtime.Composable () -> Unit) =
        render(name, dark, 390, height, frames = 4, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    @Test fun mainLight() = page("points_main_light", false, height = 1100) { PointsMainPage(overview(), "Ben", "Anna & Ben", noActions) }
    @Test fun mainDark() = page("points_main_dark", true, height = 1100) { PointsMainPage(overview(), "Ben", "Anna & Ben", noActions) }
    @Test fun mainEnglish() = page("points_main_en", false, "en", height = 1100) { PointsMainPage(overview(), "Ben", "Anna & Ben", noActions) }
    @Test fun mainEmpty() = page("points_main_empty_light", false, height = 844) { PointsMainPage(overview(0, PointsWeek(), emptyList()), "Ben", "", noActions) }

    private val shopActions = ShopActions({}, {}, { _, _ -> })
    @Test fun shopLight() = page("points_shop_light", false, height = 1300) { ShopPage(shop, "Ben", false, "", shopActions) }
    @Test fun shopDark() = page("points_shop_dark", true, height = 1300) { ShopPage(shop, "Ben", false, "", shopActions) }

    @Test fun wishesPartnerLight() = page("points_wishes_partner_light", false, height = 1100) { WishesPage(wishes, "Ben", WISHES_TAB_PARTNER, false, "", "", {}, wishActions) }
    @Test fun wishesPartnerDark() = page("points_wishes_partner_dark", true, height = 1100) { WishesPage(wishes, "Ben", WISHES_TAB_PARTNER, false, "", "", {}, wishActions) }
    @Test fun wishesMineLight() = page("points_wishes_mine_light", false, height = 1150) { WishesPage(wishes, "Ben", WISHES_TAB_MINE, false, "", "Picknick im Park", {}, wishActions) }
    @Test fun wishesMineDark() = page("points_wishes_mine_dark", true, height = 1150) { WishesPage(wishes, "Ben", WISHES_TAB_MINE, false, "", "Picknick im Park", {}, wishActions) }
    @Test fun wishesMineEnglish() = page("points_wishes_mine_en", false, "en", height = 1150) { WishesPage(wishes, "James", WISHES_TAB_PARTNER, false, "", "", {}, wishActions) }
    @Test fun wishesEmpty() = page("points_wishes_empty_light", false, height = 844) { WishesPage(WishesOverview(), "Jonas", WISHES_TAB_PARTNER, false, "", "", {}, wishActions) }
    @Test fun fulfillLight() = page("points_fulfill_light", false, height = 520) { FulfillSheetContent(wishes.partner[0], "Ben", false, "", {}, {}) }
    @Test fun fulfillDark() = page("points_fulfill_dark", true, height = 520) { FulfillSheetContent(wishes.partner[0], "Ben", false, "", {}, {}) }

    @Test fun rulesLight() = page("points_rules_light", false, height = 1000) { RulesPage(rules) {} }
    @Test fun rulesEnglishDark() = page("points_rules_dark_en", true, "en", height = 1000) { RulesPage(rules) {} }

    private fun room(name: String, dark: Boolean, points: Int?, items: Set<String>, lang: String = "de") = render(name, dark, 390, 768, lang = lang) {
        LivingRoomScene(state = sampleState(dark).copy(points = points, items = items), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
    }
    private val allItems = setOf("monstera", "lights", "candles", "frames", "cushion", "ball", "cactus")
    @Test fun roomPiggyLight() = room("points_room_piggy_light", false, 120, emptySet())
    @Test fun roomPiggyDark() = room("points_room_piggy_dark", true, 120, emptySet())
    @Test fun roomPiggyDebt() = room("points_room_piggy_debt", false, -30, emptySet())
    @Test fun roomPiggyUnknown() = room("points_room_piggy_unknown", false, null, emptySet())
    @Test fun roomAllLight() = room("points_room_all_light", false, 120, allItems)
    @Test fun roomAllDark() = room("points_room_all_dark", true, 1250, allItems)
    @Test fun roomSomeLight() = room("points_room_some_light", false, 45, setOf("lights", "ball", "monstera"))
}
