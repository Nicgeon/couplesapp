package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.core.network.BonBonAssertionResult
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.session.BonBonSession
import de.nicgeon.couplesapp.core.session.BonBonSessionStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/** Zustand für die Oberfläche: `loadedOnce` unterscheidet "leer" von "noch nicht geladen". */
data class VoucherSyncState(
    val loadedOnce: Boolean = false,
    val problem: String? = null,
    val notConfigured: Boolean = false
)

sealed interface SessionOutcome {
    data class Ready(val session: BonBonSession) : SessionOutcome
    data object NotPaired : SessionOutcome
    data object NotConfigured : SessionOutcome
    data class Waiting(val untilMs: Long) : SessionOutcome
    data class Failed(val message: String) : SessionOutcome
}

sealed interface RefreshOutcome {
    data object Changed : RefreshOutcome
    data object Unchanged : RefreshOutcome

    /** Antwort verworfen, weil sich der lokale Stand währenddessen geändert hat - bald erneut abfragen. */
    data object Stale : RefreshOutcome
    data class RateLimited(val retryAfterSeconds: Int) : RefreshOutcome
    data class NoSession(val outcome: SessionOutcome) : RefreshOutcome
    data class Error(val message: String) : RefreshOutcome
}

sealed interface ActionResult {
    data object Done : ActionResult

    /** 409/404: der Stand hat sich geändert, die Liste wurde bereits aktualisiert. */
    data class Conflict(val message: String) : ActionResult

    /** Timeout beim Erstellen: unklar, ob der Gutschein angelegt wurde (die Liste wurde aktualisiert). */
    data class Unsure(val message: String) : ActionResult
    data class Failed(val message: String) : ActionResult
}

/** Ob das BonBon-Konto schon für den Browser aktiviert ist (E-Mail + Passwort gesetzt) und wo man sich anmeldet. */
data class WebAccountState(val activated: Boolean, val email: String?, val baseUrl: String)

sealed interface WebAccountResult {
    data class Loaded(val state: WebAccountState) : WebAccountResult
    data object NotConfigured : WebAccountResult
    data class Failed(val message: String) : WebAccountResult
}

sealed interface ClaimResult {
    data class Done(val email: String, val baseUrl: String) : ClaimResult
    data class Failed(val message: String) : ClaimResult
}

private sealed interface CallOutcome<out T> {
    data class Done<T>(val result: BonBonResult<T>, val session: BonBonSession) : CallOutcome<T>
    data class NoSession(val outcome: SessionOutcome) : CallOutcome<Nothing>
}

/**
 * Gutscheine über BonBon: Die couplesapp stellt (per Backend) eine kurzlebige Assertion aus, BonBon tauscht sie
 * gegen ein Bearer-Token (30 Tage). Das Token wird wiederverwendet - BonBon behält nur die letzten 20 pro Nutzer
 * und begrenzt Austausche pro IP -, deshalb nur bei Ablauf, 401 oder neuer Paarung erneuern, mit Backoff.
 *
 * Nebenläufigkeit (Sperren-Reihenfolge immer refreshLock -> sessionLock -> applyLock):
 * - sessionLock: Austausch/Invalidierung (nur ein Austausch gleichzeitig)
 * - applyLock: Cache + ETag + Epoche gemeinsam, kurz, nie über Netzwerk-I/O gehalten
 * Eine Poll-Antwort wird nur übernommen, wenn die Epoche seit dem Start unverändert ist; jede lokale
 * Änderung (Mutation, 409, Sitzungswechsel) erhöht sie und setzt den ETag zurück.
 */
class VoucherRepository(
    private val assertions: suspend () -> BonBonAssertionResult,
    private val storage: BonBonSessionStorage,
    private val dao: VoucherDao,
    private val isOnline: () -> Boolean,
    private val apiFor: (String) -> BonBonApi = { BonBonApiClient(it) },
    private val now: () -> Long = System::currentTimeMillis
) {
    private val sessionLock = Mutex()
    private val applyLock = Mutex()
    private val refreshLock = Mutex()

    private var session: BonBonSession? = null
    private var sessionLoaded = false
    private var failures = 0
    private var waitUntil = 0L

    // In diesem Prozess ausgestelltes Token und das letzte, das BonBon tatsächlich akzeptiert hat. Wird ein
    // Token abgelehnt, das noch nie akzeptiert wurde, hilft ein weiterer Austausch nicht -> Backoff.
    private var issuedToken: String? = null
    private var provenToken: String? = null

    // ETag nur im Speicher: beim ersten Poll nach App-Start kommt einmal die volle Liste.
    private var etag: String? = null
    private var epoch = 0L

    private val apis = ConcurrentHashMap<String, BonBonApi>()
    private val cacheKey = MutableStateFlow<Pair<String, String>?>(null) // (viewerId, groupId)
    private val syncState = MutableStateFlow(VoucherSyncState())

    val sync: StateFlow<VoucherSyncState> = syncState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val vouchers: Flow<List<Voucher>> = cacheKey.flatMapLatest { key ->
        if (key == null) flowOf(emptyList())
        else dao.observe(key.first, key.second).map { rows -> rows.map { it.toVoucher() } }
    }

    /** Zeigt den gespeicherten Stand sofort an, ohne Netzwerk. */
    suspend fun restore() = sessionLock.withLock { loadStored() }

    private suspend fun loadStored() {
        if (sessionLoaded) return
        session = storage.loadBonBonSession()
        sessionLoaded = true
        session?.let { cacheKey.value = it.myUserId to it.groupId }
    }

    private fun apiOf(baseUrl: String): BonBonApi = apis.getOrPut(baseUrl) { apiFor(baseUrl) }

    // ---------- Sitzung ----------

    suspend fun ensureSession(partner: PartnerResponse): SessionOutcome = sessionLock.withLock {
        loadStored()
        session?.let {
            // Neue Paarung (auch mit demselben Partner): BonBon führt pro Paar eine eigene Gruppe.
            if (it.couplesPartnerId != partner.partnerId || it.pairedAt != partner.pairedAt) dropLocked(remoteLogout = true)
        }
        session?.takeIf { it.expiresAt - now() > ONE_DAY_MS }?.let { return@withLock SessionOutcome.Ready(it) }
        if (now() < waitUntil) return@withLock SessionOutcome.Waiting(waitUntil)
        exchangeLocked()
    }

    private suspend fun exchangeLocked(): SessionOutcome {
        if (!isOnline()) return SessionOutcome.Failed(t(R.string.common_keine_verbindung)) // zählt nicht als Fehlversuch
        val assertion = when (val r = assertions()) {
            is BonBonAssertionResult.Ok -> r.data
            BonBonAssertionResult.NoPartner -> return SessionOutcome.NotPaired
            BonBonAssertionResult.NotConfigured -> return SessionOutcome.NotConfigured
            is BonBonAssertionResult.Error -> return failLocked(r.message)
        }
        if (!isAllowedBonBonUrl(assertion.baseUrl)) return failLocked(t(R.string.voucher_ungueltige_gutschein_adresse))

        // Die Assertion ist einmalig: bei jedem Fehler wird eine neue geholt, nie dieselbe wiederholt.
        return when (val r = apiOf(assertion.baseUrl).exchange(assertion.assertion)) {
            is BonBonResult.Ok -> {
                val x = r.value
                val fresh = BonBonSession(
                    baseUrl = assertion.baseUrl,
                    token = x.token,
                    expiresAt = x.expiresAt,
                    groupId = x.groupId,
                    myUserId = x.user.id,
                    partnerUserId = x.partnerUserId,
                    couplesPartnerId = assertion.partnerId,
                    pairedAt = assertion.pairedAt
                )
                val old = session
                applyLock.withLock {
                    if (old != null && (old.myUserId != fresh.myUserId || old.groupId != fresh.groupId)) dao.clear()
                    epoch++
                    etag = null
                }
                storage.saveBonBonSession(fresh)
                session = fresh
                issuedToken = fresh.token
                cacheKey.value = fresh.myUserId to fresh.groupId
                // failures/waitUntil bleiben: erst ein tatsächlich akzeptierter Aufruf setzt sie zurück
                // (sonst würde ein dauerhaft abgelehntes frisches Token jede Runde neu getauscht).
                SessionOutcome.Ready(fresh)
            }
            is BonBonResult.Rejected -> if (r.status == 404) SessionOutcome.NotConfigured else failLocked(t(R.string.voucher_bonbon_hat_die_anmeldung_abgelehnt))
            BonBonResult.Unauthorized -> failLocked(t(R.string.voucher_bonbon_hat_die_anmeldung_abgelehnt)) // Geheimnis, Uhr oder Replay
            is BonBonResult.RateLimited -> {
                waitUntil = now() + r.retryAfterSeconds * 1000L
                SessionOutcome.Waiting(waitUntil)
            }
            is BonBonResult.Failure -> failLocked(r.message)
            BonBonResult.NotModified -> failLocked(t(R.string.voucher_unerwartete_antwort_von_bonbon))
        }
    }

    /** Backoff 15 s, verdoppelnd bis 10 min. Nur unter sessionLock aufrufen. */
    private fun failLocked(message: String): SessionOutcome {
        failures++
        waitUntil = now() + minOf(BACKOFF_START_MS shl (failures - 1).coerceAtMost(6), BACKOFF_MAX_MS)
        return SessionOutcome.Failed(message)
    }

    /**
     * Markiert genau dieses Token als ungültig. Läuft parallel schon ein Austausch, bleibt dessen neues Token
     * unberührt. Bewusst `expiresAt = 0` statt Löschen: Gruppe und Cache bleiben erhalten (kein Flackern).
     */
    private suspend fun invalidate(failedToken: String) = sessionLock.withLock {
        val s = session
        if (s != null && s.token == failedToken) {
            val dead = s.copy(expiresAt = 0)
            session = dead
            storage.saveBonBonSession(dead)
        }
    }

    /** BonBon hat einen Aufruf mit diesem Token angenommen: Fehlerzähler zurücksetzen. */
    private suspend fun markHealthy(token: String) = sessionLock.withLock {
        provenToken = token
        failures = 0
        waitUntil = 0
    }

    /** Frisch ausgestellt und noch nie akzeptiert: ein erneuter Austausch würde dasselbe Ergebnis bringen. */
    private suspend fun rejectedBeforeAccepted(token: String): Boolean = sessionLock.withLock {
        token == issuedToken && token != provenToken
    }

    /** Vergisst Sitzung, Cache, ETag und Backoff. Nur unter sessionLock aufrufen. */
    private suspend fun dropLocked(remoteLogout: Boolean) {
        val old = session
        session = null
        sessionLoaded = true
        cacheKey.value = null
        failures = 0
        waitUntil = 0
        applyLock.withLock {
            epoch++
            etag = null
            dao.clear()
        }
        storage.clearBonBonSession()
        syncState.value = VoucherSyncState()
        if (remoteLogout && old != null) {
            // Best Effort, damit das Token nicht auf BonBons Limit von 20 Tokens pro Nutzer drückt.
            withContext(NonCancellable) { withTimeoutOrNull(LOGOUT_TIMEOUT_MS) { apiOf(old.baseUrl).logout(old.token) } }
        }
    }

    suspend fun onUnpaired() = clearAll()
    suspend fun onLoggedOut() = clearAll()

    private suspend fun clearAll() = sessionLock.withLock {
        loadStored()
        dropLocked(remoteLogout = true)
    }

    /**
     * Führt [call] mit gültiger Sitzung aus. 401 (bei gruppenbezogenen Aufrufen auch 404, BonBon legt die Gruppe
     * beim nächsten Austausch neu an) -> genau einmal Sitzung erneuern und wiederholen; scheitert auch das,
     * greift der Backoff statt einer Schleife.
     */
    private suspend fun <T> withSession(
        partner: PartnerResponse,
        groupScoped: Boolean = false,
        call: suspend (BonBonSession, BonBonApi) -> BonBonResult<T>
    ): CallOutcome<T> {
        var attempt = 0
        while (true) {
            val outcome = ensureSession(partner)
            val s = (outcome as? SessionOutcome.Ready)?.session ?: return CallOutcome.NoSession(outcome)
            val r = call(s, apiOf(s.baseUrl))
            val broken = r is BonBonResult.Unauthorized || (groupScoped && r is BonBonResult.Rejected && r.status == 404)
            if (!broken) {
                if (r is BonBonResult.Ok || r is BonBonResult.NotModified || r is BonBonResult.Rejected) markHealthy(s.token)
                return CallOutcome.Done(r, s)
            }
            if (attempt >= 1 || rejectedBeforeAccepted(s.token)) {
                // Nach dem Backoff wird neu getauscht (das Token gilt ab jetzt als tot), nicht früher.
                invalidate(s.token)
                sessionLock.withLock { failLocked(t(R.string.common_bonbon_hat_die_sitzung_abgelehnt)) }
                return CallOutcome.Done(r, s)
            }
            invalidate(s.token)
            attempt++
        }
    }

    // ---------- Push-Zustellwege ----------

    /** Ob BonBon FCM anbietet (`GET /push/status`); null, wenn nicht erreichbar. */
    suspend fun pushStatus(partner: PartnerResponse): BonBonResult<BonBonPushStatus>? =
        when (val c = withSession(partner) { s, api -> api.pushStatus(s.token) }) {
            is CallOutcome.NoSession -> null
            is CallOutcome.Done -> c.result
        }

    /** Trägt diesen Zustellweg bei BonBon ein (idempotent pro deviceId); null ohne gültige Sitzung. */
    suspend fun registerPush(partner: PartnerResponse, body: BonBonPushRegistration): BonBonResult<BonBonPushRegistered>? =
        when (val c = withSession(partner) { s, api -> api.registerPush(s.token, body) }) {
            is CallOutcome.NoSession -> null
            is CallOutcome.Done -> c.result
        }

    suspend fun unregisterPush(partner: PartnerResponse, deviceId: String): BonBonResult<BonBonOk>? =
        when (val c = withSession(partner) { s, api -> api.deletePush(s.token, deviceId) }) {
            is CallOutcome.NoSession -> null
            is CallOutcome.Done -> c.result
        }

    /** Beim Abmelden: nur mit der gespeicherten, noch gültigen Sitzung und ohne neuen Austausch. Wirft nie. */
    suspend fun unregisterPushStored(deviceId: String) {
        try {
            val s = sessionLock.withLock { loadStored(); session } ?: return
            if (s.expiresAt <= now()) return
            apiOf(s.baseUrl).deletePush(s.token, deviceId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // BonBon löscht Zustellwege beim Logout der Sitzung ohnehin
        }
    }

    // ---------- Liste ----------

    suspend fun refresh(partner: PartnerResponse): RefreshOutcome = refreshLock.withLock {
        var startEpoch = 0L
        val c = withSession(partner, groupScoped = true) { s, api ->
            val sent = applyLock.withLock { startEpoch = epoch; etag } // Epoche und ETag gemeinsam, nach ensureSession
            api.vouchers(s.token, s.groupId, sent)
        }
        val outcome = when (c) {
            is CallOutcome.NoSession -> RefreshOutcome.NoSession(c.outcome)
            is CallOutcome.Done -> when (val r = c.result) {
                is BonBonResult.Ok -> {
                    val rows = r.value.vouchers.map { it.toEntity(c.session.myUserId) }
                    val applied = applyLock.withLock {
                        if (epoch != startEpoch) false else {
                            dao.replaceAll(rows)
                            etag = r.etag
                            true
                        }
                    }
                    if (applied) RefreshOutcome.Changed else RefreshOutcome.Stale
                }
                BonBonResult.NotModified -> RefreshOutcome.Unchanged
                is BonBonResult.RateLimited -> RefreshOutcome.RateLimited(r.retryAfterSeconds)
                BonBonResult.Unauthorized -> RefreshOutcome.Error(t(R.string.common_bonbon_hat_die_sitzung_abgelehnt))
                is BonBonResult.Rejected -> RefreshOutcome.Error(r.message)
                is BonBonResult.Failure -> RefreshOutcome.Error(r.message)
            }
        }
        publish(outcome)
        outcome
    }

    private fun publish(outcome: RefreshOutcome) {
        syncState.value = when (outcome) {
            RefreshOutcome.Changed, RefreshOutcome.Unchanged -> VoucherSyncState(loadedOnce = true)
            RefreshOutcome.Stale -> syncState.value
            is RefreshOutcome.RateLimited -> syncState.value.copy(problem = t(R.string.voucher_zu_viele_anfragen_kurze_pause))
            is RefreshOutcome.Error -> syncState.value.copy(problem = outcome.message)
            is RefreshOutcome.NoSession -> when (val o = outcome.outcome) {
                SessionOutcome.NotConfigured -> syncState.value.copy(notConfigured = true, problem = null)
                SessionOutcome.NotPaired -> syncState.value.copy(problem = null)
                is SessionOutcome.Waiting -> syncState.value.copy(problem = t(R.string.voucher_gutscheine_sind_gerade_nicht_erreich))
                is SessionOutcome.Failed -> syncState.value.copy(problem = o.message)
                is SessionOutcome.Ready -> syncState.value
            }
        }
    }

    /**
     * Läuft bis zum Abbruch; der Aufrufer startet sie in `repeatOnLifecycle(STARTED)`. Takt: 5 s, solange sich
     * etwas ändert, danach 10/20/30 s nach aufeinanderfolgenden 304 (BonBons Limit gilt pro IP), plus Jitter.
     */
    suspend fun pollLoop(partner: PartnerResponse) {
        var idle = 0
        while (currentCoroutineContext().isActive) {
            val waitMs = if (!isOnline()) {
                5_000L
            } else when (val o = refreshSafely(partner)) {
                RefreshOutcome.Changed, RefreshOutcome.Stale -> { idle = 0; POLL_STEPS_MS[0] }
                RefreshOutcome.Unchanged -> { idle++; POLL_STEPS_MS[(idle / 4).coerceAtMost(POLL_STEPS_MS.lastIndex)] }
                is RefreshOutcome.RateLimited -> maxOf(o.retryAfterSeconds, 30) * 1000L
                is RefreshOutcome.NoSession -> waitFor(o.outcome)
                is RefreshOutcome.Error -> 15_000L
            }
            delay(waitMs + Random.nextLong(0, 1_000))
        }
    }

    private suspend fun refreshSafely(partner: PartnerResponse): RefreshOutcome = try {
        refresh(partner)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        RefreshOutcome.Error(t(R.string.voucher_unerwarteter_fehler))
    }

    private fun waitFor(o: SessionOutcome): Long = when (o) {
        is SessionOutcome.Waiting -> (o.untilMs - now()).coerceIn(5_000L, 30_000L)
        SessionOutcome.NotPaired, SessionOutcome.NotConfigured -> 60_000L
        else -> 30_000L
    }

    // ---------- Aktionen (nur online: Statuswechsel sind serverseitig maßgeblich und können mit 409 scheitern) ----------

    suspend fun act(partner: PartnerResponse, voucherId: String, action: VoucherAction): ActionResult = withContext(NonCancellable) {
        if (!isOnline()) return@withContext ActionResult.Failed(t(R.string.common_keine_verbindung))
        when (val c = withSession(partner) { s, api -> api.voucherAction(s.token, voucherId, action.wire) }) {
            is CallOutcome.NoSession -> ActionResult.Failed(describe(c.outcome))
            is CallOutcome.Done -> when (val r = c.result) {
                is BonBonResult.Ok -> {
                    applyLock.withLock {
                        epoch++
                        etag = null // der lokale Patch ist kein voller Serverstand: der nächste Poll muss ihn neu laden
                        dao.upsert(r.value.voucher.toEntity(c.session.myUserId))
                    }
                    ActionResult.Done
                }
                is BonBonResult.Rejected ->
                    if (r.status == 409 || r.status == 404) conflict(partner) else ActionResult.Failed(r.message)
                else -> ActionResult.Failed(failureText(c.result))
            }
        }
    }

    suspend fun create(partner: PartnerResponse, draft: VoucherDraft): ActionResult = withContext(NonCancellable) {
        if (!isOnline()) return@withContext ActionResult.Failed(t(R.string.common_keine_verbindung))
        val c = withSession(partner, groupScoped = true) { s, api ->
            api.createVoucher(
                s.token, s.groupId,
                BonBonCreateVoucherRequest(
                    title = draft.title.trim(),
                    description = draft.description.trim().ifEmpty { null },
                    emoji = draft.emoji,
                    theme = draft.theme.wire,
                    validUntil = draft.validUntil,
                    toUserId = s.partnerUserId
                )
            )
        }
        when (c) {
            is CallOutcome.NoSession -> ActionResult.Failed(describe(c.outcome))
            is CallOutcome.Done -> when (val r = c.result) {
                is BonBonResult.Ok -> {
                    applyLock.withLock { epoch++; etag = null } // die Antwort enthält nur die id: Liste neu laden
                    refreshSafely(partner)
                    ActionResult.Done
                }
                is BonBonResult.Rejected -> ActionResult.Failed(r.message)
                is BonBonResult.Failure -> {
                    // Timeout o. ä.: der Gutschein kann trotzdem angelegt sein.
                    applyLock.withLock { epoch++; etag = null }
                    refreshSafely(partner)
                    ActionResult.Unsure(t(R.string.voucher_unklar_ob_der_gutschein_angelegt))
                }
                else -> ActionResult.Failed(failureText(c.result))
            }
        }
    }

    // ---------- Web-Zugang ("Konto aktivieren") ----------

    suspend fun webAccount(partner: PartnerResponse): WebAccountResult {
        if (!isOnline()) return WebAccountResult.Failed(t(R.string.common_keine_verbindung))
        return when (val c = withSession(partner) { s, api -> api.me(s.token) }) {
            is CallOutcome.NoSession ->
                if (c.outcome == SessionOutcome.NotConfigured) WebAccountResult.NotConfigured else WebAccountResult.Failed(describe(c.outcome))
            is CallOutcome.Done -> when (val r = c.result) {
                is BonBonResult.Ok -> WebAccountResult.Loaded(WebAccountState(r.value.email != null, r.value.email, c.session.baseUrl))
                else -> WebAccountResult.Failed(failureText(r))
            }
        }
    }

    /**
     * Setzt E-Mail und Passwort am BonBon-Konto, damit man sich zusätzlich im Browser anmelden kann (derselbe
     * Datensatz, nichts wird umgehängt). Direkt davor wird bewusst frisch getauscht: Ein altes, womöglich
     * entwendetes Token soll so kein dauerhaftes Web-Login anlegen können. Das Passwort wird nie gespeichert.
     */
    suspend fun claim(partner: PartnerResponse, email: String, password: String): ClaimResult = withContext(NonCancellable) {
        if (!isOnline()) return@withContext ClaimResult.Failed(t(R.string.common_keine_verbindung))
        sessionLock.withLock { loadStored(); session }?.let { invalidate(it.token) }
        when (val c = withSession(partner) { s, api -> api.claim(s.token, email.trim(), password) }) {
            is CallOutcome.NoSession -> ClaimResult.Failed(describe(c.outcome))
            is CallOutcome.Done -> when (val r = c.result) {
                is BonBonResult.Ok -> ClaimResult.Done(r.value.email ?: email.trim(), c.session.baseUrl)
                is BonBonResult.RateLimited -> ClaimResult.Failed(t(R.string.voucher_zu_viele_versuche_warte_15))
                else -> ClaimResult.Failed(failureText(r))
            }
        }
    }

    private suspend fun conflict(partner: PartnerResponse): ActionResult {
        applyLock.withLock { epoch++; etag = null }
        refreshSafely(partner)
        return ActionResult.Conflict(t(R.string.voucher_das_geht_gerade_nicht_die))
    }

    private fun failureText(r: BonBonResult<*>): String = when (r) {
        is BonBonResult.RateLimited -> t(R.string.voucher_zu_viele_anfragen_versuch_es)
        BonBonResult.Unauthorized -> t(R.string.voucher_die_sitzung_ist_abgelaufen_versuch)
        is BonBonResult.Rejected -> r.message
        is BonBonResult.Failure -> r.message
        else -> t(R.string.voucher_unerwartete_antwort_von_bonbon)
    }

    private fun describe(o: SessionOutcome): String = when (o) {
        SessionOutcome.NotPaired -> t(R.string.voucher_verbinde_dich_zuerst_mit_deinem_2)
        SessionOutcome.NotConfigured -> t(R.string.voucher_gutscheine_sind_auf_diesem_server)
        is SessionOutcome.Waiting -> t(R.string.voucher_gutscheine_sind_gerade_nicht_erreich_2)
        is SessionOutcome.Failed -> o.message
        is SessionOutcome.Ready -> t(R.string.voucher_unerwarteter_zustand)
    }

    private companion object {
        const val ONE_DAY_MS = 24L * 60 * 60 * 1000
        const val BACKOFF_START_MS = 15_000L
        const val BACKOFF_MAX_MS = 600_000L
        const val LOGOUT_TIMEOUT_MS = 3_000L
        val POLL_STEPS_MS = longArrayOf(5_000L, 10_000L, 20_000L, 30_000L)
    }
}
