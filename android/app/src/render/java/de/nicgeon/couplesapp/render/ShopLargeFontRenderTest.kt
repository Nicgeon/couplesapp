package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.points.CAT_ACC
import de.nicgeon.couplesapp.points.ItemBuyContent
import de.nicgeon.couplesapp.points.PointRules
import de.nicgeon.couplesapp.points.PointsMainPage
import de.nicgeon.couplesapp.points.PointsActions
import de.nicgeon.couplesapp.points.PointsOverview
import de.nicgeon.couplesapp.points.ShopActions
import de.nicgeon.couplesapp.points.ShopItem
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.points.ShopOverview
import de.nicgeon.couplesapp.points.ShopPage
import de.nicgeon.couplesapp.points.ShopSlots
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Der Shop bei großer Systemschrift (1,3-fach) auf einem schmalen Telefon: nichts darf abgeschnitten sein. Bilder: `shop_big_*.png`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1500dp-xhdpi", fontScale = 1.3f)
class ShopLargeFontRenderTest : RenderTestBase() {
    private val owned = setOf("wall:sage", "chair:wing")
    private val items = listOf("monstera" to 60, "lights" to 40, "candles" to 25, "frames" to 35, "cushion" to 30, "ball" to 15, "cactus" to 20).map { (k, p) -> ShopItem(k, p, owned = k == "ball", boughtByMe = true) } +
        ShopSlots.ALL.flatMap { slot -> slot.ids.map { id -> ShopSlots.itemKey(slot.key, id) } }.map { key -> ShopItem(key, if (key.startsWith("chair")) 110 else 40, owned = key in owned, boughtByMe = true) }
    private fun shop(balance: Int) = ShopOverview(balance, emptyList(), emptyList(), emptyList(), items, PointRules(), mapOf("chair" to "wing"))
    private val actions = ShopActions({}, {}, {}, {}, {}, { _, _ -> })

    private fun page(name: String, cat: String, balance: Int = 18, lang: String = "de", height: Int = 1500) = render(name, true, 360, height, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { ShopPage(shop(balance), "Claudi", 1, false, "", actions, petSpecies = "dog", roomCat = cat) }
    }

    @Test fun wallPoor() = page("shop_big_wall_poor", ShopSlots.WALL)
    @Test fun wallRich() = page("shop_big_wall_rich", ShopSlots.WALL, balance = 200)
    @Test fun wallOwnedEnglish() = page("shop_big_chair_en", ShopSlots.CHAIR, balance = 200, lang = "en")
    @Test fun acc() = page("shop_big_acc", CAT_ACC, balance = 200, height = 1300)
    @Test fun outfit() = page("shop_big_outfit", ShopSlots.OUTFIT, balance = 200)
    @Test fun offers() = render("shop_big_offers", true, 360, 1000, frames = 4) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { ShopPage(shop(200), "Claudi", 0, false, "", actions) }
    }
    @Test fun buySheet() = render("shop_big_buy", true, 360, 1200, frames = 4) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            ItemBuyContent(ShopItem("chair:rocker", 110), 120, "Claudi", ShopLook(), "dog", 60, 0, false, "", true, {}, "Für kalte Abende", {}, {}, {})
        }
    }
    @Test fun main() = render("shop_big_main", true, 360, 1500, frames = 4) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            PointsMainPage(PointsOverview(18, 85, rules = PointRules(), items = listOf("ball")), "Claudi", PointsActions({}, {}, {}, {}, {}, {}, {}, {}))
        }
    }
}
