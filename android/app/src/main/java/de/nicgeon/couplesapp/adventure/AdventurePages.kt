package de.nicgeon.couplesapp.adventure

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.core.ui.EqualTiles
import de.nicgeon.couplesapp.dreams.SheetColumn
import de.nicgeon.couplesapp.dreams.Step
import de.nicgeon.couplesapp.dreams.StepState
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.FilledPill
import de.nicgeon.couplesapp.points.PointsCard
import de.nicgeon.couplesapp.points.PointsPage
import de.nicgeon.couplesapp.points.SectionTitle
import de.nicgeon.couplesapp.points.TonalIconPill
import de.nicgeon.couplesapp.points.soft
import java.time.LocalDate

/** Was die Seite von außen tut; sie selbst kennt kein Netz. */
internal class AdventureActions(
    val onBack: () -> Unit, val onOpenCard: (HandCard) -> Unit, val onPropose: (HandCard) -> Unit, val onSave: (HandCard) -> Unit,
    val onOpen: (Adventure) -> Unit, val onAccept: (Adventure) -> Unit, val onDecline: (Adventure) -> Unit, val onPass: () -> Unit, val onOwn: () -> Unit
)

@Composable
private fun Intro(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))

@Composable
private fun SectionWithNote(title: String, note: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp), modifier = Modifier.weight(1f).semantics { heading() })
        if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Dauer und Kosten als zwei ruhige Kennzeichen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MetaChips(duration: String, cost: String) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(Icons.Outlined.Schedule to t(AdventureLogic.durationLabel(duration)), Icons.Outlined.Euro to t(AdventureLogic.costLabel(cost))).forEach { (icon, label) ->
            Row(
                Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.background).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Der Stand als Kennzeichen (geplant Honig, erlebt Salbei, Vorschlag Rosé, sonst Flieder). */
@Composable
internal fun AdventureChip(status: String, text: String, proposedByMe: Boolean = true) {
    val e = CouplesTheme.extras
    val scheme = MaterialTheme.colorScheme
    val (bg, icon) = when {
        status == "lived" -> soft(e.sage) to Icons.Outlined.Check
        status == "accepted" -> soft(e.honey) to Icons.Outlined.Event
        status == "proposed" && !proposedByMe -> soft(e.rose) to null
        status == "saved" -> scheme.background to Icons.Outlined.Bookmark
        else -> scheme.primaryContainer to null
    }
    Row(Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)) }
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
    }
}

/** Die erste Karte des Zeitraums groß: Kopf, Titel, Satz, Dauer und Kosten, „Ben vorschlagen“ und Merken (oder der Stand, wenn sie schon läuft). */
@Composable
private fun BigCard(card: HandCard, partnerName: String, today: LocalDate, busy: Boolean, actions: AdventureActions) {
    val scheme = MaterialTheme.colorScheme
    val tilt = if (LocalCouplesUi.current.reduceMotion) 0f else -0.6f
    Surface(
        shape = RoundedCornerShape(22.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().rotate(tilt)
    ) {
        Column {
            CardHead(card.category, 86.dp)
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(card.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 22.sp))
                Text(card.line, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                MetaChips(card.duration, card.cost)
                HandActions(card, partnerName, busy, actions)
            }
        }
    }
}

/** Vorschlagen und Merken einer Karte; läuft sie schon, ihr Stand (tippen öffnet sie). */
@Composable
private fun HandActions(card: HandCard, partnerName: String, busy: Boolean, actions: AdventureActions) {
    when (card.status) {
        null, "saved" -> Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledPill(t(R.string.adventure_propose, partnerName), Icons.AutoMirrored.Filled.Send, Modifier.weight(1f), enabled = !busy) { actions.onPropose(card) }
            val saved = card.status == "saved"
            val label = t(if (saved) R.string.adventure_unsave else R.string.adventure_save)
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(enabled = !busy, role = Role.Switch, onClickLabel = label) { actions.onSave(card) }
                    .semantics { contentDescription = t(R.string.adventure_save) + if (saved) ", " + t(R.string.adventure_saved) else "" },
                contentAlignment = Alignment.Center
            ) { Icon(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        }
        else -> AdventureChip(card.status, stateOfHand(card.status, partnerName))
    }
}

@Composable
private fun stateOfHand(status: String, partnerName: String): String = when (status) {
    "proposed" -> t(R.string.adventure_state_proposed_plain)
    "accepted" -> t(R.string.adventure_state_accepted)
    "lived" -> t(R.string.adventure_state_lived_plain)
    else -> t(R.string.adventure_state_saved)
}

/** Eine der kleineren Karten: Kopf, Titel, Dauer und Kosten; tippen öffnet sie groß. */
@Composable
private fun SmallCard(card: HandCard, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = card.title + ", " + t(AdventureLogic.categoryLabel(card.category)) }
    ) {
        Column {
            CardHead(card.category, 60.dp)
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(card.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(t(AdventureLogic.durationLabel(card.duration)) + " · " + t(AdventureLogic.costLabel(card.cost)), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                card.status?.let { AdventureChip(it, stateOfHand(it, "")) }
            }
        }
    }
}

/** Eine Zeile für ein laufendes oder erlebtes Abenteuer: Art, Titel, Stand, wer es angelegt hat. */
@Composable
internal fun AdventureRow(a: Adventure, partnerName: String, today: LocalDate, first: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val state = AdventureLogic.stateLine(a, partnerName, today)
    Column {
        if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp)
                .semantics(mergeDescendants = true) { contentDescription = a.title + ", " + state },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryBadge(a.category)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(a.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 15.5.sp))
                AdventureChip(a.status, state, a.proposedByMe)
            }
        }
    }
}

/** Ein Vorschlag der anderen Person: die Karte, „Bin dabei“ und „Lieber ein anderes“. */
@Composable
private fun ProposalCard(a: Adventure, partnerName: String, busy: Boolean, actions: AdventureActions) {
    val e = CouplesTheme.extras
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(26.dp), color = soft(e.rose), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t(R.string.adventure_proposal_title, partnerName), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
            Surface(shape = RoundedCornerShape(20.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant)) {
                Column {
                    CardHead(a.category, 70.dp)
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                        if (a.line.isNotEmpty()) Text(a.line, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        MetaChips(a.duration, a.cost)
                    }
                }
            }
            FilledPill(t(R.string.adventure_accept), Icons.Outlined.Check, Modifier.fillMaxWidth(), enabled = !busy) { actions.onAccept(a) }
            TextButton(onClick = { actions.onDecline(a) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(t(R.string.adventure_decline), fontWeight = FontWeight.Bold)
            }
            Text(t(R.string.adventure_decline_note), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/**
 * Die Abenteuer-Seite: Vorschläge an mich oben, die Karten des Zeitraums (die erste groß), „Euer nächstes Abenteuer“, Gemerktes, der Weg zum Pass und
 * „Eigene Karte“.
 */
@Composable
internal fun AdventurePage(o: AdventuresOverview, partnerName: String, today: LocalDate, busy: Boolean, error: String, actions: AdventureActions) {
    PointsPage(title = t(R.string.adventure_title), onBack = actions.onBack) {
        Intro(t(R.string.adventure_intro))
        AdventureLogic.waitingForMe(o).forEach { ProposalCard(it, partnerName, busy, actions) }
        if (o.hand.isNotEmpty()) {
            SectionWithNote(t(R.string.adventure_cards), AdventureLogic.nextCardsLine(o.nextCycle, today))
            BigCard(o.hand.first(), partnerName, today, busy, actions)
            val rest = o.hand.drop(1)
            if (rest.isNotEmpty()) EqualTiles { rest.forEach { c -> SmallCard(c) { actions.onOpenCard(c) } } }
        }
        val upcoming = AdventureLogic.upcoming(o)
        if (upcoming.isNotEmpty()) {
            SectionTitle(t(R.string.adventure_next_title))
            PointsCard(padding = 14) { upcoming.forEachIndexed { i, a -> AdventureRow(a, partnerName, today, i == 0) { actions.onOpen(a) } } }
        }
        val saved = AdventureLogic.saved(o)
        if (saved.isNotEmpty()) {
            SectionWithNote(t(R.string.adventure_saved_title), "${saved.size}")
            PointsCard(padding = 14) { saved.forEachIndexed { i, a -> AdventureRow(a, partnerName, today, i == 0) { actions.onOpen(a) } } }
        }
        Surface(
            shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = actions.onPass)
        ) {
            Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Backpack, contentDescription = null, modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.adventure_pass), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
                    Text(AdventureLogic.passLine(o), style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
            }
        }
        TonalIconPill(t(R.string.adventure_own), Icons.Outlined.Add, Modifier.fillMaxWidth(), enabled = !busy && o.active.size < o.max, onClick = actions.onOwn)
        ErrorLine(error)
    }
}

// ---------------------------------------------------------------------------------------------------------------- Blätter

/** Eine Karte groß: Kopf, Titel, Satz, Dauer und Kosten, Hinweis, „Ben vorschlagen“ und Merken (oder ihr Stand). */
@Composable
internal fun CardSheetContent(card: HandCard, partnerName: String, busy: Boolean, error: String, onPropose: () -> Unit, onSave: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SheetColumn {
        Surface(shape = RoundedCornerShape(22.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant)) {
            Column {
                CardHead(card.category, 140.dp, big = true)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(card.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold))
                    Text(card.line, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    MetaChips(card.duration, card.cost)
                }
            }
        }
        when (card.status) {
            null, "saved" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    Text(t(R.string.adventure_sheet_hint, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                ErrorLine(error)
                FilledPill(t(R.string.adventure_propose, partnerName), Icons.AutoMirrored.Filled.Send, Modifier.fillMaxWidth(), enabled = !busy, onClick = onPropose)
                TonalIconPill(
                    t(if (card.status == "saved") R.string.adventure_unsave else R.string.adventure_save),
                    if (card.status == "saved") Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, Modifier.fillMaxWidth(), enabled = !busy, onClick = onSave
                )
            }
            else -> AdventureChip(card.status, stateOfHand(card.status, partnerName))
        }
    }
}

/** Was das Blatt eines Abenteuers tut. */
internal class AdventureSheetActions(
    val onPropose: () -> Unit, val onAccept: () -> Unit, val onDrop: () -> Unit, val onPlan: () -> Unit, val onLived: () -> Unit,
    val onReopen: () -> Unit, val onEdit: () -> Unit
)

/** Ein Abenteuer: Art, Titel, Satz; je nach Stand die Schritte (dabei, Termin, erlebt) und die passenden Knöpfe. */
@Composable
internal fun AdventureSheetContent(a: Adventure, partnerName: String, today: LocalDate, points: Int, busy: Boolean, error: String, actions: AdventureSheetActions) {
    val scheme = MaterialTheme.colorScheme
    SheetColumn {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryBadge(a.category, 48.dp)
            Column(Modifier.weight(1f)) {
                Text(a.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
                Text(
                    t(AdventureLogic.categoryLabel(a.category)) + " · " + t(AdventureLogic.durationLabel(a.duration)) + " · " + t(AdventureLogic.costLabel(a.cost)),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
                )
            }
        }
        if (a.line.isNotEmpty()) Text(a.line, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        when (a.status) {
            "saved" -> {
                AdventureChip("saved", t(R.string.adventure_state_saved))
                ErrorLine(error)
                FilledPill(t(R.string.adventure_propose, partnerName), Icons.AutoMirrored.Filled.Send, Modifier.fillMaxWidth(), enabled = !busy, onClick = actions.onPropose)
                if (a.own) TonalIconPill(t(R.string.adventure_edit), Icons.Outlined.Edit, Modifier.fillMaxWidth(), enabled = !busy, onClick = actions.onEdit)
                TextButton(onClick = actions.onDrop, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(t(if (a.own) R.string.adventure_delete else R.string.adventure_unsave), fontWeight = FontWeight.Bold)
                }
            }
            "proposed" -> if (a.proposedByMe) {
                AdventureChip("proposed", t(R.string.adventure_state_waiting, partnerName))
                ErrorLine(error)
                TextButton(onClick = actions.onDrop, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.adventure_withdraw), fontWeight = FontWeight.Bold) }
            } else {
                AdventureChip("proposed", t(R.string.adventure_state_proposed, partnerName), proposedByMe = false)
                ErrorLine(error)
                FilledPill(t(R.string.adventure_accept), Icons.Outlined.Check, Modifier.fillMaxWidth(), enabled = !busy, onClick = actions.onAccept)
                TextButton(onClick = actions.onDrop, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.adventure_decline), fontWeight = FontWeight.Bold) }
            }
            "accepted" -> {
                val plan = AdventureLogic.planLine(a, today)
                Column {
                    Step(t(R.string.adventure_step_in), t(R.string.adventure_state_accepted), StepState.DONE)
                    Step(t(R.string.adventure_step_date), plan?.let { t(R.string.adventure_step_date_set, it) } ?: t(R.string.adventure_step_date_none), if (plan != null) StepState.DONE else StepState.NOW)
                    Step(t(R.string.adventure_step_lived), t(R.string.adventure_step_lived_sub, points), if (plan != null) StepState.NOW else StepState.TODO, last = true)
                }
                ErrorLine(error)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledPill(t(R.string.adventure_lived_btn), Icons.Outlined.CameraAlt, Modifier.weight(1f), enabled = !busy, onClick = actions.onLived)
                    TonalIconPill(t(if (plan != null) R.string.adventure_replan else R.string.adventure_plan), Icons.Outlined.Event, Modifier.weight(1f), enabled = !busy, onClick = actions.onPlan)
                }
                TextButton(onClick = actions.onDrop, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.adventure_drop), fontWeight = FontWeight.Bold) }
            }
            "lived" -> {
                AdventureChip("lived", AdventureLogic.stateLine(a, partnerName, today))
                ErrorLine(error)
                TonalIconPill(t(R.string.adventure_lived_edit), Icons.Outlined.CameraAlt, Modifier.fillMaxWidth(), enabled = !busy, onClick = actions.onLived)
                TextButton(onClick = actions.onReopen, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.adventure_reopen), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** Eine eigene Karte anlegen ([initial] null) oder ändern: Text, Art, Dauer, Kosten; neu gleich vorschlagen oder merken. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OwnCardContent(
    initial: Adventure?, titleMax: Int, partnerName: String, busy: Boolean, error: String,
    onSave: (title: String, category: String, duration: String, cost: String, propose: Boolean) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(initial?.category ?: "outdoor") }
    var duration by rememberSaveable { mutableStateOf(initial?.duration ?: "short") }
    var cost by rememberSaveable { mutableStateOf(initial?.cost ?: "free") }
    val ok = title.isNotBlank() && title.trim().length <= titleMax
    SheetColumn {
        Text(t(if (initial == null) R.string.adventure_own else R.string.adventure_edit), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
        OutlinedTextField(
            value = title, onValueChange = { title = it.take(titleMax) }, label = { Text(t(R.string.adventure_own_label)) }, singleLine = true,
            supportingText = { Text("${title.length} / $titleMax") }, modifier = Modifier.fillMaxWidth()
        )
        ChoiceGroup(t(R.string.adventure_kind), AdventureLogic.CATEGORIES.map { it to t(AdventureLogic.categoryLabel(it)) }, category) { category = it }
        ChoiceGroup(t(R.string.adventure_duration), AdventureLogic.DURATIONS.map { it to t(AdventureLogic.durationLabel(it)) }, duration) { duration = it }
        ChoiceGroup(t(R.string.adventure_cost), AdventureLogic.COSTS.map { it to t(AdventureLogic.costLabel(it)) }, cost) { cost = it }
        ErrorLine(error)
        if (initial == null) {
            FilledPill(t(R.string.adventure_propose, partnerName), Icons.AutoMirrored.Filled.Send, Modifier.fillMaxWidth(), enabled = ok && !busy) { onSave(title.trim(), category, duration, cost, true) }
            TonalIconPill(t(R.string.adventure_save), Icons.Outlined.BookmarkBorder, Modifier.fillMaxWidth(), enabled = ok && !busy) { onSave(title.trim(), category, duration, cost, false) }
        } else {
            FilledPill(t(R.string.adventure_store), Icons.Outlined.Check, Modifier.fillMaxWidth(), enabled = ok && !busy) { onSave(title.trim(), category, duration, cost, false) }
        }
        Text(t(R.string.adventure_own_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceGroup(label: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (key, text) ->
            val on = key == selected
            Surface(
                shape = CircleShape, color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.heightIn(min = 48.dp).selectable(selected = on, role = Role.RadioButton) { onSelect(key) }
            ) {
                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Pass

private val passHand = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))

/** Der Abenteuer-Pass: Zahl, Stempel je Art (nur voller, nie leerer), erlebte als Polaroids und Zeilen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PassPage(o: AdventuresOverview, partnerName: String, today: LocalDate, photo: @Composable (String, Modifier) -> Unit, onOpen: (Adventure) -> Unit, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PointsPage(title = t(R.string.adventure_pass_title), onBack = onBack) {
        Intro(t(R.string.adventure_pass_intro))
        PointsCard(padding = 18) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${o.livedTotal}", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold), color = scheme.primary)
                Text(t(R.string.adventure_pass_count_label), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(bottom = 6.dp))
            }
            FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 3) {
                AdventureLogic.stamps(o).forEach { (cat, n) ->
                    val name = t(AdventureLogic.categoryLabel(cat))
                    Column(
                        Modifier.width(96.dp).semantics(mergeDescendants = true) { contentDescription = t(R.string.adventure_stamp_cd, name, n) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Stamp(cat, n)
                        Text(name, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurfaceVariant, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        if (o.lived.isEmpty()) {
            Text(t(R.string.adventure_pass_empty), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        } else {
            SectionWithNote(t(R.string.adventure_lived_section), t(R.string.adventure_newest_first))
            val withPhoto = o.lived.filter { it.photoId != null }.take(6)
            if (withPhoto.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    withPhoto.forEachIndexed { i, a -> PassPolaroid(a, if (i % 2 == 0) -2f else 1.5f, partnerName, today, photo) { onOpen(a) } }
                }
            }
            PointsCard(padding = 14) { o.lived.forEachIndexed { i, a -> AdventureRow(a, partnerName, today, i == 0) { onOpen(a) } } }
        }
    }
}

@Composable
private fun PassPolaroid(a: Adventure, tilt: Float, partnerName: String, today: LocalDate, photo: @Composable (String, Modifier) -> Unit, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.width(118.dp).rotate(if (LocalCouplesUi.current.reduceMotion) 0f else tilt)
            .semantics(mergeDescendants = true) { contentDescription = a.title + ", " + AdventureLogic.stateLine(a, partnerName, today) }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(Modifier.padding(6.dp)) {
            a.photoId?.let { photo(it, Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(8.dp))) }
            Text(a.title, fontFamily = passHand, fontSize = 19.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp, start = 2.dp))
            Text(AdventureLogic.stateLine(a, partnerName, today), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
        }
    }
}
