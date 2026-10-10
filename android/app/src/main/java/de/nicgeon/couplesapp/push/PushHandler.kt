package de.nicgeon.couplesapp.push

import android.content.Context
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.notify.AppForeground
import de.nicgeon.couplesapp.notify.NotifChannel
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Gibt eingehende Meldungen an die offene App weiter, damit die Gutschein-Liste sofort nachlädt. */
object PushBus {
    private val flow = MutableSharedFlow<PushEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PushEvent> = flow.asSharedFlow()
    fun emit(event: PushEvent) {
        flow.tryEmit(event)
    }
}

object PushHandler {
    /** Tippen auf die Meldung öffnet die Gutscheine. */
    const val ACTION_OPEN_VOUCHERS = "de.nicgeon.couplesapp.action.OPEN_VOUCHERS"
    private const val ID_PUSH = 3001

    /**
     * Eine Meldung, die nicht von BonBon stammt (z. B. die „Test-Benachrichtigung“ der ntfy-App): Sie beweist, dass der
     * Zustellweg steht, deshalb immer eine kurze feste Meldung, auch bei offener App. Der Inhalt wird nicht angezeigt.
     */
    fun handleUnrecognized(context: Context) {
        Notifier.post(context, NotifChannel.VOUCHERS, ID_PUSH + 1, context.getString(R.string.app_name), context.getString(R.string.push_test_received))
    }

    /**
     * Verarbeitet eine Meldung von BonBon (egal ob UnifiedPush oder FCM). Ist die App offen, lädt sie die Liste
     * nach und zeigt nichts; sonst erscheint eine Mitteilung, deren Text nur aus dem Typ entsteht.
     * Die Nutzlast selbst wird nie geloggt.
     */
    suspend fun handle(context: Context, event: PushEvent) {
        PushBus.emit(event)
        // Der Zustellweg ist eine eigene, ausdrückliche Wahl: Er hängt nicht am Schalter der lokalen Erinnerungen.
        // Es braucht nur die Android-Erlaubnis (prüft Notifier.post).
        val store = NotifStore(context.applicationContext)
        if (AppForeground.visible) return
        if (!store.markPushSeen(event.key)) return
        val text = context.getString(event.type?.text ?: R.string.push_voucher_unknown)
        Notifier.post(
            context, NotifChannel.VOUCHERS, ID_PUSH, context.getString(R.string.app_name), text,
            publicText = context.getString(R.string.push_voucher_public), openAction = ACTION_OPEN_VOUCHERS
        )
    }
}
