package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.pairing.shownName
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private enum class VoucherFilter(val label: String) {
    FOR_ME(t(R.string.voucher_fuer_mich)),
    FROM_ME(t(R.string.voucher_von_mir)),
    ALL(t(R.string.voucher_alle))
}

/**
 * Gutscheine für das Paar, gespeichert in BonBon (siehe VoucherRepository). Der Tab braucht einen verknüpften
 * Partner - die Gruppe bei BonBon gehört zum Paar. Aktionen gehen nur online; die Liste zeigt offline den
 * zuletzt bekannten Stand.
 */
@Composable
fun VoucherScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return
    val pairingRepository = viewModel.pairingRepository
    val partnerFlow = remember(pairingRepository, token) { pairingRepository.observePartnerStatus(token) }
    val partnerResource by partnerFlow.collectAsState(initial = Resource.Loading(null))
    val status = partnerResource.data
    val settled = partnerResource !is Resource.Loading

    when {
        status is PartnerStatus.Found && settled -> VoucherHome(viewModel, status.partner)
        status is PartnerStatus.None && settled -> {
            // Nur bei bestätigtem Status (nicht bei gecachtem "Loading"), sonst würde ein veralteter Cache Sitzung und Liste verwerfen.
            LaunchedEffect(Unit) { viewModel.voucherRepository.onUnpaired() }
            VoucherInfo(t(R.string.voucher_verbinde_dich_zuerst_mit_deinem))
        }
        status is PartnerStatus.Error && settled -> VoucherInfo(t(R.string.voucher_der_partner_status_konnte_nicht, status.message))
        else -> VoucherInfo(null)
    }
}

/** Kopfzeile + Hinweis bzw. Ladeanzeige (message == null). */
@Composable
private fun VoucherInfo(message: String?) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text(t(R.string.common_gutscheine), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        if (message == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(t(R.string.voucher_lade))
            }
        } else {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoucherHome(viewModel: AppViewModel, partner: PartnerResponse) {
    val repo = viewModel.voucherRepository
    val scope = rememberCoroutineScope()
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()
    val vouchers by repo.vouchers.collectAsState(initial = emptyList())
    val sync by repo.sync.collectAsState()
    val partnerLabel = partner.shownName()

    var filter by rememberSaveable { mutableStateOf(VoucherFilter.FOR_ME) }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var showWeb by rememberSaveable { mutableStateOf(false) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var redeemTarget by remember { mutableStateOf<Voucher?>(null) }
    var cancelTarget by remember { mutableStateOf<Voucher?>(null) }

    // Cache sofort zeigen, danach pollen - nur solange der Screen sichtbar ist (nicht im Hintergrund).
    LaunchedEffect(repo) { repo.restore() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(repo, partner.partnerId, partner.pairedAt, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Eine Live-Meldung lädt die Liste sofort nach; das Polling bleibt als Rückfallweg
            launch { de.nicgeon.couplesapp.push.PushBus.events.collect { if (it.type?.isVoucher != false) repo.refresh(partner) } }
            repo.pollLoop(partner)
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            delay(4_000)
            message = null
        }
    }
    BackHandler(enabled = showCreate) { showCreate = false }

    if (showCreate) {
        VoucherCreateScreen(
            partnerLabel = partnerLabel,
            onBack = { showCreate = false },
            onCreate = { draft ->
                val result = repo.create(partner, draft)
                if (result is ActionResult.Done || result is ActionResult.Unsure) {
                    filter = VoucherFilter.FROM_ME
                    message = if (result is ActionResult.Unsure) result.message else t(R.string.voucher_verschenkt)
                    showCreate = false
                }
                result
            }
        )
        return
    }

    fun act(voucher: Voucher, action: VoucherAction) {
        if (!isOnline) {
            message = t(R.string.common_keine_verbindung)
            return
        }
        busyId = voucher.id
        scope.launch {
            val result = repo.act(partner, voucher.id, action)
            busyId = null
            message = when (result) {
                ActionResult.Done -> when (action) {
                    VoucherAction.REDEEM -> t(R.string.voucher_angefragt_sieht_es_jetzt, partnerLabel)
                    VoucherAction.WITHDRAW -> t(R.string.voucher_anfrage_zurueckgezogen)
                    VoucherAction.CONFIRM -> t(R.string.voucher_als_eingeloest_markiert)
                    VoucherAction.DECLINE -> t(R.string.voucher_abgelehnt_der_gutschein_bleibt_offen)
                    VoucherAction.CANCEL -> t(R.string.voucher_gutschein_zurueckgezogen)
                }
                is ActionResult.Conflict -> result.message
                is ActionResult.Unsure -> result.message
                is ActionResult.Failed -> result.message
            }
        }
    }

    val shown = remember(vouchers, filter) {
        vouchers.filter {
            when (filter) {
                VoucherFilter.FOR_ME -> it.isRecipient
                VoucherFilter.FROM_ME -> it.isGiver
                VoucherFilter.ALL -> true
            }
        }.sortedForDisplay()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text(t(R.string.common_gutscheine), style = MaterialTheme.typography.headlineMedium, fontSize = 36.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            t(R.string.voucher_verschenkt_euch_kleinigkeiten_fruehs),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))

        if (!sync.notConfigured) {
            Button(
                onClick = { showCreate = true },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(t(R.string.voucher_gutschein_verschenken))
            }
            Spacer(Modifier.height(14.dp))
            // Filter als Pillen-Leiste: die gewählte Pille hebt sich hell von der Leiste ab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp)
            ) {
                VoucherFilter.entries.forEach { option ->
                    val selected = filter == option
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                            .selectable(selected = selected, role = Role.Tab, onClick = { filter = option })
                    ) {
                        Text(
                            option.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        message?.let {
            Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
        }

        when {
            sync.notConfigured -> Text(t(R.string.voucher_gutscheine_sind_auf_diesem_server))

            shown.isEmpty() && vouchers.isEmpty() && !sync.loadedOnce -> {
                if (sync.problem == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(t(R.string.voucher_lade_gutscheine))
                    }
                } else {
                    Text(sync.problem.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { scope.launch { repo.refresh(partner) } }) { Text(t(R.string.common_erneut_versuchen)) }
                }
            }

            shown.isEmpty() -> Text(
                when (filter) {
                    VoucherFilter.FOR_ME -> t(R.string.voucher_noch_nichts_fuer_dich_dabei)
                    VoucherFilter.FROM_ME -> t(R.string.voucher_du_hast_noch_nichts_verschenkt)
                    VoucherFilter.ALL -> t(R.string.voucher_noch_keine_gutscheine)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            else -> {
                if (sync.problem != null) {
                    Text(
                        t(R.string.voucher_zuletzt_bekannter_stand, sync.problem),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                }
                shown.forEach { voucher ->
                    VoucherTicket(
                        voucher = voucher,
                        partnerLabel = partnerLabel,
                        busy = busyId == voucher.id,
                        actionsEnabled = isOnline,
                        onAction = { action ->
                            when (action) {
                                VoucherAction.REDEEM -> redeemTarget = voucher
                                VoucherAction.CANCEL -> cancelTarget = voucher
                                else -> act(voucher, action)
                            }
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
        // Das Konto bei BonBon im Web (Gutscheine auch am Rechner sehen): früher unter Konto, jetzt dort, wo die Gutscheine sind
        if (!sync.notConfigured) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showWeb = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(t(R.string.account_gutscheine_im_web))
            }
        }
    }

    if (showWeb) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showWeb = false },
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t(R.string.account_gutscheine_im_web), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                WebAccountSection(viewModel = viewModel, partner = partner)
            }
        }
    }

    redeemTarget?.let { voucher ->
        AlertDialog(
            onDismissRequest = { redeemTarget = null },
            title = { Text(t(R.string.voucher_einloesen_2, voucher.title)) },
            text = { Text(t(R.string.voucher_sieht_deine_anfrage_und_bestaetigt, partnerLabel)) },
            confirmButton = {
                TextButton(onClick = {
                    redeemTarget = null
                    act(voucher, VoucherAction.REDEEM)
                }) { Text(t(R.string.voucher_einloesen)) }
            },
            dismissButton = { TextButton(onClick = { redeemTarget = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }

    cancelTarget?.let { voucher ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text(t(R.string.voucher_gutschein_zurueckziehen)) },
            text = { Text(t(R.string.voucher_er_verschwindet_fuer_das_laesst, partnerLabel)) },
            confirmButton = {
                TextButton(onClick = {
                    cancelTarget = null
                    act(voucher, VoucherAction.CANCEL)
                }) { Text(t(R.string.voucher_zurueckziehen)) }
            },
            dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}
