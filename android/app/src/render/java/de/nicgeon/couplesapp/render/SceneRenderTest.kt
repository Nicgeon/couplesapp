package de.nicgeon.couplesapp.render

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.home.DoorWalkLayer
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.TimeOfDay
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Die beiden Räume einzeln (hell, dunkel, Abend), mitten im Wischen und beim Durchgehen der Tür. Fenster: 390 × 768 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class SceneRenderTest : RenderTestBase() {

    @androidx.compose.runtime.Composable
    private fun Living(dark: Boolean, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY) =
        LivingRoomScene(state = sampleState(dark, time), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})

    @androidx.compose.runtime.Composable
    private fun Kitchen(dark: Boolean, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY) =
        KitchenScene(state = sampleState(dark, time), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})

    @Test fun livingLight() = render("living_light", false, 390, 768) { Living(false) }
    @Test fun livingDark() = render("living_dark", true, 390, 768) { Living(true) }
    @Test fun livingEvening() = render("living_evening", false, 390, 768) { Living(false, TimeOfDay.EVENING) }
    @Test fun kitchenLight() = render("kitchen_light", false, 390, 768) { Kitchen(false) }
    @Test fun kitchenDark() = render("kitchen_dark", true, 390, 768) { Kitchen(true) }
    @Test fun kitchenEvening() = render("kitchen_evening", false, 390, 768) { Kitchen(false, TimeOfDay.EVENING) }

    /**
     * Mitten im Wischen: echter HorizontalPager wie auf der Startseite, um [offsetDp] verschoben. An der Naht darf nichts
     * aus dem Nachbarraum herüberragen (Szenen müssen sich selbst beschneiden).
     */
    @OptIn(ExperimentalFoundationApi::class)
    private fun swipe(name: String, dark: Boolean, offsetDp: Int) = render(name, dark, 390, 768) {
        val state = rememberPagerState { 2 }
        val offsetPx = with(LocalDensity.current) { offsetDp.dp.toPx() }
        LaunchedEffect(Unit) { state.scrollBy(offsetPx) }
        HorizontalPager(state, Modifier.size(390.dp, 768.dp), userScrollEnabled = false) { page ->
            if (page == 0) Living(dark) else Kitchen(dark)
        }
    }

    @Test fun swipeLightMid() = swipe("swipe_light_mid", false, 250)
    @Test fun swipeDarkMid() = swipe("swipe_dark_mid", true, 250)
    @Test fun swipeDarkStart() = swipe("swipe_dark_start", true, 60)

    /** Zoom beim Durchgehen der Tür (`walk` 0 = Ruhe, 1 = ganz hineingezoomt). */
    @Test fun walkHalf() = render("walk_light_050", false, 390, 768) {
        DoorWalkLayer(walk = { 0.5f }, blockTouches = false) { Living(false) }
    }

    @Test fun walkFull() = render("walk_light_100", false, 390, 768) {
        DoorWalkLayer(walk = { 1f }, blockTouches = false) { Living(false) }
    }
}
