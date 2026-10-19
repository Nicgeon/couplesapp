package de.nicgeon.couplesapp.points

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme

// ---------------------------------------------------------------------------------------------------------------- Wiedergutmachung

internal class AmendsActions(val onBack: () -> Unit, val onAction: (id: String, action: String) -> Unit)

/** Alle offenen Wiedergutmachungen: die ich schulde (melden) und die ich vorgeschlagen habe (bestätigen, noch nicht, zurückziehen). */
@Composable
internal fun AmendsPage(amends: List<Amends>, partnerName: String, busy: Boolean, error: String, actions: AmendsActions) {
    PointsPage(title = t(R.string.points_amends), onBack = actions.onBack) {
        if (amends.isEmpty()) Text(t(R.string.points_amends_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
        amends.sortedForDisplay().forEach { AmendsCard(it, partnerName, busy, actions) }
        ErrorLine(error)
    }
}

private enum class StepState { DONE, NOW, TODO }

@Composable
private fun StepRow(label: String, sub: String, state: StepState) {
    val extras = CouplesTheme.extras
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        when (state) {
            StepState.DONE -> Box(Modifier.size(28.dp).clip(CircleShape).background(extras.sage), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }
            StepState.NOW -> Box(Modifier.size(28.dp).border(3.dp, MaterialTheme.colorScheme.primary, CircleShape))
            StepState.TODO -> Box(Modifier.size(28.dp).border(2.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
        }
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (state == StepState.TODO) FontWeight.Medium else FontWeight.Bold), color = if (state == StepState.TODO) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AmendsCard(a: Amends, partnerName: String, busy: Boolean, actions: AmendsActions) {
    val extras = CouplesTheme.extras
    PointsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(Icons.Outlined.Favorite, extras.honey, size = 52)
            Column(Modifier.weight(1f)) {
                Text(amendsLabel(a.kind, a.title), style = MaterialTheme.typography.titleLarge)
                Text(
                    if (a.mine) t(R.string.points_amends_proposed_by, partnerName, a.points) else t(R.string.points_amends_proposed_to, partnerName, a.points),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val reported = a.status == "reported"
        if (a.mine) {
            StepRow(t(R.string.points_step_proposed), partnerName, StepState.DONE)
            StepRow(t(if (reported) R.string.points_step_reported else R.string.points_step_report), if (reported) "" else t(R.string.points_step_report_sub, partnerName), if (reported) StepState.DONE else StepState.NOW)
            StepRow(t(R.string.points_step_confirm, partnerName), if (reported) t(R.string.points_step_waiting, partnerName) else t(R.string.points_step_confirm_sub, a.points), if (reported) StepState.NOW else StepState.TODO)
            if (!reported) {
                Spacer(Modifier.height(8.dp))
                PillButton(t(R.string.points_amends_report_btn), enabled = !busy) { actions.onAction(a.id, "report") }
            }
            Spacer(Modifier.height(8.dp))
            Hint(t(R.string.points_amends_note_mine, partnerName))
        } else {
            StepRow(t(R.string.points_step_proposed), "", StepState.DONE)
            StepRow(if (reported) t(R.string.points_step_reported_by, partnerName) else t(R.string.points_step_open_wait, partnerName), "", if (reported) StepState.DONE else StepState.NOW)
            StepRow(t(R.string.points_step_you_confirm), t(R.string.points_step_you_confirm_sub, partnerName, a.points), if (reported) StepState.NOW else StepState.TODO)
            Spacer(Modifier.height(8.dp))
            if (reported) {
                PillButton(t(R.string.points_amends_confirm_btn, a.points), enabled = !busy) { actions.onAction(a.id, "confirm") }
                Spacer(Modifier.height(8.dp))
                TonalPill(t(R.string.points_amends_decline_btn), enabled = !busy) { actions.onAction(a.id, "decline") }
                Spacer(Modifier.height(8.dp))
                Hint(t(R.string.points_amends_note_confirm, partnerName))
            } else {
                TonalPill(t(R.string.points_amends_cancel_btn), enabled = !busy) { actions.onAction(a.id, "cancel") }
            }
        }
    }
}

@Composable
internal fun Hint(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------------------------- Shop

internal class ShopActions(
    val onBack: () -> Unit, val onTab: (Int) -> Unit, val onBuyOffer: (Offer) -> Unit, val onBuyItem: (ShopItem) -> Unit, val onOffers: () -> Unit,
    val onPurchase: (id: String, action: String) -> Unit, val onIssueVoucher: (Purchase) -> Unit = {}
)

/** Der Shop mit den Reitern „Von Ben“, „Zimmer“ und „Gutscheine“. */
@Composable
internal fun ShopPage(shop: ShopOverview, partnerName: String, tab: Int, busy: Boolean, error: String, actions: ShopActions, issued: Set<String> = emptySet()) {
    PointsPage(title = t(R.string.points_shop_title), onBack = actions.onBack) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t(R.string.points_your_balance), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            BalanceChip(shop.balance)
        }
        Spacer(Modifier.height(2.dp))
        PointsSegments(listOf(t(R.string.points_tab_offers, partnerName), t(R.string.points_tab_room), t(R.string.points_tab_vouchers)), tab, actions.onTab)
        Spacer(Modifier.height(6.dp))
        when (tab) {
            0 -> OffersTab(shop, partnerName, busy, actions, issued)
            1 -> RoomTab(shop, partnerName, actions)
            else -> VouchersTab(shop, partnerName, busy, actions, issued)
        }
        ErrorLine(error)
    }
}

@Composable
private fun OffersTab(shop: ShopOverview, partnerName: String, busy: Boolean, actions: ShopActions, issued: Set<String>) {
    val extras = CouplesTheme.extras
    PointsCard(padding = 16) {
        val promises = shop.partnerOffers.promises()
        if (promises.isEmpty()) Text(t(R.string.points_shop_empty, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        promises.forEachIndexed { i, offer ->
            val missing = missingPoints(shop.balance, offer.price)
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                IconBadge(Icons.Outlined.CardGiftcard, extras.rose, size = 44)
                Column(Modifier.weight(1f)) {
                    Text(offer.title, style = MaterialTheme.typography.titleSmall)
                    if (missing > 0) Text(t(R.string.points_shop_missing, missing), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PricePill(offer.price, enabled = missing == 0 && !busy, description = t(R.string.points_buy_title, offer.title)) { actions.onBuyOffer(offer) }
            }
        }
    }
    Text(t(R.string.points_shop_info, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    PurchasesCard(shop, partnerName, busy, actions, issued)
    MyOffersRow(shop, partnerName, actions)
}

/** Die letzten Käufe: der Anbietende löst ein oder gibt zurück, bei einem Gutschein stellt er ihn erst aus. */
@Composable
private fun PurchasesCard(shop: ShopOverview, partnerName: String, busy: Boolean, actions: ShopActions, issued: Set<String>) {
    if (shop.purchases.isNotEmpty()) {
        PointsCard(padding = 16) {
            Text(t(R.string.points_purchases), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
            shop.purchases.take(8).forEach { p ->
                val open = p.status == "open"
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                when {
                                    p.status == "fulfilled" -> t(R.string.points_purchase_fulfilled)
                                    p.status == "returned" -> t(R.string.points_purchase_returned)
                                    p.mine && p.voucher -> t(R.string.points_purchase_open_mine_voucher, partnerName)
                                    p.mine -> t(R.string.points_purchase_open_mine, partnerName)
                                    p.voucher -> t(R.string.points_purchase_open_theirs_voucher, partnerName)
                                    else -> t(R.string.points_purchase_open_theirs, partnerName)
                                },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(t(R.string.points_amount_cd, p.price), style = MaterialTheme.typography.labelLarge)
                    }
                    // Wer es angeboten hat, löst ein oder gibt zurück; ein Gutschein wird erst ausgestellt (ist er es schon, fehlt nur noch die Bestätigung)
                    if (open && !p.mine) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            if (p.voucher && p.id !in issued) PillButton(t(R.string.points_purchase_issue), modifier = Modifier.weight(1f), enabled = !busy) { actions.onIssueVoucher(p) }
                            else PillButton(t(if (p.voucher) R.string.points_purchase_confirm else R.string.points_purchase_fulfill), modifier = Modifier.weight(1f), enabled = !busy) { actions.onPurchase(p.id, "fulfill") }
                            TonalPill(t(R.string.points_purchase_return), modifier = Modifier.weight(1f), enabled = !busy) { actions.onPurchase(p.id, "return") }
                        }
                    }
                }
            }
        }
    }
}

/** Die Zeile „Mein Angebot“, die zur Seite mit den eigenen Angeboten führt. */
@Composable
private fun MyOffersRow(shop: ShopOverview, partnerName: String, actions: ShopActions) {
    PointsCard(padding = 12) {
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { actions.onOffers() }
        ) {
            IconBadge(Icons.Outlined.Edit, MaterialTheme.colorScheme.primary, size = 40)
            Column(Modifier.weight(1f)) {
                Text(t(R.string.points_my_offers_row, partnerName), style = MaterialTheme.typography.titleSmall)
                Text(t(R.string.points_my_offers_sub, shop.myOffers.size, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Die Preis-Pille; zu teuer = grau und nicht antippbar. */
@Composable
private fun PricePill(price: Int, enabled: Boolean, description: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape, color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description + ", " + t(R.string.points_amount_cd, price) }.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Text(price.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
        }
    }
}

@Composable
private fun RoomTab(shop: ShopOverview, partnerName: String, actions: ShopActions) {
    val extras = CouplesTheme.extras
    val items = ACCESSORY_KEYS.mapNotNull { key -> shop.items.firstOrNull { it.key == key } }
    items.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            row.forEach { item ->
                val name = itemName(item.key)
                val missing = missingPoints(shop.balance, item.price)
                PointsCard(modifier = Modifier.weight(1f), padding = 10) {
                    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (item.owned) soft(extras.sage) else MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        AccessoryArt(item.key, Modifier.fillMaxWidth(0.9f))
                    }
                    Text(name, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 8.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (item.owned) {
                            Row(Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {
                                contentDescription = name + ", " + (if (item.boughtByMe) t(R.string.points_item_owned) else t(R.string.points_item_owned_by, partnerName))
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = extras.sage, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(t(R.string.points_item_owned), style = MaterialTheme.typography.labelLarge, color = extras.sage)
                            }
                        } else {
                            PricePill(item.price, enabled = missing == 0, description = t(R.string.points_buy_title, name)) { actions.onBuyItem(item) }
                        }
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Hint(t(R.string.points_room_info))
}

/** Gutscheine für Punkte: Angebote, die der Partner als Gutschein ausstellt (sie landen bei BonBon, die Punkte verwaltet die Couples-App). */
@Composable
private fun VouchersTab(shop: ShopOverview, partnerName: String, busy: Boolean, actions: ShopActions, issued: Set<String>) {
    val extras = CouplesTheme.extras
    val offers = shop.partnerOffers.voucherOffers()
    PointsCard(padding = 16) {
        if (offers.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.ConfirmationNumber, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                Text(t(R.string.points_vouchers_title), style = MaterialTheme.typography.titleMedium)
                Text(t(R.string.points_vouchers_empty, partnerName), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        offers.forEachIndexed { i, offer ->
            val missing = missingPoints(shop.balance, offer.price)
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                IconBadge(Icons.Outlined.ConfirmationNumber, extras.violet, size = 44)
                Column(Modifier.weight(1f)) {
                    Text(offer.title, style = MaterialTheme.typography.titleSmall)
                    if (missing > 0) Text(t(R.string.points_shop_missing, missing), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PricePill(offer.price, enabled = missing == 0 && !busy, description = t(R.string.points_buy_title, offer.title)) { actions.onBuyOffer(offer) }
            }
        }
    }
    Hint(t(R.string.points_vouchers_info, partnerName))
    PurchasesCard(shop, partnerName, busy, actions, issued)
    MyOffersRow(shop, partnerName, actions)
}

/** Kaufen eines Angebots: Preis, Stand danach, Hinweis. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BuySheet(offer: Offer, balance: Int, partnerName: String, busy: Boolean, error: String, onBuy: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        BuySheetContent(offer, balance, partnerName, busy, error, onBuy, onDismiss)
    }
}

@Composable
internal fun BuySheetContent(offer: Offer, balance: Int, partnerName: String, busy: Boolean, error: String, onBuy: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(Icons.Outlined.Favorite, MaterialTheme.colorScheme.primary, size = 52)
            Column {
                Text(t(R.string.points_buy_title, offer.title), style = MaterialTheme.typography.titleLarge)
                Text(t(R.string.points_buy_from, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PointsCard(padding = 14) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.points_buy_price), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) { CoinIcon(Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(offer.price.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)) }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(t(R.string.points_buy_after), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t(R.string.points_amount_cd, balance - offer.price), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                }
            }
        }
        Hint(t(if (offer.voucher) R.string.points_buy_info_voucher else R.string.points_buy_info, partnerName))
        ErrorLine(error)
        PillButton(t(R.string.points_buy_btn, offer.price), enabled = !busy) { onBuy() }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) }
    }
}

/** Zubehör kaufen: eine kurze Rückfrage mit Stand danach. */
@Composable
internal fun ItemBuyDialog(item: ShopItem, balance: Int, busy: Boolean, error: String, onBuy: () -> Unit, onDismiss: () -> Unit) {
    val name = itemName(item.key)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t(R.string.points_buy_title, name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccessoryArt(item.key, Modifier.fillMaxWidth(0.6f).align(Alignment.CenterHorizontally))
                Text(t(R.string.points_buy_after) + ": " + t(R.string.points_amount_cd, balance - item.price), style = MaterialTheme.typography.bodyMedium)
                ErrorLine(error)
            }
        },
        confirmButton = { TextButton(onClick = onBuy, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.points_buy_btn, item.price)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) } }
    )
}

// ---------------------------------------------------------------------------------------------------------------- Mein Angebot

internal class OfferActions(val onBack: () -> Unit, val onSave: (id: String?, title: String, price: Int, voucher: Boolean) -> Unit, val onDelete: (String) -> Unit)

@Composable
internal fun OffersPage(shop: ShopOverview, partnerName: String, busy: Boolean, error: String, actions: OfferActions) {
    val rules = shop.rules
    var editing by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var price by remember { mutableIntStateOf(30) }
    var voucher by remember { mutableStateOf(false) }
    PointsPage(title = t(R.string.points_offers_title, partnerName), onBack = actions.onBack) {
        Text(t(R.string.points_offers_intro, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        PointsCard(padding = 16) {
            if (shop.myOffers.isEmpty()) Text(t(R.string.points_offers_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            shop.myOffers.forEachIndexed { i, o ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(o.title, style = MaterialTheme.typography.titleSmall)
                        if (o.voucher) Text(t(R.string.points_offer_is_voucher), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    CoinIcon(Modifier.size(17.dp)); Spacer(Modifier.width(5.dp))
                    Text(o.price.toString(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
                    IconButton(onClick = { editing = o.id; title = o.title; price = o.price; voucher = o.voucher }) { Icon(Icons.Outlined.Edit, contentDescription = t(R.string.points_offer_edit_cd, o.title)) }
                    IconButton(onClick = { actions.onDelete(o.id) }, enabled = !busy) { Icon(Icons.Outlined.Delete, contentDescription = t(R.string.points_offer_delete_cd, o.title), tint = MaterialTheme.colorScheme.error) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background, border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t(if (editing == null) R.string.points_offers_new else R.string.points_offers_edit), style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = title, onValueChange = { title = it.take(rules.titleMax * 2) }, singleLine = true, label = { Text(t(R.string.points_offers_what)) },
                        supportingText = { val c = cleanText(title, rules.titleMax); Text(t(R.string.points_reason_counter, c.codePointCount(0, c.length), rules.titleMax)) },
                        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done), modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t(R.string.points_offers_price), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        PriceStepper(price, rules.priceMin, rules.priceMax) { price = it }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(t(R.string.points_offers_voucher), style = MaterialTheme.typography.titleSmall)
                            Text(t(R.string.points_offers_voucher_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        androidx.compose.material3.Switch(checked = voucher, onCheckedChange = { voucher = it })
                    }
                    ErrorLine(error)
                    val clean = cleanText(title, rules.titleMax)
                    val save = { actions.onSave(editing, clean, price, voucher); editing = null; title = ""; voucher = false }
                    if (editing == null) TonalPill(t(R.string.points_offers_add), enabled = clean.isNotEmpty() && !busy) { save() }
                    else PillButton(t(R.string.points_offers_save), enabled = clean.isNotEmpty() && !busy) { save() }
                    if (editing != null) TextButton(onClick = { editing = null; title = ""; voucher = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.points_offers_cancel_edit)) }
                }
            }
        }
        Text(t(R.string.points_offers_count, shop.myOffers.size, rules.offersMax, rules.priceMin, rules.priceMax), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

/** Preis mit Schritten von 5, damit man bei bis zu 500 Punkten nicht zu oft tippen muss. */
@Composable
private fun PriceStepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange((value - 5).coerceAtLeast(min)) }, enabled = value > min) {
            Icon(Icons.Outlined.Remove, contentDescription = t(R.string.points_amount_minus))
        }
        Text(value.toString(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.width(60.dp), textAlign = TextAlign.Center)
        IconButton(onClick = { onChange((value + 5).coerceAtMost(max)) }, enabled = value < max) {
            Icon(Icons.Outlined.Add, contentDescription = t(R.string.points_amount_plus))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- So bekommst du Punkte

@Composable
internal fun RulesPage(rules: PointRules, partnerName: String, onBack: () -> Unit) {
    val extras = CouplesTheme.extras
    data class Rule(val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color, val title: String, val sub: String, val points: Int)
    val list = listOf(
        Rule(Icons.Outlined.AutoAwesome, extras.sage, t(R.string.points_rule_streak), t(R.string.points_rule_streak_sub), rules.streak),
        Rule(Icons.Outlined.QuestionAnswer, extras.honey, t(R.string.points_rule_daily), t(R.string.points_rule_daily_sub), rules.daily),
        Rule(Icons.Outlined.Quiz, extras.violet, t(R.string.points_rule_quiz), t(R.string.points_rule_quiz_sub), rules.quiz),
        Rule(Icons.Outlined.Pets, extras.sage, t(R.string.points_rule_pet), t(R.string.points_rule_pet_sub, rules.petPerDay), rules.pet),
        Rule(Icons.Outlined.TouchApp, extras.rose, t(R.string.points_rule_hug), t(R.string.points_rule_hug_sub), rules.hug)
    )
    PointsPage(title = t(R.string.points_rules_title), onBack = onBack) {
        Text(t(R.string.points_rules_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        PointsCard(padding = 16) {
            list.forEachIndexed { i, r ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    IconBadge(r.icon, r.tint, size = 40)
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall)
                        Text(r.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AmountText(r.points)
                }
            }
        }
        PointsCard(container = soft(extras.rose), border = null, padding = 16) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.CardGiftcard, extras.rose, size = 44)
                Column {
                    Text(t(R.string.points_rule_gift, partnerName), style = MaterialTheme.typography.titleSmall)
                    Text(t(R.string.points_rule_gift_sub, rules.giftMax), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        PointsCard(container = soft(extras.sage), border = null, padding = 16) { Hint(t(R.string.points_rules_cap, rules.activityCap)) }
    }
}
