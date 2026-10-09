package de.nicgeon.couplesapp.core.session

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.core.data.NetworkMonitor
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.BonBonAssertionResult
import de.nicgeon.couplesapp.mood.MoodRepository
import de.nicgeon.couplesapp.pairing.PairingRepository
import de.nicgeon.couplesapp.pet.PetRepository
import de.nicgeon.couplesapp.quiz.QuizRepository
import de.nicgeon.couplesapp.voucher.VoucherRepository
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val sessionStore = SessionStore(appContext)
    private val database = AppDatabase.getInstance(appContext)
    private val workManager = WorkManager.getInstance(appContext)

    val networkMonitor = NetworkMonitor(application.applicationContext, viewModelScope)

    var serverUrl by mutableStateOf(DEFAULT_SERVER_URL)
        private set

    var token by mutableStateOf<String?>(null)
        private set

    var email by mutableStateOf<String?>(null)
        private set

    var displayName by mutableStateOf<String?>(null)
        private set

    var notificationsEnabled by mutableStateOf(true)
        private set

    // Ob der Haustier-Onboarding-Dialog (Name/Tierart direkt nach dem
    // Pairing) schon gezeigt wurde - persistiert, damit er nie wieder
    // ungefragt aufpoppt (übers Zahnrad auf der Haustier-Szene bleibt er
    // jederzeit erreichbar).
    var petOnboardingShown by mutableStateOf(false)
        private set

    fun markPetOnboardingShown() {
        petOnboardingShown = true
        viewModelScope.launch { sessionStore.savePetOnboardingShown() }
    }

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

    // Angefragt vom Homescreen-Widget (Tap auf die eigene Mood-Kachel öffnet
    // die App und soll direkt die Mood-Auswahl aufklappen). HomeScreen liest
    // das nur (um auf den Start-Tab zu wechseln), LivingRoomScreen konsumiert es.
    var pendingMoodPickerOpen by mutableStateOf(false)
        private set

    fun requestMoodPickerOpen() {
        pendingMoodPickerOpen = true
    }

    fun consumeMoodPickerOpenRequest(): Boolean {
        val requested = pendingMoodPickerOpen
        pendingMoodPickerOpen = false
        return requested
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
            persisted.petOnboardingShown?.let { petOnboardingShown = it }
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

    private var cachedMoodRepository: MoodRepository? = null
    private var moodRepositoryApiClient: ApiClient? = null

    val moodRepository: MoodRepository
        get() {
            val currentApiClient = apiClient
            if (cachedMoodRepository == null || moodRepositoryApiClient !== currentApiClient) {
                cachedMoodRepository = MoodRepository(
                    apiClient = currentApiClient,
                    moodDao = database.moodDao(),
                    pendingActionDao = database.pendingActionDao(),
                    workManager = workManager,
                    isOnline = { networkMonitor.isOnline.value },
                    context = appContext
                )
                moodRepositoryApiClient = currentApiClient
            }
            return cachedMoodRepository!!
        }

    private var cachedPairingRepository: PairingRepository? = null
    private var pairingRepositoryApiClient: ApiClient? = null

    val pairingRepository: PairingRepository
        get() {
            val currentApiClient = apiClient
            if (cachedPairingRepository == null || pairingRepositoryApiClient !== currentApiClient) {
                cachedPairingRepository = PairingRepository(currentApiClient, database.partnerDao())
                pairingRepositoryApiClient = currentApiClient
            }
            return cachedPairingRepository!!
        }

    private var cachedQuizRepository: QuizRepository? = null
    private var quizRepositoryApiClient: ApiClient? = null

    val quizRepository: QuizRepository
        get() {
            val currentApiClient = apiClient
            if (cachedQuizRepository == null || quizRepositoryApiClient !== currentApiClient) {
                cachedQuizRepository = QuizRepository(
                    apiClient = currentApiClient,
                    quizDao = database.quizDao(),
                    pendingActionDao = database.pendingActionDao(),
                    workManager = workManager,
                    isOnline = { networkMonitor.isOnline.value }
                )
                quizRepositoryApiClient = currentApiClient
            }
            return cachedQuizRepository!!
        }

    private var cachedPetRepository: PetRepository? = null
    private var petRepositoryApiClient: ApiClient? = null

    val petRepository: PetRepository
        get() {
            val currentApiClient = apiClient
            if (cachedPetRepository == null || petRepositoryApiClient !== currentApiClient) {
                cachedPetRepository = PetRepository(
                    apiClient = currentApiClient,
                    petDao = database.petDao(),
                    pendingActionDao = database.pendingActionDao(),
                    workManager = workManager,
                    isOnline = { networkMonitor.isOnline.value }
                )
                petRepositoryApiClient = currentApiClient
            }
            return cachedPetRepository!!
        }

    private var cachedVoucherRepository: VoucherRepository? = null
    private var voucherRepositoryApiClient: ApiClient? = null

    val voucherRepository: VoucherRepository
        get() {
            val currentApiClient = apiClient
            if (cachedVoucherRepository == null || voucherRepositoryApiClient !== currentApiClient) {
                cachedVoucherRepository = VoucherRepository(
                    assertions = { token?.let { currentApiClient.bonbonAssertion(it) } ?: BonBonAssertionResult.Error("Nicht angemeldet") },
                    storage = sessionStore,
                    dao = database.voucherDao(),
                    isOnline = { networkMonitor.isOnline.value }
                )
                voucherRepositoryApiClient = currentApiClient
            }
            return cachedVoucherRepository!!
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
        viewModelScope.launch {
            // Erst die BonBon-Sitzung beenden und den Gutschein-Cache leeren (liest das Token noch),
            // dann die Login-Daten löschen.
            try {
                voucherRepository.onLoggedOut()
            } finally {
                sessionStore.clearLogin()
            }
        }
    }
}
