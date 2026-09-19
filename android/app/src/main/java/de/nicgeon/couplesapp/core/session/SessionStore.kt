package de.nicgeon.couplesapp.core.session

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

// Auch vom Mood-Widget genutzt (das ohne AppViewModel läuft), falls die
// Server-Adresse noch nie explizit geändert und damit nie persistiert wurde.
const val DEFAULT_SERVER_URL = "http://203.0.113.10:8080"

private val Context.sessionDataStore by preferencesDataStore(name = "session")

private object Keys {
    val SERVER_URL = stringPreferencesKey("server_url")
    val TOKEN = stringPreferencesKey("token")
    val EMAIL = stringPreferencesKey("email")
    val DISPLAY_NAME = stringPreferencesKey("display_name")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val PET_ONBOARDING_SHOWN = booleanPreferencesKey("pet_onboarding_shown")
}

data class PersistedSession(
    val serverUrl: String?,
    val token: String?,
    val email: String?,
    val displayName: String?,
    val notificationsEnabled: Boolean?,
    val petOnboardingShown: Boolean?
)

/**
 * Persistiert Login-Token, Server-Adresse und Profildaten, damit man nach
 * einem App-Neustart nicht jedes Mal neu einloggen muss (vorher nur im RAM
 * des ViewModels gehalten).
 */
class SessionStore(private val context: Context) {

    suspend fun load(): PersistedSession {
        val prefs = context.sessionDataStore.data.first()
        return PersistedSession(
            serverUrl = prefs[Keys.SERVER_URL],
            token = prefs[Keys.TOKEN],
            email = prefs[Keys.EMAIL],
            displayName = prefs[Keys.DISPLAY_NAME],
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED],
            petOnboardingShown = prefs[Keys.PET_ONBOARDING_SHOWN]
        )
    }

    suspend fun saveServerUrl(url: String) {
        context.sessionDataStore.edit { it[Keys.SERVER_URL] = url }
    }

    suspend fun saveLogin(token: String, email: String) {
        context.sessionDataStore.edit {
            it[Keys.TOKEN] = token
            it[Keys.EMAIL] = email
        }
    }

    suspend fun saveProfile(displayName: String?, notificationsEnabled: Boolean) {
        context.sessionDataStore.edit { prefs ->
            if (displayName != null) prefs[Keys.DISPLAY_NAME] = displayName
            prefs[Keys.NOTIFICATIONS_ENABLED] = notificationsEnabled
        }
    }

    suspend fun savePetOnboardingShown() {
        context.sessionDataStore.edit { it[Keys.PET_ONBOARDING_SHOWN] = true }
    }

    /** Löscht nur die Login-/Profildaten - die Server-Adresse bleibt erhalten. */
    suspend fun clearLogin() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.NOTIFICATIONS_ENABLED)
        }
    }
}
