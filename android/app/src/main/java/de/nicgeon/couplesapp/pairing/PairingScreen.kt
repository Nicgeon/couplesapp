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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.mood.MoodSection
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairingScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return // sollte auf diesem Screen nie null sein
    val apiClient = viewModel.apiClient
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf<PartnerStatus>(PartnerStatus.Loading) }
    var inviteCode by remember { mutableStateOf<String?>(null) }
    var inviteExpiresAt by remember { mutableStateOf<String?>(null) }
    var joinCodeInput by remember { mutableStateOf("") }
    var actionText by remember { mutableStateOf("") }

    fun refreshPartnerStatus() {
        scope.launch {
            status = PartnerStatus.Loading
            status = apiClient.partnerStatus(token)
        }
    }

    LaunchedEffect(Unit) { refreshPartnerStatus() }

    // Falls die App über einen Einladungslink (couplesapp://join/<code>)
    // geöffnet wurde: Code ins Eingabefeld übernehmen, sobald dieser Screen
    // da ist (sichtbar wird das Feld erst im PartnerStatus.None-Zweig unten).
    LaunchedEffect(Unit) {
        viewModel.consumePendingJoinCode()?.let { joinCodeInput = it.uppercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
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
                        Text("Lade Partnerstatus …")
                    }
                }
            }

            is PartnerStatus.Found -> {
                val partner = currentStatus.partner
                val partnerLabel = partner.displayName ?: partner.email
                var showDatePicker by remember { mutableStateOf(false) }
                var anniversaryStatusText by remember { mutableStateOf("") }

                // Frei wählbares Jubiläumsdatum hat Vorrang vor dem
                // technischen Pairing-Zeitpunkt, falls gesetzt.
                val anniversaryInstant = remember(partner.anniversaryDate, partner.pairedAt) {
                    partner.anniversaryDate
                        ?.let { runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull() }
                        ?: runCatching { Instant.parse(partner.pairedAt) }.getOrNull()
                }
                val daysTogether = remember(anniversaryInstant) {
                    anniversaryInstant?.let { Duration.between(it, Instant.now()).toDays() }
                }

                ContentCard {
                    Text(
                        "Verbunden mit $partnerLabel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (daysTogether != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (daysTogether <= 0) {
                                "Seit heute ein Paar 💜"
                            } else {
                                "Seit $daysTogether ${if (daysTogether == 1L) "Tag" else "Tagen"} ein Paar 💜"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (partner.anniversaryDate != null) "Jubiläumsdatum ändern" else "Jubiläumsdatum festlegen")
                    }
                    if (anniversaryStatusText.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            anniversaryStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    MoodSection(apiClient = apiClient, token = token, partnerLabel = partnerLabel)
                }

                if (showDatePicker) {
                    val datePickerState = rememberDatePickerState(
                        initialSelectedDateMillis = anniversaryInstant?.toEpochMilli()
                    )
                    DatePickerDialog(
                        onDismissRequest = { showDatePicker = false },
                        confirmButton = {
                            TextButton(onClick = {
                                val millis = datePickerState.selectedDateMillis
                                showDatePicker = false
                                if (millis != null) {
                                    val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                                    anniversaryStatusText = "Speichere ..."
                                    scope.launch {
                                        apiClient.updateAnniversary(token, date.toString())
                                            .onSuccess {
                                                status = PartnerStatus.Found(it)
                                                anniversaryStatusText = ""
                                            }
                                            .onFailure { anniversaryStatusText = "Fehler: ${it.message}" }
                                    }
                                }
                            }) { Text("Übernehmen") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDatePicker = false }) { Text("Abbrechen") }
                        }
                    ) {
                        DatePicker(state = datePickerState)
                    }
                }
            }

            is PartnerStatus.None -> {
                ContentCard {
                    if (inviteCode == null) {
                        Text(
                            "Verbinde dich mit deinem Partner",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            scope.launch {
                                actionText = "Erzeuge Code …"
                                apiClient.invite(token)
                                    .onSuccess {
                                        inviteCode = it.code
                                        inviteExpiresAt = it.expiresAt
                                        actionText = ""
                                    }
                                    .onFailure { actionText = "Fehler: ${it.message}" }
                            }
                        }) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Einladungscode erzeugen")
                        }

                        Spacer(Modifier.height(24.dp))
                        Text("— oder —")
                        Spacer(Modifier.height(24.dp))

                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase() },
                            label = { Text("Code deines Partners") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            scope.launch {
                                actionText = "Verbinde …"
                                apiClient.join(token, joinCodeInput)
                                    .onSuccess {
                                        actionText = ""
                                        refreshPartnerStatus()
                                    }
                                    .onFailure { actionText = "Fehler: ${it.message}" }
                            }
                        }) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mit Partner verbinden")
                        }
                    } else {
                        Text("Dein Code: $inviteCode", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(4.dp))
                        Text("Gültig bis: $inviteExpiresAt")
                        Spacer(Modifier.height(16.dp))
                        Text("Gib diesen Code deinem Partner, oder teile den Einladungslink - beides verbindet euch.")
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            val link = "couplesapp://join/$inviteCode"
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Verbinde dich mit mir in der Couples-App: $link\n" +
                                        "(Funktioniert der Link nicht, weil die App noch nicht installiert ist: " +
                                        "Code manuell eingeben: $inviteCode)"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Einladung teilen"))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Einladung teilen")
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { refreshPartnerStatus() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Status aktualisieren")
                        }
                    }
                }
            }

            is PartnerStatus.Error -> {
                ContentCard {
                    Text("Fehler: ${currentStatus.message}")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { refreshPartnerStatus() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Erneut versuchen")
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
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), content = content)
    }
}
