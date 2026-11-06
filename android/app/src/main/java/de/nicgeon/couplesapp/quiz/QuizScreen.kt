package de.nicgeon.couplesapp.quiz

import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.core.i18n.tPlural
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.network.QuizQuestionResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.pet.PetCorner
import de.nicgeon.couplesapp.pet.PetPose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

@Composable
fun QuizScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return
    var selectedPack by remember { mutableStateOf<QuizPackResponse?>(null) }
    var showBuilder by remember { mutableStateOf(false) }

    when {
        showBuilder -> QuizBuilderScreen(viewModel = viewModel, onDone = { showBuilder = false })
        selectedPack == null -> QuizPackListScreen(
            viewModel = viewModel,
            token = token,
            onPackSelected = { selectedPack = it },
            onCreateQuiz = { showBuilder = true }
        )
        else -> QuizPackDetailScreen(
            viewModel = viewModel,
            token = token,
            pack = selectedPack!!,
            onBack = { selectedPack = null }
        )
    }
}

/** Kurzform für enge Stellen: ohne E-Mail-Domain. */
private fun shortName(label: String) = label.substringBefore('@')

// --- Pakete: Zeichen und Farbe pro Platz in der Liste (siehe Designkonzept, Quiz-Übersicht) ---

private val PACK_GLYPHS = listOf(
    "M12 28a8 8 0 1 0 16 0a8 8 0 1 0 -16 0 M28 28a8 8 0 1 0 16 0a8 8 0 1 0 -16 0",
    "M28 44s-16-9.5-16-21a9 9 0 0 1 16-5.5A9 9 0 0 1 44 23c0 11.5-16 21-16 21z",
    "M20 28a8 8 0 1 0 16 0a8 8 0 1 0 -16 0 M28 6v6 M28 44v6 M6 28h6 M44 28h6 M12.5 12.5l4 4 M39.5 39.5l4 4 M12.5 43.5l4-4 M39.5 16.5l4-4",
    "M8 28a20 20 0 1 0 40 0a20 20 0 1 0 -40 0 M19 33c2 6 16 6 18 0 M21 22h.01 M35 22h.01",
    "M38 40A18 18 0 1 1 26 10 14 14 0 0 0 38 40z",
    "M28 8l6 13 14 2-10 10 3 14-13-7-13 7 3-14-10-10 14-2z",
    "M28 8c2 10 12 14 12 26a12 12 0 0 1-24 0c0-6 4-9 6-13 2 4 4 4 4 2 0-6-2-9 2-15z"
)

private val PACK_COLORS_LIGHT = listOf(
    Color(0xFF7A52D6), Color(0xFFB8325F), Color(0xFFE9A23B), Color(0xFF4F8A66),
    Color(0xFF5B6FB5), Color(0xFF9674E6), Color(0xFFC4532B)
)
private val PACK_COLORS_DARK = listOf(
    Color(0xFF6B4FC4), Color(0xFFB8456F), Color(0xFFC98A2E), Color(0xFF3F7A58),
    Color(0xFF4A5DA0), Color(0xFF7C5CD0), Color(0xFFB04A25)
)

@Composable
private fun packColor(index: Int): Color {
    val colors = if (CouplesTheme.extras.isDark) PACK_COLORS_DARK else PACK_COLORS_LIGHT
    return colors[index % colors.size]
}

@Composable
private fun PackGlyph(index: Int, modifier: Modifier = Modifier) {
    val path = remember(index) { PathParser().parsePathString(PACK_GLYPHS[index % PACK_GLYPHS.size]).toPath() }
    Canvas(modifier) {
        val s = size.minDimension / 56f
        scale(s, s, pivot = Offset.Zero) {
            drawPath(path, Color.White, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// --- Übersicht ---

@Composable
private fun QuizPackListScreen(
    viewModel: AppViewModel,
    token: String,
    onPackSelected: (QuizPackResponse) -> Unit,
    onCreateQuiz: () -> Unit
) {
    val quizRepository = viewModel.quizRepository
    val pairingRepository = viewModel.pairingRepository
    val scope = rememberCoroutineScope()

    var refreshTrigger by remember { mutableIntStateOf(0) }
    val packsFlow = remember(quizRepository, token, refreshTrigger) { quizRepository.observePacks(token) }
    val packsResource by packsFlow.collectAsState(initial = Resource.Loading(null))
    val packs = packsResource.data ?: emptyList()

    val partnerStatusFlow = remember(pairingRepository, token) { pairingRepository.observePartnerStatus(token) }
    val partnerStatusResource by partnerStatusFlow.collectAsState(initial = Resource.Loading(null))
    val partnerLabel = (partnerStatusResource.data as? PartnerStatus.Found)?.partner
        ?.shownName()?.takeIf { it.isNotEmpty() }
        ?: t(R.string.common_partner)

    // Die Liste pollt alle paar Sekunden, damit der Fortschritt des Partners ohne manuelles Aktualisieren nachrückt.
    LaunchedEffect(quizRepository, token) {
        while (true) {
            delay(8000)
            refreshTrigger++
        }
    }

    var resetTarget by remember { mutableStateOf<QuizPackResponse?>(null) }
    var resetStatusText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text(t(R.string.common_quiz), style = MaterialTheme.typography.headlineMedium, fontSize = 36.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            t(R.string.quiz_beantwortet_unabhaengig_und_vergleic),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        if (packs.isEmpty() && packsResource is Resource.Loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(t(R.string.quiz_lade_quizzes))
            }
        } else if (packs.isEmpty()) {
            Text(t(R.string.quiz_noch_keine_quizzes_verfuegbar))
        } else {
            packs.forEachIndexed { index, pack ->
                QuizPackRow(
                    pack = pack,
                    index = index,
                    partnerLabel = partnerLabel,
                    onClick = { onPackSelected(pack) },
                    onLongClick = { resetTarget = pack }
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        CreateQuizCard(onClick = onCreateQuiz)
        OwnQuizzesSection(viewModel, token, packs, onDeleted = { refreshTrigger++ })

        if (resetStatusText.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(resetStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
    }

    resetTarget?.let { pack ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text(t(R.string.quiz_zuruecksetzen, pack.title)) },
            text = {
                Text(
                    t(R.string.quiz_dadurch_werden_alle_antworten_von, partnerLabel) +
                        t(R.string.quiz_damit_ihr_es_gemeinsam_neu)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    resetTarget = null
                    scope.launch {
                        resetStatusText = t(R.string.quiz_setze_zurueck)
                        quizRepository.resetPack(token, pack.id)
                            .onSuccess {
                                resetStatusText = ""
                                refreshTrigger++
                            }
                            .onFailure { resetStatusText = t(R.string.common_fehler, it.message) }
                    }
                }) { Text(t(R.string.quiz_zuruecksetzen_2)) }
            },
            dismissButton = {
                TextButton(onClick = { resetTarget = null }) { Text(t(R.string.common_abbrechen)) }
            }
        )
    }
}

@Composable
private fun CreateQuizCard(onClick: () -> Unit) {
    val dash = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(MaterialTheme.shapes.large)
            .border(BorderStroke(2.dp, dash), MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(t(R.string.quiz_eigenes_quiz_erstellen), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuizPackRow(
    pack: QuizPackResponse,
    index: Int,
    partnerLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val total = pack.questionCount
    val mine = pack.answeredByMeCount
    val theirs = pack.answeredByPartnerCount
    val partner = shortName(partnerLabel)
    val allMine = total > 0 && mine >= total
    val allTheirs = total > 0 && theirs >= total

    val chip: Triple<String, Color, Color>? = when {
        allMine && allTheirs -> Triple(t(R.string.quiz_ergebnis_ansehen), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        allMine -> Triple(t(R.string.common_wartet_auf, partner), MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f), MaterialTheme.colorScheme.onSurface)
        allTheirs -> Triple(t(R.string.quiz_ist_fertig, partner), CouplesTheme.extras.honey.copy(alpha = 0.28f), MaterialTheme.colorScheme.onSurface)
        else -> null
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics {
                contentDescription = t(R.string.quiz_du_von_von, pack.title, mine, total, partner, theirs, total) +
                    (chip?.let { ", ${it.first}" } ?: "")
            }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(60.dp).clip(MaterialTheme.shapes.medium).background(packColor(index)),
                contentAlignment = Alignment.Center
            ) {
                PackGlyph(index, Modifier.size(38.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                // Titel über die volle Breite, das Status-Etikett darunter - nebeneinander würde ein langer Etiketttext
                // den Titel auf wenige Zeichen pro Zeile quetschen.
                Text(
                    pack.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                chip?.let { (text, bg, fg) ->
                    Text(
                        text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                // Nur wer schon etwas beantwortet hat, bekommt einen Balken - hat noch keiner angefangen, steht nur die Fragenzahl da.
                if (mine == 0 && theirs == 0) {
                    Text(
                        tPlural(R.plurals.quiz_question_count, total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (mine > 0) ProgressLine(t(R.string.common_du), mine, total, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
                    if (theirs > 0) ProgressLine(partner, theirs, total, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiary)
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProgressLine(label: String, value: Int, total: Int, labelColor: Color, barColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(72.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(if (total == 0) 0f else (value.toFloat() / total).coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "$value/$total",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 30.dp)
        )
    }
}

// --- Paket: Fragen, Warten, Ergebnis ---

@Composable
private fun QuizPackDetailScreen(viewModel: AppViewModel, token: String, pack: QuizPackResponse, onBack: () -> Unit) {
    val packId = pack.id
    val quizRepository = viewModel.quizRepository
    val pairingRepository = viewModel.pairingRepository
    val scope = rememberCoroutineScope()
    val questionsFlow = remember(quizRepository, token, packId) { quizRepository.observeQuestions(token, packId) }
    val questionsResource by questionsFlow.collectAsState(initial = Resource.Loading(null))
    val questions = questionsResource.data ?: emptyList()
    var actionText by remember { mutableStateOf("") }

    val partnerStatusFlow = remember(pairingRepository, token) { pairingRepository.observePartnerStatus(token) }
    val partnerStatusResource by partnerStatusFlow.collectAsState(initial = Resource.Loading(null))
    val partnerLabel = (partnerStatusResource.data as? PartnerStatus.Found)?.partner
        ?.shownName()?.takeIf { it.isNotEmpty() }
        ?: t(R.string.common_partner)

    // Wie weit der Partner mit den Fragen ist (Anzahl beantworteter Fragen,
    // kein Antwort-Inhalt - kein Gating nötig). null solange der erste
    // Poll noch nicht durch ist.
    var partnerAnsweredCount by remember { mutableStateOf<Int?>(null) }

    // Pollt, solange das Paket offen ist - sonst bliebe "Warte auf die
    // Antwort deines Partners" stehen, bis man das Paket verlässt und neu
    // öffnet (der einmalige Fetch in observeQuestions sieht spätere
    // Partner-Antworten sonst nicht). Läuft unabhängig davon weiter, welche
    // der drei Ansichten unten gerade sichtbar ist.
    LaunchedEffect(quizRepository, token, packId) {
        while (true) {
            partnerAnsweredCount = quizRepository.refreshQuestions(token, packId)
            delay(4000)
        }
    }

    val allRevealed = questions.isNotEmpty() && questions.all { it.myAnswer != null && it.partnerAnswer != null }

    // "Fertig" ist eine bewusste Aktion statt eines Auto-Wechsels - man
    // landet nach der letzten Antwort nicht sofort auf der Warteansicht.
    // Beim erneuten Öffnen eines schon fertig beantworteten Pakets wird
    // dieser Zustand dagegen sofort vorbelegt, damit der Pager gar nicht
    // erst kurz aufblitzt (das war der gemeldete "wirkt zurückgesetzt"-Bug).
    var confirmedDone by remember { mutableStateOf(false) }
    var seeded by remember { mutableStateOf(false) }
    LaunchedEffect(questions) {
        if (!seeded && questions.isNotEmpty()) {
            confirmedDone = questions.all { it.myAnswer != null }
            seeded = true
        }
    }

    when {
        questions.isEmpty() && questionsResource is Resource.Loading -> {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
                QuizDetailHeader(title = pack.title, subtitle = null, onBack = onBack)
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(t(R.string.quiz_lade_fragen))
                }
            }
        }
        questions.isEmpty() -> {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
                QuizDetailHeader(title = pack.title, subtitle = null, onBack = onBack)
                Spacer(Modifier.height(16.dp))
                Text(t(R.string.quiz_keine_fragen_in_diesem_paket))
            }
        }
        allRevealed -> QuizResultsView(
            title = pack.title,
            questions = questions,
            partnerLabel = partnerLabel,
            myInitial = (viewModel.displayName ?: viewModel.email)?.firstOrNull()?.uppercaseChar(),
            onBack = onBack
        )
        confirmedDone -> QuizWaitingView(
            viewModel = viewModel,
            token = token,
            title = pack.title,
            partnerLabel = partnerLabel,
            partnerAnsweredCount = partnerAnsweredCount,
            total = questions.size,
            onBack = onBack
        )
        else -> QuizPagerView(
            title = pack.title,
            questions = questions,
            partnerLabel = partnerLabel,
            partnerAnsweredCount = partnerAnsweredCount,
            actionText = actionText,
            onBack = onBack,
            onAnswer = { question, optionIndex ->
                scope.launch {
                    quizRepository.submitAnswer(token, question.id, optionIndex)
                        .onFailure { actionText = it.message ?: "" }
                        .onSuccess { actionText = "" }
                }
            },
            onFinish = { confirmedDone = true }
        )
    }
}

@Composable
private fun QuizDetailHeader(title: String, subtitle: String?, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.quiz_zurueck_zur_uebersicht))
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(48.dp))
    }
}

/** Eine Zeile Fortschritt: ein Segment pro Frage (bei sehr langen Quizzes ein durchgehender Balken). */
@Composable
private fun SegmentedProgress(label: String, done: Int, total: Int, color: Color, labelColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(72.dp)
        )
        val track = MaterialTheme.colorScheme.outlineVariant
        if (total in 1..12) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(total) { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(if (i < done) color else track)
                    )
                }
            }
        } else {
            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(track)) {
                Box(
                    Modifier
                        .fillMaxWidth(if (total == 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f))
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}

@Composable
private fun QuizPagerView(
    title: String,
    questions: List<QuizQuestionResponse>,
    partnerLabel: String,
    partnerAnsweredCount: Int?,
    actionText: String,
    onBack: () -> Unit,
    onAnswer: (QuizQuestionResponse, Int) -> Unit,
    onFinish: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { questions.size })
    val partner = shortName(partnerLabel)

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        QuizDetailHeader(
            title = title,
            subtitle = t(R.string.quiz_frage_von, pagerState.currentPage + 1, questions.size),
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))

        SegmentedProgress(t(R.string.common_du), questions.count { it.myAnswer != null }, questions.size, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        SegmentedProgress(partner, (partnerAnsweredCount ?: 0).coerceAtMost(questions.size), questions.size, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(8.dp))

        // Eine Frage pro "Folie" statt einer langen Liste - wischbar per
        // HorizontalPager, zusätzlich Zurück/Weiter-Buttons unten für
        // klare Bedienbarkeit ohne Wischgeste.
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            val question = questions[page]
            // Box + contentAlignment=Center statt einer oben verankerten
            // Column: die Frage nutzt so die Bildschirmmitte statt oben zu
            // kleben und darunter viel Leerraum zu lassen.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                QuizQuestionBlock(
                    question = question,
                    partnerLabel = partnerLabel,
                    onAnswer = { optionIndex ->
                        onAnswer(question, optionIndex)
                        // Direkt zur nächsten Frage - Antwort ist durch
                        // den optimistischen Cache-Write oben schon
                        // "angekommen", ohne auf die Server-Antwort zu warten.
                        if (page < questions.lastIndex) {
                            scope.launch {
                                delay(300)
                                pagerState.animateScrollToPage(page + 1)
                            }
                        }
                    }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(t(R.string.common_zurueck))
            }
            if (pagerState.currentPage == questions.lastIndex) {
                androidx.compose.material3.Button(onClick = onFinish, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t(R.string.quiz_fertig))
                }
            } else {
                TextButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(t(R.string.quiz_weiter))
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (actionText.isNotEmpty()) {
            Text(actionText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Frage groß in der Mitte, Antworten als Pillen darunter. */
@Composable
private fun QuizQuestionBlock(question: QuizQuestionResponse, partnerLabel: String, onAnswer: (Int) -> Unit) {
    val options = question.options.orEmpty()
    val myIndex = question.myAnswer?.selectedOptionIndex
    val partnerIndex = question.partnerAnswer?.selectedOptionIndex
    val partner = shortName(partnerLabel)

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            question.prompt,
            style = MaterialTheme.typography.headlineSmall,
            fontSize = 27.sp,
            lineHeight = 33.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
        )
        Spacer(Modifier.height(22.dp))

        options.forEachIndexed { optionIndex, optionText ->
            QuizOptionPill(
                text = optionText,
                isMine = myIndex == optionIndex,
                isPartners = partnerIndex == optionIndex,
                partnerLabel = partner,
                onClick = { onAnswer(optionIndex) }
            )
            if (optionIndex != options.lastIndex) Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(16.dp))
        when {
            myIndex == null -> InfoPill(
                text = t(R.string.quiz_die_antwort_von_siehst_du, partner),
                withLock = true
            )
            partnerIndex == null -> InfoPill(text = t(R.string.quiz_warte_auf_die_antwort_von, partner), withLock = false)
            myIndex == partnerIndex -> InfoPill(text = t(R.string.quiz_ihr_stimmt_ueberein_2), withLock = false, emphasized = true)
            else -> InfoPill(text = t(R.string.quiz_unterschiedliche_antworten_spannend), withLock = false, emphasized = true)
        }
    }
}

@Composable
private fun InfoPill(text: String, withLock: Boolean, emphasized: Boolean = false) {
    val bg = if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
    val fg = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (withLock) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, textAlign = TextAlign.Center)
    }
}

@Composable
private fun QuizOptionPill(text: String, isMine: Boolean, isPartners: Boolean, partnerLabel: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background = if (isMine) scheme.primary else scheme.surface
    val content = if (isMine) scheme.onPrimary else scheme.onSurface
    // Der Partner hat dieselbe Option gewählt: Rahmen in seiner Farbe, auch wenn die eigene gefüllt ist.
    val borderColor = when {
        isPartners -> scheme.tertiary
        isMine -> scheme.primary
        else -> scheme.outline.copy(alpha = 0.5f)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(CircleShape)
            .background(background)
            .border(if (isPartners) 3.dp else 1.5.dp, borderColor, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 52.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = content, textAlign = TextAlign.Center)
        if (isPartners) {
            Text(
                partnerLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isMine) scheme.onPrimary else scheme.tertiary,
                maxLines = 1,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 0.dp).widthIn(max = 48.dp)
            )
        }
        if (isMine) {
            Icon(
                Icons.Filled.Check,
                contentDescription = t(R.string.quiz_deine_antwort),
                tint = content,
                modifier = Modifier.align(Alignment.CenterEnd).size(20.dp)
            )
        }
    }
}

/** Nach dem eigenen "Fertig", solange der Partner noch nicht durch ist. */
@Composable
private fun QuizWaitingView(
    viewModel: AppViewModel,
    token: String,
    title: String,
    partnerLabel: String,
    partnerAnsweredCount: Int?,
    total: Int,
    onBack: () -> Unit
) {
    val petFlow = remember(viewModel.petRepository, token) { viewModel.petRepository.observePet(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val species = petResource.data?.species ?: "cat"
    val partner = shortName(partnerLabel)

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        QuizDetailHeader(title = title, subtitle = null, onBack = onBack)
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PetCorner(
                    species = species,
                    description = t(R.string.quiz_dein_haustier_wartet_mit_dir),
                    pose = PetPose.IDLE,
                    modifier = Modifier.widthIn(max = 260.dp),
                    height = 200.dp,
                    petSize = 160.dp
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    t(R.string.quiz_warte_auf, partner),
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 28.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    t(R.string.quiz_du_hast_alle_fragen_beantwortet, partner),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 290.dp)
                )
                if (partnerAnsweredCount != null) {
                    Spacer(Modifier.height(18.dp))
                    Column(modifier = Modifier.width(220.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(partner, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(t(R.string.quiz_partner_progress, partnerAnsweredCount, total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(if (total == 0) 0f else (partnerAnsweredCount.toFloat() / total).coerceIn(0f, 1f))
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Beide fertig: Auswertung oben, darunter alle Fragen mit beiden Antworten. */
@Composable
private fun QuizResultsView(
    title: String,
    questions: List<QuizQuestionResponse>,
    partnerLabel: String,
    myInitial: Char?,
    onBack: () -> Unit
) {
    val matches = questions.map { it.myAnswer?.selectedOptionIndex == it.partnerAnswer?.selectedOptionIndex }
    val matchCount = matches.count { it }
    val partnerInitial = partnerLabel.firstOrNull()?.uppercaseChar()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        QuizDetailHeader(title = title, subtitle = null, onBack = onBack)
        Spacer(Modifier.height(8.dp))

        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildResultNumber(matchCount, questions.size),
                    style = MaterialTheme.typography.displaySmall,
                    fontSize = 56.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        t(R.string.quiz_antworten_stimmen_ueberein),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (questions.size <= 12) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            matches.forEach { match ->
                                Box(
                                    Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(if (match) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        questions.forEachIndexed { index, question ->
            QuizResultCard(
                question = question,
                match = matches[index],
                myInitial = myInitial,
                partnerInitial = partnerInitial
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun buildResultNumber(match: Int, total: Int) = androidx.compose.ui.text.buildAnnotatedString {
    append("$match")
    pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold))
    append(" / $total")
    pop()
}

@Composable
private fun QuizResultCard(question: QuizQuestionResponse, match: Boolean, myInitial: Char?, partnerInitial: Char?) {
    val options = question.options.orEmpty()
    val mine = question.myAnswer?.selectedOptionIndex?.let { options.getOrNull(it) } ?: "–"
    val theirs = question.partnerAnswer?.selectedOptionIndex?.let { options.getOrNull(it) } ?: "–"
    val badgeBg = if (match) MaterialTheme.colorScheme.secondaryContainer else CouplesTheme.extras.honey.copy(alpha = 0.28f)
    val badgeFg = if (match) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(question.prompt, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Text(
                    if (match) t(R.string.quiz_ihr_stimmt_ueberein) else t(R.string.quiz_spannend),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(badgeBg).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            AnswerLine(initial = myInitial, background = MaterialTheme.colorScheme.primary, foreground = MaterialTheme.colorScheme.onPrimary, text = mine)
            AnswerLine(initial = partnerInitial, background = CouplesTheme.extras.honey, foreground = Color(0xFF251B3A), text = theirs)
        }
    }
}

@Composable
private fun AnswerLine(initial: Char?, background: Color, foreground: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
            Text(initial?.toString() ?: "", color = foreground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
