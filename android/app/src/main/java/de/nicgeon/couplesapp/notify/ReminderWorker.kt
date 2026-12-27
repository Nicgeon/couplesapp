package de.nicgeon.couplesapp.notify

import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.core.i18n.tPlural
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.mood.moodLabelFor
import de.nicgeon.couplesapp.push.PushHandler
import de.nicgeon.couplesapp.widget.WidgetTarget
import de.nicgeon.couplesapp.voucher.BonBonApiClient
import de.nicgeon.couplesapp.voucher.BonBonResult
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private const val WORK_NAME = "notification-check"
private const val ID_STREAK = 1001
private const val ID_PET = 1002
private const val ID_ANNIVERSARY = 1003
private const val ID_MOOD = 2001
private const val ID_QUIZ = 2002
private const val ID_VOUCHER = 2003
private const val PET_LOW = 30
private const val PET_REPEAT_MS = 12L * 60 * 60 * 1000

/**
 * Prüft regelmäßig (Android erlaubt mindestens alle 15 Minuten, oft seltener), ob es etwas zu melden gibt, und
 * zeigt lokale Mitteilungen. Kein Firebase: Meldungen können sich daher um einige Minuten verspäten.
 * Nachts (22 bis 8 Uhr) wird nichts gemeldet; Änderungen kommen dann am Morgen. Ist die App offen, wird der
 * Stand nur still nachgezogen.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = NotifStore(ctx)
        val prefs = store.loadPrefs()
        if (!prefs.enabled) return Result.success()
        val session = SessionStore(ctx).load()
        val token = session.token ?: return Result.success()
        val api = ApiClient(session.serverUrl ?: return Result.success(), refresher = { failed -> de.nicgeon.couplesapp.core.session.TokenRefresher.refresh(ctx, failed) })

        val now = LocalDateTime.now()
        if (now.hour < 8 || now.hour >= 22) return Result.success()
        // „Zusammen offline“: Erinnerungen warten, bis die Zeit um ist (der Stand bleibt unverändert, der nächste Lauf holt nach)
        if (de.nicgeon.couplesapp.offline.OfflineQuiet.holds(ctx)) return Result.success()
        val silent = AppForeground.visible
        var state = store.loadState()
        fun emit(area: NotifArea, id: Int, title: String, text: String, open: NotifOpen) {
            if (!silent) Notifier.post(ctx, area, id, title, text, open = open)
        }

        val partner = (api.partnerStatus(token) as? PartnerStatus.Found)?.partner ?: return Result.success()
        val name = partner.shownName()

        // Ist der Live-Zustellweg bei den Diensten angemeldet, kommen Stimmung, Quiz und Gutscheine live (Doppelmeldungen vermeiden)
        val pushPrefs = store.loadPush()
        val pushOn = pushPrefs.provider != de.nicgeon.couplesapp.push.PushProvider.OFF && pushPrefs.registered
        // Gutscheine melden sich bei BonBon an, getrennt: fällt ein Dienst aus, prüft die App für ihn weiter selbst
        val voucherPushOn = pushPrefs.provider != de.nicgeon.couplesapp.push.PushProvider.OFF && pushPrefs.registeredVouchers

        // Stimmung des Partners
        if (!pushOn) (api.partnerMood(token) as? MoodStatus.Found)?.mood?.let { mood ->
            val first = state.lastPartnerMoodAt == null
            if (!first && mood.updatedAt != state.lastPartnerMoodAt && prefs.partnerMood) {
                emit(NotifArea.MOOD, ID_MOOD, name, t(R.string.notify_fuehlt_sich_jetzt, moodLabelFor(mood.mood)), NotifOpen.target(WidgetTarget.HOME))
            }
            state = state.copy(lastPartnerMoodAt = mood.updatedAt)
        }

        // Quiz: Partner hat weitere Fragen beantwortet
        if (!pushOn) api.quizPacks(token).onSuccess { packs ->
            val total = packs.sumOf { it.answeredByPartnerCount }
            if (state.partnerQuizTotal >= 0 && total > state.partnerQuizTotal && prefs.partnerQuiz) {
                emit(NotifArea.QUIZ, ID_QUIZ, name, t(R.string.notify_hat_quizfragen_beantwortet_schau_ob), NotifOpen.target(WidgetTarget.QUIZ))
            }
            state = state.copy(partnerQuizTotal = total)
        }

        // Gutscheine (über die gespeicherte BonBon-Sitzung, ohne neuen Login)
        val bonbon = SessionStore(ctx).loadBonBonSession()
        // Mit gewähltem Push-Zustellweg kommen Gutschein-Meldungen live, die Prüfung hier würde sie doppelt melden
        if (!voucherPushOn && bonbon != null && bonbon.expiresAt > System.currentTimeMillis()) {
            val result = runCatching { BonBonApiClient(bonbon.baseUrl).vouchers(bonbon.token, bonbon.groupId, null) }.getOrNull()
            if (result is BonBonResult.Ok) {
                val known = state.voucherKeys
                val keys = HashSet<String>()
                result.value.vouchers.forEach { v ->
                    if (v.isRecipient) keys += "g:${v.id}"
                    if (v.status == "requested" && v.can.confirm) keys += "r:${v.id}"
                }
                if (known != null && prefs.vouchers) {
                    result.value.vouchers.forEach { v ->
                        if (v.isRecipient && "g:${v.id}" !in known) {
                            emit(NotifArea.VOUCHER, ID_VOUCHER, name, t(R.string.notify_hat_dir_einen_gutschein_geschenkt, v.emoji, v.title), NotifOpen.action(PushHandler.ACTION_OPEN_VOUCHERS))
                        } else if (v.status == "requested" && v.can.confirm && "r:${v.id}" !in known) {
                            emit(NotifArea.VOUCHER, ID_VOUCHER + 1, name, t(R.string.notify_moechte_einen_gutschein_einloesen, v.emoji, v.title), NotifOpen.action(PushHandler.ACTION_OPEN_VOUCHERS))
                        }
                    }
                }
                state = state.copy(voucherKeys = keys)
            }
        }

        // Streak-Erinnerung am Abend
        val today = LocalDate.now().toString()
        if (prefs.streak && now.hour >= prefs.streakHour && state.lastStreakReminder != today) {
            api.streak(token).onSuccess { s ->
                if (!(s.todayMine && s.todayPartner)) {
                    val text = when {
                        !s.todayMine && !s.todayPartner -> t(R.string.notify_heute_fehlt_noch_etwas_von)
                        !s.todayMine -> t(R.string.notify_dir_fehlt_heute_noch_etwas)
                        else -> t(R.string.notify_fuer_den_streak_fehlt_heute, name)
                    }
                    val title = if (s.wilt > 0) t(R.string.notify_eure_pflanze_welkt) else t(R.string.notify_eure_pflanze_wartet)
                    emit(NotifArea.STREAK, ID_STREAK, title, text, NotifOpen.target(WidgetTarget.STREAK))
                    if (!silent) state = state.copy(lastStreakReminder = today)
                } else {
                    state = state.copy(lastStreakReminder = today)
                }
            }
        }

        // Haustier braucht Aufmerksamkeit
        if (prefs.pet && now.hour in 9..20) {
            api.getPets(token).onSuccess { all ->
                // Höchstens eine Erinnerung, auch wenn mehrere Tiere etwas brauchen: dann steht das erste davon darin
                val pet = all.pets.firstOrNull { it.status != "AWAY" && (it.hunger < PET_LOW || it.happiness < PET_LOW) }
                if (pet != null && System.currentTimeMillis() - state.lastPetReminderAt > PET_REPEAT_MS) {
                    val why = if (pet.hunger < PET_LOW) t(R.string.notify_hat_hunger) else t(R.string.notify_moechte_aufmerksamkeit)
                    emit(NotifArea.PET, ID_PET, pet.name, t(R.string.notify_kuemmerst_du_dich, why), NotifOpen.target(WidgetTarget.PET))
                    if (!silent) state = state.copy(lastPetReminderAt = System.currentTimeMillis())
                }
            }
        }

        // Jahrestag (ab 9 Uhr, einmal pro Jahr). Ist ein Zustellweg eingerichtet, kommt er als Countdown-Meldung vom Server (mit Vorlauf);
        // lokal erinnert die App nur noch, wenn es diesen Weg nicht gibt.
        val anniversary = partner.anniversaryDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val pushActive = store.loadPush().let { it.provider != de.nicgeon.couplesapp.push.PushProvider.OFF && it.registered }
        if (prefs.anniversary && !pushActive && anniversary != null && now.hour >= 9) {
            val d = LocalDate.now()
            val years = d.year - anniversary.year
            if (years >= 1 && d.monthValue == anniversary.monthValue && d.dayOfMonth == anniversary.dayOfMonth && state.lastAnniversaryYear != d.year) {
                emit(NotifArea.ANNIVERSARY, ID_ANNIVERSARY, t(R.string.notify_anniversary_title), tPlural(R.plurals.notify_anniversary_body, years), NotifOpen.target(WidgetTarget.COUNTDOWN))
                if (!silent) state = state.copy(lastAnniversaryYear = d.year)
            }
        }

        store.saveState(state)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** Einmal bald prüfen (nach „Zusammen offline“: was gewartet hat, kommt jetzt). */
        fun runOnce(context: Context) {
            val request = androidx.work.OneTimeWorkRequestBuilder<ReminderWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            runCatching { WorkManager.getInstance(context.applicationContext).enqueueUniqueWork("$WORK_NAME-now", androidx.work.ExistingWorkPolicy.REPLACE, request) }
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
