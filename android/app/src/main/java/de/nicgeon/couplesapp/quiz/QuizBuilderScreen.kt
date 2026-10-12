package de.nicgeon.couplesapp.quiz

import de.nicgeon.couplesapp.core.i18n.tPlural
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.core.network.CreateQuizQuestionRequest
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private const val MAX_OPTIONS = 6
private const val MIN_OPTIONS = 2
private val FIELD_SHAPE = RoundedCornerShape(18.dp)
private val OPTION_SHAPE = RoundedCornerShape(16.dp)

private data class DraftQuestion(val id: Long, val prompt: String = "", val options: List<String> = listOf("", ""))

/** Eine Frage ist speicherbar mit Fragetext und mindestens zwei ausgefüllten Antworten. */
private fun DraftQuestion.filledOptions() = options.count { it.isNotBlank() }
private fun DraftQuestion.isReady() = prompt.isNotBlank() && filledOptions() >= MIN_OPTIONS
private fun DraftQuestion.isBlank() = prompt.isBlank() && filledOptions() == 0

/** Was an dieser Frage noch fehlt, in einfachen Worten (null, wenn sie bereit ist). */
private fun DraftQuestion.missingText(): String? = when {
    isReady() -> null
    isBlank() -> t(R.string.quiz_noch_leer)
    prompt.isBlank() -> t(R.string.quiz_der_fragetext_fehlt_noch)
    MIN_OPTIONS - filledOptions() == 1 -> t(R.string.quiz_es_fehlt_noch_eine_antwort)
    else -> t(R.string.quiz_missing_answers, MIN_OPTIONS - filledOptions())
}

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
            statusText = t(R.string.quiz_datei_konnte_nicht_gelesen_werden)
            return@rememberLauncherForActivityResult
        }

        when (val result = parseQuizTextFile(text)) {
            is QuizParseResult.Success -> {
                title = result.pack.title
                questions = result.pack.questions.mapIndexed { index, question ->
                    DraftQuestion(id = index.toLong(), prompt = question.prompt, options = question.options)
                }
                nextId = questions.size.toLong()
                statusText = t(R.string.quiz_fragen_aus_der_datei_uebernommen, questions.size)
            }
            is QuizParseResult.Error -> {
                statusText = t(R.string.quiz_fehler_beim_einlesen, result.message)
            }
        }
    }

    fun update(id: Long, change: (DraftQuestion) -> DraftQuestion) {
        questions = questions.map { if (it.id == id) change(it) else it }
    }

    fun save() {
        if (!isOnline) {
            statusText = t(R.string.common_keine_verbindung)
            return
        }
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            statusText = t(R.string.quiz_bitte_einen_titel_eingeben)
            return
        }
        val cleanedQuestions = questions.mapNotNull { question ->
            val prompt = question.prompt.trim()
            val options = question.options.map { it.trim() }.filter { it.isNotEmpty() }
            if (prompt.isEmpty() || options.size < MIN_OPTIONS) null else CreateQuizQuestionRequest(prompt, options)
        }
        if (cleanedQuestions.isEmpty()) {
            statusText = t(R.string.quiz_mindestens_eine_vollstaendige_frage_)
            return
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
                    statusText = t(R.string.common_fehler, it.message)
                }
        }
    }

    val readyCount = questions.count { it.isReady() }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
                Text(t(R.string.quiz_eigenes_quiz), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(48.dp))
            }

            ImportCard { filePickerLauncher.launch("text/*") }

            BuilderCard {
                BuilderField(title, { title = it }, t(R.string.quiz_titel), highlight = true, textSize = 17)
                BuilderField(description, { description = it }, t(R.string.common_beschreibung_optional))
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(t(R.string.quiz_fragen), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        tPlural(R.plurals.quiz_question_count, questions.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            questions.forEachIndexed { index, question ->
                QuestionCard(
                    number = index + 1,
                    question = question,
                    canRemove = questions.size > 1,
                    onPromptChange = { value -> update(question.id) { it.copy(prompt = value) } },
                    onOptionChange = { i, value -> update(question.id) { q -> q.copy(options = q.options.toMutableList().also { it[i] = value }) } },
                    onAddOption = { update(question.id) { if (it.options.size < MAX_OPTIONS) it.copy(options = it.options + "") else it } },
                    onRemoveOption = { i -> update(question.id) { q -> if (q.options.size > MIN_OPTIONS) q.copy(options = q.options.toMutableList().also { it.removeAt(i) }) else q } },
                    onRemove = { if (questions.size > 1) questions = questions.filterNot { it.id == question.id } }
                )
            }

            DashedButton(t(R.string.quiz_frage_hinzufuegen), tall = true, fill = true) {
                questions = questions + DraftQuestion(id = nextId)
                nextId += 1
            }
            Spacer(Modifier.height(4.dp))
        }

        // Leiste unten: Stand und Speichern. Bei offener Tastatur ausgeblendet, sie würde sonst die Felder fast ganz verdecken.
        val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        if (!imeOpen) Surface(color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        t(R.string.quiz_ready_count, readyCount, tPlural(R.plurals.quiz_question_count, questions.size)),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold
                    )
                    if (readyCount < questions.size) {
                        Text(t(R.string.quiz_unvollstaendige_fragen_werden_nicht_), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(
                        Modifier.fillMaxWidth(if (questions.isEmpty()) 0f else readyCount.toFloat() / questions.size)
                            .height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                    )
                }
                if (statusText.isNotEmpty()) {
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    enabled = !isSaving,
                    onClick = { save() },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) { Text(if (isSaving) t(R.string.quiz_speichere) else t(R.string.quiz_quiz_speichern), fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun ImportCard(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp).heightIn(min = 48.dp)) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(t(R.string.quiz_aus_textdatei_laden), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    t(R.string.quiz_alles_wird_uebernommen_du_pruefst),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun BuilderCard(borderColor: Color? = null, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (borderColor != null) 1.5.dp else 1.dp, borderColor ?: MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun BuilderField(
    value: String, onChange: (String) -> Unit, label: String,
    highlight: Boolean = false, textSize: Int = 16, modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        shape = FIELD_SHAPE,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = textSize.sp, fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal),
        modifier = modifier
    )
}

@Composable
private fun QuestionCard(
    number: Int,
    question: DraftQuestion,
    canRemove: Boolean,
    onPromptChange: (String) -> Unit,
    onOptionChange: (Int, String) -> Unit,
    onAddOption: () -> Unit,
    onRemoveOption: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val extras = CouplesTheme.extras
    val missing = question.missingText()
    val warn = missing != null && !question.isBlank()
    BuilderCard(borderColor = if (warn) extras.honey.copy(alpha = 0.7f) else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Badge("$number", filled = true)
            Spacer(Modifier.width(10.dp))
            Text(t(R.string.quiz_frage), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (canRemove) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = t(R.string.quiz_frage_entfernen, number), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        BuilderField(question.prompt, onPromptChange, t(R.string.quiz_frage_2, number))
        Text(t(R.string.quiz_antworten), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        question.options.forEachIndexed { i, value ->
            val letter = ('A' + i).toString()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(letter, filled = false)
                Spacer(Modifier.width(10.dp))
                OutlinedTextField(
                    value = value, onValueChange = { onOptionChange(i, it) },
                    placeholder = { Text(t(R.string.quiz_antwort, letter)) },
                    singleLine = true, shape = OPTION_SHAPE,
                    modifier = Modifier.weight(1f)
                )
                if (question.options.size > MIN_OPTIONS) {
                    IconButton(onClick = { onRemoveOption(i) }) {
                        Icon(Icons.Filled.Close, contentDescription = t(R.string.quiz_antwort_entfernen, letter), modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
            }
        }
        if (question.options.size < MAX_OPTIONS) DashedButton(t(R.string.quiz_antwort_hinzufuegen_bis, MAX_OPTIONS), onClick = onAddOption)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = missing ?: t(R.string.quiz_bereit)
        }) {
            val color = when {
                missing == null -> extras.sage
                warn -> extras.honey
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Icon(if (missing == null) Icons.Filled.Check else Icons.Filled.ErrorOutline, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(missing ?: t(R.string.quiz_bereit), style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}

@Composable
private fun Badge(text: String, filled: Boolean) {
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier.size(32.dp).clip(CircleShape)
            .then(if (filled) Modifier.background(MaterialTheme.colorScheme.primary) else Modifier.border(1.5.dp, outline, CircleShape)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontWeight = FontWeight.SemiBold, fontSize = if (filled) 15.sp else 14.sp,
            color = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Gestrichelter Knopf für „hinzufügen“; [tall] ist die große Pillenform unter allen Fragen. */
@Composable
private fun DashedButton(label: String, tall: Boolean = false, fill: Boolean = false, onClick: () -> Unit) {
    val color = if (tall) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val shape = if (tall) CircleShape else OPTION_SHAPE
    val radius = if (tall) 28.dp else 16.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (tall) 56.dp else 48.dp)
            .clip(shape)
            .then(if (fill) Modifier.background(MaterialTheme.colorScheme.surfaceVariant) else Modifier)
            .drawBehind {
                drawRoundRect(
                    color, cornerRadius = CornerRadius(radius.toPx()),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Text("+", fontSize = if (tall) 22.sp else 20.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
