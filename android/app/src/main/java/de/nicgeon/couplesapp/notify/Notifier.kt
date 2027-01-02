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
import de.nicgeon.couplesapp.core.i18n.tPlural
import android.graphics.Bitmap

/** Merkt, ob die App gerade sichtbar ist - dann braucht es keine Mitteilung, man sieht es ja live. */
object AppForeground {
    @Volatile
    var visible: Boolean = false
}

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
    /** Zusammenfassungen der Bündel: je Kanal eine feste ID. */
    private const val ID_SUMMARY = 7700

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
        // Kanäle früherer Fassungen (alles „von deinem Partner“ in einem) verschwinden aus den Einstellungen
        NotifChannel.RETIRED.forEach { id -> if (manager.getNotificationChannel(id) != null) runCatching { manager.deleteNotificationChannel(id) } }
    }

    /** Ab Android 13 muss die Berechtigung erteilt sein; davor genügt der Systemschalter der App. */
    fun canPost(context: Context): Boolean {
        val permission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permission && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Der Intent für Tippen und „Öffnen“: ein Ziel der Seiten oder eine feste Aktion der App, ohne Angabe die App wie gewohnt. */
    private fun openIntent(context: Context, open: NotifOpen?): Intent =
        open?.target?.let { de.nicgeon.couplesapp.widget.targetIntent(context, it) }
            ?: Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { open?.action?.let { action = it } }

    // Die Berechtigung prüft canPost() gleich zu Beginn (Lint erkennt das nicht), ein SecurityException fängt runCatching ab
    @android.annotation.SuppressLint("MissingPermission")
    fun post(
        context: Context, area: NotifArea, id: Int, title: CharSequence, text: String,
        publicText: String? = null, open: NotifOpen? = null, publicTitle: String = t(R.string.app_name),
        /** > 0: die Meldung verschwindet nach dieser Zeit von selbst (z. B. wenn die Einladung abläuft) */
        timeoutMs: Long = 0,
        /** Schaltflächen der Meldung (siehe [NotifLook.actionsOf]): direkt erwidern, füttern, öffnen, später */
        actions: List<NotifAction> = emptyList(),
        /** Ohne [publicText]: die Meldung ausdrücklich auch im gesperrten Zustand ganz zeigen (Einstellung „Namen auf dem Sperrbildschirm“) */
        showOnLockScreen: Boolean = false,
        /** Ohne Ton und Vibration (etwa das Ende von „Zusammen offline“) */
        silent: Boolean = false,
        /** Darf auch während „Zusammen offline“ erscheinen (nur die Mitteilungen der Offline-Zeit selbst) */
        duringOffline: Boolean = false,
        /** Der Text aufgeklappt (mehrere Zeilen); ohne Angabe derselbe wie [text] */
        bigText: String = text,
        /** Das kleine Bild rechts (siehe `NotifArt`) */
        largeIcon: Bitmap? = null,
        /** Das große Bild aufgeklappt (Stimmung, Berührung, Countdown) */
        bigPicture: Bitmap? = null,
        /** Wohin die Meldung gehört; ohne Angabe der Kanal des Bereichs */
        channel: NotifChannel = area.channel
    ) {
        if (!canPost(context)) return
        // „Zusammen offline“ (Roadmap Punkt 29): Während der Zeit ruhen alle Mitteilungen der App auf diesem Handy
        if (!duringOffline && de.nicgeon.couplesapp.offline.OfflineQuiet.holds(context)) return
        ensureChannels(context)
        val intent = openIntent(context, open)
        val tap = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val areaLabel = area.label.takeIf { it != 0 }?.let { t(it) }
        val notification = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(area.icon)
            .setColor(area.colorInt)
            .setContentTitle(title)
            .setContentText(text.takeIf { it.isNotEmpty() })
            .setContentIntent(tap)
            .setDeleteIntent(NotifActionReceiver.dismissedIntent(context, id, channel))
            .setAutoCancel(true)
            .setGroup(groupOf(channel))
            .apply {
                if (areaLabel != null) setSubText(areaLabel)
                if (largeIcon != null) setLargeIcon(largeIcon)
                if (bigPicture != null) {
                    setStyle(NotificationCompat.BigPictureStyle().bigPicture(bigPicture).bigLargeIcon(null as Bitmap?).setSummaryText(bigText.takeIf { it.isNotEmpty() }))
                } else if (bigText.isNotEmpty()) {
                    setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
                }
                if (channel == NotifChannel.HUG) { priority = NotificationCompat.PRIORITY_HIGH; setCategory(NotificationCompat.CATEGORY_MESSAGE) }
                if (timeoutMs > 0) setTimeoutAfter(timeoutMs)
                if (silent) setSilent(true)
                actions.forEach { a ->
                    val pending = when (a.kind) {
                        NotifActionKind.OPEN -> tap
                        else -> NotifActionReceiver.actionIntent(context, a, id, area, open)
                    }
                    addAction(0, t(a.label), pending)
                }
                // Sperrbildschirm: nur eine allgemeine Kurzfassung mit Symbol und Farbe der Art, Details erst nach dem Entsperren
                if (publicText != null) {
                    setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    setPublicVersion(
                        NotificationCompat.Builder(context, channel.id).setSmallIcon(area.icon).setColor(area.colorInt)
                            .setContentTitle(publicTitle).setContentText(publicText).build()
                    )
                } else if (showOnLockScreen) {
                    setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                }
            }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
        refreshSummary(context, channel)
    }

    /**
     * Die laufende Mitteilung von „Zusammen offline“ (Roadmap Punkt 32): die Kerze in der Statusleiste und die Restzeit, die Android selbst
     * herunterzählt. Still, ein Tipp öffnet die Seite und lässt sie stehen; am Ende räumt Android sie weg. Eigene Gruppe, damit sie nie mit anderen
     * Meldungen gebündelt wird.
     */
    @android.annotation.SuppressLint("MissingPermission")
    fun postOfflineRunning(context: Context, id: Int, until: java.time.Instant, now: java.time.Instant = java.time.Instant.now()) {
        val left = java.time.Duration.between(now, until).toMillis()
        if (left <= 0 || !canPost(context)) return
        ensureChannels(context)
        val area = NotifArea.OFFLINE
        val clock = java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(de.nicgeon.couplesapp.core.i18n.AppLocale.locale())
            .format(until.atZone(java.time.ZoneId.systemDefault()))
        val tap = PendingIntent.getActivity(
            context, id, openIntent(context, NotifOpen.target(de.nicgeon.couplesapp.widget.WidgetTarget.OFFLINE)), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        fun builder(title: String, text: String?) = NotificationCompat.Builder(context, area.channel.id)
            .setSmallIcon(area.icon).setColor(area.colorInt).setContentTitle(title).setContentText(text)
            .setWhen(until.toEpochMilli()).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        val notification = builder(t(R.string.offline_running_title), t(R.string.offline_running_until, clock))
            .setSubText(t(area.label))
            .setContentIntent(tap)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setGroup("couples.offline.running")
            .setSilent(true)
            .setTimeoutAfter(left)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(builder(t(R.string.app_name), t(area.publicText)).build())
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    /** Eine Meldung wegnehmen (nach einer Aktion) und das Bündel ihres Kanals nachziehen. */
    fun cancel(context: Context, id: Int, channel: NotifChannel?) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
        if (channel != null) refreshSummary(context, channel) else refreshSummaries(context)
    }

    private fun groupOf(channel: NotifChannel) = "couples.${channel.id}"

    /** Alle Bündel nachziehen (etwa beim Öffnen der App, nachdem man eine Meldung angetippt hat). */
    fun refreshSummaries(context: Context) {
        NotifChannel.entries.forEach { refreshSummary(context, it) }
    }

    /**
     * Meldungen desselben Kanals werden gebündelt („Spiele · 3 Meldungen“): ab zwei offenen eine Zusammenfassung, darunter keine. Die Zusammenfassung
     * selbst ist still; Ton und Vibration kommen von der einzelnen Meldung.
     */
    @android.annotation.SuppressLint("MissingPermission")
    fun refreshSummary(context: Context, channel: NotifChannel) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val summaryId = ID_SUMMARY + channel.ordinal
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val children = runCatching { manager.activeNotifications.filter { it.notification.group == groupOf(channel) && it.id != summaryId } }.getOrDefault(emptyList())
        if (children.size < 2) {
            runCatching { NotificationManagerCompat.from(context).cancel(summaryId) }
            return
        }
        if (!canPost(context)) return
        val area = NotifLook.summaryArea(channel)
        // Ein Tipp auf das zugeklappte Bündel führt dorthin, wohin seine neueste Meldung führt, nicht bloß auf die Startseite
        val open = children.maxByOrNull { it.notification.`when` }?.notification?.contentIntent
            ?: PendingIntent.getActivity(context, summaryId, openIntent(context, null), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val summary = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(area.icon)
            .setColor(area.colorInt)
            .setContentTitle(channel.label)
            .setContentText(tPlural(R.plurals.notif_bundle_count, children.size))
            .setSubText(channel.label)
            .setGroup(groupOf(channel))
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(context, channel.id).setSmallIcon(area.icon).setColor(area.colorInt)
                .setContentTitle(t(R.string.app_name)).setContentText(tPlural(R.plurals.notif_bundle_count, children.size)).build())
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(summaryId, summary) }
    }
}
