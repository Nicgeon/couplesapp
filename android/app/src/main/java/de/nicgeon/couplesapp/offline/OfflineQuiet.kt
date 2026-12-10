package de.nicgeon.couplesapp.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.notify.NotifChannel
import de.nicgeon.couplesapp.notify.NotifOpen
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import de.nicgeon.couplesapp.widget.WidgetTarget
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Die Ruhe während „Zusammen offline“ auf diesem Handy (Roadmap Punkt 29): Bis [until] zeigt die App keine Mitteilungen (außer denen der
 * Offline-Zeit), lokale Erinnerungen warten, bis die Zeit um ist. Liegt in einer kleinen SharedPreferences-Datei, weil `Notifier.post` und die
 * Arbeiter sie ohne Warten lesen müssen. Am Ende zeigt jedes Handy selbst eine stille Mitteilung („60 Minuten zusammen offline. Schön war’s.“).
 */
object OfflineQuiet {
    private const val FILE = "offline_quiet"
    private const val KEY_UNTIL = "until"
    private const val KEY_MINUTES = "minutes"
    private const val KEY_SEEN = "seen_done"
    internal const val WORK_END = "offline-end"
    internal const val NOTIFICATION_ID = 3951

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Ruhen die Mitteilungen gerade? */
    fun holds(context: Context, now: Instant = Instant.now()): Boolean =
        runCatching { prefs(context).getLong(KEY_UNTIL, 0L) > now.toEpochMilli() }.getOrDefault(false)

    /** Ende der Ruhe, solange sie gilt. */
    fun until(context: Context, now: Instant = Instant.now()): Instant? =
        runCatching { prefs(context).getLong(KEY_UNTIL, 0L) }.getOrDefault(0L).takeIf { it > now.toEpochMilli() }?.let { Instant.ofEpochMilli(it) }

    /** Die Zeit läuft bis [endsAt] ([minutes] gewählt): Ruhe an, die Mitteilung am Ende stellen. */
    fun start(context: Context, endsAt: Instant, minutes: Int, now: Instant = Instant.now()) {
        if (!endsAt.isAfter(now)) return
        val same = runCatching { prefs(context).getLong(KEY_UNTIL, 0L) }.getOrDefault(0L) == endsAt.toEpochMilli()
        prefs(context).edit().putLong(KEY_UNTIL, endsAt.toEpochMilli()).putInt(KEY_MINUTES, minutes).apply()
        if (same) return
        val delay = Duration.between(now, endsAt).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<OfflineEndWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_MINUTES to minutes)).build()
        runCatching { WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(WORK_END, ExistingWorkPolicy.REPLACE, request) }
    }

    /** Die Zeit endete früher (oder wurde gelöscht): Ruhe aus, keine Mitteilung am Ende. */
    fun stop(context: Context) {
        prefs(context).edit().remove(KEY_UNTIL).apply()
        runCatching { WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_END) }
        // Erinnerungen, die gewartet haben, holen jetzt nach
        de.nicgeon.couplesapp.notify.ReminderWorker.runOnce(context)
    }

    /** Nach dem Stand des Servers (Seite geöffnet, Meldung verpasst): läuft eine Zeit, Ruhe und Mitteilung stellen; sonst beides zurücknehmen. */
    fun sync(context: Context, o: OfflineOverview, now: Instant = Instant.now()) {
        val run = OfflineLogic.runningNow(o, now)
        val end = OfflineLogic.endOf(run)
        if (run != null && end != null) start(context, end, run.minutes, now)
        else if (holds(context, now)) stop(context)
    }

    /** Die beendete Zeit, deren Karte „Danach“ schon weggetippt ist. */
    fun seenDone(context: Context): String? = runCatching { prefs(context).getString(KEY_SEEN, null) }.getOrNull()
    fun markDoneSeen(context: Context, id: String) { prefs(context).edit().putString(KEY_SEEN, id).apply() }

    /** Beim Abmelden: nichts bleibt für die nächste Person auf dem Gerät. */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        runCatching { WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_END) }
        runCatching { androidx.core.app.NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    /** Die stille Mitteilung am Ende (planmäßig) oder nach dem früheren Ende der anderen Person. */
    internal fun postEnd(context: Context, minutes: Int, early: Boolean) {
        val title = when {
            minutes <= 0 -> t(R.string.offline_title)
            early -> tPlural(R.plurals.offline_done_early_title, minutes)
            else -> tPlural(R.plurals.offline_done_title, minutes)
        }
        val text = t(if (early) R.string.offline_end_note_early else R.string.offline_end_note)
        Notifier.post(context, NotifChannel.REMINDER, NOTIFICATION_ID, title, text, open = NotifOpen.target(WidgetTarget.OFFLINE), silent = true, duringOffline = true)
    }
}

class OfflineEndWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val minutes = inputData.getInt("minutes", 0)
        ctx.getSharedPreferences("offline_quiet", Context.MODE_PRIVATE).edit().remove("until").apply()
        de.nicgeon.couplesapp.notify.ReminderWorker.runOnce(ctx)
        if (minutes > 0 && NotifStore(ctx).loadPrefs().offline) OfflineQuiet.postEnd(ctx, minutes, early = false)
        return Result.success()
    }
}
