package de.nicgeon.couplesapp.thanks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.dreams.SheetColumn
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.FilledPill
import de.nicgeon.couplesapp.points.PointsPage
import de.nicgeon.couplesapp.points.TonalIconPill
import de.nicgeon.couplesapp.points.soft

/** Zettelschrift wie im Brief der Woche. */
internal val NoteHand = FontFamily(Font(R.font.caveat_medium, FontWeight.Medium), Font(R.font.caveat_bold, FontWeight.Bold))

/** Was die Seite von außen tut; sie selbst kennt kein Netz. */
internal class ThanksActions(
    val onBack: () -> Unit, val onUnfold: (ThanksNote) -> Unit, val onWrite: () -> Unit, val onDraw: () -> Unit,
    val onHeart: (ThanksNote) -> Unit, val onWithdraw: (ThanksNote) -> Unit
)

/** Rosé für Herzen (im Dunkeln heller, damit es auf dem gedämpften Papier trägt). */
@Composable
private fun heartColor(): Color = if (CouplesTheme.extras.isDark) Color(0xFFF28BA8) else Color(0xFFD9547E)

/** Der kleine Kreis mit dem Anfangsbuchstaben: Honig für die andere Person, Violett für mich. */
@Composable
private fun Initial(letter: String, mine: Boolean) {
    val bg = if (mine) MaterialTheme.colorScheme.primary else CouplesTheme.extras.honey
    Box(Modifier.size(22.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(letter.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 11.sp))
    }
}

/** Herz mit kurzem Text in Rosé (Stand, keine Schaltfläche). */
@Composable
private fun HeartLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Filled.Favorite, contentDescription = null, tint = heartColor(), modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = heartColor())
    }
}

/** Ein Blatt Papier mit leichter Neigung (bei „Bewegung reduzieren“ gerade). */
@Composable
private fun Paper(color: String, tilt: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = CouplesTheme.extras.isDark
    val angle = if (LocalCouplesUi.current.reduceMotion) 0f else tilt
    Surface(
        shape = RoundedCornerShape(14.dp), color = paperColor(color, dark), contentColor = paperInk(dark),
        modifier = modifier.fillMaxWidth().rotate(angle)
    ) { content() }
}

/**
 * Ein Zettel im Glas: Text in Zettelschrift, darunter wer und wann; rechts der Stand. Bei Zetteln an mich das Herz (oder „Herz zurück“, wenn
 * es schon geschickt ist), bei meinen „hat sich gefreut“, „Aufgefaltet“ oder, solange er noch gefaltet ist, „Zurücknehmen“.
 */
@Composable
internal fun NoteCard(n: ThanksNote, partnerName: String, myInitial: String, day: String, tilt: Float, busy: Boolean, actions: ThanksActions) {
    Paper(n.color, tilt) {
        Column(Modifier.padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 8.dp)) {
            Text(n.text, style = TextStyle(fontFamily = NoteHand, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 26.sp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Initial(if (n.mine) myInitial else partnerName, n.mine)
                val withdraw = ThanksLogic.canWithdraw(n)
                Text(
                    // solange der eigene Zettel gefaltet ist, steht das hier (rechts steht dann „Zurücknehmen“)
                    listOf(ThanksLogic.fromLine(n.mine, partnerName), day, if (withdraw) t(R.string.thanks_in_jar) else "").filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f)
                )
                when {
                    !n.mine && n.heart -> HeartLine(t(R.string.thanks_heart_sent))
                    !n.mine -> Surface(
                        onClick = { actions.onHeart(n) }, enabled = !busy, shape = CircleShape, color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = t(R.string.thanks_heart) }
                    ) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = heartColor(), modifier = Modifier.size(22.dp)) }
                    }
                    n.heart -> HeartLine(t(R.string.thanks_partner_glad, partnerName))
                    withdraw -> TextButton(onClick = { actions.onWithdraw(n) }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(t(R.string.thanks_withdraw), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                    }
                    else -> Text(t(R.string.thanks_unfolded), style = MaterialTheme.typography.labelMedium, color = LocalContentColor.current.copy(alpha = 0.7f), modifier = Modifier.padding(end = 4.dp))
                }
            }
        }
    }
}

/** Ein Zettel der Woche (Wochengespräch, Brief): wie im Glas, aber nur zum Lesen. */
@Composable
internal fun WeekNoteCard(w: WeekThanks, partnerName: String, myInitial: String, day: String, tilt: Float) {
    Paper(w.color, tilt) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)) {
            Text(w.text, style = TextStyle(fontFamily = NoteHand, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 24.sp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Initial(if (w.mine) myInitial else partnerName, w.mine)
                Text(
                    listOf(ThanksLogic.fromLine(w.mine, partnerName), day).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f)
                )
                if (w.heart) HeartLine(if (w.mine) t(R.string.thanks_partner_glad, partnerName) else t(R.string.thanks_heart_sent))
            }
        }
    }
}

/** „Eure Zettel dieser Woche“ im Wochengespräch, wenn die Briefe offen sind: die Zettel der Woche, ältere zuerst, mit dem kurzen Wochentag. */
@Composable
internal fun WeekThanksSection(notes: List<WeekThanks>, partnerName: String, myInitial: String) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp, end = 4.dp)) {
        Text(
            t(R.string.thanks_week_title), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp),
            modifier = Modifier.semantics { heading() }
        )
        Text(t(R.string.thanks_week_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    notes.forEachIndexed { i, w -> WeekNoteCard(w, partnerName, myInitial, ThanksLogic.weekDay(w.day), TILTS[i % TILTS.size]) }
}

/** Neigungen der Zettel in der Liste, der Reihe nach. */
private val TILTS = listOf(-0.8f, 0.6f, -0.4f, 0.5f, -0.6f)

/** Ein neuer, noch gefalteter Zettel an mich: Kärtchen in Rosé mit „Auffalten“. */
@Composable
private fun UnreadCard(n: ThanksNote, partnerName: String, day: String, busy: Boolean, onUnfold: () -> Unit) {
    val e = CouplesTheme.extras
    Surface(shape = RoundedCornerShape(22.dp), color = soft(e.rose).compositeOverSurface(), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val angle = if (LocalCouplesUi.current.reduceMotion) 0f else -6f
            Box(Modifier.size(44.dp).rotate(angle).clip(RoundedCornerShape(14.dp)).background(paperColor("honey", e.isDark)), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.StickyNote2, contentDescription = null, tint = e.honey, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(t(R.string.thanks_new_from, partnerName), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp))
                if (day.isNotEmpty()) Text(day, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                onClick = onUnfold, enabled = !busy, shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Text(t(R.string.thanks_unfold), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                }
            }
        }
    }
}

/** Eine durchscheinende Tönung auf der Fläche der Seite (damit sie im Dunkeln nicht ins Schwarze fällt). */
@Composable
private fun Color.compositeOverSurface(): Color = compositeOver(MaterialTheme.colorScheme.surface)

/**
 * Das Glas (rein, ohne Netz): großes Glas mit so vielen Zetteln, wie darin liegen, ein Satz dazu, neue Zettel an mich zum Auffalten, „Einen Zettel
 * schreiben“, „Einen Zettel ziehen“ (ab zwei Zetteln zum Wiederlesen) und „Aus dem Glas“ mit allen Zetteln beider, neueste zuerst. Nirgends eine Zahl.
 */
@Composable
internal fun ThanksPage(
    o: ThanksOverview, partnerName: String, myInitial: String, dayOf: (String) -> String, busy: Boolean, error: String, actions: ThanksActions
) {
    PointsPage(title = t(R.string.thanks_title), onBack = actions.onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            JarArt(ThanksLogic.papers(o), t(R.string.thanks_jar_desc), 150.dp)
            Text(
                t(R.string.thanks_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 20.dp, end = 20.dp)
            )
        }
        ThanksLogic.unreadForMe(o).forEach { n -> UnreadCard(n, partnerName, dayOf(n.createdAt), busy) { actions.onUnfold(n) } }
        if (ThanksLogic.canWrite(o)) FilledPill(t(R.string.thanks_write), Icons.Outlined.Edit, Modifier.fillMaxWidth(), enabled = !busy) { actions.onWrite() }
        else Text(t(R.string.thanks_day_full), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        if (ThanksLogic.canDraw(o)) TonalIconPill(t(R.string.thanks_draw), Icons.Outlined.Casino, Modifier.fillMaxWidth(), enabled = !busy) { actions.onDraw() }
        ErrorLine(error)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                t(R.string.thanks_from_jar), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp),
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            Text(t(R.string.adventure_newest_first), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val shown = ThanksLogic.inJar(o)
        if (shown.isEmpty()) Text(
            t(R.string.thanks_empty, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        shown.forEachIndexed { i, n -> NoteCard(n, partnerName, myInitial, dayOf(n.createdAt), TILTS[i % TILTS.size], busy, actions) }
        Spacer(Modifier.height(8.dp))
    }
}

/** Ein Zettel groß, mit der Falzlinie in der Mitte (Auffalten und Ziehen). */
@Composable
private fun BigNote(text: String, color: String, from: String, initial: String, mine: Boolean) {
    val dark = CouplesTheme.extras.isDark
    val angle = if (LocalCouplesUi.current.reduceMotion) 0f else -1f
    Surface(shape = RoundedCornerShape(16.dp), color = paperColor(color, dark), contentColor = paperInk(dark), modifier = Modifier.fillMaxWidth().rotate(angle)) {
        Box {
            Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.5.dp).background(Color.Black.copy(alpha = if (dark) 0.18f else 0.08f)))
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 20.dp)) {
                Text(text, style = TextStyle(fontFamily = NoteHand, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp))
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Initial(initial, mine)
                    Text(from, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/** Ein aufgefalteter Zettel an mich: groß, darunter „Herz zurück“ (oder der Stand, wenn es schon geschickt ist). */
@Composable
internal fun UnfoldContent(n: ThanksNote, partnerName: String, day: String, busy: Boolean, error: String, onHeart: () -> Unit) {
    SheetColumn {
        BigNote(n.text, n.color, listOf(t(R.string.thanks_from, partnerName), day).filter { it.isNotEmpty() }.joinToString(" · "), partnerName, false)
        if (n.heart) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) { HeartLine(t(R.string.thanks_heart_sent)) }
        else FilledPill(t(R.string.thanks_heart_send), Icons.Filled.Favorite, Modifier.fillMaxWidth(), enabled = !busy) { onHeart() }
        ErrorLine(error)
        Text(
            t(R.string.thanks_heart_note, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Ein gezogener Zettel zum Wiederlesen, mit „Noch einen ziehen“. */
@Composable
internal fun DrawContent(n: ThanksNote, partnerName: String, myInitial: String, day: String, canAgain: Boolean, onAgain: () -> Unit) {
    SheetColumn {
        Text(t(R.string.thanks_drawn_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
        BigNote(
            n.text, n.color, listOf(ThanksLogic.fromLine(n.mine, partnerName), day).filter { it.isNotEmpty() }.joinToString(" · "),
            if (n.mine) myInitial else partnerName, n.mine
        )
        if (canAgain) TonalIconPill(t(R.string.thanks_draw_again), Icons.Outlined.Casino, Modifier.fillMaxWidth()) { onAgain() }
    }
}

/** Der Name einer Papierfarbe (Bildschirmleser). */
internal fun colorName(c: String): String = t(
    when (c) {
        "rose" -> R.string.thanks_color_rose
        "sage" -> R.string.thanks_color_sage
        "sky" -> R.string.thanks_color_sky
        "lilac" -> R.string.thanks_color_lilac
        else -> R.string.thanks_color_honey
    }
)

/**
 * „Danke sagen“: Zettel in Zettelschrift auf dem gewählten Papier mit Zeichenzähler, fünf Papierfarben, drei Anfänge zum Antippen und „Ins Glas
 * legen“. Der Hinweis darunter sagt, dass die Meldung den Text nie enthält.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WriteContent(textMax: Int, partnerName: String, busy: Boolean, error: String, initialText: String = "", initialColor: String = "honey", onSend: (String, String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    val dark = CouplesTheme.extras.isDark
    val scheme = MaterialTheme.colorScheme
    val label = t(R.string.thanks_write_label, partnerName)
    SheetColumn {
        Text(t(R.string.thanks_write_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
        Surface(
            shape = RoundedCornerShape(16.dp), color = paperColor(color, dark), contentColor = paperInk(dark), border = BorderStroke(2.dp, scheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 12.dp)) {
                val style = TextStyle(fontFamily = NoteHand, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 31.sp, color = paperInk(dark))
                BasicTextField(
                    value = text, onValueChange = { text = it.take(textMax) }, textStyle = style, cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).semantics { contentDescription = label },
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty()) Text(t(R.string.thanks_write_hint), style = style.copy(color = paperInk(dark).copy(alpha = 0.45f)))
                            inner()
                        }
                    }
                )
                Text(
                    "${text.length} / $textMax", style = MaterialTheme.typography.labelSmall, color = paperInk(dark).copy(alpha = 0.7f),
                    textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Text(t(R.string.thanks_paper), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.onSurfaceVariant)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ThanksLogic.COLORS.forEach { c ->
                val on = c == color
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(paperColor(c, dark))
                        .border(if (on) 3.dp else 1.5.dp, if (on) scheme.primary else scheme.outlineVariant, CircleShape)
                        .selectable(selected = on, role = Role.RadioButton) { color = c }
                        .semantics { contentDescription = t(R.string.thanks_paper_color, colorName(c)) }
                )
            }
        }
        Text(t(R.string.thanks_ideas), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ThanksLogic.IDEAS.forEach { id ->
                val idea = t(id)
                Surface(
                    onClick = { text = ThanksLogic.ideaStart(idea).take(textMax) }, shape = CircleShape, color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(idea, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
        FilledPill(t(R.string.thanks_send), Icons.AutoMirrored.Outlined.StickyNote2, Modifier.fillMaxWidth(), enabled = !busy && text.isNotBlank()) { onSend(text.trim(), color) }
        ErrorLine(error)
        Text(t(R.string.thanks_send_note, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Spacer(Modifier.width(1.dp))
    }
}
