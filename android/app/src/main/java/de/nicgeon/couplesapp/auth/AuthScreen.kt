package de.nicgeon.couplesapp.auth

import de.nicgeon.couplesapp.core.network.userMessage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private enum class AuthMode { LOGIN, REGISTER, FORGOT_PASSWORD }

@Composable
fun AuthScreen(viewModel: AppViewModel) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    // Ohne gewählten Server (erster Start) zuerst die Frage danach; „Ändern“ führt dorthin zurück
    var choosingServer by rememberSaveable { mutableStateOf(!viewModel.hasServer) }

    // Bis an den Rand gezeichnet: Statusleiste und Tastatur selbst einrechnen, und scrollen, damit bei offener Tastatur alles erreichbar bleibt
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AuthHeader(showTagline = choosingServer)

        if (choosingServer) {
            ServerStep(viewModel, onDone = { choosingServer = false })
            return@Column
        }

        ConnectedChip(ServerAddress.hostOf(viewModel.serverUrl), onChange = { choosingServer = true })

        Card(
            shape = MaterialTheme.shapes.large,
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
                        val tabs = listOf(t(R.string.auth_login), t(R.string.auth_registrieren))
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
                                onForgotPassword = { mode = AuthMode.FORGOT_PASSWORD }
                            )
                        } else {
                            RegisterForm(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}

/** Die Frage nach dem Server mit Prüfung: erst ohne Netz (Adresse, nur https), dann `GET /ping`. Gilt sie, wird sie gespeichert. */
@Composable
private fun ServerStep(viewModel: AppViewModel, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var value by rememberSaveable { mutableStateOf(viewModel.serverUrl) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<ServerAddress.Check?>(null) }

    fun submit() {
        if (busy) return
        val url = ServerAddress.normalize(value)
        ServerAddress.precheck(url, de.nicgeon.couplesapp.BuildConfig.DEBUG)?.let { problem = it; return }
        busy = true
        problem = null
        scope.launch {
            val result = viewModel.checkServer(url!!)
            busy = false
            if (result == ServerAddress.Check.OK) {
                viewModel.changeServerUrl(url)
                onDone()
            } else problem = result
        }
    }

    ServerStepContent(
        value = value,
        onValueChange = { value = it; problem = null },
        busy = busy,
        problem = problem,
        onContinue = ::submit,
        onHelp = { runCatching { uriHandler.openUri(ServerAddress.HOSTING_GUIDE) } }
    )
}

@Composable
private fun LoginForm(
    viewModel: AppViewModel,
    onForgotPassword: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text(t(R.string.common_e_mail)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress }
    )
    Spacer_(8)
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text(t(R.string.common_passwort)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password }
    )
    Spacer_(8)
    Text(
        text = t(R.string.auth_passwort_vergessen),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(role = Role.Button) { onForgotPassword() }.heightIn(min = 48.dp).wrapContentHeight()
    )
    Spacer_(16)
    Button(onClick = {
        scope.launch {
            statusText = t(R.string.auth_logge_ein)
            viewModel.apiClient.login(email, password)
                .onSuccess { viewModel.onLoggedIn(it.token, it.email, it.refreshToken) }
                .onFailure { statusText = t(R.string.common_fehler, it.userMessage()) }
        }
    }) {
        Text(t(R.string.auth_login))
    }

    if (statusText.isNotEmpty()) {
        Spacer_(16)
        Text(statusText)
    }
}

@Composable
private fun RegisterForm(viewModel: AppViewModel) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    OutlinedTextField(
        value = email,
        onValueChange = { email = it },
        label = { Text(t(R.string.common_e_mail)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress }
    )
    Spacer_(8)
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text(t(R.string.common_passwort)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.NewPassword }
    )
    Spacer_(8)
    OutlinedTextField(
        value = passwordConfirm,
        onValueChange = { passwordConfirm = it },
        label = { Text(t(R.string.auth_passwort_bestaetigen)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.NewPassword }
    )
    Spacer_(16)
    Button(onClick = {
        if (password != passwordConfirm) {
            statusText = t(R.string.auth_die_passwoerter_stimmen_nicht_uebere)
            return@Button
        }
        scope.launch {
            statusText = t(R.string.auth_registriere)
            viewModel.apiClient.register(email, password)
                .onSuccess { viewModel.onLoggedIn(it.token, it.email, it.refreshToken, registered = true) }
                .onFailure { statusText = t(R.string.common_fehler, it.userMessage()) }
        }
    }) {
        Text(t(R.string.auth_registrieren))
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

    Text(t(R.string.auth_passwort_zuruecksetzen), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer_(16)

    if (step == 1) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(t(R.string.common_e_mail)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress }
        )
        Spacer_(16)
        Button(onClick = {
            scope.launch {
                statusText = t(R.string.auth_sende_code)
                viewModel.apiClient.forgotPassword(email)
                    .onSuccess {
                        statusText = ""
                        step = 2
                    }
                    .onFailure { statusText = t(R.string.common_fehler, it.userMessage()) }
            }
        }) {
            Text(t(R.string.auth_code_anfordern))
        }
    } else {
        Text(t(R.string.auth_falls_fuer_ein_account_existiert, email))
        Spacer_(12)
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text(t(R.string.auth_code_aus_der_e_mail)) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer_(8)
        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            label = { Text(t(R.string.auth_neues_passwort)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.NewPassword }
        )
        Spacer_(8)
        OutlinedTextField(
            value = newPasswordConfirm,
            onValueChange = { newPasswordConfirm = it },
            label = { Text(t(R.string.common_neues_passwort_bestaetigen)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.NewPassword }
        )
        Spacer_(16)
        Button(onClick = {
            if (newPassword != newPasswordConfirm) {
                statusText = t(R.string.common_die_neuen_passwoerter_stimmen_nicht)
                return@Button
            }
            scope.launch {
                statusText = t(R.string.auth_setze_passwort_zurueck)
                viewModel.apiClient.resetPassword(email, code, newPassword)
                    .onSuccess {
                        statusText = t(R.string.auth_passwort_geaendert_du_kannst_dich)
                        onBackToLogin()
                    }
                    .onFailure { statusText = t(R.string.common_fehler, it.userMessage()) }
            }
        }) {
            Text(t(R.string.auth_passwort_zuruecksetzen))
        }
    }

    if (statusText.isNotEmpty()) {
        Spacer_(12)
        Text(statusText)
    }

    Spacer_(20)
    Text(
        text = t(R.string.auth_zurueck_zum_login),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(role = Role.Button) { onBackToLogin() }.heightIn(min = 48.dp).wrapContentHeight()
    )
}

@Composable
private fun Spacer_(heightDp: Int) {
    androidx.compose.foundation.layout.Spacer(Modifier.height(heightDp.dp))
}
