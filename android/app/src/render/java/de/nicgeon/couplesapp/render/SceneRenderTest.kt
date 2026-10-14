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
import de.nicgeon.couplesapp.countdown.CountdownCalendar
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

    /** Der Abreißkalender in allen Zuständen: noch n Tage, morgen, heute (mit Konfetti), dreistellig, langer Name, Jahrestag und leer (Neu). */
    private fun calendar(name: String, dark: Boolean, c: CountdownCalendar) = render(name, dark, 390, 768) {
        LivingRoomScene(state = sampleState(dark, countdown = c), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
    }

    @Test fun calendarLight17() = calendar("cal_light_17", false, CountdownCalendar.Next("Urlaub", "plane", 17, false))
    @Test fun calendarDark17() = calendar("cal_dark_17", true, CountdownCalendar.Next("Urlaub", "plane", 17, false))
    @Test fun calendarLightTomorrow() = calendar("cal_light_tomorrow", false, CountdownCalendar.Next("Konzert", "ticket", 1, false))
    @Test fun calendarDarkTomorrow() = calendar("cal_dark_tomorrow", true, CountdownCalendar.Next("Konzert", "ticket", 1, false))
    @Test fun calendarLightToday() = calendar("cal_light_today", false, CountdownCalendar.Next("Urlaub in Italien", "plane", 0, false))
    @Test fun calendarDarkToday() = calendar("cal_dark_today", true, CountdownCalendar.Next("Urlaub in Italien", "plane", 0, false))
    @Test fun calendarLightEmpty() = calendar("cal_light_empty", false, CountdownCalendar.Empty)
    @Test fun calendarDarkEmpty() = calendar("cal_dark_empty", true, CountdownCalendar.Empty)
    @Test fun calendarLightAnniversary() = calendar("cal_light_anniversary", false, CountdownCalendar.Next("Jahrestag", "ring", 59, true, 3))
    @Test fun calendarDarkAnniversary() = calendar("cal_dark_anniversary", true, CountdownCalendar.Next("Jahrestag", "ring", 59, true, 3))
    @Test fun calendarLight128() = calendar("cal_light_128", false, CountdownCalendar.Next("Geburtstag", "cake", 128, false))
    @Test fun calendarLightLongName() = calendar("cal_light_long", false, CountdownCalendar.Next("Wochenende in den Bergen", "star", 5, false))
    @Test fun calendarLightGift() = calendar("cal_light_gift", false, CountdownCalendar.Next("Geschenk", "gift", 2, false))
    @Test fun calendarLightHidden() = calendar("cal_light_hidden", false, CountdownCalendar.Hidden)
    @Test fun calendarLightEnglish() = render("cal_light_en", false, 390, 768, lang = "en") {
        LivingRoomScene(state = sampleState(false, countdown = CountdownCalendar.Next("Trip", "plane", 17, false)), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
    }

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
