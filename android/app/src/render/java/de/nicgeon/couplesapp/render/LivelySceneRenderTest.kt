package de.nicgeon.couplesapp.render

import de.nicgeon.couplesapp.home.BoardGame
import de.nicgeon.couplesapp.home.HomeScene
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.SceneBoard
import de.nicgeon.couplesapp.home.ScenePack
import de.nicgeon.couplesapp.home.SceneThanks
import de.nicgeon.couplesapp.home.TimeOfDay
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Lebendige Möbel in den Räumen: Küche voll und leer, Wohnzimmer mit gepacktem Rucksack und brennender Kerze; hell, dunkel, Abend. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class LivelySceneRenderTest : RenderTestBase() {
    private val full = HomeScene(
        board = SceneBoard(listOf("travel", "home", "exp", "family"), planned = 1, lived = 2, goal = true, cheered = true, yearTalk = true),
        pack = ScenePack(accepted = true, days = 4, patches = listOf("outdoor", "cook", "culture")),
        thanks = SceneThanks(notes = 23, unread = 1),
        ideas = 7
    )

    private fun kitchen(name: String, dark: Boolean, scene: HomeScene?, games: BoardGame, gifts: Int, confirm: Boolean, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY) =
        render(name, dark, 390, 768) {
            KitchenScene(
                state = sampleState(dark, time).copy(scene = scene, gameBoard = games, giftsOpen = gifts, giftConfirm = confirm, thanksUnread = scene?.thanks?.unread ?: 0),
                onFridge = {}, onJar = {}, onTable = {}, onDoor = {}
            )
        }

    private fun living(name: String, dark: Boolean, scene: HomeScene?, waiting: Int, lit: Boolean, left: Float, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY) =
        render(name, dark, 390, 768) {
            LivingRoomScene(
                state = sampleState(dark, time).copy(scene = scene, adventureWaiting = waiting, offlineLit = lit, offlineLeft = left, offlineMinutesLeft = if (lit) 40 else null),
                onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}, onDoor = {}
            )
        }

    @Test fun kitchenFullLight() = kitchen("lively_kitchen_full_light", false, full, BoardGame.MY_TURN, 2, true)
    @Test fun kitchenFullDark() = kitchen("lively_kitchen_full_dark", true, full, BoardGame.THEIR_TURN, 3, false)
    @Test fun kitchenEmptyLight() = kitchen("lively_kitchen_empty_light", false, HomeScene(), BoardGame.IDLE, 0, false)
    @Test fun kitchenInviteEvening() = kitchen("lively_kitchen_invite_evening", false, HomeScene(board = SceneBoard(listOf("travel")), thanks = SceneThanks(4), ideas = 2), BoardGame.INVITE, 1, false, TimeOfDay.EVENING)
    @Test fun kitchenNotLoadedDark() = kitchen("lively_kitchen_unloaded_dark", true, null, BoardGame.IDLE, 0, false)

    @Test fun livingPackedLight() = living("lively_living_packed_light", false, full, 0, lit = true, left = 0.6f)
    @Test fun livingWaitingDark() = living("lively_living_waiting_dark", true, HomeScene(pack = ScenePack(waiting = true, patches = listOf("thrill"))), 1, lit = true, left = 0.2f)
    @Test fun livingSlackLight() = living("lively_living_slack_light", false, HomeScene(), 0, lit = false, left = 1f)
}
