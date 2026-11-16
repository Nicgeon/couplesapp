package de.nicgeon.couplesapp.render

import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.points.ShopGift
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.points.ShopSlots
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Der Look aus dem Shop in den Räumen: jede Wandfarbe, jeder Boden, Teppich, Fensterblick (Tag, Abend, Nacht), Lampenschirm, Rahmen, Sessel, Fellfarbe und Outfit
 * sowie die Pakete auf dem Teppich. Die Bilder landen in `app/build/render/look_*.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class ShopLookRenderTest : RenderTestBase() {

    private fun living(name: String, dark: Boolean, look: ShopLook, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY, pose: PetPose = PetPose.IDLE, gifts: List<ShopGift> = emptyList(), species: String = "cat") =
        render(name, dark, 390, 768) {
            LivingRoomScene(
                state = sampleState(dark, time, species = species, pose = pose).copy(look = look, gifts = gifts),
                onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}
            )
        }

    private fun kitchen(name: String, dark: Boolean, look: ShopLook) = render(name, dark, 390, 768) {
        KitchenScene(state = sampleState(dark).copy(look = look), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})
    }

    private fun look(vararg picks: Pair<String, String>) = ShopLook(mapOf(*picks))

    // Alle Wände (hell)
    @Test fun wallSage() = living("look_wall_sage", false, look(ShopSlots.WALL to "sage"))
    @Test fun wallBlush() = living("look_wall_blush", false, look(ShopSlots.WALL to "blush"))
    @Test fun wallClay() = living("look_wall_clay", false, look(ShopSlots.WALL to "clay"))
    @Test fun wallStripes() = living("look_wall_stripes", false, look(ShopSlots.WALL to "stripes"))
    @Test fun wallDots() = living("look_wall_dots", false, look(ShopSlots.WALL to "dots"))
    @Test fun wallStripesDark() = living("look_wall_stripes_dark", true, look(ShopSlots.WALL to "stripes"))
    @Test fun wallDotsDark() = living("look_wall_dots_dark", true, look(ShopSlots.WALL to "dots"))
    @Test fun wallSkyDark() = living("look_wall_sky_dark", true, look(ShopSlots.WALL to "sky"))
    @Test fun kitchenStripes() = kitchen("look_kitchen_stripes", false, look(ShopSlots.WALL to "stripes", ShopSlots.FLOOR to "checker"))
    @Test fun kitchenDotsDark() = kitchen("look_kitchen_dots_dark", true, look(ShopSlots.WALL to "dots", ShopSlots.FLOOR to "oak"))

    // Böden und Teppiche
    @Test fun floorHerring() = living("look_floor_herring", false, look(ShopSlots.FLOOR to "herring", ShopSlots.RUG to "round"))
    @Test fun floorChecker() = living("look_floor_checker", false, look(ShopSlots.FLOOR to "checker", ShopSlots.RUG to "striped"))
    @Test fun floorTerra() = living("look_floor_terra", false, look(ShopSlots.FLOOR to "terra", ShopSlots.RUG to "heart"))
    @Test fun floorSlateDark() = living("look_floor_slate_dark", true, look(ShopSlots.FLOOR to "slate", ShopSlots.RUG to "rosy"))
    @Test fun floorCheckerDark() = living("look_floor_checker_dark", true, look(ShopSlots.FLOOR to "checker", ShopSlots.RUG to "heart"))

    // Fensterblick: jede Szenerie am Tag und in der Nacht, einige am Abend
    @Test fun windowMeadowDay() = living("look_win_meadow_day", false, look(ShopSlots.WINDOW to "meadow"))
    @Test fun windowAutumnDay() = living("look_win_autumn_day", false, look(ShopSlots.WINDOW to "autumn"))
    @Test fun windowWinterDay() = living("look_win_winter_day", false, look(ShopSlots.WINDOW to "winter"))
    @Test fun windowBlossomDay() = living("look_win_blossom_day", false, look(ShopSlots.WINDOW to "blossom"))
    @Test fun windowSeaDay() = living("look_win_sea_day", false, look(ShopSlots.WINDOW to "sea"))
    @Test fun windowCityDay() = living("look_win_city_day", false, look(ShopSlots.WINDOW to "city"))
    @Test fun windowMeadowNight() = living("look_win_meadow_night", true, look(ShopSlots.WINDOW to "meadow"))
    @Test fun windowAutumnNight() = living("look_win_autumn_night", true, look(ShopSlots.WINDOW to "autumn"))
    @Test fun windowWinterNight() = living("look_win_winter_night", true, look(ShopSlots.WINDOW to "winter"))
    @Test fun windowBlossomNight() = living("look_win_blossom_night", true, look(ShopSlots.WINDOW to "blossom"))
    @Test fun windowSeaNight() = living("look_win_sea_night", true, look(ShopSlots.WINDOW to "sea"))
    @Test fun windowCityNight() = living("look_win_city_night", true, look(ShopSlots.WINDOW to "city"))
    @Test fun windowSeaEvening() = living("look_win_sea_evening", false, look(ShopSlots.WINDOW to "sea"), TimeOfDay.EVENING)
    @Test fun windowCityEvening() = living("look_win_city_evening", false, look(ShopSlots.WINDOW to "city"), TimeOfDay.EVENING)

    // Lampenschirme und Rahmen
    @Test fun lampGlobeFrameGold() = living("look_lamp_globe_gold", false, look(ShopSlots.LAMP to "globe", ShopSlots.FRAME to "gold"))
    @Test fun lampLanternFrameBlack() = living("look_lamp_lantern_black", false, look(ShopSlots.LAMP to "lantern", ShopSlots.FRAME to "black"))
    @Test fun lampConeFrameWhite() = living("look_lamp_cone_white", false, look(ShopSlots.LAMP to "cone", ShopSlots.FRAME to "white"))
    @Test fun lampBellFramePolaroid() = living("look_lamp_bell_polaroid", false, look(ShopSlots.LAMP to "bell", ShopSlots.FRAME to "polaroid"))
    @Test fun lampBasketDark() = living("look_lamp_basket_dark", true, look(ShopSlots.LAMP to "basket", ShopSlots.FRAME to "polaroid"))

    // Sessel mit dem Haustier
    @Test fun chairWing() = living("look_chair_wing", false, look(ShopSlots.CHAIR to "wing"))
    @Test fun chairBeanbag() = living("look_chair_beanbag", false, look(ShopSlots.CHAIR to "beanbag"), pose = PetPose.HAPPY)
    @Test fun chairWicker() = living("look_chair_wicker", false, look(ShopSlots.CHAIR to "wicker"))
    @Test fun chairRocker() = living("look_chair_rocker", false, look(ShopSlots.CHAIR to "rocker"), pose = PetPose.SLEEPY)
    @Test fun chairBoucle() = living("look_chair_boucle", false, look(ShopSlots.CHAIR to "boucle"), species = "dog")
    @Test fun chairWingDark() = living("look_chair_wing_dark", true, look(ShopSlots.CHAIR to "wing", ShopSlots.COAT to "silver"))
    @Test fun chairBeanbagDark() = living("look_chair_beanbag_dark", true, look(ShopSlots.CHAIR to "beanbag"))

    // Fellfarben und Outfits
    @Test fun coatCinnamonScarf() = living("look_coat_cinnamon_scarf", false, look(ShopSlots.COAT to "cinnamon", ShopSlots.OUTFIT to "scarf"))
    @Test fun coatNightCrown() = living("look_coat_night_crown", false, look(ShopSlots.COAT to "night", ShopSlots.OUTFIT to "crown"))
    @Test fun coatNightCrownDark() = living("look_coat_night_crown_dark", true, look(ShopSlots.COAT to "night", ShopSlots.OUTFIT to "crown"))
    @Test fun coatRoseBowDog() = living("look_coat_rose_bow_dog", false, look(ShopSlots.COAT to "rose", ShopSlots.OUTFIT to "bow"), species = "dog")
    @Test fun coatMintShades() = living("look_coat_mint_shades", false, look(ShopSlots.COAT to "mint", ShopSlots.OUTFIT to "shades"), pose = PetPose.HAPPY)
    @Test fun coatLavenderBeanie() = living("look_coat_lavender_beanie", false, look(ShopSlots.COAT to "lavender", ShopSlots.OUTFIT to "beanie"), pose = PetPose.SLEEPY)
    @Test fun coatSilverCollarDog() = living("look_coat_silver_collar_dog", true, look(ShopSlots.COAT to "silver", ShopSlots.OUTFIT to "collar"), species = "dog")
    @Test fun coatCreamWreath() = living("look_coat_cream_wreath", false, look(ShopSlots.COAT to "cream", ShopSlots.OUTFIT to "wreath"), pose = PetPose.EATING)

    // Pakete auf dem Teppich
    private val gifts = listOf(
        ShopGift("a", "wall:sage", fromMe = false, message = "Damit der Winter gemütlich wird."),
        ShopGift("b", "chair:wing", fromMe = true),
        ShopGift("c", "coat:night", fromMe = false)
    )
    @Test fun giftsLight() = living("look_gifts_light", false, ShopLook.Default, gifts = gifts)
    @Test fun giftsDark() = living("look_gifts_dark", true, look(ShopSlots.FLOOR to "oak", ShopSlots.RUG to "round"), gifts = gifts.take(1))

    /** Ein vollständig eingerichtetes Zimmer. */
    @Test fun fullHomeLight() = living(
        "look_full_light", false,
        look(
            ShopSlots.WALL to "blush", ShopSlots.FLOOR to "herring", ShopSlots.RUG to "heart", ShopSlots.WINDOW to "blossom", ShopSlots.LAMP to "globe",
            ShopSlots.FRAME to "gold", ShopSlots.CHAIR to "wing", ShopSlots.COAT to "cinnamon", ShopSlots.OUTFIT to "bow"
        ),
        gifts = gifts.take(2)
    )
    @Test fun fullHomeDark() = living(
        "look_full_dark", true,
        look(
            ShopSlots.WALL to "sage", ShopSlots.FLOOR to "checker", ShopSlots.RUG to "striped", ShopSlots.WINDOW to "city", ShopSlots.LAMP to "lantern",
            ShopSlots.FRAME to "black", ShopSlots.CHAIR to "boucle", ShopSlots.COAT to "lavender", ShopSlots.OUTFIT to "beanie"
        )
    )
}
