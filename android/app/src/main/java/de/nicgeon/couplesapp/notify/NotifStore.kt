package de.nicgeon.couplesapp.notify

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.nicgeon.couplesapp.push.PushPrefs
import de.nicgeon.couplesapp.push.PushPrefsStore
import de.nicgeon.couplesapp.push.PushProvider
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
    val daily: Boolean = true,
    val review: Boolean = true,
    val touch: Boolean = true,
    val anniversary: Boolean = true,
    /** Countdowns: Meldungen vom Server, wenn ein gemeinsamer Termin näher rückt (der Jahrestag hat seinen eigenen Schalter) */
    val countdown: Boolean = true,
    /** Uhrzeit der abendlichen Streak-Erinnerung (volle Stunde) */
    val streakHour: Int = 19,
    /** Meldungen auch im gesperrten Zustand mit Namen und Gefühl zeigen; aus: gesperrt steht nur eine neutrale Kurzfassung */
    val lockNames: Boolean = false,
    /** Meldungen zu Punkten: Geschenk, Abzug, Kauf, Wiedergutmachung, Zurücksetzen */
    val points: Boolean = true,
    /** Meldung, wenn der Partner etwas auf eine gemeinsame Liste setzt (höchstens eine je Liste in 30 Minuten, nie mit Text) */
    val lists: Boolean = true,
    /** Meldung, wenn der Partner eine Fotoquelle vorschlägt oder auf den eigenen Vorschlag antwortet (nie mit Adresse oder Schlüssel) */
    val memories: Boolean = true,
    /** Meldung zu Minispielen: Einladung, „du bist dran“, Ende (nur Art und Aktion, nie Spielinhalte) */
    val games: Boolean = true,
    /** Meldungen der Pinnwand: neuer Traum, Traum erlebt, Ziel geschafft, Anfeuern (nie mit dem Text) */
    val dreams: Boolean = true,
    /** Meldungen der Abenteuer: Vorschlag, Zusage, erlebt (nie mit dem Text der Karte) */
    val adventures: Boolean = true,
    /** Meldungen des Dankbarkeitsglases: neuer Zettel, Herz zurück (nie mit dem Text) */
    val thanks: Boolean = true,
    /** Meldungen der guten Nachrichten: neue Nachricht, Antwort (nie mit dem Text) */
    val goodNews: Boolean = true,
    /** „Wenn’s knirscht“: Auszeit der anderen Person, wieder bereit, eine Hand gereicht, Antwort; die Erinnerung am Ende einer Auszeit (nie mit dem Text) */
    val quarrel: Boolean = true,
    /** „Zusammen offline“: die Frage, „ist dabei“, das Ende (still) */
    val offline: Boolean = true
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

class NotifStore(private val context: Context) : PushPrefsStore {
    private object K {
        val ENABLED = booleanPreferencesKey("enabled")
        val STREAK = booleanPreferencesKey("streak")
        val MOOD = booleanPreferencesKey("partner_mood")
        val QUIZ = booleanPreferencesKey("partner_quiz")
        val VOUCHERS = booleanPreferencesKey("vouchers")
        val PET = booleanPreferencesKey("pet")
        val DAILY = booleanPreferencesKey("daily")
        val REVIEW = booleanPreferencesKey("review")
        val TOUCH = booleanPreferencesKey("touch")
        val ANNIVERSARY = booleanPreferencesKey("anniversary")
        val COUNTDOWN = booleanPreferencesKey("countdown")
        val STREAK_HOUR = intPreferencesKey("streak_hour")
        val LOCK_NAMES = booleanPreferencesKey("lock_names")
        val POINTS = booleanPreferencesKey("points")
        val LISTS = booleanPreferencesKey("lists")
        val MEMORIES = booleanPreferencesKey("memories")
        val GAMES = booleanPreferencesKey("games")
        val DREAMS = booleanPreferencesKey("dreams")
        val ADVENTURES = booleanPreferencesKey("adventures")
        val THANKS = booleanPreferencesKey("thanks")
        val GOOD_NEWS = booleanPreferencesKey("good_news")
        val QUARREL = booleanPreferencesKey("quarrel")
        val OFFLINE = booleanPreferencesKey("offline")

        val S_MOOD_AT = stringPreferencesKey("s_mood_at")
        val S_QUIZ_TOTAL = intPreferencesKey("s_quiz_total")
        val S_VOUCHERS = stringSetPreferencesKey("s_vouchers")
        val S_STREAK_DAY = stringPreferencesKey("s_streak_day")
        val S_PET_AT = longPreferencesKey("s_pet_at")
        val S_ANNIV_YEAR = intPreferencesKey("s_anniv_year")
        val P_PROVIDER = stringPreferencesKey("push_provider")
        val P_DEVICE = stringPreferencesKey("push_device_id")
        val P_UP_ENDPOINT = stringPreferencesKey("push_up_endpoint")
        val P_UP_PUB = stringPreferencesKey("push_up_pubkey")
        val P_UP_AUTH = stringPreferencesKey("push_up_auth")
        val P_FCM = stringPreferencesKey("push_fcm_token")
        val P_NOTICE = stringPreferencesKey("push_notice")
        val P_REGISTERED = booleanPreferencesKey("push_registered")
        val P_REGISTERED_VOUCHERS = booleanPreferencesKey("push_registered_vouchers")
        val P_SEEN = stringPreferencesKey("push_seen")
        val STATE = listOf(S_MOOD_AT, S_QUIZ_TOTAL, S_VOUCHERS, S_STREAK_DAY, S_PET_AT, S_ANNIV_YEAR)
    }

    suspend fun loadPrefs(): NotifPrefs {
        val p = context.notifDataStore.data.first()
        val d = NotifPrefs()
        return NotifPrefs(
            enabled = p[K.ENABLED] ?: d.enabled, streak = p[K.STREAK] ?: d.streak, partnerMood = p[K.MOOD] ?: d.partnerMood,
            partnerQuiz = p[K.QUIZ] ?: d.partnerQuiz, vouchers = p[K.VOUCHERS] ?: d.vouchers, pet = p[K.PET] ?: d.pet, daily = p[K.DAILY] ?: d.daily, review = p[K.REVIEW] ?: d.review, touch = p[K.TOUCH] ?: d.touch,
            anniversary = p[K.ANNIVERSARY] ?: d.anniversary, countdown = p[K.COUNTDOWN] ?: d.countdown, streakHour = p[K.STREAK_HOUR] ?: d.streakHour,
            lockNames = p[K.LOCK_NAMES] ?: d.lockNames, points = p[K.POINTS] ?: d.points, lists = p[K.LISTS] ?: d.lists, memories = p[K.MEMORIES] ?: d.memories, games = p[K.GAMES] ?: d.games, dreams = p[K.DREAMS] ?: d.dreams, adventures = p[K.ADVENTURES] ?: d.adventures, thanks = p[K.THANKS] ?: d.thanks, goodNews = p[K.GOOD_NEWS] ?: d.goodNews, quarrel = p[K.QUARREL] ?: d.quarrel, offline = p[K.OFFLINE] ?: d.offline
        )
    }

    suspend fun savePrefs(n: NotifPrefs) {
        context.notifDataStore.edit {
            it[K.ENABLED] = n.enabled; it[K.STREAK] = n.streak; it[K.MOOD] = n.partnerMood; it[K.QUIZ] = n.partnerQuiz
            it[K.VOUCHERS] = n.vouchers; it[K.PET] = n.pet; it[K.DAILY] = n.daily; it[K.REVIEW] = n.review; it[K.TOUCH] = n.touch; it[K.ANNIVERSARY] = n.anniversary; it[K.COUNTDOWN] = n.countdown; it[K.STREAK_HOUR] = n.streakHour; it[K.LOCK_NAMES] = n.lockNames; it[K.POINTS] = n.points; it[K.LISTS] = n.lists; it[K.MEMORIES] = n.memories; it[K.GAMES] = n.games; it[K.DREAMS] = n.dreams; it[K.ADVENTURES] = n.adventures; it[K.THANKS] = n.thanks; it[K.GOOD_NEWS] = n.goodNews; it[K.QUARREL] = n.quarrel; it[K.OFFLINE] = n.offline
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

    override suspend fun loadPush(): PushPrefs {
        val p = context.notifDataStore.data.first()
        return PushPrefs(
            provider = PushProvider.fromWire(p[K.P_PROVIDER]), deviceId = p[K.P_DEVICE], upEndpoint = p[K.P_UP_ENDPOINT],
            upPubKey = p[K.P_UP_PUB], upAuth = p[K.P_UP_AUTH], fcmToken = p[K.P_FCM], notice = p[K.P_NOTICE], registered = p[K.P_REGISTERED] ?: false,
            registeredVouchers = p[K.P_REGISTERED_VOUCHERS] ?: false
        )
    }

    override suspend fun savePush(prefs: PushPrefs) {
        context.notifDataStore.edit {
            it[K.P_PROVIDER] = prefs.provider.wire
            fun put(key: androidx.datastore.preferences.core.Preferences.Key<String>, v: String?) { if (v == null) it.remove(key) else it[key] = v }
            put(K.P_DEVICE, prefs.deviceId); put(K.P_UP_ENDPOINT, prefs.upEndpoint); put(K.P_UP_PUB, prefs.upPubKey)
            put(K.P_UP_AUTH, prefs.upAuth); put(K.P_FCM, prefs.fcmToken); put(K.P_NOTICE, prefs.notice)
            it[K.P_REGISTERED] = prefs.registered
            it[K.P_REGISTERED_VOUCHERS] = prefs.registeredVouchers
        }
    }

    /** Die zuletzt gezeigten Meldungen (Schlüssel), damit nichts doppelt erscheint; höchstens 30. */
    suspend fun markPushSeen(key: String): Boolean {
        var fresh = false
        context.notifDataStore.edit {
            val list = (it[K.P_SEEN] ?: "").split('\n').filter { s -> s.isNotEmpty() }
            if (key !in list) {
                fresh = true
                it[K.P_SEEN] = (list + key).takeLast(30).joinToString("\n")
            }
        }
        return fresh
    }

    /** Vergleichsstände der Partner-Prüfung vergessen (beim Wechsel zwischen Push und Prüfung, sonst käme alles Alte als neu). */
    suspend fun clearPartnerBaselines() {
        context.notifDataStore.edit {
            it.remove(K.S_VOUCHERS); it.remove(K.S_MOOD_AT); it.remove(K.S_QUIZ_TOTAL)
        }
    }

    suspend fun clearState() {
        context.notifDataStore.edit { p -> K.STATE.forEach { p.remove(it) } }
    }
}
