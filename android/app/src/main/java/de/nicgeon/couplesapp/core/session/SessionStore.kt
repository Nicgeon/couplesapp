package de.nicgeon.couplesapp.core.session

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/**
 * Bis v0.5.x hatte die App einen fest eingebauten Server und speicherte ihn nur, wenn man ihn änderte. Seit v1.0.0 fragt sie beim ersten Start
 * nach dem Server; wer schon angemeldet war und keine Adresse gespeichert hat, war auf diesem und behält ihn ([SessionStore.load]).
 */
internal const val LEGACY_SERVER_URL = "https://cp-be.g3on.de"

/** Die gespeicherte Adresse, sonst für eine bestehende Anmeldung aus der Zeit vor v1.0.0 der alte Standard; ohne beides keine (rein, getestet). */
internal fun serverUrlFor(stored: String?, hasLogin: Boolean): String? = stored ?: if (hasLogin) LEGACY_SERVER_URL else null

/** https immer, http nur im Debug-Build (Emulator oder lokaler Testserver). */
fun isAllowedServerUrl(url: String): Boolean =
    url.startsWith("https://") || (de.nicgeon.couplesapp.BuildConfig.DEBUG && url.startsWith("http://"))

private val Context.sessionDataStore by preferencesDataStore(name = "session")

private object Keys {
    val SERVER_URL = stringPreferencesKey("server_url")
    val TOKEN = stringPreferencesKey("token")
    val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    val EMAIL = stringPreferencesKey("email")
    val DISPLAY_NAME = stringPreferencesKey("display_name")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val PET_ONBOARDING_SHOWN = booleanPreferencesKey("pet_onboarding_shown")

    // Einrichtung beim ersten Start (Punkt 18): Durchgang und Schritt gehören zur Sitzung und werden beim Abmelden gelöscht,
    // die Liste der schon eingerichteten Konten (Hashes) bleibt auf dem Gerät
    val ONBOARDING_MODE = stringPreferencesKey("onboarding_mode")
    val ONBOARDING_STEP = stringPreferencesKey("onboarding_step")
    val ONBOARDED = stringPreferencesKey("onboarded_accounts")

    // Darstellung (bleibt beim Abmelden erhalten, gehört zum Gerät und nicht zum Konto)
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val HOME_LAYOUT = stringPreferencesKey("home_layout")
    val PULSE_LAMPS = booleanPreferencesKey("pulse_lamps")
    val WINDOW_TIME = booleanPreferencesKey("window_time")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
    val REVIEW_SEEN = stringPreferencesKey("review_seen_week")
    // Zuletzt gewählte Gefühle (Zeile „Zuletzt“ in der Auswahl); gehört zur Sitzung und wird beim Abmelden gelöscht
    val RECENT_MOODS = stringPreferencesKey("recent_moods")
    val ANNIVERSARY_DECO = booleanPreferencesKey("anniversary_deco")
    val SEASON_DECO = booleanPreferencesKey("season_deco")
    val GAME_HAPTICS = booleanPreferencesKey("game_haptics")
    val ROOM_LABELS = booleanPreferencesKey("room_labels")
    val TODAY_CARD = booleanPreferencesKey("today_card")
    // Welche Namensschilder in den Räumen schon weggetippt sind (Kennungen, durch Komma getrennt); gehört zur Sitzung und wird beim Abmelden gelöscht
    val SEEN_TAGS = stringPreferencesKey("seen_tags")
    val NAV_HINT_SEEN = booleanPreferencesKey("nav_hint_seen")
    // Die App-Version, deren Update-Karte weggeklickt wurde; gilt für das Gerät und bleibt beim Abmelden
    val UPDATE_DISMISSED = stringPreferencesKey("update_dismissed")

    // BonBon-Sitzung (Gutscheine): Bearer-Token + Zuordnung, siehe BonBonSession.
    val BB_BASE_URL = stringPreferencesKey("bonbon_base_url")
    val BB_TOKEN = stringPreferencesKey("bonbon_token")
    val BB_EXPIRES_AT = longPreferencesKey("bonbon_expires_at")
    val BB_GROUP_ID = stringPreferencesKey("bonbon_group_id")
    val BB_MY_USER_ID = stringPreferencesKey("bonbon_my_user_id")
    val BB_PARTNER_USER_ID = stringPreferencesKey("bonbon_partner_user_id")
    val BB_COUPLES_PARTNER_ID = stringPreferencesKey("bonbon_couples_partner_id")
    val BB_PAIRED_AT = stringPreferencesKey("bonbon_paired_at")

    val BONBON_KEYS = listOf(
        BB_BASE_URL, BB_TOKEN, BB_EXPIRES_AT, BB_GROUP_ID, BB_MY_USER_ID,
        BB_PARTNER_USER_ID, BB_COUPLES_PARTNER_ID, BB_PAIRED_AT
    )
}

data class PersistedSession(
    val serverUrl: String?,
    val token: String?,
    val refreshToken: String? = null,
    val email: String?,
    val displayName: String?,
    val notificationsEnabled: Boolean?,
    val petOnboardingShown: Boolean?,
    val ui: UiPrefs = UiPrefs(),
    val recentMoods: List<String> = emptyList(),
    /** Namensschilder in den Räumen, die man schon benutzt hat und die deshalb weg bleiben */
    val seenTags: Set<String> = emptySet(),
    /** Die einmalige Hinweiskarte auf der Startseite ist gezeigt und geschlossen (nur auf diesem Gerät, beim Abmelden gelöscht) */
    val navHintSeen: Boolean = false,
    /** Laufender Durchgang der Einrichtung ([de.nicgeon.couplesapp.onboarding.OnboardingMode.wire]); null = keiner, bereits eingerichtet */
    val onboardingMode: String? = null,
    val onboardingStep: String? = null,
    /** Kurzschlüssel der Konten, die auf diesem Gerät schon eingerichtet wurden */
    val onboardedAccounts: List<String> = emptyList()
)

/** Einstellungen der Darstellung, siehe Konto > Darstellung. */
data class UiPrefs(
    /** "system", "light" oder "dark" */
    val themeMode: String = "system",
    /** "room" (Wohnzimmer) oder "list" */
    val homeLayout: String = "room",
    val pulseLamps: Boolean = true,
    val windowTime: Boolean = true,
    val reduceMotion: Boolean = false,
    /** Das Zuhause schmückt sich rund um den Jahrestag (Wimpelkette, Ballons, Partyhüte), siehe Countdown. */
    val anniversaryDeco: Boolean = true,
    /** Das Zuhause schmückt sich auch zu Festen im Kalender (Valentinstag), getrennt von den eigenen Feiertagen. */
    val seasonDeco: Boolean = true,
    /** Kurzes Vibrieren in den Minispielen (wenn man dran ist, bei Treffern, am Ende einer Partie). */
    val gameHaptics: Boolean = true,
    /** Namensschilder an den Möbeln der Räume; jedes verschwindet, sobald man das Möbel einmal benutzt hat. */
    val roomLabels: Boolean = true,
    /** Die „Heute“-Karte oben auf der Startseite: zeigt, was gerade offen ist. */
    val todayCard: Boolean = true,
    /** Verhindert Screenshots und blendet die App in der Übersicht der letzten Apps aus (FLAG_SECURE). */
    val screenshotProtection: Boolean = false,
    /** Montag der Woche, deren Rückblick zuletzt geöffnet wurde (ISO-Datum); steuert den Aufkleber am Wandkalender. */
    val reviewSeenWeek: String = ""
)

/**
 * Bearer-Sitzung bei BonBon plus die couplesapp-Paarung, für die sie ausgestellt wurde.
 * couplesPartnerId + pairedAt erkennen eine neue Paarung (auch mit demselben Partner),
 * weil BonBon pro Paar eine eigene Gruppe führt.
 */
data class BonBonSession(
    val baseUrl: String,
    val token: String,
    val expiresAt: Long,
    val groupId: String,
    val myUserId: String,
    val partnerUserId: String,
    val couplesPartnerId: String,
    val pairedAt: String
)

/** Schmale Schnittstelle, damit sich das Repository ohne Android-Context testen lässt. */
interface BonBonSessionStorage {
    suspend fun loadBonBonSession(): BonBonSession?
    suspend fun saveBonBonSession(session: BonBonSession)
    suspend fun clearBonBonSession()
}

/**
 * Persistiert Login-Token, Server-Adresse und Profildaten, damit man nach
 * einem App-Neustart nicht jedes Mal neu einloggen muss (vorher nur im RAM
 * des ViewModels gehalten).
 */
class SessionStore(private val context: Context, private val box: SecretBox = KeystoreSecretBox) : BonBonSessionStorage {

    override suspend fun loadBonBonSession(): BonBonSession? {
        val prefs = context.sessionDataStore.data.first()
        return BonBonSession(
            baseUrl = prefs[Keys.BB_BASE_URL] ?: return null,
            token = prefs[Keys.BB_TOKEN]?.let { box.open(it) } ?: return null,
            expiresAt = prefs[Keys.BB_EXPIRES_AT] ?: return null,
            groupId = prefs[Keys.BB_GROUP_ID] ?: return null,
            myUserId = prefs[Keys.BB_MY_USER_ID] ?: return null,
            partnerUserId = prefs[Keys.BB_PARTNER_USER_ID] ?: return null,
            couplesPartnerId = prefs[Keys.BB_COUPLES_PARTNER_ID] ?: return null,
            pairedAt = prefs[Keys.BB_PAIRED_AT] ?: return null
        )
    }

    override suspend fun saveBonBonSession(session: BonBonSession) {
        context.sessionDataStore.edit {
            it[Keys.BB_BASE_URL] = session.baseUrl
            it[Keys.BB_TOKEN] = box.seal(session.token)
            it[Keys.BB_EXPIRES_AT] = session.expiresAt
            it[Keys.BB_GROUP_ID] = session.groupId
            it[Keys.BB_MY_USER_ID] = session.myUserId
            it[Keys.BB_PARTNER_USER_ID] = session.partnerUserId
            it[Keys.BB_COUPLES_PARTNER_ID] = session.couplesPartnerId
            it[Keys.BB_PAIRED_AT] = session.pairedAt
        }
    }

    override suspend fun clearBonBonSession() {
        context.sessionDataStore.edit { prefs -> Keys.BONBON_KEYS.forEach { prefs.remove(it) } }
    }


    suspend fun load(): PersistedSession {
        migrateServerUrl()
        val prefs = context.sessionDataStore.data.first()
        return PersistedSession(
            serverUrl = prefs[Keys.SERVER_URL],
            token = prefs[Keys.TOKEN]?.let { box.open(it) },
            refreshToken = prefs[Keys.REFRESH_TOKEN]?.let { box.open(it) },
            email = prefs[Keys.EMAIL],
            displayName = prefs[Keys.DISPLAY_NAME],
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED],
            petOnboardingShown = prefs[Keys.PET_ONBOARDING_SHOWN],
            ui = UiPrefs(
                themeMode = prefs[Keys.THEME_MODE] ?: "system",
                homeLayout = prefs[Keys.HOME_LAYOUT] ?: "room",
                pulseLamps = prefs[Keys.PULSE_LAMPS] ?: true,
                windowTime = prefs[Keys.WINDOW_TIME] ?: true,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                anniversaryDeco = prefs[Keys.ANNIVERSARY_DECO] ?: true,
                // Wer die Dekoration schon vor diesem Schalter abgestellt hat, bekommt auch keine saisonale
                seasonDeco = prefs[Keys.SEASON_DECO] ?: prefs[Keys.ANNIVERSARY_DECO] ?: true,
                gameHaptics = prefs[Keys.GAME_HAPTICS] ?: true,
                roomLabels = prefs[Keys.ROOM_LABELS] ?: true,
                todayCard = prefs[Keys.TODAY_CARD] ?: true,
                screenshotProtection = prefs[Keys.SCREENSHOT_PROTECTION] ?: false,
                reviewSeenWeek = prefs[Keys.REVIEW_SEEN] ?: ""
            ),
            recentMoods = de.nicgeon.couplesapp.mood.MoodRecents.decode(prefs[Keys.RECENT_MOODS]),
            seenTags = (prefs[Keys.SEEN_TAGS] ?: "").split(',').filter { it.isNotEmpty() }.toSet(),
            navHintSeen = prefs[Keys.NAV_HINT_SEEN] ?: false,
            onboardingMode = prefs[Keys.ONBOARDING_MODE],
            onboardingStep = prefs[Keys.ONBOARDING_STEP],
            onboardedAccounts = (prefs[Keys.ONBOARDED] ?: "").split(',').filter { it.isNotEmpty() }
        )
    }

    suspend fun saveUiPrefs(ui: UiPrefs) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = ui.themeMode
            prefs[Keys.HOME_LAYOUT] = ui.homeLayout
            prefs[Keys.PULSE_LAMPS] = ui.pulseLamps
            prefs[Keys.WINDOW_TIME] = ui.windowTime
            prefs[Keys.REDUCE_MOTION] = ui.reduceMotion
            prefs[Keys.ANNIVERSARY_DECO] = ui.anniversaryDeco
            prefs[Keys.SEASON_DECO] = ui.seasonDeco
            prefs[Keys.GAME_HAPTICS] = ui.gameHaptics
            prefs[Keys.ROOM_LABELS] = ui.roomLabels
            prefs[Keys.TODAY_CARD] = ui.todayCard
            prefs[Keys.SCREENSHOT_PROTECTION] = ui.screenshotProtection
            prefs[Keys.REVIEW_SEEN] = ui.reviewSeenWeek
        }
    }

    suspend fun loadUpdateDismissed(): String? = context.sessionDataStore.data.first()[Keys.UPDATE_DISMISSED]

    suspend fun saveUpdateDismissed(version: String) {
        context.sessionDataStore.edit { it[Keys.UPDATE_DISMISSED] = version }
    }

    suspend fun saveNavHintSeen(seen: Boolean) {
        context.sessionDataStore.edit { it[Keys.NAV_HINT_SEEN] = seen }
    }

    suspend fun saveSeenTags(ids: Set<String>) {
        context.sessionDataStore.edit { it[Keys.SEEN_TAGS] = ids.sorted().joinToString(",") }
    }

    suspend fun saveRecentMoods(ids: List<String>) {
        context.sessionDataStore.edit { it[Keys.RECENT_MOODS] = de.nicgeon.couplesapp.mood.MoodRecents.encode(ids) }
    }

    suspend fun saveServerUrl(url: String) {
        context.sessionDataStore.edit { it[Keys.SERVER_URL] = url }
    }

    suspend fun saveLogin(token: String, email: String, refreshToken: String? = null) {
        context.sessionDataStore.edit {
            it[Keys.TOKEN] = box.seal(token)
            if (refreshToken != null) it[Keys.REFRESH_TOKEN] = box.seal(refreshToken) else it.remove(Keys.REFRESH_TOKEN)
            it[Keys.EMAIL] = email
        }
    }

    /** Neues Token-Paar nach einer Erneuerung (E-Mail und Profil bleiben). */
    suspend fun saveTokens(token: String, refreshToken: String?) {
        context.sessionDataStore.edit {
            it[Keys.TOKEN] = box.seal(token)
            if (refreshToken != null) it[Keys.REFRESH_TOKEN] = box.seal(refreshToken)
        }
    }

    /** Aktuelles Token-Paar, für Erneuerung im Hintergrund (Worker, Widget). */
    suspend fun loadTokens(): Pair<String?, String?> {
        val prefs = context.sessionDataStore.data.first()
        return prefs[Keys.TOKEN]?.let { box.open(it) } to prefs[Keys.REFRESH_TOKEN]?.let { box.open(it) }
    }

    /** Server-Adresse (für Erneuerung im Hintergrund); null, solange keiner gewählt ist. */
    suspend fun loadServerUrl(): String? {
        migrateServerUrl()
        return context.sessionDataStore.data.first()[Keys.SERVER_URL]
    }

    /** Eine Anmeldung aus der Zeit vor v1.0.0 ohne gespeicherte Adresse bekommt den damaligen Standard fest eingetragen (einmalig). */
    private suspend fun migrateServerUrl() {
        val prefs = context.sessionDataStore.data.first()
        if (prefs[Keys.SERVER_URL] != null) return
        val url = serverUrlFor(null, prefs[Keys.TOKEN] != null || prefs[Keys.EMAIL] != null) ?: return
        context.sessionDataStore.edit { if (it[Keys.SERVER_URL] == null) it[Keys.SERVER_URL] = url }
    }

    suspend fun saveProfile(displayName: String?, notificationsEnabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            if (displayName != null) prefs[Keys.DISPLAY_NAME] = displayName
            prefs[Keys.NOTIFICATIONS_ENABLED] = notificationsEnabled
        }
    }

    suspend fun savePetOnboardingShown(shown: Boolean = true) {
        context.sessionDataStore.edit { it[Keys.PET_ONBOARDING_SHOWN] = shown }
    }

    /** Merkt sich den laufenden Durchgang der Einrichtung samt Schritt; ohne [mode] (null) ist keiner offen. */
    suspend fun saveOnboarding(mode: String?, step: String?) {
        context.sessionDataStore.edit { prefs ->
            if (mode == null) prefs.remove(Keys.ONBOARDING_MODE) else prefs[Keys.ONBOARDING_MODE] = mode
            if (step == null) prefs.remove(Keys.ONBOARDING_STEP) else prefs[Keys.ONBOARDING_STEP] = step
        }
    }

    suspend fun saveOnboardedAccounts(keys: List<String>) {
        context.sessionDataStore.edit { it[Keys.ONBOARDED] = keys.joinToString(",") }
    }

    /** Löscht nur die Login-/Profildaten - die Server-Adresse bleibt erhalten. */
    suspend fun clearLogin() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.NOTIFICATIONS_ENABLED)
            prefs.remove(Keys.RECENT_MOODS)
            prefs.remove(Keys.SEEN_TAGS)
            prefs.remove(Keys.NAV_HINT_SEEN)
            prefs.remove(Keys.ONBOARDING_MODE)
            prefs.remove(Keys.ONBOARDING_STEP)
            Keys.BONBON_KEYS.forEach { prefs.remove(it) }
        }
    }
}
