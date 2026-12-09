package de.nicgeon.couplesapp.quarrel

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.notify.NotifChannel
import de.nicgeon.couplesapp.notify.NotifOpen
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import de.nicgeon.couplesapp.widget.WidgetTarget
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Die sanfte Erinnerung am Ende einer Auszeit: Jedes Handy stellt sie selbst (der Server merkt sich die Auszeit nur, bis sie vorbei ist). Meine
 * eigene Auszeit und die der anderen Person haben je eine eigene Arbeit, damit „wieder bereit“ der einen die andere nicht mitnimmt; beide zeigen
 * dieselbe Mitteilung (dieselbe ID, eine ersetzt die andere). Der Text nennt keinen Namen und keinen Inhalt.
 */
object QuarrelReminder {
    internal const val WORK_MINE = "quarrel-pause-mine"
    internal const val WORK_PARTNER = "quarrel-pause-partner"
    internal const val NOTIFICATION_ID = 3901

    private fun name(mine: Boolean) = if (mine) WORK_MINE else WORK_PARTNER

    /** Stellt die Erinnerung auf [endsAt] (ersetzt eine frühere derselben Seite). */
    fun schedule(context: Context, mine: Boolean, endsAt: Instant, now: Instant = Instant.now()) {
        val delay = Duration.between(now, endsAt).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<QuarrelPauseWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        runCatching { WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(name(mine), ExistingWorkPolicy.REPLACE, request) }
    }

    /** Nimmt die Erinnerung zurück (die Auszeit endete früher). */
    fun cancel(context: Context, mine: Boolean) {
        runCatching { WorkManager.getInstance(context.applicationContext).cancelUniqueWork(name(mine)) }
    }

    /** Beim Abmelden: keine Erinnerung bleibt für die nächste Person auf dem Gerät. */
    fun cancelAll(context: Context) {
        cancel(context, true); cancel(context, false)
        runCatching { androidx.core.app.NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    /** Stellt die Erinnerungen nach dem Stand des Servers (Seite geöffnet, Meldung verpasst); nimmt nichts zurück, was schon fällig ist. */
    fun sync(context: Context, o: QuarrelOverview, now: Instant = Instant.now()) {
        QuarrelLogic.endOf(o.myPause, now)?.let { schedule(context, true, it, now) }
        QuarrelLogic.endOf(o.partnerPause, now)?.let { schedule(context, false, it, now) }
    }
}

class QuarrelPauseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!NotifStore(ctx).loadPrefs().quarrel) return Result.success()
        Notifier.post(
            ctx, NotifChannel.REMINDER, QuarrelReminder.NOTIFICATION_ID, t(R.string.app_name), t(R.string.quarrel_reminder_text),
            open = NotifOpen.target(WidgetTarget.QUARREL)
        )
        return Result.success()
    }
}
