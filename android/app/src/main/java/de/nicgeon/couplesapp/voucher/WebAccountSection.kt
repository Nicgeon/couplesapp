package de.nicgeon.couplesapp.voucher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private const val MIN_PASSWORD = 10
private const val MAX_PASSWORD = 200

/**
 * Inhalt der Account-Karte "Gutscheine im Web": Die Gutscheine liegen bei BonBon; wer sie zusätzlich im
 * Browser nutzen will, setzt hier E-Mail und Passwort für das (bisher nur per App erreichbare) Konto.
 * Es ist derselbe Datensatz, alles bleibt wie es ist.
 */
@Composable
fun WebAccountSection(viewModel: AppViewModel, partner: PartnerResponse) {
    val repo = viewModel.voucherRepository
    var state by remember { mutableStateOf<WebAccountResult?>(null) }
    var reload by remember { mutableStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(repo, partner.partnerId, partner.pairedAt, reload) {
        state = null
        state = repo.webAccount(partner)
    }

    Text(
        t(R.string.voucher_du_kannst_eure_gutscheine_zusaetzlic) +
            t(R.string.voucher_e_mail_und_passwort_die),
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(12.dp))

    when (val s = state) {
        null -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text(t(R.string.voucher_lade))
        }

        WebAccountResult.NotConfigured ->
            Text(t(R.string.voucher_gutscheine_sind_auf_diesem_server), color = MaterialTheme.colorScheme.onSurfaceVariant)

        is WebAccountResult.Failed -> Column {
            Text(s.message, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { reload++ }) { Text(t(R.string.common_erneut_versuchen)) }
        }

        is WebAccountResult.Loaded -> if (s.state.activated) {
            Text(t(R.string.voucher_aktiviert_fuer, s.state.email), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                t(R.string.voucher_anmelden_kannst_du_dich_unter, s.state.baseUrl),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Button(onClick = { showDialog = true }) { Text(t(R.string.voucher_web_zugang_einrichten)) }
        }
    }

    if (showDialog) {
        ClaimDialog(
            onDismiss = { showDialog = false },
            onClaim = { email, password -> repo.claim(partner, email, password) },
            onDone = {
                showDialog = false
                reload++
            }
        )
    }
}

@Composable
private fun ClaimDialog(
    onDismiss: () -> Unit,
    onClaim: suspend (email: String, password: String) -> ClaimResult,
    onDone: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val valid = email.contains('@') && email.trim().length >= 5 && password.length in MIN_PASSWORD..MAX_PASSWORD

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t(R.string.voucher_web_zugang_einrichten)) },
        text = {
            Column {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(t(R.string.common_e_mail)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(t(R.string.voucher_passwort_mind_zeichen, MIN_PASSWORD)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    t(R.string.voucher_bonbon_hat_noch_kein_passwort),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !busy,
                onClick = {
                    error = null
                    busy = true
                    scope.launch {
                        val result = onClaim(email, password)
                        busy = false
                        password = "" // nicht länger im Speicher der Oberfläche halten
                        when (result) {
                            is ClaimResult.Done -> onDone()
                            is ClaimResult.Failed -> error = result.message
                        }
                    }
                }
            ) { Text(if (busy) t(R.string.voucher_richte_ein) else t(R.string.voucher_einrichten)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(t(R.string.common_abbrechen)) } }
    )
}
