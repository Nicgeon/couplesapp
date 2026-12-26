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
    fun `Ereignisse des Couples-Backends, Haustier-Text haengt an der Aktion`() {
        val mood = PushPayload.parse("""{"type":"partner_mood"}""")!!
        assertEquals(PushEventType.PARTNER_MOOD, mood.type)
        assertNull(mood.key) // ohne Gutschein-Kennung wird nicht entdoppelt, sonst gäbe es nur eine Stimmungsmeldung
        val feed = PushPayload.parse("""{"type":"partner_pet","action":"feed"}""")!!
        val play = PushPayload.parse(mapOf("type" to "partner_pet", "action" to "play"))!!
        val pat = PushPayload.parse("""{"type":"partner_pet","action":"pat"}""")!!
        assertEquals(3, setOf(feed.textRes, play.textRes, pat.textRes).size)
        assertEquals(pat.textRes, PushPayload.parse("""{"type":"partner_pet","action":"unbekannt"}""")!!.textRes)
        assertEquals(PushEventType.STREAK_COMPLETE, PushPayload.parse("""{"type":"streak_complete"}""")!!.type)
        assertTrue(PushEventType.RECEIVED.isVoucher)
        assertFalse(PushEventType.PARTNER_MOOD.isVoucher)
    }

    @Test
    fun `Name und Gefuehl kommen aus der Nutzlast, bereinigt und begrenzt`() {
        val e = PushPayload.parse("""{"type":"partner_mood","name":"  Bärchen\n","mood":"SAFE"}""")!!
        assertEquals("Bärchen", e.name)
        assertEquals("SAFE", e.mood)
        val long = PushPayload.parse(mapOf("type" to "partner_mood", "name" to "x".repeat(200)))!!
        assertEquals(60, long.name!!.length)
        // kein Name, wenn leer; kein Gefühl, wenn es kein Bezeichner ist (kein freier Text über diesen Weg)
        val odd = PushPayload.parse("""{"type":"partner_mood","name":"   ","mood":"hallo welt"}""")!!
        assertNull(odd.name); assertNull(odd.mood)
        assertNull(PushPayload.parse("""{"type":"partner_mood"}""")!!.name)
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

private class FakeBackend(override val primary: Boolean = false) : PushBackend {
    var result: PushCall = PushCall.Ok
    val registered = mutableListOf<BonBonPushRegistration>()
    val unregistered = mutableListOf<String>()
    override suspend fun register(body: BonBonPushRegistration): PushCall { registered += body; return result }
    override suspend fun unregister(deviceId: String): PushCall { unregistered += deviceId; return result }
}

class PushRegistrationTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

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

class PushRegistrationMultiTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun setup(vararg results: PushCall, prefs: PushPrefs = PushPrefs(PushProvider.UNIFIEDPUSH, upEndpoint = "https://ntfy.sh/x")): Triple<FakePrefs, List<FakeBackend>, PushRegistration> {
        val store = FakePrefs(prefs)
        val backends = results.map { r -> FakeBackend().also { it.result = r } }
        return Triple(store, backends, PushRegistration(store, backends))
    }

    @Test
    fun `alle Dienste werden angemeldet`() = runBlocking {
        val (store, backends, reg) = setup(PushCall.Ok, PushCall.Ok)
        assertEquals(PushSyncResult.Done, reg.sync())
        assertTrue(backends.all { it.registered.size == 1 })
        assertTrue(store.prefs.registered)
    }

    @Test
    fun `ein Netzfehler bei einem Dienst wiederholt den ganzen Abgleich`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.Transient("x"))
        assertEquals(PushSyncResult.Retry, reg.sync())
    }

    @Test
    fun `FCM bei einem Dienst nicht eingerichtet, beim anderen schon, bleibt gewaehlt`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.Rejected(FCM_UNAVAILABLE_ERROR), prefs = PushPrefs(PushProvider.FCM, fcmToken = "t".repeat(30)))
        assertEquals(PushSyncResult.Done, reg.sync())
        assertEquals(PushProvider.FCM, store.prefs.provider)
        assertTrue(store.prefs.registered)
    }

    @Test
    fun `FCM bei keinem Dienst eingerichtet setzt die Auswahl zurueck`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Rejected(FCM_UNAVAILABLE_ERROR), PushCall.Rejected(FCM_UNAVAILABLE_ERROR), prefs = PushPrefs(PushProvider.FCM, fcmToken = "t".repeat(30)))
        assertTrue(reg.sync() is PushSyncResult.Gave)
        assertEquals(PushProvider.OFF, store.prefs.provider)
    }

    @Test
    fun `ein Server ohne Live-Meldungen gilt nicht als angemeldet, der Rest bleibt gespeichert`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.Rejected("Der Server kennt Live-Meldungen noch nicht."))
        assertTrue(reg.sync() is PushSyncResult.Gave)
        assertFalse(store.prefs.registered) // damit läuft die lokale Prüfung als Rückfall weiter
        assertEquals(PushProvider.UNIFIEDPUSH, store.prefs.provider)
        assertNotNull(store.prefs.notice)
    }

    @Test
    fun `Dienst ohne Sitzung zaehlt nicht gegen die Anmeldung`() = runBlocking {
        val (store, _, reg) = setup(PushCall.NoSession, PushCall.Ok)
        assertEquals(PushSyncResult.Done, reg.sync())
        assertTrue(store.prefs.registered)
    }
}

/** Das Couples-Backend ist der Hauptdienst, BonBon der zweite: Anmeldung und Google-Weg richten sich nach dem Hauptdienst. */
class PushRegistrationPrimaryTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private val fcm = PushPrefs(PushProvider.FCM, fcmToken = "t".repeat(30))

    /** [couples] ist der Hauptdienst, [bonbon] der andere. */
    private fun setup(couples: PushCall, bonbon: PushCall, prefs: PushPrefs = fcm): Triple<FakePrefs, Pair<FakeBackend, FakeBackend>, PushRegistration> {
        val store = FakePrefs(prefs)
        val c = FakeBackend(primary = true).also { it.result = couples }
        val b = FakeBackend().also { it.result = bonbon }
        return Triple(store, c to b, PushRegistration(store, listOf(b, c)))
    }

    @Test
    fun `beide Dienste bestaetigen, beides ist angemeldet`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.Ok)
        assertEquals(PushSyncResult.Done, reg.sync())
        assertTrue(store.prefs.registered)
        assertTrue(store.prefs.registeredVouchers)
    }

    @Test
    fun `Couples-Backend kann kein FCM, BonBon schon, die Auswahl wird zurueckgesetzt und BonBon abgemeldet`() = runBlocking {
        val (store, backends, reg) = setup(PushCall.Rejected(FCM_UNAVAILABLE_ERROR_EN), PushCall.Ok)
        assertTrue(reg.sync() is PushSyncResult.Gave)
        assertEquals(PushProvider.OFF, store.prefs.provider)
        assertNull(store.prefs.fcmToken)
        assertFalse(store.prefs.registered)
        assertFalse(store.prefs.registeredVouchers)
        assertNotNull(store.prefs.notice)
        assertEquals(1, backends.second.unregistered.size) // der Eintrag bei BonBon wird wieder entfernt
    }

    @Test
    fun `BonBon kann kein FCM, das Couples-Backend schon, Gutscheine bleiben bei der lokalen Pruefung`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.Rejected(FCM_UNAVAILABLE_ERROR))
        assertEquals(PushSyncResult.Done, reg.sync())
        assertEquals(PushProvider.FCM, store.prefs.provider)
        assertTrue(store.prefs.registered)
        assertFalse(store.prefs.registeredVouchers)
        assertNull(store.prefs.notice)
    }

    @Test
    fun `lehnt das Couples-Backend ab, gilt es nicht als angemeldet, auch wenn BonBon zusagt`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Rejected("Der Server kennt Live-Meldungen noch nicht."), PushCall.Ok, prefs = PushPrefs(PushProvider.UNIFIEDPUSH, upEndpoint = "https://ntfy.sh/x"))
        assertTrue(reg.sync() is PushSyncResult.Gave)
        assertFalse(store.prefs.registered) // damit prueft die App Stimmung, Quiz und Jahrestag weiter selbst
        assertTrue(store.prefs.registeredVouchers)
        assertEquals(PushProvider.UNIFIEDPUSH, store.prefs.provider)
        assertNotNull(store.prefs.notice)
    }

    @Test
    fun `ohne Sitzung bei BonBon bleibt der Hauptdienst angemeldet`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.NoSession, prefs = PushPrefs(PushProvider.UNIFIEDPUSH, upEndpoint = "https://ntfy.sh/x"))
        assertEquals(PushSyncResult.Done, reg.sync())
        assertTrue(store.prefs.registered)
        assertFalse(store.prefs.registeredVouchers)
    }

    @Test
    fun `Abmelden nimmt beide Vermerke zurueck`() = runBlocking {
        val (store, _, reg) = setup(PushCall.Ok, PushCall.Ok, prefs = PushPrefs(PushProvider.OFF, registered = true, registeredVouchers = true))
        reg.sync()
        assertFalse(store.prefs.registered)
        assertFalse(store.prefs.registeredVouchers)
    }
}

class VoucherRepositoryPushTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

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


class PushNamedTextTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Stimmung mit Name und Gefuehl`() {
        assertEquals("Bärchen fühlt sich geborgen.", ev("""{"type":"partner_mood","name":"Bärchen","mood":"SAFE"}""").body())
        assertEquals("Ben fühlt sich verliebt.", ev("""{"type":"partner_mood","name":"Ben","mood":"IN_LOVE"}""").body())
    }

    @Test fun `Stimmung mit Name, aber ohne oder mit unbekanntem Gefuehl`() {
        assertEquals("Ben hat die Stimmung geändert.", ev("""{"type":"partner_mood","name":"Ben"}""").body())
        assertEquals("Ben hat die Stimmung geändert.", ev("""{"type":"partner_mood","name":"Ben","mood":"FROM_THE_FUTURE"}""").body())
    }

    @Test fun `ohne Namen bleibt der bisherige Text`() {
        assertEquals("Dein Schatz hat seine Stimmung geändert.", ev("""{"type":"partner_mood"}""").body())
        assertEquals("Dein Schatz denkt an dich", ev("""{"type":"touch","action":"think"}""").body())
    }

    @Test fun `Berührungen und Haustier mit Namen`() {
        assertEquals("Bärchen möchte dich umarmen", ev("""{"type":"touch","action":"hug","name":"Bärchen"}""").body())
        assertEquals("Bärchen hält den Kreis und wartet auf dich", ev("""{"type":"touch","action":"hug_wait","name":"Bärchen"}""").body())
        assertEquals("Bärchen schickt dir einen Kuss", ev("""{"type":"touch","action":"kiss","name":"Bärchen"}""").body())
        assertEquals("Ben hat das Haustier gefüttert.", ev("""{"type":"partner_pet","action":"feed","name":"Ben"}""").body())
        assertEquals("Ben hat das Haustier gestreichelt.", ev("""{"type":"partner_pet","name":"Ben"}""").body())
    }

    @Test fun `Quiz, Frage des Tages und Verknuepfung mit Namen`() {
        assertEquals("Ben hat die Frage des Tages beantwortet.", ev("""{"type":"partner_daily","name":"Ben"}""").body())
        assertEquals("Ben hat ein Quiz beantwortet. Schau, ob ihr übereinstimmt!", ev("""{"type":"partner_quiz","name":"Ben"}""").body())
        assertEquals("Ben hat sich mit dir verknüpft 💜", ev("""{"type":"partner_joined","name":"Ben"}""").body())
    }

    @Test fun `Neuer Listenpunkt - nur der Absender, nie der Inhalt`() {
        assertEquals("Ben hat etwas auf eine Liste gesetzt", ev("""{"type":"partner_list","name":"Ben"}""").body())
        // Ohne Namen (Klartext-UnifiedPush) die neutrale Fassung; ein mitgeschickter Text würde nie angezeigt
        assertEquals("Neues auf euren Listen", ev("""{"type":"partner_list","text":"GEHEIM"}""").body())
        assertEquals(PushEventType.PARTNER_LIST, PushEventType.fromWire("partner_list"))
    }

    @Test fun `Fotoquelle - der Text hängt an der Aktion, nie Adresse oder Schlüssel`() {
        assertEquals("Ben schlägt eine Fotoquelle für eure Erinnerungen vor", ev("""{"type":"photo_source","action":"proposed","name":"Ben"}""").body())
        assertEquals("Ben hat eure Fotoquelle angenommen", ev("""{"type":"photo_source","action":"accepted","name":"Ben"}""").body())
        assertEquals("Ben hat deinen Vorschlag für die Fotoquelle abgelehnt", ev("""{"type":"photo_source","action":"declined","name":"Ben"}""").body())
        // Ohne Namen (Klartext-UnifiedPush) heißt der Absender „Dein Schatz“; mitgeschickte Felder erscheinen nie
        assertEquals("Dein Schatz schlägt eine Fotoquelle für eure Erinnerungen vor", ev("""{"type":"photo_source","action":"proposed","url":"https://geheim.example"}""").body())
        assertEquals("Neues zur Fotoquelle eurer Erinnerungen", ev("""{"type":"photo_source"}""").body())
        assertEquals(PushEventType.PHOTO_SOURCE, PushEventType.fromWire("photo_source"))
    }

    @Test fun `neue Fotos - mit Anzahl, nie das Foto oder die Bildunterschrift`() {
        assertEquals("Ben hat ein Foto in eure Erinnerungen gelegt", ev("""{"type":"photo","action":"added","count":"1","name":"Ben"}""").body())
        assertEquals("Ben hat 4 Fotos in eure Erinnerungen gelegt", ev("""{"type":"photo","action":"added","count":"4","name":"Ben"}""").body())
        // ohne Namen und ohne Anzahl: „Dein Schatz“ und ein Foto; mitgeschickte Felder erscheinen nie
        assertEquals("Dein Schatz hat ein Foto in eure Erinnerungen gelegt", ev("""{"type":"photo","action":"added","caption":"GEHEIM"}""").body())
        assertEquals(4, ev("""{"type":"photo","count":"4"}""").count)
        assertEquals(0, ev("""{"type":"photo","count":"viele"}""").count)
        assertEquals(PushEventType.PHOTO, PushEventType.fromWire("photo"))
    }

    @Test fun `Arten ohne Absender bleiben, auch wenn ein Name mitkommt`() {
        assertEquals("Euer Tag ist erfüllt: Die Pflanze wächst weiter 🌱", ev("""{"type":"streak_complete","name":"Ben"}""").body())
        assertEquals("Euer Haustier hat Hunger. Kümmert euch bald!", ev("""{"type":"pet_state","action":"hungry","name":"Ben"}""").body())
        assertEquals("Neue Frage des Tages", ev("""{"type":"daily_new","name":"Ben"}""").body())
        assertEquals("Eine Frage von damals ist zurück. Wie antwortest du heute?", ev("""{"type":"daily_new","action":"repeat"}""").body())
        // Gutscheine: BonBon kennt keine Namen
        assertEquals("Dir wurde ein Gutschein geschenkt 🎁", ev("""{"type":"voucher_received","name":"Ben"}""").body())
    }

    @Test fun `lokaler Name nur, wenn die Nutzlast keinen brachte`() {
        val plain = ev("""{"type":"touch","action":"nudge"}""")
        assertEquals("Ben hat dich angestupst", plain.withLocalName("Ben").body())
        assertEquals("Dein Schatz hat dich angestupst", plain.withLocalName(null).body())
        assertEquals("Dein Schatz hat dich angestupst", plain.withLocalName("  ").body())
        val named = ev("""{"type":"touch","action":"nudge","name":"Bärchen"}""")
        assertEquals("Bärchen hat dich angestupst", named.withLocalName("Ben").body())
    }
}


class PushPointsTextTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Wunsch erfuellt und Ueberraschungen mit Namen, nie der Wunsch`() {
        assertEquals("Bärchen hat dir einen Wunsch erfüllt", ev("""{"type":"points","action":"wish_fulfilled","name":"Bärchen","title":"GEHEIM"}""").body())
        assertEquals("Ben hat euch etwas hingestellt", ev("""{"type":"points","action":"surprise","name":"Ben"}""").body())
        assertEquals("Ben hat die Überraschung ausgepackt", ev("""{"type":"points","action":"surprise_opened","name":"Ben"}""").body())
    }

    @Test fun `ohne Namen heisst der Absender Dein Schatz`() {
        assertEquals("Dein Schatz hat dir einen Wunsch erfüllt", ev("""{"type":"points","action":"wish_fulfilled"}""").body())
        assertEquals("Ben hat dir einen Wunsch erfüllt", ev("""{"type":"points","action":"wish_fulfilled"}""").withLocalName("Ben").body())
    }

    @Test fun `fruehere Aktionen und unbekannte bekommen den allgemeinen Text`() {
        listOf("gift", "deduct", "reset", "purchase", "amends_new", "zukunft").forEach { a ->
            assertEquals(a, "Neues bei eurem Sparschwein", ev("""{"type":"points","action":"$a","name":"Ben","amount":"7"}""").body())
        }
    }

    @Test fun `Wunschzettel und Look sind still`() {
        assertEquals(setOf("look", "wishes"), PushHandler.SILENT_POINTS)
    }

    @Test fun `Zahl wird begrenzt und der Grund steht nie in der Meldung`() {
        assertEquals(9_999, ev("""{"type":"points","action":"gift","amount":"999999","name":"Ben"}""").amount)
        assertEquals(0, ev("""{"type":"points","action":"gift","amount":"kaputt","name":"Ben"}""").amount)
        val text = ev("""{"type":"points","action":"gift","amount":"7","name":"Ben","reason":"GEHEIM"}""").body()
        assertTrue(!text.contains("GEHEIM"))
    }
}

class PushDreamsTextTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Pinnwand - nie der Text, beim Anfeuern die feste Reaktion`() {
        assertEquals("Ben hat einen Traum angepinnt", ev("""{"type":"dreams","action":"added","name":"Ben","title":"GEHEIM"}""").body())
        assertEquals("Ben feuert dich an: Stolz auf dich", ev("""{"type":"dreams","action":"cheer","cheer":"proud","name":"Ben"}""").body())
        assertEquals("Dein Schatz hat ein Ziel geschafft", ev("""{"type":"dreams","action":"goal_done"}""").body())
        // Eine unbekannte Reaktion wird nicht übernommen, der Text fällt auf „Du schaffst das“ zurück
        assertNull(ev("""{"type":"dreams","action":"cheer","cheer":"frei erfunden"}""").cheer)
        assertEquals("Neues an eurer Pinnwand", ev("""{"type":"dreams","action":"zukunft"}""").body())
    }

    @Test fun `Pinnwand - still bei changed, sonst zur Pinnwand`() {
        assertEquals(de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.DREAMS), PushHandler.openFor(ev("""{"type":"dreams","action":"lived"}""")))
    }
}

class PushWeekTalkTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Wochengespraech - nie ein Text aus dem Brief, ohne Fuerwort`() {
        assertEquals("Ben hat den Brief fürs Wochengespräch versiegelt", ev("""{"type":"week_talk","action":"sealed","name":"Ben","text":"GEHEIM"}""").body())
        assertEquals("Dein Schatz hat den Brief fürs Wochengespräch versiegelt", ev("""{"type":"week_talk","action":"sealed"}""").body())
        assertEquals("Eure Briefe sind offen. Zeit zum Reden.", ev("""{"type":"week_talk","action":"open","name":"Ben"}""").body())
        assertEquals("Neues vom Wochengespräch", ev("""{"type":"week_talk","action":"zukunft"}""").body())
    }

    @Test fun `Wochengespraech - fuehrt auf das gerade offene Gespraech`() {
        val open = de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.WEEK_TALK)
        assertEquals(open, PushHandler.openFor(ev("""{"type":"week_talk","action":"sealed"}""")))
        assertEquals(open, PushHandler.openFor(ev("""{"type":"week_talk","action":"open"}""")))
    }
}

class PushAdventureTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Abenteuer - nie der Text der Karte`() {
        assertEquals("Ben schlägt euch ein Abenteuer vor", ev("""{"type":"adventure","action":"proposed","name":"Ben","title":"GEHEIM"}""").body())
        assertEquals("Ben ist dabei!", ev("""{"type":"adventure","action":"accepted","name":"Ben"}""").body())
        assertEquals("Dein Schatz hat ein Abenteuer als erlebt eingetragen", ev("""{"type":"adventure","action":"lived"}""").body())
        assertEquals("Neues bei euren Abenteuern", ev("""{"type":"adventure","action":"zukunft"}""").body())
    }

    @Test fun `Abenteuer - fuehrt zu den Karten`() {
        assertEquals(de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.ADVENTURES), PushHandler.openFor(ev("""{"type":"adventure","action":"proposed"}""")))
    }
}

class PushThanksTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Dankbarkeitsglas - nie der Text eines Zettels`() {
        assertEquals("Ben hat dir einen Danke-Zettel geschrieben", ev("""{"type":"thanks","action":"note","name":"Ben","text":"GEHEIM"}""").body())
        assertEquals("Ben hat sich über deinen Zettel gefreut", ev("""{"type":"thanks","action":"heart","name":"Ben"}""").body())
        assertEquals("Dein Schatz hat dir einen Danke-Zettel geschrieben", ev("""{"type":"thanks","action":"note"}""").body())
        assertEquals("Neues im Dankbarkeitsglas", ev("""{"type":"thanks","action":"zukunft"}""").body())
    }

    @Test fun `Dankbarkeitsglas - fuehrt zum Glas`() {
        assertEquals(de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.THANKS), PushHandler.openFor(ev("""{"type":"thanks","action":"note"}""")))
        assertEquals(de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.THANKS), PushHandler.openFor(ev("""{"type":"thanks","action":"heart"}""")))
    }
}

class PushGoodNewsTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Gute Nachricht - nie der Text`() {
        assertEquals("Ben hat eine gute Nachricht für dich", ev("""{"type":"good_news","action":"new","name":"Ben","text":"GEHEIM"}""").body())
        assertEquals("Ben hat auf deine gute Nachricht geantwortet", ev("""{"type":"good_news","action":"reply","name":"Ben"}""").body())
        assertEquals("Dein Schatz hat eine gute Nachricht für dich", ev("""{"type":"good_news","action":"new"}""").body())
        assertEquals("Eine gute Nachricht", ev("""{"type":"good_news","action":"zukunft"}""").body())
    }

    @Test fun `Gute Nachricht - fuehrt zu den guten Nachrichten`() {
        val target = de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.GOOD_NEWS)
        assertEquals(target, PushHandler.openFor(ev("""{"type":"good_news","action":"new"}""")))
        assertEquals(target, PushHandler.openFor(ev("""{"type":"good_news","action":"reply"}""")))
    }
}

class PushQuarrelTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Wenn's knirscht - feste Saetze, nie der Text`() {
        assertEquals("Ben braucht kurz Ruhe und kommt in 25 Minuten zurück.", ev("""{"type":"quarrel","action":"pause","minutes":"25","name":"Ben"}""").body())
        assertEquals("Ben braucht kurz Ruhe.", ev("""{"type":"quarrel","action":"pause","name":"Ben"}""").body())
        assertEquals("Ben ist wieder bereit.", ev("""{"type":"quarrel","action":"back","name":"Ben"}""").body())
        assertEquals("Ben reicht dir die Hand", ev("""{"type":"quarrel","action":"hand","name":"Ben","text":"GEHEIM"}""").body())
        assertEquals("Ben antwortet: „Ich brauche noch ein bisschen“", ev("""{"type":"quarrel","action":"reply","reply":"later","name":"Ben"}""").body())
        assertEquals("Dein Schatz reicht dir die Hand", ev("""{"type":"quarrel","action":"hand"}""").body())
        assertEquals("Neues bei „Wenn’s knirscht“", ev("""{"type":"quarrel","action":"zukunft"}""").body())
    }

    @Test fun `Wenn's knirscht - nur gueltige Minuten und feste Antworten kommen an`() {
        assertEquals(25, ev("""{"type":"quarrel","action":"pause","minutes":25}""").minutes)
        assertEquals(0, ev("""{"type":"quarrel","action":"pause","minutes":"9999"}""").minutes)
        assertEquals(0, ev("""{"type":"quarrel","action":"pause","minutes":"-5"}""").minutes)
        assertEquals(0, ev("""{"type":"quarrel","action":"pause","minutes":"bald"}""").minutes)
        assertEquals("yes", ev("""{"type":"quarrel","action":"reply","reply":"yes"}""").reply)
        assertEquals(null, ev("""{"type":"quarrel","action":"reply","reply":"Du bist doof"}""").reply)
        // eine unbekannte Antwort zeigt nur die allgemeine Meldung
        assertEquals("Neues bei „Wenn’s knirscht“", ev("""{"type":"quarrel","action":"reply","reply":"Du bist doof","name":"Ben"}""").body())
    }

    @Test fun `Wenn's knirscht - fuehrt auf die Seite`() {
        val target = de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.QUARREL)
        for (a in listOf("pause", "back", "hand", "reply")) assertEquals(target, PushHandler.openFor(ev("""{"type":"quarrel","action":"$a"}""")))
    }
}

class PushGestureTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Gesten an der Lampe - feste Saetze`() {
        assertEquals("Ben fragt: Brauchst du was?", ev("""{"type":"gesture","action":"need","name":"Ben"}""").body())
        assertEquals("Ben sagt: Erzähl mir davon", ev("""{"type":"gesture","action":"tell","name":"Ben"}""").body())
        assertEquals("Anna: Ruhe hilft gerade", ev("""{"type":"gesture","action":"answer","answer":"rest","name":"Anna"}""").body())
        assertEquals("Anna: Heute Abend", ev("""{"type":"gesture","action":"answer","answer":"tonight","name":"Anna"}""").body())
        assertEquals("Anna: Alles gut, danke", ev("""{"type":"gesture","action":"answer","answer":"fine","name":"Anna"}""").body())
        assertEquals("Anna: Ich weiß gerade selbst nicht", ev("""{"type":"gesture","action":"answer","answer":"unsure","name":"Anna"}""").body())
        assertEquals("Dein Schatz fragt: Brauchst du was?", ev("""{"type":"gesture","action":"need"}""").body())
        // unbekannte Antwort oder Aktion: nur die allgemeine Meldung, nie ein mitgeschickter Text
        assertEquals("Eine Geste an deiner Lampe", ev("""{"type":"gesture","action":"answer","answer":"Komm sofort her","name":"Anna"}""").body())
        assertEquals("Eine Geste an deiner Lampe", ev("""{"type":"gesture","action":"zukunft","name":"Anna"}""").body())
        assertEquals(null, ev("""{"type":"gesture","action":"answer","answer":"Komm sofort her"}""").answer)
    }

    @Test fun `Reaktion auf die Frage des Tages`() {
        assertEquals("Ben zu deiner Antwort: Erzähl mehr", ev("""{"type":"partner_daily","action":"reaction","reaction":"more","name":"Ben"}""").body())
        assertEquals("Ben schickt ein Herz für deine Antwort", ev("""{"type":"partner_daily","action":"reaction","reaction":"heart","name":"Ben"}""").body())
        assertEquals("Ben hat auf deine Antwort reagiert", ev("""{"type":"partner_daily","action":"reaction","reaction":"lol","name":"Ben"}""").body())
        assertEquals(null, ev("""{"type":"partner_daily","action":"reaction","reaction":"lol"}""").reaction)
        // ohne Aktion bleibt es die bekannte Meldung „hat geantwortet“
        assertEquals(PushPayload.parse("""{"type":"partner_daily","name":"Ben"}""")!!.body(), ev("""{"type":"partner_daily","name":"Ben"}""").body())
    }

    @Test fun `Gesten fuehren auf die Startseite, Reaktionen zur Frage`() {
        val home = de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.HOME)
        for (a in listOf("tell", "need", "answer")) assertEquals(home, PushHandler.openFor(ev("""{"type":"gesture","action":"$a"}""")))
        assertEquals(
            de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.DAILY),
            PushHandler.openFor(ev("""{"type":"partner_daily","action":"reaction","reaction":"heart"}"""))
        )
    }
}

class PushOfflineTest {
    @org.junit.Before fun strings() = de.nicgeon.couplesapp.TestStrings.install()

    private fun ev(json: String) = PushPayload.parse(json)!!

    @Test fun `Zusammen offline - feste Saetze mit Minuten, ohne Vorwurf`() {
        assertEquals("Ben möchte 60 Minuten offline sein, mit dir", ev("""{"type":"offline","action":"invite","minutes":"60","name":"Ben"}""").body())
        assertEquals("Ben möchte offline sein, mit dir", ev("""{"type":"offline","action":"invite","name":"Ben"}""").body())
        assertEquals("Dein Schatz möchte offline sein, mit dir", ev("""{"type":"offline","action":"invite"}""").body())
        assertEquals("Ben ist dabei. Handys weg, die Kerze brennt.", ev("""{"type":"offline","action":"start","name":"Ben","ends":"1800000000"}""").body())
        assertEquals("Ihr wart 25 Minuten offline", ev("""{"type":"offline","action":"ended","minutes":"25"}""").body())
        assertEquals("Ihr wart 1 Minute offline", ev("""{"type":"offline","action":"ended","minutes":1}""").body())
        assertEquals("Die Offline-Zeit ist beendet, die Meldungen sind wieder da.", ev("""{"type":"offline","action":"ended","minutes":"0"}""").body())
        assertEquals("Neues bei „Zusammen offline“", ev("""{"type":"offline","action":"zukunft"}""").body())
    }

    @Test fun `Zusammen offline - das Ende kommt als Zeitpunkt, Unsinn faellt weg`() {
        assertEquals(1800000000L, ev("""{"type":"offline","action":"start","ends":"1800000000"}""").ends)
        assertEquals(1800000000L, ev("""{"type":"offline","action":"start","ends":1800000000}""").ends)
        assertEquals(0L, ev("""{"type":"offline","action":"start","ends":"bald"}""").ends)
        assertEquals(0L, ev("""{"type":"offline","action":"start","ends":"-5"}""").ends)
        assertEquals(90, ev("""{"type":"offline","action":"invite","minutes":"90"}""").minutes)
        assertEquals(0, ev("""{"type":"offline","action":"invite","minutes":"9999"}""").minutes)
    }

    @Test fun `Zusammen offline - fuehrt auf die Seite`() {
        val target = de.nicgeon.couplesapp.notify.NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.OFFLINE)
        for (a in listOf("invite", "start", "ended")) assertEquals(target, PushHandler.openFor(ev("""{"type":"offline","action":"$a"}""")))
    }
}
