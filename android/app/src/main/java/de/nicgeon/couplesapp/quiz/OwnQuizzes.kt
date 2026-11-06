package de.nicgeon.couplesapp.quiz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch

/**
 * „Eigene Quizze“ unter der Liste der Pakete: wer sie angelegt hat, kann sie hier auch wieder löschen (früher unter Konto). Erscheint nur, wenn es eigene gibt.
 * [onDeleted] lädt die Liste neu.
 */
@Composable
internal fun OwnQuizzesSection(viewModel: AppViewModel, token: String, packs: List<QuizPackResponse>, onDeleted: () -> Unit) {
    val own = packs.filter { it.isCustom }
    if (own.isEmpty()) return
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<QuizPackResponse?>(null) }
    var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(
            t(R.string.account_eigene_quizzes).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp).semantics { heading() }
        )
        Surface(
            shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                own.forEach { pack ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(pack.title, style = MaterialTheme.typography.titleMedium)
                            Text(t(R.string.account_fragen, pack.questionCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { target = pack }) {
                            Icon(Icons.Filled.Delete, contentDescription = t(R.string.account_loeschen, pack.title), modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
        if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
    }
    target?.let { pack ->
        AlertDialog(
            onDismissRequest = { target = null },
            title = { Text(t(R.string.account_loeschen_2, pack.title)) },
            text = { Text(t(R.string.account_das_quiz_und_alle_antworten)) },
            confirmButton = {
                TextButton(onClick = {
                    target = null
                    scope.launch {
                        viewModel.apiClient.deleteQuizPack(token, pack.id)
                            .onSuccess { status = ""; onDeleted() }
                            .onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                    }
                }) { Text(t(R.string.account_loeschen_3)) }
            },
            dismissButton = { TextButton(onClick = { target = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}
