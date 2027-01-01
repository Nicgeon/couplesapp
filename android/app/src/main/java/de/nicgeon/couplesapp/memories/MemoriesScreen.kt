package de.nicgeon.couplesapp.memories

import de.nicgeon.couplesapp.pairing.shownName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.network.MomentItem
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.core.network.PhotoSourceInfo
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val PREFS = "memories"
private const val KEY_PRIVACY = "privacy_ok"

/** Ein Bild vom Backend, mit Anmeldung geladen; bis es da ist, steht eine ruhige Fläche. */
@Composable
fun AuthImage(
    api: ApiClient, token: String, id: String, thumb: Boolean, modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop, maxSide: Int = 512, description: String? = null
) {
    val context = LocalContext.current
    var bitmap by remember(id, thumb) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(id, thumb, token) { bitmap = PhotoLoader.load(context, api, token, id, thumb, maxSide) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let { Image(it.asImageBitmap(), description, Modifier.fillMaxSize(), contentScale = contentScale) }
    }
}

/** Erinnerungen: Zeitleiste der gemeinsamen Fotos, Hochladen, Ansicht und Einstellungen der Quelle. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemoriesScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pages = remember(token) { PhotoPages { before -> api.photos(token, before) } }
    val items = pages.items
    val hasMore = pages.hasMore
    // Neben den Fotos: beantwortete Fragen, Meilensteine und Haustier-Ereignisse
    val moments = remember { mutableStateListOf<MomentItem>() }
    var momentsMore by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(TimelineFilter.ALL) }
    var expandedMoment by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var problem by remember { mutableStateOf("") }
    var source by remember { mutableStateOf<PhotoSourceInfo?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var uploadDone by remember { mutableIntStateOf(0) }
    var uploadTotal by remember { mutableIntStateOf(0) }
    var viewerId by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    // Das Zahnrad im Verteiler „Erinnerungen“ führt gleich zur Fotoquelle
    LaunchedEffect(viewModel.pendingMemorySettings) { if (viewModel.consumeMemorySettingsRequest()) showSettings = true }
    var showPrivacy by remember { mutableStateOf(false) }
    var pendingPick by remember { mutableStateOf(false) }

    val partnerFlow = remember(viewModel.pairingRepository, token) { viewModel.pairingRepository.observePartnerStatus(token) }
    val partnerResource by partnerFlow.collectAsState(initial = de.nicgeon.couplesapp.core.data.Resource.Loading(null))
    val partnerName = (partnerResource.data as? de.nicgeon.couplesapp.core.network.PartnerStatus.Found)?.partner
        ?.shownName()?.takeIf { it.isNotEmpty() } ?: t(R.string.common_partner)

    // Neue Fotos der anderen Person: die Zeitleiste lädt nach, während die Seite offen ist
    LaunchedEffect(Unit) {
        de.nicgeon.couplesapp.push.PushBus.events.collect { if (it.type == de.nicgeon.couplesapp.push.PushEventType.PHOTO) reload++ }
    }
    LaunchedEffect(reload, token) {
        loading = true
        problem = ""
        api.photoSource(token).onSuccess { source = it }
        pages.reload().onFailure { problem = it.userMessage() }
        // Die Momente sind eine Beigabe: scheitern sie, bleibt die Zeitleiste mit den Fotos
        api.moments(token).onSuccess { moments.clear(); moments.addAll(it.items); momentsMore = it.hasMore }
        loading = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            uploadDone = 0; uploadTotal = uris.size; problem = ""
            for (uri in uris) {
                val prepared = PhotoPrep.prepare(context, uri)
                if (prepared == null) {
                    problem = t(R.string.memories_unreadable)
                } else {
                    api.uploadPhoto(token, prepared.jpeg, null, prepared.takenAtIso).onFailure { problem = it.userMessage() }
                }
                uploadDone++
            }
            uploadTotal = 0
            reload++
        }
    }

    fun startPick() {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun onAdd() {
        val ok = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PRIVACY, false)
        if (ok) startPick() else { pendingPick = true; showPrivacy = true }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
                Text(t(R.string.memories_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }) { Icon(Icons.Filled.Settings, contentDescription = t(R.string.memories_source_title)) }
            }

            if (uploadTotal > 0) {
                Column(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(t(R.string.memories_uploading, minOf(uploadDone + 1, uploadTotal), uploadTotal), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    LinearProgressIndicator(progress = { uploadDone / uploadTotal.toFloat() }, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
            }
            // Der Partner hat eine andere Fotoquelle vorgeschlagen: gut sichtbar, mit direktem Weg zur Entscheidung
            source?.proposal?.takeIf { !it.mine }?.let {
                Surface(
                    shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { showSettings = true }
                ) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t(R.string.memories_proposal_title, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                        TextButton(onClick = { showSettings = true }) { Text(t(R.string.memories_proposal_view)) }
                    }
                }
            }
            source?.problem?.let { why ->
                Text(
                    why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.errorContainer).padding(14.dp)
                )
            }
            if (problem.isNotEmpty()) {
                Text(problem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }

            if (items.isEmpty() && moments.isEmpty() && !loading) {
                EmptyState(canAdd = source?.canUpload != false, source = source, onAdd = ::onAdd)
            } else {
                // Filter: alles zusammen oder nur Fotos, Fragen, Meilensteine
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TimelineFilter.ALL to R.string.memories_filter_all, TimelineFilter.PHOTOS to R.string.memories_filter_photos,
                        TimelineFilter.QUESTIONS to R.string.memories_filter_questions, TimelineFilter.MILESTONES to R.string.memories_filter_milestones,
                        TimelineFilter.GAMES to R.string.memories_filter_games
                    ).forEach { (f, label) ->
                        FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(t(label)) })
                    }
                }
                val entries = buildTimeline(items, moments, filter, AppLocale.locale())
                val anyMore = (hasMore && filter != TimelineFilter.QUESTIONS && filter != TimelineFilter.MILESTONES && filter != TimelineFilter.GAMES) || (momentsMore && filter != TimelineFilter.PHOTOS)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (filter == TimelineFilter.ALL || filter == TimelineFilter.PHOTOS) item(key = "info") { InfoRow(items.size, pages.count, source) }
                    if (entries.isEmpty() && !loading && filter != TimelineFilter.ALL) item(key = "empty") {
                        Text(
                            t(when (filter) { TimelineFilter.QUESTIONS -> R.string.memories_questions_empty; TimelineFilter.MILESTONES -> R.string.memories_milestones_empty; TimelineFilter.GAMES -> R.string.memories_games_empty; else -> R.string.memories_photos_label }),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                    items(entries, key = { (if (it is TimelineRow.Header) "h" else "") + it.key }) { entry ->
                        when (entry) {
                            is TimelineRow.Header -> Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 5.dp), verticalAlignment = Alignment.Bottom) {
                                Text(entry.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(entry.count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            is TimelineRow.Moment -> Box(Modifier.padding(vertical = 4.dp)) {
                                MomentCard(entry.item, partnerName, expandedMoment == entry.key, { expandedMoment = if (expandedMoment == entry.key) null else entry.key })
                            }
                            is TimelineRow.Photos -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                entry.items.forEach { photo ->
                                    AuthImage(
                                        api, token, photo.id, thumb = true,
                                        modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable { viewerId = photo.id },
                                        description = photo.caption ?: t(R.string.memories_photo)
                                    )
                                }
                                repeat(3 - entry.items.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    if (anyMore) item(key = "more") {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    if (hasMore) pages.loadMore().onFailure { problem = it.userMessage() }
                                    if (momentsMore) api.moments(token, before = moments.lastOrNull()?.day).onSuccess { moments.addAll(it.items); momentsMore = it.hasMore }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(t(R.string.memories_load_more)) }
                    }
                    item(key = "end") { Spacer(Modifier.height(96.dp)) }
                }
            }
        }
        // Der Knopf gehört zur Zeitleiste, auch wenn sie nur Fragen und Meilensteine zeigt; ohne alles zeigt der leere Zustand den Weg selbst
        if ((items.isNotEmpty() || moments.isNotEmpty()) && source?.canUpload != false) {
            FloatingActionButton(
                onClick = ::onAdd,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(60.dp)
            ) { Icon(Icons.Filled.Add, contentDescription = t(R.string.memories_add)) }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false; pendingPick = false },
            title = { Text(t(R.string.memories_privacy_title)) },
            text = { Text(t(R.string.memories_privacy_text)) },
            confirmButton = {
                Button(onClick = {
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PRIVACY, true).apply()
                    showPrivacy = false
                    if (pendingPick) { pendingPick = false; startPick() }
                }) { Text(t(R.string.memories_privacy_ok)) }
            },
            dismissButton = { TextButton(onClick = { showPrivacy = false; pendingPick = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }

    viewerId?.let { id ->
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            PhotoViewer(
                viewModel = viewModel, token = token, pages = pages, startIndex = index, source = source, partnerName = partnerName,
                onClose = { viewerId = null },
                onChanged = { reload++ }
            )
        } else viewerId = null
    }

    if (showSettings) {
        Dialog(onDismissRequest = { showSettings = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                MemorySourceScreen(viewModel, token, partnerName, onBack = { showSettings = false; reload++ })
            }
        }
    }
}

@Composable
private fun InfoRow(loaded: Int, count: Int?, source: PhotoSourceInfo?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                (if (count == null) "$loaded+ " else "$count ") + t(R.string.memories_photos_label),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        val text = when {
            source == null -> ""
            source.type == "immich" -> t(R.string.memories_source_immich_line, source.immichAlbum ?: "Immich")
            source.usedBytes != null && source.limitBytes != null -> t(R.string.memories_source_own_line, mb(source.usedBytes), mb(source.limitBytes))
            else -> ""
        }
        if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun mb(bytes: Long): String {
    val m = bytes / (1024.0 * 1024.0)
    return if (m >= 1024) String.format(AppLocale.locale(), "%.1f GB", m / 1024) else String.format(AppLocale.locale(), "%.0f MB", m)
}

@Composable
private fun EmptyState(canAdd: Boolean, source: PhotoSourceInfo?, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.size(132.dp).clip(RoundedCornerShape(36.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(t(R.string.memories_empty_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            if (source?.type == "immich") t(R.string.memories_empty_immich, source.immichAlbum ?: "Immich") else t(R.string.memories_empty_text),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
        if (canAdd) Button(onClick = onAdd, shape = CircleShape, modifier = Modifier.height(52.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(t(R.string.memories_add))
        }
    }
}

/** Vollbild-Ansicht: durchblättern, Beschriftung ändern, löschen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoViewer(
    viewModel: AppViewModel, token: String, pages: PhotoPages, startIndex: Int, source: PhotoSourceInfo?, partnerName: String,
    onClose: () -> Unit, onChanged: () -> Unit
) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val items = pages.items
    val pager = rememberPagerState(initialPage = startIndex) { items.size }
    // Beim Wischen in die Vergangenheit rechtzeitig die nächste Seite holen; ohne Netz nach einer Pause noch einmal, solange man am Ende steht
    val nearEnd by remember(pages) { derivedStateOf { pages.hasMore && pager.currentPage >= items.size - PhotoPages.AHEAD } }
    LaunchedEffect(pages, nearEnd, items.size) {
        while (nearEnd && pages.loadMore().isFailure) delay(3_000)
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var editCaption by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val dark = Color(0xFF0E0A1E)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(dark)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val photo = items.getOrNull(page)
                if (photo != null) AuthImage(api, token, photo.id, thumb = false, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit, maxSide = 2048, description = photo.caption)
            }
            val current = items.getOrNull(pager.currentPage)
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck), tint = Color(0xFFF1ECFF)) }
                Text(pages.count.let { all -> if (all == null) "${pager.currentPage + 1}" else t(R.string.memories_position, pager.currentPage + 1, all) }, color = Color(0xFFB9AEDB), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Spacer(Modifier.width(48.dp))
            }
            if (current != null) Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(dark.copy(alpha = 0.78f)).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                current.caption?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = Color(0xFFF1ECFF)) }
                val who = when (current.by) { "me" -> t(R.string.memories_by_me); "partner" -> t(R.string.memories_by_partner, partnerName); else -> null }
                val date = runCatching {
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(AppLocale.locale()).format(Instant.parse(current.takenAt).atZone(ZoneId.systemDefault()))
                }.getOrDefault("")
                Text(listOfNotNull(who, date.takeIf { it.isNotEmpty() }).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB9AEDB))
                if (status.isNotEmpty()) Text(status, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFB4AB))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    if (source?.type != "immich") OutlinedButton(onClick = { editCaption = true }, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t(R.string.memories_caption))
                    }
                    OutlinedButton(onClick = { confirmDelete = true }, shape = CircleShape, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(if (source?.type == "immich") t(R.string.memories_remove) else t(R.string.memories_delete))
                    }
                }
            }
        }
    }

    val current = items.getOrNull(pager.currentPage)
    if (confirmDelete && current != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (source?.type == "immich") t(R.string.memories_remove_title) else t(R.string.memories_delete_title)) },
            text = { Text(if (source?.type == "immich") t(R.string.memories_remove_text) else t(R.string.memories_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        api.deletePhoto(token, current.id).onSuccess { onChanged(); onClose() }.onFailure { status = it.userMessage() }
                    }
                }) { Text(if (source?.type == "immich") t(R.string.memories_remove) else t(R.string.memories_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
    if (editCaption && current != null) {
        var text by remember(current.id) { mutableStateOf(current.caption ?: "") }
        AlertDialog(
            onDismissRequest = { editCaption = false },
            title = { Text(t(R.string.memories_caption)) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(200) }, singleLine = false, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    editCaption = false
                    scope.launch { api.setPhotoCaption(token, current.id, text.trim().ifEmpty { null }).onSuccess { onChanged() }.onFailure { status = it.userMessage() } }
                }) { Text(t(R.string.common_speichern)) }
            },
            dismissButton = { TextButton(onClick = { editCaption = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}
