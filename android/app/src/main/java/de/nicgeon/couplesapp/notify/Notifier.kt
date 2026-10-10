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

/** Merkt, ob die App gerade sichtbar ist - dann braucht es keine Mitteilung, man sieht es ja live. */
object AppForeground {
    @Volatile
    var visible: Boolean = false
}

enum class NotifChannel(val id: String, val label: String, val description: String) {
    REMINDER("reminders", "Erinnerungen", "Streak, Haustier und Jahrestag"),
    PARTNER("partner", "Von deinem Partner", "Stimmung, Quiz und Gutscheine"),
    VOUCHERS("vouchers", "Gutscheine", "Live-Meldungen zu Gutscheinen")
}

object Notifier {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        NotifChannel.entries.forEach {
            manager.createNotificationChannel(NotificationChannel(it.id, it.label, NotificationManager.IMPORTANCE_DEFAULT).apply { description = it.description })
        }
    }

    /** Ab Android 13 muss die Berechtigung erteilt sein; davor genügt der Systemschalter der App. */
    fun canPost(context: Context): Boolean {
        val permission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permission && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun post(
        context: Context, channel: NotifChannel, id: Int, title: String, text: String,
        publicText: String? = null, openAction: String? = null
    ) {
        if (!canPost(context)) return
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { openAction?.let { action = it } },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_lightbulb)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .apply {
                // Sperrbildschirm: nur eine allgemeine Kurzfassung, Details erst nach dem Entsperren
                if (publicText != null) {
                    setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    setPublicVersion(
                        NotificationCompat.Builder(context, channel.id).setSmallIcon(R.drawable.ic_lightbulb)
                            .setContentTitle(title).setContentText(publicText).build()
                    )
                }
            }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
