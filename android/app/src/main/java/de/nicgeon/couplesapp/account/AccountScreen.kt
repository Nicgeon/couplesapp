package de.nicgeon.couplesapp.account

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.about.AboutScreen
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.quiz.QuizBuilderScreen
import de.nicgeon.couplesapp.voucher.WebAccountSection
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(viewModel: AppViewModel) {
    var showQuizBuilder by remember { mutableStateOf(false) }
    var quizListRefreshTrigger by remember { mutableStateOf(0) }
    var showAbout by remember { mutableStateOf(false) }

    if (showQuizBuilder) {
        QuizBuilderScreen(
            viewModel = viewModel,
            onDone = {
                showQuizBuilder = false
                quizListRefreshTrigger++
            }
        )
        return
    }

    if (showAbout) {
        AboutScreen(onBack = { showAbout = false })
        return
    }

    val token = viewModel.token ?: return
    val apiClient = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var customQuizPacks by remember { mutableStateOf<List<QuizPackResponse>>(emptyList()) }
    var customQuizStatusText by remember { mutableStateOf("") }

    var displayName by remember { mutableStateOf("") }
    var notificationsEnabled by remember { mutableStateOf(viewModel.notificationsEnabled) }
    var profileStatusText by remember { mutableStateOf("") }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newPasswordConfirm by remember { mutableStateOf("") }
    var passwordStatusText by remember { mutableStateOf("") }

    var serverUrlInput by remember { mutableStateOf(viewModel.serverUrl) }
    var serverStatusText by remember { mutableStateOf("") }

    var partnerStatus by remember { mutableStateOf<PartnerStatus>(PartnerStatus.Loading) }
    var showDatePicker by remember { mutableStateOf(false) }
    var anniversaryStatusText by remember { mutableStateOf("") }
    var showUnpairConfirm by remember { mutableStateOf(false) }
    var unpairStatusText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apiClient.account(token).onSuccess {
            displayName = it.displayName ?: ""
            notificationsEnabled = it.notificationsEnabled
            viewModel.updateProfile(it.displayName, it.notificationsEnabled)
        }
        partnerStatus = apiClient.partnerStatus(token)
    }

    LaunchedEffect(quizListRefreshTrigger) {
        apiClient.quizPacks(token).onSuccess { packs ->
            customQuizPacks = packs.filter { it.isCustom }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Account", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(viewModel.email ?: "", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(20.dp))

        ExpandableSectionCard(title = "Profil") {
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Anzeigename") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Benachrichtigungen")
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = { checked ->
                        notificationsEnabled = checked
                        scope.launch {
                            apiClient.updateProfile(token, notificationsEnabled = checked)
                                .onSuccess { viewModel.updateProfile(it.displayName, it.notificationsEnabled) }
                        }
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                scope.launch {
                    profileStatusText = "Speichere ..."
                    apiClient.updateProfile(token, displayName = displayName)
                        .onSuccess {
                            viewModel.updateProfile(it.displayName, it.notificationsEnabled)
                            profileStatusText = "Gespeichert"
                        }
                        .onFailure { profileStatusText = "Fehler: ${it.message}" }
                }
            }) {
                Text("Anzeigename speichern")
            }
            if (profileStatusText.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(profileStatusText)
            }
        }

        Spacer(Modifier.height(16.dp))

        ExpandableSectionCard(title = "Passwort ändern") {
            OutlinedTextField(
                value = currentPassword,
                onValueChange = { currentPassword = it },
                label = { Text("Aktuelles Passwort") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("Neues Passwort") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newPasswordConfirm,
                onValueChange = { newPasswordConfirm = it },
                label = { Text("Neues Passwort bestätigen") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                if (newPassword != newPasswordConfirm) {
                    passwordStatusText = "Die neuen Passwörter stimmen nicht überein"
                    return@Button
                }
                scope.launch {
                    passwordStatusText = "Ändere Passwort ..."
                    apiClient.changePassword(token, currentPassword, newPassword)
                        .onSuccess {
                            passwordStatusText = "Passwort geändert"
                            currentPassword = ""
                            newPassword = ""
                            newPasswordConfirm = ""
                        }
                        .onFailure { passwordStatusText = "Fehler: ${it.message}" }
                }
            }) {
                Text("Passwort ändern")
            }
            if (passwordStatusText.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(passwordStatusText)
            }
        }

        Spacer(Modifier.height(16.dp))

        ExpandableSectionCard(title = "Server-Adresse") {
            OutlinedTextField(
                value = serverUrlInput,
                onValueChange = { serverUrlInput = it },
                label = { Text("Server-Adresse") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                viewModel.changeServerUrl(serverUrlInput)
                serverStatusText = "Gespeichert (gilt bis zum nächsten App-Neustart)"
            }) {
                Text("Server-Adresse übernehmen")
            }
            if (serverStatusText.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(serverStatusText)
            }
        }

        Spacer(Modifier.height(16.dp))

        ExpandableSectionCard(title = "Eigene Quizzes") {
            if (customQuizPacks.isEmpty()) {
                Text(
                    "Noch keine eigenen Quizzes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
            } else {
                customQuizPacks.forEach { pack ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(pack.title, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = {
                            scope.launch {
                                apiClient.deleteQuizPack(token, pack.id)
                                    .onSuccess { quizListRefreshTrigger++ }
                                    .onFailure { customQuizStatusText = "Fehler: ${it.message}" }
                            }
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "\"${pack.title}\" löschen")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Button(onClick = { showQuizBuilder = true }) {
                Text("+ Neues Quiz erstellen")
            }
            if (customQuizStatusText.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(customQuizStatusText, style = MaterialTheme.typography.labelSmall)
            }
        }

        val partner = (partnerStatus as? PartnerStatus.Found)?.partner
        if (partner != null) {
            Spacer(Modifier.height(16.dp))

            ExpandableSectionCard(title = "Partner-Verbindung") {
                Text(
                    "Verbunden mit ${partner.displayName ?: partner.email}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))

                OutlinedButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (partner.anniversaryDate != null) "Jubiläumsdatum ändern" else "Jubiläumsdatum festlegen")
                }
                if (anniversaryStatusText.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(anniversaryStatusText, style = MaterialTheme.typography.labelSmall)
                }

                Spacer(Modifier.height(20.dp))
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { showUnpairConfirm = true }
                ) {
                    Text("Paar auflösen")
                }
                if (unpairStatusText.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(unpairStatusText, style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.height(16.dp))
            ExpandableSectionCard(title = "Gutscheine im Web") {
                WebAccountSection(viewModel = viewModel, partner = partner)
            }

            if (showDatePicker) {
                val anniversaryInstant = partner.anniversaryDate
                    ?.let { runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull() }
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
                                            partnerStatus = PartnerStatus.Found(it)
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

            if (showUnpairConfirm) {
                AlertDialog(
                    onDismissRequest = { showUnpairConfirm = false },
                    title = { Text("Paar auflösen?") },
                    text = {
                        Text(
                            "Ihr werdet getrennt und könnt euch danach jeweils neu mit jemandem " +
                                "verbinden. Eure gemeinsamen Paar-Daten (Verbindungsdatum, " +
                                "Jubiläumsdatum) werden nach 30 Tagen endgültig gelöscht."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showUnpairConfirm = false
                            scope.launch {
                                unpairStatusText = "Trenne ..."
                                apiClient.unpair(token)
                                    .onSuccess {
                                        partnerStatus = PartnerStatus.None
                                        unpairStatusText = ""
                                        // Sonst zeigt der Start-Tab bis zum nächsten
                                        // eigenen Fetch weiter den alten Partner.
                                        viewModel.pairingRepository.onUnpaired()
                                        // Gutscheine gehören zum Paar: Sitzung und Cache verwerfen.
                                        viewModel.voucherRepository.onUnpaired()
                                    }
                                    .onFailure { unpairStatusText = "Fehler: ${it.message}" }
                            }
                        }) { Text("Trennen") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showUnpairConfirm = false }) { Text("Abbrechen") }
                    }
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        OutlinedButton(onClick = { viewModel.logout() }) {
            Text("Abmelden")
        }

        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { showAbout = true }) {
            Text("ℹ️ Über")
        }
    }
}

/** Ausklappbare Karte für eine Einstellungs-Gruppe - startet eingeklappt. */
@Composable
private fun ExpandableSectionCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Einklappen" else "Ausklappen"
                )
            }
            if (expanded) {
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}
