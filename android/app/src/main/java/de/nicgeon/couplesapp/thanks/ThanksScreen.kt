package de.nicgeon.couplesapp.thanks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import java.time.Instant
import kotlin.random.Random

/**
 * Das Dankbarkeitsglas (Roadmap Punkt 24): lädt das Glas beim Öffnen und bei jeder Meldung dazu (auch der stillen), faltet auf, schickt Herzen, nimmt
 * eigene Zettel zurück, legt neue ins Glas und zieht einen alten zum Wiederlesen. Die Seiten selbst sind rein (`ThanksPages.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThanksScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val partnerStatus by remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partnerName = (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
    val myInitial = (viewModel.displayName?.trim().orEmpty().ifEmpty { viewModel.email.orEmpty() }).firstOrNull()?.uppercase() ?: "?"

    var overview by remember { mutableStateOf<ThanksOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var unfolded by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf(false) }
    var drawn by rememberSaveable { mutableStateOf<String?>(null) }

    fun accept(o: ThanksOverview) { overview = o; viewModel.thanksUnread = o.unread }
    suspend fun reload() {
        api.thanks(token).onSuccess { accept(it); loadError = "" }.onFailure { if (overview == null) loadError = it.userMessage() }
    }
    LaunchedEffect(token) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.THANKS) reload() } }

    fun act(call: suspend () -> Result<ThanksOverview>, onOk: () -> Unit = {}) {
        if (busy) return
        scope.launch {
            busy = true; error = ""
            call().onSuccess { accept(it); onOk() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
            busy = false
        }
    }
    val dayOf: (String) -> String = { ThanksLogic.dayLabel(it) }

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

    fun drawOne() { drawn = ThanksLogic.draw(o.notes, Instant.now(), Random.Default, exclude = drawn)?.id }

    ThanksPage(
        o, partnerName, myInitial, dayOf, busy, error,
        ThanksActions(
            onBack = onBack,
            // Auffalten holt erst den Text; das Blatt öffnet, sobald er da ist
            onUnfold = { n -> act({ api.thanksAction(token, n.id, "read") }, { unfolded = n.id }) },
            onWrite = { error = ""; writing = true },
            onDraw = { drawOne() },
            onHeart = { n -> act({ api.thanksAction(token, n.id, "heart") }) },
            onWithdraw = { n -> act({ api.withdrawThanks(token, n.id) }) }
        )
    )

    o.notes.firstOrNull { it.id == unfolded }?.let { n ->
        ModalBottomSheet(onDismissRequest = { unfolded = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            UnfoldContent(n, partnerName, dayOf(n.createdAt), busy, error) { act({ api.thanksAction(token, n.id, "heart") }) }
        }
    }
    o.notes.firstOrNull { it.id == drawn }?.let { n ->
        ModalBottomSheet(onDismissRequest = { drawn = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            DrawContent(n, partnerName, myInitial, dayOf(n.createdAt), canAgain = ThanksLogic.inJar(o).size >= 2) { drawOne() }
        }
    }
    if (writing) {
        ModalBottomSheet(onDismissRequest = { writing = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            WriteContent(o.textMax, partnerName, busy, error) { text, color -> act({ api.writeThanks(token, text, color) }, { writing = false }) }
        }
    }
}
