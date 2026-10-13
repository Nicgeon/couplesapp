package de.nicgeon.couplesapp.home

import androidx.compose.ui.graphics.asImageBitmap
import de.nicgeon.couplesapp.core.i18n.AppLocale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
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
import de.nicgeon.couplesapp.mood.MoodLiveEffect
import de.nicgeon.couplesapp.mood.MoodPickerSheet
import de.nicgeon.couplesapp.mood.moodLabelFor
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.basePose
import de.nicgeon.couplesapp.pet.rememberHomePet
import de.nicgeon.couplesapp.streak.StreakSheet
import de.nicgeon.couplesapp.streak.rememberStreak
import kotlinx.coroutines.delay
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
    onOpenPet: () -> Unit,
    onOpenVouchers: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenMemories: () -> Unit = {},
    onOpenDaily: () -> Unit = {},
    onOpenReview: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val moodRepository = viewModel.moodRepository
    val partnerName = partner.displayName ?: partner.email

    MoodLiveEffect(apiClient = viewModel.apiClient, token = token, moodRepository = moodRepository)

    val myMoodFlow = remember(moodRepository, token) { moodRepository.observeMyMood(token) }
    val partnerMoodFlow = remember(moodRepository, token) { moodRepository.observePartnerMood(token) }
    val myMoodResource by myMoodFlow.collectAsState(initial = Resource.Loading(null))
    val partnerMoodResource by partnerMoodFlow.collectAsState(initial = Resource.Loading(null))
    val myMoodId = ((myMoodResource.data) as? MoodStatus.Found)?.mood?.mood
    val partnerMoodId = ((partnerMoodResource.data) as? MoodStatus.Found)?.mood?.mood

    val pet = rememberHomePet(viewModel, token)
    val streak = rememberStreak(viewModel.apiClient, token, myMoodId)
    val frameImage = rememberFramePhoto(viewModel, token)
    val dailyOpen = rememberDailyOpen(viewModel, token)
    var showStreak by remember { mutableStateOf(false) }
    val milestone = streak?.current?.takeIf { it in STREAK_MILESTONES }

    var showPicker by remember { mutableStateOf(false) }
    var moodError by remember { mutableStateOf("") }
    // Tap auf die "Du"-Kachel im Homescreen-Widget hat die App geöffnet und genau dafür diese Anfrage
    // hinterlegt - Auswahl direkt aufklappen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.consumeMoodPickerOpenRequest()) showPicker = true
    }

    // Kurzer Hinweis mit dem Namen der Partner-Stimmung (die Szene selbst zeigt keinen Text)
    var peek by remember { mutableStateOf(false) }
    LaunchedEffect(peek) {
        if (peek) {
            delay(2500)
            peek = false
        }
    }

    val state = RoomState(
        myMoodId = myMoodId,
        partnerMoodId = partnerMoodId,
        myMoodLabel = moodLabelFor(myMoodId).takeIf { myMoodId != null } ?: t(R.string.home_noch_keine_stimmung),
        partnerMoodLabel = moodLabelFor(partnerMoodId).takeIf { partnerMoodId != null } ?: t(R.string.home_noch_keine_stimmung),
        partnerName = partnerName,
        petSpecies = pet?.species,
        petName = pet?.name,
        petPose = pet?.let { de.nicgeon.couplesapp.pet.displayPose(it) } ?: PetPose.IDLE,
        // Fenster: Uhrzeit des Geräts, oder (abgeschaltet) fest Tag im hellen und Nacht im dunklen Theme
        timeOfDay = if (viewModel.ui.windowTime) remember { TimeOfDay.forHour(LocalTime.now().hour) }
        else if (CouplesTheme.extras.isDark) TimeOfDay.NIGHT else TimeOfDay.DAY,
        streakDays = streak?.current ?: 0,
        plantWilt = streak?.let { if (it.crumbled) 3 else it.wilt } ?: 0,
        frameImage = frameImage,
        dailyOpen = dailyOpen,
        weekNumber = weekIndexSince(partner.pairedAt),
        weekDots = weekDots(streak?.recentDays),
        reviewNew = de.nicgeon.couplesapp.review.ReviewTiming.isNew(java.time.LocalDateTime.now(), viewModel.ui.reviewSeenWeek)
    )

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
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            RoomHeader(
                name = displayName,
                myInitial = (viewModel.displayName ?: viewModel.email)?.firstOrNull()?.uppercaseChar(),
                partnerInitial = partnerName.firstOrNull()?.uppercaseChar(),
                daysTogether = daysTogether,
                onOpenAccount = onOpenAccount
            )
            RoomList(
                state = state,
                onMood = { showPicker = true },
                onPet = onOpenPet,
                onQuiz = onOpenQuiz,
                onVouchers = onOpenVouchers,
                onStreak = { showStreak = true },
                onMemories = onOpenMemories,
                onDaily = onOpenDaily,
                onReview = onOpenReview,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(16.dp))
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            LivingRoomScene(
                state = state,
                onMyLamp = { showPicker = true },
                onPartnerLamp = { peek = true },
                onShelf = onOpenQuiz,
                onChair = onOpenPet,
                onGift = onOpenVouchers,
                onPlant = { showStreak = true },
                onFrame = onOpenMemories,
                onDaily = onOpenDaily,
                onReview = onOpenReview,
                shootingStar = milestone != null && viewModel.shotMilestone != milestone &&
                    !viewModel.ui.reduceMotion && state.timeOfDay != TimeOfDay.DAY,
                onShootingStarDone = { viewModel.shotMilestone = milestone ?: 0 }
            )

            RoomHeader(
                name = displayName,
                myInitial = (viewModel.displayName ?: viewModel.email)?.firstOrNull()?.uppercaseChar(),
                partnerInitial = partnerName.firstOrNull()?.uppercaseChar(),
                daysTogether = daysTogether,
                onOpenAccount = onOpenAccount,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            AnimatedVisibility(
                visible = peek,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 20.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        "$partnerName · ${state.partnerMoodLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showStreak) {
        StreakSheet(streak = streak, partnerName = partnerName.substringBefore('@'), onDismiss = { showStreak = false })
    }

    if (showPicker) {
        MoodPickerSheet(
            currentMood = myMoodId,
            onDismiss = { showPicker = false },
            onSelect = { moodId ->
                // Optimistisch: Repository schreibt sofort lokal, egal ob on- oder offline - der Picker kann sich sofort schließen.
                showPicker = false
                scope.launch {
                    moodRepository.setMood(token, moodId)
                        .onFailure { moodError = it.message ?: "" }
                        .onSuccess { moodError = "" }
                }
            }
        )
    }
}

@Composable
private fun RoomHeader(
    name: String,
    myInitial: Char?,
    partnerInitial: Char?,
    daysTogether: Long?,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = CouplesTheme.extras
    val date = remember { LocalDate.now().format(DateTimeFormatter.ofPattern(if (AppLocale.language() == "de") "EEEE, d. MMMM" else "EEEE, MMMM d", AppLocale.locale())) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/** Ob die heutige Frage des Tages noch auf meine Antwort wartet (bei jedem Betreten der Startseite neu geprüft). */
@androidx.compose.runtime.Composable
private fun rememberDailyOpen(viewModel: AppViewModel, token: String): Boolean {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(token) {
        viewModel.apiClient.dailyQuestion(token).onSuccess { open = it.myAnswer == null }
    }
    return open
}

/** Montag bis Sonntag der laufenden Woche: an welchen Tagen wart ihr beide dabei (nach den letzten Tagen der Streak). */
private fun weekDots(days: List<de.nicgeon.couplesapp.core.network.StreakDay>?): List<Boolean> {
    val monday = de.nicgeon.couplesapp.review.ReviewTiming.mondayOf(java.time.LocalDate.now())
    val joint = days.orEmpty().filter { it.mine && it.partner }.map { it.date }.toSet()
    return (0L..6L).map { monday.plusDays(it).toString() in joint }
}

/** Wievielte Woche seit der Verbindung des Paars (die Woche der Verbindung ist die erste); entspricht `weekIndex` des Backends. */
private fun weekIndexSince(pairedAt: String): Int = runCatching {
    val paired = de.nicgeon.couplesapp.review.ReviewTiming.mondayOf(java.time.Instant.parse(pairedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
    (java.time.temporal.ChronoUnit.WEEKS.between(paired, de.nicgeon.couplesapp.review.ReviewTiming.mondayOf(java.time.LocalDate.now())) + 1).toInt().coerceAtLeast(1)
}.getOrDefault(1)
