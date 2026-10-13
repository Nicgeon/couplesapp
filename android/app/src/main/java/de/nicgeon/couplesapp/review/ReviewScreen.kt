@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package de.nicgeon.couplesapp.review

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import de.nicgeon.couplesapp.memories.PhotoLoader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private val DAY_KEYS = 7

private fun weekdayShort(i: Int): String = java.time.DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, AppLocale.locale()).take(2)

private fun weekdayLong(iso: String): String = runCatching {
    LocalDate.parse(iso).dayOfWeek.getDisplayName(TextStyle.FULL, AppLocale.locale())
}.getOrDefault(iso)

private fun rangeLabel(w: ReviewWeek): String = runCatching {
    val f = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppLocale.locale())
    "${f.format(LocalDate.parse(w.weekStart))} – ${f.format(LocalDate.parse(w.weekEnd))}"
}.getOrDefault("${w.weekStart} – ${w.weekEnd}")

/** Wochenrückblick: eine Seite mit Streak, Stimmungen, Fragen, Foto, Haustier und einer Frage fürs Wochenende; die Woche lässt sich wechseln. */
@Composable
fun ReviewScreen(viewModel: AppViewModel, token: String, initialWeek: String?, onBack: () -> Unit, onStory: (String) -> Unit = {}) {
    val api = viewModel.apiClient
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
    val partnerName = partner?.displayName ?: partner?.email?.substringBefore('@') ?: t(R.string.common_partner)
    val myName = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: t(R.string.common_du)

    var week by remember { mutableStateOf(initialWeek) }
    var data by remember { mutableStateOf<ReviewWeek?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(week, token) {
        api.reviewWeek(token, week).onSuccess {
            data = it; error = ""
            // Der Aufkleber am Wandkalender verschwindet, sobald der Rückblick dieser Woche offen war
            if (viewModel.ui.reviewSeenWeek != it.weekStart) viewModel.updateUi { ui -> ui.copy(reviewSeenWeek = it.weekStart) }
        }.onFailure { error = it.userMessage() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(t(R.string.review_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }
        val d = data
        if (d == null) {
            Text(error.ifEmpty { t(R.string.voucher_lade) }, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            return@Column
        }
        androidx.compose.material3.FilledTonalButton(
            onClick = { onStory(d.weekStart) }, shape = CircleShape,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(48.dp)
        ) { Text(t(R.string.review_story_open), fontWeight = FontWeight.Bold) }
        WeekSwitcher(d, onPrev = { week = LocalDate.parse(d.weekStart).minusWeeks(1).toString() }, onNext = { week = LocalDate.parse(d.weekStart).plusWeeks(1).toString() })
        Hero(d, myName, partnerName)
        PlantCard(d)
        MoodCard(d, myName, partnerName)
        DailyCard(d, partnerName)
        PhotoCard(viewModel, token, d)
        PetCard(d, partnerName)
        if (d.quizzesFinished > 0) {
            ReviewCard(t(R.string.common_quiz), t(R.string.review_quiz_sub), Icons.Outlined.Quiz) {
                Text(tPlural(R.plurals.review_quiz_count, d.quizzesFinished), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (d.starter.isNotEmpty()) Starter(d.starter)
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun WeekSwitcher(d: ReviewWeek, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (d.hasPrev) IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = t(R.string.review_prev)) }
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rangeLabel(d), style = MaterialTheme.typography.titleMedium)
            Text(
                if (d.isCurrent) t(R.string.review_week_this) else t(R.string.review_week_number, d.weekNumber),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (d.hasNext) IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = t(R.string.review_next)) }
        }
    }
}

@Composable
private fun Hero(d: ReviewWeek, myName: String, partnerName: String) {
    val (title, sub) = when {
        d.daysComplete >= 7 -> R.string.review_hero_full_title to R.string.review_hero_full_sub
        d.daysComplete >= 4 -> R.string.review_hero_good_title to R.string.review_hero_good_sub
        d.daysComplete >= 1 -> R.string.review_hero_quiet_title to R.string.review_hero_quiet_sub
        else -> R.string.review_hero_still_title to R.string.review_hero_still_sub
    }
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    val second = if (d.daysComplete >= 4) (if (dark) Color(0xFFB8325F) else Color(0xFFD9547E)) else (if (dark) Color(0xFF9DAEEA) else Color(0xFF5B6FB5))
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(if (dark) Color(0xFF4B2F94) else Color(0xFF7A52D6), second)))
            .padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t(R.string.review_hero_names, myName, partnerName, d.weekNumber), color = Color.White.copy(alpha = 0.95f), style = MaterialTheme.typography.labelLarge)
            Text(t(title), color = Color.White, fontSize = 31.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.widthIn(max = 300.dp))
            Text(t(sub), color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                HeroChip(t(R.string.review_chip_days, d.daysComplete))
                if (d.streak > 0) HeroChip(tPlural(R.plurals.streak_in_a_row, d.streak))
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Text(
        text, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun ReviewCard(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun PlantCard(d: ReviewWeek) {
    val scheme = MaterialTheme.colorScheme
    val sage = if (CouplesTheme.extras.isDark) MoodFamily.CALM.dark else MoodFamily.CALM.light
    ReviewCard(t(R.string.review_plant_title), t(R.string.review_plant_sub), Icons.Filled.Spa) {
        Row(Modifier.fillMaxWidth()) {
            d.days.forEachIndexed { i, day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(if (day.complete) sage else scheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        if (day.complete) Icon(Icons.Filled.Spa, contentDescription = t(R.string.review_plant_title), tint = Color.White, modifier = Modifier.size(18.dp))
                        else if (day.wilt > 0) Text("–", color = scheme.onSurfaceVariant)
                    }
                    Text(weekdayShort(i), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
        Text(
            when {
                d.daysComplete >= 7 -> t(R.string.review_plant_full)
                d.days.any { it.wilt > 0 } -> t(R.string.review_plant_wilt)
                else -> t(R.string.review_plant_some, d.daysComplete)
            },
            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MoodCard(d: ReviewWeek, myName: String, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    fun color(id: String?): Color? = moodFamilyOf(id)?.let { if (dark) it.dark else it.light }
    ReviewCard(t(R.string.review_mood_title), t(R.string.review_mood_sub), Icons.Outlined.EmojiEmotions) {
        if (d.days.none { it.moodMine != null || it.moodPartner != null }) {
            Text(t(R.string.review_mood_none), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            return@ReviewCard
        }
        Row(Modifier.fillMaxWidth().padding(start = 52.dp)) {
            for (i in 0 until DAY_KEYS) Text(weekdayShort(i), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        }
        listOf(myName to { x: de.nicgeon.couplesapp.core.network.ReviewDay -> x.moodMine }, partnerName to { x -> x.moodPartner }).forEach { (name, pick) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.width(52.dp), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
                d.days.forEach { day ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val c = color(pick(day))
                        Box(Modifier.size(28.dp).clip(CircleShape).let { if (c != null) it.background(c) else it.background(scheme.surfaceVariant.copy(alpha = 0.6f)) })
                    }
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                MoodFamily.AFFECTION to R.string.review_fam_affection, MoodFamily.JOY to R.string.review_fam_joy, MoodFamily.CALM to R.string.review_fam_calm,
                MoodFamily.QUIET to R.string.review_fam_quiet, MoodFamily.TENSION to R.string.review_fam_tension
            ).forEach { (fam, label) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (dark) fam.dark else fam.light))
                    Text(t(label), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
        d.days.firstOrNull { x -> moodFamilyOf(x.moodMine) != null && moodFamilyOf(x.moodMine) == moodFamilyOf(x.moodPartner) }?.let {
            Text(t(R.string.review_mood_same, weekdayLong(it.day)), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DailyCard(d: ReviewWeek, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    ReviewCard(t(R.string.daily_title), t(R.string.review_daily_sub), Icons.Outlined.QuestionAnswer) {
        val h = d.daily.highlight
        if (h == null) {
            Text(t(R.string.review_daily_empty), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            return@ReviewCard
        }
        Text(t(R.string.review_daily_count, d.daily.answered, maxOf(d.daily.total, d.daily.answered)), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(scheme.primaryContainer).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t(R.string.review_daily_highlight, weekdayLong(h.day)).uppercase(), style = MaterialTheme.typography.labelSmall, color = scheme.onPrimaryContainer.copy(alpha = 0.8f))
            Text(h.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = scheme.onPrimaryContainer)
        }
        Bubble(t(R.string.common_du), h.myAnswer, mine = true)
        Bubble(partnerName, h.partnerAnswer, mine = false)
    }
}

@Composable
private fun Bubble(who: String, text: String, mine: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(who, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Surface(
            shape = if (mine) RoundedCornerShape(24.dp, 24.dp, 6.dp, 24.dp) else RoundedCornerShape(24.dp, 24.dp, 24.dp, 6.dp),
            color = if (mine) scheme.primary else scheme.background,
            border = if (mine) null else BorderStroke(1.dp, scheme.outlineVariant),
            modifier = Modifier.widthIn(max = 300.dp)
        ) { Text(text, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), color = if (mine) scheme.onPrimary else scheme.onSurface) }
    }
}

@Composable
private fun PhotoCard(viewModel: AppViewModel, token: String, d: ReviewWeek) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val featured = d.photos.featured
    var bitmap by remember(featured?.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(featured?.id) {
        if (featured != null) bitmap = PhotoLoader.load(context, viewModel.apiClient, token, featured.id, thumb = false, maxSide = 1200)
    }
    ReviewCard(t(R.string.review_photo_title), t(R.string.review_photo_sub), Icons.Outlined.Image) {
        if (featured == null) {
            Text(t(R.string.review_photo_empty), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            return@ReviewCard
        }
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp)).background(scheme.surfaceVariant)) {
            bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))).padding(start = 14.dp, end = 14.dp, top = 30.dp, bottom = 12.dp)) {
                Text(
                    listOfNotNull(featured.caption?.takeIf { it.isNotBlank() }, weekdayLong(featured.takenAt.take(10))).joinToString(" · "),
                    color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1
                )
            }
        }
        Text(tPlural(R.plurals.review_photo_count, d.photos.count), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun PetCard(d: ReviewWeek, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    val pet = d.pet
    if (pet.name == null) return
    ReviewCard(pet.name, t(R.string.review_pet_sub), Icons.Outlined.Pets) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(pet.fed to R.string.review_pet_fed, pet.played to R.string.review_pet_played, pet.patted to R.string.review_pet_patted).forEach { (n, label) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(scheme.secondaryContainer).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = scheme.onSecondaryContainer)
                    Text(t(label), style = MaterialTheme.typography.labelMedium, color = scheme.onSecondaryContainer.copy(alpha = 0.8f))
                }
            }
        }
        val story = when {
            pet.luredBy == "me" -> t(R.string.review_pet_lured_me)
            pet.luredBy == "partner" -> t(R.string.review_pet_lured_partner, partnerName)
            pet.away > 0 && pet.returned > 0 -> t(R.string.review_pet_returned)
            pet.fed + pet.played + pet.patted >= 6 -> t(R.string.review_pet_spoiled, pet.name)
            pet.fed + pet.played + pet.patted <= 3 -> t(R.string.review_pet_missed, pet.name)
            else -> null
        }
        story?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant) }
    }
}

@Composable
private fun Starter(text: String) {
    val dark = CouplesTheme.extras.isDark
    val bg = if (dark) Color(0xFF3A2F2A) else Color(0xFFFFF3DD)
    val fg = if (dark) Color(0xFFFBE3B8) else Color(0xFF6B4310)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(bg).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(t(R.string.review_starter_label).uppercase(), color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Text(text, color = fg, fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text(t(R.string.review_starter_hint), color = fg.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
    }
}
