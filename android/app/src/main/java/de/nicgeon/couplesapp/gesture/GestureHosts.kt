package de.nicgeon.couplesapp.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.points.possessive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Die Netz-Seite von „Auf Gesten antworten“: hält Zustand und Anfragen, die Inhalte darunter sind rein (GestureUi.kt).

/** Die Karte mit der Geste an mich: ein Tipp schickt die feste Antwort; „Brauchst du was?“ mit einer der vier Hilfen setzt sie auch an meine Lampe. */
@Composable
fun GestureAnswerHost(viewModel: AppViewModel, token: String, gesture: GestureDto, partnerName: String, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var busy by remember(gesture.id) { mutableStateOf<String?>(null) }
    var error by remember(gesture.id) { mutableStateOf("") }
    GestureCard(gesture, partnerName, busy, error, onAnswer = { answer ->
        busy = answer; error = ""
        scope.launch {
            viewModel.apiClient.answerGesture(token, gesture.id, answer)
                .onSuccess { o ->
                    if (gesture.kind == "need" && GestureLogic.isHelp(answer)) viewModel.moodRepository.cacheMyHelp(answer)
                    viewModel.gestures = o
                }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) return@onFailure
                    busy = null; error = e.userMessage()
                    // Schon beantwortet (anderes Gerät): den Stand neu holen, dann verschwindet die Karte
                    viewModel.apiClient.gestures(token).onSuccess { viewModel.gestures = it }
                }
        }
    }, modifier = modifier)
}

/** Das Blatt an der Lampe der anderen Person: „Ich denk an dich“ geht als Berührung, die beiden Fragen als Geste. */
@Composable
fun PartnerLampHost(
    viewModel: AppViewModel, token: String, partnerName: String, moodId: String?, moodLabel: String, moodAt: String?, help: String?, onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var sent by remember { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    // Frisch holen: ob meine letzte Frage inzwischen eine Antwort hat
    LaunchedEffect(token) { viewModel.apiClient.gestures(token).onSuccess { viewModel.gestures = it } }
    val since = remember(moodAt, moodId) { moodId?.let { sinceLabel(moodAt, Instant.now(), ZoneId.systemDefault()) } }
    fun send(kind: String) {
        busy = kind; error = ""
        scope.launch {
            val result = if (kind == "think") viewModel.apiClient.sendTouch(token, "think").map { }
            else viewModel.apiClient.sendGesture(token, kind).map { viewModel.gestures = it }
            result.onSuccess { sent = sent + kind }.onFailure { e -> if (e !is kotlinx.coroutines.CancellationException) error = e.userMessage() }
            busy = null
        }
    }
    PartnerLampSheet(onDismiss = onDismiss) {
        PartnerLampContent(
            partnerName = partnerName, possessiveName = possessive(partnerName), moodId = moodId, moodLabel = moodLabel, since = since, help = help,
            fromMe = viewModel.gestures?.fromMe, sent = sent, busy = busy, error = error,
            onThink = { send("think") }, onTell = { send("tell") }, onNeed = { send("need") }
        )
    }
}

/** „Was hilft dir gerade?“: [initial] ist die bisherige Angabe; „Fertig“ speichert die Wahl, „Überspringen“ lässt alles, wie es ist. */
@Composable
fun MoodHelpHost(moodId: String, moodLabel: String, partnerName: String, initial: String?, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var selected by remember(moodId) { mutableStateOf(initial) }
    MoodHelpSheet(onDismiss = onDismiss) {
        MoodHelpContent(
            moodId = moodId, moodLabel = moodLabel, partnerName = partnerName, selected = selected, busy = false, error = "",
            onSelect = { selected = if (selected == it) null else it },
            onDone = { if (selected != initial) onSave(selected); onDismiss() },
            onSkip = onDismiss
        )
    }
}

/** „14:20“ für heute, sonst Datum und Uhrzeit („8. Dez., 14:20“); null bei unlesbarer Zeit. */
internal fun sinceLabel(iso: String?, now: Instant, zone: ZoneId): String? {
    val at = runCatching { Instant.parse(iso).atZone(zone) }.getOrNull() ?: return null
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(AppLocale.locale()).format(at)
    if (GestureLogic.sameDay(iso, now, zone)) return time
    val date = DateTimeFormatter.ofPattern(if (AppLocale.language() == "de") "d. MMM" else "MMM d", AppLocale.locale()).format(at)
    return "$date, $time"
}
