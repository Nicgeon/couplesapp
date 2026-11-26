package de.nicgeon.couplesapp.points

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Was der Wunschzettel von außen tut; die Seite selbst kennt kein Netz. */
internal class WishesActions(
    val onBack: () -> Unit, val onTab: (Int) -> Unit, val onAdd: (String) -> Unit, val onEdit: (id: String, title: String) -> Unit,
    val onDelete: (String) -> Unit, val onFulfill: (Wish) -> Unit
)

internal const val WISHES_TAB_PARTNER = 0
internal const val WISHES_TAB_MINE = 1

/**
 * Der Wunschzettel (Leitlinie 10): Jede Person schreibt, was sie freuen würde, ohne Preis; die andere erfüllt es, wann es passt, als erledigt oder als
 * Gutschein. Nichts wird gezählt oder verglichen. Reiter „Bens Wünsche“ (erfüllen) und „Meine Wünsche“ (anlegen, ändern, löschen); darunter jeweils, was
 * erfüllt ist. [draft] ist der Text im Feld „Neuer Wunsch“ (der Host hält ihn, damit er nach dem Anlegen leer wird).
 */
@Composable
internal fun WishesPage(
    wishes: WishesOverview, partnerName: String, tab: Int, busy: Boolean, error: String, draft: String, onDraft: (String) -> Unit, actions: WishesActions
) {
    var editing by remember { mutableStateOf<Wish?>(null) }
    PointsPage(title = t(R.string.wishes_title), onBack = actions.onBack) {
        PointsSegments(listOf(t(R.string.wishes_tab_partner, possessive(partnerName)), t(R.string.wishes_tab_mine)), tab, actions.onTab)
        if (tab == WISHES_TAB_PARTNER) PartnerWishes(wishes, partnerName, busy, actions)
        else MyWishes(wishes, partnerName, busy, draft, onDraft, actions) { editing = it }
        ErrorLine(error)
    }
    editing?.let { w ->
        WishEditDialog(w, wishes.titleMax, busy, onSave = { title -> actions.onEdit(w.id, title); editing = null }, onDelete = { actions.onDelete(w.id); editing = null }, onDismiss = { editing = null })
    }
}

@Composable
private fun PartnerWishes(wishes: WishesOverview, partnerName: String, busy: Boolean, actions: WishesActions) {
    Intro(t(R.string.wishes_intro_partner, partnerName))
    if (wishes.partner.isEmpty()) {
        PointsCard(padding = 16) { Text(t(R.string.wishes_empty_partner, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    } else {
        PointsCard(padding = 16) {
            wishes.partner.forEachIndexed { i, w ->
                WishRow(w.title, wishSince(w.createdAt), first = i == 0) {
                    FulfillButton(w.title, enabled = !busy) { actions.onFulfill(w) }
                }
            }
        }
    }
    FulfilledSection(wishes.fulfilled.filter { !it.mine }, partnerName)
    Text(t(R.string.wishes_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyWishes(wishes: WishesOverview, partnerName: String, busy: Boolean, draft: String, onDraft: (String) -> Unit, actions: WishesActions, onEdit: (Wish) -> Unit) {
    val full = wishes.mine.size >= wishes.max
    val clean = cleanText(draft, wishes.titleMax)
    fun add() { if (clean.isNotEmpty() && !busy && !full) actions.onAdd(clean) }
    Intro(t(R.string.wishes_intro_mine, partnerName))
    PointsCard(padding = 16) {
        wishes.mine.forEachIndexed { i, w ->
            WishRow(w.title, wishSince(w.createdAt), first = i == 0) {
                IconButton(onClick = { onEdit(w) }, enabled = !busy) {
                    Icon(Icons.Outlined.Edit, contentDescription = t(R.string.wishes_edit_cd, w.title), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (wishes.mine.isNotEmpty()) Spacer(Modifier.height(10.dp))
        DashedBox {
            Text(t(R.string.wishes_new), style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = draft, onValueChange = { onDraft(it.take(wishes.titleMax * 2)) },
                label = { Text(t(R.string.wishes_field)) }, singleLine = true, enabled = !full,
                supportingText = { Text(t(R.string.points_reason_counter, clean.codePointCount(0, clean.length), wishes.titleMax)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.fillMaxWidth()
            )
            if (full) Text(t(R.string.wishes_full, wishes.max), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TonalIconPill(t(R.string.wishes_add), Icons.Outlined.Add, Modifier.fillMaxWidth(), enabled = clean.isNotEmpty() && !busy && !full) { add() }
        }
    }
    if (!full) {
        Text(t(R.string.wishes_ideas), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WISH_IDEAS.forEach { res -> IdeaChip(t(res)) { onDraft(t(res)) } }
        }
    }
    FulfilledSection(wishes.fulfilled.filter { it.mine }, partnerName)
}

@Composable
private fun Intro(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

/** Eine Zeile mit Titel, „seit …“ und rechts der Taste (erfüllen oder ändern). */
@Composable
private fun WishRow(title: String, sub: String, first: Boolean, trailing: @Composable () -> Unit) {
    if (!first) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/** „Erfüllen“ mit Herz, die volle Taste in der Zeile, mindestens 48 dp hoch. */
@Composable
private fun FulfillButton(title: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = t(R.string.wishes_fulfill_cd, title) }.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(t(R.string.wishes_fulfill), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/** Was erfüllt ist: auf „Bens Wünsche“ die, die ich ihm erfüllt habe, auf „Meine Wünsche“ die, die er mir erfüllt hat. */
@Composable
private fun FulfilledSection(list: List<Wish>, partnerName: String) {
    if (list.isEmpty()) return
    SectionTitle(t(R.string.wishes_fulfilled_title))
    PointsCard(padding = 16) {
        val extras = CouplesTheme.extras
        list.forEachIndexed { i, w ->
            WishRow(w.title, w.fulfilledLine(partnerName), first = i == 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = extras.sage, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(t(R.string.wishes_fulfilled_mark), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = extras.sage)
                }
            }
        }
    }
}

/** Die gestrichelte Fläche für einen neuen Wunsch. */
@Composable
private fun DashedBox(content: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outline
    Column(
        Modifier.fillMaxWidth().drawBehind {
            val r = 16.dp.toPx()
            drawRoundRect(
                color = line, cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
            )
        }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) { content() }
}

/** Eine Idee als Pille: ein Tipp setzt sie ins Feld. */
@Composable
private fun IdeaChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = t(R.string.wishes_idea_cd, label) }.clickable(role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Den eigenen Wunsch ändern oder löschen. */
@Composable
private fun WishEditDialog(wish: Wish, max: Int, busy: Boolean, onSave: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(wish.id) { mutableStateOf(wish.title) }
    val clean = cleanText(text, max)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t(R.string.wishes_edit_title)) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(max * 2) }, singleLine = true,
                supportingText = { Text(t(R.string.points_reason_counter, clean.codePointCount(0, clean.length), max)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (clean.isNotEmpty()) onSave(clean) }),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onSave(clean) }, enabled = clean.isNotEmpty() && !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.wishes_save)) } },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.wishes_delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) }
            }
        }
    )
}

// ---------------------------------------------------------------------------------------------------------------- Blatt „Wunsch erfüllen“

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FulfillSheet(wish: Wish, partnerName: String, busy: Boolean, error: String, onFulfill: (voucher: Boolean) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        FulfillSheetContent(wish, partnerName, busy, error, onFulfill, onDismiss)
    }
}

/** „Bens Wunsch: Frühstück ans Bett. Wie möchtest du ihn erfüllen?“ – erledigt (Ben bekommt eine kleine Meldung) oder als Gutschein bei BonBon. */
@Composable
internal fun FulfillSheetContent(wish: Wish, partnerName: String, busy: Boolean, error: String, onFulfill: (voucher: Boolean) -> Unit, onDismiss: () -> Unit) {
    val extras = CouplesTheme.extras
    var voucher by rememberSaveable(wish.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Outlined.FavoriteBorder, extras.rose, size = 44)
            Column(Modifier.weight(1f)) {
                Text(t(R.string.wishes_sheet_kicker, possessive(partnerName)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(wish.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            }
        }
        Text(t(R.string.wishes_sheet_how), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WayOption(Icons.Outlined.Check, t(R.string.wishes_way_done), t(R.string.wishes_way_done_sub, partnerName), selected = !voucher) { voucher = false }
            WayOption(Icons.Outlined.ConfirmationNumber, t(R.string.wishes_way_voucher), t(R.string.wishes_way_voucher_sub, partnerName), selected = voucher) { voucher = true }
        }
        ErrorLine(error)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalIconPill(t(R.string.common_abbrechen), Icons.AutoMirrored.Outlined.ArrowBack, Modifier.weight(1f)) { onDismiss() }
            FilledPill(t(R.string.wishes_fulfill), Icons.Outlined.FavoriteBorder, Modifier.weight(1f), enabled = !busy) { onFulfill(voucher) }
        }
    }
}

/** Eine Wahl im Blatt: gewählt mit Rand in Violett und leichter Tönung. */
@Composable
private fun WayOption(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) soft(scheme.primary) else scheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.5.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, contentDescription = null, tint = if (selected) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
                Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}
