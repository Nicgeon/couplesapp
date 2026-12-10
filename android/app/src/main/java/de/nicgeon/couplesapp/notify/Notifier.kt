package de.nicgeon.couplesapp.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.nicgeon.couplesapp.MainActivity
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Merkt, ob die App gerade sichtbar ist - dann braucht es keine Mitteilung, man sieht es ja live. */
object AppForeground {
    @Volatile
    var visible: Boolean = false
}

enum class NotifChannel(val id: String, @androidx.annotation.StringRes val labelRes: Int, @androidx.annotation.StringRes val descriptionRes: Int) {
    REMINDER("reminders", R.string.notify_erinnerungen, R.string.notify_streak_haustier_und_jahrestag),
    PARTNER("partner", R.string.notify_von_deinem_partner, R.string.notify_stimmung_quiz_und_gutscheine),
    VOUCHERS("vouchers", R.string.common_gutscheine, R.string.notify_live_meldungen_zu_gutscheinen),
    /** Umarmungen: der Partner wartet auf dich. Eigener, auffälliger Kanal (Heads-up und zwei deutliche Herzschläge als Vibration, kein Licht). */
    HUG("hug", R.string.notify_hug_channel, R.string.notify_hug_channel_desc)
}

val NotifChannel.label: String get() = t(labelRes)
val NotifChannel.description: String get() = t(descriptionRes)

/** Zwei Herzschläge, dann Pause, noch zwei: deutlich, aber ohne Dauerton. */
private val HUG_VIBRATION = longArrayOf(0, 90, 130, 90, 600, 90, 130, 90)

/**
 * Wohin Tippen auf eine Mitteilung führt: eine feste Aktion der App ([action], siehe `MainActivity.handleIntent`) oder ein Ziel der Seiten
 * ([target], siehe `WidgetTarget`; es öffnet die Seite, auch wenn die App schon im Hintergrund läuft). Ohne Angabe öffnet die App wie gewohnt.
 */
data class NotifOpen(val action: String? = null, val target: String? = null) {
    companion object {
        fun action(action: String) = NotifOpen(action = action)
        fun target(target: String) = NotifOpen(target = target)
    }
}

object Notifier {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        NotifChannel.entries.forEach {
            val importance = if (it == NotifChannel.HUG) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            manager.createNotificationChannel(NotificationChannel(it.id, it.label, importance).apply {
                description = it.description
                if (it == NotifChannel.HUG) { enableVibration(true); vibrationPattern = HUG_VIBRATION; enableLights(false) }
            })
        }
    }

    /** Ab Android 13 muss die Berechtigung erteilt sein; davor genügt der Systemschalter der App. */
    fun canPost(context: Context): Boolean {
        val permission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permission && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    // Die Berechtigung prüft canPost() gleich zu Beginn (Lint erkennt das nicht), ein SecurityException fängt runCatching ab
    @android.annotation.SuppressLint("MissingPermission")
    fun post(
        context: Context, channel: NotifChannel, id: Int, title: String, text: String,
        publicText: String? = null, open: NotifOpen? = null, publicTitle: String = title,
        /** > 0: die Meldung verschwindet nach dieser Zeit von selbst (z. B. wenn die Einladung abläuft) */
        timeoutMs: Long = 0, /** Beschriftung einer Schaltfläche in der Meldung, die die App wie ein Tippen öffnet (z. B. „Mitmachen“) */ actionLabel: String? = null,
        /** Ohne [publicText]: die Meldung ausdrücklich auch im gesperrten Zustand ganz zeigen (Einstellung „Namen auf dem Sperrbildschirm“) */
        showOnLockScreen: Boolean = false,
        /** Ohne Ton und Vibration (etwa das Ende von „Zusammen offline“) */
        silent: Boolean = false,
        /** Darf auch während „Zusammen offline“ erscheinen (nur die Mitteilungen der Offline-Zeit selbst) */
        duringOffline: Boolean = false
    ) {
        if (!canPost(context)) return
        // „Zusammen offline“ (Roadmap Punkt 29): Während der Zeit ruhen alle Mitteilungen der App auf diesem Handy
        if (!duringOffline && de.nicgeon.couplesapp.offline.OfflineQuiet.holds(context)) return
        ensureChannels(context)
        val intent = open?.target?.let { de.nicgeon.couplesapp.widget.targetIntent(context, it) }
            ?: Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { open?.action?.let { action = it } }
        val tap = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .apply {
                if (channel == NotifChannel.HUG) { priority = NotificationCompat.PRIORITY_HIGH; setCategory(NotificationCompat.CATEGORY_MESSAGE) }
                if (timeoutMs > 0) setTimeoutAfter(timeoutMs)
                if (silent) setSilent(true)
                if (actionLabel != null) addAction(0, actionLabel, tap)
                // Sperrbildschirm: nur eine allgemeine Kurzfassung, Details erst nach dem Entsperren
                if (publicText != null) {
                    setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    setPublicVersion(
                        NotificationCompat.Builder(context, channel.id).setSmallIcon(R.drawable.ic_stat_notify)
                            .setContentTitle(publicTitle).setContentText(publicText).build()
                    )
                } else if (showOnLockScreen) {
                    setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                }
            }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
