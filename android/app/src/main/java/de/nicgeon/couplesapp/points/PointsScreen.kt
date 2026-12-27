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
private const val PAGE_WISHES = 2
private const val PAGE_RULES = 3

/**
 * Das gemeinsame Sparschwein: eine Seite mit Unterseiten (Shop, Wunschzettel, „So füllt es sich“). Lädt Stand, Shop und Wunschzettel beim Öffnen und bei
 * jeder Punkte-Meldung neu (auch den stillen); alle Buchungen macht der Server, hier wird nur angezeigt und angefragt.
 */
@Composable
fun PointsScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myName = viewModel.displayName?.trim().orEmpty()
    val names = if (myName.isEmpty()) "" else t(R.string.points_names, myName, partnerName)

    var page by rememberSaveable { mutableIntStateOf(PAGE_MAIN) }
    var wishTab by rememberSaveable { mutableIntStateOf(WISHES_TAB_PARTNER) }
    var draft by rememberSaveable { mutableStateOf("") }
    var overview by remember { mutableStateOf<PointsOverview?>(null) }
    var shop by remember { mutableStateOf<ShopOverview?>(null) }
    var wishes by remember { mutableStateOf<WishesOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var buyItem by remember { mutableStateOf<ShopItem?>(null) }
    var fulfilling by remember { mutableStateOf<Wish?>(null) }
    // Wünsche, zu denen der Gutschein schon ausgestellt ist (nur das Erfüllen fehlt noch): sonst entstünde beim zweiten Tippen ein zweiter
    var issued by remember { mutableStateOf(setOf<String>()) }
    // Das Haustier in den Vorschauen des Zimmers: Katze oder Hund, wie es bei euch sitzt
    val petFlow = remember(viewModel.petRepository, token) { viewModel.petRepository.observePet(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val petSpecies = petResource.data?.species ?: "cat"
    // Alle Tiere samt Preis fürs nächste; für welches man gerade Fell und Outfit aussucht; wer eben eingezogen ist
    var pets by remember { mutableStateOf<de.nicgeon.couplesapp.core.network.PetsResponse?>(null) }
    var lookPet by remember { mutableStateOf<String?>(null) }
    var adopted by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        api.points(token).onSuccess { o -> overview = o; loadError = ""; viewModel.pointsSummary = PointsSummary(o.balance, o.items, o.look, o.gifts) }.onFailure { loadError = it.userMessage() }
        api.shop(token).onSuccess { shop = it }
        api.wishes(token).onSuccess { wishes = it }
        api.getPets(token).onSuccess { pets = it }
    }
    LaunchedEffect(token) {
        // Eine Meldung „Wunsch erfüllt“ öffnet gleich meine Wünsche (dort steht, was erfüllt ist)
        if (viewModel.consumeWishesOpenRequest()) { page = PAGE_WISHES; wishTab = WISHES_TAB_MINE }
        reload()
    }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.POINTS || (it.type == PushEventType.PET_STATE && it.action == "adopted")) reload() } }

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

    /** Fell und Outfit gelten je Tier: beim ersten ist es der Look des Paars, bei jedem weiteren sein eigener. */
    suspend fun applyLook(slot: String, id: String): Result<*> {
        val other = pets?.pets?.firstOrNull { it.id == lookPet && !it.first }?.takeIf { slot == ShopSlots.COAT || slot == ShopSlots.OUTFIT }
        return if (other == null) api.setLook(token, slot, id) else viewModel.petRepository.setLook(token, other.id, slot, id)
    }

    /** Einen Wunsch erfüllen; als Gutschein entsteht er zuerst in BonBon (in meiner Sitzung), danach wird der Wunsch als erfüllt gemeldet. */
    fun fulfill(wish: Wish, voucher: Boolean) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            val ready = if (!voucher || wish.id in issued) true else {
                val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
                when (val result = partner?.let { viewModel.voucherRepository.create(it, voucherDraftFor(wish.title)) }) {
                    null -> { error = t(R.string.wishes_voucher_unavailable); false }
                    is de.nicgeon.couplesapp.voucher.ActionResult.Done -> { issued = issued + wish.id; true }
                    is de.nicgeon.couplesapp.voucher.ActionResult.Unsure -> { error = result.message; false }
                    is de.nicgeon.couplesapp.voucher.ActionResult.Conflict -> { error = result.message; false }
                    is de.nicgeon.couplesapp.voucher.ActionResult.Failed -> { error = t(R.string.points_voucher_failed, result.message); false }
                }
            }
            if (ready) {
                api.fulfillWish(token, wish.id, voucher)
                    .onSuccess { wishes = it; issued = issued - wish.id; fulfilling = null; reload() }
                    .onFailure { error = if (wish.id in issued) t(R.string.wishes_voucher_confirm_failed) else t(R.string.points_error, it.userMessage()) }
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
                    s, partnerName, busy, error,
                    ShopActions(
                        onBack = { go(PAGE_MAIN) }, onBuyItem = { error = ""; buyItem = it },
                        onApplyLook = { slot, id -> act({ applyLook(slot, id) }) },
                        onAdopt = { species, name -> adopted = null; act({ viewModel.petRepository.adopt(token, species, name).onSuccess { viewModel.shownPetId = it } }, onOk = { adopted = name }) },
                        onPickPet = { lookPet = it; error = "" }
                    ),
                    petSpecies, pets = pets?.takeIf { it.price > 0 }?.let { ShopPets(it.pets, it.price, it.canAdopt, lookPet, adopted) }
                )
            }
            PAGE_WISHES -> {
                val w = wishes
                if (w != null) WishesPage(
                    w, partnerName, wishTab, busy, error, draft, { draft = it },
                    WishesActions(
                        onBack = { go(PAGE_MAIN) }, onTab = { wishTab = it; error = "" },
                        onAdd = { title -> act({ api.addWish(token, title) }, onOk = { draft = "" }) },
                        onEdit = { id, title -> act({ api.editWish(token, id, title) }) },
                        onDelete = { id -> act({ api.deleteWish(token, id) }) },
                        onFulfill = { error = ""; fulfilling = it }
                    )
                )
            }
            PAGE_RULES -> RulesPage(o.rules) { go(PAGE_MAIN) }
            else -> PointsMainPage(
                o, partnerName, names,
                PointsActions(onBack = onBack, onShop = { go(PAGE_SHOP) }, onWishes = { go(PAGE_WISHES) }, onRules = { go(PAGE_RULES) })
            )
        }
    }

    fulfilling?.let { wish ->
        FulfillSheet(wish, partnerName, busy, error, onFulfill = { voucher -> fulfill(wish, voucher) }, onDismiss = { fulfilling = null })
    }
    buyItem?.let { item ->
        val slot = splitItemKey(item.key)?.first
        // Fell und Outfit sieht man am gewählten Tier
        val wearer = pets?.pets?.let { all -> all.firstOrNull { it.id == lookPet } ?: all.firstOrNull() }?.takeIf { slot == ShopSlots.COAT || slot == ShopSlots.OUTFIT }
        val look = shop?.shopLook ?: ShopLook.Default
        ItemBuySheet(
            item, shop?.balance ?: o.balance, partnerName, wearer?.let { look.forPet(it.first, it.coat, it.outfit) } ?: look, wearer?.species ?: petSpecies, o.rules.reasonMax, shop?.gifts?.size ?: o.gifts.size, busy, error,
            onBuy = { gift, message ->
                act({
                    val bought = api.buyItem(token, item.key, gift, message)
                    // Ein gekauftes Stück der Rubriken steht gleich im Zimmer (eine Überraschung erst nach dem Auspacken)
                    if (bought.isSuccess && !gift) splitItemKey(item.key)?.let { (slot, id) -> applyLook(slot, id) }
                    bought
                }, onOk = { buyItem = null })
            },
            onDismiss = { buyItem = null }
        )
    }
}
