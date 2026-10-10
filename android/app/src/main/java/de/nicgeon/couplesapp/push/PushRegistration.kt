package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.voucher.BonBonPushKeys
import de.nicgeon.couplesapp.voucher.BonBonPushRegistration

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

/**
 * Hält den Zustellweg bei BonBon passend zur Einstellung. Alles ist idempotent: Es ist billig und richtig,
 * [sync] bei jedem Start, neuem Token/Endpoint und geänderter Einstellung aufzurufen.
 */
class PushRegistration(
    private val store: PushPrefsStore,
    private val backend: PushBackend,
    private val newId: () -> String = ::newDeviceId
) {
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
        // Ohne Ziel (aus, Verteil-App abgemeldet, noch kein Token): den Eintrag bei BonBon entfernen
        val call = if (body == null) backend.unregister(deviceId) else backend.register(body)
        return when (call) {
            PushCall.Ok -> {
                if (prefs.registered != (body != null)) store.savePush(store.loadPush().copy(registered = body != null))
                PushSyncResult.Done
            }
            PushCall.NoSession -> PushSyncResult.Done
            is PushCall.Transient -> PushSyncResult.Retry
            is PushCall.Rejected -> {
                if (call.message.contains(FCM_UNAVAILABLE_ERROR)) {
                    // Nicht endlos wiederholen: Auswahl zurücksetzen und erklären
                    val msg = "Dieser Server bietet Google-Meldungen (FCM) nicht an."
                    store.savePush(store.loadPush().copy(provider = PushProvider.OFF, fcmToken = null, notice = msg, registered = false))
                    PushSyncResult.Gave(msg)
                } else {
                    PushSyncResult.Gave(call.message)
                }
            }
        }
    }
}
