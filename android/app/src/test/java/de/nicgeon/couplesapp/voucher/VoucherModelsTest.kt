package de.nicgeon.couplesapp.voucher

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoucherModelsTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    // So liefert BonBon GET /api/groups/:id/vouchers (inkl. Namen und Gruppenfeldern, die die App nicht übernimmt).
    private val listJson = """
        {"vouchers":[
          {"id":"Ab-_12","groupId":"g1","title":"Frühstück ans Bett","description":"","emoji":"🥐","theme":"mango",
           "validUntil":"2099-01-01","status":"requested","createdAt":1700000000000,"requestedAt":1700000100000,"redeemedAt":null,
           "fromId":"u1","fromName":"Anna","toId":"u2","toName":"Ben","requestedById":"u2","requestedByName":"Ben",
           "groupName":"Wir zwei","groupEmoji":"💞","expired":false,"isGiver":true,"isRecipient":false,
           "can":{"redeem":false,"withdraw":false,"confirm":true,"decline":true,"cancel":false}},
          {"id":"Cd-_34","groupId":"g1","title":"Massage","description":null,"emoji":"💆","theme":"neonpink",
           "validUntil":null,"status":"auf-dem-mars","createdAt":1700000200000,"requestedAt":null,"redeemedAt":null,
           "fromId":null,"fromName":null,"toId":null,"toName":null,"requestedById":null,"requestedByName":null,
           "groupName":"Wir zwei","groupEmoji":"💞","expired":true,"isGiver":false,"isRecipient":true,
           "can":{"redeem":false,"withdraw":false,"confirm":false,"decline":false,"cancel":false}}
        ]}
    """.trimIndent()

    @Test
    fun `BonBon-JSON wird gelesen, Namen und unbekannte Felder werden ignoriert`() {
        val list = json.decodeFromString<BonBonVouchersResponse>(listJson).vouchers

        assertEquals(2, list.size)
        assertEquals("Frühstück ans Bett", list[0].title)
        assertEquals(1700000100000L, list[0].requestedAt)
        assertTrue(list[0].can.confirm)
        assertEquals(null, list[1].description)
    }

    @Test
    fun `Mapping auf Entity und UI-Modell bleibt verlustfrei, Unbekanntes faellt auf Defaults`() {
        val v = json.decodeFromString<BonBonVouchersResponse>(listJson).vouchers.map { it.toEntity("viewer").toVoucher() }

        assertEquals(VoucherStatus.REQUESTED, v[0].status)
        assertEquals(VoucherTheme.BUBBLEGUM, v[0].theme) // mango -> Rosa
        assertTrue(v[0].isGiver && v[0].can.confirm && v[0].can.decline && !v[0].can.cancel)
        assertEquals("", v[1].description)
        assertEquals(VoucherStatus.UNKNOWN, v[1].status)
        assertEquals(VoucherTheme.ULTRA, v[1].theme) // unbekannt -> Standard
        assertTrue(v[1].expired)
    }

    @Test
    fun `Themes der Web-App werden auf die drei App-Farben abgebildet`() {
        assertEquals(VoucherTheme.ULTRA, VoucherTheme.fromWire("ultra"))
        assertEquals(VoucherTheme.LAGOON, VoucherTheme.fromWire("lagoon"))
        assertEquals(VoucherTheme.LAGOON, VoucherTheme.fromWire("lime"))
        assertEquals(VoucherTheme.BUBBLEGUM, VoucherTheme.fromWire("bubblegum"))
        assertEquals(VoucherTheme.BUBBLEGUM, VoucherTheme.fromWire("cherry"))
        assertEquals(VoucherTheme.ULTRA, VoucherTheme.fromWire(""))
    }

    @Test
    fun `Reihenfolge - Anfrage an mich, andere Anfragen, offene, Rest, je neueste zuerst`() {
        fun v(id: String, status: VoucherStatus, createdAt: Long, confirm: Boolean = false, expired: Boolean = false) = Voucher(
            id, "t", "", "🥐", VoucherTheme.ULTRA, null, status, createdAt, null, null, expired,
            isGiver = false, isRecipient = true,
            can = VoucherCan(redeem = false, withdraw = false, confirm = confirm, decline = confirm, cancel = false)
        )

        val sorted = listOf(
            v("redeemed", VoucherStatus.REDEEMED, 5),
            v("open-old", VoucherStatus.OPEN, 1),
            v("expired-open", VoucherStatus.OPEN, 9, expired = true),
            v("requested-other", VoucherStatus.REQUESTED, 2),
            v("requested-me", VoucherStatus.REQUESTED, 3, confirm = true),
            v("open-new", VoucherStatus.OPEN, 4)
        ).sortedForDisplay().map { it.id }

        assertEquals(listOf("requested-me", "requested-other", "open-new", "open-old", "expired-open", "redeemed"), sorted)
    }

    @Test
    fun `http ist nur im Debug-Build erlaubt, https immer, alles andere nie`() {
        assertTrue(isAllowedBonBonUrl("https://gift.g3on.de"))
        assertTrue(isAllowedBonBonUrl("http://10.0.2.2:3100")) // Unit-Tests laufen gegen den Debug-Build
        assertFalse(isAllowedBonBonUrl("ftp://gift.g3on.de"))
        assertFalse(isAllowedBonBonUrl("gift.g3on.de"))
    }
}
