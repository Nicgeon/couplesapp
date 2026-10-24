package de.nicgeon.couplesapp.games

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class GameHintTest {
    @Before fun strings() = TestStrings.install()

    private fun event(action: String?, kind: String? = "connect4", type: PushEventType = PushEventType.GAME, name: String? = null) =
        PushEvent(type = type, voucherId = null, groupId = null, action = action, kind = kind, name = name)

    @Test fun `Einladung und Zug in der offenen App bekommen einen Hinweis mit dem Satz der Mitteilung`() {
        val invite = gameHintFor(event("invite", name = "Ben"), "Schatz")!!
        assertEquals(GameKind.CONNECT4, invite.kind)
        assertEquals(t(R.string.push_game_invite, "Ben", t(R.string.games_connect4)), invite.text)
        assertEquals(t(R.string.push_game_turn, "Ben", t(R.string.games_connect4)), gameHintFor(event("turn", name = "Ben"), null)!!.text)
    }

    @Test fun `Ende und Ablehnung bleiben in der Uebersicht, andere Meldungen und unbekannte Spiele gar nicht`() {
        assertNull(gameHintFor(event("finished"), "Ben"))
        assertNull(gameHintFor(event("declined"), "Ben"))
        assertNull(gameHintFor(event(null), "Ben"))
        assertNull(gameHintFor(event("invite", type = PushEventType.PARTNER_MOOD), "Ben"))
        assertNull(gameHintFor(event("invite", kind = null), "Ben"))
        assertNull(gameHintFor(event("invite", kind = "unbekannt"), "Ben"))
    }

    @Test fun `Ohne Namen in der Nutzlast nimmt der Hinweis den lokalen, ein mitgeschickter Name geht vor`() {
        assertEquals(t(R.string.push_game_invite, "Ben", t(R.string.games_memory)), gameHintFor(event("invite", "memory"), "Ben")!!.text)
        assertEquals(t(R.string.push_game_invite, "Schatz", t(R.string.games_memory)), gameHintFor(event("invite", "memory", name = "Schatz"), "Ben")!!.text)
        // Weder noch: der allgemeine Absender, der Hinweis bleibt trotzdem lesbar
        assertNotNull(gameHintFor(event("invite", "memory"), null))
        assertEquals(t(R.string.push_game_invite, t(R.string.push_partner_fallback), t(R.string.games_memory)), gameHintFor(event("invite", "memory"), "  ")?.text)
    }
}
