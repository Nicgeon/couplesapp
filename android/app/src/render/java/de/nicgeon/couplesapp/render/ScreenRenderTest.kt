package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.RoomHeader
import de.nicgeon.couplesapp.home.RoomSwitcher
import de.nicgeon.couplesapp.touch.LocalTouchController
import de.nicgeon.couplesapp.touch.TouchController
import de.nicgeon.couplesapp.touch.TouchFab
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Ganzer Startbildschirm: Kopf, Raum-Leiste, Szene und Navigationsleiste mit Berührungs-Knopf (Fenster 390 × 844 dp).
 * Fängt Layoutfehler zwischen den Teilen ab, die die Szenen allein nicht zeigen (z. B. Höhe der Navigationsleiste).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ScreenRenderTest : RenderTestBase() {

    private fun screen(name: String, dark: Boolean, room: Int) = render(name, dark, 390, 844, frames = 12) {
        Column(Modifier.size(390.dp, 844.dp)) {
            Box(Modifier.weight(1f)) {
                if (room == 0) LivingRoomScene(state = sampleState(dark), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
                else KitchenScene(state = sampleState(dark), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})
                Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                    RoomHeader(name = "Anna", myInitial = 'A', partnerInitial = 'B', daysTogether = 968, onOpenAccount = {})
                    RoomSwitcher(page = room, onSelect = {})
                }
            }
            NavigationBar {
                NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Outlined.Home, null) }, label = { Text("Start") })
                Box(Modifier.weight(1f).height(64.dp), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")) { TouchFab() }
                }
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Outlined.Person, null) }, label = { Text("Konto") })
            }
        }
    }

    @Test fun screenLivingLight() = screen("screen_living_light", false, 0)
    @Test fun screenLivingDark() = screen("screen_living_dark", true, 0)
    @Test fun screenKitchenLight() = screen("screen_kitchen_light", false, 1)
    @Test fun screenKitchenDark() = screen("screen_kitchen_dark", true, 1)
}
