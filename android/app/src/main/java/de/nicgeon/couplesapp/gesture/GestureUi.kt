package de.nicgeon.couplesapp.gesture

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ContactSupport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FrontHand
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.MoodOnColor
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.core.theme.moodEdge
import de.nicgeon.couplesapp.core.ui.EqualTiles
import de.nicgeon.couplesapp.goodnews.NewsInitial
import de.nicgeon.couplesapp.points.ErrorLine

// Auf Gesten antworten (Roadmap Punkt 27), Entwurf „Gesten“: das Blatt an der Lampe der anderen Person, „Was hilft dir gerade?“ nach einem
// belastenden Gefühl, die Karte mit der Geste an mich und die Reaktionen auf die Frage des Tages. Alles rein (ohne Netz), der Render-Prüfstand zeigt es.

/** Ruhe, Zuhören, Ablenken, Anpacken: das Zeichen an der Lampe und in den Kacheln. */
fun helpIcon(key: String?): ImageVector = when (key) {
    "listen" -> Icons.Outlined.Hearing
    "distract" -> Icons.Outlined.SportsEsports
    "tackle" -> Icons.Outlined.Build
    else -> Icons.Outlined.DarkMode
}

fun reactionIcon(key: String?): ImageVector = when (key) {
    "heart" -> Icons.Filled.Favorite
    "new" -> Icons.Outlined.Lightbulb
    else -> Icons.AutoMirrored.Outlined.ContactSupport
}

/** Der Ton von „was hilft“: Dämmerblau aus dem Bereich „Stille“. Text darauf in Weiß (hell) oder dunklem Violett (dunkel), beides über 4,5 : 1. */
@Composable private fun helpTone(): Color = MoodFamily.QUIET.tone(CouplesTheme.extras.isDark)
@Composable private fun onHelpTone(): Color = if (CouplesTheme.extras.isDark) MoodOnColor else Color.White
@Composable private fun helpSoft(): Color = MoodFamily.QUIET.soft(CouplesTheme.extras.isDark)

/** Zeichen an der Lampe (Szene): ein heller Kreis mit Rand im Ton und dem Symbol darin; [painter] kommt aus [helpIcon]. Koordinaten in Entwurfseinheiten. */
fun DrawScope.drawHelpBadge(painter: Painter, cx: Float, cy: Float, r: Float, fill: Color, tone: Color) {
    drawCircle(fill, r, Offset(cx, cy))
    drawCircle(tone, r - 1.2f, Offset(cx, cy), style = Stroke(2.4f))
    val icon = r * 1.15f
    translate(cx - icon / 2f, cy - icon / 2f) { with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(tone)) } }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() }
    )
}

/** Die Lampe als kleines Symbol in der Farbe des Gefühls (wie in der Liste). */
@Composable
private fun LampGlyph(moodId: String?, size: Int = 36) {
    val color = moodColorOf(moodId) ?: MaterialTheme.colorScheme.outline
    Icon(painterResource(R.drawable.ic_lightbulb), contentDescription = null, tint = color, modifier = Modifier.size(size.dp))
}

@Composable
private fun ToneSquare(icon: ImageVector, bg: Color, fg: Color, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size((size * 0.5f).dp))
    }
}

// ---------------------------------------------------------------------------------------------------------------------------------------------
// Blatt an der Lampe der anderen Person

/**
 * Was die andere Lampe zeigt und drei Antworten darauf: „Ich denk an dich“ (eine stille Berührung), „Erzähl mir davon“ und „Brauchst du was?“.
 * [since] ist die fertige Zeitangabe („14:20“), [fromMe] meine letzte Geste samt Antwort, [sent] die Arten, die ich gerade geschickt habe.
 */
@Composable
fun PartnerLampContent(
    partnerName: String, possessiveName: String, moodId: String?, moodLabel: String, since: String?, help: String?,
    fromMe: GestureDto?, sent: Set<String>, busy: String?, error: String,
    onThink: () -> Unit, onTell: () -> Unit, onNeed: () -> Unit, modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val dark = CouplesTheme.extras.isDark
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LampGlyph(moodId, 44)
            Column {
                SectionLabel(t(R.string.gesture_lamp_label, possessiveName))
                Text(moodLabel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                // Farbe der Lampe und seit wann (Farbname fett); ohne bekanntes Gefühl nur die Zeit
                val glow = de.nicgeon.couplesapp.mood.moodColorName(moodId)
                val line = when {
                    glow != null && since != null -> t(R.string.gesture_lamp_glow_since, glow, since)
                    glow != null -> t(R.string.gesture_lamp_glow, glow)
                    since != null -> t(R.string.gesture_lamp_since, since)
                    else -> null
                }
                if (line != null) Text(de.nicgeon.couplesapp.mood.boldPart(line, glow), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        GestureLogic.helpLabel(help)?.let { label ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(helpSoft()).padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(helpIcon(help), contentDescription = null, tint = helpTone(), modifier = Modifier.size(22.dp))
                Text(buildAnnotatedString {
                    append(t(R.string.gesture_lamp_helps, partnerName)); append(" ")
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(t(label)) }
                }, style = MaterialTheme.typography.bodyLarge)
            }
        }
        fromMe?.let { FromMeLine(it, partnerName) }
        SectionLabel(t(R.string.gesture_lamp_answers), Modifier.padding(top = 4.dp))
        GestureRow(
            Icons.Outlined.ChatBubbleOutline, scheme.primaryContainer, scheme.primary,
            t(R.string.gesture_think_title), t(R.string.gesture_think_sub), "think" in sent, busy == "think", busy != null, onThink
        )
        val joy = MoodFamily.JOY
        GestureRow(
            Icons.AutoMirrored.Outlined.ContactSupport, joy.soft(dark), if (dark) joy.dark else moodEdge(joy.light),
            t(R.string.gesture_tell_title), t(R.string.gesture_tell_sub, partnerName), "tell" in sent, busy == "tell", busy != null, onTell
        )
        val calm = MoodFamily.CALM
        GestureRow(
            Icons.Outlined.FrontHand, calm.soft(dark), if (dark) calm.dark else moodEdge(calm.light),
            t(R.string.gesture_need_title), t(R.string.gesture_need_sub, partnerName), "need" in sent, busy == "need", busy != null, onNeed
        )
        ErrorLine(error)
        Text(
            t(R.string.gesture_lamp_note, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Meine letzte Frage an diese Lampe: noch ohne Antwort oder mit der festen Antwort der anderen Person. */
@Composable
private fun FromMeLine(g: GestureDto, partnerName: String) {
    val scheme = MaterialTheme.colorScheme
    val answer = GestureLogic.answerLabel(g.answer)?.let { t(it) }
    Surface(shape = RoundedCornerShape(18.dp), color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text(t(R.string.gesture_from_me_title, t(GestureLogic.kindQuote(g.kind))), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            Text(
                if (answer != null) t(R.string.gesture_from_me_answer, partnerName, answer) else t(R.string.gesture_from_me_waiting),
                style = MaterialTheme.typography.titleSmall, fontWeight = if (answer != null) FontWeight.ExtraBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun GestureRow(
    icon: ImageVector, bg: Color, fg: Color, title: String, sub: String, sent: Boolean, busy: Boolean, anyBusy: Boolean, onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp), color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !anyBusy, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (sent) liveRegion = LiveRegionMode.Polite }
    ) {
        Row(Modifier.padding(14.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToneSquare(icon, bg, fg)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(if (busy) t(R.string.voucher_lade) else sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            if (sent) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Text(t(R.string.gesture_sent), style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerLampSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState())) { content() }
    }
}

// ---------------------------------------------------------------------------------------------------------------------------------------------
// „Was hilft dir gerade?“ nach einem belastenden Gefühl

@Composable
fun MoodHelpContent(
    moodId: String, moodLabel: String, partnerName: String, selected: String?, busy: Boolean, error: String,
    onSelect: (String) -> Unit, onDone: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LampGlyph(moodId, 32)
            Column(Modifier.weight(1f)) {
                SectionLabel(t(R.string.gesture_set_now))
                Text(moodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val ok = MoodFamily.CALM.let { if (CouplesTheme.extras.isDark) it.dark else moodEdge(it.light) }
                Icon(Icons.Filled.Check, contentDescription = null, tint = ok, modifier = Modifier.size(18.dp))
                Text(t(R.string.gesture_glows), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ok)
            }
        }
        HorizontalDivider(color = scheme.outlineVariant)
        Text(t(R.string.gesture_help_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
        Text(t(R.string.gesture_help_text, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        EqualTiles(gap = 12.dp) {
            GestureLogic.HELPS.forEach { key -> HelpTile(key, key == selected, !busy) { onSelect(key) } }
        }
        ErrorLine(error)
        Button(
            onClick = onDone, enabled = !busy, shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = helpTone(), contentColor = onHelpTone()),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) { Text(t(R.string.gesture_help_done), fontWeight = FontWeight.ExtraBold) }
        TextButton(onClick = onSkip, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
            Text(t(R.string.gesture_help_skip), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HelpTile(key: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tone = helpTone()
    Column(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) helpSoft() else scheme.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) tone else scheme.outlineVariant, RoundedCornerShape(20.dp))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ToneSquare(helpIcon(key), if (selected) scheme.surface else helpSoft(), tone, 36)
        Spacer(Modifier.size(4.dp))
        Text(t(GestureLogic.helpLabel(key)!!), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(t(GestureLogic.helpSub(key)), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodHelpSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState())) { content() }
    }
}

// ---------------------------------------------------------------------------------------------------------------------------------------------
// Die Geste an mich: Karte oben auf der Startseite

/** „Ben fragt: Brauchst du was?“ mit den festen Antworten als Chips; ein Tipp antwortet, ohne Text. [busy] ist die Antwort, die gerade unterwegs ist. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GestureCard(gesture: GestureDto, partnerName: String, busy: String?, error: String, onAnswer: (String) -> Unit, modifier: Modifier = Modifier) {
    val dark = CouplesTheme.extras.isDark
    val need = gesture.kind == "need"
    val bg = (if (need) MoodFamily.CALM else MoodFamily.JOY).soft(dark)
    Surface(shape = RoundedCornerShape(24.dp), color = bg, shadowElevation = 2.dp, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NewsInitial(partnerName, mine = false, size = 28.dp)
                Text(
                    t(if (need) R.string.gesture_card_asks else R.string.gesture_card_says, partnerName),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                t(GestureLogic.kindQuote(gesture.kind)), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() }
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GestureLogic.answersFor(gesture.kind).forEach { key ->
                    val icon = when {
                        GestureLogic.isHelp(key) -> helpIcon(key)
                        key == "thanks" -> Icons.Outlined.FavoriteBorder
                        else -> null
                    }
                    AnswerChip(t(GestureLogic.answerLabel(key)!!), icon, chosen = busy == key, enabled = busy == null) { onAnswer(key) }
                }
            }
            ErrorLine(error)
        }
    }
}

@Composable
private fun AnswerChip(label: String, icon: ImageVector?, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (chosen) helpTone() else scheme.surface
    val fg = if (chosen) onHelpTone() else scheme.onSurface
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(bg)
            .border(1.dp, if (chosen) bg else scheme.outlineVariant, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fg)
    }
}

// ---------------------------------------------------------------------------------------------------------------------------------------------
// Reaktionen auf die Antwort zur Frage des Tages

/** Drei Chips unter der Antwort der anderen Person; [selected] ist meine Reaktion, ein zweiter Tipp nimmt sie zurück. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReactionRow(selected: String?, partnerName: String, enabled: Boolean, onReact: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val rose = MoodFamily.AFFECTION.tone(CouplesTheme.extras.isDark)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GestureLogic.REACTIONS.forEach { key ->
                val on = key == selected
                val heart = key == "heart"
                val bg = when { on && heart -> rose; on -> scheme.primary; else -> scheme.surface }
                val fg = when { on && heart -> if (CouplesTheme.extras.isDark) MoodOnColor else Color.White; on -> scheme.onPrimary; heart -> rose; else -> scheme.onSurface }
                val label = t(GestureLogic.reactionLabel(key)!!)
                Row(
                    Modifier.heightIn(min = 48.dp).clip(CircleShape).background(bg)
                        .border(1.dp, if (on) bg else scheme.outlineVariant, CircleShape)
                        .selectable(selected = on, enabled = enabled, role = Role.Checkbox, onClick = { onReact(key) })
                        .then(if (heart) Modifier.semantics { contentDescription = t(R.string.daily_reaction_heart_cd) } else Modifier)
                        .padding(horizontal = if (heart) 20.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (heart) Icon(if (on) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                    else Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fg)
                }
            }
        }
        Text(t(R.string.daily_react_hint, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

/** „Ben: Erzähl mehr“ unter der eigenen Antwort (in der Farbe der Sprechblase). */
@Composable
fun ReactionLine(partnerName: String, reaction: String, color: Color, modifier: Modifier = Modifier, mine: Boolean = false) {
    val text = if (reaction == "heart") (if (mine) t(R.string.daily_reaction_heart_mine) else t(R.string.daily_reaction_heart_from, partnerName))
    else t(R.string.daily_reaction_from, partnerName, t(GestureLogic.reactionLabel(reaction) ?: return))
    Column(modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = color.copy(alpha = 0.3f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Icon(reactionIcon(reaction), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

/** Für die Liste und Bildschirmleser: „Ruhe hilft“ (null ohne Angabe). */
@Composable
fun helpsText(help: String?): String? = GestureLogic.helpsLine(help)?.let { t(it) }

/** Kleines Zeichen samt Satz für die Kachel der Liste. */
@Composable
fun HelpChipLine(help: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(helpIcon(help), contentDescription = null, tint = helpTone(), modifier = Modifier.size(16.dp))
        Text(t(GestureLogic.helpsLine(help)!!), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

