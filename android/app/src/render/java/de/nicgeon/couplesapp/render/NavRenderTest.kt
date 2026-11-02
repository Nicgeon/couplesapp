package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.RoomHeader
import de.nicgeon.couplesapp.home.RoomState
import de.nicgeon.couplesapp.home.RoomSwitcher
import de.nicgeon.couplesapp.home.TodayCard
import de.nicgeon.couplesapp.home.TodayInput
import de.nicgeon.couplesapp.home.TodaySheetContent
import de.nicgeon.couplesapp.home.hasOpenIn
import de.nicgeon.couplesapp.home.todayEntries
import de.nicgeon.couplesapp.home.visibleTags
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Was auf der Startseite offen ist: Spielzug, offene Frage, hungriges Haustier, neuer Rückblick (so sieht die Karte „+3“ aus). */
private val BUSY = TodayInput(
    partnerName = "Ben", gameTurns = 1, gameKind = "tic_tac_toe", dailyOpen = true, petName = "Mimi", petStatus = "HUNGRY", reviewNew = true
)

/**
 * Die Startseite mit Namensschildern, Heute-Karte und Raumwechsler mit Namen (Fenster 390 × 844 dp, wie `ScreenRenderTest`). Prüft, dass die Schilder
 * neben ihren Möbeln stehen, die Szene unter der Karte Platz hat und nichts überlappt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class NavRenderTest : RenderTestBase() {

    @Composable
    private fun Home(dark: Boolean, room: Int, input: TodayInput, tags: Set<String>, todayOn: Boolean, w: Dp, h: Dp) {
        val entries = todayEntries(input)
        val state = sampleState(dark).copy(tags = tags)
        val inset = if (todayOn) 76.dp else 16.dp
        Column(Modifier.size(w, h)) {
            Box(Modifier.weight(1f)) {
                if (room == 0) LivingRoomScene(state = state, onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}, topInset = inset)
                else KitchenScene(state = state, onFridge = {}, onJar = {}, onTable = {}, onDoor = {}, topInset = inset)
                Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                    RoomHeader(name = "Anna", myInitial = 'A', partnerInitial = 'B', daysTogether = 968, onOpenAccount = {}, showDate = false)
                    if (todayOn) TodayCard(entries, onOpen = {}, onMore = {}, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
                    RoomSwitcher(page = room, onSelect = {}, openRooms = if (todayOn) setOf(0, 1).filter { entries.hasOpenIn(it) }.toSet() else emptySet())
                }
            }
            NavigationBar {
                NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Outlined.Home, null) }, label = { Text("Start") })
                Box(Modifier.weight(1f).height(64.dp))
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Outlined.Person, null) }, label = { Text("Konto") })
            }
        }
    }

    private fun shot(
        name: String, dark: Boolean, room: Int, input: TodayInput = BUSY, tags: Boolean = true, todayOn: Boolean = true,
        w: Int = 390, h: Int = 844, lang: String = "de"
    ) = render(name, dark, w, h, frames = 12, lang = lang) {
        Home(dark, room, input, visibleTags(tags, emptySet()), todayOn, w.dp, h.dp)
    }

    @Test fun navLivingLight() = shot("nav_living_light", false, 0)
    @Test fun navLivingDark() = shot("nav_living_dark", true, 0)
    @Test fun navKitchenLight() = shot("nav_kitchen_light", false, 1)
    @Test fun navKitchenDark() = shot("nav_kitchen_dark", true, 1)
    @Test fun navLivingEnglish() = shot("nav_living_en", false, 0, lang = "en")
    @Test fun navKitchenEnglish() = shot("nav_kitchen_en", true, 1, lang = "en")

    /** Nach dem Lernen: keine Schilder, nichts offen („Alles ruhig“), und ohne Karte die alte Höhe */
    @Test fun navCalm() = shot("nav_calm_light", false, 0, input = TodayInput(partnerName = "Ben"), tags = false)
    @Test fun navNoCard() = shot("nav_nocard_dark", true, 0, tags = true, todayOn = false)
    @Test fun navSingleEntry() = shot("nav_single_light", false, 1, input = TodayInput(partnerName = "Ben", dailyOpen = true), tags = false)

    /** Kleines Telefon: die Szene schrumpft unter der Karte, die Schilder bleiben an den Möbeln */
    @Test fun navSmallPhone() = shot("nav_small_light", false, 0, w = 360, h = 640)
    @Test fun navSmallKitchen() = shot("nav_small_kitchen_dark", true, 1, w = 360, h = 640)

    @Test fun todaySheetLight() = render("nav_sheet_light", false, 390, 560, frames = 4) {
        Surface(Modifier.fillMaxWidth()) { TodaySheetContent(todayEntries(BUSY.copy(vouchersToConfirm = 2, countdownDays = 1, countdownName = "Urlaub")), onOpen = {}) }
    }

    @Test fun todaySheetDarkEnglish() = render("nav_sheet_dark_en", true, 390, 560, frames = 4, lang = "en") {
        Surface(Modifier.fillMaxWidth()) { TodaySheetContent(todayEntries(BUSY.copy(vouchersToConfirm = 2, countdownDays = 1, countdownName = "Urlaub")), onOpen = {}) }
    }
}
