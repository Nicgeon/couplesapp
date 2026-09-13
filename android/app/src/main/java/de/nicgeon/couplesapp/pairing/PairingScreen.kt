package de.nicgeon.couplesapp.pairing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.mood.MoodSection
import kotlinx.coroutines.launch

/**
 * Zeigt entweder den Pairing-Flow (Code erzeugen/eingeben) oder, sobald ein
 * Partner verknüpft ist, gleich den Mood-Bereich mit an - das ist der
 * "Start"-Tab der App.
 */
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
                Text("Lade Partnerstatus …")
            }

            is PartnerStatus.Found -> {
                Text("✅ Verbunden mit: ${currentStatus.partner.displayName ?: currentStatus.partner.email}")
                Spacer(Modifier.height(24.dp))
                MoodSection(apiClient = apiClient, token = token)
            }

            is PartnerStatus.None -> {
                if (inviteCode == null) {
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
                        Text("Status aktualisieren")
                    }
                }
            }

            is PartnerStatus.Error -> {
                Text("Fehler: ${currentStatus.message}")
                Spacer(Modifier.height(8.dp))
                Button(onClick = { refreshPartnerStatus() }) {
                    Text("Erneut versuchen")
                }
            }
        }

        if (actionText.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(actionText)
        }
    }
}
