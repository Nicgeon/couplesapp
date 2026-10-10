package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.core.session.BonBonSession
import de.nicgeon.couplesapp.voucher.BonBonPushKeys
import de.nicgeon.couplesapp.voucher.BonBonPushRegistered
import de.nicgeon.couplesapp.voucher.BonBonPushRegistration
import de.nicgeon.couplesapp.voucher.BonBonResult
import de.nicgeon.couplesapp.voucher.RepoFixture
import de.nicgeon.couplesapp.voucher.START_CLOCK_MS
import de.nicgeon.couplesapp.voucher.THIRTY_DAYS_MS
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PushPayloadTest {
    @Test
    fun `alle Ereignistypen werden erkannt`() {
        PushEventType.entries.forEach { t ->
            val e = PushPayload.parse("""{"type":"${t.wire}","voucherId":"v1","groupId":"g1"}""")
            assertEquals(t, e?.type)
            assertEquals("v1", e?.voucherId)
            assertEquals("g1", e?.groupId)
        }
    }

    @Test
    fun `unbekannter Typ liefert ein Ereignis ohne Typ statt einen Absturz`() {
        val e = PushPayload.parse("""{"type":"voucher_from_the_future","voucherId":"v1","groupId":"g1"}""")
        assertNotNull(e)
        assertNull(e!!.type)
    }

    @Test
    fun `kaputte oder leere Nutzlast wird verworfen`() {
        assertNull(PushPayload.parse("{kaputt"))
        assertNull(PushPayload.parse(""))
        assertNull(PushPayload.parse(null as String?))
        assertNull(PushPayload.parse("[1,2]"))
        assertNull(PushPayload.parse("""{"voucherId":"v1"}""")) // ohne Typ keine Meldung von BonBon
        assertNull(PushPayload.parse("x".repeat(5_000)))
        assertNull(PushPayload.parse(byteArrayOf(0xC3.toByte()))) // ungültiges UTF-8 ist kein JSON
    }

    @Test
    fun `Bytes aus UnifiedPush und FCM-Datenmap ergeben dasselbe`() {
        val fromBytes = PushPayload.parse("""{"type":"voucher_received","voucherId":"v1","groupId":"g1"}""".toByteArray())
        val fromMap = PushPayload.parse(mapOf("type" to "voucher_received", "voucherId" to "v1", "groupId" to "g1"))
        assertEquals(fromBytes, fromMap)
        assertNull(PushPayload.parse(mapOf("voucherId" to "v1")))
    }

    @Test
    fun `jeder Typ hat einen eigenen Text, der Entdoppel-Schluessel trennt Typ und Gutschein`() {
        val texts = PushEventType.entries.map { it.text }
        assertEquals(texts.size, texts.toSet().size)
        assertTrue(texts.all { it != 0 })
        assertNotEquals(PushEvent(PushEventType.RECEIVED, "v1", "g").key, PushEvent(PushEventType.CONFIRMED, "v1", "g").key)
        assertNotEquals(PushEvent(PushEventType.RECEIVED, "v1", "g").key, PushEvent(PushEventType.RECEIVED, "v2", "g").key)
        assertEquals(PushEvent(PushEventType.RECEIVED, "v1", "g").key, PushEvent(PushEventType.RECEIVED, "v1", "g").key)
    }

    @Test
    fun `Zustellweg aus dem Namen, unbekannt heisst aus`() {
        assertEquals(PushProvider.FCM, PushProvider.fromWire("fcm"))
        assertEquals(PushProvider.UNIFIEDPUSH, PushProvider.fromWire("unifiedpush"))
        assertEquals(PushProvider.OFF, PushProvider.fromWire("kaputt"))
        assertEquals(PushProvider.OFF, PushProvider.fromWire(null))
    }

    @Test
    fun `deviceId ist zufaellig und erfuellt den BonBon-Vertrag`() {
        val a = newDeviceId()
        assertTrue(isValidDeviceId(a))
        assertNotEquals(a, newDeviceId())
        assertFalse(isValidDeviceId(""))
        assertFalse(isValidDeviceId("a".repeat(101)))
        assertFalse(isValidDeviceId("mit leerzeichen"))
        assertFalse(isValidDeviceId("ümlaut"))
    }
}

private class FakePrefs(var prefs: PushPrefs = PushPrefs()) : PushPrefsStore {
    override suspend fun loadPush() = prefs
    override suspend fun savePush(prefs: PushPrefs) { this.prefs = prefs }
}

private class FakeBackend : PushBackend {
    var result: PushCall = PushCall.Ok
    val registered = mutableListOf<BonBonPushRegistration>()
    val unregistered = mutableListOf<String>()
    override suspend fun register(body: BonBonPushRegistration): PushCall { registered += body; return result }
    override suspend fun unregister(deviceId: String): PushCall { unregistered += deviceId; return result }
}

class PushRegistrationTest {
    private fun fixture(prefs: PushPrefs) = FakePrefs(prefs) to FakeBackend()

    @Test
    fun `UnifiedPush mit Schluesselsatz meldet Endpoint und Schluessel an`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.UNIFIEDPUSH, upEndpoint = "https://ntfy.example/up", upPubKey = "pub", upAuth = "auth"))
        assertEquals(PushSyncResult.Done, PushRegistration(store, backend, { "dev-1" }).sync())
        val body = backend.registered.single()
        assertEquals("unifiedpush", body.type)
        assertEquals("https://ntfy.example/up", body.target)
        assertEquals("dev-1", body.deviceId)
        assertEquals(BonBonPushKeys("pub", "auth"), body.keys)
    }

    @Test
    fun `erfolgreiche Anmeldung wird vermerkt, Abmelden nimmt den Vermerk zurueck`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.FCM, fcmToken = "tok"))
        PushRegistration(store, backend).sync()
        assertTrue(store.prefs.registered)
        store.prefs = store.prefs.copy(provider = PushProvider.OFF)
        PushRegistration(store, backend).sync()
        assertFalse(store.prefs.registered)
    }

    @Test
    fun `UnifiedPush ohne Schluesselsatz laesst keys weg`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.UNIFIEDPUSH, upEndpoint = "https://ntfy.sh/topic"))
        PushRegistration(store, backend).sync()
        assertNull(backend.registered.single().keys)
    }

    @Test
    fun `FCM meldet das Token an`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.FCM, fcmToken = "tok"))
        PushRegistration(store, backend).sync()
        assertEquals("fcm", backend.registered.single().type)
        assertEquals("tok", backend.registered.single().target)
        assertNull(backend.registered.single().keys)
    }

    @Test
    fun `aus oder ohne Ziel loescht den Eintrag bei BonBon`() = runBlocking {
        listOf(PushPrefs(PushProvider.OFF), PushPrefs(PushProvider.UNIFIEDPUSH), PushPrefs(PushProvider.FCM)).forEach { p ->
            val (store, backend) = fixture(p)
            PushRegistration(store, backend).sync()
            assertTrue(backend.registered.isEmpty())
            assertEquals(1, backend.unregistered.size)
        }
    }

    @Test
    fun `die deviceId bleibt stabil und eine ungueltige wird ersetzt`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.FCM, fcmToken = "t"))
        val reg = PushRegistration(store, backend)
        val first = reg.deviceId()
        reg.sync(); reg.sync()
        assertEquals(setOf(first), backend.registered.map { it.deviceId }.toSet())
        store.prefs = store.prefs.copy(deviceId = "ungültig!!")
        assertTrue(isValidDeviceId(reg.deviceId()))
    }

    @Test
    fun `FCM nicht eingerichtet setzt die Auswahl zurueck und wiederholt nicht`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.FCM, fcmToken = "tok"))
        backend.result = PushCall.Rejected(FCM_UNAVAILABLE_ERROR)
        val r = PushRegistration(store, backend).sync()
        assertTrue(r is PushSyncResult.Gave)
        assertEquals(PushProvider.OFF, store.prefs.provider)
        assertNull(store.prefs.fcmToken)
        assertNotNull(store.prefs.notice)
    }

    @Test
    fun `andere Ablehnung behaelt die Auswahl, Netzfehler wiederholen, ohne Sitzung ist nichts zu tun`() = runBlocking {
        val (store, backend) = fixture(PushPrefs(PushProvider.UNIFIEDPUSH, upEndpoint = "https://x.example/e"))
        backend.result = PushCall.Rejected("Diese Adresse ist nicht erlaubt.")
        assertTrue(PushRegistration(store, backend).sync() is PushSyncResult.Gave)
        assertEquals(PushProvider.UNIFIEDPUSH, store.prefs.provider)
        backend.result = PushCall.Transient("Keine Verbindung")
        assertEquals(PushSyncResult.Retry, PushRegistration(store, backend).sync())
        backend.result = PushCall.NoSession
        assertEquals(PushSyncResult.Done, PushRegistration(store, backend).sync())
    }
}

class VoucherRepositoryPushTest {
    private val body = BonBonPushRegistration("unifiedpush", "https://ntfy.sh/x", "dev-1")

    @Test
    fun `401 erneuert die Sitzung genau einmal und wiederholt die Registrierung`() = runBlocking {
        val f = RepoFixture()
        f.repo.pushStatus(f.partner) // t1 wird von BonBon akzeptiert; erst dann gilt ein späteres 401 als „Token widerrufen“
        f.api.pushRegisterResult = { b ->
            if (f.api.pushRegistrations.size == 1) BonBonResult.Unauthorized else BonBonResult.Ok(BonBonPushRegistered("sub1"))
        }
        val r = f.repo.registerPush(f.partner, body)
        assertTrue(r is BonBonResult.Ok)
        assertEquals(2, f.api.exchangeCalls)
        assertEquals(listOf("t1", "t2"), f.api.pushRegistrations.map { it.first })
    }

    @Test
    fun `anhaltendes 401 endet ohne Schleife`() = runBlocking {
        val f = RepoFixture()
        f.api.pushRegisterResult = { BonBonResult.Unauthorized }
        val r = f.repo.registerPush(f.partner, body)
        assertTrue(r is BonBonResult.Unauthorized)
        assertTrue(f.api.pushRegistrations.size <= 2)
    }

    @Test
    fun `FCM-Fehler von BonBon kommt als Ablehnung mit Text an`() = runBlocking {
        val f = RepoFixture()
        f.api.pushRegisterResult = { BonBonResult.Rejected(400, FCM_UNAVAILABLE_ERROR) }
        val r = f.repo.registerPush(f.partner, body)
        assertEquals(FCM_UNAVAILABLE_ERROR, (r as BonBonResult.Rejected).message)
    }

    @Test
    fun `Abmelden loescht den Eintrag mit der gespeicherten Sitzung ohne neuen Austausch`() = runBlocking {
        val f = RepoFixture()
        f.storage.stored = BonBonSession("https://bonbon.test", "t0", START_CLOCK_MS + THIRTY_DAYS_MS, "g1", "u1", "u2", f.partner.partnerId, f.partner.pairedAt)
        f.repo.unregisterPushStored("dev-1")
        assertEquals(listOf("t0" to "dev-1"), f.api.pushDeletes)
        assertEquals(0, f.api.exchangeCalls)
    }

    @Test
    fun `Abmelden ohne oder mit abgelaufener Sitzung tut nichts und wirft nicht`() = runBlocking {
        val f = RepoFixture()
        f.repo.unregisterPushStored("dev-1")
        f.storage.stored = BonBonSession("https://bonbon.test", "t0", START_CLOCK_MS - 1, "g1", "u1", "u2", f.partner.partnerId, f.partner.pairedAt)
        f.repo.unregisterPushStored("dev-1")
        assertTrue(f.api.pushDeletes.isEmpty())
    }

    @Test
    fun `Push-Status ohne Sitzung ist null`() = runBlocking {
        val f = RepoFixture()
        f.online = false
        assertNull(f.repo.pushStatus(f.partner))
    }
}
