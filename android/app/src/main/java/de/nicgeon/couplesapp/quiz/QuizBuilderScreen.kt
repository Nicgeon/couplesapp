package de.nicgeon.couplesapp.quiz

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.CreateQuizQuestionRequest
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch

private data class DraftQuestion(val id: Long, val prompt: String = "", val options: List<String> = listOf("", ""))

@Composable
fun QuizBuilderScreen(viewModel: AppViewModel, onDone: () -> Unit) {
    val token = viewModel.token ?: return
    val apiClient = viewModel.apiClient
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var questions by remember { mutableStateOf(listOf(DraftQuestion(id = 0))) }
    var nextId by remember { mutableStateOf(1L) }
    var statusText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()

        if (text == null) {
            statusText = "Datei konnte nicht gelesen werden."
            return@rememberLauncherForActivityResult
        }

        when (val result = parseQuizTextFile(text)) {
            is QuizParseResult.Success -> {
                title = result.pack.title
                questions = result.pack.questions.mapIndexed { index, question ->
                    DraftQuestion(id = index.toLong(), prompt = question.prompt, options = question.options)
                }
                nextId = questions.size.toLong()
                statusText = "${questions.size} Fragen aus der Datei übernommen - vor dem Speichern prüfen."
            }
            is QuizParseResult.Error -> {
                statusText = "Fehler beim Einlesen: ${result.message}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
            }
            Spacer(Modifier.width(4.dp))
            Text("Eigenes Quiz", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))

        OutlinedButton(onClick = { filePickerLauncher.launch("text/*") }) {
            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Textdatei laden")
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Titel") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Beschreibung (optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))

        questions.forEachIndexed { index, question ->
            DraftQuestionCard(
                index = index,
                question = question,
                onPromptChange = { newPrompt ->
                    questions = questions.map { if (it.id == question.id) it.copy(prompt = newPrompt) else it }
                },
                onOptionChange = { optionIndex, newValue ->
                    questions = questions.map {
                        if (it.id == question.id) {
                            it.copy(options = it.options.toMutableList().also { opts -> opts[optionIndex] = newValue })
                        } else {
                            it
                        }
                    }
                },
                onAddOption = {
                    questions = questions.map {
                        if (it.id == question.id && it.options.size < 6) it.copy(options = it.options + "") else it
                    }
                },
                onRemoveOption = { optionIndex ->
                    questions = questions.map {
                        if (it.id == question.id && it.options.size > 2) {
                            it.copy(options = it.options.toMutableList().also { opts -> opts.removeAt(optionIndex) })
                        } else {
                            it
                        }
                    }
                },
                onRemoveQuestion = {
                    if (questions.size > 1) questions = questions.filterNot { it.id == question.id }
                }
            )
            Spacer(Modifier.height(12.dp))
        }

        OutlinedButton(onClick = {
            questions = questions + DraftQuestion(id = nextId)
            nextId += 1
        }) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Frage hinzufügen")
        }

        Spacer(Modifier.height(24.dp))

        Button(
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!isOnline) {
                    statusText = "Keine Verbindung"
                    return@Button
                }
                val trimmedTitle = title.trim()
                if (trimmedTitle.isEmpty()) {
                    statusText = "Bitte einen Titel eingeben."
                    return@Button
                }
                val cleanedQuestions = questions.mapNotNull { question ->
                    val prompt = question.prompt.trim()
                    val options = question.options.map { it.trim() }.filter { it.isNotEmpty() }
                    if (prompt.isEmpty() || options.size < 2) null else CreateQuizQuestionRequest(prompt, options)
                }
                if (cleanedQuestions.isEmpty()) {
                    statusText = "Mindestens eine vollständige Frage mit 2 Antworten wird gebraucht."
                    return@Button
                }
                isSaving = true
                scope.launch {
                    apiClient.createQuizPack(token, trimmedTitle, description.trim().ifEmpty { null }, cleanedQuestions)
                        .onSuccess {
                            isSaving = false
                            onDone()
                        }
                        .onFailure {
                            isSaving = false
                            statusText = "Fehler: ${it.message}"
                        }
                }
            }
        ) {
            Text(if (isSaving) "Speichere ..." else "Quiz speichern")
        }

        if (statusText.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(statusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DraftQuestionCard(
    index: Int,
    question: DraftQuestion,
    onPromptChange: (String) -> Unit,
    onOptionChange: (Int, String) -> Unit,
    onAddOption: () -> Unit,
    onRemoveOption: (Int) -> Unit,
    onRemoveQuestion: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Frage ${index + 1}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onRemoveQuestion) {
                    Icon(Icons.Filled.Delete, contentDescription = "Frage entfernen")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = question.prompt,
                onValueChange = onPromptChange,
                label = { Text("Frage") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            question.options.forEachIndexed { optionIndex, optionValue ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = optionValue,
                        onValueChange = { onOptionChange(optionIndex, it) },
                        label = { Text("Option ${optionIndex + 1}") },
                        modifier = Modifier.weight(1f)
                    )
                    if (question.options.size > 2) {
                        IconButton(onClick = { onRemoveOption(optionIndex) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Option entfernen", modifier = Modifier.width(18.dp).height(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            if (question.options.size < 6) {
                TextButton(onClick = onAddOption) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.width(16.dp).height(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Option hinzufügen")
                }
            }
        }
    }
}
