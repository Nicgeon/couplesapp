package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PartnerStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

/**
 * Echter Durchlauf der Kotlin-Klassen (ApiClient, BonBonApiClient, VoucherRepository) gegen ein laufendes
 * couplesapp-Backend und ein laufendes BonBon - prüft u. a. das echte HTTP-Verhalten (304 über OkHttp/Ktor,
 * JSON-Body-Pflicht, Bearer, Fehlertexte). Läuft nur mit BONBON_LIVE=1:
 *
 *  - Backend auf COUPLES_URL (Standard http://127.0.0.1:8080) mit BONBON_SSO_SECRET und
 *    BONBON_BASE_URL=http://127.0.0.1:3100
 *  - BonBon mit demselben SSO_SHARED_SECRET auf Port 3100 (Debug-Build erlaubt http)
 */
class BonBonLiveTest {
    private val enabled = System.getenv("BONBON_LIVE") == "1"
    private val couplesUrl = System.getenv("COUPLES_URL") ?: "http://127.0.0.1:8080"

    private fun repoFor(api: ApiClient, token: String) = VoucherRepository(
        assertions = { api.bonbonAssertion(token) },
        storage = FakeStorage(),
        dao = FakeDao(),
        isOnline = { true }
    )

    @Test
    fun `kompletter Ablauf gegen echtes Backend und echtes BonBon`() = runBlocking {
        assumeTrue("BONBON_LIVE=1 setzen (Backend :8080 und BonBon :3100 müssen laufen)", enabled)

        val api = ApiClient(couplesUrl)
        val suffix = UUID.randomUUID().toString().take(8)
        val password = "live-" + UUID.randomUUID().toString()
        val a = api.register("live-a-$suffix@example.com", password).getOrThrow()
        val b = api.register("live-b-$suffix@example.com", password).getOrThrow()
        api.updateProfile(a.token, displayName = "Anna").getOrThrow()
        api.updateProfile(b.token, displayName = "Ben").getOrThrow()
        api.join(b.token, api.invite(a.token).getOrThrow().code).getOrThrow()

        val partnerA = (api.partnerStatus(a.token) as PartnerStatus.Found).partner
        val partnerB = (api.partnerStatus(b.token) as PartnerStatus.Found).partner
        val ra = repoFor(api, a.token)
        val rb = repoFor(api, b.token)

        // Erste Abfrage lädt (leer), die zweite bekommt über den echten Client einen 304
        assertEquals(RefreshOutcome.Changed, ra.refresh(partnerA))
        assertEquals(RefreshOutcome.Unchanged, ra.refresh(partnerA))
        assertTrue(ra.sync.value.loadedOnce)
        assertTrue(ra.vouchers.first().isEmpty())

        // A verschenkt (POST mit JSON-Body, Bearer, partnerUserId aus dem Austausch)
        val draft = VoucherDraft("Frühstück ans Bett", "Mit Liebe", "🥐", VoucherTheme.LAGOON, LocalDate.now().plusDays(2).toString())
        assertEquals(ActionResult.Done, ra.create(partnerA, draft))
        val given = ra.vouchers.first().single()
        assertTrue(given.isGiver && !given.isRecipient)
        assertEquals("Frühstück ans Bett", given.title)
        assertEquals(VoucherTheme.LAGOON, given.theme)
        assertEquals(draft.validUntil, given.validUntil)
        assertTrue(given.can.cancel)

        // B sieht ihn in derselben Gruppe und löst ein
        assertEquals(RefreshOutcome.Changed, rb.refresh(partnerB))
        val received = rb.vouchers.first().single()
        assertEquals(given.id, received.id)
        assertTrue(received.isRecipient && received.can.redeem)
        assertEquals(ActionResult.Done, rb.act(partnerB, received.id, VoucherAction.REDEEM))
        assertEquals(VoucherStatus.REQUESTED, rb.vouchers.first().single().status)

        // A sieht die Anfrage und bestätigt
        assertEquals(RefreshOutcome.Changed, ra.refresh(partnerA))
        val request = ra.vouchers.first().single()
        assertEquals(VoucherStatus.REQUESTED, request.status)
        assertTrue(request.can.confirm && request.can.decline)
        assertEquals(ActionResult.Done, ra.act(partnerA, request.id, VoucherAction.CONFIRM))
        assertEquals(VoucherStatus.REDEEMED, ra.vouchers.first().single().status)

        // B holt den Endstand; unverändert danach -> 304
        assertEquals(RefreshOutcome.Changed, rb.refresh(partnerB))
        assertEquals(VoucherStatus.REDEEMED, rb.vouchers.first().single().status)
        assertEquals(RefreshOutcome.Unchanged, rb.refresh(partnerB))

        // Ungültiger Statuswechsel -> 409 -> Conflict (Liste wird neu geladen)
        assertTrue(rb.act(partnerB, received.id, VoucherAction.REDEEM) is ActionResult.Conflict)

        // Validierung durch BonBon kommt mit deutschem Text zurück
        val bad = ra.create(partnerA, VoucherDraft("x", "", "🥐", VoucherTheme.ULTRA, null))
        assertTrue("erwartet Failed, war $bad", bad is ActionResult.Failed && bad.message.isNotBlank())

        // Web-Zugang: erst nicht aktiviert, dann aktiviert; ein zweiter Versuch wird von BonBon abgelehnt
        val webEmail = "live-web-$suffix@example.com"
        val before = ra.webAccount(partnerA) as WebAccountResult.Loaded
        assertEquals(false, before.state.activated)
        val claimed = ra.claim(partnerA, webEmail, "Live-" + UUID.randomUUID().toString())
        assertTrue("erwartet Done, war $claimed", claimed is ClaimResult.Done && claimed.email == webEmail)
        val after = ra.webAccount(partnerA) as WebAccountResult.Loaded
        assertEquals(true, after.state.activated)
        assertEquals(webEmail, after.state.email)
        val again = ra.claim(partnerA, "zweit-$webEmail", "Live-" + UUID.randomUUID().toString())
        assertTrue("erwartet Failed, war $again", again is ClaimResult.Failed && again.message.isNotBlank())

        // Abmelden löscht Sitzung + Cache und meldet bei BonBon ab
        ra.onLoggedOut()
        assertTrue(ra.vouchers.first().isEmpty())
        assertEquals(VoucherSyncState(), ra.sync.value)
    }
}
