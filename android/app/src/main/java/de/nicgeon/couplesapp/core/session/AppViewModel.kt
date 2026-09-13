package de.nicgeon.couplesapp.core.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import de.nicgeon.couplesapp.core.network.ApiClient

class AppViewModel : ViewModel() {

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

    val isLoggedIn: Boolean
        get() = token != null

    private var cachedApiClient: ApiClient? = null
    private var cachedServerUrl: String? = null

    val apiClient: ApiClient
        get() {
            if (cachedApiClient == null || cachedServerUrl != serverUrl) {
                cachedApiClient = ApiClient(serverUrl)
                cachedServerUrl = serverUrl
            }
            return cachedApiClient!!
        }

    fun changeServerUrl(url: String) {
        serverUrl = url
    }

    fun onLoggedIn(newToken: String, newEmail: String) {
        token = newToken
        email = newEmail
    }

    fun updateProfile(newDisplayName: String?, newNotificationsEnabled: Boolean?) {
        if (newDisplayName != null) displayName = newDisplayName
        if (newNotificationsEnabled != null) notificationsEnabled = newNotificationsEnabled
    }

    fun logout() {
        token = null
        email = null
        displayName = null
        notificationsEnabled = true
    }
}
