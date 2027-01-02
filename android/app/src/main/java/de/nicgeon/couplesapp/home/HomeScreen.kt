package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.pairing.pairedOn
import de.nicgeon.couplesapp.pairing.shownName
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.MaterialTheme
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



@Composable
fun HomeScreen(viewModel: AppViewModel) {
    var selectedTab by remember { mutableIntStateOf(TAB_START) }
    // Woche, die Story und Detailseite zeigen (null = laufende bzw. die gerade bereitliegende)
    var recapWeek by remember { mutableStateOf<String?>(null) }
    // Woche des Wochengesprächs, das die Seite zeigt (null = das gerade offene)
    var talkWeek by remember { mutableStateOf<String?>(null) }
    // Eine Seite, die man über einen Verteiler („Ihr zwei“, „Erinnerungen“) geöffnet hat, führt mit „Zurück“ wieder dorthin; sonst auf die Startseite
    var returnTo by remember { mutableIntStateOf(TAB_START) }
    // Eine Seite, die man aus einer anderen Seite heraus öffnet (Story und Wochengespräch aus dem Brief der Woche), führt mit „Zurück“ dorthin
    var parentTab by remember { mutableStateOf<Int?>(null) }
    val open: (Int, Int) -> Unit = { tab, from -> parentTab = null; returnTo = if (tab == TAB_START) TAB_START else returnToFor(from); selectedTab = tab }
    val go: (Int) -> Unit = { tab -> open(tab, TAB_START) }
    val child: (Int) -> Unit = { tab -> parentTab = selectedTab; selectedTab = tab }
    // Wechselt innerhalb derselben Ebene (Story → Brief oder Gespräch): der Rückweg bleibt, außer er führte auf die Seite selbst
    val replace: (Int) -> Unit = { tab -> if (parentTab == tab) parentTab = null; selectedTab = tab }
    val back: () -> Unit = {
        val parent = parentTab
        if (parent != null) { parentTab = null; selectedTab = parent }
        else { selectedTab = backTarget(selectedTab, returnTo); returnTo = TAB_START }
    }
    // Eine Zeile eines Verteilers: dieselben Seiten wie die Möbel, mit dem Verteiler als Rückweg. Die Streak-Karte liegt auf der Startseite.
    val openFromHub: (Int, HubTarget) -> Unit = { hub, target ->
        // Was die Seite beim Öffnen einlösen soll (Streak-Karte, Fotoquelle, Verlauf) oder vergessen soll (die Woche der letzten Story)
        when (target) {
            HubTarget.STREAK -> viewModel.requestStreakSheet()
            HubTarget.MEMORY_SETTINGS -> viewModel.requestMemorySettings()
            HubTarget.GAMES_HISTORY -> viewModel.requestGamesHistory()
            HubTarget.REVIEW -> recapWeek = null
            HubTarget.WEEK_TALK -> talkWeek = null
            // Der Verteiler nennt das Tier, das euch braucht: genau das zeigt dann die Seite
            HubTarget.PET -> viewModel.shownPetId = null
            else -> Unit
        }
        hubTab(target)?.let { open(it, hub) }
    }
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    // Widget-Tap auf die eigene Mood-Kachel soll auf den Start-Tab
    // wechseln, falls man gerade auf Konto ist - LivingRoomScreen
    // übernimmt (konsumiert) die eigentliche Anfrage, um die Auswahl zu öffnen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.pendingMoodPickerOpen) go(TAB_START)
    }

    // Tippen auf eine Gutschein-Meldung öffnet den Gutschein-Tab
    LaunchedEffect(viewModel.pendingVouchersOpen) {
        if (viewModel.consumeVouchersOpenRequest()) go(TAB_VOUCHERS)
    }

    // Tippen auf eine Countdown-Meldung öffnet die Countdown-Seite
    LaunchedEffect(viewModel.pendingCountdownOpen) {
        if (viewModel.consumeCountdownOpenRequest()) go(TAB_COUNTDOWN)
    }

    // Tippen auf eine Listen-Meldung öffnet die Listen
    LaunchedEffect(viewModel.pendingListsOpen) {
        if (viewModel.consumeListsOpenRequest()) go(TAB_LISTS)
    }

    // Tippen auf eine Spiele-Meldung öffnet die Minispiele
    LaunchedEffect(viewModel.pendingGamesOpen) {
        if (viewModel.consumeGamesOpenRequest()) go(TAB_GAMES)
    }

    // Tippen auf eine Punkte-Meldung öffnet die Punkte
    LaunchedEffect(viewModel.pendingPointsOpen) {
        if (viewModel.consumePointsOpenRequest()) go(TAB_POINTS)
    }

    // Tippen auf ein Widget oder eine Mitteilung: zur passenden Seite. Ziele, die eine Seite erst öffnen muss (Streak-Karte, Berührungs-Auswahl, Raum), legen dort eine Anfrage ab.
    LaunchedEffect(viewModel.pendingTarget) {
        val target = viewModel.consumeTarget() ?: return@LaunchedEffect
        go(when (target) {
            de.nicgeon.couplesapp.widget.WidgetTarget.PET -> TAB_PET.also { viewModel.shownPetId = null }
            de.nicgeon.couplesapp.widget.WidgetTarget.DAILY -> TAB_DAILY
            de.nicgeon.couplesapp.widget.WidgetTarget.COUNTDOWN -> TAB_COUNTDOWN
            de.nicgeon.couplesapp.widget.WidgetTarget.QUIZ -> TAB_QUIZ
            de.nicgeon.couplesapp.widget.WidgetTarget.MEMORIES -> TAB_MEMORIES
            de.nicgeon.couplesapp.widget.WidgetTarget.POINTS -> TAB_POINTS
            de.nicgeon.couplesapp.widget.WidgetTarget.REVIEW -> TAB_RECAP
            de.nicgeon.couplesapp.widget.WidgetTarget.DREAMS -> TAB_DREAMS
            de.nicgeon.couplesapp.widget.WidgetTarget.WEEK_TALK -> TAB_WEEK_TALK.also { talkWeek = null }
            de.nicgeon.couplesapp.widget.WidgetTarget.ADVENTURES -> TAB_ADVENTURES
            de.nicgeon.couplesapp.widget.WidgetTarget.THANKS -> TAB_THANKS
            de.nicgeon.couplesapp.widget.WidgetTarget.GOOD_NEWS -> TAB_GOOD_NEWS.also { viewModel.requestGoodNewsFocus() }
            de.nicgeon.couplesapp.widget.WidgetTarget.QUARREL -> TAB_QUARREL
            de.nicgeon.couplesapp.widget.WidgetTarget.OFFLINE -> TAB_OFFLINE
            else -> TAB_START
        })
        // Die Meldung gilt dem zuletzt fertigen Rückblick, auch wenn man sie erst Tage später antippt
        if (target == de.nicgeon.couplesapp.widget.WidgetTarget.REVIEW) recapWeek = de.nicgeon.couplesapp.review.ReviewTiming.readyWeek(java.time.LocalDateTime.now()).toString()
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
        if (viewModel.pendingAccountPage != null && selectedTab != TAB_ACCOUNT) go(TAB_ACCOUNT)
    }

    // Zurück führt von jeder Unterseite (Quiz, Haustier, Gutscheine, Frage des Tages, Listen, Konto ...) erst auf die Startseite und
    // erst von dort aus der App. Seiten mit eigenem Zurück (Konto-Unterseiten, Listen-Detail, Story) gehen vor, weil sie später dranhängen.
    androidx.activity.compose.BackHandler(enabled = selectedTab != TAB_START) { back() }

    // Die Story füllt den ganzen Bildschirm, ohne Navigationsleiste
    if (selectedTab == TAB_RECAP) {
        viewModel.token?.let { token ->
            de.nicgeon.couplesapp.review.RecapScreen(
                viewModel = viewModel, token = token, week = recapWeek,
                // Zurück zum Brief behält dessen Woche; sonst vergisst die Seite sie
                onClose = { if (parentTab == null) recapWeek = null; back() },
                onDetails = { replace(TAB_REVIEW) },
                onTalk = { w -> talkWeek = w; replace(TAB_WEEK_TALK) }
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

    // Die Dekoration zum Jahrestag kennen auch die Seiten unter der Startseite (das Haustier trägt am Jahrestag seinen Hut, am Valentinstag den Haarreif)
    val anniversaryDeco = de.nicgeon.couplesapp.countdown.rememberAnniversaryDeco(viewModel)
    val headDeco = HeadDeco.of(anniversaryDeco, rememberSeasonDeco(viewModel, anniversaryDeco))
    // Der Look des Paars aus dem Shop (Fellfarbe und Outfit des Haustiers, Wand, Boden ...): beim Start und nach jeder Punkte-Meldung frisch, auch nach der stillen
    // Meldung, wenn die andere Person etwas im Zimmer ändert; die Seiten unter der Startseite lesen ihn aus LocalShopLook
    val looksToken = viewModel.token
    LaunchedEffect(looksToken) { looksToken?.let { t -> viewModel.apiClient.pointsSummary(t).onSuccess { viewModel.pointsSummary = it } } }
    LaunchedEffect(looksToken) {
        if (looksToken != null) de.nicgeon.couplesapp.push.PushBus.events.collect {
            if (it.type == de.nicgeon.couplesapp.push.PushEventType.POINTS) viewModel.apiClient.pointsSummary(looksToken).onSuccess { s -> viewModel.pointsSummary = s }
        }
    }
    val shopLook = viewModel.pointsSummary?.shopLook ?: de.nicgeon.couplesapp.points.ShopLook.Default
    // Die Wachstumsphase des Tiers aus dem Cache (jede Abfrage des Tiers schreibt sie dort hinein)
    val petPhaseFlow = remember(viewModel.petRepository) { viewModel.petRepository.cachedPhase() }
    val petPhase by petPhaseFlow.collectAsState(initial = de.nicgeon.couplesapp.pet.PetPhase.ADULT)
    androidx.compose.runtime.CompositionLocalProvider(
        de.nicgeon.couplesapp.touch.LocalTouchController provides (if (touchPartnerInfo != null) touch else null),
        LocalHeadDeco provides headDeco,
        de.nicgeon.couplesapp.pet.LocalShopLook provides shopLook,
        de.nicgeon.couplesapp.pet.LocalPetPhase provides petPhase
    ) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        // Fünf Plätze: Zuhause, Ihr zwei, in der Mitte der Berühren-Knopf, Erinnerungen, Konto. Jede Seite leuchtet den Platz an, zu dem sie gehört.
        bottomBar = {
            // Beim Zeichnen im Fokus-Modus bleibt der Platz für das Blatt: keine Leiste
            if (!viewModel.gameFocus) HomeNavBar(selected = effectiveNavSlot(selectedTab, returnTo), onSelect = { slot -> go(tabOf(slot)) })
        }
    ) { innerPadding ->
        // Die App zeichnet bis an den Rand (ab Android 15 Pflicht): Dann verkleinert Android den Inhalt nicht mehr, wenn die Tastatur aufgeht.
        // imePadding schiebt den Inhalt über die Tastatur (ohne den Platz der Leiste doppelt zu zählen), damit ein Textfeld beim Tippen sichtbar bleibt.
        // Nicht auf der Startseite: Die Szene hat keine Textfelder und würde sonst hinter einem Blatt mit Tastatur zusammengeschoben
        // (die Kopplung ohne Partner rechnet die Tastatur selbst ein, `PairingScreen`).
        val ime = if (selectedTab == TAB_START) Modifier else Modifier.imePadding()
        Column(modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).then(ime)) {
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
                    onOpenQuiz = { go(TAB_QUIZ) },
                    onOpenPet = { id -> viewModel.shownPetId = id; go(TAB_PET) },
                    onOpenVouchers = { go(TAB_VOUCHERS) },
                    onOpenAccount = { go(TAB_ACCOUNT) },
                    onOpenMemories = { go(TAB_MEMORIES) },
                    onOpenDaily = { go(TAB_DAILY) },
                    onOpenLists = { go(TAB_LISTS) },
                    onOpenDreams = { go(TAB_DREAMS) },
                    onOpenYearTalk = { viewModel.requestYearTalk(); go(TAB_DREAMS) },
                    onOpenWeekTalk = { talkWeek = null; go(TAB_WEEK_TALK) },
                    onOpenAdventures = { go(TAB_ADVENTURES) },
                    onOpenThanks = { go(TAB_THANKS) },
                    onOpenGoodNews = { viewModel.requestGoodNewsFocus(); go(TAB_GOOD_NEWS) },
                    onOpenQuarrel = { go(TAB_QUARREL) },
                    onOpenOffline = { go(TAB_OFFLINE) },
                    onOpenCountdown = { go(TAB_COUNTDOWN) },
                    onOpenPoints = { go(TAB_POINTS) },
                    onOpenMoodHistory = { go(TAB_MOOD_HISTORY) },
                    onOpenGames = { go(TAB_GAMES) },
                    onOpenReview = { recapWeek = de.nicgeon.couplesapp.review.ReviewTiming.openWeek(java.time.LocalDateTime.now(), viewModel.ui.reviewSeenWeek, touchPartnerInfo?.pairedOn())?.toString(); go(TAB_RECAP) }
                )
                TAB_REVIEW -> viewModel.token?.let { token ->
                    // Liegt ein neuer Rückblick bereit, öffnet er genau diese Woche, sonst die laufende
                    val week = de.nicgeon.couplesapp.review.ReviewTiming.openWeek(java.time.LocalDateTime.now(), viewModel.ui.reviewSeenWeek, touchPartnerInfo?.pairedOn())?.toString()
                    de.nicgeon.couplesapp.review.ReviewScreen(
                        viewModel = viewModel, token = token, initialWeek = recapWeek ?: week, onBack = back,
                        onStory = { w -> recapWeek = w; child(TAB_RECAP) },
                        onTalk = { w -> recapWeek = w; talkWeek = w; child(TAB_WEEK_TALK) }
                    )
                }
                TAB_THANKS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.thanks.ThanksScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_GOOD_NEWS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.goodnews.GoodNewsScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_QUARREL -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.quarrel.QuarrelScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_OFFLINE -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.offline.OfflineScreen(viewModel = viewModel, token = token, partnerName = touchPartnerName, onBack = back)
                }
                TAB_ADVENTURES -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.adventure.AdventureScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_WEEK_TALK -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.talk.TalkScreen(viewModel = viewModel, token = token, week = talkWeek, onBack = back)
                }
                TAB_DAILY -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.daily.DailyScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_MEMORIES -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.memories.MemoriesScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_GAMES -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.games.GamesScreen(viewModel = viewModel, token = token, partnerName = touchPartnerName, coupleLanguage = touchPartnerInfo?.gameLanguage, onBack = back)
                }
                TAB_MOOD_HISTORY -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.mood.MoodHistoryScreen(viewModel = viewModel, token = token, partnerName = touchPartnerName, onBack = back)
                }
                TAB_DREAMS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.dreams.DreamsScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_LISTS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.lists.ListsScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_COUNTDOWN -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.countdown.CountdownScreen(
                        viewModel = viewModel, token = token, onBack = back,
                        // Zurück aus dem Konto führt wieder zum Countdown
                        onOpenCouple = { viewModel.requestAccountPage(de.nicgeon.couplesapp.account.ACCOUNT_PAGE_COUPLE); child(TAB_ACCOUNT) },
                        // Rücklink vom Countdown zu seinem Abenteuer oder Traum
                        onOpenLink = { kind, _ -> if (kind == "dream") go(TAB_DREAMS) else go(TAB_ADVENTURES) }
                    )
                }
                TAB_POINTS -> viewModel.token?.let { token ->
                    de.nicgeon.couplesapp.points.PointsScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_QUIZ -> QuizScreen(viewModel = viewModel)
                TAB_PET -> viewModel.token?.let { token ->
                    PetDetailScreen(viewModel = viewModel, token = token, onBack = back)
                }
                TAB_VOUCHERS -> VoucherScreen(viewModel = viewModel)
                TAB_ACCOUNT -> AccountScreen(viewModel = viewModel)
                TAB_TOGETHER -> viewModel.token?.let { token ->
                    TogetherScreen(viewModel, token, touchPartnerInfo, touchPartnerName, onOpen = { openFromHub(TAB_TOGETHER, it) })
                }
                TAB_MEMORY_HUB -> viewModel.token?.let { token ->
                    MemoriesHubScreen(viewModel, token, touchPartnerInfo, touchPartnerName, onOpen = { openFromHub(TAB_MEMORY_HUB, it) })
                }
            }
        }
    }
    // Der Berühren-Knopf ragt über die Leiste hinaus: eigene Ebene, unter den Blättern der Berührungen
    if (!viewModel.gameFocus) RaisedTouchFab()
    // Was auf mich wartet (Heute-Karte, Karten der Startseite): beim Start, bei jeder Rückkehr in die App und bei jeder Meldung dazu
    // (nur Zustände; der Brief der anderen Person kommt erst, wenn beide versiegelt haben)
    val context = androidx.compose.ui.platform.LocalContext.current
    viewModel.token?.let { token ->
        LaunchedEffect(token, de.nicgeon.couplesapp.core.ui.rememberResumes()) {
            // Zuerst, was auf der Startseite als Karte auf eine Antwort wartet. Offline-Zeit: Einladung an mich, laufende Zeit (Kerze, Ruhe der Meldungen), Ende
            viewModel.apiClient.offline(token).onSuccess { de.nicgeon.couplesapp.offline.acceptOfflineState(viewModel, context, it) }
            viewModel.apiClient.gestures(token).onSuccess { viewModel.gestures = it }
            viewModel.apiClient.dreams(token).onSuccess { viewModel.yearTalk = it.yearTalk }
            viewModel.apiClient.weekTalk(token).onSuccess { viewModel.weekTalk = it }
            viewModel.apiClient.adventures(token).onSuccess { viewModel.adventureWaiting = de.nicgeon.couplesapp.adventure.AdventureLogic.waitingForMe(it).size }
            viewModel.apiClient.thanks(token).onSuccess { viewModel.thanksUnread = it.unread }
            viewModel.apiClient.goodNews(token).onSuccess { viewModel.goodNewsWaiting = de.nicgeon.couplesapp.goodnews.GoodNewsLogic.waiting(it).size }
            viewModel.apiClient.quarrel(token).onSuccess { viewModel.quarrelWaiting = it.waiting }
        }
        LaunchedEffect(token) {
            // Geladene Stories und Arbeitsdateien, die älter als 25 Stunden sind
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { de.nicgeon.couplesapp.goodnews.StoryVideo.sweep(context) }
            de.nicgeon.couplesapp.push.PushBus.events.collect { e ->
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.DREAMS) viewModel.apiClient.dreams(token).onSuccess { viewModel.yearTalk = it.yearTalk }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.WEEK_TALK) viewModel.apiClient.weekTalk(token).onSuccess { viewModel.weekTalk = it }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.THANKS) viewModel.apiClient.thanks(token).onSuccess { viewModel.thanksUnread = it.unread }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.GOOD_NEWS) viewModel.apiClient.goodNews(token).onSuccess { viewModel.goodNewsWaiting = de.nicgeon.couplesapp.goodnews.GoodNewsLogic.waiting(it).size }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.QUARREL) viewModel.apiClient.quarrel(token).onSuccess { viewModel.quarrelWaiting = it.waiting }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.GESTURE) viewModel.apiClient.gestures(token).onSuccess { viewModel.gestures = it }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.OFFLINE) viewModel.apiClient.offline(token).onSuccess { de.nicgeon.couplesapp.offline.acceptOfflineState(viewModel, context, it) }
                if (e.type == de.nicgeon.couplesapp.push.PushEventType.ADVENTURE) viewModel.apiClient.adventures(token).onSuccess { viewModel.adventureWaiting = de.nicgeon.couplesapp.adventure.AdventureLogic.waitingForMe(it).size }
            }
        }
    }
    // Neue App-Version auf dem Server? (beim Start und beim Zurückkehren, höchstens alle sechs Stunden; die Karte steht auf der Startseite)
    de.nicgeon.couplesapp.update.UpdateChecks(viewModel.update, viewModel.token)
    // Eine Einladung oder „du bist dran“, während die App offen ist (dann zeigt Android keine Mitteilung)
    de.nicgeon.couplesapp.games.GameHintHost(
        partnerName = touchPartnerInfo?.shownName()?.takeIf { it.isNotEmpty() }, onGamesTab = selectedTab == TAB_GAMES,
        hapticsOn = viewModel.ui.gameHaptics, onOpen = { go(TAB_GAMES) }
    )
    if (touch != null && touchPartnerInfo != null) {
        viewModel.token?.let { de.nicgeon.couplesapp.touch.TouchOverlays(touch, viewModel, it, touchPartnerName) }
    }
    // „Freu dich mit mir!“ über allen Seiten (aus dem Stimmungsblatt, dem Berühren-Blatt und von der Seite der guten Nachrichten)
    if (touchPartnerInfo != null) viewModel.token?.let { de.nicgeon.couplesapp.goodnews.GoodNewsComposeHost(viewModel, it) }
    }
    }
}
