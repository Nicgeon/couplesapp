@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package de.nicgeon.couplesapp.review

import de.nicgeon.couplesapp.pairing.shownName
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.ReviewDay
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import de.nicgeon.couplesapp.memories.PhotoLoader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private val Caveat = FontFamily(Font(R.font.caveat_medium, FontWeight.Medium), Font(R.font.caveat_bold, FontWeight.Bold))

/** Farben des Briefs (Entwurf „Wochenrückblick als Brief“), hell und dunkel. */
internal class Ink(
    val wall: Color, val paper1: Color, val paper2: Color, val ink: Color, val soft: Color, val line: Color, val ink1: Color, val ink2: Color,
    val rose: Color, val sage: Color, val honey: Color, val honeySoft: Color, val highlight: Color, val env: Color, val envIn: Color, val stamp: Color, val seal: Color, val shadow: Color
)

internal val LightInk = Ink(
    wall = Color(0xFFEADFF7), paper1 = Color(0xFFFFFBF2), paper2 = Color(0xFFFFF6E4), ink = Color(0xFF3A2A1A), soft = Color(0xFF7A6650), line = Color(0xFFE8DCC2),
    ink1 = Color(0xFF4B2F94), ink2 = Color(0xFF1F6B7A), rose = Color(0xFFB8325F), sage = Color(0xFF4F8A66), honey = Color(0xFFE9A23B), honeySoft = Color(0xFFFFF1C9),
    highlight = Color(0xFFFFE08A), env = Color(0xFFE9DFC9), envIn = Color(0xFFD9CCB0), stamp = Color(0xFF7A52D6), seal = Color(0xFFB8325F), shadow = Color(0x383C1E5A)
)
internal val DarkInk = Ink(
    wall = Color(0xFF1A1230), paper1 = Color(0xFF2E2650), paper2 = Color(0xFF2A2248), ink = Color(0xFFF1ECFF), soft = Color(0xFFB9AEDB), line = Color(0xFF443A7A),
    ink1 = Color(0xFFC9B6FF), ink2 = Color(0xFF8FD6E4), rose = Color(0xFFF28BA8), sage = Color(0xFF8CC4A0), honey = Color(0xFFF2B75B), honeySoft = Color(0xFF4A3A2A),
    highlight = Color(0xFF6B5520), env = Color(0xFF3A3160), envIn = Color(0xFF2A2248), stamp = Color(0xFFB79CFF), seal = Color(0xFFF28BA8), shadow = Color(0x80000000)
)

private fun weekdayShort(i: Int): String = java.time.DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, AppLocale.locale()).take(2)
private fun weekdayLong(iso: String): String = runCatching { LocalDate.parse(iso).dayOfWeek.getDisplayName(TextStyle.FULL, AppLocale.locale()) }.getOrDefault(iso)
private fun rangeLabel(w: ReviewWeek): String = runCatching {
    val f = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppLocale.locale())
    "${f.format(LocalDate.parse(w.weekStart))} – ${f.format(LocalDate.parse(w.weekEnd))}"
}.getOrDefault("${w.weekStart} – ${w.weekEnd}")

/**
 * Wochenrückblick als Brief des Vogels: Umschlag mit Siegel, Briefmarke und Poststempel, Handschrift, Pflanze, Stimmungen, Antworten, Polaroid,
 * Haustier und ein P.S. Man blättert durch alte Briefe; „Teilen“ erzeugt eine Karte oder ein PDF.
 */
@Composable
fun ReviewScreen(viewModel: AppViewModel, token: String, initialWeek: String?, onBack: () -> Unit, onStory: (String) -> Unit = {}, onTalk: (String) -> Unit = {}) {
    val api = viewModel.apiClient
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
    val partnerName = partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myName = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: t(R.string.common_du)
    val c = if (CouplesTheme.extras.isDark) DarkInk else LightInk

    var week by remember { mutableStateOf(initialWeek) }
    var data by remember { mutableStateOf<ReviewWeek?>(null) }
    var error by remember { mutableStateOf("") }
    var share by remember { mutableStateOf<Boolean?>(null) } // null = Blatt zu, false = Bild vorgewählt, true = PDF vorgewählt
    LaunchedEffect(week, token) {
        api.reviewWeek(token, week).onSuccess {
            data = it; error = ""
            if (viewModel.ui.reviewSeenWeek != it.weekStart) viewModel.updateUi { ui -> ui.copy(reviewSeenWeek = it.weekStart) }
        }.onFailure { error = it.userMessage() }
    }

    Column(Modifier.fillMaxSize().background(c.wall).verticalScroll(rememberScrollState())) {
        val d = data
        TopBar(d, c, onBack, onPrev = { d?.let { week = LocalDate.parse(it.weekStart).minusWeeks(1).toString() } }, onNext = { d?.let { week = LocalDate.parse(it.weekStart).plusWeeks(1).toString() } })
        if (d == null) {
            Text(error.ifEmpty { t(R.string.voucher_lade) }, color = c.soft, modifier = Modifier.padding(24.dp))
            return@Column
        }
        Box(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
            Envelope(c)
            Paper(d, c, myName, partnerName, viewModel, token)
        }
        Column(Modifier.padding(horizontal = 18.dp).padding(top = 22.dp, bottom = 44.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Das Wochengespräch dieser Woche: solange man schreiben kann und wenn beide Briefe offen sind
            d.talk?.takeIf { de.nicgeon.couplesapp.talk.TalkLogic.showEntry(it) }?.let { talk ->
                de.nicgeon.couplesapp.talk.TalkEntryCard(talk, partnerName) { onTalk(d.weekStart) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { share = false }, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(t(R.string.letter_share), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { share = true }, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) { Text(t(R.string.letter_pdf), fontWeight = FontWeight.Bold) }
            }
            OutlinedButton(onClick = { onStory(d.weekStart) }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(t(R.string.review_story_open), fontWeight = FontWeight.Bold)
            }
        }
        share?.let { pdf -> ShareSheet(viewModel, token, d, myName, partnerName, startWithPdf = pdf, onDismiss = { share = null }) }
    }
}

@Composable
private fun TopBar(d: ReviewWeek?, c: Ink, onBack: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck), tint = c.ink) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(d?.let { t(R.string.letter_title, it.weekIndex) } ?: t(R.string.review_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = c.ink)
            if (d != null) Text(rangeLabel(d), style = MaterialTheme.typography.bodySmall, color = c.soft)
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (d?.hasPrev == true) IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = t(R.string.review_prev), tint = c.ink) }
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (d?.hasNext == true) IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = t(R.string.review_next), tint = c.ink) }
        }
    }
}

/** Offener Umschlag hinter dem Papier. */
@Composable
private fun Envelope(c: Ink) {
    Canvas(Modifier.fillMaxWidth().height(86.dp)) {
        val w = size.width
        drawPath(Path().apply { moveTo(0f, size.height); lineTo(0f, 26.dp.toPx()); quadraticBezierTo(0f, 18.dp.toPx(), 8.dp.toPx(), 18.dp.toPx()); lineTo(w - 8.dp.toPx(), 18.dp.toPx()); quadraticBezierTo(w, 18.dp.toPx(), w, 26.dp.toPx()); lineTo(w, size.height); close() }, c.envIn)
        drawPath(Path().apply { moveTo(0f, 26.dp.toPx()); quadraticBezierTo(0f, 18.dp.toPx(), 8.dp.toPx(), 18.dp.toPx()); lineTo(w / 2f, 0f); lineTo(w - 8.dp.toPx(), 18.dp.toPx()); quadraticBezierTo(w, 18.dp.toPx(), w, 26.dp.toPx()); lineTo(w / 2f, 66.dp.toPx()); close() }, c.env.copy(alpha = 0.9f))
        drawPath(Path().apply { moveTo(0f, 26.dp.toPx()); lineTo(w / 2f, 66.dp.toPx()); lineTo(w, 26.dp.toPx()) }, c.soft.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun Paper(d: ReviewWeek, c: Ink, myName: String, partnerName: String, viewModel: AppViewModel, token: String) {
    Box(Modifier.padding(top = 40.dp).fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(6.dp), ambientColor = c.shadow, spotColor = c.shadow)
                .background(Brush.verticalGradient(listOf(c.paper1, c.paper2)), RoundedCornerShape(6.dp))
                .drawBehind {
                    // Faltspuren
                    for (f in listOf(0.2f, 0.5f, 0.8f)) {
                        val y = size.height * f
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.05f), Color.White.copy(alpha = 0.25f), Color.Transparent), startY = y - 7.dp.toPx(), endY = y + 7.dp.toPx()), Offset(0f, y - 7.dp.toPx()), Size(size.width, 14.dp.toPx()))
                    }
                }
                .padding(horizontal = 22.dp).padding(top = 52.dp, bottom = 28.dp)
        ) {
            LetterBody(d, c, myName, partnerName, viewModel, token)
        }
        // Siegel, Briefmarke, Poststempel
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-22).dp).size(44.dp).shadow(4.dp, CircleShape).background(Brush.radialGradient(listOf(c.seal, Color(0xFF7A1F3F)), center = Offset(30f, 28f), radius = 70f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }
        Stamp(d.weekIndex, c, Modifier.align(Alignment.TopEnd).offset(x = (-20).dp, y = (-28).dp).rotate(4f))
        Postmark(c, d.weekEnd, Modifier.align(Alignment.TopEnd).offset(x = (-86).dp, y = (-14).dp).rotate(-12f))
    }
}

@Composable
private fun Stamp(week: Int, c: Ink, modifier: Modifier) {
    Canvas(modifier.size(64.dp, 76.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        drawRect(c.stamp)
        drawRect(Color.White.copy(alpha = 0.16f), Offset(7.dp.toPx(), 10.dp.toPx()), Size(size.width - 14.dp.toPx(), size.height - 20.dp.toPx()))
        // Zackenrand: Kreise ausstanzen
        val r = 3.dp.toPx(); val step = 10.dp.toPx()
        var x = 0f
        while (x <= size.width) { drawCircle(Color.Black, r, Offset(x, 0f), blendMode = BlendMode.Clear); drawCircle(Color.Black, r, Offset(x, size.height), blendMode = BlendMode.Clear); x += step }
        var yy = 0f
        while (yy <= size.height) { drawCircle(Color.Black, r, Offset(0f, yy), blendMode = BlendMode.Clear); drawCircle(Color.Black, r, Offset(size.width, yy), blendMode = BlendMode.Clear); yy += step }
        drawIntoCanvas { cv ->
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textAlign = android.graphics.Paint.Align.CENTER }
            p.textSize = 24.dp.toPx(); p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            cv.nativeCanvas.drawText("$week", size.width / 2f, 38.dp.toPx(), p)
            p.textSize = 8.5.dp.toPx(); p.alpha = 230
            cv.nativeCanvas.drawText(t(R.string.letter_stamp_week), size.width / 2f, 52.dp.toPx(), p)
        }
    }
}

@Composable
private fun Postmark(c: Ink, weekEnd: String, modifier: Modifier) {
    val date = runCatching { LocalDate.parse(weekEnd).let { "${it.dayOfMonth}. ${it.month.getDisplayName(TextStyle.SHORT, AppLocale.locale())}".uppercase() } }.getOrDefault("")
    Canvas(modifier.size(84.dp)) {
        val col = c.soft.copy(alpha = 0.5f)
        drawCircle(col, 36.dp.toPx(), style = Stroke(2.dp.toPx()))
        drawCircle(col, 28.dp.toPx(), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))))
        drawIntoCanvas { cv ->
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = col.toArgb(); textAlign = android.graphics.Paint.Align.CENTER; textSize = 9.dp.toPx(); typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) }
            cv.nativeCanvas.drawText(t(R.string.letter_postmark), size.width / 2f, 40.dp.toPx(), p)
            cv.nativeCanvas.drawText(date, size.width / 2f, 53.dp.toPx(), p)
        }
    }
}

@Composable
internal fun Hand(text: String, color: Color, size: Int, bold: Boolean = false, modifier: Modifier = Modifier, rotate: Float = 0f) =
    Text(text, color = color, fontFamily = Caveat, fontSize = size.sp, lineHeight = (size * 1.08f).sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, modifier = modifier.rotate(rotate))

@Composable
internal fun Prose(text: AnnotatedString, c: Ink, modifier: Modifier = Modifier) =
    Text(text, color = c.ink, fontSize = 16.sp, lineHeight = 24.sp, modifier = modifier.padding(top = 10.dp))

@Composable
private fun LetterBody(d: ReviewWeek, c: Ink, myName: String, partnerName: String, viewModel: AppViewModel, token: String) {
    val (title, sub) = when {
        d.daysComplete >= 7 -> R.string.review_hero_full_title to R.string.review_hero_full_sub
        d.daysComplete >= 4 -> R.string.review_hero_good_title to R.string.review_hero_good_sub
        d.daysComplete >= 1 -> R.string.review_hero_quiet_title to R.string.review_hero_quiet_sub
        else -> R.string.review_hero_still_title to R.string.review_hero_still_sub
    }
    Hand(t(R.string.letter_greeting, myName, partnerName), c.ink1, 34, bold = true, modifier = Modifier.padding(top = 10.dp))
    Prose(buildAnnotatedString {
        append(t(R.string.letter_intro, d.weekIndex)); append(' ')
        withStyle(SpanStyle(background = c.highlight, fontWeight = FontWeight.Bold)) { append(t(title)) }
        append(' '); append(t(R.string.letter_intro_was)); append(' '); append(t(sub))
    }, c)

    // Pflanze
    Label(t(R.string.review_plant_title), c)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        d.days.forEachIndexed { i, day ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(34.dp).rotate(if (i % 2 == 1) -4f else 3f).drawBehind {
                        if (day.complete) drawCircle(c.sage, size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                        else drawCircle(c.line, size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
                    },
                    contentAlignment = Alignment.Center
                ) { if (day.complete) Icon(Icons.Filled.Spa, contentDescription = t(R.string.review_plant_title), tint = c.sage, modifier = Modifier.size(18.dp)) }
                Hand(weekdayShort(i), c.soft, 17)
            }
        }
    }
    Prose(AnnotatedString(buildString {
        append(when { d.daysComplete >= 7 -> t(R.string.review_plant_full); d.days.any { it.wilt > 0 } && d.daysComplete < 4 -> t(R.string.review_plant_wilt); else -> t(R.string.review_plant_some, d.daysComplete) })
        if (d.streak > 0) { append(' '); append(t(R.string.letter_plant_streak, d.streak)) }
    }), c)

    // Stimmungen
    if (d.days.any { it.moodMine != null || it.moodPartner != null }) {
        Label(t(R.string.review_mood_title), c)
        val dark = CouplesTheme.extras.isDark
        listOf(myName to { x: ReviewDay -> x.moodMine }, partnerName to { x: ReviewDay -> x.moodPartner }).forEach { (name, pick) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Hand(name, c.soft, 20, modifier = Modifier.width(52.dp))
                d.days.forEach { day ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val col = moodColorOf(pick(day))
                        Box(Modifier.size(24.dp).clip(CircleShape).let { if (col != null) it.background(col) else it.drawBehind { drawCircle(c.line, size.minDimension / 2f - 1.dp.toPx(), style = Stroke(1.5.dp.toPx())) } })
                    }
                }
            }
        }
        d.days.firstOrNull { x -> moodFamilyOf(x.moodMine) != null && moodFamilyOf(x.moodMine) == moodFamilyOf(x.moodPartner) }?.let {
            Prose(AnnotatedString(t(R.string.review_mood_same, weekdayLong(it.day)) + " " + t(R.string.letter_mood_same_note)), c)
        }
    }

    // Antworten
    val h = d.daily.highlight
    Label(t(R.string.letter_answers), c)
    if (h == null) {
        Dashed(c.line) { Text(t(R.string.review_daily_empty), color = c.soft, fontSize = 15.sp, lineHeight = 21.sp) }
    } else {
        Prose(AnnotatedString(t(R.string.review_daily_count, d.daily.answered, maxOf(d.daily.total, d.daily.answered))), c)
        Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.honeySoft).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(t(R.string.letter_question_of, weekdayLong(h.day)).uppercase(), color = c.soft, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
            Text(h.question, color = c.ink, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 3.dp))
        }
        Hand("$myName: „${h.myAnswer}“", c.ink1, 23, modifier = Modifier.padding(top = 10.dp))
        Hand("$partnerName: „${h.partnerAnswer}“", c.ink2, 23, modifier = Modifier.padding(top = 6.dp))
    }

    // Foto
    val featured = d.photos.featured
    Label(t(R.string.letter_photo), c)
    if (featured == null) {
        Dashed(c.line) { Text(t(R.string.review_photo_empty), color = c.soft, fontSize = 15.sp, lineHeight = 21.sp) }
    } else {
        val context = LocalContext.current
        var bitmap by remember(featured.id) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(featured.id) { bitmap = PhotoLoader.load(context, viewModel.apiClient, token, featured.id, thumb = false, maxSide = 1200) }
        Box(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.rotate(-2.2f).fillMaxWidth(0.88f).shadow(8.dp, RoundedCornerShape(3.dp), ambientColor = c.shadow, spotColor = c.shadow).background(Color.White).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(268f / 176f).background(Color(0xFFEDE6F7))) {
                    bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
                Hand(listOfNotNull(featured.caption?.takeIf { it.isNotBlank() }, weekdayLong(featured.takenAt.take(10))).joinToString(" · "), Color(0xFF3A2A1A), 24, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), rotate = 0f)
            }
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-10).dp).size(84.dp, 24.dp).rotate(3f).background(Color(0xFFF29BB5).copy(alpha = 0.85f), RoundedCornerShape(2.dp)))
        }
        Prose(AnnotatedString(tPlural(R.plurals.review_photo_count, d.photos.count)), c)
    }

    // Haustier
    val pet = d.pet
    if (pet.name != null) {
        Label(pet.title().orEmpty(), c)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(pet.fed to R.string.review_pet_fed, pet.played to R.string.review_pet_played, pet.patted to R.string.review_pet_patted).forEach { (n, label) ->
                Column(Modifier.weight(1f).drawBehind { drawRoundRect(c.line, cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Hand("$n", c.honey, 38)
                    Text(t(label), color = c.soft, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val story = when {
            pet.luredBy == "me" -> t(R.string.review_pet_lured_me)
            pet.luredBy == "partner" -> t(R.string.review_pet_lured_partner, partnerName)
            pet.away > 0 && pet.returned > 0 -> t(R.string.review_pet_returned)
            pet.fed + pet.played + pet.patted >= 6 -> if (pet.names.size > 1) t(R.string.review_pets_spoiled, pet.title().orEmpty()) else t(R.string.review_pet_spoiled, pet.name)
            pet.fed + pet.played + pet.patted <= 3 -> if (pet.names.size > 1) t(R.string.review_pets_missed, pet.title().orEmpty()) else t(R.string.review_pet_missed, pet.name)
            else -> null
        }
        story?.let { Prose(AnnotatedString(it), c) }
    }
    LetterTouch(d, c, myName, partnerName)
    LetterPoints(d, c, partnerName)
    LetterGames(d, c, partnerName)
    if (d.quizzesFinished > 0) {
        Label(t(R.string.common_quiz), c)
        Prose(AnnotatedString(tPlural(R.plurals.review_quiz_count, d.quizzesFinished)), c)
    }

    LetterListsAndCountdown(d, c)
    LetterTalk(d, c, partnerName)
    LetterThanks(d, c)

    // P.S. und Gruß
    if (d.starter.isNotBlank()) {
        Column(Modifier.padding(top = 22.dp).fillMaxWidth().drawBehind { drawRoundRect(c.honey, cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f)))) }.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Hand(t(R.string.letter_ps), c.honey, 24, bold = true)
            Text(d.starter, color = c.ink, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(t(R.string.review_starter_hint), color = c.soft, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
            Hand(t(R.string.letter_sign1), c.ink1, 26, bold = true)
            Hand(t(R.string.letter_sign2), c.ink1, 30, bold = true)
        }
        BirdDoodle(c)
    }
}

/** Kleine Zeichen im Brief: Zahlen je Art und ein Satz; ohne Zeichen ein gestrichelter Hinweis. */
@Composable
internal fun LetterTouch(d: ReviewWeek, c: Ink, myName: String, partnerName: String) {
    // Kleine Zeichen
    Label(t(R.string.review_touch_title), c)
    val touchTotal = RecapPlan.touchTotal(d)
    if (touchTotal == 0) {
        Dashed(c.line) { Text(t(R.string.review_touch_empty), color = c.soft, fontSize = 15.sp, lineHeight = 21.sp) }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(d.touches.kiss to R.string.review_touch_kiss, d.touches.hug to R.string.review_touch_hug, d.touches.nudge to R.string.review_touch_nudge, d.touches.think to R.string.review_touch_think).forEach { (n, label) ->
                Column(Modifier.weight(1f).drawBehind { drawRoundRect(c.line, cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Hand("$n", c.rose, 34)
                    Text(t(label), color = c.soft, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
        ReviewTexts.touchStory(d, myName, partnerName)?.let { Prose(AnnotatedString(it), c) }
    }
}

/** Die Punkte der Woche: ein Satz, nur wenn es etwas gibt (nie ein Grund oder Angebotsname). */
@Composable
internal fun LetterPoints(d: ReviewWeek, c: Ink, partnerName: String) {
    val story = ReviewTexts.pointsStory(d) ?: return
    Label(t(R.string.review_points_title), c)
    Prose(AnnotatedString(story), c)
}

/** Die gespielten Partien der Woche: ein Satz mit Arten und Ausgang, nur wenn es welche gibt (nie ein Inhalt aus dem Spiel). */
@Composable
internal fun LetterGames(d: ReviewWeek, c: Ink, partnerName: String) {
    val story = ReviewTexts.gamesStory(d, partnerName) ?: return
    Label(t(R.string.review_games_title), c)
    Prose(AnnotatedString(story), c)
}

/** Erledigtes aus den Listen (höchstens drei Punkte) und die Countdowns der Woche; beides entfällt, wenn es nichts zu sagen gibt. */
@Composable
internal fun LetterListsAndCountdown(d: ReviewWeek, c: Ink) {
    // Gemeinsam erledigt: nur, wenn etwas abgehakt wurde; höchstens drei Punkte (zuerst mit Foto, dann am längsten gewartet)
    if (d.lists.done > 0) {
        Label(t(R.string.review_lists_title), c)
        Prose(AnnotatedString(tPlural(R.plurals.review_lists_done, d.lists.done) + ReviewTexts.listKinds(d).takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()), c)
        d.lists.highlights.forEach { h ->
            Hand("– ${h.text}", c.ink1, 23, modifier = Modifier.padding(top = 6.dp))
            ReviewTexts.highlightNote(h)?.let { Text(it, color = c.soft, fontSize = 13.sp, modifier = Modifier.padding(start = 14.dp)) }
        }
    }

    // Countdowns: in der Woche erreicht und, in der laufenden Woche, der nächste Termin
    if (RecapPlan.hasCountdown(d)) {
        Label(t(R.string.review_countdown_title), c)
        d.countdowns.reached.forEach { Prose(AnnotatedString(ReviewTexts.reachedLine(it)), c) }
        d.countdowns.next?.let { Prose(AnnotatedString(ReviewTexts.nextLine(it)), c) }
    }
}

/**
 * Das Wochengespräch im Brief, nur wenn beide versiegelt haben: wie viele Dinge ihr euch gesagt habt, was die andere Person an mir geschätzt hat,
 * die Wünsche und die Dates.
 */
@Composable
internal fun LetterTalk(d: ReviewWeek, c: Ink, partnerName: String) {
    val talk = d.talk ?: return
    if (!talk.mineSealed || !talk.partnerSealed) return
    val theirs = talk.partner ?: return
    val mine = talk.mine ?: de.nicgeon.couplesapp.talk.TalkAnswers()
    Label(t(R.string.talk_letter_title), c)
    Prose(AnnotatedString(tPlural(R.plurals.talk_letter_count, de.nicgeon.couplesapp.talk.TalkLogic.thanksCount(talk))), c)
    theirs.thanks.forEach { Hand("– $it", c.ink1, 23, modifier = Modifier.padding(top = 6.dp)) }
    if (mine.wish.isNotBlank()) Text(t(R.string.talk_letter_my_wish, mine.wish), color = c.soft, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp))
    if (theirs.wish.isNotBlank()) Text(t(R.string.talk_letter_partner_wish, partnerName, theirs.wish), color = c.soft, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
    val dates = de.nicgeon.couplesapp.talk.TalkLogic.dates(talk)
    if (dates.isNotEmpty()) Text(t(R.string.talk_letter_dates, dates.joinToString(" · ")), color = c.soft, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
}

/** Die Danke-Zettel der Woche im Brief (eigene und aufgefaltete), mit einem Satz zur Zahl für beide zusammen. */
@Composable
internal fun LetterThanks(d: ReviewWeek, c: Ink) {
    if (d.thanks.isEmpty()) return
    Label(t(R.string.letter_thanks_title), c)
    Prose(AnnotatedString(tPlural(R.plurals.thanks_letter_count, d.thanks.size)), c)
    d.thanks.forEach { Hand("– ${it.text}", c.ink1, 23, modifier = Modifier.padding(top = 6.dp)) }
}

@Composable
internal fun Label(text: String, c: Ink) = Hand(text, c.ink1, 24, bold = true, modifier = Modifier.padding(top = 18.dp), rotate = -1.5f)

@Composable
internal fun Dashed(color: Color, content: @Composable () -> Unit) {
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().drawBehind { drawRoundRect(color, cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))) }.padding(horizontal = 14.dp, vertical = 12.dp)) { content() }
}

/** Kleiner Vogel als Unterschrift-Zeichnung. */
@Composable
private fun BirdDoodle(c: Ink) {
    Canvas(Modifier.size(46.dp, 42.dp)) {
        val k = size.width / 56f
        fun p(block: Path.() -> Unit) = Path().apply(block)
        drawPath(p { moveTo(18 * k, 28 * k); quadraticBezierTo(18 * k, 12 * k, 32 * k, 12 * k); quadraticBezierTo(46 * k, 12 * k, 46 * k, 28 * k); quadraticBezierTo(46 * k, 42 * k, 32 * k, 42 * k); quadraticBezierTo(18 * k, 42 * k, 18 * k, 28 * k); close() }, c.stamp)
        drawPath(p { moveTo(44 * k, 30 * k); quadraticBezierTo(56 * k, 36 * k, 54 * k, 48 * k); quadraticBezierTo(47 * k, 44 * k, 40 * k, 38 * k); close() }, c.stamp.copy(alpha = 0.7f))
        drawPath(p { moveTo(20 * k, 31 * k); quadraticBezierTo(22 * k, 42 * k, 33 * k, 42 * k); quadraticBezierTo(42 * k, 41 * k, 44 * k, 32 * k); quadraticBezierTo(36 * k, 36 * k, 28 * k, 34 * k); quadraticBezierTo(22 * k, 33 * k, 20 * k, 31 * k); close() }, Color(0xFFFFF1DC))
        drawCircle(Color(0xFF251B3A), 2.9f * k, Offset(24 * k, 22 * k))
        drawPath(p { moveTo(16 * k, 24 * k); lineTo(9 * k, 27 * k); lineTo(16 * k, 29.5f * k); close() }, c.honey)
        drawLine(c.honey, Offset(27 * k, 40 * k), Offset(27 * k, 47 * k), 1.8f * k); drawLine(c.honey, Offset(33 * k, 40 * k), Offset(33 * k, 47 * k), 1.8f * k)
    }
}
