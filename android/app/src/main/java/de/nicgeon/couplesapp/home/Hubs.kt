package de.nicgeon.couplesapp.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Sd
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.countdown.CountdownCache
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.countdown.rememberToday
import de.nicgeon.couplesapp.countdown.toCalendar
import de.nicgeon.couplesapp.countdown.toViews
import de.nicgeon.couplesapp.pet.rememberHomePets
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.review.rememberReviewNew
import de.nicgeon.couplesapp.streak.rememberStreak

// Die beiden Verteiler-Seiten der Leiste: „Ihr zwei“ (was man gemeinsam tut) und „Erinnerungen“ (Fotos, Zeitleiste, Rückblicke).
// Die Seiten selbst (`TogetherPage`, `MemoriesHubPage`) sind rein und haben Render-Tests; `TogetherScreen` und `MemoriesHubScreen` holen den Stand.

/** Symbol und Farbe je Ziel: dieselben Töne wie die Möbel und die Heute-Karte (Violett Spiele, Honig Frage und Punkte, Rosé Haustier und Gutscheine, Salbei Pflanze und Listen, Dämmerblau Termine). */
@Composable
private fun hubLook(target: HubTarget): TodayLook {
    val e = CouplesTheme.extras
    val onStrong = if (e.isDark) Color(0xFF241A4D) else Color.White
    val honeyInk = Color(0xFF251B3A)
    return when (target) {
        HubTarget.DAILY -> TodayLook(Icons.Outlined.QuestionAnswer, e.honey, honeyInk)
        HubTarget.STREAK -> TodayLook(Icons.Outlined.Eco, e.sage, onStrong)
        HubTarget.PET -> TodayLook(Icons.Outlined.Pets, e.rose, onStrong)
        HubTarget.QUIZ -> TodayLook(Icons.AutoMirrored.Outlined.HelpOutline, e.violet, e.onViolet)
        HubTarget.GAMES -> TodayLook(Icons.Outlined.SportsEsports, e.violet, e.onViolet)
        HubTarget.GAMES_HISTORY -> TodayLook(Icons.Outlined.EmojiEvents, e.violet, e.onViolet)
        HubTarget.LISTS -> TodayLook(Icons.AutoMirrored.Outlined.ListAlt, e.sage, onStrong)
        HubTarget.DREAMS -> TodayLook(Icons.Outlined.PushPin, e.rose, onStrong)
        HubTarget.ADVENTURES -> TodayLook(Icons.Outlined.Backpack, e.honey, Color(0xFF251B3A))
        HubTarget.THANKS -> TodayLook(Icons.AutoMirrored.Outlined.StickyNote2, e.rose, onStrong)
        HubTarget.GOOD_NEWS -> TodayLook(Icons.Outlined.WbSunny, e.honey, Color(0xFF251B3A))
        HubTarget.QUARREL -> TodayLook(Icons.Outlined.Handshake, e.sage, onStrong)
        HubTarget.OFFLINE -> TodayLook(de.nicgeon.couplesapp.offline.OfflineIcons.Candle, e.honey, Color(0xFF251B3A))
        HubTarget.COUNTDOWN -> TodayLook(Icons.Outlined.HourglassTop, e.dusk, onStrong)
        HubTarget.POINTS -> TodayLook(Icons.Outlined.Savings, e.honey, honeyInk)
        HubTarget.VOUCHERS -> TodayLook(Icons.Outlined.ConfirmationNumber, e.rose, onStrong)
        HubTarget.REVIEW -> TodayLook(Icons.Outlined.MailOutline, e.rose, onStrong)
        HubTarget.WEEK_TALK -> TodayLook(Icons.Outlined.Verified, e.rose, onStrong)
        HubTarget.MOOD_HISTORY -> TodayLook(Icons.Outlined.BarChart, e.dusk, onStrong)
        HubTarget.MEMORIES, HubTarget.MEMORY_SETTINGS -> TodayLook(Icons.Outlined.PhotoLibrary, e.rose, onStrong)
        HubTarget.ACCOUNT_PROFILE -> TodayLook(Icons.Outlined.Person, e.violet, e.onViolet)
        HubTarget.ACCOUNT_COUPLE -> TodayLook(Icons.Outlined.Favorite, e.rose, onStrong)
        HubTarget.ACCOUNT_APPEARANCE -> TodayLook(Icons.Outlined.Brush, e.violet, e.onViolet)
        HubTarget.ACCOUNT_NOTIFICATIONS -> TodayLook(Icons.Outlined.Notifications, e.honey, honeyInk)
        HubTarget.ACCOUNT_WIDGETS -> TodayLook(Icons.Outlined.Widgets, e.dusk, onStrong)
        HubTarget.ACCOUNT_SECURITY -> TodayLook(Icons.Outlined.Lock, e.dusk, onStrong)
        HubTarget.ACCOUNT_DATA -> TodayLook(Icons.Outlined.Sd, e.honey, honeyInk)
        HubTarget.ACCOUNT_CONNECTION -> TodayLook(Icons.Outlined.Wifi, e.sage, onStrong)
        HubTarget.ACCOUNT_ABOUT -> TodayLook(Icons.Outlined.Info, e.dusk, onStrong)
    }
}

@Composable
private fun HubChip(text: String, tone: Color) {
    Box(Modifier.clip(CircleShape).background(tone.copy(alpha = 0.28f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun HubRowView(row: HubRow, first: Boolean, onOpen: (HubTarget) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val look = hubLook(row.target)
    val description = row.description
    // Bei großer Systemschrift würde das Kennzeichen neben dem Text zu viel Breite nehmen: dann steht es unter dem Stand
    val stackChip = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.4f
    Column {
        if (!first) HorizontalDivider(color = scheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .clickable(role = Role.Button) { onOpen(row.target) }
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TodayTile(look, 44.dp, 16.dp, 24.dp)
            Column(Modifier.weight(1f)) {
                Text(row.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (row.sub.isNotEmpty()) Text(row.sub, fontSize = 13.sp, lineHeight = 16.sp, color = scheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (stackChip) row.chip?.let { Box(Modifier.padding(top = 6.dp)) { HubChip(it, look.bg) } }
            }
            if (!stackChip) row.chip?.let { HubChip(it, look.bg) }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Eine Gruppe: kleine Überschrift, darunter eine Karte mit den Zeilen. */
@Composable
internal fun HubGroupCard(group: HubGroup, onOpen: (HubTarget) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Text(
            group.label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp, color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp).semantics { heading() }
        )
        Surface(shape = RoundedCornerShape(26.dp), color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
            Column {
                group.rows.forEachIndexed { i, row -> HubRowView(row, first = i == 0, onOpen = onOpen) }
            }
        }
    }
}

/** Gemeinsamer Rahmen: große Überschrift mit Zeile darunter, rechts optional eine Taste, darunter die Inhalte. */
@Composable
internal fun HubPage(title: String, sub: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Text(sub, fontSize = 14.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            action()
        }
        content()
    }
}

/** „Ihr zwei“: alles, was ihr gemeinsam tut, in vier Gruppen. */
@Composable
internal fun TogetherPage(groups: List<HubGroup>, onOpen: (HubTarget) -> Unit, modifier: Modifier = Modifier) {
    HubPage(t(R.string.nav_together), t(R.string.hub_together_sub), modifier) {
        groups.forEach { HubGroupCard(it, onOpen) }
    }
}

/** „Erinnerungen“: Fotos und Zeitleiste groß, darunter die Rückblicke; das Zahnrad führt zur Fotoquelle. */
@Composable
internal fun MemoriesHubPage(looks: HubGroup, onOpen: (HubTarget) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    val gearDescription = t(R.string.memories_source_title)
    HubPage(
        title = t(R.string.memories_title), sub = t(R.string.hub_memories_sub), modifier = modifier,
        action = {
            Surface(
                shape = CircleShape, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onOpen(HubTarget.MEMORY_SETTINGS) }.semantics { contentDescription = gearDescription }
            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Settings, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(24.dp)) } }
        }
    ) {
        val title = t(R.string.hub_photos_title)
        val sub = t(R.string.hub_photos_sub)
        val openText = t(R.string.hub_photos_open)
        // Drei Farbflächen statt echter Fotos: nichts Persönliches auf einer Seite, die man vor anderen aufschlägt
        val thumbs = if (e.isDark) listOf(Color(0xFFB8664A) to Color(0xFF8A3558), Color(0xFF4F7D93) to Color(0xFF34447F), Color(0xFFA8863A) to Color(0xFF7A4B00))
        else listOf(Color(0xFFF4B28A) to Color(0xFFE0627F), Color(0xFF8CC4D9) to Color(0xFF5B6FB5), Color(0xFFF2D487) to Color(0xFFE9A23B))
        Surface(
            shape = RoundedCornerShape(28.dp), color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable(role = Role.Button) { onOpen(HubTarget.MEMORIES) }
                .semantics(mergeDescendants = true) { contentDescription = "$title, $sub, $openText" }
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    thumbs.forEach { (a, b) ->
                        Box(Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(a, b))))
                    }
                }
                val openPill: @Composable () -> Unit = {
                    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape).background(scheme.primary).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Text(openText, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = scheme.onPrimary)
                    }
                }
                val texts: @Composable () -> Unit = {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(sub, fontSize = 13.sp, lineHeight = 17.sp, color = scheme.onSurfaceVariant)
                }
                // Bei großer Systemschrift steht die Taste unter dem Text, damit der Titel nicht in schmale Zeilen bricht
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.4f) {
                    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column { texts() }
                        openPill()
                    }
                } else {
                    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) { texts() }
                        openPill()
                    }
                }
            }
        }
        HubGroupCard(looks, onOpen)
    }
}

/**
 * Der Stand für die Verteiler: dieselben Quellen wie auf der Startseite, beim Öffnen frisch geholt (die Seiten der Startseite sind dann nicht im Bild,
 * ihr Stand wäre veraltet). Nur Zustände und Zahlen.
 */
@Composable
internal fun rememberHubFacts(viewModel: AppViewModel, token: String, partner: PartnerResponse?, partnerName: String): HubFacts {
    val partnerId = partner?.partnerId
    val daily = rememberDailyStatus(viewModel, token)
    val openGames = rememberOpenGames(viewModel, token)
    // Bei mehreren Tieren steht das da, das euch am dringendsten braucht
    val pet = de.nicgeon.couplesapp.pet.neediest(rememberHomePets(viewModel, token))
    val streak = rememberStreak(viewModel.apiClient, token)
    LaunchedEffect(token) { viewModel.apiClient.pointsSummary(token).onSuccess { viewModel.pointsSummary = it } }
    LaunchedEffect(token) { runCatching { viewModel.voucherRepository.restore() } }
    LaunchedEffect(token) { viewModel.apiClient.thanks(token).onSuccess { viewModel.thanksUnread = it.unread } }
    // Das Fenster des Wochengesprächs öffnet Sonntag um 18 Uhr ohne Meldung: beim Öffnen des Verteilers frisch holen
    LaunchedEffect(token) { viewModel.apiClient.weekTalk(token).onSuccess { viewModel.weekTalk = it } }
    LaunchedEffect(token) { viewModel.apiClient.goodNews(token).onSuccess { viewModel.goodNewsWaiting = de.nicgeon.couplesapp.goodnews.GoodNewsLogic.waiting(it).size } }
    LaunchedEffect(token) { viewModel.apiClient.quarrel(token).onSuccess { viewModel.quarrelWaiting = it.waiting } }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(token) { viewModel.apiClient.offline(token).onSuccess { de.nicgeon.couplesapp.offline.acceptOfflineState(viewModel, context, it) } }
    LaunchedEffect(token) { viewModel.apiClient.adventures(token).onSuccess { viewModel.adventureWaiting = de.nicgeon.couplesapp.adventure.AdventureLogic.waitingForMe(it).size } }
    val vouchers = viewModel.voucherRepository.vouchers.collectAsState(initial = emptyList()).value.count { it.can.confirm }
    LaunchedEffect(token, partnerId) {
        if (partnerId != null) viewModel.apiClient.countdowns(token).onSuccess { viewModel.countdownCache = CountdownCache(partnerId, it.countdowns) }
    }
    val today = rememberToday()
    val anniversaryName = t(R.string.countdown_anniversary)
    val items = viewModel.countdownCache?.takeIf { it.partnerId == partnerId }?.items
    val next = remember(items, today, anniversaryName) { items?.toViews(today)?.toCalendar(anniversaryName) as? CountdownCalendar.Next }
    return HubFacts(
        partnerName = partnerName,
        dailyOpen = daily.open,
        dailyRepeat = daily.repeat,
        weekTalk = viewModel.weekTalk,
        streakDays = streak?.current ?: 0,
        plantWilt = streak?.let { if (it.crumbled) 3 else it.wilt } ?: 0,
        petName = pet?.name,
        petStatus = pet?.status ?: "OK",
        gameInvites = openGames.invites,
        gameTurns = openGames.turns,
        countdownName = next?.name,
        countdownDays = next?.days,
        points = viewModel.pointsSummary?.balance,
        vouchersToConfirm = vouchers,
        reviewNew = rememberReviewNew(viewModel, partner),
        adventureWaiting = viewModel.adventureWaiting,
        thanksUnread = viewModel.thanksUnread,
        goodNewsWaiting = viewModel.goodNewsWaiting,
        quarrelWaiting = viewModel.quarrelWaiting,
        offlineStage = de.nicgeon.couplesapp.offline.OfflineLogic.stage(viewModel.offline),
        offlineMinutesLeft = de.nicgeon.couplesapp.offline.OfflineLogic.minutesLeft(viewModel.offline?.running)
    )
}

@Composable
internal fun TogetherScreen(viewModel: AppViewModel, token: String, partner: PartnerResponse?, partnerName: String, onOpen: (HubTarget) -> Unit) {
    val facts = rememberHubFacts(viewModel, token, partner, partnerName)
    TogetherPage(togetherGroups(facts), onOpen)
}

@Composable
internal fun MemoriesHubScreen(viewModel: AppViewModel, token: String, partner: PartnerResponse?, partnerName: String, onOpen: (HubTarget) -> Unit) {
    val facts = rememberHubFacts(viewModel, token, partner, partnerName)
    MemoriesHubPage(memoryLooks(facts), onOpen)
}
