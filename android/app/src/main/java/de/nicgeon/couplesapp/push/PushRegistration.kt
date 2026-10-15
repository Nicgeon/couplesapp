package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.voucher.BonBonPushKeys
import de.nicgeon.couplesapp.voucher.BonBonPushRegistration
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/** Gespeicherter Stand der Push-Einstellung auf diesem Gerät. */
data class PushPrefs(
    val provider: PushProvider = PushProvider.OFF,
    val deviceId: String? = null,
    val upEndpoint: String? = null,
    val upPubKey: String? = null,
    val upAuth: String? = null,
    val fcmToken: String? = null,
    /** Hinweis für die Einstellungsseite, z. B. wenn der Server FCM nicht anbietet */
    val notice: String? = null,
    /** Der Zustellweg ist beim Couples-Backend eingetragen (letzter Abgleich erfolgreich): Stimmung, Quiz, Haustier, Jahrestag … kommen live */
    val registered: Boolean = false,
    /** Der Zustellweg ist bei BonBon eingetragen: Gutschein-Meldungen kommen live. Getrennt, weil beide Dienste einzeln ausfallen können. */
    val registeredVouchers: Boolean = false
)

interface PushPrefsStore {
    suspend fun loadPush(): PushPrefs
    suspend fun savePush(prefs: PushPrefs)
}

/** Ergebnis eines Aufrufs bei BonBon, auf das Wesentliche reduziert. */
sealed interface PushCall {
    object Ok : PushCall
    /** Dauerhaft abgelehnt (400): nicht wiederholen */
    data class Rejected(val message: String) : PushCall
    /** Netz, Server, Rate-Limit oder abgelaufene Sitzung: später erneut versuchen */
    data class Transient(val message: String) : PushCall
    /** Keine Sitzung möglich (nicht verknüpft, Gutscheine nicht eingerichtet): nichts zu tun */
    object NoSession : PushCall
}

interface PushBackend {
    /** Der Hauptdienst (das Couples-Backend): Nur er entscheidet, ob der Google-Weg gilt und ob [PushPrefs.registered] stimmt. */
    val primary: Boolean get() = false
    suspend fun register(body: BonBonPushRegistration): PushCall
    suspend fun unregister(deviceId: String): PushCall
}

sealed interface PushSyncResult {
    object Done : PushSyncResult
    object Retry : PushSyncResult
    /** Dauerhaft nicht möglich; die Einstellung wurde zurückgesetzt, [message] erklärt warum */
    data class Gave(val message: String) : PushSyncResult
}

const val FCM_UNAVAILABLE_ERROR = "FCM ist auf diesem Server nicht eingerichtet."
const val FCM_UNAVAILABLE_ERROR_EN = "FCM is not set up on this server."

/** Der Server antwortet je nach `Accept-Language` deutsch oder englisch. */
fun String.isFcmUnavailable(): Boolean = contains(FCM_UNAVAILABLE_ERROR) || contains(FCM_UNAVAILABLE_ERROR_EN)

/**
 * Hält den Zustellweg bei allen Diensten passend zur Einstellung (BonBon für Gutscheine, das Couples-Backend für alles
 * andere). Alles ist idempotent: Es ist billig und richtig, [sync] bei jedem Start, neuem Token/Endpoint und geänderter
 * Einstellung aufzurufen.
 */
class PushRegistration(
    private val store: PushPrefsStore,
    private val backends: List<PushBackend>,
    private val newId: () -> String = ::newDeviceId
) {
    constructor(store: PushPrefsStore, backend: PushBackend, newId: () -> String = ::newDeviceId) : this(store, listOf(backend), newId)

    suspend fun deviceId(): String {
        val prefs = store.loadPush()
        prefs.deviceId?.takeIf { isValidDeviceId(it) }?.let { return it }
        val id = newId().also { check(isValidDeviceId(it)) }
        store.savePush(prefs.copy(deviceId = id))
        return id
    }

    suspend fun sync(): PushSyncResult {
        val prefs = store.loadPush()
        val deviceId = deviceId()
        val body: BonBonPushRegistration? = when (prefs.provider) {
            PushProvider.OFF -> null
            PushProvider.UNIFIEDPUSH -> prefs.upEndpoint?.let { url ->
                val keys = if (prefs.upPubKey != null && prefs.upAuth != null) BonBonPushKeys(prefs.upPubKey, prefs.upAuth) else null
                BonBonPushRegistration("unifiedpush", url, deviceId, keys)
            }
            PushProvider.FCM -> prefs.fcmToken?.let { BonBonPushRegistration("fcm", it, deviceId) }
        }
        // Ohne Ziel (aus, Verteil-App abgemeldet, noch kein Token): die Einträge bei den Diensten entfernen
        val results = backends.map { it to (if (body == null) it.unregister(deviceId) else it.register(body)) }

        if (results.any { it.second is PushCall.Transient }) return PushSyncResult.Retry
        val rejected = results.filter { it.second is PushCall.Rejected }
        fun message(r: Pair<PushBackend, PushCall>) = (r.second as PushCall.Rejected).message
        fun ok(r: Pair<PushBackend, PushCall>) = r.second == PushCall.Ok
        val primary = results.firstOrNull { it.first.primary }

        // Der Google-Weg gilt nur, wenn der Hauptdienst ihn kann: Meldungen zu Stimmung, Quiz und Haustier kommen von dort.
        // Ohne Hauptdienst (nur BonBon im Spiel) gilt: wenn keiner Google kann.
        if (prefs.provider == PushProvider.FCM && body != null) {
            val fcmMissing = if (primary != null) primary.second.let { it is PushCall.Rejected && it.message.isFcmUnavailable() }
            else rejected.isNotEmpty() && rejected.all { message(it).isFcmUnavailable() } && results.none { ok(it) }
            if (fcmMissing) {
                // Was ein anderer Dienst schon angenommen hat, wieder abmelden, sonst käme dort weiter etwas an
                results.filter { ok(it) }.forEach { runCatching { it.first.unregister(deviceId) } }
                val msg = t(R.string.push_dieser_server_bietet_google_meldunge)
                store.savePush(store.loadPush().copy(provider = PushProvider.OFF, fcmToken = null, notice = msg, registered = false, registeredVouchers = false))
                return PushSyncResult.Gave(msg)
            }
        }

        // „Angemeldet“ je Dienst, sonst läuft die lokale Prüfung als Rückfall weiter: der Hauptdienst steht für alles außer Gutscheinen,
        // BonBon für Gutscheine. Ohne Hauptdienst (z. B. nur ein Dienst) zählt ein bestätigter Dienst für beides.
        val real = rejected.firstOrNull { !message(it).isFcmUnavailable() }
        val anyOk = results.any { ok(it) }
        val registered: Boolean
        val vouchers: Boolean
        if (body == null) {
            registered = false; vouchers = false
        } else if (primary != null) {
            registered = ok(primary)
            vouchers = results.any { !it.first.primary && ok(it) }
        } else {
            registered = anyOk && real == null; vouchers = registered
        }
        // Eine echte Ablehnung (oder nur Ablehnungen und nichts bestätigt) meldet die Seite als Hinweis
        val failure = (real ?: rejected.firstOrNull().takeIf { !anyOk })?.let { message(it) }
        val current = store.loadPush()
        if (failure != null) {
            store.savePush(current.copy(registered = registered, registeredVouchers = vouchers, notice = failure))
            return PushSyncResult.Gave(failure)
        }
        if (current.registered != registered || current.registeredVouchers != vouchers || current.notice != null) {
            store.savePush(current.copy(registered = registered, registeredVouchers = vouchers, notice = null))
        }
        return PushSyncResult.Done
    }
}
