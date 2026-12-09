package de.nicgeon.couplesapp.goodnews

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.core.theme.softTones
import de.nicgeon.couplesapp.mood.knownMoodLabel
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.PointsPage

/** Sonne mit Strahlen hinter einer guten Nachricht (gezeichnet, ohne Bewegung). */
@Composable
private fun SunRays(size: Dp, modifier: Modifier = Modifier) {
    val honey = CouplesTheme.extras.honey
    val alpha = if (CouplesTheme.extras.isDark) 0.45f else 0.55f
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val r = this.size.minDimension / 2
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val from = Offset(c.x + (r * 0.63f) * Math.sin(a).toFloat(), c.y - (r * 0.63f) * Math.cos(a).toFloat())
            val to = Offset(c.x + (r * 0.9f) * Math.sin(a).toFloat(), c.y - (r * 0.9f) * Math.cos(a).toFloat())
            drawLine(honey.copy(alpha = alpha), from, to, strokeWidth = r * 0.085f, cap = StrokeCap.Round)
        }
        drawCircle(honey.copy(alpha = alpha), radius = r * 0.33f, center = c)
    }
}

/** Kreis mit Anfangsbuchstabe: Violett für mich, Honig für die andere Person. */
@Composable
internal fun NewsInitial(letter: String, mine: Boolean, size: Dp = 24.dp) {
    val bg = if (mine) MaterialTheme.colorScheme.primary else CouplesTheme.extras.honey
    val fg = if (mine) MaterialTheme.colorScheme.onPrimary else Color(0xFF251B3A)
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(letter.take(1).uppercase(), color = fg, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
    }
}

/** Die Nachricht selbst auf warmem Grund mit Sonne; darunter, wer sie geteilt hat, das Gefühl und wann. */
@Composable
internal fun NewsCard(text: String, meta: String, initial: String, mine: Boolean, big: Boolean = true, modifier: Modifier = Modifier) {
    val tones = softTones()
    val dark = CouplesTheme.extras.isDark
    Surface(
        shape = RoundedCornerShape(24.dp), color = tones.honeySoft,
        border = BorderStroke(1.5.dp, if (dark) CouplesTheme.extras.honey.copy(alpha = 0.7f) else Color(0xFFF0D3A0)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box {
            SunRays(120.dp, Modifier.align(Alignment.TopEnd).offset(x = 24.dp, y = (-28).dp))
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = if (big) 22.dp else 16.dp, bottom = if (big) 18.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text, style = if (big) MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(end = 40.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NewsInitial(initial, mine)
                    Text(meta, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Die Antwort als Sprechblase unter der Nachricht. */
@Composable
internal fun ReplyBubble(text: String, who: String, initial: String, mine: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxWidth().padding(start = 26.dp)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NewsInitial(initial, mine, 20.dp)
                Text(who, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Ein Chip zum Antippen (mindestens 48 dp hoch); [selected] färbt ihn kräftig. */
@Composable
private fun TapChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, shape = CircleShape,
        color = if (selected) scheme.primary else scheme.surface, contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        border = if (selected) null else BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp).semantics { if (selected) stateDescription = t(R.string.goodnews_prompt_chosen) }
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/** Zustand des Videos beim Schreiben. */
sealed interface DraftVideo {
    data object None : DraftVideo
    data object Preparing : DraftVideo
    data class Ready(val seconds: Int) : DraftVideo
    data class Failed(val message: String) : DraftVideo
}

/** Was das Schreib-Blatt nach außen meldet (es selbst kennt kein Netz und keine Kamera). */
internal class ComposeActions(
    val onText: (String) -> Unit, val onRecord: () -> Unit, val onPick: () -> Unit, val onRemoveVideo: () -> Unit,
    val onSend: () -> Unit, val onSkip: () -> Unit
)

/**
 * Das Schreib-Blatt „Freu dich mit mir!“. Kommt es aus dem Stimmungsblatt ([mood] gesetzt), steht oben das gerade gesetzte Gefühl und unten
 * „Nur die Stimmung“; sonst „Abbrechen“.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoodNewsComposeContent(
    mood: String?, partnerName: String, text: String, textMax: Int, video: DraftVideo, maxSeconds: Int, busy: Boolean, error: String, actions: ComposeActions
) {
    val scheme = MaterialTheme.colorScheme
    val tones = softTones()
    val dark = CouplesTheme.extras.isDark
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val moodName = knownMoodLabel(mood)
        if (moodName != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(moodColorOf(mood) ?: tones.honey))
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.goodnews_mood_set).uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = scheme.onSurfaceVariant)
                    Text(moodName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = tones.sage, modifier = Modifier.size(18.dp))
                    Text(t(R.string.goodnews_mood_lit), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = tones.sage)
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(tones.honeySoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = tones.honeyInk, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(t(R.string.goodnews_compose_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
                Text(
                    if (moodName != null) t(R.string.goodnews_compose_sub_mood, partnerName) else t(R.string.goodnews_compose_sub, partnerName),
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
                )
            }
        }
        OutlinedTextField(
            value = text, onValueChange = { actions.onText(it.take(textMax)) },
            placeholder = { Text(t(R.string.goodnews_compose_hint)) }, shape = RoundedCornerShape(20.dp), minLines = 3, maxLines = 6,
            supportingText = { Text("${GoodNewsLogic.length(text)} / $textMax", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) },
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GoodNewsLogic.STARTERS.forEach { id -> val s = t(id); TapChip(s) { actions.onText(GoodNewsLogic.withStarter(text, s).take(textMax)) } }
        }
        // Ein kurzes Video als Story (verschwindet nach 24 Stunden)
        Surface(shape = RoundedCornerShape(20.dp), color = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(t(R.string.goodnews_video_title, maxSeconds), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
                when (video) {
                    DraftVideo.None, is DraftVideo.Failed -> {
                        Text(t(R.string.goodnews_video_hint), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = actions.onRecord, enabled = !busy, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Icon(Icons.Outlined.Videocam, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t(R.string.goodnews_video_record))
                            }
                            OutlinedButton(onClick = actions.onPick, enabled = !busy, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t(R.string.goodnews_video_pick))
                            }
                        }
                        if (video is DraftVideo.Failed) Text(video.message, style = MaterialTheme.typography.bodySmall, color = scheme.error)
                    }
                    DraftVideo.Preparing -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Text(t(R.string.goodnews_video_preparing), style = MaterialTheme.typography.bodyMedium)
                    }
                    is DraftVideo.Ready -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tones.honeySoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Videocam, contentDescription = null, tint = tones.honeyInk)
                        }
                        Text(t(R.string.goodnews_video_ready, video.seconds), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onRemoveVideo, enabled = !busy) { Icon(Icons.Filled.Close, contentDescription = t(R.string.goodnews_video_remove)) }
                    }
                }
            }
        }
        ErrorLine(error)
        Button(
            onClick = actions.onSend, enabled = !busy && GoodNewsLogic.clean(text).isNotEmpty() && video != DraftVideo.Preparing,
            shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = scheme.onPrimary)
            else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(t(R.string.goodnews_send, partnerName))
        }
        Text(t(R.string.goodnews_send_note, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = actions.onSkip, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
            Text(if (moodName != null) t(R.string.goodnews_only_mood) else t(R.string.common_abbrechen))
        }
    }
}

/** Platzhalter und Startfläche der Story: Standbild (wenn schon geladen) oder warmer Grund, mittig Abspielen, oben „Story · noch n Std.“. */
@Composable
internal fun StoryFrame(poster: ImageBitmap?, hoursLeft: Int?, loading: Boolean, failed: Boolean, from: String, onPlay: () -> Unit) {
    val tones = softTones()
    val label = t(R.string.goodnews_story_play, from)
    Box(
        Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(tones.honeySoft)
            .clickable(enabled = !loading, role = Role.Button, onClickLabel = label, onClick = onPlay)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        if (poster != null) Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else SunRays(180.dp)
        hoursLeft?.let { h ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                Text(t(R.string.goodnews_story_left, h), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
        Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            if (loading) CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            else Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = tones.honeyInk, modifier = Modifier.size(36.dp))
        }
        if (failed) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
            Text(t(R.string.goodnews_story_failed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
        }
    }
}

/**
 * Eine gute Nachricht an mich: groß, die Story (falls sie noch läuft), darunter die Anstöße zum Nachfragen und das Antwortfeld.
 * Ist schon geantwortet, steht die Antwort darunter. [story] zeichnet der Host (Laden und Abspielen brauchen Netz und Player).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoodNewsReadPage(
    item: GoodNewsItem, partnerName: String, myInitial: String, meta: String, replyText: String, replyMax: Int, busy: Boolean, error: String,
    onBack: () -> Unit, onReplyText: (String) -> Unit, onReply: () -> Unit, story: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    PointsPage(title = t(R.string.goodnews_title_one), onBack = onBack) {
        NewsCard(item.text, meta, partnerName, mine = false)
        story()
        val reply = item.reply
        if (reply != null) {
            ReplyBubble(reply, t(R.string.goodnews_reply_by_me), myInitial, mine = true)
        } else {
            Text(t(R.string.goodnews_ask_title), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
            Text(t(R.string.goodnews_ask_hint, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            val prompts = GoodNewsLogic.PROMPTS.map { t(it) }
            val active = GoodNewsLogic.activePrompt(replyText, prompts)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prompts.forEach { p -> TapChip(p, selected = p == active) { onReplyText(GoodNewsLogic.withPrompt(replyText, p, prompts).take(replyMax)) } }
            }
            OutlinedTextField(
                value = replyText, onValueChange = { onReplyText(it.take(replyMax)) }, placeholder = { Text(t(R.string.goodnews_reply_hint)) },
                shape = RoundedCornerShape(20.dp), minLines = 3, maxLines = 6,
                supportingText = { Text("${GoodNewsLogic.length(replyText)} / $replyMax", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) },
                modifier = Modifier.fillMaxWidth()
            )
            ErrorLine(error)
            Button(onClick = onReply, enabled = !busy && GoodNewsLogic.clean(replyText).isNotEmpty(), shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(t(R.string.goodnews_reply_send))
            }
        }
    }
}

/** Ein Eintrag der Übersicht: die Nachricht klein, darunter die Antwort oder der Stand; Nachrichten an mich ohne Antwort öffnen die Lese-Seite. */
@Composable
private fun NewsEntry(item: GoodNewsItem, partnerName: String, myInitial: String, meta: String, onOpen: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val tones = softTones()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = if (onOpen != null) Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onOpen) else Modifier) {
        NewsCard(item.text, meta, if (item.mine) myInitial else partnerName, item.mine, big = false)
        if (GoodNewsLogic.storyActive(item)) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 8.dp)) {
            Icon(Icons.Outlined.Videocam, contentDescription = null, tint = tones.honeyInk, modifier = Modifier.size(18.dp))
            Text(t(R.string.goodnews_story_left, GoodNewsLogic.storyHoursLeft(item) ?: 1), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = tones.honeyInk)
        }
        val reply = item.reply
        when {
            reply != null -> ReplyBubble(
                reply, if (item.mine) partnerName else t(R.string.goodnews_reply_by_me), if (item.mine) partnerName else myInitial, mine = !item.mine
            )
            !item.mine -> Text(t(R.string.goodnews_waiting_mine), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = scheme.primary, modifier = Modifier.padding(start = 8.dp))
            item.read -> Text(t(R.string.goodnews_arrived), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** Die Seite „Gute Nachrichten“: oben „Freu dich mit mir!“, dann was auf meine Antwort wartet, die neuen und die früheren. */
@Composable
internal fun GoodNewsListPage(
    o: GoodNewsOverview, partnerName: String, myInitial: String, metaOf: (GoodNewsItem) -> String, isRecent: (GoodNewsItem) -> Boolean, error: String,
    onBack: () -> Unit, onCompose: () -> Unit, onOpen: (GoodNewsItem) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    PointsPage(title = t(R.string.goodnews_title), onBack = onBack) {
        Button(
            onClick = onCompose, enabled = o.sentToday < o.perDay, shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = e.honey, contentColor = Color(0xFF251B3A)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Icon(Icons.Outlined.WbSunny, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(t(R.string.goodnews_compose_title))
        }
        if (o.sentToday >= o.perDay) Text(t(R.string.goodnews_day_full), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        ErrorLine(error)
        if (o.items.isEmpty()) {
            Text(t(R.string.goodnews_empty, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
            return@PointsPage
        }
        val (recent, older) = o.items.partition(isRecent)
        @Composable fun section(title: String, items: List<GoodNewsItem>) {
            if (items.isEmpty()) return
            Text(title.uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, start = 4.dp).semantics { heading() })
            items.forEach { item ->
                NewsEntry(item, partnerName, myInitial, metaOf(item), onOpen = if (!item.mine) ({ onOpen(item) }) else null)
            }
        }
        section(t(R.string.goodnews_section_new), recent)
        section(t(R.string.goodnews_section_older), older)
    }
}
