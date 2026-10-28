package de.nicgeon.couplesapp.games

import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.pairing.toEntity
import de.nicgeon.couplesapp.pairing.toResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GameLanguageTest {
    @Before fun strings() = TestStrings.install()

    @Test fun `Beim Einladen gilt die Vorgabe des Paars, sonst die App-Sprache`() {
        assertEquals(GameLang.DE, defaultGameLang("de", "en"))
        assertEquals(GameLang.EN, defaultGameLang("en", "de"))
        assertEquals(GameLang.DE, defaultGameLang(null, "de"))
        assertEquals(GameLang.EN, defaultGameLang(null, "en"))
        // eine unbekannte Vorgabe (neuere Version des Servers) fällt auf die App-Sprache zurück, und diese notfalls auf Englisch
        assertEquals(GameLang.DE, defaultGameLang("fr", "de"))
        assertEquals(GameLang.EN, defaultGameLang("fr", "fr"))
    }

    @Test fun `Nur das Woerter-Duell fragt beim Einladen nach der Sprache`() {
        assertEquals(listOf(GameKind.WORDLE), GameKind.entries.filter { it.choosesLanguage })
    }

    @Test fun `Die Optionen der Einladung tragen die Sprache nur, wenn eine gewaehlt ist`() {
        assertTrue(gameOptions(null).isEmpty())
        assertEquals("en", gameOptions("en")["lang"]!!.toString().trim('"'))
        val body = Json.encodeToString(CreateGameBody.serializer(), CreateGameBody("wordle", gameOptions("de")))
        assertEquals("""{"kind":"wordle","options":{"lang":"de"}}""", body)
        // ohne Sprache bleibt das Feld weg (ältere Server kennen es nicht, neue nehmen die Vorgabe des Paars)
        assertEquals("""{"kind":"memory"}""", Json.encodeToString(CreateGameBody.serializer(), CreateGameBody("memory")))
    }

    @Test fun `Die Sprache einer Partie kommt aus der Antwort des Servers und fehlt bei anderen Spielen`() {
        val json = Json { ignoreUnknownKeys = true }
        val wordle = json.decodeFromString(GameInfo.serializer(), """{"id":"1","kind":"wordle","status":"invited","seat":1,"turnMine":false,"createdAt":"","updatedAt":"","lang":"en"}""")
        assertEquals(GameLang.EN, GameLang.fromWire(wordle.lang))
        val draw = json.decodeFromString(GameInfo.serializer(), """{"id":"2","kind":"draw","status":"active","seat":0,"turnMine":true,"createdAt":"","updatedAt":""}""")
        assertNull(GameLang.fromWire(draw.lang))
        assertNull(GameLang.fromWire("fr"))
    }

    @Test fun `Die Vorgabe des Paars bleibt im Zwischenspeicher erhalten`() {
        val partner = PartnerResponse(partnerId = "p", email = "ben@example.com", displayName = "Ben", pairedAt = "2024-02-14T00:00:00Z", gameLanguage = "en")
        assertEquals("en", partner.toEntity().gameLanguage)
        assertEquals(partner, partner.toEntity().toResponse())
        assertNull(partner.copy(gameLanguage = null).toEntity().gameLanguage)
    }

    @Test fun `Die Namen der Sprachen stehen in beiden App-Sprachen da`() {
        GameLang.entries.forEach { lang ->
            assertTrue(de.nicgeon.couplesapp.core.i18n.t(lang.endonymRes).isNotBlank())
            assertTrue(de.nicgeon.couplesapp.core.i18n.t(lang.nameRes).isNotBlank())
            assertTrue(de.nicgeon.couplesapp.core.i18n.t(lang.keyboardRes).isNotBlank())
        }
        // „Wörter auf Englisch“: der Name steht im Satz, der Eigenname nur in der Wahl
        assertEquals("Wörter auf Englisch", de.nicgeon.couplesapp.core.i18n.t(de.nicgeon.couplesapp.R.string.games_lang_words_in, de.nicgeon.couplesapp.core.i18n.t(GameLang.EN.nameRes)))
        assertFalse(de.nicgeon.couplesapp.core.i18n.t(GameLang.EN.endonymRes) == de.nicgeon.couplesapp.core.i18n.t(GameLang.DE.endonymRes))
    }
}
