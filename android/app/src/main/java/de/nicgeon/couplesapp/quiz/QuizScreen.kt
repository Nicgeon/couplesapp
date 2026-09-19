package de.nicgeon.couplesapp.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.network.QuizQuestionResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun QuizScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return
    var selectedPackId by remember { mutableStateOf<String?>(null) }

    if (selectedPackId == null) {
        QuizPackListScreen(viewModel = viewModel, token = token, onPackSelected = { selectedPackId = it })
    } else {
        QuizPackDetailScreen(
            viewModel = viewModel,
            token = token,
            packId = selectedPackId!!,
            onBack = { selectedPackId = null }
        )
    }
}

@Composable
private fun QuizPackListScreen(viewModel: AppViewModel, token: String, onPackSelected: (String) -> Unit) {
    val quizRepository = viewModel.quizRepository
    val packsFlow = remember(quizRepository, token) { quizRepository.observePacks(token) }
    val packsResource by packsFlow.collectAsState(initial = Resource.Loading(null))
    val packs = packsResource.data ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Quiz", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Beantwortet unabhängig und vergleicht - es gibt keine falschen Antworten.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        if (packs.isEmpty() && packsResource is Resource.Loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Lade Quizzes …")
            }
        } else if (packs.isEmpty()) {
            Text("Noch keine Quizzes verfügbar.")
        } else {
            packs.forEach { pack ->
                QuizPackCard(pack = pack, onClick = { onPackSelected(pack.id) })
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun QuizPackCard(pack: QuizPackResponse, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(pack.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (pack.description != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    pack.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { if (pack.questionCount == 0) 0f else pack.answeredByMeCount.toFloat() / pack.questionCount },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${pack.answeredByMeCount}/${pack.questionCount} beantwortet",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuizPackDetailScreen(viewModel: AppViewModel, token: String, packId: String, onBack: () -> Unit) {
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
        ?.let { it.displayName ?: it.email }
        ?: "Partner"

    // Wie weit der Partner mit den Fragen ist (Anzahl beantworteter Fragen,
    // kein Antwort-Inhalt - kein Gating nötig). null solange der erste
    // Poll noch nicht durch ist.
    var partnerAnsweredCount by remember { mutableStateOf<Int?>(null) }

    // Pollt, solange das Paket offen ist - sonst bliebe "Warte auf die
    // Antwort deines Partners" stehen, bis man das Paket verlässt und neu
    // öffnet (der einmalige Fetch in observeQuestions sieht spätere
    // Partner-Antworten sonst nicht).
    LaunchedEffect(quizRepository, token, packId) {
        while (true) {
            partnerAnsweredCount = quizRepository.refreshQuestions(token, packId)
            delay(4000)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
            }
            Spacer(Modifier.width(4.dp))
            Text("Fragen", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))

        if (questions.isEmpty() && questionsResource is Resource.Loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Lade Fragen …")
            }
        } else if (questions.isEmpty()) {
            Text("Keine Fragen in diesem Paket.")
        } else {
            val pagerState = rememberPagerState(pageCount = { questions.size })

            Text(
                "Frage ${pagerState.currentPage + 1}/${questions.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (pagerState.currentPage + 1) / questions.size.toFloat() },
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            )
            partnerAnsweredCount?.let { answered ->
                Spacer(Modifier.height(6.dp))
                Text(
                    if (answered >= questions.size) "$partnerLabel ist fertig ✅" else "$partnerLabel: Frage ${answered + 1}/${questions.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { answered / questions.size.toFloat() },
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(16.dp))

            // Eine Frage pro "Folie" statt einer langen Liste - wischbar per
            // HorizontalPager, zusätzlich Zurück/Weiter-Buttons unten für
            // klare Bedienbarkeit ohne Wischgeste.
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val question = questions[page]
                // Box + contentAlignment=Center statt einer oben verankerten
                // Column: die Frage-Karte nutzt so die Bildschirmmitte statt
                // oben zu kleben und darunter viel Leerraum zu lassen.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    QuizQuestionCard(
                        question = question,
                        partnerLabel = partnerLabel,
                        onAnswer = { optionIndex ->
                            scope.launch {
                                quizRepository.submitAnswer(token, question.id, optionIndex)
                                    .onFailure { actionText = it.message ?: "" }
                                    .onSuccess { actionText = "" }
                            }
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

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                    enabled = pagerState.currentPage > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Zurück")
                }
                if (pagerState.currentPage == questions.lastIndex) {
                    Button(onClick = onBack) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fertig")
                    }
                } else {
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }
                    ) {
                        Text("Weiter")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
                    }
                }
            }
        }

        if (actionText.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(actionText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuizQuestionCard(question: QuizQuestionResponse, partnerLabel: String, onAnswer: (Int) -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                question.prompt,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))

            val options = question.options.orEmpty()
            val myIndex = question.myAnswer?.selectedOptionIndex
            val partnerIndex = question.partnerAnswer?.selectedOptionIndex

            options.forEachIndexed { optionIndex, optionText ->
                QuizOptionRow(
                    text = optionText,
                    isMine = myIndex == optionIndex,
                    isPartners = partnerIndex == optionIndex,
                    partnerLabel = partnerLabel,
                    onClick = { onAnswer(optionIndex) }
                )
                if (optionIndex != options.lastIndex) Spacer(Modifier.height(12.dp))
            }

            if (myIndex != null && partnerIndex == null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Warte auf die Antwort von $partnerLabel …",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (myIndex != null && partnerIndex != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (myIndex == partnerIndex) "Ihr stimmt überein! 💜" else "Unterschiedliche Antworten - spannend!",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun QuizOptionRow(text: String, isMine: Boolean, isPartners: Boolean, partnerLabel: String, onClick: () -> Unit) {
    val background = when {
        isMine -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        isPartners -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    }
    val shape = RoundedCornerShape(14.dp)
    var rowModifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .background(background, shape)
    // Beide haben dieselbe Option gewählt: eigene Füllfarbe + Rahmen in der
    // Partner-Farbe, statt einer dritten, themefremden "Match"-Farbe.
    if (isMine && isPartners) {
        rowModifier = rowModifier.border(2.dp, MaterialTheme.colorScheme.tertiary, shape)
    }

    Box(modifier = rowModifier.padding(vertical = 16.dp, horizontal = 16.dp)) {
        // Text bleibt zentriert, egal ob Checkmark/Partner-Label daneben
        // stehen - die sind an den Rändern verankert statt inline im Text.
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth()
        )
        if (isPartners) {
            Text(
                partnerLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        if (isMine) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Deine Antwort",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.CenterEnd).width(18.dp).height(18.dp)
            )
        }
    }
}
