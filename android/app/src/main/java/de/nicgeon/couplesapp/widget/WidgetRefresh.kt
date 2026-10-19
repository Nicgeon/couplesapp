package de.nicgeon.couplesapp.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.core.session.TokenRefresher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Hält den Datenstand der Widgets frisch: alle 30 Minuten (solange es überhaupt ein Widget gibt), nach Live-Meldungen, beim Verlassen
 * der App und beim Anlegen eines Widgets. Dazu kommt jede Nacht ein Durchgang ohne Netz, damit die Tage der Countdowns nach Mitternacht stimmen.
 */
object WidgetRefresh {
    private const val WORK_NOW = "widget_refresh_now"
    private const val WORK_PERIODIC = "widget_refresh_periodic"
    private const val WORK_DAY = "widget_day_change"
    private const val WORK_RENDER = "widget_render_later"

    /** Alle Arten von Widgets der App; jede aktualisiert alle ihre Exemplare. */
    fun allWidgets(): List<GlanceAppWidget> = listOf(MoodWidget(), StreakWidget(), PetWidget(), CountdownWidget(), QuestionWidget(), TouchWidget(), RoomWidget(), PointsWidget())

    /** Liegt irgendein Widget der App auf einem Startbildschirm? */
    fun hasWidgets(context: Context): Boolean = runCatching {
        val manager = AppWidgetManager.getInstance(context)
        manager.getInstalledProvidersForPackage(context.packageName, null).any { manager.getAppWidgetIds(it.provider).isNotEmpty() }
    }.getOrDefault(false)

    /** Neu laden, kurz verzögert: Mehrere Auslöser hintereinander (zwei Meldungen, App verlassen) werden zu einem Durchgang. */
    fun request(context: Context, delaySeconds: Long = 2) {
        val app = context.applicationContext
        if (!hasWidgets(app)) return
        runCatching {
            WorkManager.getInstance(app).enqueueUniqueWork(
                WORK_NOW, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<WidgetRefreshWorker>().setInitialDelay(delaySeconds, TimeUnit.SECONDS).build()
            )
        }
    }

    /** Plant den regelmäßigen Durchgang ein, solange es Widgets gibt, und räumt ihn weg, wenn das letzte entfernt wurde. */
    fun ensureScheduled(context: Context) {
        val app = context.applicationContext
        runCatching {
            val work = WorkManager.getInstance(app)
            if (hasWidgets(app)) {
                work.enqueueUniquePeriodicWork(WORK_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30, TimeUnit.MINUTES).build())
                scheduleDayChange(app)
            } else {
                work.cancelUniqueWork(WORK_PERIODIC)
                work.cancelUniqueWork(WORK_DAY)
            }
        }
    }

    /** Zeichnet die Widgets nach ein paar Sekunden aus dem gespeicherten Stand neu (etwa wenn eine Rückmeldung wieder verschwinden soll). */
    fun renderLater(context: Context, seconds: Long) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_RENDER, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<WidgetDayWorker>().setInitialDelay(seconds, TimeUnit.SECONDS).build()
            )
        }
    }

    /** Kurz nach Mitternacht (Ortszeit) neu zeichnen, ohne Netz: Die Tage rechnet das Widget selbst nach der Uhr des Geräts. */
    internal fun scheduleDayChange(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        val delay = delayUntilNextMidnight(now).plusMinutes(2)
        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_DAY, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<WidgetDayWorker>().setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS).build()
            )
        }
    }

    internal fun delayUntilNextMidnight(now: LocalDateTime): Duration = Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay())

    /** Holt alles beim Server, führt es mit dem bisherigen Stand zusammen und zeichnet die Widgets neu. Ohne Login bleiben sie leer. */
    suspend fun refreshNow(context: Context) {
        val app = context.applicationContext
        val store = WidgetStore(app)
        val session = SessionStore(app).load()
        val token = session.token
        if (token == null) {
            store.save(WidgetSnapshot())
            updateAllWidgets(app)
            return
        }
        val api = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL, refresher = { failed -> TokenRefresher.refresh(app, failed) })
        try {
            val partner = api.partnerStatus(token)
            // Kein Netz oder kein Partner: gar nicht erst sieben weitere Anfragen in Zeitüberschreitungen laufen lassen
            val fetch = if (partner !is PartnerStatus.Found) WidgetFetch(partner, null, null, null, null, null, null) else coroutineScope {
                val myMood = async { api.myMood(token) }
                val partnerMood = async { api.partnerMood(token) }
                val streak = async { api.streak(token) }
                val pet = async { api.getPet(token) }
                val countdowns = async { api.countdowns(token) }
                val daily = async { api.dailyQuestion(token) }
                val points = async { api.pointsSummary(token) }
                WidgetFetch(partner, myMood.await(), partnerMood.await(), streak.await(), pet.await(), countdowns.await(), daily.await(), points.await())
            }
            // Wurde man währenddessen abgemeldet, darf der Durchgang nichts vom alten Konto zurückschreiben
            if (SessionStore(app).load().token != null) store.update { mergeSnapshot(it, fetch, System.currentTimeMillis()) }
        } finally {
            api.close()
        }
        updateAllWidgets(app)
    }
}

/** Zeichnet alle Widgets aus dem gespeicherten Stand neu (kein Netz). */
suspend fun updateAllWidgets(context: Context) {
    for (widget in WidgetRefresh.allWidgets()) runCatching { widget.updateAll(context) }
}

class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { WidgetRefresh.refreshNow(applicationContext) }
        return Result.success()
    }
}

class WidgetDayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        updateAllWidgets(applicationContext)
        WidgetRefresh.scheduleDayChange(applicationContext)
        return Result.success()
    }
}
