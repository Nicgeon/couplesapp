package de.nicgeon.couplesapp.pairing

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.home.LivingRoomScreen
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

@Composable
fun PairingScreen(
    viewModel: AppViewModel,
    onOpenQuiz: () -> Unit,
    onOpenPet: (String?) -> Unit,
    onOpenVouchers: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenMemories: () -> Unit = {},
    onOpenDaily: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    onOpenLists: () -> Unit = {},
    onOpenDreams: () -> Unit = {},
    onOpenYearTalk: () -> Unit = {},
    onOpenWeekTalk: () -> Unit = {},
    onOpenAdventures: () -> Unit = {},
    onOpenThanks: () -> Unit = {},
    onOpenGoodNews: () -> Unit = {},
    onOpenQuarrel: () -> Unit = {},
    onOpenOffline: () -> Unit = {},
    onOpenCountdown: () -> Unit = {},
    onOpenPoints: () -> Unit = {},
    onOpenMoodHistory: () -> Unit = {},
    onOpenGames: () -> Unit = {}
) {
    val token = viewModel.token ?: return // sollte auf diesem Screen nie null sein

    val apiClient = viewModel.apiClient
    val pairingRepository = viewModel.pairingRepository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    var inviteCode by remember { mutableStateOf<String?>(null) }
    var inviteExpiresAt by remember { mutableStateOf<String?>(null) }
    var joinCodeInput by remember { mutableStateOf("") }
    var actionText by remember { mutableStateOf("") }

    // Erhöhen erzwingt eine neue Server-Abfrage (z.B. "Erneut versuchen"
    // nach einem Fehler) - lokale Cache-Änderungen (Join/Unpair) spiegeln
    // sich dagegen automatisch, weil der Flow unten dauerhaft an Room hängt.
    var refreshTrigger by remember { mutableIntStateOf(0) }
    val statusFlow = remember(pairingRepository, token, refreshTrigger) { pairingRepository.observePartnerStatus(token) }
    val statusResource by statusFlow.collectAsState(initial = Resource.Loading(null))
    val status = statusResource.data ?: PartnerStatus.Loading

    // Falls die App über einen Einladungslink (couplesapp://join/<code>)
    // geöffnet wurde: Code ins Eingabefeld übernehmen, sobald dieser Screen
    // da ist (sichtbar wird das Feld erst im PartnerStatus.None-Zweig unten).
    LaunchedEffect(Unit) {
        viewModel.consumePendingJoinCode()?.let { joinCodeInput = it.uppercase() }
    }

    // Mit verknüpftem Partner ist die Startseite das Wohnzimmer (eigene Szene statt Karten in einer Liste).
    (status as? PartnerStatus.Found)?.let { found ->
        LivingRoomScreen(
            viewModel = viewModel,
            token = token,
            partner = found.partner,
            onOpenQuiz = onOpenQuiz,
            onOpenPet = onOpenPet,
            onOpenVouchers = onOpenVouchers,
            onOpenAccount = onOpenAccount,
            onOpenMemories = onOpenMemories,
            onOpenDaily = onOpenDaily,
            onOpenReview = onOpenReview,
            onOpenLists = onOpenLists,
            onOpenDreams = onOpenDreams,
            onOpenYearTalk = onOpenYearTalk,
            onOpenWeekTalk = onOpenWeekTalk,
            onOpenAdventures = onOpenAdventures,
            onOpenThanks = onOpenThanks,
            onOpenGoodNews = onOpenGoodNews,
            onOpenQuarrel = onOpenQuarrel,
            onOpenOffline = onOpenOffline,
            onOpenCountdown = onOpenCountdown,
            onOpenPoints = onOpenPoints,
            onOpenMoodHistory = onOpenMoodHistory,
            onOpenGames = onOpenGames
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        when (val currentStatus = status) {
            is PartnerStatus.Loading -> {
                ContentCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(t(R.string.pairing_lade_partnerstatus))
                    }
                }
            }

            is PartnerStatus.Found -> Unit // oben bereits als Wohnzimmer gezeigt

            is PartnerStatus.None -> {
                ContentCard {
                    if (inviteCode == null) {
                        Text(
                            t(R.string.pairing_verbinde_dich_mit_deinem_partner),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            if (!isOnline) {
                                actionText = t(R.string.common_keine_verbindung)
                                return@Button
                            }
                            scope.launch {
                                actionText = t(R.string.pairing_erzeuge_code)
                                apiClient.invite(token)
                                    .onSuccess {
                                        inviteCode = it.code
                                        inviteExpiresAt = it.expiresAt
                                        actionText = ""
                                    }
                                    .onFailure { actionText = t(R.string.common_fehler, it.message) }
                            }
                        }) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t(R.string.pairing_einladungscode_erzeugen))
                        }

                        Spacer(Modifier.height(24.dp))
                        Text(t(R.string.pairing_oder))
                        Spacer(Modifier.height(24.dp))

                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase() },
                            label = { Text(t(R.string.pairing_code_deines_partners)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (!isOnline) {
                                actionText = t(R.string.common_keine_verbindung)
                                return@Button
                            }
                            scope.launch {
                                actionText = t(R.string.pairing_verbinde)
                                apiClient.join(token, joinCodeInput)
                                    .onSuccess {
                                        actionText = ""
                                        pairingRepository.onPartnerFound(PartnerStatus.Found(it))
                                    }
                                    .onFailure { actionText = t(R.string.common_fehler, it.message) }
                            }
                        }) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t(R.string.pairing_mit_partner_verbinden))
                        }
                    } else {
                        Text(t(R.string.pairing_dein_code, inviteCode), style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(t(R.string.pairing_gueltig_bis, inviteExpiresAt))
                        Spacer(Modifier.height(16.dp))
                        Text(t(R.string.pairing_gib_diesen_code_deinem_partner))
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            val link = "couplesapp://join/$inviteCode"
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    t(R.string.pairing_verbinde_dich_mit_mir_in, link) +
                                        t(R.string.pairing_funktioniert_der_link_nicht_weil) +
                                        t(R.string.pairing_code_manuell_eingeben, inviteCode)
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, t(R.string.pairing_einladung_teilen)))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t(R.string.pairing_einladung_teilen))
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { refreshTrigger++ }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t(R.string.pairing_status_aktualisieren))
                        }
                    }
                }
            }

            is PartnerStatus.Error -> {
                ContentCard {
                    Text(t(R.string.common_fehler, currentStatus.message))
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { refreshTrigger++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(t(R.string.common_erneut_versuchen))
                    }
                }
            }
        }

        if (actionText.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(actionText)
        }
    }
}

/** Einheitliche abgerundete Karte, in der der Hauptinhalt dieses Screens steckt. */
@Composable
private fun ContentCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), content = content)
    }
}
