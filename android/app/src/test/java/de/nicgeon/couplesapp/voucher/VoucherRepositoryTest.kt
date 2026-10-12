package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.core.session.BonBonSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoucherRepositoryTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()


    private fun ready(o: SessionOutcome) = (o as SessionOutcome.Ready).session

    @Test
    fun `parallele ensureSession-Aufrufe tauschen genau einmal`() = runBlocking {
        val f = RepoFixture()
        f.api.exchangeHandler = { n -> delay(50); BonBonResult.Ok(bbSso("t$n")) }

        val outcomes = (1..6).map { async(Dispatchers.Default) { f.repo.ensureSession(f.partner) } }.awaitAll()

        assertEquals(1, f.api.exchangeCalls)
        assertEquals(1, f.assertionCalls)
        assertTrue(outcomes.all { it is SessionOutcome.Ready })
        assertEquals(setOf("t1"), outcomes.map { ready(it).token }.toSet())
    }

    @Test
    fun `gueltige Sitzung wird wiederverwendet, kurz vor Ablauf erneuert`() = runBlocking {
        val f = RepoFixture()
        ready(f.repo.ensureSession(f.partner))
        ready(f.repo.ensureSession(f.partner))
        assertEquals(1, f.api.exchangeCalls)

        f.clock += THIRTY_DAYS_MS - 60_000L // weniger als ein Tag Restlaufzeit
        assertEquals("t2", ready(f.repo.ensureSession(f.partner)).token)
        assertEquals(2, f.api.exchangeCalls)
    }

    @Test
    fun `abgelaufenes gespeichertes Token fuehrt zu genau einem Re-Austausch und einem Wiederholen`() = runBlocking {
        val f = RepoFixture()
        // Token aus einem früheren Prozess: lokal noch gültig, bei BonBon aber widerrufen.
        f.storage.stored = BonBonSession("https://bonbon.test", "t0", START_CLOCK_MS + THIRTY_DAYS_MS, "g1", "u1", "u2", f.partner.partnerId, f.partner.pairedAt)
        f.api.vouchersHandler = { token, _ ->
            if (token == "t0") BonBonResult.Unauthorized
            else BonBonResult.Ok(BonBonVouchersResponse(listOf(bbVoucher("v1"))), etag = "W/\"e1\"")
        }

        assertEquals(RefreshOutcome.Changed, f.repo.refresh(f.partner))
        assertEquals(1, f.api.exchangeCalls)
        assertEquals(listOf("t0", "t1"), f.api.voucherTokens)
        assertEquals(1, f.dao.table.value.size)
    }

    @Test
    fun `widerrufenes Token nach erfolgreicher Nutzung wird sofort ersetzt`() = runBlocking {
        val f = RepoFixture()
        assertEquals(RefreshOutcome.Changed, f.repo.refresh(f.partner)) // t1 wird akzeptiert
        f.api.vouchersHandler = { token, _ ->
            if (token == "t1") BonBonResult.Unauthorized // z. B. durch ein anderes Gerät verdrängt
            else BonBonResult.Ok(BonBonVouchersResponse(listOf(bbVoucher("v1"))), etag = "W/\"e2\"")
        }

        assertEquals(RefreshOutcome.Changed, f.repo.refresh(f.partner))
        assertEquals(2, f.api.exchangeCalls)
    }

    @Test
    fun `sofort abgelehntes frisches Token setzt Backoff statt zu schleifen`() = runBlocking {
        val f = RepoFixture()
        f.api.vouchersHandler = { _, _ -> BonBonResult.Unauthorized }

        assertTrue(f.repo.refresh(f.partner) is RefreshOutcome.Error)
        assertEquals(1, f.api.exchangeCalls) // kein zweiter Austausch in derselben Runde

        // Unmittelbar danach: kein Aufruf und kein Austausch, nur "Waiting".
        val second = f.repo.refresh(f.partner)
        assertTrue(second is RefreshOutcome.NoSession && second.outcome is SessionOutcome.Waiting)
        assertEquals(1, f.api.exchangeCalls)
        assertEquals(1, f.api.voucherTokens.size)

        f.clock += 16_000L // 15 s Backoff vorbei: genau ein neuer Austausch
        assertTrue(f.repo.refresh(f.partner) is RefreshOutcome.Error)
        assertEquals(2, f.api.exchangeCalls)

        f.clock += 20_000L // Backoff ist jetzt 30 s: noch gesperrt
        assertTrue(f.repo.refresh(f.partner) is RefreshOutcome.NoSession)
        assertEquals(2, f.api.exchangeCalls)
    }

    @Test
    fun `Backoff nach fehlgeschlagenem Austausch blockiert den naechsten Versuch`() = runBlocking {
        val f = RepoFixture()
        f.api.exchangeHandler = { n -> if (n == 1) BonBonResult.Failure("Keine Verbindung zu BonBon") else BonBonResult.Ok(bbSso("t$n")) }

        assertTrue(f.repo.ensureSession(f.partner) is SessionOutcome.Failed)
        assertTrue(f.repo.ensureSession(f.partner) is SessionOutcome.Waiting)
        assertEquals(1, f.api.exchangeCalls)

        f.clock += 16_000L
        assertEquals("t2", ready(f.repo.ensureSession(f.partner)).token)
    }

    @Test
    fun `veraltete Poll-Antwort wird per Epoche verworfen`() = runBlocking {
        val f = RepoFixture()
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        f.api.vouchersHandler = { _, _ ->
            started.complete(Unit)
            gate.await()
            BonBonResult.Ok(BonBonVouchersResponse(listOf(bbVoucher("v1", status = "open"))), etag = "W/\"alt\"")
        }

        val poll = async(Dispatchers.Default) { f.repo.refresh(f.partner) }
        started.await()

        // Während der Poll unterwegs ist, löst der Nutzer ein: lokaler Stand = "requested".
        assertEquals(ActionResult.Done, f.repo.act(f.partner, "v1", VoucherAction.REDEEM))
        gate.complete(Unit)

        assertEquals(RefreshOutcome.Stale, poll.await())
        assertEquals(listOf("requested"), f.dao.table.value.map { it.status })
    }

    @Test
    fun `ETag wird mitgeschickt, 304 ist Unchanged, nach Mutation ist er wieder null`() = runBlocking {
        val f = RepoFixture()
        assertEquals(RefreshOutcome.Changed, f.repo.refresh(f.partner))

        f.api.vouchersHandler = { _, etag -> if (etag != null) BonBonResult.NotModified else BonBonResult.Ok(BonBonVouchersResponse(emptyList()), "W/\"e2\"") }
        assertEquals(RefreshOutcome.Unchanged, f.repo.refresh(f.partner))
        assertTrue(f.repo.sync.value.loadedOnce)

        assertEquals(ActionResult.Done, f.repo.act(f.partner, "v1", VoucherAction.REDEEM))
        f.repo.refresh(f.partner)

        assertEquals(listOf(null, "W/\"e1\"", null), f.api.etagsSent)
    }

    @Test
    fun `neue Paarung (anderes pairedAt) verwirft Sitzung und Cache und meldet das alte Token ab`() = runBlocking {
        val f = RepoFixture()
        f.repo.refresh(f.partner)
        assertEquals(1, f.dao.table.value.size)

        f.partner = f.partner.copy(pairedAt = "2026-02-02T00:00:00Z")
        val s = ready(f.repo.ensureSession(f.partner))

        assertEquals("t2", s.token)
        assertEquals(2, f.api.exchangeCalls)
        assertEquals(listOf("t1"), f.api.logouts)
        assertTrue(f.dao.table.value.isEmpty())
        assertEquals("2026-02-02T00:00:00Z", f.storage.stored?.pairedAt)
    }

    @Test
    fun `anderer Partner verwirft ebenfalls die Sitzung`() = runBlocking {
        val f = RepoFixture()
        ready(f.repo.ensureSession(f.partner))
        f.partner = f.partner.copy(partnerId = "couples-partner-2")
        ready(f.repo.ensureSession(f.partner))
        assertEquals(2, f.api.exchangeCalls)
        assertEquals("couples-partner-2", f.storage.stored?.couplesPartnerId)
    }

    @Test
    fun `restore zeigt den gespeicherten Cache ohne Netzwerk`() = runBlocking {
        val f = RepoFixture()
        f.repo.refresh(f.partner)

        // Neuer Prozess: gleiche Speicher, frisches Repository, kein Netz
        val exchangesBefore = f.api.exchangeCalls
        val again = VoucherRepository({ error("kein Netz") }, f.storage, f.dao, { false }, { f.api }, { START_CLOCK_MS })
        again.restore()

        assertEquals(1, again.vouchers.first().size)
        assertEquals(exchangesBefore, f.api.exchangeCalls)
    }

    @Test
    fun `act 409 liefert Conflict und laedt die Liste neu`() = runBlocking {
        val f = RepoFixture()
        f.api.actionHandler = { _, _ -> BonBonResult.Rejected(409, "Das geht bei diesem Gutschein gerade nicht. Lade neu.") }

        val r = f.repo.act(f.partner, "v1", VoucherAction.CONFIRM)

        assertTrue(r is ActionResult.Conflict)
        assertEquals(1, f.api.voucherTokens.size) // refresh nach dem Konflikt
        assertEquals(1, f.dao.table.value.size)
    }

    @Test
    fun `act uebernimmt den zurueckgegebenen Gutschein in den Cache`() = runBlocking {
        val f = RepoFixture()
        f.repo.refresh(f.partner)
        f.api.actionHandler = { id, _ -> BonBonResult.Ok(BonBonVoucherResponse(bbVoucher(id, status = "redeemed", can = BonBonCan()))) }

        assertEquals(ActionResult.Done, f.repo.act(f.partner, "v1", VoucherAction.CONFIRM))
        assertEquals("redeemed", f.dao.table.value.single().status)
    }

    @Test
    fun `offline sind Aktionen gesperrt und rufen BonBon nicht auf`() = runBlocking {
        val f = RepoFixture()
        f.online = false

        val r = f.repo.act(f.partner, "v1", VoucherAction.REDEEM)

        assertEquals(ActionResult.Failed("Keine Verbindung"), r)
        assertEquals(0, f.api.exchangeCalls)
        assertEquals(0, f.api.actionCalls)
    }

    @Test
    fun `create sendet toUserId des Partners und laedt die Liste`() = runBlocking {
        val f = RepoFixture()
        val draft = VoucherDraft("  Massage  ", "", "💆", VoucherTheme.LAGOON, "2099-01-01")

        assertEquals(ActionResult.Done, f.repo.create(f.partner, draft))

        val sent = f.api.created.single()
        assertEquals("Massage", sent.title)
        assertNull(sent.description)
        assertEquals("lagoon", sent.theme)
        assertEquals("u2", sent.toUserId)
        assertEquals("2099-01-01", sent.validUntil)
        assertEquals(1, f.api.voucherTokens.size)
    }

    @Test
    fun `create mit Timeout ist Unsure und laedt die Liste`() = runBlocking {
        val f = RepoFixture()
        f.api.createHandler = { BonBonResult.Failure("Keine Verbindung zu BonBon") }

        val r = f.repo.create(f.partner, VoucherDraft("Massage", "", "💆", VoucherTheme.ULTRA, null))

        assertTrue(r is ActionResult.Unsure)
        assertEquals(1, f.api.voucherTokens.size)
    }

    @Test
    fun `create 400 zeigt BonBons Text`() = runBlocking {
        val f = RepoFixture()
        f.api.createHandler = { BonBonResult.Rejected(400, "Titel ist zu kurz (mindestens 2 Zeichen).") }

        val r = f.repo.create(f.partner, VoucherDraft("M", "", "💆", VoucherTheme.ULTRA, null))

        assertEquals(ActionResult.Failed("Titel ist zu kurz (mindestens 2 Zeichen)."), r)
    }

    @Test
    fun `Logout loescht Sitzung, Cache und meldet bei BonBon ab`() = runBlocking {
        val f = RepoFixture()
        f.repo.refresh(f.partner)

        f.repo.onLoggedOut()

        assertNull(f.storage.stored)
        assertTrue(f.dao.table.value.isEmpty())
        assertEquals(listOf("t1"), f.api.logouts)
        assertEquals(VoucherSyncState(), f.repo.sync.value)
    }

    @Test
    fun `webAccount erkennt aktiviertes und nicht aktiviertes Konto`() = runBlocking {
        val f = RepoFixture()

        val before = f.repo.webAccount(f.partner) as WebAccountResult.Loaded
        assertEquals(false, before.state.activated)
        assertEquals("https://bonbon.test", before.state.baseUrl)

        f.api.meHandler = { BonBonResult.Ok(BonBonMeUser("u1", email = "anna@example.de")) }
        val after = f.repo.webAccount(f.partner) as WebAccountResult.Loaded
        assertEquals(true, after.state.activated)
        assertEquals("anna@example.de", after.state.email)
    }

    @Test
    fun `claim tauscht direkt davor frisch und meldet Erfolg`() = runBlocking {
        val f = RepoFixture()
        f.repo.refresh(f.partner) // t1 ist ausgestellt und akzeptiert

        val r = f.repo.claim(f.partner, " anna@example.de ", "ein-langes-passwort")

        assertEquals(ClaimResult.Done("anna@example.de", "https://bonbon.test"), r)
        assertEquals(listOf("t2"), f.api.claimTokens) // nicht das alte t1
        assertEquals(2, f.api.exchangeCalls)
    }

    @Test
    fun `claim zeigt BonBons Fehlertext und merkt sich das Passwort nicht`() = runBlocking {
        val f = RepoFixture()
        f.api.claimHandler = { _, _, _ -> BonBonResult.Rejected(409, "Für diese E-Mail gibt es schon ein Konto.") }

        val r = f.repo.claim(f.partner, "anna@example.de", "ein-langes-passwort")

        assertEquals(ClaimResult.Failed("Für diese E-Mail gibt es schon ein Konto."), r)
        assertFalse(f.storage.stored.toString().contains("ein-langes-passwort"))
    }

    @Test
    fun `claim offline und bei Rate-Limit`() = runBlocking {
        val f = RepoFixture()
        f.online = false
        assertEquals(ClaimResult.Failed("Keine Verbindung"), f.repo.claim(f.partner, "a@b.de", "ein-langes-passwort"))

        f.online = true
        f.api.claimHandler = { _, _, _ -> BonBonResult.RateLimited(600) }
        val limited = f.repo.claim(f.partner, "a@b.de", "ein-langes-passwort")
        assertTrue(limited is ClaimResult.Failed && limited.message.contains("15 Minuten"))
    }

    @Test
    fun `ohne Partner und ohne Einrichtung gibt es keine Sitzung`() = runBlocking {
        val notPaired = VoucherRepository({ de.nicgeon.couplesapp.core.network.BonBonAssertionResult.NoPartner }, FakeStorage(), FakeDao(), { true }, { FakeBonBonApi() }, { START_CLOCK_MS })
        assertEquals(SessionOutcome.NotPaired, notPaired.ensureSession(TEST_PARTNER))

        val notConfigured = VoucherRepository({ de.nicgeon.couplesapp.core.network.BonBonAssertionResult.NotConfigured }, FakeStorage(), FakeDao(), { true }, { FakeBonBonApi() }, { START_CLOCK_MS })
        assertEquals(SessionOutcome.NotConfigured, notConfigured.ensureSession(TEST_PARTNER))
        notConfigured.refresh(TEST_PARTNER)
        assertTrue(notConfigured.sync.value.notConfigured)
    }

    @Test
    fun `404 auf die Gruppe wird wie 401 behandelt (BonBon legt die Gruppe beim Austausch neu an)`() = runBlocking {
        val f = RepoFixture()
        // Gespeicherte Sitzung mit veralteter Gruppe (BonBon-Gruppe wurde gelöscht und beim Austausch neu angelegt).
        f.storage.stored = BonBonSession("https://bonbon.test", "t0", START_CLOCK_MS + THIRTY_DAYS_MS, "g1", "u1", "u2", f.partner.partnerId, f.partner.pairedAt)
        f.api.vouchersHandler = { token, _ ->
            if (token == "t0") BonBonResult.Rejected(404, "Gruppe nicht gefunden.")
            else BonBonResult.Ok(BonBonVouchersResponse(listOf(bbVoucher("v1", groupId = "g2"))), "W/\"e\"")
        }
        f.api.exchangeHandler = { n -> BonBonResult.Ok(bbSso("t$n", groupId = "g2")) }

        assertEquals(RefreshOutcome.Changed, f.repo.refresh(f.partner))
        assertEquals(1, f.api.exchangeCalls)
        assertEquals(listOf("g2"), f.dao.table.value.map { it.groupId })
    }

    @Test
    fun `nicht erlaubte Basis-URL wird abgelehnt`() = runBlocking {
        val f = RepoFixture()
        val repo = VoucherRepository(
            assertions = { de.nicgeon.couplesapp.core.network.BonBonAssertionResult.Ok(
                de.nicgeon.couplesapp.core.network.BonBonAssertionResponse("a", "ftp://evil.example", "p", "t")
            ) },
            storage = f.storage, dao = f.dao, isOnline = { true }, apiFor = { f.api }, now = { START_CLOCK_MS }
        )

        assertTrue(repo.ensureSession(f.partner) is SessionOutcome.Failed)
        assertEquals(0, f.api.exchangeCalls)
    }
}
