package de.nicgeon.couplesapp.core.session

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.nicgeon.couplesapp.core.network.ApiClient
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStore = SessionStore(application.applicationContext)

    var serverUrl by mutableStateOf("http://203.0.113.10:8080")
        private set

    var token by mutableStateOf<String?>(null)
        private set

    var email by mutableStateOf<String?>(null)
        private set

    var displayName by mutableStateOf<String?>(null)
        private set

    var notificationsEnabled by mutableStateOf(true)
        private set

    // Solange true, wurde die persistierte Session noch nicht geladen - die
    // Navigation soll in dieser Zeit nicht schon Richtung Login umschalten
    // (siehe AppNavHost).
    var isRestoringSession by mutableStateOf(true)
        private set

    val isLoggedIn: Boolean
        get() = token != null

    // Code aus einem geöffneten Einladungslink (couplesapp://join/<code>),
    // bis er auf dem Pairing-Screen ins Eingabefeld übernommen wurde.
    var pendingJoinCode by mutableStateOf<String?>(null)
        private set

    fun onJoinLinkOpened(code: String) {
        pendingJoinCode = code
    }

    fun consumePendingJoinCode(): String? {
        val code = pendingJoinCode
        pendingJoinCode = null
        return code
    }

    private var cachedApiClient: ApiClient? = null
    private var cachedServerUrl: String? = null

    init {
        viewModelScope.launch {
            val persisted = sessionStore.load()
            persisted.serverUrl?.let { serverUrl = it }
            token = persisted.token
            email = persisted.email
            displayName = persisted.displayName
            persisted.notificationsEnabled?.let { notificationsEnabled = it }
            isRestoringSession = false
        }
    }

    val apiClient: ApiClient
        get() {
            if (cachedApiClient == null || cachedServerUrl != serverUrl) {
                cachedApiClient = ApiClient(serverUrl, onUnauthorized = { logout() })
                cachedServerUrl = serverUrl
            }
            return cachedApiClient!!
        }

    fun changeServerUrl(url: String) {
        serverUrl = url
        viewModelScope.launch { sessionStore.saveServerUrl(url) }
    }

    fun onLoggedIn(newToken: String, newEmail: String) {
        token = newToken
        email = newEmail
        viewModelScope.launch { sessionStore.saveLogin(newToken, newEmail) }
    }

    fun updateProfile(newDisplayName: String?, newNotificationsEnabled: Boolean?) {
        if (newDisplayName != null) displayName = newDisplayName
        if (newNotificationsEnabled != null) notificationsEnabled = newNotificationsEnabled
        viewModelScope.launch { sessionStore.saveProfile(displayName, notificationsEnabled) }
    }

    fun logout() {
        token = null
        email = null
        displayName = null
        notificationsEnabled = true
        viewModelScope.launch { sessionStore.clearLogin() }
    }
}
