package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.home.HeadDeco
import de.nicgeon.couplesapp.home.HomeNavBar
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.LocalHeadDeco
import de.nicgeon.couplesapp.home.NavSlot
import de.nicgeon.couplesapp.home.RaisedTouchFab
import de.nicgeon.couplesapp.home.RoomHeader
import de.nicgeon.couplesapp.home.RoomState
import de.nicgeon.couplesapp.home.RoomSwitcher
import de.nicgeon.couplesapp.home.Season
import de.nicgeon.couplesapp.home.SeasonDeco
import de.nicgeon.couplesapp.home.TodayCard
import de.nicgeon.couplesapp.home.TodayInput
import de.nicgeon.couplesapp.home.hasOpenIn
import de.nicgeon.couplesapp.home.todayEntries
import de.nicgeon.couplesapp.pet.LocalShopLook
import de.nicgeon.couplesapp.pet.PetCorner
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.touch.LocalTouchController
import de.nicgeon.couplesapp.touch.TouchController
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dekoration zum Valentinstag (Roadmap Punkt 37) auf dem ganzen Startbildschirm: am Tag selbst und davor, beide Räume, hell und dunkel, mit Gekauftem und auf kleinem Telefon. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ValentineRenderTest : RenderTestBase() {
    @Composable
    private fun Home(state: RoomState, room: Int, w: Dp, h: Dp) {
        val entries = todayEntries(TodayInput(partnerName = "Ben", dailyOpen = true))
        // wie in der App: die Höhe von Kopf, Karte und Raumwechsler sagt der Szene, wo die freie Wand beginnt
        var topCoverPx by remember { mutableStateOf(0) }
        val inset = 76.dp
        Box(Modifier.size(w, h)) {
        Column(Modifier.size(w, h)) {
            Box(Modifier.weight(1f)) {
                if (room == 0) LivingRoomScene(state = state, onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}, topInset = inset, topCoverPx = topCoverPx.toFloat())
                else KitchenScene(state = state, onFridge = {}, onJar = {}, onTable = {}, onDoor = {}, topInset = inset)
                Column(Modifier.align(Alignment.TopCenter).onSizeChanged { if (it.height != topCoverPx) topCoverPx = it.height }, horizontalAlignment = Alignment.CenterHorizontally) {
                    RoomHeader(name = "Anna", myInitial = 'A', partnerInitial = 'B', daysTogether = 968, onOpenAccount = {}, showDate = false)
                    TodayCard(entries, onOpen = {}, onMore = {}, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
                    RoomSwitcher(page = room, onSelect = {}, openRooms = setOf(0, 1).filter { entries.hasOpenIn(it) }.toSet())
                }
            }
            CompositionLocalProvider(LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")) {
                HomeNavBar(selected = NavSlot.HOME, onSelect = {})
            }
        }
        CompositionLocalProvider(LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")) { RaisedTouchFab() }
        }
    }

    private fun shot(name: String, dark: Boolean, room: Int, full: Boolean = true, w: Int = 390, h: Int = 844, change: (RoomState) -> RoomState = { it }) =
        render("valentine_$name", dark, w, h, frames = 12) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Home(change(sampleState(dark).copy(season = SeasonDeco(Season.VALENTINE, full))), room, w.dp, h.dp)
            }
        }

    @Test fun livingLight() = shot("living_light", false, 0)
    @Test fun livingDark() = shot("living_dark", true, 0)
    @Test fun kitchenLight() = shot("kitchen_light", false, 1)
    @Test fun kitchenDark() = shot("kitchen_dark", true, 1)
    @Test fun livingBefore() = shot("before_living", false, 0, full = false)
    @Test fun kitchenBefore() = shot("before_kitchen", true, 1, full = false)
    @Test fun small() = shot("small", false, 0, w = 360, h = 640)
    @Test fun smallKitchen() = shot("small_kitchen", true, 1, w = 360, h = 640)
    /** Die Lichterkette rutscht auf kleinen Telefonen unter den Raumwechsler, dorthin, wo auch die Girlande hängt */
    @Test fun smallLights() = shot("small_lights", true, 0, w = 360, h = 640) { it.copy(items = setOf("lights", "frames")) }

    /** Gekauftes bleibt: Lichterkette, Fensterblick, Krone (dann ohne Haarreif); in der Küche drei Päckchen neben der Vase */
    @Test fun livingShop() = shot("living_shop", true, 0) { it.copy(items = setOf("lights", "frames", "candles", "monstera", "cactus", "ball", "cushion"), look = ShopLook(mapOf("window" to "winter", "outfit" to "crown"))) }
    @Test fun kitchenGifts() = shot("kitchen_gifts", false, 1) { it.copy(giftsOpen = 3) }

    private fun corner(name: String, species: String, pose: PetPose, outfit: String = "none") = render("valentine_corner_$name", false, 390, 300) {
        CompositionLocalProvider(LocalHeadDeco provides HeadDeco.HEART_BAND, LocalShopLook provides ShopLook(mapOf("outfit" to outfit))) { PetCorner(species = species, description = "Mimi", pose = pose, modifier = Modifier.padding(16.dp)) }
    }
    @Test fun cornerCat() = corner("cat", "cat", PetPose.IDLE)
    @Test fun cornerCatEating() = corner("cat_eating", "cat", PetPose.EATING)
    @Test fun cornerDogSleepy() = corner("dog_sleepy", "dog", PetPose.SLEEPY)
    @Test fun cornerDogGlasses() = corner("dog_glasses", "dog", PetPose.HAPPY, "glasses")
    @Test fun cornerCrown() = corner("cat_crown", "cat", PetPose.IDLE, "crown")
}
