package de.nicgeon.couplesapp.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.core.session.TokenRefresher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Schaltflächen einer Mitteilung, die ohne die App wirken (Roadmap Punkt 30): „Kuss zurück“, „Zurückstupsen“, „Ich denk an dich“ und „Füttern“,
 * dazu „Später“ (räumt die Meldung weg) und das Wegwischen (zieht das Bündel nach). Nur die App selbst kann ihn auslösen (nicht exportiert).
 * Ein Empfänger darf nur etwa zehn Sekunden arbeiten: Die Anfrage bekommt acht, danach steht „Hat nicht geklappt“ in der Meldung.
 */
class NotifActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val area = intent.getStringExtra(EXTRA_AREA)?.let { name -> NotifArea.entries.firstOrNull { it.name == name } }
        when (intent.action) {
            ACTION_DISMISSED -> {
                val channel = intent.getStringExtra(EXTRA_CHANNEL)?.let { cid -> NotifChannel.entries.firstOrNull { it.id == cid } }
                channel?.let { Notifier.refreshSummary(app, it) }
                return
            }
            ACTION_LATER -> {
                Notifier.cancel(app, id, area?.channel)
                return
            }
        }
        if (area == null) return
        val open = NotifOpen(action = intent.getStringExtra(EXTRA_OPEN_ACTION), target = intent.getStringExtra(EXTRA_OPEN_TARGET))
        val touch = intent.getStringExtra(EXTRA_TOUCH)?.takeIf { it in NotifLook.TOUCH_BACK }
        val feed = intent.action == ACTION_FEED
        if (!feed && touch == null) return
        // Gleich sichtbar machen, dass es unterwegs ist (und ein zweites Tippen verhindern: die Schaltflächen sind dann weg)
        Notifier.post(app, area, id, t(R.string.notif_sending), "", open = open, silent = true)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val done = withTimeoutOrNull(BUDGET_MS) { if (feed) feed(app, intent.getStringExtra(EXTRA_PET)) else sendTouch(app, touch!!) }
                if (done != null) {
                    Notifier.post(app, area, id, done, "", open = open, silent = true, timeoutMs = CONFIRM_MS)
                    de.nicgeon.couplesapp.widget.WidgetRefresh.request(app)
                } else {
                    Notifier.post(app, area, id, t(R.string.notif_action_failed), t(R.string.notif_action_failed_hint), open = open, silent = true)
                }
            } finally {
                pending.finish()
            }
        }
    }

    /** Sendet die Berührung; der Titel der Bestätigung oder null bei einem Fehler. */
    private suspend fun sendTouch(app: Context, kind: String): String? {
        val ok = withApi(app) { api, token -> api.sendTouch(token, kind).isSuccess } == true
        if (!ok) return null
        return t(when (kind) {
            "kiss" -> R.string.notif_sent_kiss
            "nudge" -> R.string.notif_sent_nudge
            else -> R.string.notif_sent_think
        })
    }

    /** Füttert das Haustier der Meldung ([petId]; ohne Kennung das erste) und legt den neuen Stand in den Zwischenspeicher; der Titel der Bestätigung oder null. */
    private suspend fun feed(app: Context, petId: String?): String? {
        val pet = withApi(app) { api, token -> api.feedPet(token, petId).getOrNull() } ?: return null
        runCatching { AppDatabase.getInstance(app).petDao().save(pet) }
        return pet.name.trim().takeIf { it.isNotEmpty() }?.let { t(R.string.notif_fed_named, it) } ?: t(R.string.notif_fed)
    }

    private suspend fun <T> withApi(app: Context, block: suspend (ApiClient, String) -> T): T? {
        val session = SessionStore(app).load()
        val token = session.token ?: return null
        val api = ApiClient(session.serverUrl ?: return null, refresher = { failed -> TokenRefresher.refresh(app, failed) })
        return try { block(api, token) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null } finally { api.close() }
    }

    companion object {
        private const val ACTION_TOUCH = "de.nicgeon.couplesapp.notif.TOUCH"
        private const val ACTION_FEED = "de.nicgeon.couplesapp.notif.FEED"
        private const val ACTION_LATER = "de.nicgeon.couplesapp.notif.LATER"
        private const val ACTION_DISMISSED = "de.nicgeon.couplesapp.notif.DISMISSED"
        private const val EXTRA_ID = "id"
        private const val EXTRA_AREA = "area"
        private const val EXTRA_CHANNEL = "channel"
        private const val EXTRA_TOUCH = "touch"
        private const val EXTRA_PET = "pet"
        private const val EXTRA_OPEN_ACTION = "openAction"
        private const val EXTRA_OPEN_TARGET = "openTarget"
        private const val BUDGET_MS = 8_000L
        /** So lange bleibt die Bestätigung („Kuss zurück geschickt“) stehen. */
        private const val CONFIRM_MS = 6_000L

        /** Die Schaltfläche einer direkten Aktion ([NotifActionKind.SEND_TOUCH], [NotifActionKind.FEED], [NotifActionKind.LATER]). */
        fun actionIntent(context: Context, action: NotifAction, id: Int, area: NotifArea, open: NotifOpen?): PendingIntent {
            val intent = Intent(context, NotifActionReceiver::class.java).apply {
                this.action = when (action.kind) {
                    NotifActionKind.FEED -> ACTION_FEED
                    NotifActionKind.LATER -> ACTION_LATER
                    else -> ACTION_TOUCH
                }
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_AREA, area.name)
                action.touch?.let { putExtra(EXTRA_TOUCH, it) }
                action.petId?.let { putExtra(EXTRA_PET, it) }
                open?.action?.let { putExtra(EXTRA_OPEN_ACTION, it) }
                open?.target?.let { putExtra(EXTRA_OPEN_TARGET, it) }
            }
            return PendingIntent.getBroadcast(context, id * 8 + action.kind.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        /** Wird die Meldung weggewischt, zieht der Empfänger das Bündel ihres Kanals nach (eine Zusammenfassung mit nur noch einer Meldung entfällt). */
        fun dismissedIntent(context: Context, id: Int, channel: NotifChannel): PendingIntent {
            val intent = Intent(context, NotifActionReceiver::class.java).apply {
                action = ACTION_DISMISSED
                putExtra(EXTRA_ID, id)
                putExtra(EXTRA_CHANNEL, channel.id)
            }
            return PendingIntent.getBroadcast(context, id * 8 + 7, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
