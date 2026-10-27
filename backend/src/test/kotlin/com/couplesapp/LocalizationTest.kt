package com.couplesapp

import com.couplesapp.i18n.Localization
import com.couplesapp.i18n.Texts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalizationTest {
    @Test
    fun `ohne Header bleibt es deutsch`() {
        assertEquals("de", Localization.parse(null))
        assertEquals("de", Localization.parse(""))
    }

    @Test
    fun `Header wird nach Gewichtung ausgewertet`() {
        assertEquals("en", Localization.parse("en-US,en;q=0.9"))
        assertEquals("de", Localization.parse("de-DE, en;q=0.5"))
        assertEquals("en", Localization.parse("fr;q=0.9, en;q=0.5"))
        assertEquals("en", Localization.parse("fr"))
    }

    @Test
    fun `Fehlertexte werden uebersetzt, unbekannte bleiben`() {
        assertEquals("Paket nicht gefunden", Texts.translate("Paket nicht gefunden", "de"))
        assertEquals("Pack not found", Texts.translate("Paket nicht gefunden", "en"))
        assertEquals("Invalid mood. Allowed: A, B", Texts.translate("Ungültige Stimmung. Erlaubt: A, B", "en"))
        assertEquals("Etwas Neues", Texts.translate("Etwas Neues", "en"))
    }

    @Test
    fun `Die Fehlersuche der Fotoquelle wird uebersetzt, auch mit verschachteltem Grund`() {
        assertEquals("Immich answered with 502", Texts.translate("Immich antwortet mit 502", "en"))
        assertEquals("Immich antwortet mit 502", Texts.translate("Immich antwortet mit 502", "de"))
        assertEquals(
            "The album contains 12 entries, but Immich returns no images. Check the permissions asset.read and album.read.",
            Texts.translate("Das Album enthält 12 Einträge, aber Immich liefert keine Bilder. Prüft die Berechtigungen asset.read und album.read.", "en")
        )
        assertEquals(
            "The images are listed, but the preview can't be fetched (Immich is not reachable). Check the permission asset.view.",
            Texts.translate("Die Bilder sind aufgelistet, aber die Vorschau lässt sich nicht abrufen (Immich ist nicht erreichbar). Prüft die Berechtigung asset.view.", "en")
        )
        assertEquals("No photo was sent", Texts.translate("Kein Foto übermittelt", "en"))
    }

    @Test
    fun `die FCM-Meldung bleibt fuer die App erkennbar`() {
        assertTrue(Texts.translate("FCM ist auf diesem Server nicht eingerichtet.", "en").contains("FCM is not set up on this server."))
    }
}
