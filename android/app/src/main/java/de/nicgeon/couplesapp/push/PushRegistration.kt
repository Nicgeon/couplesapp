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
    /** Der Zustellweg ist bei BonBon eingetragen (letzter Abgleich erfolgreich) */
    val registered: Boolean = false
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
        val calls = backends.map { if (body == null) it.unregister(deviceId) else it.register(body) }

        if (calls.any { it is PushCall.Transient }) return PushSyncResult.Retry
        val rejected = calls.filterIsInstance<PushCall.Rejected>()
        val anyOk = calls.any { it == PushCall.Ok }
        if (rejected.isNotEmpty()) {
            // FCM bietet nicht jeder Dienst an. Nur wenn kein Dienst Google kann, die Auswahl zurücksetzen.
            val fcmMissing = rejected.filter { it.message.isFcmUnavailable() }
            if (fcmMissing.size == rejected.size && !anyOk && prefs.provider == PushProvider.FCM) {
                val msg = t(R.string.push_dieser_server_bietet_google_meldunge)
                store.savePush(store.loadPush().copy(provider = PushProvider.OFF, fcmToken = null, notice = msg, registered = false))
                return PushSyncResult.Gave(msg)
            }
            val real = rejected.firstOrNull { !it.message.isFcmUnavailable() }
            if (real != null || anyOk.not()) {
                val msg = real?.message ?: rejected.first().message
                store.savePush(store.loadPush().copy(registered = false, notice = msg))
                return PushSyncResult.Gave(msg)
            }
        }
        // „Angemeldet“ nur, wenn kein Dienst etwas abgelehnt hat und mindestens einer es bestätigt hat (sonst läuft die
        // lokale Prüfung als Rückfall weiter)
        val registered = body != null && anyOk && rejected.none { !it.message.isFcmUnavailable() }
        if (prefs.registered != registered || prefs.notice != null) store.savePush(store.loadPush().copy(registered = registered, notice = null))
        return PushSyncResult.Done
    }
}
