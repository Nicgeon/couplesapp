package de.nicgeon.couplesapp.quarrel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FrontHand
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.softTones
import de.nicgeon.couplesapp.goodnews.NewsInitial
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.PointsPage

// Die Seiten von „Wenn’s knirscht“ (Roadmap Punkt 26), alle rein (Render-Test `QuarrelRenderTest`): Übersicht, Auszeit (Blatt und Durchatmen),
// Versöhnen (Blatt und die Seite eines Satzes an mich) und „Sanft anfangen“ (bleibt auf dem Gerät). Töne: Dämmerblau für die Auszeit, Salbei fürs
// Versöhnen, Türkis fürs sanfte Anfangen; Schrift steht nie in diesen Tönen auf ihrer weichen Fläche (zu wenig Kontrast), nur Symbole.

/** Ein Ton der Seite: weiche Fläche, Symbolfarbe, kräftige Fläche für die Hauptschaltfläche und die Schrift darauf (mindestens 4,5 : 1). */
internal class QuarrelTone(val soft: Color, val ink: Color, val strong: Color, val onStrong: Color)

@Composable
internal fun pauseTone(): QuarrelTone {
    val s = softTones()
    return if (CouplesTheme.extras.isDark) QuarrelTone(s.duskSoft, s.dusk, s.dusk, Color(0xFF1B1F3A)) else QuarrelTone(s.duskSoft, s.dusk, s.dusk, Color.White)
}

@Composable
internal fun reconcileTone(): QuarrelTone {
    val s = softTones()
    return if (CouplesTheme.extras.isDark) QuarrelTone(s.sageSoft, s.sage, s.sage, Color(0xFF14261C)) else QuarrelTone(s.sageSoft, s.sage, Color(0xFF3E7556), Color.White)
}

@Composable
internal fun gentleTone(): QuarrelTone {
    val s = softTones()
    return if (CouplesTheme.extras.isDark) QuarrelTone(s.tealSoft, s.tealInk, s.tealInk, Color(0xFF12302F)) else QuarrelTone(s.tealSoft, s.tealInk, s.tealInk, Color.White)
}

/** Überschrift einer Gruppe in Großbuchstaben. */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() }
    )
}

/** Symbol auf weicher Fläche (Karten, Blätter). */
@Composable
private fun ToneIcon(icon: ImageVector, tone: QuarrelTone, box: Int = 56, glyph: Int = 30) {
    Box(Modifier.size(box.dp).clip(RoundedCornerShape((box * 0.32f).dp)).background(tone.soft), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tone.ink, modifier = Modifier.size(glyph.dp))
    }
}

/** Die Hauptschaltfläche eines Tons (volle Breite, mindestens 52 dp hoch). */
@Composable
private fun ToneButton(label: String, tone: QuarrelTone, icon: ImageVector?, enabled: Boolean = true, busy: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled && !busy, shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = tone.strong, contentColor = tone.onStrong),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) {
        if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = tone.onStrong)
        else if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        if (busy || icon != null) Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.ExtraBold)
    }
}

/** Zwei Kreise, dazwischen ein Herz auf einem gepunkteten Bogen (still, ohne Bewegung). */
@Composable
private fun TwoCircles() {
    val s = softTones()
    val desc = t(R.string.quarrel_illustration)
    Canvas(Modifier.size(150.dp, 92.dp).semantics { contentDescription = desc }) {
        val k = size.width / 150f
        val arc = Path().apply { moveTo(20 * k, 70 * k); cubicTo(38 * k, 40 * k, 60 * k, 26 * k, 75 * k, 26 * k); cubicTo(90 * k, 26 * k, 112 * k, 40 * k, 130 * k, 70 * k) }
        drawCircle(s.duskSoft, radius = 16 * k, center = Offset(34 * k, 58 * k))
        drawCircle(s.roseSoft, radius = 16 * k, center = Offset(116 * k, 58 * k))
        drawPath(arc, s.dusk, style = Stroke(width = 3 * k, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2 * k, 9 * k))))
        val heart = Path().apply {
            moveTo(75 * k, 39 * k)
            cubicTo(75 * k, 39 * k, 68 * k, 35 * k, 68 * k, 30 * k)
            cubicTo(68 * k, 25 * k, 72 * k, 22 * k, 75 * k, 26 * k)
            cubicTo(78 * k, 22 * k, 82 * k, 25 * k, 82 * k, 30 * k)
            cubicTo(82 * k, 35 * k, 75 * k, 39 * k, 75 * k, 39 * k)
            close()
        }
        drawPath(heart, s.rose)
    }
}

/** Eine der drei Wahlen auf der Übersicht: Symbol, Titel, Satz, Pfeil. */
@Composable
private fun ChoiceCard(icon: ImageVector, tone: QuarrelTone, title: String, sub: String, enabled: Boolean = true, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(22.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToneIcon(icon, tone)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

/** Die Auszeit der anderen Person: was sie gerade braucht, ohne Fürwort. */
@Composable
internal fun PartnerPauseCard(partnerName: String, minutesLeft: Int) {
    val tone = pauseTone()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tone.soft).padding(16.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Outlined.Air, contentDescription = null, tint = tone.ink, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text(t(R.string.quarrel_partner_pause_title, partnerName), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                Text(tPlural(R.plurals.quarrel_partner_pause_back, minutesLeft.coerceAtLeast(1)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(t(R.string.quarrel_partner_pause_hint, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Ein Satz an mich, der auf meine Antwort wartet: oben auf der Übersicht, Tippen öffnet ihn. */
@Composable
private fun HandWaitingCard(note: ReconcileNote, partnerName: String, onOpen: () -> Unit) {
    val tone = reconcileTone()
    Surface(onClick = onOpen, shape = RoundedCornerShape(22.dp), color = tone.soft, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.FrontHand, contentDescription = null, tint = tone.ink, modifier = Modifier.size(24.dp))
                Text(t(R.string.quarrel_hand_from, partnerName), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(t(R.string.quarrel_quote, note.text), style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(t(R.string.quarrel_status_waiting_mine), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Ein Satz in „Eure Sätze“: der Text, von wem und wann, darunter die Antwort oder der Stand. */
@Composable
private fun NoteRow(note: ReconcileNote, partnerName: String, whenLabel: String, onOpen: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val tone = reconcileTone()
    val replyText = QuarrelLogic.replyLabel(note.reply)?.let { t(it) }
    val status = when {
        replyText != null && note.mine -> t(R.string.quarrel_reply_by_partner, partnerName, replyText)
        replyText != null -> t(R.string.quarrel_reply_by_me, replyText)
        !note.mine -> t(R.string.quarrel_status_waiting_mine)
        note.read -> t(R.string.quarrel_status_seen)
        else -> t(R.string.quarrel_status_unseen)
    }
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t(R.string.quarrel_quote, note.text), style = MaterialTheme.typography.bodyLarge)
            Text(
                listOfNotNull(if (note.mine) t(R.string.quarrel_from_me) else t(R.string.quarrel_from, partnerName), whenLabel.takeIf { it.isNotEmpty() }).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (replyText != null) Icon(Icons.Filled.Check, contentDescription = null, tint = tone.ink, modifier = Modifier.size(16.dp))
                Text(status, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (replyText == null && !note.mine) scheme.primary else scheme.onSurface)
            }
        }
    }
    if (onOpen != null) Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth()) { body() }
    else Surface(shape = RoundedCornerShape(20.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth()) { body() }
}

/** Die Zeile mit Schloss: was hier geschieht, bleibt unter euch. */
@Composable
private fun PrivateLine(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp).semantics(mergeDescendants = true) {}) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Die Übersicht: oben, was gerade ansteht (die Auszeit der anderen Person, Sätze an mich ohne Antwort), dann die drei Wege und „Eure Sätze“.
 * [whenOf] liefert „vor 5 Min.“ usw. (der Host rechnet mit der Uhr).
 */
@Composable
internal fun QuarrelMainPage(
    o: QuarrelOverview, partnerName: String, partnerMinutesLeft: Int, partnerPauseRunning: Boolean, whenOf: (ReconcileNote) -> String, error: String,
    onBack: () -> Unit, onPause: () -> Unit, onReconcile: () -> Unit, onGentle: () -> Unit, onOpenNote: (ReconcileNote) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    PointsPage(title = t(R.string.quarrel_title), onBack = onBack) {
        if (partnerPauseRunning) PartnerPauseCard(partnerName, partnerMinutesLeft)
        val waiting = QuarrelLogic.waiting(o)
        waiting.take(3).forEach { HandWaitingCard(it, partnerName) { onOpenNote(it) } }
        if (!partnerPauseRunning && waiting.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TwoCircles()
                Text(t(R.string.quarrel_intro), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            }
        }
        ErrorLine(error)
        ChoiceCard(Icons.Outlined.Air, pauseTone(), t(R.string.quarrel_pause_title), t(R.string.quarrel_pause_sub), onClick = onPause)
        val dayFull = o.sentToday >= o.perDay
        ChoiceCard(
            Icons.Outlined.FrontHand, reconcileTone(), t(R.string.quarrel_reconcile_title),
            if (dayFull) t(R.string.quarrel_day_full, o.perDay) else t(R.string.quarrel_reconcile_sub), enabled = !dayFull, onClick = onReconcile
        )
        ChoiceCard(Icons.Outlined.Spa, gentleTone(), t(R.string.quarrel_gentle_title), t(R.string.quarrel_gentle_sub), onClick = onGentle)
        PrivateLine(t(R.string.quarrel_private))
        val listed = o.notes.filterNot { n -> waiting.take(3).any { it.id == n.id } }
        if (listed.isNotEmpty()) {
            SectionLabel(t(R.string.quarrel_notes_title), Modifier.padding(top = 8.dp))
            listed.forEach { n -> NoteRow(n, partnerName, whenOf(n), onOpen = if (!n.mine && n.reply == null) ({ onOpenNote(n) }) else null) }
        }
    }
}

/** Eine Wahl der Dauer (Teil einer Gruppe mit einer Auswahl, für den Bildschirmleser als Optionsfeld). */
@Composable
private fun MinuteOption(minutes: Int, selected: Boolean, tone: QuarrelTone, modifier: Modifier, onSelect: () -> Unit) {
    val long = t(R.string.quarrel_minutes_long, minutes)
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) tone.strong else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .semantics { contentDescription = long },
        contentAlignment = Alignment.Center
    ) {
        Text(
            t(R.string.quarrel_minutes_short, minutes), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = if (selected) tone.onStrong else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Das Blatt „Kurz Ruhe“: Dauer wählen, sehen, was die andere Person bekommt (ein fester Satz), starten. */
@Composable
internal fun PauseSheetContent(
    partnerName: String, myName: String, myInitial: String, minutes: List<Int>, selected: Int, busy: Boolean, error: String,
    onSelect: (Int) -> Unit, onStart: () -> Unit
) {
    val tone = pauseTone()
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneIcon(Icons.Outlined.Air, tone, box = 48, glyph = 26)
            Column(Modifier.weight(1f)) {
                Text(t(R.string.quarrel_pause_sheet_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
                Text(t(R.string.quarrel_pause_sheet_sub), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        SectionLabel(t(R.string.quarrel_pause_how_long))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (CouplesTheme.extras.isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow).padding(5.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            minutes.forEach { m -> MinuteOption(m, m == selected, tone, Modifier.weight(1f)) { onSelect(m) } }
        }
        SectionLabel(t(R.string.quarrel_pause_preview_label, partnerName))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(tone.soft).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NewsInitial(myInitial, mine = true, size = 28.dp)
            Text(t(R.string.push_quarrel_pause, myName, selected), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        }
        Text(t(R.string.quarrel_pause_note), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        ErrorLine(error)
        ToneButton(t(R.string.quarrel_pause_start), tone, Icons.Outlined.Air, enabled = selected in minutes, busy = busy, onClick = onStart)
    }
}

/** Der Ring der Auszeit: was noch bleibt, als Bogen von oben im Uhrzeigersinn; in der Mitte die Minuten. Ohne Bewegung, er wächst nur mit der Zeit. */
@Composable
private fun PauseRing(minutesLeft: Int, remaining: Float) {
    val tone = pauseTone()
    val track = if (CouplesTheme.extras.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFECE7F6)
    val desc = tPlural(R.plurals.quarrel_minutes_left, minutesLeft)
    Box(Modifier.size(210.dp).clearAndSetSemantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(210.dp)) {
            val w = 14.dp.toPx()
            val inset = w / 2
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(w))
            if (remaining > 0f) drawArc(tone.ink, -90f, 360f * remaining, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$minutesLeft", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold))
            Text(tPlural(R.plurals.quarrel_minutes_left_label, minutesLeft), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Ein Tipp, was in der Auszeit hilft. */
@Composable
private fun HelpRow(icon: ImageVector, text: String) {
    val tone = pauseTone()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ToneIcon(icon, tone, box = 36, glyph = 20)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

/** Meine laufende Auszeit: Durchatmen, der Ring, was jetzt hilft, und „Ich bin schon so weit“. */
@Composable
internal fun BreathePage(partnerName: String, minutesLeft: Int, remaining: Float, busy: Boolean, error: String, onBack: () -> Unit, onEnd: () -> Unit) {
    val tone = pauseTone()
    PointsPage(title = t(R.string.quarrel_title), onBack = onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t(R.string.quarrel_breathe_title), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
            Text(t(R.string.quarrel_breathe_sub, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
            PauseRing(minutesLeft, remaining)
        }
        SectionLabel(t(R.string.quarrel_helps), Modifier.padding(top = 8.dp))
        HelpRow(Icons.Outlined.Air, t(R.string.quarrel_help_breathe))
        HelpRow(Icons.Outlined.LocalDrink, t(R.string.quarrel_help_move))
        HelpRow(Icons.AutoMirrored.Outlined.Chat, t(R.string.quarrel_help_mind))
        ErrorLine(error)
        OutlinedButton(
            onClick = onEnd, enabled = !busy, shape = CircleShape, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (CouplesTheme.extras.isDark) tone.ink else MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 4.dp)
        ) { Text(t(R.string.quarrel_pause_end), fontWeight = FontWeight.ExtraBold) }
    }
}

/** Ein Chip zum Antippen (mindestens 48 dp hoch); [selected] füllt ihn im Ton. */
@Composable
private fun ToneChip(label: String, selected: Boolean, tone: QuarrelTone, role: Role = Role.Button, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val chosen = t(R.string.quarrel_chosen)
    Surface(
        shape = CircleShape, color = if (selected) tone.strong else scheme.surface, contentColor = if (selected) tone.onStrong else scheme.onSurface,
        border = if (selected) null else BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp).clip(CircleShape).selectable(selected = selected, role = role, onClick = onClick)
            .semantics { if (selected) stateDescription = chosen }
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/** Das Blatt „Versöhnen“: ein eigener Satz (die festen Sätze sind Anfänge zum Antippen), dann an die andere Person schicken. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReconcileSheetContent(
    partnerName: String, text: String, textMax: Int, busy: Boolean, error: String, onText: (String) -> Unit, onSend: () -> Unit
) {
    val tone = reconcileTone()
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToneIcon(Icons.Outlined.FrontHand, tone, box = 48, glyph = 26)
            Column(Modifier.weight(1f)) {
                Text(t(R.string.quarrel_reconcile_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
                Text(t(R.string.quarrel_reconcile_sheet_sub), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(
            value = text, onValueChange = { onText(it.take(textMax)) }, placeholder = { Text(t(R.string.quarrel_reconcile_hint)) },
            shape = RoundedCornerShape(20.dp), minLines = 3, maxLines = 6,
            supportingText = { Text("${QuarrelLogic.length(text)} / $textMax", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) },
            modifier = Modifier.fillMaxWidth()
        )
        SectionLabel(t(R.string.quarrel_starters_label))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuarrelLogic.STARTERS.forEach { id ->
                val s = t(id)
                ToneChip(s, QuarrelLogic.hasStarter(text, s), tone, role = Role.Checkbox) { onText(QuarrelLogic.withStarter(text, s).take(textMax)) }
            }
        }
        ErrorLine(error)
        ToneButton(t(R.string.quarrel_reconcile_send, partnerName), tone, Icons.AutoMirrored.Filled.Send, enabled = QuarrelLogic.clean(text).isNotEmpty(), busy = busy, onClick = onSend)
        Text(t(R.string.quarrel_reconcile_note, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** Ein Satz an mich: groß, darunter die drei festen Antworten (oder meine Antwort, wenn schon geantwortet). */
@Composable
internal fun HandPage(note: ReconcileNote, partnerName: String, partnerInitial: String, busy: Boolean, error: String, onBack: () -> Unit, onReply: (String) -> Unit) {
    val tone = reconcileTone()
    val scheme = MaterialTheme.colorScheme
    PointsPage(title = t(R.string.quarrel_title), onBack = onBack) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(tone.soft).padding(horizontal = 20.dp, vertical = 18.dp).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NewsInitial(partnerInitial, mine = false, size = 28.dp)
                Text(t(R.string.quarrel_hand_from, partnerName), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = scheme.onSurface)
            }
            Text(t(R.string.quarrel_quote, note.text), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
        }
        val reply = QuarrelLogic.replyLabel(note.reply)
        if (reply != null) {
            SectionLabel(t(R.string.quarrel_my_reply))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(scheme.surface).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = tone.ink)
                Text(t(reply), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
            }
            return@PointsPage
        }
        SectionLabel(t(R.string.quarrel_reply_label))
        QuarrelLogic.REPLIES.forEachIndexed { i, key ->
            val label = t(QuarrelLogic.replyLabel(key)!!)
            if (i == 0) ToneButton(label, tone, Icons.Outlined.FavoriteBorder, busy = busy) { onReply(key) }
            else OutlinedButton(
                onClick = { onReply(key) }, enabled = !busy, shape = CircleShape, border = BorderStroke(1.5.dp, scheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (CouplesTheme.extras.isDark) tone.ink else tone.strong),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text(label, fontWeight = FontWeight.ExtraBold) }
        }
        ErrorLine(error)
        Text(t(R.string.quarrel_reply_note, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** „Sanft anfangen“: Gefühl, Grund, Wunsch, daraus ein Satz in Ich-Form. Bleibt auf dem Gerät und wird nie gesendet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GentlePage(
    partnerName: String, feeling: Int?, because: String, wish: String, copied: Boolean,
    onBack: () -> Unit, onFeeling: (Int?) -> Unit, onBecause: (String) -> Unit, onWish: (String) -> Unit, onCopy: (String) -> Unit, onDone: () -> Unit
) {
    val tone = gentleTone()
    val scheme = MaterialTheme.colorScheme
    PointsPage(title = t(R.string.quarrel_gentle_title), onBack = onBack) {
        Text(t(R.string.quarrel_gentle_intro, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        SectionLabel(t(R.string.quarrel_gentle_feel_label))
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuarrelLogic.FEELINGS.forEach { id -> ToneChip(t(id), feeling == id, tone, role = Role.RadioButton) { onFeeling(if (feeling == id) null else id) } }
        }
        SectionLabel(t(R.string.quarrel_gentle_because_label))
        OutlinedTextField(
            value = because, onValueChange = { onBecause(it.take(GENTLE_MAX)) }, placeholder = { Text(t(R.string.quarrel_gentle_because_hint)) },
            shape = RoundedCornerShape(20.dp), minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()
        )
        SectionLabel(t(R.string.quarrel_gentle_wish_label))
        OutlinedTextField(
            value = wish, onValueChange = { onWish(it.take(GENTLE_MAX)) }, placeholder = { Text(t(R.string.quarrel_gentle_wish_hint)) },
            shape = RoundedCornerShape(20.dp), minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()
        )
        val sentence = QuarrelLogic.gentleSentence(feeling?.let { t(it) }, because, wish)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tone.soft).padding(16.dp).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(t(R.string.quarrel_gentle_preview_label).uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = scheme.onSurface)
            if (sentence.isEmpty()) Text(t(R.string.quarrel_gentle_preview_empty), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            else Text(sentence, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onCopy(sentence) }, enabled = sentence.isNotEmpty(), shape = CircleShape, border = BorderStroke(1.5.dp, scheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (CouplesTheme.extras.isDark) tone.ink else tone.strong),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            ) {
                Icon(if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (copied) t(R.string.quarrel_gentle_copied) else t(R.string.quarrel_gentle_copy), fontWeight = FontWeight.ExtraBold)
            }
            ToneButton(t(R.string.quarrel_gentle_done), tone, null, modifier = Modifier.weight(1f), onClick = onDone)
        }
        PrivateLine(t(R.string.quarrel_gentle_private, partnerName))
    }
}

/** Wie lang Grund und Wunsch beim sanften Anfangen sein dürfen (nur auf dem Gerät). */
internal const val GENTLE_MAX = 200
