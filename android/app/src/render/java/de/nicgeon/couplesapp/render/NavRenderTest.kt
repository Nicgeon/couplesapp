package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import de.nicgeon.couplesapp.home.HomeNavBar
import de.nicgeon.couplesapp.home.NavHintCard
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.NavSlot
import de.nicgeon.couplesapp.home.RaisedTouchFab
import de.nicgeon.couplesapp.touch.LocalTouchController
import de.nicgeon.couplesapp.touch.TouchController
import androidx.compose.runtime.CompositionLocalProvider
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
    private fun Home(dark: Boolean, room: Int, input: TodayInput, tags: Set<String>, todayOn: Boolean, w: Dp, h: Dp, items: Set<String>, hint: Boolean = false) {
        val entries = todayEntries(input)
        val state = sampleState(dark).copy(tags = tags, items = items, offlineLit = input.offlineMinutesLeft != null)
        // wie in der App: die Höhe von Kopf, Karte und Raumwechsler sagt der Szene, wo die freie Wand beginnt
        var topCoverPx by remember { mutableStateOf(0) }
        val inset = if (todayOn) 76.dp else 16.dp
        Box(Modifier.size(w, h)) {
        Column(Modifier.size(w, h)) {
            Box(Modifier.weight(1f)) {
                if (room == 0) LivingRoomScene(state = state, onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}, topInset = inset, topCoverPx = topCoverPx.toFloat())
                else KitchenScene(state = state, onFridge = {}, onJar = {}, onTable = {}, onDoor = {}, topInset = inset)
                Column(Modifier.align(Alignment.TopCenter).onSizeChanged { if (it.height != topCoverPx) topCoverPx = it.height }, horizontalAlignment = Alignment.CenterHorizontally) {
                    RoomHeader(name = "Anna", myInitial = 'A', partnerInitial = 'B', daysTogether = 968, onOpenAccount = {}, showDate = false)
                    if (todayOn) TodayCard(entries, onOpen = {}, onMore = {}, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
                    RoomSwitcher(page = room, onSelect = {}, openRooms = if (todayOn) setOf(0, 1).filter { entries.hasOpenIn(it) }.toSet() else emptySet())
                }
                if (hint) NavHintCard(onDismiss = {}, modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 16.dp))
            }
            CompositionLocalProvider(LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")) {
                HomeNavBar(selected = NavSlot.HOME, onSelect = {})
            }
        }
        CompositionLocalProvider(LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")) { RaisedTouchFab() }
        }
    }

    private fun shot(
        name: String, dark: Boolean, room: Int, input: TodayInput = BUSY, tags: Boolean = true, todayOn: Boolean = true,
        w: Int = 390, h: Int = 844, lang: String = "de", items: Set<String> = emptySet(), hint: Boolean = false
    ) = render(name, dark, w, h, frames = 12, lang = lang) {
        Home(dark, room, input, visibleTags(tags, emptySet()), todayOn, w.dp, h.dp, items, hint)
    }

    /** Die einmalige Hinweiskarte beim ersten Öffnen: hell, dunkel, englisch, kleines Telefon */
    @Test fun navHintLight() = shot("nav_hint_light", false, 0, hint = true)
    @Test fun navHintDark() = shot("nav_hint_dark", true, 0, hint = true)
    @Test fun navHintEnglish() = shot("nav_hint_en", false, 0, lang = "en", hint = true)
    @Test fun navHintSmall() = shot("nav_hint_small", true, 0, w = 360, h = 640, hint = true)

    /** Zusammen offline: die Heute-Karte nennt die Minuten, die Kerze auf dem Regal brennt */
    @Test fun navOfflineLight() = shot("nav_offline_light", false, 0, input = TodayInput(partnerName = "Ben", offlineMinutesLeft = 42, dailyOpen = true))
    @Test fun navOfflineDark() = shot("nav_offline_dark", true, 0, input = TodayInput(partnerName = "Ben", offlineMinutesLeft = 42), w = 360, h = 640)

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

    /** Zubehör aus dem Shop: die Lichterkette hängt unter der Karte (nicht dahinter), auf hohem und auf kleinem Telefon, mit und ohne Karte */
    private val ALL_ITEMS = setOf("lights", "frames", "candles", "monstera", "cactus", "ball", "rug", "cushion")
    @Test fun navLightsLight() = shot("nav_lights_light", false, 0, tags = false, items = ALL_ITEMS)
    @Test fun navLightsDark() = shot("nav_lights_dark", true, 0, tags = false, items = ALL_ITEMS)
    @Test fun navLightsSmall() = shot("nav_lights_small", true, 0, tags = false, w = 360, h = 640, items = ALL_ITEMS)
    @Test fun navLightsNoCard() = shot("nav_lights_nocard", false, 0, tags = false, todayOn = false, items = ALL_ITEMS)
    @Test fun navLightsTall() = shot("nav_lights_tall", true, 0, tags = false, w = 390, h = 900, items = setOf("lights"))

    @Test fun todaySheetLight() = render("nav_sheet_light", false, 390, 560, frames = 4) {
        Surface(Modifier.fillMaxWidth()) { TodaySheetContent(todayEntries(BUSY.copy(vouchersToConfirm = 2, countdownDays = 1, countdownName = "Urlaub")), onOpen = {}) }
    }

    @Test fun todaySheetDarkEnglish() = render("nav_sheet_dark_en", true, 390, 560, frames = 4, lang = "en") {
        Surface(Modifier.fillMaxWidth()) { TodaySheetContent(todayEntries(BUSY.copy(vouchersToConfirm = 2, countdownDays = 1, countdownName = "Urlaub")), onOpen = {}) }
    }
}
