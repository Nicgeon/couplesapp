package de.nicgeon.couplesapp.points

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.launch

private const val PAGE_MAIN = 0
private const val PAGE_SHOP = 1
private const val PAGE_OFFERS = 2
private const val PAGE_RULES = 3
private const val PAGE_AMENDS = 4

/**
 * Punkte und Shop: eine Seite mit Unterseiten (Shop, Angebot, Regeln, Wiedergutmachung). Lädt Stand und Shop beim Öffnen und bei jeder
 * Punkte-Meldung neu; alle Buchungen macht der Server, hier wird nur angezeigt und angefragt.
 */
@Composable
fun PointsScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)

    var page by rememberSaveable { mutableIntStateOf(PAGE_MAIN) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<PointsOverview?>(null) }
    var shop by remember { mutableStateOf<ShopOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showGive by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    var buyOffer by remember { mutableStateOf<Offer?>(null) }
    var buyItem by remember { mutableStateOf<ShopItem?>(null) }
    // Das Haustier in den Vorschauen des Zimmers: Katze oder Hund, wie es bei euch sitzt
    val petFlow = remember(viewModel.petRepository, token) { viewModel.petRepository.observePet(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val petSpecies = petResource.data?.species ?: "cat"
    // Käufe, zu denen der Gutschein schon ausgestellt ist (nur die Bestätigung des Kaufs fehlt noch): sonst entstünde beim zweiten Tippen ein zweiter
    var issued by remember { mutableStateOf(setOf<String>()) }

    suspend fun reload() {
        api.points(token).onSuccess { o -> overview = o; loadError = ""; viewModel.pointsSummary = PointsSummary(o.balance, o.items, o.look, o.gifts) }.onFailure { loadError = it.userMessage() }
        api.shop(token).onSuccess { shop = it }
    }
    LaunchedEffect(token) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.POINTS) reload() } }

    /** Eine Anfrage an den Server: danach alles neu laden, bei Fehler die Meldung des Servers zeigen. */
    fun <T> act(call: suspend () -> Result<T>, onOk: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { reload(); onOk() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }
    fun go(next: Int) { page = next; error = "" }

    /** Ein gekauftes Gutschein-Angebot: der Gutschein entsteht in BonBon (in der Sitzung des Anbietenden), danach wird der Kauf bestätigt. */
    fun issueVoucher(purchase: Purchase) {
        val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner ?: return
        if (busy) return
        scope.launch {
            busy = true; error = ""
            when (val result = viewModel.voucherRepository.create(partner, voucherDraftFor(purchase.title))) {
                is de.nicgeon.couplesapp.voucher.ActionResult.Done -> {
                    issued = issued + purchase.id
                    api.purchaseAction(token, purchase.id, "fulfill")
                        .onSuccess { issued = issued - purchase.id }
                        .onFailure { error = t(R.string.points_voucher_confirm_failed) }
                    reload()
                }
                is de.nicgeon.couplesapp.voucher.ActionResult.Unsure -> error = result.message
                is de.nicgeon.couplesapp.voucher.ActionResult.Conflict -> error = result.message
                is de.nicgeon.couplesapp.voucher.ActionResult.Failed -> error = t(R.string.points_voucher_failed, result.message)
            }
            busy = false
        }
    }

    BackHandler(enabled = page != PAGE_MAIN) { go(PAGE_MAIN) }

    val o = overview
    if (o == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (loadError.isEmpty()) Text(t(R.string.points_loading), style = MaterialTheme.typography.bodyLarge)
            else {
                Text(t(R.string.points_error, loadError), style = MaterialTheme.typography.bodyMedium)
                PillButton(t(R.string.points_retry), modifier = Modifier.padding(top = 12.dp)) { scope.launch { reload() } }
            }
            PillButton(t(R.string.common_zurueck), tonal = true, modifier = Modifier.padding(top = 12.dp)) { onBack() }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        when (page) {
            PAGE_SHOP -> {
                val s = shop
                if (s != null) ShopPage(
                    s, partnerName, tab, busy, error,
                    ShopActions(
                        onBack = { go(PAGE_MAIN) }, onTab = { tab = it; error = "" }, onBuyOffer = { error = ""; buyOffer = it }, onBuyItem = { error = ""; buyItem = it },
                        onOffers = { go(PAGE_OFFERS) },
                        onPurchase = { id, action -> act({ api.purchaseAction(token, id, action) }, onOk = { issued = issued - id }) },
                        onIssueVoucher = ::issueVoucher,
                        onApplyLook = { slot, id -> act({ api.setLook(token, slot, id) }) }
                    ),
                    issued, petSpecies
                )
            }
            PAGE_OFFERS -> {
                val s = shop
                if (s != null) OffersPage(
                    s, partnerName, busy, error,
                    OfferActions(
                        onBack = { go(PAGE_SHOP) },
                        onSave = { id, title, price, voucher -> act({ if (id == null) api.createOffer(token, OfferRequest(title, price, voucher)) else api.updateOffer(token, id, OfferRequest(title, price, voucher)) }) },
                        onDelete = { id -> act({ api.deleteOffer(token, id) }) }
                    )
                )
            }
            PAGE_RULES -> RulesPage(o.rules, partnerName) { go(PAGE_MAIN) }
            PAGE_AMENDS -> AmendsPage(
                o.amends, partnerName, busy, error,
                AmendsActions(onBack = { go(PAGE_MAIN) }, onAction = { id, action -> act({ api.amendsAction(token, id, action) }) })
            )
            else -> PointsMainPage(
                o, partnerName,
                PointsActions(
                    onBack = onBack, onGive = { error = ""; showGive = true }, onShop = { go(PAGE_SHOP) }, onAmends = { go(PAGE_AMENDS) }, onRules = { go(PAGE_RULES) },
                    onOffers = { go(PAGE_OFFERS) }, onReset = { error = ""; showReset = true },
                    onReportAmends = { id -> act({ api.amendsAction(token, id, "report") }) }
                )
            )
        }
    }

    if (showGive) GiveSheet(
        partnerName, o.partnerBalance, o.rules, busy, error,
        onSubmit = { request -> act({ api.pointsGive(token, request) }, onOk = { showGive = false }) },
        onDismiss = { showGive = false }
    )
    o.resetPreview?.takeIf { showReset }?.let { preview ->
        ResetDialog(partnerName, preview, busy, error, onConfirm = { act({ api.pointsReset(token) }, onOk = { showReset = false }) }, onDismiss = { showReset = false })
    }
    buyOffer?.let { offer ->
        BuySheet(offer, shop?.balance ?: o.balance, partnerName, busy, error, onBuy = { act({ api.buyOffer(token, offer.id) }, onOk = { buyOffer = null }) }, onDismiss = { buyOffer = null })
    }
    buyItem?.let { item ->
        ItemBuySheet(
            item, shop?.balance ?: o.balance, partnerName, shop?.shopLook ?: ShopLook.Default, petSpecies, o.rules.reasonMax, shop?.gifts?.size ?: o.gifts.size, busy, error,
            onBuy = { gift, message ->
                act({
                    val bought = api.buyItem(token, item.key, gift, message)
                    // Ein gekauftes Stück der Rubriken steht gleich im Zimmer (eine Überraschung erst nach dem Auspacken)
                    if (bought.isSuccess && !gift) splitItemKey(item.key)?.let { (slot, id) -> api.setLook(token, slot, id) }
                    bought
                }, onOk = { buyItem = null })
            },
            onDismiss = { buyItem = null }
        )
    }
}
