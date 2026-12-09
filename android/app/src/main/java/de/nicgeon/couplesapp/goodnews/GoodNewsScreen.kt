package de.nicgeon.couplesapp.goodnews

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Duration
import java.time.Instant

/** Anfrage, das Schreib-Blatt zu öffnen; [mood] ist gesetzt, wenn es aus dem Stimmungsblatt kommt. */
class GoodNewsDraft(val mood: String? = null)

@Composable
private fun partnerNameOf(viewModel: AppViewModel, token: String): String {
    val partnerStatus by remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    return (partnerStatus.data as? PartnerStatus.Found)?.partner?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)
}

/**
 * Gute Nachrichten (Roadmap Punkt 25): die Übersicht und die Lese-Seite einer Nachricht an mich. Lädt beim Öffnen, bei jeder Meldung dazu (auch der
 * stillen) und nach dem eigenen Teilen ([AppViewModel.goodNewsVersion]); kommt man über die Heute-Karte oder eine Meldung, öffnet gleich die neueste
 * Nachricht, die auf meine Antwort wartet. Die Seiten selbst sind rein (`GoodNewsPages.kt`).
 */
@Composable
fun GoodNewsScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val partnerName = partnerNameOf(viewModel, token)
    val myInitial = (viewModel.displayName?.trim().orEmpty().ifEmpty { viewModel.email.orEmpty() }).firstOrNull()?.uppercase() ?: "?"

    var overview by remember { mutableStateOf<GoodNewsOverview?>(null) }
    var loadError by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var reply by rememberSaveable { mutableStateOf("") }

    fun accept(o: GoodNewsOverview) { overview = o; viewModel.goodNewsWaiting = GoodNewsLogic.waiting(o).size }
    suspend fun reload() {
        api.goodNews(token).onSuccess { accept(it); loadError = "" }.onFailure { if (overview == null) loadError = it.userMessage() }
    }
    fun open(item: GoodNewsItem) {
        openId = item.id; reply = ""; error = ""
        if (!item.mine && !item.read) scope.launch { api.readGoodNews(token, item.id).onSuccess { accept(it) } }
    }
    LaunchedEffect(token, viewModel.goodNewsVersion) { reload() }
    LaunchedEffect(token) { PushBus.events.collect { if (it.type == PushEventType.GOOD_NEWS) reload() } }
    // Über Heute-Karte oder Meldung gekommen: gleich die neueste Nachricht, die auf mich wartet
    LaunchedEffect(overview != null) {
        val o = overview ?: return@LaunchedEffect
        if (viewModel.consumeGoodNewsFocus()) GoodNewsLogic.waiting(o).firstOrNull()?.let { open(it) }
    }
    BackHandler(openId != null) { openId = null }

    val o = overview
    if (o == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (loadError.isEmpty()) Text(t(R.string.points_loading), style = MaterialTheme.typography.bodyLarge)
            else {
                Text(t(R.string.points_error, loadError), style = MaterialTheme.typography.bodyMedium)
                PillButton(t(R.string.points_retry), modifier = Modifier.padding(top = 12.dp)) { scope.launch { reload() } }
            }
            PillButton(t(R.string.common_zurueck), tonal = true, modifier = Modifier.padding(top = 12.dp)) { onBack() }
        }
        return
    }

    val item = o.items.firstOrNull { it.id == openId && !it.mine }
    if (item != null) {
        GoodNewsReadPage(
            item, partnerName, myInitial, GoodNewsLogic.metaLine(item, partnerName), reply, o.replyMax, busy, error,
            onBack = { openId = null },
            onReplyText = { reply = it },
            onReply = {
                if (!busy) scope.launch {
                    busy = true; error = ""
                    api.replyGoodNews(token, item.id, GoodNewsLogic.clean(reply))
                        .onSuccess { accept(it); reply = "" }
                        .onFailure { error = t(R.string.points_error, it.userMessage()) }
                    busy = false
                }
            }
        ) { StorySlot(api, token, item, partnerName) }
    } else {
        val now = Instant.now()
        GoodNewsListPage(
            o, partnerName, myInitial,
            metaOf = { GoodNewsLogic.metaLine(it, partnerName, now) },
            isRecent = { n -> (!n.mine && n.reply == null) || runCatching { Duration.between(Instant.parse(n.createdAt), now).toDays() < 7 }.getOrDefault(false) },
            error = error, onBack = onBack,
            onCompose = { viewModel.goodNewsCompose = GoodNewsDraft() },
            onOpen = { open(it) }
        )
    }
}

/** Die Story einer Nachricht: lädt erst beim Tippen (in den Zwischenspeicher), zeigt dann das Standbild und spielt ab. Abgelaufen: nur ein Satz. */
@Composable
private fun StorySlot(api: ApiClient, token: String, item: GoodNewsItem, from: String) {
    if (item.video == null) return
    if (!GoodNewsLogic.storyActive(item)) {
        Text(t(R.string.goodnews_story_gone), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(item.id) { StoryVideo.cached(context, item.id) }
    var poster by remember(item.id) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(item.id) { mutableStateOf(false) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var playing by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id) {
        if (file.length() > 0) poster = withContext(Dispatchers.IO) { StoryVideo.poster(file)?.asImageBitmap() }
    }
    if (playing) StoryPlayer(file, from) { playing = false }
    else StoryFrame(poster, GoodNewsLogic.storyHoursLeft(item), loading, failed, from) {
        if (file.length() > 0) { playing = true; return@StoryFrame }
        scope.launch {
            loading = true; failed = false
            api.goodNewsVideo(token, item.id).onSuccess { bytes ->
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val part = File(file.parentFile, file.name + ".part")
                        part.writeBytes(bytes)
                        part.renameTo(file)
                    }.getOrDefault(false)
                }
                if (ok) {
                    poster = withContext(Dispatchers.IO) { StoryVideo.poster(file)?.asImageBitmap() }
                    playing = true
                } else failed = true
            }.onFailure { failed = true }
            loading = false
        }
    }
}

/**
 * Das Schreib-Blatt „Freu dich mit mir!“ über allen Seiten (im `HomeScreen`), geöffnet über [AppViewModel.goodNewsCompose]: aus dem Stimmungsblatt
 * nach einem Gefühl der Freude, aus dem Berühren-Blatt und von der Seite der guten Nachrichten. Ein Video kommt aus der Kamera-App (ohne Kamera-Recht)
 * oder der Galerie, wird gekürzt und verkleinert und erst beim Teilen hochgeladen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoodNewsComposeHost(viewModel: AppViewModel, token: String) {
    val draft = viewModel.goodNewsCompose ?: return
    val api = viewModel.apiClient
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val partnerName = partnerNameOf(viewModel, token)
    val limits = remember { GoodNewsOverview() }

    var text by remember(draft) { mutableStateOf("") }
    var video by remember(draft) { mutableStateOf<DraftVideo>(DraftVideo.None) }
    var videoFile by remember(draft) { mutableStateOf<File?>(null) }
    var capture by remember(draft) { mutableStateOf<File?>(null) }
    var prepJob by remember(draft) { mutableStateOf<Job?>(null) }
    var busy by remember(draft) { mutableStateOf(false) }
    var error by remember(draft) { mutableStateOf("") }

    fun dropVideo() {
        prepJob?.cancel(); prepJob = null
        videoFile?.delete(); videoFile = null
        capture?.delete(); capture = null
        video = DraftVideo.None
    }
    fun close() { if (busy) return; dropVideo(); viewModel.goodNewsCompose = null }

    fun process(uri: Uri) {
        prepJob?.cancel(); videoFile?.delete(); videoFile = null
        video = DraftVideo.Preparing
        prepJob = scope.launch {
            StoryVideo.prepare(context, uri, limits.videoMaxSeconds)
                .onSuccess { f ->
                    if (f.length() > limits.videoMaxBytes) { f.delete(); video = DraftVideo.Failed(t(R.string.goodnews_video_too_big)) }
                    else {
                        videoFile = f
                        val secs = withContext(Dispatchers.IO) { StoryVideo.seconds(f) }
                        video = DraftVideo.Ready(secs.coerceIn(1, limits.videoMaxSeconds))
                    }
                }
                .onFailure { if (it is CancellationException) throw it; video = DraftVideo.Failed(t(R.string.goodnews_video_failed)) }
            capture?.delete(); capture = null
        }
    }
    val record = rememberLauncherForActivityResult(RecordStory(limits.videoMaxSeconds)) { ok ->
        val f = capture
        if (ok && f != null && f.length() > 0) process(Uri.fromFile(f)) else { f?.delete(); capture = null }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) process(uri) }

    ModalBottomSheet(onDismissRequest = { close() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()) {
            GoodNewsComposeContent(
                draft.mood, partnerName, text, limits.textMax, video, limits.videoMaxSeconds, busy, error,
                ComposeActions(
                    onText = { text = it },
                    onRecord = {
                        error = ""
                        val (file, uri) = StoryVideo.captureTarget(context)
                        capture = file
                        runCatching { record.launch(uri) }.onFailure { file.delete(); capture = null; video = DraftVideo.Failed(t(R.string.goodnews_video_no_camera)) }
                    },
                    onPick = { error = ""; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    onRemoveVideo = { dropVideo() },
                    onSend = {
                        if (!busy) scope.launch {
                            busy = true; error = ""
                            val file = videoFile
                            val videoId = if (file != null) {
                                val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
                                if (bytes == null) null else api.uploadGoodNewsVideo(token, bytes).fold({ it.videoId }, { e -> error = t(R.string.points_error, e.userMessage()); null })
                            } else null
                            if (file != null && videoId == null) {
                                if (error.isEmpty()) error = t(R.string.goodnews_video_failed)
                                busy = false; return@launch
                            }
                            api.shareGoodNews(token, GoodNewsLogic.clean(text), draft.mood, videoId)
                                .onSuccess {
                                    viewModel.goodNewsVersion++
                                    busy = false
                                    close()
                                }
                                .onFailure { error = t(R.string.points_error, it.userMessage()); busy = false }
                        }
                    },
                    onSkip = { close() }
                )
            )
        }
    }
}
