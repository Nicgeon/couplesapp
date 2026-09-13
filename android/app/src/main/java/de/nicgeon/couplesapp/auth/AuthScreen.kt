package de.nicgeon.couplesapp.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
fun AuthScreen(viewModel: AppViewModel, onLoggedIn: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Login", "Registrieren")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Couples App", style = MaterialTheme.typography.headlineMedium)
        Spacer_(16)

        ServerAddressField(viewModel = viewModel)
        Spacer_(16)

        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }
        Spacer_(24)

        if (selectedTab == 0) {
            LoginForm(viewModel = viewModel, onLoggedIn = onLoggedIn)
        } else {
            RegisterForm(viewModel = viewModel, onLoggedIn = onLoggedIn)
        }
    }
}

/**
 * Standardmäßig eingeklappt, damit der Login-Flow nicht damit zugestellt
 * ist - aber direkt hier verfügbar, falls jemand (auf einem neuen Gerät,
 * z.B.) eine andere Server-Adresse braucht.
 */
@Composable
private fun ServerAddressField(viewModel: AppViewModel) {
    var expanded by remember { mutableStateOf(false) }
    var serverUrlInput by remember { mutableStateOf(viewModel.serverUrl) }

    Text(
        text = if (expanded) "▾ Server-Adresse ausblenden" else "▸ Server-Adresse ändern",
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.clickable { expanded = !expanded }
    )

    if (expanded) {
        Spacer_(8)
        OutlinedTextField(
            value = serverUrlInput,
            onValueChange = {
                serverUrlInput = it
                viewModel.changeServerUrl(it)
            },
            label = { Text("Server-Adresse") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LoginForm(viewModel: AppViewModel, onLoggedIn: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text("E-Mail") },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer_(8)
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Passwort") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer_(16)
    Button(onClick = {
        scope.launch {
            statusText = "Logge ein ..."
            viewModel.apiClient.login(email, password)
                .onSuccess {
                    viewModel.onLoggedIn(it.token, it.email)
                    onLoggedIn()
                }
                .onFailure { statusText = "Fehler: ${it.message}" }
        }
    }) {
        Text("Login")
    }

    if (statusText.isNotEmpty()) {
        Spacer_(16)
        Text(statusText)
    }
}

@Composable
private fun RegisterForm(viewModel: AppViewModel, onLoggedIn: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text("E-Mail") },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer_(8)
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Passwort") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer_(8)
    OutlinedTextField(
        value = passwordConfirm,
        onValueChange = { passwordConfirm = it },
        label = { Text("Passwort bestätigen") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer_(16)
    Button(onClick = {
        if (password != passwordConfirm) {
            statusText = "Die Passwörter stimmen nicht überein"
            return@Button
        }
        scope.launch {
            statusText = "Registriere ..."
            viewModel.apiClient.register(email, password)
                .onSuccess {
                    viewModel.onLoggedIn(it.token, it.email)
                    onLoggedIn()
                }
                .onFailure { statusText = "Fehler: ${it.message}" }
        }
    }) {
        Text("Registrieren")
    }

    if (statusText.isNotEmpty()) {
        Spacer_(16)
        Text(statusText)
    }
}

// Kleiner Helfer, um Spacer(Modifier.height(x.dp)) nicht ständig ausschreiben zu müssen.
@Composable
private fun Spacer_(heightDp: Int) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(heightDp.dp))
}
