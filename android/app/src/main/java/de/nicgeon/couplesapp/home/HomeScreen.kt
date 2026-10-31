package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.pairing.shownName
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.account.AccountScreen
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.onboarding.OnboardingPlan
import de.nicgeon.couplesapp.onboarding.OnboardingScreen
import de.nicgeon.couplesapp.pairing.PairingScreen
import de.nicgeon.couplesapp.pet.PetDetailScreen
import de.nicgeon.couplesapp.quiz.QuizScreen
import de.nicgeon.couplesapp.voucher.VoucherScreen
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private const val TAB_START = 0
private const val TAB_QUIZ = 1
private const val TAB_PET = 2
private const val TAB_VOUCHERS = 3
private const val TAB_ACCOUNT = 4

// Kein Eintrag in der Leiste: Erinnerungen öffnet man über den Bilderrahmen oder die Liste auf der Startseite
private const val TAB_MEMORIES = 5
private const val TAB_DAILY = 6
private const val TAB_REVIEW = 7
private const val TAB_RECAP = 8
private const val TAB_LISTS = 9
private const val TAB_COUNTDOWN = 10
private const val TAB_POINTS = 11
private const val TAB_MOOD_HISTORY = 12
private const val TAB_GAMES = 13

@Composable
fun HomeScreen(viewModel: AppViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    // Woche, die Story und Detailseite zeigen (null = laufende bzw. die gerade bereitliegende)
    var recapWeek by remember { mutableStateOf<String?>(null) }
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    // Widget-Tap auf die eigene Mood-Kachel soll auf den Start-Tab
    // wechseln, falls man gerade auf Konto ist - LivingRoomScreen
    // übernimmt (konsumiert) die eigentliche Anfrage, um die Auswahl zu öffnen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.pendingMoodPickerOpen) selectedTab = TAB_START
    }

    // Tippen auf eine Gutschein-Meldung öffnet den Gutschein-Tab
    LaunchedEffect(viewModel.pendingVouchersOpen) {
        if (viewModel.consumeVouchersOpenRequest()) selectedTab = TAB_VOUCHERS
    }

    // Tippen auf eine Countdown-Meldung öffnet die Countdown-Seite
    LaunchedEffect(viewModel.pendingCountdownOpen) {
        if (viewModel.consumeCountdownOpenRequest()) selectedTab = TAB_COUNTDOWN
    }

    // Tippen auf eine Listen-Meldung öffnet die Listen
    LaunchedEffect(viewModel.pendingListsOpen) {
        if (viewModel.consumeListsOpenRequest()) selectedTab = TAB_LISTS
    }

    // Tippen auf eine Spiele-Meldung öffnet die Minispiele
    LaunchedEffect(viewModel.pendingGamesOpen) {
        if (viewModel.consumeGamesOpenRequest()) selectedTab = TAB_GAMES
    }

    // Tippen auf eine Punkte-Meldung öffnet die Punkte
    LaunchedEffect(viewModel.pendingPointsOpen) {
        if (viewModel.consumePointsOpenRequest()) selectedTab = TAB_POINTS
    }

    // Tippen auf ein Widget oder eine Mitteilung: zur passenden Seite. Ziele, die eine Seite erst öffnen muss (Streak-Karte, Berührungs-Auswahl, Raum), legen dort eine Anfrage ab.
    LaunchedEffect(viewModel.pendingTarget) {
        val target = viewModel.consumeTarget() ?: return@LaunchedEffect
        selectedTab = when (target) {
            de.nicgeon.couplesapp.widget.WidgetTarget.PET -> TAB_PET
            de.nicgeon.couplesapp.widget.WidgetTarget.DAILY -> TAB_DAILY
            de.nicgeon.couplesapp.widget.WidgetTarget.COUNTDOWN -> TAB_COUNTDOWN
            de.nicgeon.couplesapp.widget.WidgetTarget.QUIZ -> TAB_QUIZ
            de.nicgeon.couplesapp.widget.WidgetTarget.MEMORIES -> TAB_MEMORIES
            de.nicgeon.couplesapp.widget.WidgetTarget.POINTS -> TAB_POINTS
            de.nicgeon.couplesapp.widget.WidgetTarget.REVIEW -> TAB_RECAP
            else -> TAB_START
        }
        // Wie der Vogel auf dem Bilderrahmen: die Story der Woche, die gerade bereitliegt
        if (target == de.nicgeon.couplesapp.widget.WidgetTarget.REVIEW) recapWeek = de.nicgeon.couplesapp.review.ReviewTiming.badgeWeek(java.time.LocalDateTime.now())?.toString()
        when (target) {
            de.nicgeon.couplesapp.widget.WidgetTarget.MOOD -> viewModel.requestMoodPickerOpen()
            de.nicgeon.couplesapp.widget.WidgetTarget.STREAK -> viewModel.requestStreakSheet()
            de.nicgeon.couplesapp.widget.WidgetTarget.TOUCH -> viewModel.requestTouchSheet()
            de.nicgeon.couplesapp.widget.WidgetTarget.KITCHEN -> viewModel.requestRoom(1)
            de.nicgeon.couplesapp.widget.WidgetTarget.HOME -> viewModel.requestRoom(0)
        }
    }

    // „Jahrestag festlegen“ auf der Countdown-Seite führt direkt zu Konto > Paar
    LaunchedEffect(viewModel.pendingAccountPage) {
        if (viewModel.pendingAccountPage != null) selectedTab = TAB_ACCOUNT
    }

    // Zurück führt von jeder Unterseite (Quiz, Haustier, Gutscheine, Frage des Tages, Listen, Konto ...) erst auf die Startseite und
    // erst von dort aus der App. Seiten mit eigenem Zurück (Konto-Unterseiten, Listen-Detail, Story) gehen vor, weil sie später dranhängen.
    androidx.activity.compose.BackHandler(enabled = selectedTab != TAB_START) { selectedTab = TAB_START }

    // Die Story füllt den ganzen Bildschirm, ohne Navigationsleiste
    if (selectedTab == TAB_RECAP) {
        viewModel.token?.let { token ->
            de.nicgeon.couplesapp.review.RecapScreen(
                viewModel = viewModel, token = token, week = recapWeek,
                onClose = { recapWeek = null; selectedTab = TAB_START },
                onDetails = { selectedTab = TAB_REVIEW }
            )
        }
        return
    }

    val tokenForTouch = viewModel.token
    val touch = remember(tokenForTouch) { tokenForTouch?.let { de.nicgeon.couplesapp.touch.TouchController(viewModel.apiClient, it) } }
    val touchPartner by remember(tokenForTouch) { tokenForTouch?.let { viewModel.pairingRepository.observePartnerStatus(it) } ?: kotlinx.coroutines.flow.flowOf(null) }.collectAsState(initial = null)
    val touchPartnerInfo = ((touchPartner as? de.nicgeon.couplesapp.core.data.Resource<*>)?.data as? de.nicgeon.couplesapp.core.network.PartnerStatus.Found)?.partner
    val touchPartnerName = touchPartnerInfo?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    // Nur mit Partner halten wir die Live-Verbindung für Berührungen offen
    LaunchedEffect(touch, touchPartnerInfo != null) { if (touch != null && touchPartnerInfo != null) touch.run() }

    // Die Berührungs-Auswahl öffnen, wenn ein Widget es verlangt (die Umarmung braucht die App)
    LaunchedEffect(viewModel.pendingTouchSheet, touch, touchPartnerInfo != null) {
        if (viewModel.pendingTouchSheet && touch != null && touchPartnerInfo != null && viewModel.consumeTouchSheetRequest()) touch.sheetOpen = true
    }

    // Verknüpft, aber das gemeinsame Haustier noch nicht gewählt (zum Beispiel weil der Rundgang ohne Partner endete): der einzelne Haustier-Schritt
    if (OnboardingPlan.petStepDue(viewModel.onboardingMode, touchPartnerInfo != null, viewModel.petOnboardingShown)) {
        OnboardingScreen(viewModel = viewModel, petOnly = true)
        return
    }

    // Die Dekoration zum Jahrestag kennen auch die Seiten unter der Startseite (das Haustier trägt am Jahrestag seinen Hut)
    val anniversaryDeco = de.nicgeon.couplesapp.countdown.rememberAnniversaryDeco(viewModel)
    androidx.compose.runtime.CompositionLocalProvider(
        de.nicgeon.couplesapp.touch.LocalTouchController provides (if (touchPartnerInfo != null) touch else null),
        de.nicgeon.couplesapp.countdown.LocalAnniversaryDeco provides anniversaryDeco
    ) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        // Schlanke Leiste: Start, in der Mitte der Berührungs-Knopf, Konto. Quiz, Haustier, Gutscheine usw. liegen als Möbel in den Räumen.
        bottomBar = {
            // Beim Zeichnen im Fokus-Modus bleibt der Platz für das Blatt: keine Leiste
            if (!viewModel.gameFocus) NavigationBar {
                NavigationBarItem(
                    selected = selectedTab != TAB_ACCOUNT,
                    onClick = { selectedTab = TAB_START },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    label = { Text(t(R.string.home_start), maxLines = 1) }
                )
                Box(Modifier.weight(1f).height(64.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    de.nicgeon.couplesapp.touch.TouchFab()
                }
                NavigationBarItem(
                    selected = selectedTab == TAB_ACCOUNT,
                    onClick = { selectedTab = TAB_ACCOUNT },
                    icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    label = { Text(t(R.string.common_konto), maxLines = 1) }
                )
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            // Sichtbar über beiden Tabs: die Screens selbst blockieren nicht,
            // zeigen aber zuletzt bekannte Daten - dieser Hinweis erklärt, warum.
            if (!isOnline) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        t(R.string.home_offline_zeige_zuletzt_bekannten_stan),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            when (selectedTab) {
                TAB_START -> PairingScreen(
                    viewModel = viewModel,
                    onOpenQuiz = { selectedTab = TAB_QUIZ },
                    onOpenPet = { selectedTab = TAB_PET },
                    onOpenVouchers = { selectedTab = TAB_VOUCHERS },
                    onOpenAccount = { selectedTab = TAB_ACCOUNT },
                    onOpenMemories = { selectedTab = TAB_MEMORIES },
                    onOpenDaily = { selectedTab = TAB_DAILY },
                    onOpenLists = { selectedTab = TAB_LISTS },
                    onOpenCountdown = { selectedTab = TAB_COUNTDOWN },
                    onOpenPoints = { selectedTab = TAB_POINTS },
                    onOpenMoodHistory = { selectedTab = TAB_MOOD_HISTORY },
                    onOpenGames = { selectedTab = TAB_GAMES },
                    onOpenReview = { recapWeek = de.nicgeon.couplesapp.review.ReviewTiming.badgeWeek(java.time.LocalDateTime.now())?.toString(); selectedTab = TAB_RECAP }
                )
                TAB_REVIEW -> viewModel.token?.let { token ->
                    // Liegt ein Rückblick bereit (Sonntagabend/Montag), öffnet er genau diese Woche, sonst die laufende
                    val week = de.nicgeon.couplesapp.review.ReviewTiming.badgeWeek(java.time.LocalDateTime.now())?.toString()
                    de.nicgeon.couplesapp.review.ReviewScreen(
                        viewModel = viewModel, token = token, initialWeek = recapWeek ?: week, onBack = { selectedTab = TAB_START },
                        onStory = { w -> recapWeek = w; selectedTab = TAB_RECAP }
                    )
                }
                TAB_DAILY -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.daily.DailyScreen(viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START })
                }
                TAB_MEMORIES -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.memories.MemoriesScreen(viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START })
                }
                TAB_GAMES -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.games.GamesScreen(viewModel = viewModel, token = token, partnerName = touchPartnerName, coupleLanguage = touchPartnerInfo?.gameLanguage, onBack = { selectedTab = TAB_START })
                }
                TAB_MOOD_HISTORY -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.mood.MoodHistoryScreen(viewModel = viewModel, token = token, partnerName = touchPartnerName, onBack = { selectedTab = TAB_START })
                }
                TAB_LISTS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.lists.ListsScreen(viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START })
                }
                TAB_COUNTDOWN -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.countdown.CountdownScreen(
                        viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START },
                        onOpenCouple = { viewModel.requestAccountPage(de.nicgeon.couplesapp.account.ACCOUNT_PAGE_COUPLE) }
                    )
                }
                TAB_POINTS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.points.PointsScreen(viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START })
                }
                TAB_QUIZ -> QuizScreen(viewModel = viewModel)
                TAB_PET -> viewModel.token?.let { token ->
                    PetDetailScreen(viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START })
                }
                TAB_VOUCHERS -> VoucherScreen(viewModel = viewModel)
                TAB_ACCOUNT -> AccountScreen(viewModel = viewModel)
            }
        }
    }
    // Eine Einladung oder „du bist dran“, während die App offen ist (dann zeigt Android keine Mitteilung)
    de.nicgeon.couplesapp.games.GameHintHost(
        partnerName = touchPartnerInfo?.shownName()?.takeIf { it.isNotEmpty() }, onGamesTab = selectedTab == TAB_GAMES,
        hapticsOn = viewModel.ui.gameHaptics, onOpen = { selectedTab = TAB_GAMES }
    )
    if (touch != null && touchPartnerInfo != null) {
        viewModel.token?.let { de.nicgeon.couplesapp.touch.TouchOverlays(touch, viewModel, it, touchPartnerName) }
    }
    }
    }
}
