package de.nicgeon.couplesapp.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch

private enum class AuthMode { LOGIN, REGISTER, FORGOT_PASSWORD }

@Composable
fun AuthScreen(viewModel: AppViewModel, onLoggedIn: () -> Unit) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Couples App", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer_(16)

        ServerAddressField(viewModel = viewModel)
        Spacer_(16)

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                when (mode) {
                    AuthMode.FORGOT_PASSWORD -> {
                        ForgotPasswordForm(
                            viewModel = viewModel,
                            onBackToLogin = { mode = AuthMode.LOGIN }
                        )
                    }
                    else -> {
                        val tabs = listOf("Login", "Registrieren")
                        val selectedTab = if (mode == AuthMode.LOGIN) 0 else 1
                        TabRow(selectedTabIndex = selectedTab) {
                            tabs.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { mode = if (index == 0) AuthMode.LOGIN else AuthMode.REGISTER },
                                    text = { Text(title) }
                                )
                            }
                        }
                        Spacer_(20)

                        if (mode == AuthMode.LOGIN) {
                            LoginForm(
                                viewModel = viewModel,
                                onLoggedIn = onLoggedIn,
                                onForgotPassword = { mode = AuthMode.FORGOT_PASSWORD }
                            )
                        } else {
                            RegisterForm(viewModel = viewModel, onLoggedIn = onLoggedIn)
                        }
                    }
                }
            }
        }
    }
}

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
private fun LoginForm(
    viewModel: AppViewModel,
    onLoggedIn: () -> Unit,
    onForgotPassword: () -> Unit
) {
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
    Spacer_(8)
    Text(
        text = "Passwort vergessen?",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable { onForgotPassword() }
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

@Composable
private fun ForgotPasswordForm(viewModel: AppViewModel, onBackToLogin: () -> Unit) {
    var step by remember { mutableIntStateOf(1) }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newPasswordConfirm by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Text("Passwort zurücksetzen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer_(16)

    if (step == 1) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("E-Mail") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer_(16)
        Button(onClick = {
            scope.launch {
                statusText = "Sende Code ..."
                viewModel.apiClient.forgotPassword(email)
                    .onSuccess {
                        statusText = ""
                        step = 2
                    }
                    .onFailure { statusText = "Fehler: ${it.message}" }
            }
        }) {
            Text("Code anfordern")
        }
    } else {
        Text("Falls für $email ein Account existiert, wurde ein Code per E-Mail geschickt.")
        Spacer_(12)
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text("Code aus der E-Mail") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer_(8)
        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            label = { Text("Neues Passwort") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer_(8)
        OutlinedTextField(
            value = newPasswordConfirm,
            onValueChange = { newPasswordConfirm = it },
            label = { Text("Neues Passwort bestätigen") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer_(16)
        Button(onClick = {
            if (newPassword != newPasswordConfirm) {
                statusText = "Die neuen Passwörter stimmen nicht überein"
                return@Button
            }
            scope.launch {
                statusText = "Setze Passwort zurück ..."
                viewModel.apiClient.resetPassword(email, code, newPassword)
                    .onSuccess {
                        statusText = "Passwort geändert - du kannst dich jetzt einloggen."
                        onBackToLogin()
                    }
                    .onFailure { statusText = "Fehler: ${it.message}" }
            }
        }) {
            Text("Passwort zurücksetzen")
        }
    }

    if (statusText.isNotEmpty()) {
        Spacer_(12)
        Text(statusText)
    }

    Spacer_(20)
    Text(
        text = "← Zurück zum Login",
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable { onBackToLogin() }
    )
}

@Composable
private fun Spacer_(heightDp: Int) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(heightDp.dp))
}
