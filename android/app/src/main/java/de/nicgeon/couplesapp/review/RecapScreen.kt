package de.nicgeon.couplesapp.review

import de.nicgeon.couplesapp.pairing.shownName
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import androidx.compose.material.icons.outlined.SportsEsports
import de.nicgeon.couplesapp.games.GameLogo
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.memories.PhotoLoader
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.roundToInt

private const val SLIDE_MS = 9000
private const val FAMILY_NONE = 0

internal fun slideBrush(slide: RecapSlide, w: ReviewWeek): Brush = when (slide) {
    RecapSlide.INTRO, RecapSlide.OUTRO -> Brush.linearGradient(listOf(Color(0xFF5B3FC4), Color(0xFFB8325F)), Offset.Zero, Offset(600f, 1800f))
    RecapSlide.PLANT -> Brush.verticalGradient(listOf(Color(0xFF1F5A44), Color(0xFF5FA77C), Color(0xFF9ED4B2)))
    RecapSlide.MOODS -> Brush.linearGradient(listOf(Color(0xFF3B4C9B), Color(0xFF8B3E8F), Color(0xFFD9547E)), Offset.Zero, Offset(500f, 1800f))
    RecapSlide.DAILY -> Brush.linearGradient(listOf(Color(0xFFE9A23B), Color(0xFFD9547E)), Offset.Zero, Offset(500f, 1800f))
    RecapSlide.PHOTO -> Brush.verticalGradient(listOf(Color(0xFF26233A), Color(0xFF26233A)))
    RecapSlide.PET -> Brush.verticalGradient(listOf(Color(0xFF2A2050), Color(0xFF4B2F94), Color(0xFF7A52D6)))
    RecapSlide.QUIZ -> Brush.verticalGradient(listOf(Color(0xFF26233A), Color(0xFF3B4C9B), Color(0xFF5B6FB5)))
    RecapSlide.TOUCH -> Brush.linearGradient(listOf(Color(0xFFB8325F), Color(0xFFD9547E), Color(0xFFE9A23B)), Offset.Zero, Offset(500f, 1800f))
    RecapSlide.LISTS -> Brush.verticalGradient(listOf(Color(0xFF1F5A44), Color(0xFF2F7A57), Color(0xFF5FA77C)))
    RecapSlide.POINTS -> Brush.linearGradient(listOf(Color(0xFFB8325F), Color(0xFFD9547E), Color(0xFFE9A23B)), Offset.Zero, Offset(500f, 1800f))
    RecapSlide.GAMES -> Brush.verticalGradient(listOf(Color(0xFF17404A), Color(0xFF1B717C), Color(0xFF4F9FAA)))
    RecapSlide.COUNTDOWN -> Brush.verticalGradient(listOf(Color(0xFF26233A), Color(0xFF4B2F94), Color(0xFF7A52D6)))
    RecapSlide.STARTER -> Brush.verticalGradient(listOf(Color(0xFFFFF3DD), Color(0xFFFFD98A)))
}

internal fun fgFor(slide: RecapSlide) = if (slide == RecapSlide.STARTER) Color(0xFF4A2F08) else Color.White

/** 0 → 1 mit Verzögerung; bei „Bewegung reduzieren“ sofort 1. */
@Composable
private fun reveal(reduce: Boolean, delayMs: Int = 0, durationMs: Int = 800): Float {
    val a = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
            delay(delayMs.toLong())
            a.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
        }
    }
    return a.value
}

/** Story zum Wochenrückblick: Vollbild-Folien zum Durchtippen (rechts weiter, links zurück, gedrückt halten pausiert, nach unten wischen schließt). */
@Composable
fun RecapScreen(viewModel: AppViewModel, token: String, week: String?, onClose: () -> Unit, onDetails: () -> Unit, onTalk: (String) -> Unit = {}) {
    val api = viewModel.apiClient
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
    val partnerName = partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myName = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: t(R.string.common_du)
    val reduce = viewModel.ui.reduceMotion

    var data by remember { mutableStateOf<ReviewWeek?>(null) }
    LaunchedEffect(week, token) {
        api.reviewWeek(token, week).onSuccess {
            data = it
            if (viewModel.ui.reviewSeenWeek != it.weekStart) viewModel.updateUi { ui -> ui.copy(reviewSeenWeek = it.weekStart) }
        }.onFailure { onDetails() } // ohne Daten gibt es nichts zu erzählen: die Seite zeigt den Fehler
    }
    BackHandler(onBack = onClose)

    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize().background(Color(0xFF5B3FC4)))
        return
    }
    val slides = remember(d) { RecapPlan.slides(d) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val last = slides.lastIndex
    val current = slides[index.coerceIn(0, last)]
    val progress = remember(index) { Animatable(0f) }

    // Jede Folie läuft von selbst weiter; der Abschluss bleibt stehen
    LaunchedEffect(index, paused) {
        if (!paused && current != RecapSlide.OUTRO) {
            progress.animateTo(1f, tween(((1f - progress.value) * SLIDE_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
            if (index < last) index++
        }
    }

    val fg = fgFor(current)
    Box(
        Modifier.fillMaxSize().background(slideBrush(current, d))
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total > 220f) onClose() }) { _, dy -> total += dy }
            }
            .pointerInput(last) {
                detectTapGestures(
                    onPress = { paused = true; tryAwaitRelease(); paused = false },
                    onTap = { pos -> if (pos.x < size.width / 3f) index = (index - 1).coerceAtLeast(0) else if (index < last) index++ }
                )
            }
    ) {
        androidx.compose.runtime.key(index) {
            if (current == RecapSlide.PHOTO) {
                // Das Foto füllt den ganzen Bildschirm, auch hinter der Kopfzeile
                PhotoSlide(viewModel, token, d, reduce, fg)
            } else {
                Box(Modifier.fillMaxSize().padding(horizontal = 24.dp).statusBarsPadding().padding(top = 64.dp, bottom = 56.dp)) {
                    SlideBody(current, d, myName, partnerName, reduce, fg, onDetails, onClose, onTalk)
                }
            }
        }
        // Kopf: Fortschritt, Woche, Schließen (liegt über den Gesten und fängt sie selbst ab)
        Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(end = 12.dp)) {
                slides.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(fg.copy(alpha = 0.3f))) {
                        val f = if (i < index) 1f else if (i == index) progress.value else 0f
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(fg.copy(alpha = 0.95f)))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t(R.string.review_week_number, d.weekIndex).uppercase(), color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = t(R.string.recap_close), tint = fg) }
            }
        }
        if (current != RecapSlide.OUTRO) {
            Text(
                if (index == 0) t(R.string.recap_tap_start) else t(R.string.recap_tap_next), color = fg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
            )
        }
    }
}

@Composable
private fun Sparkles(color: Color, points: List<Triple<Float, Float, Float>>) {
    Canvas(Modifier.fillMaxSize()) {
        points.forEach { (fx, fy, r) ->
            val x = size.width * fx; val y = size.height * fy; val rr = r * density
            drawPath(Path().apply {
                moveTo(x, y - rr); quadraticBezierTo(x, y, x + rr, y); quadraticBezierTo(x, y, x, y + rr)
                quadraticBezierTo(x, y, x - rr, y); quadraticBezierTo(x, y, x, y - rr); close()
            }, color.copy(alpha = 0.85f))
        }
        drawCircle(color.copy(alpha = 0.08f), 190f * density, Offset(size.width * 0.9f, size.height * 0.92f))
    }
}

@Composable
private fun Big(text: String, size: Int, color: Color) =
    Text(text, color = color, fontSize = size.sp, lineHeight = (size * 0.95f).sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.04f * size).sp)

@Composable
private fun Pill(text: String, color: Color, icon: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.2f)).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { icon?.invoke(); Text(text, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
internal fun SlideBody(slide: RecapSlide, d: ReviewWeek, myName: String, partnerName: String, reduce: Boolean, fg: Color, onDetails: () -> Unit, onClose: () -> Unit, onTalk: (String) -> Unit = {}) {
    val appear = reveal(reduce, 0, 500)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear }) {
        Sparkles(fg, listOf(Triple(0.85f, 0.18f, 14f), Triple(0.9f, 0.4f, 7f), Triple(0.12f, 0.8f, 9f)))
        when (slide) {
            RecapSlide.INTRO -> Intro(d, myName, partnerName, reduce, fg)
            RecapSlide.PLANT -> Plant(d, reduce, fg)
            RecapSlide.MOODS -> Moods(d, myName, partnerName, reduce, fg)
            RecapSlide.DAILY -> Daily(d, reduce, fg)
            RecapSlide.PHOTO -> Unit
            RecapSlide.PET -> Pet(d, partnerName, reduce, fg)
            RecapSlide.TOUCH -> Touch(d, myName, partnerName, reduce, fg)
            RecapSlide.QUIZ -> Quiz(d, reduce, fg)
            RecapSlide.LISTS -> Lists(d, reduce, fg)
            RecapSlide.POINTS -> PointsSlide(d, reduce, fg)
            RecapSlide.GAMES -> GamesSlide(d, partnerName, reduce, fg)
            RecapSlide.COUNTDOWN -> CountdownSlide(d, reduce, fg)
            RecapSlide.STARTER -> Starter(d, reduce, fg)
            RecapSlide.OUTRO -> Outro(d, partnerName, reduce, onDetails, onClose, onTalk)
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) { content() }

@Composable
private fun Intro(d: ReviewWeek, myName: String, partnerName: String, reduce: Boolean, fg: Color) = Centered {
    val spin = reveal(reduce, 0, 1200)
    val range = runCatching {
        val a = LocalDate.parse(d.weekStart); val b = LocalDate.parse(d.weekEnd)
        "${a.dayOfMonth}.–${b.dayOfMonth}. ${b.month.getDisplayName(TextStyle.FULL, AppLocale.locale())}".uppercase()
    }.getOrDefault("")
    Text(range, color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(20.dp))
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin * 40f }) {
            drawCircle(fg.copy(alpha = 0.7f), size.minDimension / 2f - 4f, style = androidx.compose.ui.graphics.drawscope.Stroke(
                3f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3f, 14f)), cap = androidx.compose.ui.graphics.StrokeCap.Round
            ))
        }
        Box(Modifier.size(184.dp).clip(CircleShape).background(fg.copy(alpha = 0.16f)))
        Big("${(d.weekIndex * spin).roundToInt()}", 110, fg)
    }
    Spacer(Modifier.height(18.dp))
    Text(t(R.string.recap_intro_title), color = fg, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(14.dp))
    Text("$myName & $partnerName", color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Plant(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 1100)
    Text(t(R.string.recap_plant_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${(d.daysComplete * count).roundToInt()}", 190, fg)
        Text(t(R.string.recap_plant_unit), color = fg, fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 30.dp))
    }
    Text(t(R.string.recap_plant_tail), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(34.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        d.days.forEachIndexed { i, day ->
            val grow = reveal(reduce, 500 + i * 160, 450)
            val s = (30 + i * 3).dp
            Box(
                Modifier.size(s).graphicsLayer { scaleX = grow; scaleY = grow }.clip(CircleShape).background(Color.White.copy(alpha = if (day.complete) 0.92f else 0.22f)),
                contentAlignment = Alignment.Center
            ) { if (day.complete) Icon(Icons.Filled.Spa, contentDescription = null, tint = Color(0xFF2F7A57), modifier = Modifier.size(s - 14.dp)) }
        }
    }
    Spacer(Modifier.height(30.dp))
    if (d.streak > 0) Pill(tPlural(R.plurals.streak_in_a_row, d.streak), fg) { Icon(Icons.Filled.Favorite, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp)) }
    Spacer(Modifier.height(14.dp))
    Text(
        if (d.days.any { it.wilt > 0 } && d.daysComplete < 4) t(R.string.recap_plant_wilt) else t(R.string.recap_plant_grew),
        color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 300.dp)
    )
}

@Composable
private fun Moods(d: ReviewWeek, myName: String, partnerName: String, reduce: Boolean, fg: Color) = Centered {
    Text(t(R.string.recap_moods_title), color = fg, fontSize = 44.sp, lineHeight = 45.sp, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(34.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        d.days.forEachIndexed { i, day ->
            val fill = reveal(reduce, 300 + i * 220, 450)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(day.moodMine, day.moodPartner).forEach { mood ->
                    val c = moodColorOf(mood)
                    Box(Modifier.size(38.dp).graphicsLayer { scaleX = fill; scaleY = fill }.clip(CircleShape).background(c ?: Color.White.copy(alpha = 0.18f)))
                }
                Text(java.time.DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, AppLocale.locale()).take(2), color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("● " + t(R.string.recap_moods_top, myName), color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
        Text("● " + t(R.string.recap_moods_bottom, partnerName), color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
    }
    RecapPlan.topFamily(d)?.let { fam ->
        Spacer(Modifier.height(26.dp))
        val label = when (fam) {
            MoodFamily.AFFECTION -> R.string.review_fam_affection
            MoodFamily.JOY -> R.string.review_fam_joy
            MoodFamily.WONDER -> R.string.review_fam_wonder
            MoodFamily.CALM -> R.string.review_fam_calm
            MoodFamily.QUIET -> R.string.review_fam_quiet
            MoodFamily.TENSION -> R.string.review_fam_tension
        }
        Pill(t(R.string.recap_moods_top_family, t(label)), fg) { Icon(Icons.Filled.Favorite, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun Daily(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 1000)
    val card = reveal(reduce, 1100, 700)
    val h = d.daily.highlight ?: return@Centered
    Text(t(R.string.recap_daily_lead), color = fg.copy(alpha = 0.95f), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Big("${(d.daily.answered * count).roundToInt()}", 170, fg)
        Text(t(R.string.recap_daily_of, maxOf(d.daily.total, d.daily.answered)), color = fg.copy(alpha = 0.95f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 26.dp))
    }
    Spacer(Modifier.height(24.dp))
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = card; translationY = (1f - card) * 90f }.clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.95f)).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val weekday = runCatching { LocalDate.parse(h.day).dayOfWeek.getDisplayName(TextStyle.FULL, AppLocale.locale()) }.getOrDefault("")
        Text(t(R.string.review_daily_highlight, weekday).uppercase(), color = Color(0xFF4B2F94).copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
        Text(h.question, color = Color(0xFF4B2F94), fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text(
            h.myAnswer, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.End).widthIn(max = 270.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(Color(0xFF7A52D6)).padding(horizontal = 14.dp, vertical = 10.dp)
        )
        Text(
            h.partnerAnswer, color = Color(0xFF251B3A), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 270.dp).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).background(Color(0xFFF1EAFB)).padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun PhotoSlide(viewModel: AppViewModel, token: String, d: ReviewWeek, reduce: Boolean, fg: Color) {
    val context = LocalContext.current
    val featured = d.photos.featured ?: return
    var bitmap by remember(featured.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(featured.id) {
        bitmap = PhotoLoader.load(context, viewModel.apiClient, token, featured.id, thumb = false, maxSide = 1600)
    }
    val zoom = remember { Animatable(1f) }
    LaunchedEffect(Unit) { if (!reduce) zoom.animateTo(1.12f, tween(SLIDE_MS, easing = LinearEasing)) }
    val text = reveal(reduce, 400, 700)
    Box(Modifier.fillMaxSize()) {
        // Das Foto füllt den ganzen Bildschirm, auch hinter der Kopfzeile
        Box(Modifier.fillMaxSize()) {
            bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = zoom.value }) }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.78f)))))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = 24.dp, bottom = 56.dp).graphicsLayer { alpha = text; translationY = (1f - text) * 40f }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t(R.string.review_photo_title).uppercase(), color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Text(featured.caption?.takeIf { it.isNotBlank() } ?: t(R.string.review_photo_title), color = fg, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                val weekday = runCatching { LocalDate.parse(featured.takenAt.take(10)).dayOfWeek.getDisplayName(TextStyle.FULL, AppLocale.locale()) }.getOrNull()
                weekday?.let { Pill(it, fg) }
                Pill(tPlural(R.plurals.review_photo_count_short, d.photos.count), fg)
            }
        }
    }
}

@Composable
private fun Pet(d: ReviewWeek, partnerName: String, reduce: Boolean, fg: Color) = Centered {
    val pet = d.pet
    Text(t(R.string.recap_pet_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    // Ein Name füllt die Folie, mehrere brauchen eine kleinere Schrift
    val many = pet.names.size > 1
    Text(
        pet.title().orEmpty(), color = fg, fontSize = if (many) 44.sp else 76.sp, lineHeight = if (many) 48.sp else 78.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = if (many) (-1).sp else (-2).sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
    Text(t(R.string.recap_pet_tail), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(32.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(pet.fed to R.string.review_pet_fed, pet.played to R.string.review_pet_played, pet.patted to R.string.review_pet_patted).forEachIndexed { i, (n, label) ->
            val pop = reveal(reduce, 300 + i * 250, 450)
            Column(
                Modifier.weight(1f).graphicsLayer { scaleX = pop; scaleY = pop; alpha = pop }.clip(RoundedCornerShape(24.dp)).background(fg.copy(alpha = 0.14f)).padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("${(n * pop).roundToInt()}", color = fg, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
                Text(t(label), color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val story = when {
        pet.luredBy == "me" -> t(R.string.review_pet_lured_me)
        pet.luredBy == "partner" -> t(R.string.review_pet_lured_partner, partnerName)
        pet.away > 0 && pet.returned > 0 -> t(R.string.review_pet_returned)
        else -> null
    }
    story?.let {
        Spacer(Modifier.height(28.dp))
        Text(it, color = fg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 310.dp))
    }
}

@Composable
private fun Quiz(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 900)
    Text(t(R.string.recap_quiz_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${(d.quizzesFinished * count).roundToInt()}", 190, fg)
        Text(t(R.string.recap_quiz_unit), color = fg, fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 30.dp))
    }
    Spacer(Modifier.height(26.dp))
    Text(t(R.string.recap_quiz_text), color = fg.copy(alpha = 0.95f), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 300.dp))
}

@Composable
private fun Touch(d: ReviewWeek, myName: String, partnerName: String, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 1000)
    val total = RecapPlan.touchTotal(d)
    Text(t(R.string.recap_touch_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${(total * count).roundToInt()}", 160, fg)
        Text(t(R.string.recap_touch_unit), color = fg, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 22.dp))
    }
    Spacer(Modifier.height(28.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(d.touches.kiss to R.string.review_touch_kiss, d.touches.hug to R.string.review_touch_hug, d.touches.nudge to R.string.review_touch_nudge, d.touches.think to R.string.review_touch_think)
            .forEachIndexed { i, (n, label) ->
                val pop = reveal(reduce, 500 + i * 200, 450)
                Column(
                    Modifier.weight(1f).graphicsLayer { scaleX = pop; scaleY = pop; alpha = pop }.clip(RoundedCornerShape(22.dp)).background(fg.copy(alpha = 0.14f)).padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("${(n * pop).roundToInt()}", color = fg, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text(t(label), color = fg.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
    }
    ReviewTexts.touchStory(d, myName, partnerName)?.let {
        Spacer(Modifier.height(26.dp))
        Text(it, color = fg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 310.dp))
    }
}

@Composable
private fun Lists(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 900)
    Text(t(R.string.recap_lists_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${(d.lists.done * count).roundToInt()}", 190, fg)
        Text(t(R.string.recap_lists_unit), color = fg, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 30.dp))
    }
    ReviewTexts.listKinds(d).takeIf { it.isNotBlank() }?.let {
        Spacer(Modifier.height(20.dp))
        Text(it, color = fg.copy(alpha = 0.95f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
    // Höchstens drei Punkte: zuerst die mit Foto, dann die, die am längsten auf der Liste standen
    d.lists.highlights.forEachIndexed { i, h ->
        val show = reveal(reduce, 700 + i * 250, 500)
        Column(Modifier.padding(top = if (i == 0) 24.dp else 12.dp).graphicsLayer { alpha = show; translationY = (1f - show) * 30f }) {
            Text(h.text, color = fg, fontSize = 22.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            ReviewTexts.highlightNote(h)?.let { Text(it, color = fg.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall) }
        }
    }
    Spacer(Modifier.height(24.dp))
    Text(t(R.string.recap_lists_tail), color = fg.copy(alpha = 0.95f), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 300.dp))
}

@Composable
private fun PointsSlide(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 1000)
    val p = d.points
    // Die große Zahl ist, was ihr zusammen ins Sparschwein gebracht habt
    val big = p.earned
    Text(t(R.string.recap_points_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    if (big > 0) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${(big * count).roundToInt()}", 190, fg)
        Text(tPlural(R.plurals.review_points_unit, big), color = fg, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 30.dp))
    }
    ReviewTexts.pointsStory(d)?.let {
        Spacer(Modifier.height(26.dp))
        Text(it, color = fg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 310.dp))
    }
}

@Composable
private fun GamesSlide(d: ReviewWeek, partnerName: String, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 1000)
    val g = d.games
    Text(t(R.string.recap_games_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${(g.played * count).roundToInt()}", 190, fg)
        Text(tPlural(R.plurals.review_games_unit, g.played), color = fg, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 30.dp))
    }
    // Die Logos der gespielten Spiele, höchstens vier
    val shown = g.kinds.mapNotNull { GameKind.fromWire(it.kind) }.take(4)
    if (shown.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { shown.forEach { GameLogo(it, 56.dp) } }
    }
    ReviewTexts.gamesStory(d, partnerName)?.let {
        Spacer(Modifier.height(22.dp))
        Text(it, color = fg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 310.dp))
    }
}

@Composable
private fun CountdownSlide(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val count = reveal(reduce, 200, 1000)
    val next = d.countdowns.next
    Text(t(R.string.recap_countdown_lead), color = fg.copy(alpha = 0.92f), style = MaterialTheme.typography.titleMedium)
    if (next != null) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Big("${(next.daysLeft * count).roundToInt()}", 190, fg)
            Column(Modifier.padding(bottom = 30.dp)) {
                Text(tPlural(R.plurals.countdown_unit_days, next.daysLeft), color = fg, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
                Text(t(R.string.recap_countdown_until, ReviewTexts.countdownTitle(next)), color = fg, fontSize = 26.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
    d.countdowns.reached.take(2).forEachIndexed { i, c ->
        val show = reveal(reduce, 800 + i * 300, 600)
        Row(
            Modifier.padding(top = 24.dp).fillMaxWidth().graphicsLayer { alpha = show; translationY = (1f - show) * 40f }.clip(RoundedCornerShape(24.dp)).background(fg.copy(alpha = 0.16f)).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFF4B2F94), modifier = Modifier.size(22.dp))
            }
            Text(ReviewTexts.reachedLine(c), color = fg, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Starter(d: ReviewWeek, reduce: Boolean, fg: Color) = Centered {
    val words = d.starter.split(' ')
    val shown = reveal(reduce, 300, 400 + words.size * 180)
    val visible = (words.size * shown).roundToInt().coerceIn(0, words.size)
    Text(t(R.string.review_starter_label).uppercase(), color = Color(0xFF8A5A14), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(14.dp))
    // Wort für Wort einblenden: der volle Text steht von Anfang an im Layout (kein Springen), nur die Deckkraft wechselt
    Text(
        buildAnnotatedString {
            words.forEachIndexed { i, w ->
                withStyle(SpanStyle(color = fg.copy(alpha = if (i < visible) 1f else 0.08f))) { append(w) }
                if (i < words.lastIndex) append(' ')
            }
        },
        fontSize = 40.sp, lineHeight = 43.sp, fontWeight = FontWeight.ExtraBold
    )
    Spacer(Modifier.height(22.dp))
    Text(t(R.string.review_starter_hint), color = Color(0xFF6B4310), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 300.dp))
}

@Composable
private fun Outro(d: ReviewWeek, partnerName: String, reduce: Boolean, onDetails: () -> Unit, onClose: () -> Unit, onTalk: (String) -> Unit) = Centered {
    val card = reveal(reduce, 200, 700)
    // Ist das Wochengespräch offen (oder sind beide Briefe offen), lädt die letzte Folie dazu ein; die Zahlen stehen dann in einem Satz
    val talk = d.talk?.takeIf { de.nicgeon.couplesapp.talk.TalkLogic.showEntry(it) }
    if (talk != null) {
        TalkOutro(d, talk, partnerName, card, onDetails, onTalk)
        return@Centered
    }
    Text(t(R.string.recap_outro_title), color = Color.White, fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(22.dp))
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = card; translationY = (1f - card) * 60f }.clip(RoundedCornerShape(30.dp)).background(Color.White).padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        val rows = buildList {
            add(Triple(Icons.Filled.Spa, "${d.daysComplete} / 7", t(R.string.recap_row_days)))
            if (d.streak > 0) add(Triple(Icons.Filled.Favorite, "${d.streak}", t(R.string.recap_row_streak)))
            if (d.daily.answered > 0) add(Triple(Icons.Outlined.ChatBubbleOutline, "${d.daily.answered}", t(R.string.recap_row_questions)))
            if (RecapPlan.touchTotal(d) > 0) add(Triple(Icons.Filled.Favorite, "${RecapPlan.touchTotal(d)}", t(R.string.recap_row_touches)))
            if (d.lists.done > 0) add(Triple(Icons.Outlined.Checklist, "${d.lists.done}", t(R.string.recap_row_lists)))
            if (RecapPlan.hasPoints(d)) add(Triple(Icons.Filled.Favorite, "${d.points.earned}", t(R.string.recap_row_points)))
            if (RecapPlan.hasGames(d)) add(Triple(Icons.Outlined.SportsEsports, "${d.games.played}", t(R.string.recap_row_games)))
            if (d.photos.count > 0) add(Triple(Icons.Outlined.Image, "${d.photos.count}", t(R.string.recap_row_photos)))
            val care = RecapPlan.petTotal(d)
            if (d.pet.name != null && care > 0) add(Triple(Icons.Outlined.Pets, "$care×", t(R.string.recap_row_pet, d.pet.title().orEmpty())))
        }
        rows.forEachIndexed { i, (icon, n, label) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE9E0FA)), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = Color(0xFF4B2F94), modifier = Modifier.size(18.dp))
                }
                Text(label, color = Color(0xFF62577D), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(n, color = Color(0xFF251B3A), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (i < rows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF4B2F94).copy(alpha = 0.12f)))
        }
    }
    Spacer(Modifier.height(26.dp))
    androidx.compose.material3.Button(
        onClick = onDetails, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF4B2F94))
    ) { Text(t(R.string.recap_details), fontWeight = FontWeight.Bold) }
    Spacer(Modifier.height(10.dp))
    androidx.compose.material3.OutlinedButton(
        onClick = onClose, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp),
        border = androidx.compose.foundation.BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
    ) { Text(t(R.string.recap_done), fontWeight = FontWeight.Bold) }
}

/** Die Zahlen der Woche in einem Satz: „6 gemeinsame Tage, 4 Fragen, 32 kleine Zeichen.“ */
internal fun recapSummary(d: ReviewWeek): String = buildList {
    add(tPlural(R.plurals.recap_sum_days, d.daysComplete))
    if (d.daily.answered > 0) add(tPlural(R.plurals.recap_sum_questions, d.daily.answered))
    if (RecapPlan.touchTotal(d) > 0) add(tPlural(R.plurals.recap_sum_touches, RecapPlan.touchTotal(d)))
}.joinToString(", ") + "."

/** Die letzte Folie mit dem Wochengespräch: Woche, Titel, die Zahlen als Satz, die Einladung zum Gespräch und „Alle Details ansehen“. */
@Composable
private fun TalkOutro(d: ReviewWeek, talk: de.nicgeon.couplesapp.talk.WeekTalk, partnerName: String, card: Float, onDetails: () -> Unit, onTalk: (String) -> Unit) {
    Text(de.nicgeon.couplesapp.talk.TalkLogic.weekLine(d.weekStart), color = Color.White.copy(alpha = 0.92f), fontSize = 17.sp)
    Text(t(R.string.recap_outro_title), color = Color.White, fontSize = 42.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
    Text(recapSummary(d), color = Color.White.copy(alpha = 0.95f), fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 14.dp))
    Spacer(Modifier.height(30.dp))
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = card; translationY = (1f - card) * 60f }.clip(RoundedCornerShape(26.dp))
            .background(Color.White.copy(alpha = 0.16f)).border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(26.dp)).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Verified, contentDescription = null, tint = Color(0xFFB8325F), modifier = Modifier.size(22.dp))
            }
            Column {
                Text(t(R.string.talk_card_title), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(de.nicgeon.couplesapp.talk.TalkLogic.entrySub(talk, partnerName), color = Color.White.copy(alpha = 0.9f), fontSize = 13.5.sp)
            }
        }
        if (de.nicgeon.couplesapp.talk.TalkLogic.stage(talk) == de.nicgeon.couplesapp.talk.TalkStage.WRITE) {
            Text(t(R.string.talk_card_text), color = Color.White.copy(alpha = 0.95f), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 12.dp))
        }
        androidx.compose.material3.Button(
            onClick = { onTalk(talk.week) }, shape = CircleShape, modifier = Modifier.padding(top = 14.dp).fillMaxWidth().height(52.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF5B3FC4))
        ) { Text(t(de.nicgeon.couplesapp.talk.TalkLogic.entryButton(talk)), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
    }
    Spacer(Modifier.height(14.dp))
    androidx.compose.material3.OutlinedButton(
        onClick = onDetails, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(50.dp),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White.copy(alpha = 0.6f)),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
    ) { Text(t(R.string.recap_details), fontWeight = FontWeight.Bold) }
}
