package de.nicgeon.couplesapp.talk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.FilledPill
import de.nicgeon.couplesapp.points.PointsPage
import de.nicgeon.couplesapp.points.TonalIconPill
import de.nicgeon.couplesapp.review.DarkInk
import de.nicgeon.couplesapp.review.Ink
import de.nicgeon.couplesapp.review.LightInk

/** Handschrift der Briefe (Caveat, wie der Brief des Vogels). */
private val TalkHand = FontFamily(Font(R.font.caveat_medium, FontWeight.Medium), Font(R.font.caveat_bold, FontWeight.Bold))

/** Briefpapier des Wochengesprächs: dieselben Farben wie der Brief des Vogels, hell und dunkel. */
@Composable
internal fun talkInk(): Ink = if (CouplesTheme.extras.isDark) DarkInk else LightInk

@Composable
private fun Letter(c: Ink, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(c.paper1).border(1.5.dp, c.line, shape).padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp)) { content() }
}

@Composable
private fun Heading(text: String, c: Ink, top: Int = 16) =
    Text(
        text, color = c.ink1, fontFamily = TalkHand, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 28.sp,
        modifier = Modifier.padding(top = top.dp).semantics { heading() }
    )

@Composable
private fun Small(text: String, c: Ink, modifier: Modifier = Modifier) = Text(text, color = c.soft, fontSize = 13.sp, lineHeight = 18.sp, modifier = modifier)

/** Eine beschriebene Zeile auf dem Briefpapier: gestrichelte Linie, Handschrift, Nummer davor; kurz vor der Grenze die Zahl der übrigen Zeichen. */
@Composable
private fun LineField(value: String, onValue: (String) -> Unit, placeholder: String, label: String, number: Int?, max: Int, c: Ink) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).drawBehind {
            val y = size.height - 1.dp.toPx()
            drawLine(c.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f)))
        },
        verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (number != null) {
            Text("$number", color = c.ink1, fontFamily = TalkHand, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.width(18.dp).padding(bottom = 6.dp).clearAndSetSemantics { })
        }
        val style = TextStyle(fontFamily = TalkHand, fontWeight = FontWeight.Medium, fontSize = 23.sp, lineHeight = 27.sp, color = c.ink)
        BasicTextField(
            value = value, onValueChange = { onValue(TalkLogic.clip(it, max)) }, textStyle = style, cursorBrush = SolidColor(c.ink1),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f).padding(top = 8.dp, bottom = 6.dp).semantics { contentDescription = label },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = style.copy(color = c.soft.copy(alpha = 0.8f)), modifier = Modifier.clearAndSetSemantics { })
                    inner()
                }
            }
        )
    }
    TalkLogic.charsLeft(value, max)?.let { Small(tPlural(R.plurals.talk_chars_left, it), c, Modifier.padding(top = 4.dp)) }
}

/** Eine ruhige Taste auf dem Papier (Date-Ideen, Termin); [done] zeigt einen Haken und ist nicht mehr tippbar. */
@Composable
private fun PaperChip(label: String, icon: ImageVector, c: Ink, done: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = if (done) c.sage else c.ink1
    Surface(
        shape = CircleShape, color = tint.copy(alpha = if (CouplesTheme.extras.isDark) 0.22f else 0.12f), contentColor = tint,
        modifier = Modifier.heightIn(min = 48.dp).clickable(enabled = enabled && !done, role = Role.Button, onClick = onClick)
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(if (done) Icons.Outlined.Check else icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

// ------------------------------------------------------------------------------------------------------------------ Ausfüllen

/**
 * Der eigene Brief: drei Dinge, was gut lief, ein Wunsch, ein Date (mit Vorschlägen aus den Date-Ideen). Rein, ohne Netz: [onDraft] meldet jede
 * Änderung, [onSeal] versiegelt. Versiegeln geht erst mit mindestens einem Ding.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TalkWritePage(talk: WeekTalk, draft: TalkDraft, partnerName: String, busy: Boolean, error: String, onDraft: (TalkDraft) -> Unit, onSeal: () -> Unit, onBack: () -> Unit) {
    val c = talkInk()
    val max = talk.textMax
    PointsPage(title = t(R.string.talk_title), onBack = onBack) {
        Letter(c) {
            Small(TalkLogic.weekLine(talk.week) + " · " + t(R.string.talk_to, partnerName), c)
            Heading(t(R.string.talk_thanks_title), c, top = 8)
            draft.thanks.forEachIndexed { i, text ->
                LineField(
                    text, { onDraft(draft.withThanks(i, it)) }, t(if (i == 0) R.string.talk_thanks_hint else R.string.talk_thanks_more),
                    t(R.string.talk_thanks_title) + ", " + t(R.string.talk_thing_n, i + 1), i + 1, max, c
                )
            }
            Heading(t(R.string.talk_well_title), c)
            LineField(draft.wentWell, { onDraft(draft.copy(wentWell = it)) }, t(R.string.talk_well_hint), t(R.string.talk_well_title), null, max, c)
            Heading(t(R.string.talk_wish_title), c)
            LineField(draft.wish, { onDraft(draft.copy(wish = it)) }, t(R.string.talk_wish_hint), t(R.string.talk_wish_title), null, max, c)
            Heading(t(R.string.talk_date_title), c)
            LineField(draft.date, { onDraft(draft.copy(date = it)) }, t(R.string.talk_date_hint), t(R.string.talk_date_title), null, max, c)
            if (talk.ideas.isNotEmpty()) {
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Small(t(R.string.talk_ideas), c, Modifier.align(Alignment.CenterVertically))
                    talk.ideas.forEach { idea -> PaperChip(idea, Icons.AutoMirrored.Outlined.List, c) { onDraft(draft.copy(date = TalkLogic.clip(idea, max))) } }
                }
            }
        }
        Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(t(R.string.talk_seal_note, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val ready = TalkLogic.canSeal(draft)
        if (!ready) Text(t(R.string.talk_seal_need), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        FilledPill(t(R.string.talk_seal), Icons.Outlined.Verified, Modifier.fillMaxWidth(), enabled = ready && !busy, onClick = onSeal)
        ErrorLine(error)
    }
}

// ------------------------------------------------------------------------------------------------------------------ Warten

/** Ein Umschlag mit rotem Siegel (Strichzeichnung wie im Entwurf). */
@Composable
internal fun SealedEnvelope(c: Ink, modifier: Modifier = Modifier) {
    val desc = t(R.string.talk_envelope_desc)
    Canvas(modifier.size(200.dp, 150.dp).semantics { contentDescription = desc }) {
        val s = size.width / 200f
        val stroke = Stroke(3f * s)
        drawRoundRect(c.paper1, Offset(20f * s, 30f * s), Size(160f * s, 104f * s), CornerRadius(10f * s))
        drawRoundRect(c.line, Offset(20f * s, 30f * s), Size(160f * s, 104f * s), CornerRadius(10f * s), style = stroke)
        drawPath(Path().apply { moveTo(22f * s, 34f * s); lineTo(100f * s, 90f * s); lineTo(178f * s, 34f * s) }, c.line, style = stroke)
        drawCircle(c.seal, 20f * s, Offset(100f * s, 88f * s))
        val star = Path().apply {
            moveTo(100f * s, 76f * s); lineTo(103.4f * s, 83f * s); lineTo(111f * s, 84f * s); lineTo(105.5f * s, 89.2f * s); lineTo(106.9f * s, 96.7f * s)
            lineTo(100f * s, 93f * s); lineTo(93.1f * s, 96.7f * s); lineTo(94.5f * s, 89.2f * s); lineTo(89f * s, 84f * s); lineTo(96.6f * s, 83f * s); close()
        }
        drawPath(star, Color(0xFFFFE3EC))
    }
}

/** Mein Brief ist versiegelt, die andere Person schreibt noch; bis beide fertig sind, kann ich noch ändern ([onEdit], null = nicht mehr). */
@Composable
internal fun TalkWaitPage(partnerName: String, onEdit: (() -> Unit)?, onBack: () -> Unit) {
    val c = talkInk()
    PointsPage(title = t(R.string.talk_title), onBack = onBack) {
        Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 6.dp, start = 8.dp, end = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SealedEnvelope(c)
            Text(
                t(R.string.talk_wait_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp).semantics { heading() }
            )
            Text(
                t(R.string.talk_wait_text, partnerName), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)
            )
        }
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
            Text(t(R.string.talk_wait_tip), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
        }
        if (onEdit != null) TonalIconPill(t(R.string.talk_edit), Icons.Outlined.Edit, Modifier.fillMaxWidth(), onClick = onEdit)
    }
}

// ------------------------------------------------------------------------------------------------------------------ Briefe offen

/** Was aus einem offenen Gespräch schon geworden ist: das Date steht auf den Date-Ideen, als Termin im Countdown. */
data class TalkDateState(val onIdeas: Boolean = false, val planned: Boolean = false)

/** Zettel in Rosé, Honig und Salbei; im Dunkeln gedämpft, damit nichts blendet. */
@Composable
private fun noteTints(): List<Pair<Color, Color>> =
    if (CouplesTheme.extras.isDark) listOf(Color(0xFF4A2A3C), Color(0xFF4A3A2A), Color(0xFF2A4236)).map { it to Color(0xFFF1ECFF) }
    else listOf(Color(0xFFFBE3EA), Color(0xFFFFF3DD), Color(0xFFE1F1E8)).map { it to Color(0xFF251B3A) }

@Composable
private fun Note(text: String, i: Int) {
    val (bg, fg) = noteTints()[i % 3]
    val tilt = listOf(-1.2f, 1f, -0.6f)[i % 3]
    Text(
        text, color = fg, fontFamily = TalkHand, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 24.sp,
        modifier = Modifier.fillMaxWidth().rotate(tilt).clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun Avatar(letter: String, partner: Boolean, c: Ink) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(if (partner) c.honey else c.ink1).clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) { Text(letter, color = if (partner) Color(0xFF251B3A) else c.paper1, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
}

/** Eine Antwort mit Namen davor; leere Antworten entfallen. */
@Composable
private fun Said(who: String, letter: String, partner: Boolean, text: String, c: Ink) {
    if (text.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(letter, partner, c)
        Column {
            Text(who, color = c.soft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(text, color = c.ink, fontFamily = TalkHand, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 25.sp)
        }
    }
}

/**
 * Beide Briefe sind offen: oben, was die andere Person an mir geschätzt hat, als Zettel (meine eigenen auf Wunsch darunter), dann beide Seiten zu
 * „gut lief“, „Wünsche“ und „Date“. Ein Date lässt sich auf die Date-Ideen setzen oder als Termin planen. Zum Schluss: Handys weg.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TalkOpenPage(
    talk: WeekTalk, partnerName: String, myInitial: String, showMine: Boolean, dateState: TalkDateState, busy: Boolean, error: String,
    onToggleMine: () -> Unit, onIdeas: () -> Unit, onPlan: () -> Unit, onBack: () -> Unit
) {
    val c = talkInk()
    val e = CouplesTheme.extras
    val mine = talk.mine ?: TalkAnswers()
    val theirs = talk.partner ?: TalkAnswers()
    val partnerLetter = partnerName.firstOrNull()?.uppercase() ?: "?"
    val me = t(R.string.talk_you)
    val meLetter = myInitial.ifBlank { me.first().uppercase() }
    PointsPage(title = t(R.string.talk_title), onBack = onBack) {
        Letter(c) {
            Heading(t(R.string.talk_from_partner, partnerName), c, top = 4)
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { theirs.thanks.forEachIndexed { i, s -> Note(s, i) } }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Small(t(R.string.talk_mine_hint, partnerName), c, Modifier.weight(1f, fill = false))
                Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onToggleMine).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(t(if (showMine) R.string.talk_hide else R.string.talk_show), color = c.ink1, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            if (showMine) {
                Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    mine.thanks.forEach { s -> Text("– $s", color = c.ink, fontFamily = TalkHand, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 24.sp) }
                }
            }
            if (theirs.wentWell.isNotBlank() || mine.wentWell.isNotBlank()) {
                Heading(t(R.string.talk_well_both), c)
                Said(partnerName, partnerLetter, true, theirs.wentWell, c)
                Said(me, meLetter, false, mine.wentWell, c)
            }
            if (theirs.wish.isNotBlank() || mine.wish.isNotBlank()) {
                Heading(t(R.string.talk_wish_both), c)
                Said(partnerName, partnerLetter, true, theirs.wish, c)
                Said(me, meLetter, false, mine.wish, c)
            }
            if (theirs.date.isNotBlank() || mine.date.isNotBlank()) {
                Heading(t(R.string.talk_date_both), c)
                Said(partnerName, partnerLetter, true, theirs.date, c)
                Said(me, meLetter, false, mine.date, c)
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperChip(t(if (dateState.onIdeas) R.string.talk_on_ideas else R.string.talk_to_ideas), Icons.AutoMirrored.Outlined.List, c, done = dateState.onIdeas, enabled = !busy, onClick = onIdeas)
                    PaperChip(t(if (dateState.planned) R.string.talk_planned else R.string.talk_plan), Icons.Outlined.Event, c, done = dateState.planned, enabled = !busy, onClick = onPlan)
                }
            }
        }
        if (talk.thanks.isNotEmpty()) de.nicgeon.couplesapp.thanks.WeekThanksSection(talk.thanks, partnerName, myInitial)
        ErrorLine(error)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(e.sage.copy(alpha = if (e.isDark) 0.22f else 0.16f)).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = e.sage, modifier = Modifier.size(26.dp))
            Column {
                Text(t(R.string.talk_phones_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                Text(t(R.string.talk_phones_text), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------------------------ Noch nicht oder nicht mehr offen

/** Das Gespräch ist noch nicht offen ([soon]) oder die Woche ist vorbei. */
@Composable
internal fun TalkNotOpenPage(soon: Boolean, onBack: () -> Unit) {
    val c = talkInk()
    PointsPage(title = t(R.string.talk_title), onBack = onBack) {
        Column(Modifier.fillMaxWidth().padding(top = 28.dp, start = 8.dp, end = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SealedEnvelope(c)
            Spacer(Modifier.height(18.dp))
            Text(
                t(if (soon) R.string.talk_soon else R.string.talk_closed), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------------------------ Einstieg im Brief

/** Die Karte unter dem Brief der Woche: Stand des Gesprächs und ein Knopf (beginnen, weiterschreiben, ansehen, Briefe lesen). */
@Composable
internal fun TalkEntryCard(talk: WeekTalk, partnerName: String, onOpen: () -> Unit) {
    val e = CouplesTheme.extras
    Surface(shape = RoundedCornerShape(24.dp), color = e.rose.copy(alpha = if (e.isDark) 0.2f else 0.1f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(e.rose.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Verified, contentDescription = null, tint = e.rose, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.talk_card_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(TalkLogic.entrySub(talk, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (TalkLogic.stage(talk) == TalkStage.WRITE) Text(t(R.string.talk_card_text), style = MaterialTheme.typography.bodyMedium)
            FilledPill(t(TalkLogic.entryButton(talk)), Icons.Outlined.Verified, Modifier.fillMaxWidth(), onClick = onOpen)
        }
    }
}
