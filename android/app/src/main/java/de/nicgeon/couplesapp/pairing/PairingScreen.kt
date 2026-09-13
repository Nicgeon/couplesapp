package de.nicgeon.couplesapp.pairing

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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.mood.MoodSection
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

@Composable
fun PairingScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return // sollte auf diesem Screen nie null sein
    val apiClient = viewModel.apiClient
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
                val partnerLabel = currentStatus.partner.displayName ?: currentStatus.partner.email
                val daysTogether = remember(currentStatus.partner.pairedAt) {
                    runCatching {
                        val paired = Instant.parse(currentStatus.partner.pairedAt)
                        Duration.between(paired, Instant.now()).toDays()
                    }.getOrNull()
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
                    Spacer(Modifier.height(20.dp))
                    MoodSection(apiClient = apiClient, token = token, partnerLabel = partnerLabel)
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
                        Text("Gib diesen Code deinem Partner, damit er/sie ihn in seiner/ihrer App eingibt.")
                        Spacer(Modifier.height(16.dp))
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
