package de.nicgeon.couplesapp.memories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ImmichAlbumDto
import de.nicgeon.couplesapp.core.network.PhotoSourceInfo
import de.nicgeon.couplesapp.core.network.PhotoSourceProposal
import de.nicgeon.couplesapp.core.network.SetPhotoSourceBody
import de.nicgeon.couplesapp.core.network.StatusResponse
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.launch

/**
 * Fotoquelle als eigenständiger Bildschirm (Zahnrad in den Erinnerungen). Dieselbe Auswahl gibt es unter Konto > Erinnerungen
 * ([MemorySourceContent]); beide Wege bearbeiten dieselben Einstellungen.
 */
@Composable
fun MemorySourceScreen(viewModel: AppViewModel, token: String, partnerName: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(t(R.string.memories_source_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        MemorySourceContent(viewModel, token, partnerName)
    }
}

/**
 * Wo die gemeinsamen Fotos liegen: eigener Speicher (Standard) oder ein Album in Immich, ohne eigene Kopfzeile (für Konto > Erinnerungen, den
 * Einrichtungsassistenten und [MemorySourceScreen]). Beide sehen dieselbe Quelle, und eine Änderung ist ein Vorschlag: Eine Person füllt aus, die
 * andere nimmt an, ändert sie ihn, wird die erste erneut gefragt; bis zur Annahme gilt die bisherige Quelle. [onChanged] meldet jeden neuen Stand.
 */
@Composable
fun ColumnScope.MemorySourceContent(viewModel: AppViewModel, token: String, partnerName: String, onChanged: (PhotoSourceInfo) -> Unit = {}) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<PhotoSourceInfo?>(null) }
    var choice by remember { mutableStateOf("own") }
    // Den Vorschlag des Partners nicht annehmen, sondern anders einrichten
    var changing by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var albums by remember { mutableStateOf<List<ImmichAlbumDto>?>(null) }
    var newAlbum by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    suspend fun reload(first: Boolean = false) {
        api.photoSource(token).onSuccess {
            current = it
            if (first) choice = it.proposal?.takeIf { p -> !p.mine }?.type ?: it.type
            onChanged(it)
        }
    }
    LaunchedEffect(token) { reload(first = true) }
    // Eine Meldung des Partners zur Fotoquelle (Vorschlag, Antwort) holt den Stand sofort nach
    LaunchedEffect(token) {
        de.nicgeon.couplesapp.push.PushBus.events.collect { if (it.type == de.nicgeon.couplesapp.push.PushEventType.PHOTO_SOURCE) reload() }
    }

    /** Ein Vorschlag wurde abgeschickt (oder die Quelle war schon so): Formular leeren, Stand neu holen. */
    fun sent(result: Result<StatusResponse>) {
        result.onSuccess {
            note = if (it.status == "proposed") t(R.string.memories_proposal_sent, partnerName) else ""
            status = ""; changing = false; albums = null; apiKey = ""; newAlbum = ""
            scope.launch { reload() }
        }.onFailure { status = it.userMessage() }
        busy = false
    }

    val proposal = current?.proposal
    val theirs = proposal?.takeIf { !it.mine }
    val mine = proposal?.takeIf { it.mine }
    Text(t(R.string.memories_source_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))

    current?.let { c ->
        Text(t(R.string.memories_proposal_active, describeProposal(PhotoSourceProposal(mine = false, type = c.type, immichHost = c.immichHost, immichAlbum = c.immichAlbum))), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp))
    }

    // Fehler stehen oben, nicht unter dem langen Formular, wo man sie übersieht
    if (status.isNotEmpty()) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
        }
    }
    // Die Bestätigung gilt, solange der Vorschlag wartet
    val shownNote = if (mine != null) note else ""
    if (shownNote.isNotEmpty()) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(shownNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
        }
    }

    // Der Vorschlag steht über der Auswahl; der des Partners allein, solange man ihn nicht ändern will
    ProposalSection(
        proposal = proposal, partnerName = partnerName, changing = changing, busy = busy,
        onAccept = { busy = true; scope.launch { api.acceptPhotoSource(token).onSuccess { status = ""; note = ""; reload() }.onFailure { status = it.userMessage() }; busy = false } },
        onChange = { changing = true; choice = theirs?.type ?: "own" },
        onDecline = { busy = true; scope.launch { api.declinePhotoSource(token).onSuccess { status = ""; note = ""; reload() }.onFailure { status = it.userMessage() }; busy = false } }
    )
    if (theirs != null && !changing) return

    SourceCard(
        selected = choice == "own", title = t(R.string.memories_source_own), tag = t(R.string.memories_source_own_tag),
        text = t(R.string.memories_source_own_text), onClick = { choice = "own" }
    )
    SourceCard(
        selected = choice == "immich", title = "Immich", tag = t(R.string.memories_source_immich_tag),
        text = t(R.string.memories_source_immich_text), onClick = { choice = "immich" }
    )

    if (choice == "immich") {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t(R.string.memories_immich_connect), style = MaterialTheme.typography.titleMedium)
                if (current?.type == "immich") {
                    Text(t(R.string.memories_immich_connected, current?.immichAlbum ?: "", current?.immichHost ?: ""), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                // Welche Rechte der Schlüssel braucht, steht direkt vor den Feldern
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(t(R.string.memories_immich_perms_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(t(R.string.memories_immich_perms_steps), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(t(R.string.memories_immich_perms_list), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(t(R.string.memories_immich_perms_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                OutlinedTextField(
                    value = url, onValueChange = { url = it; albums = null }, singleLine = true,
                    label = { Text(t(R.string.account_adresse)) }, placeholder = { Text("https://fotos.example.org") },
                    shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey, onValueChange = { apiKey = it; albums = null }, singleLine = true,
                    label = { Text(t(R.string.memories_immich_key)) }, visualTransformation = PasswordVisualTransformation(),
                    shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()
                )
                val list = albums
                if (list == null) {
                    Button(
                        onClick = {
                            busy = true; status = ""
                            scope.launch {
                                api.immichAlbums(token, url.trim(), apiKey.trim()).onSuccess { albums = it }.onFailure { status = it.userMessage() }
                                busy = false
                            }
                        },
                        enabled = !busy && url.isNotBlank() && apiKey.isNotBlank(), shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(t(R.string.memories_immich_find_albums)) }
                } else {
                    Text(t(R.string.memories_immich_pick_album), style = MaterialTheme.typography.titleSmall)
                    list.forEach { album ->
                        OutlinedButton(
                            onClick = {
                                busy = true; status = ""
                                scope.launch { sent(api.setPhotoSource(token, SetPhotoSourceBody("immich", url.trim(), apiKey.trim(), albumId = album.id))) }
                            },
                            enabled = !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("${album.name} (${album.count})") }
                    }
                    OutlinedTextField(
                        value = newAlbum, onValueChange = { newAlbum = it.take(100) }, singleLine = true,
                        label = { Text(t(R.string.memories_immich_new_album)) }, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            busy = true; status = ""
                            scope.launch { sent(api.setPhotoSource(token, SetPhotoSourceBody("immich", url.trim(), apiKey.trim(), newAlbumName = newAlbum.trim()))) }
                        },
                        enabled = !busy && newAlbum.isNotBlank(), shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(t(R.string.memories_immich_create)) }
                }
                Text(t(R.string.memories_immich_key_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else if (current?.type == "immich" || changing) {
        Button(
            onClick = {
                busy = true
                scope.launch { sent(api.setPhotoSource(token, SetPhotoSourceBody("own"))) }
            },
            enabled = !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text(t(R.string.memories_use_own)) }
    }
}

/** Beschreibung eines Vorschlags in einer Zeile: das Immich-Album samt Adresse oder der eigene Speicher. */
internal fun describeProposal(p: PhotoSourceProposal): String =
    if (p.type == "immich") t(R.string.memories_proposal_immich, p.immichAlbum ?: "Immich", p.immichHost ?: "") else t(R.string.memories_proposal_own)

/**
 * Der offene Vorschlag für die Fotoquelle. Ist er vom Partner: annehmen, anders einrichten (dann wird der Partner erneut gefragt) oder ablehnen,
 * und zwar nur, solange man ihn nicht ändert ([changing]). Ist er von mir: er wartet, und ich kann ihn zurückziehen (dasselbe wie [onDecline]).
 */
@Composable
internal fun ColumnScope.ProposalSection(
    proposal: PhotoSourceProposal?, partnerName: String, changing: Boolean, busy: Boolean,
    onAccept: () -> Unit, onChange: () -> Unit, onDecline: () -> Unit
) {
    if (proposal == null) return
    // Auf der getönten Karte tragen die zweiten Knöpfe die Textfarbe der Karte, sonst sind Rand und Schrift zu blass (vor allem im dunklen Thema)
    val on = MaterialTheme.colorScheme.onTertiaryContainer
    val secondary = ButtonDefaults.outlinedButtonColors(contentColor = on)
    val edge = BorderStroke(1.dp, on.copy(alpha = 0.6f))
    if (!proposal.mine && !changing) {
        ProposalCard(title = t(R.string.memories_proposal_title, partnerName), what = describeProposal(proposal), hint = t(R.string.memories_proposal_theirs_hint, partnerName)) {
            Button(onClick = onAccept, enabled = !busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(t(R.string.memories_proposal_accept)) }
            OutlinedButton(onClick = onChange, enabled = !busy, shape = CircleShape, colors = secondary, border = edge, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(t(R.string.memories_proposal_change)) }
            TextButton(onClick = onDecline, enabled = !busy, colors = ButtonDefaults.textButtonColors(contentColor = on), modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(t(R.string.memories_proposal_decline)) }
        }
    } else if (proposal.mine) {
        ProposalCard(title = t(R.string.memories_proposal_mine_title, partnerName), what = describeProposal(proposal), hint = t(R.string.memories_proposal_mine_hint, partnerName)) {
            OutlinedButton(onClick = onDecline, enabled = !busy, shape = CircleShape, colors = secondary, border = edge, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(t(R.string.memories_proposal_withdraw)) }
        }
    }
}

/** Eine Karte für einen offenen Vorschlag: wer vorschlägt, was, ein Satz dazu und die Knöpfe darunter. */
@Composable
private fun ProposalCard(title: String, what: String, hint: String, buttons: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = scheme.tertiaryContainer, border = BorderStroke(1.dp, scheme.tertiary)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onTertiaryContainer)
            Text(what, style = MaterialTheme.typography.titleSmall, color = scheme.onTertiaryContainer)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = scheme.onTertiaryContainer)
            Spacer(Modifier.height(4.dp))
            buttons()
        }
    }
}

@Composable
private fun SourceCard(selected: Boolean, title: String, tag: String, text: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (selected) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Surface(shape = CircleShape, color = scheme.surfaceVariant) { Text(tag, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) }
                }
                Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}
