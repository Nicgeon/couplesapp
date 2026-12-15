@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package de.nicgeon.couplesapp.lists

import de.nicgeon.couplesapp.pairing.shownName
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.PatchItemBody
import de.nicgeon.couplesapp.core.network.SharedListDetail
import de.nicgeon.couplesapp.core.network.SharedListItem
import de.nicgeon.couplesapp.core.network.SharedListSummary
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.memories.PhotoLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private data class KindStyle(val label: Int, val sub: Int, val icon: ImageVector, val family: MoodFamily, val defaultTitle: Int)

private val KINDS = listOf("dates", "wish", "bucket", "free")

private fun kindStyle(kind: String): KindStyle = when (kind) {
    "wish" -> KindStyle(R.string.lists_kind_wish, R.string.lists_kind_wish_sub, Icons.Outlined.CardGiftcard, MoodFamily.AFFECTION, R.string.lists_kind_wish)
    "dates" -> KindStyle(R.string.lists_kind_dates, R.string.lists_kind_dates_sub, Icons.Outlined.FavoriteBorder, MoodFamily.JOY, R.string.lists_kind_dates)
    "bucket" -> KindStyle(R.string.lists_kind_bucket, R.string.lists_kind_bucket_sub, Icons.Outlined.Flag, MoodFamily.CALM, R.string.lists_kind_bucket)
    else -> KindStyle(R.string.lists_kind_free, R.string.lists_kind_free_sub, Icons.AutoMirrored.Outlined.ListAlt, MoodFamily.QUIET, R.string.lists_kind_free)
}

@Composable
private fun famColor(f: MoodFamily): Color = if (CouplesTheme.extras.isDark) f.dark else f.light

private fun dateLabel(iso: String?): String = runCatching {
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppLocale.locale()).format(Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate())
}.getOrDefault("")

/** Gemeinsame Listen: Übersicht und einzelne Liste (Wunschliste mit Geheimnis, Date-Ideen mit Zufallsidee, Bucket List, freie Liste). Änderungen des Partners erscheinen live. */
@Composable
fun ListsScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
    val partnerName = partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)

    // Live: der Partner ändert etwas, wir laden neu (mit steigender Pause bei Verbindungsproblemen)
    LaunchedEffect(token) {
        var backoff = 1000L
        while (isActive) {
            try { api.connectListsSocket(token) { tick++ }; backoff = 1000L } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (e.message?.contains("401") == true) api.refreshToken(token)
            }
            delay(backoff); backoff = (backoff * 2).coerceAtMost(8000L)
        }
    }
    BackHandler(onBack = { if (openId != null) openId = null else onBack() })
    val id = openId
    if (id == null) Overview(viewModel, token, partnerName, tick, onBack = onBack, onOpen = { openId = it })
    else ListDetail(viewModel, token, id, partner, partnerName, tick, onBack = { openId = null })
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { actions() }
    }
}

@Composable
private fun KindTile(kind: String, size: Int = 48) {
    val st = kindStyle(kind); val col = famColor(st.family)
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.32f).dp)).background(col.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(st.icon, contentDescription = null, tint = col, modifier = Modifier.size((size * 0.5f).dp))
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Übersicht
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
private fun Overview(viewModel: AppViewModel, token: String, partnerName: String, tick: Int, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val api = viewModel.apiClient
    var lists by remember { mutableStateOf<List<SharedListSummary>?>(null) }
    var error by remember { mutableStateOf("") }
    var showNew by remember { mutableStateOf(false) }
    LaunchedEffect(tick, token) { api.sharedLists(token).onSuccess { lists = it.lists; error = "" }.onFailure { error = it.userMessage() } }
    Column(Modifier.fillMaxSize()) {
        TopBar(t(R.string.lists_title), onBack)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (lists == null && error.isNotEmpty()) item { Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }
            items(lists.orEmpty(), key = { it.id }) { l -> ListCard(l, partnerName) { onOpen(l.id) } }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(26.dp)).clickable { showNew = true }.padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(10.dp))
                    Text(t(R.string.lists_new), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (showNew) NewListSheet(onDismiss = { showNew = false }) { kind, title, suggestions ->
        api.createList(token, kind, title, suggestions).onSuccess { showNew = false; onOpen(it.id) }.exceptionOrNull()?.userMessage()
    }
}

@Composable
private fun ListCard(l: SharedListSummary, partnerName: String, onClick: () -> Unit) {
    val st = kindStyle(l.kind); val col = famColor(st.family)
    val total = l.open + l.done
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                KindTile(l.kind)
                Column(Modifier.weight(1f)) {
                    Text(l.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text(
                        if (l.kind == "wish") t(R.string.lists_wish_summary, l.partner, partnerName, l.mine) else if (total == 0) t(R.string.lists_empty_list) else t(R.string.lists_progress, l.done, total),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                    )
                }
                if (l.partnerNew) NewChip()
            }
            if (l.kind != "wish" && total > 0) {
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((l.done.toFloat() / total).coerceIn(0f, 1f)).clip(CircleShape).background(col))
                }
            }
        }
    }
}

@Composable
private fun NewChip() {
    val rose = famColor(MoodFamily.AFFECTION)
    Text(t(R.string.lists_chip_new), color = rose, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, modifier = Modifier.clip(CircleShape).background(rose.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp))
}

@Composable
private fun NewListSheet(onDismiss: () -> Unit, create: suspend (String, String, Boolean) -> String?) {
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("dates") }
    var title by remember { mutableStateOf(t(kindStyle("dates").defaultTitle)) }
    var edited by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t(R.string.lists_new), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            KINDS.forEach { k ->
                val st = kindStyle(k); val sel = kind == k
                Surface(
                    shape = RoundedCornerShape(20.dp), color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(2.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { kind = k; if (!edited) title = t(st.defaultTitle) }
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        KindTile(k, 44)
                        Column { Text(t(st.label), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall); Text(t(st.sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            OutlinedTextField(title, { title = it.take(100); edited = true }, label = { Text(t(R.string.lists_name_hint)) }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            if (kind == "dates" || kind == "bucket") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { suggestions = !suggestions }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(suggestions, { suggestions = it })
                    Column { Text(t(R.string.lists_with_suggestions), fontWeight = FontWeight.Bold); Text(t(R.string.lists_with_suggestions_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = { busy = true; error = ""; scope.launch { error = create(kind, title.trim(), suggestions && (kind == "dates" || kind == "bucket")).orEmpty(); busy = false } },
                enabled = title.isNotBlank() && !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(t(R.string.lists_create), fontWeight = FontWeight.Bold) }
        }
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Einzelne Liste
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
private fun ListDetail(viewModel: AppViewModel, token: String, listId: String, partner: de.nicgeon.couplesapp.core.network.PartnerResponse?, partnerName: String, tick: Int, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<SharedListDetail?>(null) }
    var error by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var sheetItem by remember { mutableStateOf<SharedListItem?>(null) }
    var pick by remember { mutableStateOf<SharedListItem?>(null) }
    var showDone by remember { mutableStateOf(false) }
    var wishTab by rememberSaveable { mutableIntStateOf(0) }
    // Ein Wunsch des Partners, der als Gutschein verschenkt werden soll (erst nach Rückfrage)
    var giftItem by remember { mutableStateOf<SharedListItem?>(null) }
    var giftBusy by remember { mutableStateOf(false) }

    LaunchedEffect(tick, reload, listId) { api.sharedList(token, listId).onSuccess { detail = it; error = "" }.onFailure { if (detail == null) error = it.userMessage() } }
    val d = detail
    LaunchedEffect(d?.id, d?.kind, reload) {
        if (d?.kind == "dates" && pick == null) pick = api.randomListItem(token, listId).getOrNull()
    }
    fun refresh() { reload++ }
    fun act(block: suspend () -> Result<*>) { scope.launch { block().onFailure { error = it.userMessage() }; refresh() } }

    Column(Modifier.fillMaxSize()) {
        TopBar(d?.title ?: t(R.string.lists_title), onBack) {
            if (d != null) {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = t(R.string.lists_menu_cd)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(t(R.string.lists_menu_rename)) }, onClick = { menu = false; rename = d.title })
                    DropdownMenuItem(text = { Text(t(R.string.lists_menu_delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
        if (d == null) { Text(error.ifEmpty { t(R.string.voucher_lade) }, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); return@Column }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        val isWish = d.kind == "wish"
        val shown = if (isWish) d.items.filter { (wishTab == 0) == it.mine } else d.items
        val open = shown.filter { !it.done }; val done = shown.filter { it.done }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isWish) {
                item { WishTabs(wishTab, partnerName) { wishTab = it } }
                item {
                    if (wishTab == 1) SecretNote(partnerName)
                    else Text(t(R.string.wish_mine_hint, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
                }
                if (wishTab == 1 && shown.isEmpty()) item { Text(t(R.string.wish_empty_partner, partnerName), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
            } else if (d.kind == "dates") {
                item {
                    TodayCard(pick, onDo = { p -> act { api.patchListItem(token, listId, p.id, PatchItemBody(done = true)).also { pick = null; sheetItem = it.getOrNull() } } }, onOther = {
                        scope.launch {
                            var next: SharedListItem? = null
                            repeat(4) { if (next == null || next?.id == pick?.id) next = api.randomListItem(token, listId).getOrNull() }
                            pick = next
                        }
                    })
                }
            }
            item { Text(t(R.string.lists_open_count, open.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp)) }
            items(open, key = { it.id }) { it -> ItemRow(it, d.kind, partnerName, token, viewModel,
                onToggle = { act { api.patchListItem(token, listId, it.id, PatchItemBody(done = true)) } },
                onClick = { sheetItem = it },
                onReserve = { act { api.reserveListItem(token, listId, it.id, it.reserved != "me") } },
                onGift = { giftItem = it }) }
            if (done.isNotEmpty()) {
                item { Text(t(R.string.lists_done_count, done.size), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showDone = !showDone }.padding(vertical = 6.dp)) }
                if (showDone || d.kind != "free") items(done, key = { it.id }) { it -> ItemRow(it, d.kind, partnerName, token, viewModel, onToggle = { act { api.patchListItem(token, listId, it.id, PatchItemBody(done = false)) } }, onClick = { sheetItem = it }, onReserve = {}, onGift = {}) }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        if (!isWish || wishTab == 0) AddBar(if (isWish) t(R.string.lists_add_wish) else if (d.kind == "free") t(R.string.lists_add_item) else t(R.string.lists_add_idea)) { text -> act { api.addListItem(token, listId, text) } }
    }

    rename?.let { cur ->
        var text by remember { mutableStateOf(cur) }
        AlertDialog(onDismissRequest = { rename = null }, title = { Text(t(R.string.lists_menu_rename)) },
            text = { OutlinedTextField(text, { text = it.take(100) }, singleLine = true) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { act { api.renameList(token, listId, text.trim()) }; rename = null }) { Text(t(R.string.lists_save)) } },
            dismissButton = { TextButton(onClick = { rename = null }) { Text(t(R.string.common_abbrechen)) } })
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text(t(R.string.lists_delete_title)) }, text = { Text(t(R.string.lists_delete_text)) },
        confirmButton = { TextButton(onClick = { scope.launch { api.deleteList(token, listId).onSuccess { onBack() } ; confirmDelete = false } }) { Text(t(R.string.lists_menu_delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t(R.string.common_abbrechen)) } })
    sheetItem?.let { item ->
        ItemSheet(viewModel, token, listId, item, d?.kind ?: "free", partnerName, onDismiss = { sheetItem = null; refresh() })
    }
    giftItem?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!giftBusy) giftItem = null },
            title = { Text(t(R.string.wish_gift_title, item.text)) },
            text = { Text(t(R.string.wish_gift_text, partnerName)) },
            confirmButton = {
                TextButton(enabled = !giftBusy && partner != null, onClick = {
                    val p = partner ?: return@TextButton
                    scope.launch {
                        giftBusy = true
                        when (val r = viewModel.voucherRepository.create(p, de.nicgeon.couplesapp.points.voucherDraftFor(item.text))) {
                            is de.nicgeon.couplesapp.voucher.ActionResult.Done -> {
                                // Der Wunsch gilt danach als vergeben (für den Partner bleibt es verborgen, nur der Gutschein erscheint bei ihm)
                                if (item.reserved != "me") api.reserveListItem(token, listId, item.id, true)
                                giftItem = null; error = ""; refresh()
                            }
                            is de.nicgeon.couplesapp.voucher.ActionResult.Unsure -> { giftItem = null; error = r.message }
                            is de.nicgeon.couplesapp.voucher.ActionResult.Conflict -> { giftItem = null; error = r.message }
                            is de.nicgeon.couplesapp.voucher.ActionResult.Failed -> { giftItem = null; error = r.message }
                        }
                        giftBusy = false
                    }
                }) { Text(t(R.string.wish_gift_confirm)) }
            },
            dismissButton = { TextButton(enabled = !giftBusy, onClick = { giftItem = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

@Composable
private fun WishTabs(selected: Int, partnerName: String, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        listOf(t(R.string.wish_tab_mine), t(R.string.wish_tab_partner, partnerName)).forEachIndexed { i, label ->
            val on = selected == i
            Box(Modifier.weight(1f).height(48.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent).selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) }), contentAlignment = Alignment.Center) {
                Text(label, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SecretNote(partnerName: String) {
    val dark = CouplesTheme.extras.isDark
    val bg = if (dark) Color(0xFF3A2F2A) else Color(0xFFFFF3DD); val fg = if (dark) Color(0xFFFBE3B8) else Color(0xFF6B4310)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(bg).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = fg)
        Column { Text(t(R.string.wish_secret_title, partnerName), color = fg, fontWeight = FontWeight.Bold); Text(t(R.string.wish_secret_text), color = fg, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun TodayCard(pick: SharedListItem?, onDo: (SharedListItem) -> Unit, onOther: () -> Unit) {
    val dark = CouplesTheme.extras.isDark
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(famColor(MoodFamily.JOY), famColor(MoodFamily.AFFECTION)))).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (pick == null) { Text(t(R.string.lists_all_done), color = Color.White, fontWeight = FontWeight.Bold); return@Column }
        Text(t(R.string.lists_today), color = Color.White.copy(alpha = 0.95f), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
        Text(pick.text, color = Color.White, fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(onClick = { onDo(pick) }, shape = CircleShape, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = if (dark) Color(0xFFB8325F) else Color(0xFFD9547E))) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(t(R.string.lists_do_it), fontWeight = FontWeight.Bold)
            }
            Button(onClick = onOther, shape = CircleShape, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.22f), contentColor = Color.White)) {
                Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(t(R.string.lists_other_idea), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ItemRow(item: SharedListItem, kind: String, partnerName: String, token: String, viewModel: AppViewModel, onToggle: () -> Unit, onClick: () -> Unit, onReserve: () -> Unit, onGift: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val foreignWish = kind == "wish" && !item.mine
    val fresh = item.by == "partner" && !item.done && runCatching { java.time.Duration.between(Instant.parse(item.createdAt), Instant.now()).toHours() < 48 }.getOrDefault(false)
    Surface(shape = RoundedCornerShape(22.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(enabled = !foreignWish, onClick = onClick)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!foreignWish) {
                Box(
                    Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(if (item.done) famColor(MoodFamily.JOY) else Color.Transparent).border(2.dp, if (item.done) Color.Transparent else scheme.outlineVariant, RoundedCornerShape(9.dp))
                        .toggleable(value = item.done, role = Role.Checkbox, onValueChange = { onToggle() }).semantics { contentDescription = t(R.string.lists_checkbox_cd) },
                    contentAlignment = Alignment.Center
                ) { if (item.done) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textDecoration = if (item.done) TextDecoration.LineThrough else null, color = if (item.done) scheme.onSurfaceVariant else scheme.onSurface, modifier = Modifier.weight(1f, fill = false))
                    if (fresh) NewChip()
                }
                val sub = buildList {
                    if (item.done && item.doneAt != null) add(if (kind == "wish") t(R.string.wish_received, dateLabel(item.doneAt)) else t(R.string.item_done_on, dateLabel(item.doneAt)))
                    if (item.by == "partner" && kind != "wish") add(t(R.string.item_by, partnerName))
                    item.note?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                if (sub.isNotEmpty()) Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                if (foreignWish && !item.done) {
                    Spacer(Modifier.height(4.dp))
                    when (item.reserved) {
                        null -> Button(onClick = onReserve, shape = CircleShape, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Text(t(R.string.wish_reserve), fontWeight = FontWeight.Bold) }
                        "me" -> OutlinedButton(onClick = onReserve, shape = CircleShape, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp)); Text(t(R.string.wish_reserved_me), fontWeight = FontWeight.Bold) }
                        else -> Text(t(R.string.wish_reserved_other), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    }
                    // Der Wunsch lässt sich auch gleich als Gutschein verschenken (er landet bei BonBon)
                    if (item.reserved != "partner") TextButton(onClick = onGift, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(t(R.string.wish_gift_voucher), fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (item.photoId != null) RemoteThumb(viewModel, token, item.photoId, 52)
        }
    }
}

@Composable
private fun RemoteThumb(viewModel: AppViewModel, token: String, photoId: String, size: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bmp by remember(photoId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(photoId) { bmp = PhotoLoader.load(context, viewModel.apiClient, token, photoId, thumb = true, maxSide = size * 3) }
    Box(modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        bmp?.let { androidx.compose.foundation.Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun AddBar(hint: String, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(text, { text = it.take(200) }, placeholder = { Text(hint) }, singleLine = true, shape = CircleShape, modifier = Modifier.weight(1f))
        Box(Modifier.size(52.dp).clip(CircleShape).background(if (text.isBlank()) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary).clickable(enabled = text.isNotBlank()) { onAdd(text.trim()); text = "" }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, contentDescription = hint, tint = if (text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary)
        }
    }
}

// ----------------------------------------------------------------------------------------------------------------------------
// Punkt bearbeiten (Notiz, Foto aus den Erinnerungen, löschen)
// ----------------------------------------------------------------------------------------------------------------------------
@Composable
private fun ItemSheet(viewModel: AppViewModel, token: String, listId: String, item: SharedListItem, kind: String, partnerName: String, onDismiss: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf(item) }
    var note by remember { mutableStateOf(item.note.orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun patch(body: PatchItemBody) { scope.launch { api.patchListItem(token, listId, current.id, body).onSuccess { current = it; error = "" }.onFailure { error = it.userMessage() } } }
    ModalBottomSheet(onDismissRequest = {
        if (note.trim() != current.note.orEmpty()) scope.launch { api.patchListItem(token, listId, current.id, PatchItemBody(note = note.trim())); onDismiss() } else onDismiss()
    }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(current.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            val sub = buildList {
                if (current.done && current.doneAt != null) add(if (kind == "wish") t(R.string.wish_received, dateLabel(current.doneAt)) else t(R.string.item_done_on, dateLabel(current.doneAt)))
                if (current.doneBy == "partner") add(t(R.string.item_by, partnerName))
            }
            if (sub.isNotEmpty()) Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (current.photoId != null) {
                Box(Modifier.fillMaxWidth().height(170.dp)) {
                    RemoteThumbWide(viewModel, token, current.photoId!!)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { picking = true }, shape = CircleShape, modifier = Modifier.weight(1f)) { Text(t(R.string.item_photo_change)) }
                    OutlinedButton(onClick = { patch(PatchItemBody(clearPhoto = true)) }, shape = CircleShape, modifier = Modifier.weight(1f)) { Text(t(R.string.item_photo_remove)) }
                }
            } else if (kind != "wish") {
                OutlinedButton(onClick = { picking = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(t(R.string.item_photo_pick), fontWeight = FontWeight.Bold) }
            }
            OutlinedTextField(note, { note = it.take(500) }, placeholder = { Text(t(R.string.item_note_hint)) }, shape = RoundedCornerShape(16.dp), minLines = 2, modifier = Modifier.fillMaxWidth())
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (current.done) OutlinedButton(onClick = { patch(PatchItemBody(done = false)) }, shape = CircleShape, modifier = Modifier.weight(1f)) { Text(t(R.string.item_reopen)) }
                OutlinedButton(onClick = { scope.launch { api.deleteListItem(token, listId, current.id).onSuccess { onDismiss() } } }, shape = CircleShape, modifier = Modifier.weight(1f)) { Text(t(R.string.item_delete), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (picking) PhotoPicker(viewModel, token, onDismiss = { picking = false }) { id -> picking = false; patch(PatchItemBody(photoId = id)) }
}

@Composable
private fun RemoteThumbWide(viewModel: AppViewModel, token: String, photoId: String) {
    val context = LocalContext.current
    var bmp by remember(photoId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(photoId) { bmp = PhotoLoader.load(context, viewModel.apiClient, token, photoId, thumb = false, maxSide = 900) }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        bmp?.let { androidx.compose.foundation.Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun PhotoPicker(viewModel: AppViewModel, token: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var photos by remember { mutableStateOf<List<de.nicgeon.couplesapp.core.network.PhotoItem>?>(null) }
    LaunchedEffect(token) { photos = viewModel.apiClient.photos(token, limit = 60).getOrNull()?.items ?: emptyList() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            Text(t(R.string.picker_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp))
            val list = photos
            if (list != null && list.isEmpty()) Text(t(R.string.picker_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
            LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.height(420.dp)) {
                items(list.orEmpty(), key = { it.id }) { p -> RemoteThumb(viewModel, token, p.id, 110, Modifier.fillMaxWidth().clickable { onPick(p.id) }) }
            }
        }
    }
}
