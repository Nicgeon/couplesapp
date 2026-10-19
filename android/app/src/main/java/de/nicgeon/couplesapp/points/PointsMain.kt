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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Was die Punkte-Seite von außen tut; die Seite selbst kennt weder Netz noch Navigation. */
internal class PointsActions(
    val onBack: () -> Unit, val onGive: () -> Unit, val onShop: () -> Unit, val onAmends: () -> Unit, val onRules: () -> Unit, val onOffers: () -> Unit,
    val onReset: () -> Unit, val onReportAmends: (String) -> Unit
)

/** Die Punkte-Seite: Stand, Schenken, Shop, Wiedergutmachung und Verlauf. */
@Composable
internal fun PointsMainPage(overview: PointsOverview, partnerName: String, actions: PointsActions) {
    val debt = overview.balance < 0
    val extras = CouplesTheme.extras
    var menu by remember { mutableStateOf(false) }
    PointsPage(
        title = t(R.string.points_title), onBack = actions.onBack,
        action = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = t(R.string.points_menu_cd)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val preview = overview.resetPreview
                    DropdownMenuItem(
                        enabled = preview != null,
                        leadingIcon = { Icon(Icons.Outlined.Restore, contentDescription = null) },
                        text = {
                            Column {
                                Text(t(R.string.points_menu_reset, partnerName), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    preview?.let { t(R.string.points_menu_reset_sub, it.entries.size) } ?: t(R.string.points_menu_reset_none),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = { menu = false; actions.onReset() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        text = { Column { Text(t(R.string.points_rules_link), style = MaterialTheme.typography.titleSmall); Text(t(R.string.points_menu_rules_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                        onClick = { menu = false; actions.onRules() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        text = { Column { Text(t(R.string.points_menu_offers, partnerName), style = MaterialTheme.typography.titleSmall); Text(t(R.string.points_menu_offers_sub, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                        onClick = { menu = false; actions.onOffers() }
                    )
                }
            }
        }
    ) {
        Hero(overview.balance, overview.partnerBalance, partnerName, debt)
        if (debt) Text(t(R.string.points_debt_msg, partnerName), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp))
        overview.amends.firstOrNull { it.mine && it.status == "open" }?.let { a ->
            PointsCard(border = extras.honey) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(Icons.Outlined.Favorite, extras.honey, size = 44)
                    Column(Modifier.weight(1f)) {
                        Text(t(R.string.points_open_amends).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(amendsLabel(a.kind, a.title), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                        Text(t(R.string.points_amends_proposed_by, partnerName, a.points), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                PillButton(t(R.string.points_amends_report_btn)) { actions.onReportAmends(a.id) }
            }
        }
        PillButton(t(R.string.points_give_button, partnerName)) { actions.onGive() }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalPill(t(R.string.points_shop), modifier = Modifier.weight(1f), fontSize = 14.sp) { actions.onShop() }
            val count = overview.amends.actionCount()
            TonalPill(
                if (count > 0) t(R.string.points_amends) + " ($count)" else t(R.string.points_amends), modifier = Modifier.weight(1f), fontSize = 14.sp
            ) { actions.onAmends() }
        }
        PointsCard(padding = 12) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { actions.onRules() }
            ) {
                IconBadge(Icons.Outlined.Info, MaterialTheme.colorScheme.primary, size = 40)
                Text(t(R.string.points_rules_link), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            }
        }
        Text(t(R.string.points_history), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 19.sp), modifier = Modifier.padding(top = 4.dp))
        if (overview.history.isEmpty()) {
            Text(t(R.string.points_history_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column {
                overview.history.forEachIndexed { i, e -> HistoryRow(e, partnerName, first = i == 0) }
            }
        }
    }
}

@Composable
private fun Hero(balance: Int, partnerBalance: Int, partnerName: String, debt: Boolean) {
    val extras = CouplesTheme.extras
    val container = if (debt) soft(extras.honey) else MaterialTheme.colorScheme.primaryContainer
    Surface(shape = MaterialTheme.shapes.large, color = container, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PiggyBank(Modifier.width(92.dp), coin = !debt)
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = t(R.string.points_balance_label) + ": " + pointsSpoken(balance) }) {
                Text(t(R.string.points_balance_label).uppercase(), style = MaterialTheme.typography.labelSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (balance < 0) "−${-balance}" else balance.toString(),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp, fontWeight = FontWeight.ExtraBold), maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    CoinIcon(Modifier.size(26.dp))
                }
                Text(t(R.string.points_partner_balance, partnerName, partnerBalance), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Blatt „Punkte schenken oder abziehen“

/** Das Blatt über der Seite. [onSubmit] bekommt die fertige Anfrage. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GiveSheet(partnerName: String, partnerBalance: Int, rules: PointRules, busy: Boolean, error: String, onSubmit: (GiveRequest) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        GiveSheetContent(partnerName, partnerBalance, rules, busy, error, onSubmit)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GiveSheetContent(partnerName: String, partnerBalance: Int, rules: PointRules, busy: Boolean, error: String, onSubmit: (GiveRequest) -> Unit) {
    val extras = CouplesTheme.extras
    var deduct by remember { mutableStateOf(false) }
    var amount by remember { mutableIntStateOf(20) }
    var reason by remember { mutableStateOf("") }
    var joke by remember { mutableStateOf(true) }
    var amends by remember { mutableStateOf<String?>(null) }
    val cleaned = cleanText(reason, rules.reasonMax)
    val accent = if (deduct) extras.rose else extras.sage
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(t(R.string.points_give_title, partnerName), style = MaterialTheme.typography.titleLarge)
        PointsSegments(listOf(t(R.string.points_gift), t(R.string.points_deduct)), if (deduct) 1 else 0, { deduct = it == 1; if (!deduct) amends = null })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            StepButton(Icons.Outlined.Remove, t(R.string.points_amount_minus), enabled = amount > 1) { amount = (amount - 1).coerceAtLeast(1) }
            Column(Modifier.width(140.dp).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(amount.toString(), style = MaterialTheme.typography.displayMedium.copy(fontSize = 46.sp, fontWeight = FontWeight.ExtraBold), color = accent)
                Text(t(R.string.points_unit), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StepButton(Icons.Outlined.Add, t(R.string.points_amount_plus), enabled = amount < rules.giftMax) { amount = (amount + 1).coerceAtMost(rules.giftMax) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            listOf(5, 10, 20, 50).forEach { v -> ChoiceChip(v.toString(), amount == v) { amount = v } }
        }
        OutlinedTextField(
            value = reason, onValueChange = { reason = it.take(rules.reasonMax * 2) },
            label = { Text(t(R.string.points_reason)) },
            placeholder = { Text(t(if (deduct) R.string.points_reason_deduct_ph else R.string.points_reason_gift_ph)) },
            singleLine = true,
            supportingText = { Text(t(R.string.points_reason_counter, cleaned.codePointCount(0, cleaned.length), rules.reasonMax)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = {}),
            modifier = Modifier.fillMaxWidth()
        )
        if (deduct) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SentimentSatisfiedAlt, contentDescription = null, tint = extras.honey)
                Spacer(Modifier.width(12.dp))
                Text(t(R.string.points_joke), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(checked = joke, onCheckedChange = { joke = it })
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    Text(t(R.string.points_amends_propose), style = MaterialTheme.typography.titleSmall)
                    Text(" " + t(R.string.points_optional), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AMENDS_SUGGESTIONS.forEach { (kind, points) ->
                        ChoiceChip(amendsLabel(kind, "") + "  +$points", amends == kind) { amends = if (amends == kind) null else kind }
                    }
                }
                amends?.let { k ->
                    val points = AMENDS_SUGGESTIONS.first { it.first == k }.second
                    Text(t(R.string.points_amends_hint, partnerName, points), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(t(R.string.points_deduct_hint, rules.resetHours), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(t(R.string.points_gift_hint, partnerName, balanceAfter(partnerBalance, amount, false)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ErrorLine(error)
        Button2(
            label = t(if (deduct) R.string.points_do_deduct else R.string.points_do_gift, amount), color = if (deduct) extras.roseDark else MaterialTheme.colorScheme.primary,
            icon = if (deduct) Icons.Outlined.Remove else Icons.Outlined.CardGiftcard, enabled = !busy
        ) {
            val pick = amends?.let { k -> AmendsRequest(k, "", AMENDS_SUGGESTIONS.first { it.first == k }.second) }
            onSubmit(GiveRequest(if (deduct) "deduct" else "gift", amount, cleaned, deduct && joke, pick))
        }
    }
}

/** Die große runde Taste unten im Blatt, in der Farbe der Buchung. */
@Composable
private fun Button2(label: String, color: androidx.compose.ui.graphics.Color, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape, color = if (enabled) color else MaterialTheme.colorScheme.surfaceVariant, contentColor = androidx.compose.ui.graphics.Color.White,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
            Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp), modifier = Modifier.padding(vertical = 14.dp))
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (enabled) 1f else 0.4f)) }
}

/** Eine auswählbare Pille (Menge, Wiedergutmachung), mindestens 48 dp hoch. */
@Composable
internal fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.heightIn(min = 48.dp).semantics { this.contentDescription = label }.clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Kurzer Text wie im Backend bereinigt und gekürzt. */
internal fun cleanText(raw: String, max: Int): String {
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    if (cleaned.codePointCount(0, cleaned.length) <= max) return cleaned
    return cleaned.substring(0, cleaned.offsetByCodePoints(0, max)).trimEnd()
}

// ---------------------------------------------------------------------------------------------------------------- Zurücksetzen bestätigen

/** „Stand von Ben zurücksetzen?“: zeigt vorher und nachher und die Buchungen, die zurückgenommen werden. */
@Composable
internal fun ResetDialog(partnerName: String, preview: ResetPreview, busy: Boolean, error: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Restore, contentDescription = null) },
        title = { Text(t(R.string.points_reset_title, partnerName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t(R.string.points_reset_text, partnerName, preview.current, preview.after), style = MaterialTheme.typography.bodyMedium)
                Column {
                    preview.entries.forEachIndexed { i, e -> HistoryRow(e, partnerName, first = i == 0) }
                }
                Text(t(R.string.points_reset_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ErrorLine(error)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.points_reset_btn, preview.after), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) } }
    )
}
