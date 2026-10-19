package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.points.Amends
import de.nicgeon.couplesapp.points.AmendsActions
import de.nicgeon.couplesapp.points.AmendsPage
import de.nicgeon.couplesapp.points.BuySheetContent
import de.nicgeon.couplesapp.points.GiveSheetContent
import de.nicgeon.couplesapp.points.Offer
import de.nicgeon.couplesapp.points.OfferActions
import de.nicgeon.couplesapp.points.OffersPage
import de.nicgeon.couplesapp.points.PointEntry
import de.nicgeon.couplesapp.points.PointRules
import de.nicgeon.couplesapp.points.PointsActions
import de.nicgeon.couplesapp.points.PointsMainPage
import de.nicgeon.couplesapp.points.PointsOverview
import de.nicgeon.couplesapp.points.Purchase
import de.nicgeon.couplesapp.points.ResetPreview
import de.nicgeon.couplesapp.points.RulesPage
import de.nicgeon.couplesapp.points.ShopActions
import de.nicgeon.couplesapp.points.ShopItem
import de.nicgeon.couplesapp.points.ShopOverview
import de.nicgeon.couplesapp.points.ShopPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Punkte und Shop: alle Seiten und Blätter mit Beispieldaten, hell, dunkel und englisch; dazu das Wohnzimmer mit Sparschwein und Zubehör. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class PointsRenderTest : RenderTestBase() {
    private val rules = PointRules()
    private val now = Instant.now()
    private fun ago(hours: Long) = now.minus(hours, ChronoUnit.HOURS).toString()

    private val history = listOf(
        PointEntry("1", "activity", 5, ref = "streak:2026-10-19", createdAt = ago(1)),
        PointEntry("2", "gift", 20, reason = "Danke fürs Kochen", byPartner = true, createdAt = ago(3)),
        PointEntry("3", "activity", 3, ref = "daily:2026-10-19", createdAt = ago(5)),
        PointEntry("4", "deduct", -10, reason = "Zahnpasta-Deckel offen", joke = true, byPartner = true, createdAt = ago(20)),
        PointEntry("5", "purchase", -50, reason = "Massage", ref = "purchase:1", createdAt = ago(26)),
        PointEntry("6", "activity", 1, ref = "pet:2026-10-18:1", createdAt = ago(30)),
        PointEntry("7", "reset", -20, byPartner = true, reverted = false, createdAt = ago(90))
    )
    private val amends = listOf(
        Amends("a1", "breakfast", "", 20, "open", mine = true, createdAt = ago(20)),
        Amends("a2", "date", "", 15, "reported", mine = false, createdAt = ago(40))
    )
    private val preview = ResetPreview(85, 80, listOf(
        PointEntry("p1", "gift", 15, reason = "Müll rausgebracht", createdAt = ago(2)),
        PointEntry("p2", "deduct", -10, reason = "Handtuch liegen gelassen", joke = true, createdAt = ago(14))
    ))
    private fun overview(balance: Int = 120, debt: Boolean = false) = PointsOverview(
        if (debt) -30 else balance, 85, history, amends, preview, rules, listOf("lights", "ball")
    )
    private val offers = listOf(Offer("o1", "Du suchst den Film aus", 20), Offer("o2", "Frühstück ans Bett", 40), Offer("o3", "Massage", 50), Offer("o4", "Date-Abend nach Wahl", 150))
    private val items = listOf("monstera" to 60, "lights" to 40, "candles" to 25, "rug" to 30, "frames" to 35, "cushion" to 30, "ball" to 15, "cactus" to 20)
        .map { (k, p) -> ShopItem(k, p, owned = k in setOf("candles", "ball"), boughtByMe = k == "ball") }
    private val shop = ShopOverview(120, offers, offers.take(3).map { it.copy(id = "m" + it.id) }, emptyList(), items, rules)
    // Gutschein-Angebote und gekaufte Gutscheine: Ben bietet „Kinoabend“ an, Anna hat „Date-Abend“ als Gutschein gekauft (Ben stellt ihn aus) und Ben einen von ihr
    private val voucherOffers = listOf(Offer("v1", "Kinoabend", 40, voucher = true), Offer("v2", "Essen gehen", 80, voucher = true))
    private val voucherShop = shop.copy(
        partnerOffers = offers + voucherOffers, myOffers = offers.take(2).map { it.copy(id = "m" + it.id) } + voucherOffers.take(1).map { it.copy(id = "mv1") },
        purchases = listOf(
            Purchase("p1", "Kinoabend", 40, "open", mine = false, voucher = true), Purchase("p2", "Date-Abend", 150, "open", mine = true, voucher = true),
            Purchase("p3", "Massage", 50, "fulfilled", mine = true)
        )
    )
    private val noActions = PointsActions({}, {}, {}, {}, {}, {}, {}, {})

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 844, content: @androidx.compose.runtime.Composable () -> Unit) =
        render(name, dark, 390, height, frames = 4, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    @Test fun mainLight() = page("points_main_light", false, height = 1300) { PointsMainPage(overview(), "Ben", noActions) }
    @Test fun mainDark() = page("points_main_dark", true, height = 1300) { PointsMainPage(overview(), "Ben", noActions) }
    @Test fun mainEnglish() = page("points_main_en", false, "en", height = 1300) { PointsMainPage(overview(), "Ben", noActions) }
    @Test fun debtLight() = page("points_debt_light", false, height = 1300) { PointsMainPage(overview(debt = true), "Ben", noActions) }
    @Test fun debtDark() = page("points_debt_dark", true, height = 1300) { PointsMainPage(overview(debt = true), "Ben", noActions) }

    @Test fun giveLight() = page("points_give_light", false, height = 700) { GiveSheetContent("Ben", 85, rules, false, "", {}) }
    @Test fun giveDark() = page("points_give_dark", true, height = 700) { GiveSheetContent("Ben", 85, rules, false, "", {}) }

    @Test fun amendsLight() = page("points_amends_light", false, height = 1100) { AmendsPage(amends, "Ben", false, "", AmendsActions({}, { _, _ -> })) }
    @Test fun amendsDark() = page("points_amends_dark", true, height = 1100) { AmendsPage(amends, "Ben", false, "", AmendsActions({}, { _, _ -> })) }

    private val shopActions = ShopActions({}, {}, {}, {}, {}, { _, _ -> })
    @Test fun shopOffersLight() = page("points_shop_offers_light", false, height = 900) { ShopPage(shop, "Ben", 0, false, "", shopActions) }
    @Test fun shopOffersDark() = page("points_shop_offers_dark", true, height = 900) { ShopPage(shop, "Ben", 0, false, "", shopActions) }
    @Test fun shopRoomLight() = page("points_shop_room_light", false, height = 1300) { ShopPage(shop, "Ben", 1, false, "", shopActions) }
    @Test fun shopRoomDark() = page("points_shop_room_dark", true, height = 1300) { ShopPage(shop, "Ben", 1, false, "", shopActions) }
    @Test fun shopVouchersEmptyLight() = page("points_shop_vouchers_empty_light", false, height = 700) { ShopPage(shop, "Ben", 2, false, "", shopActions) }
    @Test fun shopVouchersLight() = page("points_shop_vouchers_light", false, height = 1200) { ShopPage(voucherShop, "Ben", 2, false, "", shopActions) }
    @Test fun shopVouchersDark() = page("points_shop_vouchers_dark", true, height = 1200) { ShopPage(voucherShop, "Ben", 2, false, "", shopActions) }
    @Test fun shopVouchersEnglish() = page("points_shop_vouchers_en", false, "en", height = 1200) { ShopPage(voucherShop, "Ben", 2, false, "", shopActions) }
    @Test fun shopVoucherIssuedLight() = page("points_shop_voucher_issued_light", false, height = 1200) { ShopPage(voucherShop, "Ben", 0, false, "Der Gutschein ist ausgestellt, aber der Kauf ließ sich nicht bestätigen.", shopActions, issued = setOf("p1")) }
    @Test fun buyVoucherLight() = page("points_buy_voucher_light", false, height = 560) { BuySheetContent(voucherOffers[0], 120, "Ben", false, "", {}, {}) }

    @Test fun buyLight() = page("points_buy_light", false, height = 520) { BuySheetContent(offers[2], 120, "Ben", false, "", {}, {}) }
    @Test fun offersVoucherLight() = page("points_offers_voucher_light", false, height = 1100) { OffersPage(voucherShop, "Ben", false, "", OfferActions({}, { _, _, _, _ -> }, {})) }
    @Test fun offersLight() = page("points_offers_light", false, height = 1000) { OffersPage(shop, "Ben", false, "", OfferActions({}, { _, _, _, _ -> }, {})) }
    @Test fun offersDark() = page("points_offers_dark", true, height = 1000) { OffersPage(shop, "Ben", false, "", OfferActions({}, { _, _, _, _ -> }, {})) }
    @Test fun rulesLight() = page("points_rules_light", false, height = 1000) { RulesPage(rules, "Ben") {} }
    @Test fun rulesEnglishDark() = page("points_rules_dark_en", true, "en", height = 1000) { RulesPage(rules, "Ben") {} }

    private fun room(name: String, dark: Boolean, points: Int?, items: Set<String>, lang: String = "de") = render(name, dark, 390, 768, lang = lang) {
        LivingRoomScene(state = sampleState(dark).copy(points = points, items = items), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
    }
    private val allItems = setOf("monstera", "lights", "candles", "rug", "frames", "cushion", "ball", "cactus")
    @Test fun roomPiggyLight() = room("points_room_piggy_light", false, 120, emptySet())
    @Test fun roomPiggyDark() = room("points_room_piggy_dark", true, 120, emptySet())
    @Test fun roomPiggyDebt() = room("points_room_piggy_debt", false, -30, emptySet())
    @Test fun roomPiggyUnknown() = room("points_room_piggy_unknown", false, null, emptySet())
    @Test fun roomAllLight() = room("points_room_all_light", false, 120, allItems)
    @Test fun roomAllDark() = room("points_room_all_dark", true, 1250, allItems)
    @Test fun roomSomeLight() = room("points_room_some_light", false, 45, setOf("lights", "ball", "monstera"))
}
