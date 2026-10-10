package de.nicgeon.couplesapp.notify

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.notifDataStore by preferencesDataStore(name = "notifications")

/** Was die App melden darf (Konto > Mitteilungen). Gilt fürs Gerät und bleibt beim Abmelden erhalten. */
data class NotifPrefs(
    val enabled: Boolean = false,
    val streak: Boolean = true,
    val partnerMood: Boolean = true,
    val partnerQuiz: Boolean = true,
    val vouchers: Boolean = true,
    val pet: Boolean = true,
    val anniversary: Boolean = true,
    /** Uhrzeit der abendlichen Streak-Erinnerung (volle Stunde) */
    val streakHour: Int = 19
)

/** Merkt sich, was schon gemeldet wurde, damit nichts doppelt kommt. Wird beim Abmelden geleert. */
data class NotifState(
    val lastPartnerMoodAt: String? = null,
    val partnerQuizTotal: Int = -1,
    val voucherKeys: Set<String>? = null,
    val lastStreakReminder: String? = null,
    val lastPetReminderAt: Long = 0L,
    val lastAnniversaryYear: Int = 0
)

class NotifStore(private val context: Context) {
    private object K {
        val ENABLED = booleanPreferencesKey("enabled")
        val STREAK = booleanPreferencesKey("streak")
        val MOOD = booleanPreferencesKey("partner_mood")
        val QUIZ = booleanPreferencesKey("partner_quiz")
        val VOUCHERS = booleanPreferencesKey("vouchers")
        val PET = booleanPreferencesKey("pet")
        val ANNIVERSARY = booleanPreferencesKey("anniversary")
        val STREAK_HOUR = intPreferencesKey("streak_hour")

        val S_MOOD_AT = stringPreferencesKey("s_mood_at")
        val S_QUIZ_TOTAL = intPreferencesKey("s_quiz_total")
        val S_VOUCHERS = stringSetPreferencesKey("s_vouchers")
        val S_STREAK_DAY = stringPreferencesKey("s_streak_day")
        val S_PET_AT = longPreferencesKey("s_pet_at")
        val S_ANNIV_YEAR = intPreferencesKey("s_anniv_year")
        val STATE = listOf(S_MOOD_AT, S_QUIZ_TOTAL, S_VOUCHERS, S_STREAK_DAY, S_PET_AT, S_ANNIV_YEAR)
    }

    suspend fun loadPrefs(): NotifPrefs {
        val p = context.notifDataStore.data.first()
        val d = NotifPrefs()
        return NotifPrefs(
            enabled = p[K.ENABLED] ?: d.enabled, streak = p[K.STREAK] ?: d.streak, partnerMood = p[K.MOOD] ?: d.partnerMood,
            partnerQuiz = p[K.QUIZ] ?: d.partnerQuiz, vouchers = p[K.VOUCHERS] ?: d.vouchers, pet = p[K.PET] ?: d.pet,
            anniversary = p[K.ANNIVERSARY] ?: d.anniversary, streakHour = p[K.STREAK_HOUR] ?: d.streakHour
        )
    }

    suspend fun savePrefs(n: NotifPrefs) {
        context.notifDataStore.edit {
            it[K.ENABLED] = n.enabled; it[K.STREAK] = n.streak; it[K.MOOD] = n.partnerMood; it[K.QUIZ] = n.partnerQuiz
            it[K.VOUCHERS] = n.vouchers; it[K.PET] = n.pet; it[K.ANNIVERSARY] = n.anniversary; it[K.STREAK_HOUR] = n.streakHour
        }
    }

    suspend fun loadState(): NotifState {
        val p = context.notifDataStore.data.first()
        return NotifState(
            lastPartnerMoodAt = p[K.S_MOOD_AT], partnerQuizTotal = p[K.S_QUIZ_TOTAL] ?: -1, voucherKeys = p[K.S_VOUCHERS],
            lastStreakReminder = p[K.S_STREAK_DAY], lastPetReminderAt = p[K.S_PET_AT] ?: 0L, lastAnniversaryYear = p[K.S_ANNIV_YEAR] ?: 0
        )
    }

    suspend fun saveState(s: NotifState) {
        context.notifDataStore.edit {
            s.lastPartnerMoodAt?.let { v -> it[K.S_MOOD_AT] = v }
            it[K.S_QUIZ_TOTAL] = s.partnerQuizTotal
            s.voucherKeys?.let { v -> it[K.S_VOUCHERS] = v }
            s.lastStreakReminder?.let { v -> it[K.S_STREAK_DAY] = v }
            it[K.S_PET_AT] = s.lastPetReminderAt
            it[K.S_ANNIV_YEAR] = s.lastAnniversaryYear
        }
    }

    suspend fun clearState() {
        context.notifDataStore.edit { p -> K.STATE.forEach { p.remove(it) } }
    }
}
