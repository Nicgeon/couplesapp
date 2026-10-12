package de.nicgeon.couplesapp.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import de.nicgeon.couplesapp.notify.NotifStore
import kotlinx.coroutines.launch
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/**
 * Empfängt Meldungen der gewählten UnifiedPush-Verteil-App. Mit Schlüsselsatz entschlüsselt die Bibliothek
 * selbst; die Nutzlast kommt dann bereits im Klartext an. Endpoint und Schlüssel sind Geheimnisse und werden nie geloggt.
 */
class UnifiedPushService : PushService() {
    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        val ctx = applicationContext
        PushManager.scope.launch {
            // Schlüssel im base64url-Format der Bibliothek; BonBon verschlüsselt damit nach RFC 8291
            PushManager.onUnifiedPushEndpoint(ctx, endpoint.url, endpoint.pubKeySet?.pubKey, endpoint.pubKeySet?.auth)
        }
    }

    override fun onMessage(message: PushMessage, instance: String) {
        val ctx = applicationContext
        PushManager.scope.launch {
            if (NotifStore(ctx).loadPush().provider != PushProvider.UNIFIEDPUSH) return@launch
            val event = PushPayload.parse(message.content)
            if (event != null) PushHandler.handle(ctx, event) else PushHandler.handleUnrecognized(ctx)
        }
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        val ctx = applicationContext
        PushManager.scope.launch {
            PushManager.onUnifiedPushGone(ctx, t(R.string.push_die_verteil_app_hat_die, reason.name.lowercase()))
        }
    }

    override fun onUnregistered(instance: String) {
        val ctx = applicationContext
        PushManager.scope.launch { PushManager.onUnifiedPushGone(ctx, t(R.string.push_die_verteil_app_hat_die_2)) }
    }
}

/** Empfängt FCM-Datennachrichten (Google-Weg, optional). Ohne gewählten Google-Weg tut der Dienst nichts. */
class FcmService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val ctx = applicationContext
        PushManager.scope.launch { PushManager.onFcmToken(ctx, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val ctx = applicationContext
        val data = message.data
        PushManager.scope.launch {
            if (NotifStore(ctx).loadPush().provider != PushProvider.FCM) return@launch
            val event = PushPayload.parse(data)
            if (event != null) PushHandler.handle(ctx, event) else PushHandler.handleUnrecognized(ctx)
        }
    }
}
