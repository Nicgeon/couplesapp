package de.nicgeon.couplesapp.games

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.ui.EqualTiles
import de.nicgeon.couplesapp.memories.AuthImage
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/**
 * Minispiele für zwei (Punkt „Minispiele“): die Übersicht mit Einladungen und laufenden Spielen, darunter das Brett des geöffneten Spiels. Der Server
 * kennt die Regeln und den ganzen Stand; die App schickt Züge und zeigt, was er zurückgibt. Aktualisiert wird live (Netzkanal und Meldungen), beim
 * Zurückkehren in die App und nach jedem eigenen Zug; scheitert eine Abfrage im aufwachenden Netz, wiederholt sie sich ([loadWithRetry]).
 */
@Composable
fun GamesScreen(viewModel: AppViewModel, token: String, partnerName: String, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var games by remember { mutableStateOf<List<GameInfo>?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf<GameHistoryResponse?>(null) }
    var showHistory by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(token, tick) {
        loadWithRetry { api.games(token) }.onSuccess { games = it.games; message = "" }.onFailure { if (it is CancellationException) throw it; if (games == null) message = it.userMessage() }
    }
    // Der Netzkanal meldet nur „bei einem Spiel hat sich etwas geändert“; nach einem Abbruch verbindet er sich nach ein paar Sekunden neu
    LaunchedEffect(token) {
        while (true) {
            // Beim Verbinden gleich nachladen: Was während einer Unterbrechung passiert ist, hat der Kanal nicht gemeldet
            runCatching { api.connectGamesSocket(token, onOpen = { tick++ }) { tick++ } }
            delay(5_000)
        }
    }
    LaunchedEffect(Unit) { PushBus.events.collect { if (it.type == PushEventType.GAME) tick++ } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Die Summen für die Zeile „Verlauf“: beim Öffnen und wenn eine Partie zu Ende gegangen ist (nicht bei jeder Änderung, die Abfrage hat ein Limit)
    val finishedCount = games?.count { it.isFinished }
    LaunchedEffect(token, finishedCount, showHistory) {
        if (!showHistory) api.gameHistory(token).onSuccess { history = it }.onFailure { if (it is CancellationException) throw it }
    }

    val open = openId?.let { id -> games?.firstOrNull { it.id == id } }
    BackHandler(enabled = showHistory) { showHistory = false }
    if (showHistory) {
        GamesHistoryScreen(viewModel.apiClient, token, partnerName, onBack = { showHistory = false })
        return
    }
    // Zurück aus einem Spiel führt zur Übersicht (nicht gleich aus den Spielen heraus)
    BackHandler(enabled = openId != null) { openId = null; tick++ }

    if (openId != null) {
        GameScreen(
            api = viewModel.apiClient, token = token, id = openId!!, partnerName = partnerName, refresh = tick,
            onBack = { openId = null; tick++ },
            onRematch = { kind ->
                scope.launch { api.createGame(token, kind).onSuccess { openId = null; tick++ }.onFailure { message = it.userMessage(); openId = null } }
            },
            onGone = { openId = null; tick++ },
            knownInfo = open, hapticsOn = viewModel.ui.gameHaptics, onFocus = { viewModel.gameFocus = it }
        )
        return
    }

    GamesHub(
        games = games, partnerName = partnerName, busy = busy, message = message, totals = history?.totals, onHistory = { showHistory = true },
        onBack = onBack,
        onOpen = { openId = it.id },
        onCreate = { kind ->
            busy = true
            scope.launch {
                api.createGame(token, kind.wire).onSuccess { message = ""; tick++ }.onFailure { message = it.userMessage() }
                busy = false
            }
        },
        onAccept = { game ->
            busy = true
            scope.launch {
                api.acceptGame(token, game.id).onSuccess { message = ""; openId = game.id; tick++ }.onFailure { message = it.userMessage() }
                busy = false
            }
        },
        onDecline = { game ->
            busy = true
            scope.launch { api.declineGame(token, game.id).onSuccess { message = "" }.onFailure { message = it.userMessage() }; tick++; busy = false }
        },
        onRemove = { game ->
            scope.launch { api.deleteGame(token, game.id).onFailure { message = it.userMessage() }; tick++ }
        }
    )
}

/** Die Übersicht ohne Netz (für den Render-Prüfstand): Spiele, bei denen ich dran bin, Einladungen, wartende und beendete, dazu „Neues Spiel“. */
@Composable
internal fun GamesHub(
    games: List<GameInfo>?, partnerName: String, busy: Boolean, message: String, totals: GameTotals?, onHistory: () -> Unit,
    onBack: () -> Unit, onOpen: (GameInfo) -> Unit, onCreate: (GameKind) -> Unit,
    onAccept: (GameInfo) -> Unit, onDecline: (GameInfo) -> Unit, onRemove: (GameInfo) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val groups = remember(games) { groupGames(games.orEmpty()) }
    var confirmRemove by remember { mutableStateOf<GameInfo?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(t(R.string.games_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
            Spacer(Modifier.width(48.dp))
        }
        Text(t(R.string.games_sub, partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        if (message.isNotEmpty()) {
            Surface(shape = MaterialTheme.shapes.medium, color = scheme.errorContainer) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
            }
        }

        if (groups.myTurn.isNotEmpty()) {
            SectionTitle(t(R.string.games_section_my_turn))
            groups.myTurn.forEach { GameRow(it, partnerName, highlight = true) { onOpen(it) } }
        }
        if (groups.invitesMe.isNotEmpty()) {
            SectionTitle(t(R.string.games_section_invites))
            groups.invitesMe.forEach { InviteRow(it, partnerName, busy, onAccept = { onAccept(it) }, onDecline = { onDecline(it) }) }
        }
        if (groups.waiting.isNotEmpty()) {
            SectionTitle(t(R.string.games_section_waiting, partnerName))
            groups.waiting.forEach { g ->
                if (g.isInvited) WaitingInviteRow(g, partnerName, busy) { onDecline(g) } else GameRow(g, partnerName) { onOpen(g) }
            }
        }

        SectionTitle(t(R.string.games_section_new))
        val list = games.orEmpty()
        EqualTiles(modifier = Modifier.fillMaxWidth(), gap = 10.dp, minHeight = 128.dp) {
            GameKind.entries.forEach { kind -> KindCard(kind, hasOpenGame(list, kind), busy, Modifier) { onCreate(kind) } }
        }

        if (groups.finished.isNotEmpty()) {
            SectionTitle(t(R.string.games_section_finished))
            groups.finished.forEach { g -> GameRow(g, partnerName, trailingRemove = { confirmRemove = g }) { onOpen(g) } }
        }
        // Der Verlauf aller zu Ende gespielten Partien, auch der schon entfernten
        if (totals != null && totals.played > 0) {
            SectionTitle(t(R.string.games_section_history))
            HistoryLink(totals, partnerName, onHistory)
        }
        if (games == null && message.isEmpty()) Text(t(R.string.games_loading), color = scheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
        Spacer(Modifier.size(8.dp))
    }
    confirmRemove?.let { g ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text(t(R.string.games_remove_title)) },
            text = { Text(t(R.string.games_remove_text)) },
            confirmButton = { TextButton(onClick = { onRemove(g); confirmRemove = null }) { Text(t(R.string.games_remove)) } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

/** Die Zeile „Verlauf“ unter den Spielen: Anzahl und Spielstand, tippen öffnet die Seite. */
@Composable
private fun HistoryLink(totals: GameTotals, partnerName: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val summary = historySummary(totals, partnerName)
    Surface(
        shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClickLabel = t(R.string.games_history_open), onClick = onClick).semantics { contentDescription = t(R.string.games_section_history) + ". " + summary }
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(t(R.string.games_section_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 6.dp).semantics { heading() })
}

@Composable
internal fun statusLine(game: GameInfo, partnerName: String): String = when (val s = statusOf(game)) {
    GameStatus.InvitedMe -> t(R.string.games_status_invited_me, partnerName)
    GameStatus.InvitedThem -> t(R.string.games_status_invited_them, partnerName)
    GameStatus.MyTurn -> t(R.string.games_status_my_turn)
    GameStatus.TheirTurn -> t(R.string.games_status_their_turn, partnerName)
    is GameStatus.Done -> t(resultText(s.result), partnerName)
}

/** Eine Zeile für ein Spiel: Symbol, Name, Stand. */
@Composable
private fun GameRow(game: GameInfo, partnerName: String, highlight: Boolean = false, trailingRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.fromWire(game.kind) ?: return
    val title = t(kind.title)
    val status = statusLine(game, partnerName)
    Surface(
        shape = MaterialTheme.shapes.large, color = if (highlight) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(if (highlight) 2.dp else 1.dp, if (highlight) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClickLabel = t(R.string.games_open), onClick = onClick)
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GameLogo(kind, 44.dp)
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(status, style = MaterialTheme.typography.bodyMedium, color = if (highlight) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
            }
            if (trailingRemove != null) TextButton(onClick = trailingRemove, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.games_remove)) }
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        }
    }
}

/** Eine Einladung an mich: annehmen oder ablehnen. */
@Composable
private fun InviteRow(game: GameInfo, partnerName: String, busy: Boolean, onAccept: () -> Unit, onDecline: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.fromWire(game.kind) ?: return
    // Salbeigrün wie im Entwurf (Einladungen sind etwas Gutes), nicht die Vorgabe des Materialthemas
    val dark = de.nicgeon.couplesapp.core.theme.CouplesTheme.extras.isDark
    val container = if (dark) androidx.compose.ui.graphics.Color(0xFF1F3A2B) else androidx.compose.ui.graphics.Color(0xFFDCEFE2)
    val onContainer = if (dark) androidx.compose.ui.graphics.Color(0xFFCFE8D8) else androidx.compose.ui.graphics.Color(0xFF1F4A33)
    Surface(shape = MaterialTheme.shapes.large, color = container, border = BorderStroke(1.dp, scheme.tertiary)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GameLogo(kind, 44.dp)
                Column {
                    Text(t(kind.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onContainer)
                    Text(t(R.string.games_status_invited_me, partnerName), style = MaterialTheme.typography.bodyMedium, color = onContainer)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onAccept, enabled = !busy, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(t(R.string.games_accept)) }
                OutlinedButton(onClick = onDecline, enabled = !busy, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(t(R.string.games_decline)) }
            }
        }
    }
}

/** Meine Einladung, auf die noch keine Antwort kam: zurückziehen. */
@Composable
private fun WaitingInviteRow(game: GameInfo, partnerName: String, busy: Boolean, onWithdraw: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.fromWire(game.kind) ?: return
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GameLogo(kind, 44.dp)
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(t(kind.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(t(R.string.games_status_invited_them, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            TextButton(onClick = onWithdraw, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.games_withdraw)) }
        }
    }
}

/** Eine Karte der Auswahl „Neues Spiel“: tippen lädt den Partner ein. Läuft von der Art schon eins, ist sie ausgegraut. */
@Composable
private fun KindCard(kind: GameKind, open: Boolean, busy: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val enabled = !open && !busy
    Surface(
        shape = MaterialTheme.shapes.large, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.clip(MaterialTheme.shapes.large).clickable(enabled = enabled, role = Role.Button, onClickLabel = t(R.string.games_invite), onClick = onClick)
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GameLogo(kind, 48.dp, dimmed = !enabled)
            Text(t(kind.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant)
            Text(if (open) t(R.string.games_already_open) else t(kind.blurb), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

/** Das Spiel mit Kopfzeile, Stand, Brett und den Knöpfen darunter (beenden, Revanche). Holt den Stand bei jeder Änderung von [refresh] neu. */
@Composable
internal fun GameScreen(
    api: de.nicgeon.couplesapp.core.network.ApiClient, token: String, id: String, partnerName: String, refresh: Int,
    onBack: () -> Unit, onRematch: (String) -> Unit, onGone: () -> Unit, knownInfo: GameInfo?, hapticsOn: Boolean = false, onFocus: (Boolean) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var detail by remember(id) { mutableStateOf<GameDetail?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }

    val haptics = rememberGameHaptics(hapticsOn)
    // Ein neuer Stand kann etwas zu spüren geben (ich bin dran, Treffer, Ende); beim ersten Laden nicht
    var previous by remember(id) { mutableStateOf<GameDetail?>(null) }
    val shake = rememberScreenShake()
    val reduceMotion = LocalCouplesUi.current.reduceMotion
    LaunchedEffect(detail) {
        val now = detail ?: return@LaunchedEffect
        beatsFor(previous, now).forEach { beat ->
            // Wackeln und Vibration laufen zugleich; „Weniger Bewegung“ schaltet nur das Wackeln ab
            if (!reduceMotion && beat.shake > 0f) launch { shake.play(beat.shake) }
            haptics.play(beat)
        }
        previous = now
    }

    LaunchedEffect(id, token, refresh) {
        loadWithRetry { api.game(token, id) }.onSuccess { detail = it; error = "" }.onFailure { e ->
            // Netzkanal und Meldung melden denselben Zug und lösen zwei Abfragen kurz nacheinander aus: die erste wird abgebrochen und darf nicht aus dem Spiel werfen
            when (gameLoadFailure(e, hasDetail = detail != null)) {
                GameLoadFailure.CANCELLED -> throw e
                GameLoadFailure.GONE -> onGone()
                GameLoadFailure.SHOW -> error = e.userMessage()
                GameLoadFailure.KEEP -> Unit
            }
        }
    }
    val current = detail
    val ctx = current?.let { d ->
        GameCtx(
            game = d.game, state = d.state, partnerName = partnerName, busy = busy,
            send = { mv ->
                haptics.tick()
                busy = true
                scope.launch {
                    api.moveGame(token, id, mv).onSuccess { detail = it; error = "" }.onFailure { if (it is CancellationException) throw it; error = it.userMessage() }
                    busy = false
                }
            },
            photo = { photoId, modifier -> AuthImage(api, token, photoId, thumb = true, modifier = modifier, description = null) },
            haptics = haptics
        )
    }
    val kind = current?.let { GameKind.fromWire(it.game.kind) }

    // Fokus-Modus (Zeichnen): das Blatt nimmt den ganzen Bildschirm, die Navigationsleiste der Startseite verschwindet mit
    val focus = current != null && kind != null && gameFocus(kind, current.game, current.state)
    DisposableEffect(focus) {
        onFocus(focus)
        onDispose { onFocus(false) }
    }
    val density = LocalDensity.current.density
    if (focus && ctx != null) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = shake.offsetDp * density }) {
            DrawFocusScreen(ctx, onBack = onBack, notice = error)
        }
        return
    }

    // Kopf, Zuganzeige und Fehler bleiben oben stehen, nur das Brett scrollt: so sieht man auch auf einem langen Brett (Schiffe) immer, wer dran ist
    Column(
        Modifier.fillMaxSize().graphicsLayer { translationX = shake.offsetDp * density }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                kind?.let { GameLogo(it, 32.dp); Spacer(Modifier.width(10.dp)) }
                Text(
                    kind?.let { t(it.title) } ?: "", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false).semantics { heading() }
                )
            }
            Spacer(Modifier.width(48.dp))
        }
        if (current != null && ctx != null && kind != null) {
            StatusChip(current.game, partnerName, tone = if (kind.cardLook) kind.tone else null)
            if (error.isNotEmpty()) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
                    Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Die Spiele im Kartenlook bringen ihren eigenen Rahmen mit
                if (kind.cardLook) GameBody(kind, ctx) else TurnFrame(mine = current.game.isActive && current.game.turnMine) { GameBody(kind, ctx) }
                if (current.game.isFinished) {
                    Button(onClick = { onRematch(kind.wire) }, shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(t(R.string.games_rematch)) }
                    TextButton(onClick = { scope.launch { api.deleteGame(token, id); onGone() } }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.games_remove)) }
                } else if (current.game.isActive) {
                    TextButton(onClick = { confirmEnd = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.games_end)) }
                }
            }
        } else if (error.isNotEmpty()) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(4.dp))
        } else {
            Text(t(R.string.games_loading), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
        }
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(t(R.string.games_end_title)) },
            text = { Text(t(R.string.games_end_text, partnerName)) },
            confirmButton = { TextButton(onClick = { confirmEnd = false; scope.launch { api.deleteGame(token, id); onGone() } }) { Text(t(R.string.games_end)) } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

/**
 * Die Zuganzeige über dem Brett, schwer zu übersehen: „Du bist dran“ als volle Farbfläche mit Symbol, das Warten und das Ende ruhiger.
 * Zustand steht immer in Wort, Symbol und Farbe zugleich; ein Bildschirmleser liest Änderungen von selbst vor. Nichts blinkt.
 */
@Composable
internal fun StatusChip(game: GameInfo, partnerName: String, tone: LogoTone? = null) {
    val scheme = MaterialTheme.colorScheme
    val state = statusOf(game)
    val mine = state is GameStatus.MyTurn
    val over = state is GameStatus.Done
    // Im Kartenlook trägt „Du bist dran“ die volle Farbe des Spiels
    val card = tone?.cardColors()
    val container = if (mine) card?.edge ?: scheme.primary else if (over) scheme.secondaryContainer else scheme.surfaceVariant
    val content = if (mine) card?.ink ?: scheme.onPrimary else if (over) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    val icon = when (state) {
        is GameStatus.MyTurn -> Icons.Filled.PlayArrow
        is GameStatus.Done -> if (state.result == "win") Icons.Filled.EmojiEvents else Icons.Filled.Flag
        else -> Icons.Filled.HourglassTop
    }
    Surface(
        shape = MaterialTheme.shapes.large, color = container,
        modifier = Modifier.fillMaxWidth().semantics { heading(); liveRegion = LiveRegionMode.Polite }
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(28.dp))
            Text(statusLine(game, partnerName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = content)
        }
    }
}

/** Ein Rahmen ums Brett: kräftig in der Farbe der Anzeige, wenn ich dran bin, sonst dünn und ruhig. */
@Composable
internal fun TurnFrame(mine: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().border(if (mine) 3.dp else 1.dp, if (mine) scheme.primary else scheme.outlineVariant, MaterialTheme.shapes.large).padding(12.dp)
    ) { content() }
}

/** Alles, was ein Brett braucht: den Stand, wer ich bin, ob ich ziehen darf, und wie ich einen Zug abschicke. [photo] zeigt ein Foto des Paars (Memory). */
class GameCtx(
    val game: GameInfo, val state: JsonObject, val partnerName: String, val busy: Boolean, val send: (JsonObject) -> Unit,
    val photo: (@Composable (String, Modifier) -> Unit)? = null, val haptics: GameHaptics = GameHaptics.None
) {
    /** Ich darf jetzt ziehen: das Spiel läuft, ich bin dran und ein früherer Zug ist angekommen. */
    val myTurn: Boolean get() = game.isActive && game.turnMine && !busy
    val seat: Int get() = game.seat
}

@Composable
internal fun GameBody(kind: GameKind, c: GameCtx, initialText: String = "") = when (kind) {
    GameKind.TICTACTOE -> TicTacToeBoard(c)
    GameKind.CONNECT4 -> ConnectFourBoard(c)
    GameKind.BATTLESHIP -> BattleshipBoard(c)
    GameKind.MEMORY -> MemoryBoard(c)
    GameKind.DRAW -> DrawGuessBoard(c)
    GameKind.WORDLE -> WordleBoard(c, initialText)
    GameKind.TRUTHDARE -> TruthOrDareBoard(c)
    GameKind.KNOWME -> KnowMeBoard(c)
}
