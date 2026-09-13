package de.nicgeon.couplesapp.core.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import de.nicgeon.couplesapp.core.network.ApiClient

/**
 * Zentraler Zustand der App: wer ist eingeloggt, mit welchem Server reden wir,
 * wie heißt/mag der Nutzer es. Lebt so lange wie die MainActivity (übersteht
 * Bildschirmrotationen), nicht aber einen App-Neustart - Token/Server werden
 * aktuell NICHT dauerhaft gespeichert. Das wäre ein guter nächster Schritt
 * (z.B. mit Jetpack DataStore), aber bewusst nicht Teil dieses Umbaus.
 *
 * Jeder neue Screen (Pet, Anstupsen, ...) kann sich einfach diesen einen
 * ViewModel per androidx.lifecycle.viewmodel.compose.viewModel() holen,
 * statt Token & Co. durch mehrere Screen-Ebenen als Parameter durchzureichen.
 */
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

    // Wird nur neu erzeugt, wenn sich die Server-Adresse tatsächlich ändert -
    // ApiClient hält intern einen HttpClient, den man nicht bei jedem Zugriff
    // neu aufbauen möchte.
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
