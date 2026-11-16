package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.points.CAT_ACC
import de.nicgeon.couplesapp.points.ItemBuyContent
import de.nicgeon.couplesapp.points.PointRules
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

/** Der Zimmer-Reiter des Shops mit seinen Rubriken, Vorschau und Kacheln sowie das Kauf-Blatt mit der Überraschung. Bilder: `app/build/render/shop_room_*.png`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class ShopRoomRenderTest : RenderTestBase() {
    private val rules = PointRules()

    /** Im Beispiel: Salbei und Puder gehören euch (Salbei ist aktiv, Puder hat Ben gekauft), vom Rest einiges. */
    private val owned = setOf("wall:sage", "wall:blush", "chair:wing", "coat:night", "window:sea", "floor:oak", "rug:round", "lamp:globe", "frame:gold", "outfit:scarf", "outfit:crown")
    private val items = listOf("monstera" to 60, "lights" to 40, "candles" to 25, "frames" to 35, "cushion" to 30, "ball" to 15, "cactus" to 20).map { (k, p) -> ShopItem(k, p, owned = k == "ball", boughtByMe = true) } +
        ShopSlots.ALL.flatMap { slot -> slot.ids.map { id -> ShopSlots.itemKey(slot.key, id) } }.map { key -> ShopItem(key, if (key.startsWith("wall:str") || key.startsWith("wall:dots")) 60 else if (key.startsWith("chair")) 90 else 40, owned = key in owned, boughtByMe = key != "wall:blush") }
    private val look = mapOf("wall" to "sage", "chair" to "wing", "coat" to "night", "outfit" to "scarf")
    private fun shop(balance: Int = 120) = ShopOverview(balance, emptyList(), emptyList(), emptyList(), items, rules, look)
    private val actions = ShopActions({}, {}, {}, {}, {}, { _, _ -> })

    private fun page(name: String, dark: Boolean, cat: String, lang: String = "de", species: String = "cat", balance: Int = 120, height: Int = 1500) =
        render(name, dark, 390, height, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { ShopPage(shop(balance), "Ben", 1, false, "", actions, petSpecies = species, roomCat = cat) }
        }

    @Test fun accLight() = page("shop_room_acc_light", false, CAT_ACC, height = 1100)
    @Test fun wallLight() = page("shop_room_wall_light", false, ShopSlots.WALL)
    @Test fun wallDark() = page("shop_room_wall_dark", true, ShopSlots.WALL)
    @Test fun wallEnglish() = page("shop_room_wall_en", false, ShopSlots.WALL, lang = "en")
    @Test fun floorLight() = page("shop_room_floor_light", false, ShopSlots.FLOOR, height = 1000)
    @Test fun rugDark() = page("shop_room_rug_dark", true, ShopSlots.RUG, height = 1000)
    @Test fun windowLight() = page("shop_room_window_light", false, ShopSlots.WINDOW, height = 1000)
    @Test fun lampLight() = page("shop_room_lamp_light", false, ShopSlots.LAMP, height = 1000)
    @Test fun frameDark() = page("shop_room_frame_dark", true, ShopSlots.FRAME, height = 1000)
    @Test fun chairLight() = page("shop_room_chair_light", false, ShopSlots.CHAIR, height = 1000)
    @Test fun coatLight() = page("shop_room_coat_light", false, ShopSlots.COAT, height = 1000)
    @Test fun coatDogDark() = page("shop_room_coat_dog_dark", true, ShopSlots.COAT, species = "dog", height = 1000)
    @Test fun outfitLight() = page("shop_room_outfit_light", false, ShopSlots.OUTFIT, height = 1000)
    @Test fun poorLight() = page("shop_room_wall_poor", false, ShopSlots.WALL, balance = 10)

    private fun buy(name: String, dark: Boolean, key: String, price: Int, gift: Boolean = false, message: String = "", balance: Int = 120, giftsOpen: Int = 0, lang: String = "de", height: Int = 900) =
        render(name, dark, 390, height, frames = 4, lang = lang) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                ItemBuyContent(ShopItem(key, price), balance, "Ben", ShopLook(look), "cat", 60, giftsOpen, false, "", gift, {}, message, {}, {}, {})
            }
        }

    @Test fun buyWallLight() = buy("shop_buy_wall_light", false, "wall:clay", 40)
    @Test fun buyWallDark() = buy("shop_buy_wall_dark", true, "wall:dots", 60)
    @Test fun buyChairGiftLight() = buy("shop_buy_chair_gift_light", false, "chair:rocker", 110, gift = true, message = "Damit der Winter gemütlich wird.", height = 1000)
    @Test fun buyCoatDark() = buy("shop_buy_coat_dark", true, "coat:mint", 90, height = 800)
    @Test fun buyFloorLight() = buy("shop_buy_floor_light", false, "floor:herring", 60)
    @Test fun buyAccessoryLight() = buy("shop_buy_acc_light", false, "monstera", 60, height = 700)
    @Test fun buyFullLight() = buy("shop_buy_full_light", false, "wall:mint", 40, gift = true, giftsOpen = 3)
    @Test fun buyPoorEnglish() = buy("shop_buy_poor_en", false, "chair:boucle", 120, balance = 40, lang = "en")
}
