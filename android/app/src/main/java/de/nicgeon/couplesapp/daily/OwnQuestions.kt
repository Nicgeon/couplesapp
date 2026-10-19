package de.nicgeon.couplesapp.daily

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.OwnQuestion
import de.nicgeon.couplesapp.core.network.OwnQuestions
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch

/** Eigene Fragen für die Frage des Tages: schreiben, warten sehen, zurückziehen. Der Partner sieht nur, dass etwas vorbereitet ist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnQuestionsSheet(viewModel: AppViewModel, token: String, partnerName: String, onDismiss: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<OwnQuestions?>(null) }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(token) { api.ownQuestions(token).onSuccess { state = it }.onFailure { error = it.userMessage() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        OwnQuestionsContent(
            state, text, { text = it }, busy, error, partnerName,
            onAdd = {
                scope.launch {
                    busy = true; error = ""
                    api.addOwnQuestion(token, cleanOwnQuestion(text, state?.maxText ?: 200)).onSuccess { state = it; text = "" }.onFailure { error = it.userMessage() }
                    busy = false
                }
            },
            onDelete = { q ->
                scope.launch {
                    busy = true; error = ""
                    api.deleteOwnQuestion(token, q.id).onSuccess { state = it }.onFailure { error = it.userMessage() }
                    busy = false
                }
            }
        )
    }
}

/** Der Inhalt des Blatts, ohne Netz (der Render-Prüfstand zeigt ihn mit Beispielen). */
@Composable
fun OwnQuestionsContent(
    state: OwnQuestions?, text: String, onText: (String) -> Unit, busy: Boolean, error: String, partnerName: String,
    onAdd: () -> Unit, onDelete: (OwnQuestion) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val max = state?.maxText ?: 200
    val left = ownQuestionsLeft(state?.mine?.size ?: 0, state?.maxOpen ?: 5)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t(R.string.daily_own_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        Text(t(R.string.daily_own_intro, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        OutlinedTextField(
            value = text, onValueChange = { onText(it.take(max * 2)) }, enabled = left > 0,
            label = { Text(t(R.string.daily_own_field)) }, minLines = 2, maxLines = 4,
            supportingText = { val c = cleanOwnQuestion(text, max); Text(t(R.string.daily_own_counter, c.codePointCount(0, c.length), max)) },
            shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()
        )
        if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = scheme.error)
        Button(onClick = onAdd, enabled = !busy && left > 0 && cleanOwnQuestion(text, max).isNotEmpty(), shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(if (left > 0) t(R.string.daily_own_add) else t(R.string.daily_own_full))
        }
        val mine = state?.mine.orEmpty()
        if (mine.isNotEmpty()) {
            Text(t(R.string.daily_own_waiting, mine.size, state?.maxOpen ?: 5), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
            mine.forEach { q ->
                Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(q.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                        IconButton(onClick = { onDelete(q) }, enabled = !busy, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = t(R.string.daily_own_delete_cd, q.text), tint = scheme.error)
                        }
                    }
                }
            }
        }
        val theirs = state?.partnerOpen ?: 0
        if (theirs > 0) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(t(R.string.daily_own_partner_waiting, partnerName, theirs), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth()) { Text(t(R.string.daily_own_rule), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
    }
}
