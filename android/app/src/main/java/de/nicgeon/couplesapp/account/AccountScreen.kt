package de.nicgeon.couplesapp.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(viewModel: AppViewModel, onLoggedOut: () -> Unit) {
    val token = viewModel.token ?: return
    val apiClient = viewModel.apiClient
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf("") }
    var notificationsEnabled by remember { mutableStateOf(viewModel.notificationsEnabled) }
    var profileStatusText by remember { mutableStateOf("") }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newPasswordConfirm by remember { mutableStateOf("") }
    var passwordStatusText by remember { mutableStateOf("") }

    var serverUrlInput by remember { mutableStateOf(viewModel.serverUrl) }
    var serverStatusText by remember { mutableStateOf("") }

    // Lädt einmal beim Öffnen des Screens das aktuelle Profil vom Server,
    // damit displayName/notificationsEnabled auch nach einem Neustart der
    // App (bzw. Wechsel des Tabs) korrekt angezeigt werden.
    LaunchedEffect(Unit) {
        apiClient.account(token).onSuccess {
            displayName = it.displayName ?: ""
            notificationsEnabled = it.notificationsEnabled
            viewModel.updateProfile(it.displayName, it.notificationsEnabled)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Account", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(viewModel.email ?: "")
        Spacer(Modifier.height(24.dp))

        // --- Profil ---
        Text("Profil", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Anzeigename") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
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
        Spacer(Modifier.height(8.dp))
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

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(24.dp))

        // --- Passwort ändern ---
        Text("Passwort ändern", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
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
        Spacer(Modifier.height(8.dp))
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

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(24.dp))

        // --- Server-Adresse (fortgeschritten, meist nicht nötig zu ändern) ---
        Text("Server-Adresse", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = serverUrlInput,
            onValueChange = { serverUrlInput = it },
            label = { Text("Server-Adresse") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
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

        Spacer(Modifier.height(32.dp))
        OutlinedButton(onClick = {
            viewModel.logout()
            onLoggedOut()
        }) {
            Text("Abmelden")
        }
    }
}
