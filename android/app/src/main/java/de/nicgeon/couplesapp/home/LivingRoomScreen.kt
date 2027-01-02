package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.pairing.shownName
import androidx.compose.ui.graphics.asImageBitmap
import de.nicgeon.couplesapp.core.i18n.AppLocale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.countdown.CountdownTodayBanner
import de.nicgeon.couplesapp.countdown.anniversaryDeco
import de.nicgeon.couplesapp.countdown.toCalendar
import de.nicgeon.couplesapp.countdown.toViews
import de.nicgeon.couplesapp.mood.MoodLiveEffect
import de.nicgeon.couplesapp.mood.MoodPickerSheet
import de.nicgeon.couplesapp.gesture.GestureAnswerHost
import de.nicgeon.couplesapp.gesture.MoodHelpHost
import de.nicgeon.couplesapp.gesture.PartnerLampHost
import de.nicgeon.couplesapp.points.GiftSheet
import de.nicgeon.couplesapp.points.ShopGift
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.mood.moodLabelFor
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.basePose
import de.nicgeon.couplesapp.pet.neediest
import de.nicgeon.couplesapp.pet.rememberHomePets
import de.nicgeon.couplesapp.streak.StreakSheet
import de.nicgeon.couplesapp.streak.rememberStreak
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private val STREAK_MILESTONES = setOf(7, 30, 100)

/**
 * Startseite bei verknüpftem Partner: ein Wohnzimmer statt Kacheln. Lampen = Stimmung (links du, rechts der
 * Partner), Sessel = Haustier, Regal = Quiz, Geschenk = Gutscheine, Paar-Anzeige oben = Konto.
 */
@Composable
fun LivingRoomScreen(
    viewModel: AppViewModel,
    token: String,
    partner: PartnerResponse,
    onOpenQuiz: () -> Unit,
    onOpenPet: (String?) -> Unit,
    onOpenVouchers: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenMemories: () -> Unit = {},
    onOpenDaily: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    onOpenLists: () -> Unit = {},
    onOpenDreams: () -> Unit = {},
    onOpenYearTalk: () -> Unit = {},
    onOpenWeekTalk: () -> Unit = {},
    onOpenAdventures: () -> Unit = {},
    onOpenThanks: () -> Unit = {},
    onOpenGoodNews: () -> Unit = {},
    onOpenQuarrel: () -> Unit = {},
    onOpenOffline: () -> Unit = {},
    onOpenCountdown: () -> Unit = {},
    onOpenPoints: () -> Unit = {},
    onOpenMoodHistory: () -> Unit = {},
    onOpenGames: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val moodRepository = viewModel.moodRepository
    val partnerName = partner.shownName()

    MoodLiveEffect(apiClient = viewModel.apiClient, token = token, moodRepository = moodRepository)

    val myMoodFlow = remember(moodRepository, token) { moodRepository.observeMyMood(token) }
    val partnerMoodFlow = remember(moodRepository, token) { moodRepository.observePartnerMood(token) }
    val myMoodResource by myMoodFlow.collectAsState(initial = Resource.Loading(null))
    val partnerMoodResource by partnerMoodFlow.collectAsState(initial = Resource.Loading(null))
    val myMoodId = ((myMoodResource.data) as? MoodStatus.Found)?.mood?.mood
    val partnerMoodId = ((partnerMoodResource.data) as? MoodStatus.Found)?.mood?.mood
    // Was gerade hilft (Roadmap Punkt 27): steht als kleines Zeichen an beiden Lampen
    val myHelp = ((myMoodResource.data) as? MoodStatus.Found)?.mood?.help
    val partnerHelp = ((partnerMoodResource.data) as? MoodStatus.Found)?.mood?.help
    val partnerMoodAt = ((partnerMoodResource.data) as? MoodStatus.Found)?.mood?.updatedAt
    // Die eigene Stimmung steht lokal sofort da, beim Server aber erst nach der Antwort: erst deren Zeitstempel zeigt, dass der Streak neu abgefragt werden kann
    val moodStamps = listOf(
        myMoodId, ((myMoodResource.data) as? MoodStatus.Found)?.mood?.updatedAt, partnerMoodId, ((partnerMoodResource.data) as? MoodStatus.Found)?.mood?.updatedAt
    )

    val pets = rememberHomePets(viewModel, token)
    val pet = pets.firstOrNull()
    // Stand und Zubehör für Sparschwein und Zimmer: beim Öffnen der Startseite und nach einer Punkte-Meldung neu holen
    val points = viewModel.pointsSummary
    val streak = rememberStreak(viewModel.apiClient, token, moodStamps)
    val frameImage = rememberFramePhoto(viewModel, token)
    val dailyStatus = rememberDailyStatus(viewModel, token)
    val dailyOpen = dailyStatus.open
    // Der nächste Countdown für den Abreißkalender (der Jahrestag ist immer dabei); die Tage rechnet das Gerät nach seiner Uhr
    val today = de.nicgeon.couplesapp.countdown.rememberToday()
    val countdownItems = de.nicgeon.couplesapp.countdown.rememberHomeCountdowns(viewModel, token, partner.partnerId)
    val anniversaryName = t(R.string.countdown_anniversary)
    val countdownViews = remember(countdownItems, today) { countdownItems?.toViews(today) }
    val calendar = remember(countdownViews, anniversaryName) { countdownViews?.toCalendar(anniversaryName) ?: CountdownCalendar.Hidden }
    // Rund um den Jahrestag schmückt sich das Zuhause (Konto > Darstellung schaltet es ab)
    val decoOn = viewModel.ui.anniversaryDeco
    val deco = remember(countdownViews, decoOn) { if (decoOn) countdownViews?.anniversaryDeco() ?: AnniversaryDeco() else AnniversaryDeco() }
    // Saisonale Dekoration (eigener Schalter); der Jahrestag geht vor
    val season = rememberSeasonDeco(viewModel, deco)
    // „Heute ist es so weit!“: ein ruhiger Hinweis, der sich für heute wegtippen lässt
    val bannerKey = (calendar as? CountdownCalendar.Next)?.takeIf { it.days == 0 }?.let { "$today/${it.name}" }
    val showBanner = bannerKey != null && viewModel.countdownBannerDismissed != bannerKey
    var showStreak by remember { mutableStateOf(false) }
    val milestone = streak?.current?.takeIf { it in STREAK_MILESTONES }

    var showPicker by remember { mutableStateOf(false) }
    // Ein Paket auf dem Teppich wurde angetippt: auspacken (wenn es für mich ist) oder ansehen und zurücknehmen
    var giftSheet by remember { mutableStateOf<ShopGift?>(null) }
    var moodError by remember { mutableStateOf("") }
    // Tap auf die "Du"-Kachel im Homescreen-Widget hat die App geöffnet und genau dafür diese Anfrage
    // hinterlegt - Auswahl direkt aufklappen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.consumeMoodPickerOpenRequest()) showPicker = true
    }

    // Tippen auf die Pflanze im Wohnzimmer-Widget: die Streak-Karte gleich aufklappen
    LaunchedEffect(viewModel.pendingStreakSheet) {
        if (viewModel.consumeStreakSheetRequest()) showStreak = true
    }

    // Zusammen offline (Roadmap Punkt 29): die Kerze im Regal brennt, solange die Zeit läuft; die Minuten der Heute-Karte laufen ohne Bewegung mit
    val offline = viewModel.offline
    var offlineNow by remember { mutableStateOf(java.time.Instant.now()) }
    val offlineRun = de.nicgeon.couplesapp.offline.OfflineLogic.runningNow(offline, offlineNow)
    LaunchedEffect(offlineRun?.id, offline?.invite?.id) {
        while (offlineRun != null || offline?.invite != null) {
            kotlinx.coroutines.delay(20_000)
            offlineNow = java.time.Instant.now()
        }
    }
    var offlineSheet by remember { mutableStateOf(false) }
    val onCandle: () -> Unit = {
        if (de.nicgeon.couplesapp.offline.OfflineLogic.stage(offline, java.time.Instant.now()) == de.nicgeon.couplesapp.offline.OfflineStage.IDLE) offlineSheet = true
        else onOpenOffline()
    }

    // Tippen auf die Lampe der anderen Person: was sie zeigt und drei Antworten darauf (Roadmap Punkt 27)
    var lampSheet by remember { mutableStateOf(false) }
    // Nach einem belastenden Gefühl: „Was hilft dir gerade?“ (null = zu; sonst das Gefühl, für das gefragt wird)
    var helpFor by remember { mutableStateOf<String?>(null) }

    // Lebendige Möbel: Pinnwand, Rucksack, Glas und Ideenglas zeigen ihren Stand (GET /home/scene); Spiele, Gutscheine und Kerze kennt die App schon
    val homeScene = rememberHomeScene(viewModel, token)
    val openGames = rememberOpenGames(viewModel, token)
    LaunchedEffect(token) { runCatching { viewModel.voucherRepository.restore() } }
    val vouchers = viewModel.voucherRepository.vouchers.collectAsState(initial = emptyList()).value
    val vouchersToConfirm = vouchers.count { it.can.confirm }
    val (giftsOpen, giftConfirm) = remember(vouchers) { SceneLogic.gifts(vouchers) }
    val offlineMinutesLeft = offlineRun?.let { de.nicgeon.couplesapp.offline.OfflineLogic.minutesLeft(it, offlineNow) }

    val state = RoomState(
        myMoodId = myMoodId,
        partnerMoodId = partnerMoodId,
        myMoodLabel = moodLabelFor(myMoodId).takeIf { myMoodId != null } ?: t(R.string.home_noch_keine_stimmung),
        partnerMoodLabel = moodLabelFor(partnerMoodId).takeIf { partnerMoodId != null } ?: t(R.string.home_noch_keine_stimmung),
        partnerName = partnerName,
        petSpecies = pet?.species,
        petName = pet?.name,
        petPose = pet?.let { de.nicgeon.couplesapp.pet.displayPose(it) } ?: PetPose.IDLE,
        petPhase = de.nicgeon.couplesapp.pet.PetPhase.of(pet?.phase),
        pets = pets.map { ScenePet.of(it, points?.shopLook ?: ShopLook.Default) },
        // Fenster: Uhrzeit des Geräts, oder (abgeschaltet) fest Tag im hellen und Nacht im dunklen Theme
        timeOfDay = if (viewModel.ui.windowTime) remember { TimeOfDay.forHour(LocalTime.now().hour) }
        else if (CouplesTheme.extras.isDark) TimeOfDay.NIGHT else TimeOfDay.DAY,
        streakDays = streak?.current ?: 0,
        plantWilt = streak?.let { if (it.crumbled) 3 else it.wilt } ?: 0,
        frameImage = frameImage,
        dailyOpen = dailyOpen,
        dailyRepeat = dailyStatus.repeat,
        reviewNew = de.nicgeon.couplesapp.review.rememberReviewNew(viewModel, partner),
        countdown = calendar,
        deco = deco, season = season,
        points = points?.balance,
        items = points?.items?.toSet().orEmpty(),
        look = points?.shopLook ?: ShopLook.Default,
        gifts = points?.gifts.orEmpty(),
        tags = visibleTags(viewModel.ui.roomLabels, viewModel.seenTags),
        adventureWaiting = viewModel.adventureWaiting,
        thanksUnread = viewModel.thanksUnread,
        myHelp = myHelp,
        partnerHelp = partnerHelp,
        offlineLit = offlineRun != null,
        scene = homeScene,
        gameBoard = openGames.board,
        giftsOpen = giftsOpen,
        giftConfirm = giftConfirm,
        offlineLeft = offlineRun?.let { SceneLogic.candleLeft(offlineMinutesLeft ?: 0, it.minutes) } ?: 1f,
        offlineMinutesLeft = offlineMinutesLeft
    )
    // Eine Geste der anderen Person wartet auf meine Antwort: Karte auf der Startseite (Szene unten, Liste oben)
    val waitingGesture = de.nicgeon.couplesapp.gesture.GestureLogic.waiting(viewModel.gestures)
    val gestureCard: @Composable (Modifier) -> Unit = { mod ->
        waitingGesture?.let { g -> GestureAnswerHost(viewModel, token, g, partnerName.substringBefore('@'), mod) }
    }
    // Die andere Person fragt, ob wir zusammen offline sind: dieselbe Stelle wie die Geste („Bin dabei“ beginnt die Zeit, dann öffnet sich die Seite)
    val offlineInvite = de.nicgeon.couplesapp.offline.OfflineLogic.inviteToMe(offline, offlineNow)
    val offlineCard: @Composable (Modifier) -> Unit = { mod ->
        offlineInvite?.let { inv ->
            de.nicgeon.couplesapp.offline.OfflineInviteHost(viewModel, token, inv, partnerName.substringBefore('@'), onStarted = onOpenOffline, modifier = mod)
        }
    }

    // „Heute“: was gerade offen ist, nach Rangfolge (nur Zustände und Zahlen, nie Inhalte)
    val todayOn = viewModel.ui.todayCard
    val nextCountdown = calendar as? CountdownCalendar.Next
    // Bei mehreren Tieren steht das da, das euch am dringendsten braucht
    val needy = neediest(pets)
    val entries = todayEntries(
        TodayInput(
            partnerName = partnerName, gameInvites = openGames.invites, gameTurns = openGames.turns, gameKind = openGames.kind,
            dailyOpen = dailyOpen, dailyRepeat = dailyStatus.repeat, petName = needy?.name, petStatus = needy?.status ?: "OK", plantWilt = state.plantWilt, reviewNew = state.reviewNew,
            vouchersToConfirm = vouchersToConfirm, countdownDays = nextCountdown?.days, countdownName = nextCountdown?.name,
            countdownDismissed = viewModel.countdownBannerDismissed == bannerKey && bannerKey != null,
            yearTalkYears = viewModel.yearTalk?.takeIf { it.due && !it.done }?.years ?: 0,
            weekTalkWaiting = de.nicgeon.couplesapp.talk.TalkLogic.partnerWaiting(viewModel.weekTalk),
            adventureWaiting = viewModel.adventureWaiting,
            thanksUnread = viewModel.thanksUnread,
            goodNewsWaiting = viewModel.goodNewsWaiting,
            quarrelWaiting = viewModel.quarrelWaiting,
            offlineMinutesLeft = offlineMinutesLeft
        )
    )
    var showToday by remember { mutableStateOf(false) }
    LaunchedEffect(entries.isEmpty()) { if (entries.isEmpty()) showToday = false }
    val openEntry: (TodayEntry) -> Unit = { entry ->
        showToday = false
        when (entry.kind) {
            TodayKind.OFFLINE -> onOpenOffline()
            TodayKind.QUARREL -> onOpenQuarrel()
            TodayKind.GOOD_NEWS -> onOpenGoodNews()
            TodayKind.GAME -> onOpenGames()
            TodayKind.DAILY -> onOpenDaily()
            TodayKind.PET -> onOpenPet(needy?.id)
            TodayKind.STREAK -> showStreak = true
            TodayKind.REVIEW -> onOpenReview()
            TodayKind.WEEK_TALK -> onOpenWeekTalk()
            TodayKind.ADVENTURE -> onOpenAdventures()
            TodayKind.THANKS -> onOpenThanks()
            TodayKind.YEAR_TALK -> onOpenYearTalk()
            TodayKind.VOUCHER -> onOpenVouchers()
            TodayKind.COUNTDOWN -> onOpenCountdown()
        }
    }

    // Frei wählbares Jubiläumsdatum (einstellbar im Konto-Tab) hat Vorrang vor dem technischen Pairing-Zeitpunkt.
    val daysTogether = remember(partner.anniversaryDate, partner.pairedAt) {
        val start = partner.anniversaryDate
            ?.let { runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull() }
            ?: runCatching { Instant.parse(partner.pairedAt) }.getOrNull()
        start?.let { Duration.between(it, Instant.now()).toDays() }
    }

    val displayName = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: "du"
    if (viewModel.ui.homeLayout == "list") {
        // Liste statt Szene: dieselben Ziele als ruhige Zeilen, gut für Bildschirmleser und kleine Geräte
        // Die Liste hält ihre Stelle im ViewModel: Wer von einer Unterseite zurückkommt, steht wieder dort, wo er war
        val listScroll = rememberScrollState(viewModel.homeListScroll)
        LaunchedEffect(listScroll) { snapshotFlow { listScroll.value }.collect { viewModel.homeListScroll = it } }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(listScroll)) {
            RoomHeader(
                name = displayName,
                myInitial = (viewModel.displayName ?: viewModel.email)?.firstOrNull()?.uppercaseChar(),
                partnerInitial = partnerName.firstOrNull()?.uppercaseChar(),
                daysTogether = daysTogether,
                onOpenAccount = onOpenAccount
            )
            offlineCard(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp))
            gestureCard(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp))
            de.nicgeon.couplesapp.update.UpdateCardHost(viewModel.update, Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp))
            if (showBanner) {
                CountdownTodayBanner(
                    today = calendar as CountdownCalendar.Next, onOpen = onOpenCountdown, onDismiss = { viewModel.countdownBannerDismissed = bannerKey },
                    modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp)
                )
            }
            RoomList(
                state = state,
                onMood = { showPicker = true },
                onPartnerMood = { lampSheet = true },
                onPet = onOpenPet,
                onQuiz = onOpenQuiz,
                onVouchers = onOpenVouchers,
                onStreak = { showStreak = true },
                onMemories = onOpenMemories,
                onDaily = onOpenDaily,
                onReview = onOpenReview,
                onLists = onOpenLists,
                onDreams = onOpenDreams,
                onAdventures = onOpenAdventures,
                onThanks = onOpenThanks,
                onCountdown = onOpenCountdown,
                onPoints = onOpenPoints,
                onGames = onOpenGames,
                onGift = { giftSheet = it },
                onOffline = onCandle,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
    } else {
        // Zwei Räume nebeneinander: Wohnzimmer (Stimmung, Pflanze, Fotos, Haustier, Quiz) und Küche (Frage des Tages, Listen, Gutscheine).
        // Gewechselt wird per Wischen, über die Tür oder die Leiste oben; der zuletzt offene Raum bleibt beim Zurückkommen erhalten.
        val pagerState = rememberPagerState(initialPage = viewModel.homeRoom.coerceIn(0, 1)) { 2 }
        LaunchedEffect(pagerState.settledPage) { viewModel.homeRoom = pagerState.settledPage }
        // Tippen auf die Tür oder das Möbel in einem Widget: in den Raum wechseln (wenn die Seite erst jetzt entsteht, ist sie schon dort)
        LaunchedEffect(viewModel.pendingRoom) { viewModel.consumeRoomRequest()?.let { if (it != pagerState.currentPage) pagerState.scrollToPage(it) } }
        val reduceMotion = viewModel.ui.reduceMotion
        // Wischen und die Raum-Leiste schieben die Räume seitlich; die Tür fühlt sich wie Hindurchgehen an (sanft hineinzoomen, herauskommen), ohne Aufblenden
        val goTo: (Int) -> Unit = { room -> scope.launch { if (reduceMotion) pagerState.scrollToPage(room) else pagerState.animateScrollToPage(room) } }
        val walk = remember { androidx.compose.animation.core.Animatable(0f) }
        var walking by remember { mutableStateOf(false) }
        val throughDoor: (Int) -> Unit = { room ->
            if (!walking && pagerState.currentPage != room) {
                scope.launch {
                    if (reduceMotion) pagerState.scrollToPage(room)
                    else {
                        walking = true
                        try { walk.walkThroughDoor { pagerState.scrollToPage(room) } } finally { walking = false }
                    }
                }
            }
        }
        // Die Tiere laufen durch beide Räume, solange die Szene zu sehen ist
        PetsAtHome(viewModel.petHome, state, pagerState.currentPage)
        // Zurück in der Küche führt erst ins Wohnzimmer, dann aus der App
        androidx.activity.compose.BackHandler(enabled = pagerState.currentPage == 1 && !walking) { throughDoor(0) }
        // Oben braucht die Karte samt Raumwechsler Platz: die Szene schrumpft nur, soweit er nicht ohnehin frei ist
        val sceneTopInset = if (todayOn) 76.dp else 16.dp
        // Wie hoch Kopf, Karte und Raumwechsler wirklich sind (hängt von der Schriftgröße ab): darunter beginnt die freie Wand
        var topCoverPx by remember { mutableStateOf(0) }
        Box(modifier = Modifier.fillMaxSize()) {
            DoorWalkLayer(walk = { walk.value }, blockTouches = walking) {
            HorizontalPager(state = pagerState, userScrollEnabled = !walking, modifier = Modifier.fillMaxSize()) { page ->
                if (page == 0) {
                    LivingRoomScene(
                        state = state,
                        onMyLamp = { showPicker = true },
                        onPartnerLamp = { lampSheet = true },
                        onShelf = onOpenQuiz,
                        onChair = { onOpenPet(null) },
                        petHome = viewModel.petHome,
                        onPet = onOpenPet,
                        onPlant = { showStreak = true },
                        onFrame = onOpenMemories,
                        onReview = onOpenReview,
                        onCountdown = onOpenCountdown,
                        onPoints = onOpenPoints,
                        onGift = { giftSheet = it },
                        onDoor = { throughDoor(1) },
                        onBackpack = onOpenAdventures,
                        onCandle = onCandle,
                        shootingStar = milestone != null && viewModel.shotMilestone != milestone &&
                            !viewModel.ui.reduceMotion && state.timeOfDay != TimeOfDay.DAY,
                        onShootingStarDone = { viewModel.shotMilestone = milestone ?: 0 },
                        topInset = sceneTopInset,
                        onTagUsed = viewModel::markTagSeen,
                        topCoverPx = topCoverPx.toFloat()
                    )
                } else {
                    KitchenScene(
                        state = state,
                        onFridge = onOpenDaily,
                        onJar = onOpenLists,
                        onBoard = onOpenDreams,
                        onThanks = onOpenThanks,
                        onTable = onOpenVouchers,
                        onGames = onOpenGames,
                        onDoor = { throughDoor(0) },
                        petHome = viewModel.petHome,
                        onPet = onOpenPet,
                        topInset = sceneTopInset,
                        onTagUsed = viewModel::markTagSeen
                    )
                }
            }
            }

            Column(
                Modifier.align(Alignment.TopCenter).onSizeChanged { if (it.height != topCoverPx) topCoverPx = it.height },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RoomHeader(
                    name = displayName,
                    myInitial = (viewModel.displayName ?: viewModel.email)?.firstOrNull()?.uppercaseChar(),
                    partnerInitial = partnerName.firstOrNull()?.uppercaseChar(),
                    daysTogether = daysTogether,
                    onOpenAccount = onOpenAccount,
                    showDate = false
                )
                if (todayOn) {
                    TodayCard(entries, onOpen = openEntry, onMore = { showToday = true }, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
                }
                RoomSwitcher(
                    page = pagerState.currentPage, onSelect = goTo,
                    openRooms = if (todayOn) setOf(0, 1).filter { entries.hasOpenIn(it) }.toSet() else emptySet()
                )
                // Eine Geste wartet auf meine Antwort (Roadmap Punkt 27): oben auf der Startseite, ein Tipp auf eine feste Antwort, dann verschwindet sie
                if (!walking) offlineCard(Modifier.padding(horizontal = 16.dp).padding(top = 10.dp))
                if (!walking) gestureCard(Modifier.padding(horizontal = 16.dp).padding(top = 10.dp))
            }

            // Beim ersten Mal ein Satz, wie die Szene funktioniert und wo der Rest wohnt (einmalig, ohne Bewegung)
            if (!viewModel.navHintSeen && !walking) {
                NavHintCard(onDismiss = viewModel::dismissNavHint, modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 16.dp))
            } else if (!walking) {
                // Eine neue App-Version: dieselbe ruhige Karte unten, bis man aktualisiert oder „Später“ sagt
                de.nicgeon.couplesapp.update.UpdateCardHost(viewModel.update, Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 16.dp))
            }

            // Mit der Heute-Karte steht „Heute ist es so weit“ schon darin; ohne sie bleibt der ruhige Hinweis
            if (showBanner && !todayOn) {
                CountdownTodayBanner(
                    today = calendar as CountdownCalendar.Next, onOpen = onOpenCountdown, onDismiss = { viewModel.countdownBannerDismissed = bannerKey },
                    modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 14.dp).padding(top = 8.dp)
                )
            }
        }
    }

    // Zurück schließt zuerst ein offenes Blatt (und führt dann nicht aus der App)
    androidx.activity.compose.BackHandler(enabled = showStreak) { showStreak = false }
    androidx.activity.compose.BackHandler(enabled = showToday) { showToday = false }
    if (showToday) TodaySheet(entries, onOpen = openEntry, onDismiss = { showToday = false })
    androidx.activity.compose.BackHandler(enabled = showPicker) { showPicker = false }
    if (offlineSheet) {
        de.nicgeon.couplesapp.offline.OfflineStartSheet(
            viewModel, token, partnerName.substringBefore('@'), onDismiss = { offlineSheet = false },
            onAsked = { offlineSheet = false; onOpenOffline() }
        )
    }
    if (lampSheet) {
        PartnerLampHost(
            viewModel, token, partnerName.substringBefore('@'), partnerMoodId, state.partnerMoodLabel, partnerMoodAt, partnerHelp,
            onDismiss = { lampSheet = false }
        )
    }
    helpFor?.let { moodId ->
        MoodHelpHost(
            moodId = moodId, moodLabel = moodLabelFor(moodId), partnerName = partnerName.substringBefore('@'), initial = myHelp.takeIf { moodId == myMoodId },
            onSave = { help -> scope.launch { moodRepository.setHelp(token, help) } },
            onDismiss = { helpFor = null }
        )
    }
    if (showStreak) {
        StreakSheet(streak = streak, partnerName = partnerName.substringBefore('@'), onDismiss = { showStreak = false })
    }

    androidx.activity.compose.BackHandler(enabled = giftSheet != null) { giftSheet = null }
    giftSheet?.let { gift ->
        GiftSheet(
            gift = gift, partnerName = partnerName.substringBefore('@'), api = viewModel.apiClient, token = token, look = points?.shopLook ?: ShopLook.Default,
            onDone = { summary -> summary?.let { viewModel.pointsSummary = it }; giftSheet = null },
            onDismiss = { giftSheet = null }
        )
    }

    if (showPicker) {
        MoodPickerSheet(
            currentMood = myMoodId,
            partnerName = partnerName.substringBefore('@'),
            recent = viewModel.recentMoods,
            reduceMotion = viewModel.ui.reduceMotion,
            onDismiss = { showPicker = false },
            onHistory = { showPicker = false; onOpenMoodHistory() },
            // Bei einem belastenden Gefühl lässt sich hier jederzeit ändern, was gerade hilft
            helpLine = if (de.nicgeon.couplesapp.gesture.GestureLogic.offersHelp(myMoodId)) (de.nicgeon.couplesapp.gesture.helpsText(myHelp) ?: "") else null,
            onHelp = { showPicker = false; helpFor = myMoodId },
            onSelect = { moodId ->
                // Optimistisch: Repository schreibt sofort lokal, egal ob on- oder offline - der Picker kann sich sofort schließen.
                showPicker = false
                viewModel.rememberMood(moodId)
                // Nach einem Gefühl der Freude: „Freu dich mit mir!“ anbieten (Roadmap Punkt 25), „Nur die Stimmung“ schließt es wieder
                if (de.nicgeon.couplesapp.goodnews.GoodNewsLogic.offersAfterMood(moodId)) viewModel.goodNewsCompose = de.nicgeon.couplesapp.goodnews.GoodNewsDraft(moodId)
                // Nach einem Gefühl aus „Stille“ oder „Anspannung“: „Was hilft dir gerade?“ (Roadmap Punkt 27), „Überspringen“ schließt es
                if (de.nicgeon.couplesapp.gesture.GestureLogic.offersHelp(moodId)) helpFor = moodId
                scope.launch {
                    moodRepository.setMood(token, moodId)
                        .onFailure { moodError = it.message ?: "" }
                        .onSuccess { moodError = "" }
                }
            }
        )
    }
}

/**
 * Raum-Leiste: beide Räume mit Namen, der aktuelle auf farbigem Grund. Ein kleiner Punkt am anderen Raum zeigt, dass dort etwas offen ist
 * ([openRooms] nennt die Räume mit offenen Dingen aus der Heute-Karte).
 */
@Composable
internal fun RoomSwitcher(page: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, openRooms: Set<Int> = emptySet()) {
    Surface(
        shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.semantics { contentDescription = t(R.string.room_switcher_desc) }
    ) {
        Row(Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            RoomChip(Icons.Outlined.Home, t(R.string.room_living), page == 0, 0 in openRooms && page != 0) { onSelect(0) }
            RoomChip(Icons.Outlined.Restaurant, t(R.string.room_kitchen), page == 1, 1 in openRooms && page != 1) { onSelect(1) }
        }
    }
}

@Composable
private fun RoomChip(icon: ImageVector, label: String, selected: Boolean, open: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val description = if (open) t(R.string.room_open_cd, label) else label
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = description; this.selected = selected }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        }
        if (open) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = 4.dp).size(10.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp)
                    .background(CouplesTheme.extras.honey, CircleShape)
            )
        }
    }
}

@Composable
internal fun RoomHeader(
    name: String,
    myInitial: Char?,
    partnerInitial: Char?,
    daysTogether: Long?,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
    /** Auf der Szene entfällt das Datum, damit oben Platz für die Heute-Karte bleibt */
    showDate: Boolean = true
) {
    val extras = CouplesTheme.extras
    val date = remember { LocalDate.now().format(DateTimeFormatter.ofPattern(if (AppLocale.language() == "de") "EEEE, d. MMMM" else "EEEE, MMMM d", AppLocale.locale())) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = if (showDate) 16.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (showDate) Text(date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                t(R.string.home_hallo, name),
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 30.sp,
                maxLines = 1
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenAccount)
                .semantics {
                    contentDescription = daysTogether?.let { t(R.string.home_konto_tag_zusammen, it) } ?: t(R.string.common_konto)
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Avatar(myInitial, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                Avatar(partnerInitial, extras.honey, androidx.compose.ui.graphics.Color(0xFF251B3A), Modifier.offset(x = (-9).dp))
                if (daysTogether != null) {
                    Spacer(Modifier.width(1.dp))
                    Text(
                        t(R.string.home_tag, daysTogether.coerceAtLeast(1)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(
    initial: Char?,
    background: androidx.compose.ui.graphics.Color,
    foreground: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initial?.toString() ?: "",
            color = foreground,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

/** Wählt bei jedem Betreten der Startseite ein zufälliges Foto für den Bilderrahmen (null, solange es keins gibt). */
@androidx.compose.runtime.Composable
private fun rememberFramePhoto(viewModel: AppViewModel, token: String): androidx.compose.ui.graphics.ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    var image by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(token) {
        val api = viewModel.apiClient
        val items = api.photos(token, limit = 60).getOrNull()?.items?.shuffled() ?: return@LaunchedEffect
        for (item in items.take(3)) {
            val bmp = de.nicgeon.couplesapp.memories.PhotoLoader.load(context, api, token, item.id, thumb = true, maxSide = 480)
            if (bmp != null) { image = bmp.asImageBitmap(); break }
        }
    }
    return image
}

/** Stand der heutigen Frage des Tages: wartet sie auf meine Antwort, und ist sie eine Frage von damals? */
internal data class DailyStatus(val open: Boolean = false, val repeat: Boolean = false)

/** Holt den Stand der heutigen Frage bei jedem Betreten der Startseite und bei jeder Rückkehr in die App neu. */
@androidx.compose.runtime.Composable
internal fun rememberDailyStatus(viewModel: AppViewModel, token: String): DailyStatus {
    var status by remember { mutableStateOf(DailyStatus()) }
    LaunchedEffect(token, de.nicgeon.couplesapp.core.ui.rememberResumes()) {
        viewModel.apiClient.dailyQuestion(token).onSuccess { status = DailyStatus(it.myAnswer == null, it.repeat != null) }
    }
    return status
}

/** Ob die heutige Frage des Tages noch auf meine Antwort wartet. */
@androidx.compose.runtime.Composable
internal fun rememberDailyOpen(viewModel: AppViewModel, token: String): Boolean = rememberDailyStatus(viewModel, token).open

/** Offene Spiele für die Heute-Karte: Einladungen an mich und Partien, in denen ich dran bin; [kind] nur, wenn es genau eine solche Partie gibt. */
internal class OpenGames(val invites: Int = 0, val turns: Int = 0, val kind: String? = null, val waiting: Int = 0) {
    /** Was auf dem Spielbrett in der Küche liegt. */
    val board: BoardGame get() = SceneLogic.gameBoard(invites, turns, waiting)
}

/** Holt die offenen Spiele beim Betreten der Startseite und bei jeder Spiele-Meldung neu. */
@androidx.compose.runtime.Composable
internal fun rememberOpenGames(viewModel: AppViewModel, token: String): OpenGames {
    var open by remember { mutableStateOf(OpenGames()) }
    LaunchedEffect(token) {
        suspend fun load() {
            viewModel.apiClient.games(token).onSuccess { r ->
                val invited = r.games.filter { it.invitesMe }
                val myTurn = r.games.filter { it.isActive && it.turnMine }
                val waiting = r.games.count { (it.isActive && !it.turnMine) || (it.isInvited && it.seat == 0) }
                open = OpenGames(invited.size, myTurn.size, (invited + myTurn).singleOrNull()?.kind, waiting)
            }
        }
        load()
        de.nicgeon.couplesapp.push.PushBus.events.collect { if (it.type == de.nicgeon.couplesapp.push.PushEventType.GAME) load() }
    }
    return open
}
