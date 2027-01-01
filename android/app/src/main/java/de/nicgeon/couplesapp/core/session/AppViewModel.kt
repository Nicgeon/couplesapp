package de.nicgeon.couplesapp.core.session

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import de.nicgeon.couplesapp.onboarding.OnboardingMode
import de.nicgeon.couplesapp.onboarding.OnboardingPlan
import de.nicgeon.couplesapp.onboarding.OnboardingStep
import de.nicgeon.couplesapp.pairing.PairingRepository
import de.nicgeon.couplesapp.pet.PetRepository
import de.nicgeon.couplesapp.quiz.QuizRepository
import de.nicgeon.couplesapp.voucher.VoucherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val sessionStore = SessionStore(appContext)
    private val database = AppDatabase.getInstance(appContext)
    private val workManager = WorkManager.getInstance(appContext)

    val networkMonitor = NetworkMonitor(application.applicationContext, viewModelScope)

    /** Adresse des Servers; leer, solange beim ersten Start noch keiner gewählt ist (es gibt keinen eingebauten Standard mehr). */
    var serverUrl by mutableStateOf("")
        private set

    /** Ob schon ein Server gewählt ist; sonst fragt die Anmeldung zuerst danach. */
    val hasServer: Boolean get() = serverUrl.isNotEmpty()

    var token by mutableStateOf<String?>(null)
        private set

    var email by mutableStateOf<String?>(null)
        private set

    var displayName by mutableStateOf<String?>(null)
        private set

    var notificationsEnabled by mutableStateOf(true)
        private set

    /** Meilenstein, für den in dieser App-Sitzung schon eine Sternschnuppe geflogen ist. */
    var shotMilestone by mutableStateOf(0)

    /** Welcher Raum der Startseite zuletzt offen war (0 Wohnzimmer, 1 Küche): beim Zurückkommen von Quiz, Gutscheinen usw. derselbe Raum. */
    var homeRoom by mutableStateOf(0)

    /** Wo die Haustiere gerade in der Wohnung sind (nur im Speicher, jedes Telefon würfelt für sich). */
    var petHome = de.nicgeon.couplesapp.home.freshPetHome()
        private set

    /** Welches Tier die Haustier-Seite zeigt (null = eines, das euch braucht, sonst das erste). */
    var shownPetId by mutableStateOf<String?>(null)
    /** Ein Spiel hat den ganzen Bildschirm (Zeichnen im Fokus-Modus): die Navigationsleiste der Startseite verschwindet. */
    var gameFocus by mutableStateOf(false)
    /** Wie weit die Startseite als Liste gescrollt war: beim Zurückkehren von einer Unterseite geht es an derselben Stelle weiter, nicht oben. */
    var homeListScroll: Int = 0

    /** Zuletzt geladene Countdowns (nur im Speicher, gilt nur für diesen Partner): der Wandkalender steht beim Zurückkommen sofort da. Beim Abmelden verworfen. */
    var countdownCache by mutableStateOf<de.nicgeon.couplesapp.countdown.CountdownCache?>(null)

    /** Für welchen Tag und Termin der „Heute ist es so weit!“-Hinweis schon weggetippt wurde („Datum/Name“); nur im Speicher. */
    var countdownBannerDismissed by mutableStateOf<String?>(null)

    /** Der Daten-Export (Konto > Daten und Speicher): lädt die ZIP-Datei in den Zwischenspeicher und merkt sich die fertige Datei; beim Abmelden geleert. */
    val export = de.nicgeon.couplesapp.export.ExportController(appContext, viewModelScope, { apiClient }, { token })

    /** Aktualisierung in der App: der eigene Server bringt die APK seines Releases mit (`GET /app/update`). */
    val update = de.nicgeon.couplesapp.update.UpdateController(
        appContext, viewModelScope, { apiClient }, { token }, de.nicgeon.couplesapp.BuildConfig.VERSION_NAME,
        { sessionStore.loadUpdateDismissed() }, { sessionStore.saveUpdateDismissed(it) }
    )

    /** Zuletzt gewählte Gefühle für „Zuletzt“ in der Auswahl (neueste zuerst); nur auf diesem Gerät, beim Abmelden gelöscht. */
    var recentMoods by mutableStateOf<List<String>>(emptyList())
        private set

    fun rememberMood(id: String) {
        recentMoods = de.nicgeon.couplesapp.mood.MoodRecents.push(recentMoods, id)
        val saved = recentMoods
        viewModelScope.launch { sessionStore.saveRecentMoods(saved) }
    }

    /**
     * Namensschilder in den Räumen, die schon weggetippt sind (Kennungen siehe `ROOM_TAGS`): Ein Schild verschwindet, sobald man das Möbel
     * einmal benutzt hat. Nur auf diesem Gerät, beim Abmelden gelöscht; „Schilder wieder zeigen“ in Konto > Darstellung leert die Menge.
     */
    var seenTags by mutableStateOf<Set<String>>(emptySet())
        private set

    /**
     * Die einmalige Hinweiskarte auf der Startseite („Tippe auf ein Möbel …“): bis die Einstellungen geladen sind gilt sie als gesehen, damit sie nicht
     * kurz aufblitzt. Schließen oder ein Möbel benutzen genügt, danach kommt sie nie wieder; beim Abmelden wird sie wieder scharf.
     */
    var navHintSeen by mutableStateOf(true)
        private set

    fun dismissNavHint() {
        if (navHintSeen) return
        navHintSeen = true
        viewModelScope.launch { sessionStore.saveNavHintSeen(true) }
    }

    fun markTagSeen(id: String) {
        dismissNavHint()
        if (id in seenTags) return
        seenTags = seenTags + id
        val saved = seenTags
        viewModelScope.launch { sessionStore.saveSeenTags(saved) }
    }

    fun showAllTags() {
        seenTags = emptySet()
        viewModelScope.launch { sessionStore.saveSeenTags(emptySet()) }
    }

    // Darstellung (Konto > Darstellung): gilt fürs Gerät, nicht fürs Konto
    var ui by mutableStateOf(UiPrefs())
        private set

    fun updateUi(transform: (UiPrefs) -> UiPrefs) {
        ui = transform(ui)
        viewModelScope.launch { sessionStore.saveUiPrefs(ui) }
    }

    /** Ein Wochenrückblick wurde geöffnet: Der fertige gilt damit als gesehen, die laufende Woche und alte Briefe zählen nicht. */
    fun markReviewOpened(week: String) {
        val seen = de.nicgeon.couplesapp.review.ReviewTiming.seenAfter(week, java.time.LocalDateTime.now(), ui.reviewSeenWeek)
        if (seen != ui.reviewSeenWeek) updateUi { it.copy(reviewSeenWeek = seen) }
    }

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

    // Einrichtung beim ersten Start (Punkt 18): Durchgang und Schritt liegen hier (nicht in der Oberfläche), damit sie einen Sprachwechsel
    // (die Activity startet neu) und das Beenden der App überstehen; gespeichert wird beides im SessionStore.
    var onboardingMode by mutableStateOf(OnboardingMode.DONE)
        private set

    var onboardingStep by mutableStateOf(OnboardingStep.WELCOME)
        private set

    /** Schlüssel der Konten, die auf diesem Gerät schon eingerichtet wurden (siehe [OnboardingPlan.accountKey]). */
    private var onboardedAccounts: List<String> = emptyList()

    /** Beginnt einen Durchgang der Einrichtung am ersten seiner Schritte. */
    fun startOnboarding(mode: OnboardingMode) {
        val first = OnboardingPlan.start(mode)
        if (first == null) { finishOnboarding(); return }
        onboardingMode = mode
        onboardingStep = first
        persistOnboarding()
        // Hat das System Animationen abgeschaltet, startet „Bewegung reduzieren“ an (nie umgekehrt: eine eigene Wahl bleibt)
        if (mode == OnboardingMode.FULL) {
            val scale = android.provider.Settings.Global.getFloat(appContext.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            if (OnboardingPlan.systemReducesMotion(scale) && !ui.reduceMotion) updateUi { it.copy(reduceMotion = true) }
        }
    }

    fun goToOnboardingStep(step: OnboardingStep) {
        onboardingStep = step
        persistOnboarding()
    }

    /** Beendet den Durchgang. Das Konto gilt danach auf diesem Gerät als eingerichtet (die Kurzfassung kommt nicht noch einmal). */
    fun finishOnboarding() {
        onboardingMode = OnboardingMode.DONE
        persistOnboarding()
        email?.let { mail ->
            onboardedAccounts = OnboardingPlan.remember(onboardedAccounts, OnboardingPlan.accountKey(mail))
            val keys = onboardedAccounts
            viewModelScope.launch { sessionStore.saveOnboardedAccounts(keys) }
        }
    }

    private fun persistOnboarding() {
        val mode = onboardingMode
        val step = onboardingStep
        viewModelScope.launch {
            if (mode == OnboardingMode.DONE) sessionStore.saveOnboarding(null, null)
            else sessionStore.saveOnboarding(mode.wire, step.name)
        }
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

    // Tippen auf eine BonBon-Meldung öffnet den Gutschein-Tab (HomeScreen konsumiert das)
    var pendingVouchersOpen by mutableStateOf(false)
        private set

    fun requestVouchersOpen() {
        pendingVouchersOpen = true
    }

    fun consumeVouchersOpenRequest(): Boolean {
        val requested = pendingVouchersOpen
        pendingVouchersOpen = false
        return requested
    }

    // Tippen auf eine Countdown-Meldung öffnet die Countdown-Seite (HomeScreen konsumiert das)
    /** Stand und Zubehör fürs Zuhause (Sparschwein, Zubehör im Zimmer); null, solange nicht geladen. Wird beim Abmelden und Trennen gelöscht. */
    var pointsSummary by mutableStateOf<de.nicgeon.couplesapp.points.PointsSummary?>(null)

    var pendingPointsOpen by mutableStateOf(false)

    fun requestPointsOpen() {
        pendingPointsOpen = true
    }

    fun consumePointsOpenRequest(): Boolean {
        val requested = pendingPointsOpen
        pendingPointsOpen = false
        return requested
    }

    /** Das Jahresgespräch der Pinnwand (für die Heute-Karte): geladen beim Start und mit der Pinnwand; null, solange unbekannt. */
    var yearTalk by mutableStateOf<de.nicgeon.couplesapp.dreams.YearTalk?>(null)

    /** Wie viele Abenteuer-Vorschläge der anderen Person auf mich warten (Heute-Karte, Rucksack, Verteiler); geladen beim Start und bei jeder Meldung dazu. */
    var adventureWaiting by mutableStateOf(0)

    /** Wie viele Danke-Zettel an mich noch gefaltet im Glas liegen (Heute-Karte, Glas, Verteiler); geladen beim Start und bei jeder Meldung dazu. */
    var thanksUnread by mutableStateOf(0)

    /** Lebendige Möbel: was Pinnwand, Rucksack, Glas und Ideenglas im Zuhause zeigen (null, solange noch nicht geladen); siehe `rememberHomeScene`. */
    var homeScene by mutableStateOf<de.nicgeon.couplesapp.home.HomeScene?>(null)

    /** Wie viele gute Nachrichten an mich noch auf meine Antwort warten (Heute-Karte, Verteiler); geladen beim Start und bei jeder Meldung dazu. */
    var goodNewsWaiting by mutableStateOf(0)

    /** „Wenn’s knirscht“: wie viele Sätze der anderen Person noch auf meine Antwort warten (Heute-Karte, Verteiler); geladen beim Start und bei jeder Meldung dazu. */
    var quarrelWaiting by mutableStateOf(0)

    /** „Zusammen offline“ (Roadmap Punkt 29): offene Frage, laufende und zuletzt beendete Zeit; beim Start und bei jeder Meldung dazu. */
    var offline by mutableStateOf<de.nicgeon.couplesapp.offline.OfflineOverview?>(null)

    /** Gesten an der Lampe (Roadmap Punkt 27): die offene an mich (Karte auf der Startseite) und meine letzte samt Antwort; beim Start und bei jeder Meldung dazu. */
    var gestures by mutableStateOf<de.nicgeon.couplesapp.gesture.GesturesOverview?>(null)

    /** Offenes Schreib-Blatt „Freu dich mit mir!“ (null = zu); der `HomeScreen` zeigt es über allen Seiten. */
    var goodNewsCompose by mutableStateOf<de.nicgeon.couplesapp.goodnews.GoodNewsDraft?>(null)

    /** Zählt geteilte gute Nachrichten hoch, damit die offene Seite neu lädt. */
    var goodNewsVersion by mutableStateOf(0)

    /** Die Seite der guten Nachrichten soll gleich die neueste öffnen, die auf mich wartet (Heute-Karte, Meldung). */
    var goodNewsFocus by mutableStateOf(false)
        private set

    fun requestGoodNewsFocus() { goodNewsFocus = true }

    fun consumeGoodNewsFocus(): Boolean = goodNewsFocus.also { goodNewsFocus = false }

    /** Das gerade offene Wochengespräch (für die Heute-Karte, nur Zustände): geladen beim Start, bei jeder Meldung dazu und von der Seite selbst. */
    var weekTalk by mutableStateOf<de.nicgeon.couplesapp.talk.WeekTalk?>(null)

    /** Die Heute-Karte öffnet die Pinnwand gleich mit dem Jahresgespräch (eingelöst von der Pinnwand). */
    var pendingYearTalk by mutableStateOf(false)

    fun requestYearTalk() { pendingYearTalk = true }

    fun consumeYearTalkRequest(): Boolean {
        val requested = pendingYearTalk
        pendingYearTalk = false
        return requested
    }

    /** Ein erfüllter Wunsch: die Punkte-Seite öffnet gleich den Wunschzettel (eingelöst von der Punkte-Seite). */
    var pendingWishesOpen by mutableStateOf(false)

    fun requestWishesOpen() {
        pendingWishesOpen = true
        pendingPointsOpen = true
    }

    fun consumeWishesOpenRequest(): Boolean {
        val requested = pendingWishesOpen
        pendingWishesOpen = false
        return requested
    }

    // Tippen auf eine Listen-Meldung öffnet die Listen (HomeScreen konsumiert das)
    var pendingListsOpen by mutableStateOf(false)

    fun requestListsOpen() {
        pendingListsOpen = true
    }

    fun consumeListsOpenRequest(): Boolean {
        val requested = pendingListsOpen
        pendingListsOpen = false
        return requested
    }

    // Tippen auf eine Spiele-Meldung öffnet die Minispiele (HomeScreen konsumiert das)
    var pendingGamesOpen by mutableStateOf(false)

    fun requestGamesOpen() {
        pendingGamesOpen = true
    }

    fun consumeGamesOpenRequest(): Boolean {
        val requested = pendingGamesOpen
        pendingGamesOpen = false
        return requested
    }

    var pendingCountdownOpen by mutableStateOf(false)
        private set

    fun requestCountdownOpen() {
        pendingCountdownOpen = true
    }

    fun consumeCountdownOpenRequest(): Boolean {
        val requested = pendingCountdownOpen
        pendingCountdownOpen = false
        return requested
    }

    // Tippen auf die Umarmungs-Meldung („Mitmachen“): öffnet den Umarmungs-Bildschirm, sobald die App weiß, ob die Einladung noch offen ist
    var pendingHugOpen by mutableStateOf(false)
        private set

    fun requestHugOpen() {
        pendingHugOpen = true
    }

    fun consumeHugOpenRequest() {
        pendingHugOpen = false
    }

    // Tippen auf ein Widget: wohin die App öffnen soll (siehe widget/WidgetTarget). HomeScreen liest das Ziel und räumt es ab; für Ziele, die erst
    // eine bestimmte Seite braucht (Streak-Karte, Berührungs-Auswahl, Raum), setzt er dort die Anfrage, die diese Seite abholt.
    var pendingTarget by mutableStateOf<String?>(null)
        private set

    fun requestTarget(target: String) {
        pendingTarget = target
    }

    fun consumeTarget(): String? {
        val target = pendingTarget
        pendingTarget = null
        return target
    }

    var pendingStreakSheet by mutableStateOf(false)
        private set

    fun requestStreakSheet() {
        pendingStreakSheet = true
    }

    fun consumeStreakSheetRequest(): Boolean {
        val requested = pendingStreakSheet
        pendingStreakSheet = false
        return requested
    }

    // Vom Verteiler „Erinnerungen“: das Zahnrad öffnet die Fotoquelle, die Zeile „Spielverlauf“ den Verlauf der Minispiele; die Seite löst die Anfrage ein
    var pendingMemorySettings by mutableStateOf(false)
        private set

    fun requestMemorySettings() {
        pendingMemorySettings = true
    }

    fun consumeMemorySettingsRequest(): Boolean {
        val requested = pendingMemorySettings
        pendingMemorySettings = false
        return requested
    }

    var pendingGamesHistory by mutableStateOf(false)
        private set

    fun requestGamesHistory() {
        pendingGamesHistory = true
    }

    fun consumeGamesHistoryRequest(): Boolean {
        val requested = pendingGamesHistory
        pendingGamesHistory = false
        return requested
    }

    var pendingTouchSheet by mutableStateOf(false)
        private set

    fun requestTouchSheet() {
        pendingTouchSheet = true
    }

    fun consumeTouchSheetRequest(): Boolean {
        val requested = pendingTouchSheet
        pendingTouchSheet = false
        return requested
    }

    /** Raum der Startseite, den ein Tipp auf das Widget verlangt (0 Wohnzimmer, 1 Küche); die Startseite blättert dorthin. */
    var pendingRoom by mutableStateOf<Int?>(null)
        private set

    fun requestRoom(room: Int) {
        homeRoom = room
        pendingRoom = room
    }

    fun consumeRoomRequest(): Int? {
        val room = pendingRoom
        pendingRoom = null
        return room
    }

    // Eine andere Seite will direkt eine Unterseite des Kontos öffnen (zum Beispiel „Jahrestag festlegen“ auf der Countdown-Seite):
    // HomeScreen wechselt auf das Konto, AccountScreen übernimmt den Namen der Unterseite.
    var pendingAccountPage by mutableStateOf<String?>(null)
        private set

    fun requestAccountPage(page: String) {
        pendingAccountPage = page
    }

    fun consumeAccountPageRequest(): String? {
        val requested = pendingAccountPage
        pendingAccountPage = null
        return requested
    }

    /** Refresh-Token der Sitzung (nie in der Oberfläche gezeigt); die Erneuerung selbst macht [TokenRefresher]. */
    private var refreshToken: String? = null

    private val refreshListener = object : TokenRefresher.Listener {
        override fun onTokens(accessToken: String, refreshToken: String?) {
            // Vom Hintergrund-Thread: nur den Zustand setzen, gespeichert hat es der Erneuerer schon
            token = accessToken
            if (refreshToken != null) this@AppViewModel.refreshToken = refreshToken
        }

        override fun onSessionLost() {
            viewModelScope.launch { logout() }
        }
    }

    private var cachedApiClient: ApiClient? = null
    private var cachedServerUrl: String? = null

    init {
        TokenRefresher.listener = refreshListener
        viewModelScope.launch {
            val persisted = sessionStore.load()
            persisted.serverUrl?.let { serverUrl = it }
            token = persisted.token
            refreshToken = persisted.refreshToken
            email = persisted.email
            displayName = persisted.displayName
            persisted.notificationsEnabled?.let { notificationsEnabled = it }
            persisted.petOnboardingShown?.let { petOnboardingShown = it }
            onboardedAccounts = persisted.onboardedAccounts
            // Ohne gespeicherten Durchgang (ältere Installation, schon eingerichtet) läuft keiner; ohne Anmeldung gibt es auch keinen
            if (persisted.token != null) {
                onboardingMode = OnboardingMode.fromWire(persisted.onboardingMode)
                onboardingStep = persisted.onboardingStep
                    ?.let { name -> OnboardingStep.entries.firstOrNull { it.name == name } }
                    ?: OnboardingPlan.start(onboardingMode)
                    ?: OnboardingStep.WELCOME
            }
            ui = persisted.ui
            recentMoods = persisted.recentMoods
            seenTags = persisted.seenTags
            navHintSeen = persisted.navHintSeen
            isRestoringSession = false
            // Ältere Installationen haben nur ein langes Token: auf eine Sitzung mit Refresh-Token umstellen
            if (persisted.token != null && persisted.refreshToken == null) {
                TokenRefresher.refresh(appContext, failedToken = null, force = true)
            }
        }
    }

    val apiClient: ApiClient
        get() {
            if (cachedApiClient == null || cachedServerUrl != serverUrl) {
                cachedApiClient = ApiClient(serverUrl, onUnauthorized = { logout() }, refresher = { failed -> TokenRefresher.refresh(appContext, failed) })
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
                cachedPairingRepository = PairingRepository(
                    currentApiClient, database.partnerDao(),
                    clearCouple = { ended -> de.nicgeon.couplesapp.pairing.clearCoupleCache(database, ended) },
                    onCoupleEnded = ::onCoupleEnded
                )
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
                    assertions = { token?.let { currentApiClient.bonbonAssertion(it) } ?: BonBonAssertionResult.Error(t(R.string.core_nicht_angemeldet)) },
                    storage = sessionStore,
                    dao = database.voucherDao(),
                    isOnline = { networkMonitor.isOnline.value }
                )
                voucherRepositoryApiClient = currentApiClient
            }
            return cachedVoucherRepository!!
        }

    /** Prüft, ob unter [url] ein CouplesApp-Server antwortet (für die Frage beim ersten Start); ändert nichts. */
    suspend fun checkServer(url: String): de.nicgeon.couplesapp.auth.ServerAddress.Check {
        val probe = ApiClient(url)
        return try { probe.checkServer() } finally { probe.close() }
    }

    fun changeServerUrl(url: String) {
        // Nur https (http nur im Debug-Build); sonst bleibt die bisherige Adresse
        if (!isAllowedServerUrl(url)) return
        serverUrl = url
        viewModelScope.launch { sessionStore.saveServerUrl(url) }
    }

    /**
     * [registered]: das Konto ist eben erst angelegt worden. Dann beginnt der ganze Rundgang der Einrichtung; beim bloßen Anmelden
     * auf einem Gerät, das das Konto noch nicht kennt, die Kurzfassung (Mitteilungen und Darstellung), mit einem bekannten keiner.
     */
    fun onLoggedIn(newToken: String, newEmail: String, newRefreshToken: String? = null, registered: Boolean = false) {
        token = newToken
        refreshToken = newRefreshToken
        email = newEmail
        viewModelScope.launch {
            sessionStore.saveLogin(newToken, newEmail, newRefreshToken)
            de.nicgeon.couplesapp.widget.WidgetRefresh.request(appContext, delaySeconds = 1)
        }
        val known = OnboardingPlan.accountKey(newEmail) in onboardedAccounts
        val mode = OnboardingPlan.afterLogin(registered, known)
        if (registered) {
            // Ein neues Konto hat noch kein Haustier gewählt (das Merkzeichen gilt für das Gerät und kann vom vorigen Konto übrig sein)
            petOnboardingShown = false
            viewModelScope.launch { sessionStore.savePetOnboardingShown(false) }
        } else {
            // Ein bestehendes Konto, das schon verknüpft ist, hat sein Haustier längst gewählt: kein Haustier-Schritt auf dem neuen Gerät
            viewModelScope.launch {
                val found = apiClient.partnerStatus(newToken) is de.nicgeon.couplesapp.core.network.PartnerStatus.Found
                if (found) markPetOnboardingShown()
            }
        }
        if (mode != OnboardingMode.DONE) startOnboarding(mode)
        // Falls schon ein Zustellweg gewählt ist (z. B. nach erneutem Anmelden): wieder bei BonBon eintragen
        de.nicgeon.couplesapp.push.PushManager.scope.launch { de.nicgeon.couplesapp.push.PushManager.ensureActive(getApplication()) }
    }

    fun updateProfile(newDisplayName: String?, newNotificationsEnabled: Boolean?) {
        if (newDisplayName != null) displayName = newDisplayName
        if (newNotificationsEnabled != null) notificationsEnabled = newNotificationsEnabled
        viewModelScope.launch { sessionStore.saveProfile(displayName, notificationsEnabled) }
    }

    /** Größe des lokalen Zwischenspeichers (Datenbankdateien) in Bytes. */
    fun cacheSizeBytes(): Long {
        val db = appContext.getDatabasePath("couples.db")
        return listOf(db, java.io.File(db.path + "-wal"), java.io.File(db.path + "-shm")).sumOf { if (it.exists()) it.length() else 0L }
    }

    /** Anzahl Änderungen, die noch auf ein Nachsenden warten (Offline-Warteschlange). */
    suspend fun pendingChangeCount(): Int = database.pendingActionDao().count()

    /**
     * Leert den Zwischenspeicher (Stimmungen, Quiz, Gutscheine, Haustier). Die Daten auf dem Server bleiben,
     * die Seiten laden sie beim nächsten Öffnen neu. Mit wartenden Offline-Änderungen wird nicht geleert,
     * sonst gingen sie verloren.
     */
    suspend fun clearLocalCache(): Result<Unit> = runCatching {
        val pending = pendingChangeCount()
        if (pending > 0) error(t(R.string.core_es_warten_noch_aenderungen_auf, pending))
        withContext(Dispatchers.IO) { database.clearAllTables() }
        // Der Stand der Widgets ist auch ein Zwischenspeicher: leeren und gleich neu laden
        runCatching { de.nicgeon.couplesapp.widget.WidgetStore(appContext).clear() }
        de.nicgeon.couplesapp.widget.WidgetRefresh.request(appContext, delaySeconds = 1)
    }

    /** Das Paar ist aufgelöst: die Widgets zeigen sofort nichts mehr von ihm (nicht erst beim nächsten Durchgang). */
    fun clearWidgetData() {
        viewModelScope.launch {
            runCatching {
                de.nicgeon.couplesapp.widget.WidgetStore(appContext).save(de.nicgeon.couplesapp.widget.WidgetSnapshot(loggedIn = true, updatedAt = System.currentTimeMillis()))
                de.nicgeon.couplesapp.widget.updateAllWidgets(appContext)
            }
        }
    }

    /** Löscht das Konto auf dem Server und danach alle lokalen Daten; bei Erfolg ist man abgemeldet. */
    suspend fun deleteAccount(password: String): Result<Unit> {
        val currentToken = token ?: return Result.failure(IllegalStateException(t(R.string.core_nicht_angemeldet)))
        val result = apiClient.deleteAccount(currentToken, password)
        if (result.isSuccess) {
            withContext(Dispatchers.IO) { database.clearAllTables() }
            // Auch die Merkhilfe „auf diesem Gerät eingerichtet“ gehört zu den Daten des gelöschten Kontos
            email?.let { mail ->
                val key = OnboardingPlan.accountKey(mail)
                onboardedAccounts = onboardedAccounts.filter { it != key }
                sessionStore.saveOnboardedAccounts(onboardedAccounts)
            }
            logout()
        }
        return result.map { }
    }

    /** Zählt hoch, wenn eine Beziehung endet oder eine andere beginnt: Die Startseite beginnt dann von vorn und lädt alles neu (siehe `MainActivity`). */
    var coupleVersion by mutableIntStateOf(0)
        private set

    /** Selbst getrennt (Konto > Paar). Läuft hier, weil die Seite dabei verschwindet. */
    fun unpaired() { viewModelScope.launch { pairingRepository.onUnpaired() } }

    /** Was die App im Speicher über das Paar weiß. */
    private fun forgetCouple() {
        countdownCache = null
        pointsSummary = null
        yearTalk = null
        weekTalk = null
        adventureWaiting = 0
        thanksUnread = 0
        homeScene = null
        petHome = de.nicgeon.couplesapp.home.freshPetHome()
        shownPetId = null
        goodNewsWaiting = 0
        quarrelWaiting = 0
        gestures = null
        offline = null
        goodNewsCompose = null
        goodNewsFocus = false
        homeListScroll = 0
        countdownBannerDismissed = null
    }

    /**
     * Die Beziehung ist zu Ende oder eine andere hat begonnen (egal, wer getrennt hat). Den Zwischenspeicher hat das [PairingRepository] schon geleert; hier folgt
     * der Rest, und das nächste Paar wählt sein Haustier wieder selbst.
     */
    private fun onCoupleEnded() {
        forgetCouple()
        petOnboardingShown = false
        coupleVersion++
        clearWidgetData()
        viewModelScope.launch {
            sessionStore.savePetOnboardingShown(false)
            // Gutscheine gehören zum Paar: Sitzung und Zwischenspeicher verwerfen
            runCatching { voucherRepository.onUnpaired() }
            runCatching { de.nicgeon.couplesapp.memories.PhotoLoader.clear(getApplication()) }
            runCatching { de.nicgeon.couplesapp.quarrel.QuarrelReminder.cancelAll(getApplication()) }
            runCatching { de.nicgeon.couplesapp.offline.OfflineQuiet.clear(getApplication()) }
            de.nicgeon.couplesapp.widget.WidgetRefresh.request(appContext, delaySeconds = 1)
        }
    }

    fun logout() {
        val oldToken = token // für das Abmelden der Zustellwege unten
        token = null
        refreshToken = null
        email = null
        displayName = null
        notificationsEnabled = true
        forgetCouple()
        recentMoods = emptyList()
        seenTags = emptySet()
        // Wer sich neu anmeldet, sieht die Hinweiskarte wieder (sie kommt nur in der Startseite, nie auf dem Anmeldebildschirm)
        navHintSeen = false
        onboardingMode = OnboardingMode.DONE
        onboardingStep = OnboardingStep.WELCOME
        export.clear()
        update.clear()
        viewModelScope.launch {
            // Erst die BonBon-Sitzung beenden und den Gutschein-Cache leeren (liest das Token noch),
            // dann die Login-Daten löschen.
            try {
                // Zustellweg bei BonBon löschen (solange das Token noch gilt) und bei der Verteil-App abmelden
                val ctx = getApplication<Application>()
                de.nicgeon.couplesapp.notify.NotifStore(ctx).loadPush().deviceId?.let { id ->
                    voucherRepository.unregisterPushStored(id)
                    oldToken?.let { t -> runCatching { apiClient.deletePush(t, id) } }
                }
                // Sitzung auf dem Server beenden, damit das Token auch gestohlen nichts mehr kann
                oldToken?.let { t -> runCatching { apiClient.logout(t) } }
                de.nicgeon.couplesapp.push.PushManager.stopTransports(ctx)
                voucherRepository.onLoggedOut()
            } finally {
                sessionStore.clearLogin()
                // Stimmungen, Haustier, Quiz und wartende Änderungen gehören zu diesem Konto: Ein anderes auf demselben Gerät darf sie weder sehen noch nachsenden
                runCatching { withContext(Dispatchers.IO) { database.clearAllTables() } }
                // Keine Fotos des Paars auf dem Gerät zurücklassen
                de.nicgeon.couplesapp.memories.PhotoLoader.clear(getApplication())
                // Der Merkzettel der Mitteilungen gehört zur Sitzung (die Prüfung selbst tut ohne Login nichts)
                de.nicgeon.couplesapp.notify.NotifStore(getApplication()).clearState()
                // Keine Erinnerung an eine Auszeit für die nächste Person auf dem Gerät
                runCatching { de.nicgeon.couplesapp.quarrel.QuarrelReminder.cancelAll(getApplication()) }
                runCatching { de.nicgeon.couplesapp.offline.OfflineQuiet.clear(getApplication()) }
                // Nichts vom Paar bleibt auf dem Startbildschirm stehen: die Widgets zeigen wieder „Bitte in der App einloggen“
                runCatching {
                    de.nicgeon.couplesapp.widget.WidgetStore(getApplication()).clear()
                    de.nicgeon.couplesapp.widget.updateAllWidgets(getApplication())
                }
            }
        }
    }
}
