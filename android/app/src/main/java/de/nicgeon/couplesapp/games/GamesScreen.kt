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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.History
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
fun GamesScreen(viewModel: AppViewModel, token: String, partnerName: String, coupleLanguage: String?, onBack: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    var games by remember { mutableStateOf<List<GameInfo>?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf<GameHistoryResponse?>(null) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    // „Spielverlauf“ im Verteiler „Erinnerungen“ öffnet gleich den Verlauf
    LaunchedEffect(viewModel.pendingGamesHistory) { if (viewModel.consumeGamesHistoryRequest()) showHistory = true }
    // Spiele mit Wörtern (Wörter-Duell) fragen beim Einladen nach der Sprache der Wörter; die Vorgabe kommt aus Konto > Paar
    var languageFor by remember { mutableStateOf<GameKind?>(null) }
    var chosenLang by remember { mutableStateOf(GameLang.EN) }
    var showCoupleLang by remember { mutableStateOf(false) }
    var coupleBusy by remember { mutableStateOf(false) }
    var coupleError by remember { mutableStateOf("") }
    fun invite(kind: GameKind, lang: String?) {
        busy = true
        scope.launch {
            api.createGame(token, kind.wire, lang).onSuccess { message = ""; tick++ }.onFailure { message = it.userMessage() }
            busy = false
        }
    }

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
            onRematch = { kind, lang ->
                scope.launch { api.createGame(token, kind, lang).onSuccess { openId = null; tick++ }.onFailure { message = it.userMessage(); openId = null } }
            },
            onGone = { openId = null; tick++ },
            knownInfo = open, hapticsOn = viewModel.ui.gameHaptics, onFocus = { viewModel.gameFocus = it }, totals = history?.totals
        )
        return
    }

    GamesHub(
        games = games, partnerName = partnerName, busy = busy, message = message, totals = history?.totals, onHistory = { showHistory = true },
        onBack = onBack,
        onOpen = { openId = it.id },
        onCreate = { kind ->
            if (kind.choosesLanguage) { chosenLang = defaultGameLang(coupleLanguage, de.nicgeon.couplesapp.core.i18n.AppLocale.language()); languageFor = kind }
            else invite(kind, null)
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

    languageFor?.let { kind ->
        GameLanguageSheet(
            kind = kind, partnerName = partnerName, selected = chosenLang, couple = GameLang.fromWire(coupleLanguage), busy = busy,
            onSelect = { chosenLang = it },
            onInvite = { languageFor = null; invite(kind, chosenLang.wire) },
            onChangeCouple = { coupleError = ""; showCoupleLang = true },
            onDismiss = { languageFor = null }
        )
    }
    if (showCoupleLang) {
        de.nicgeon.couplesapp.account.CoupleLanguageSheet(
            current = coupleLanguage, busy = coupleBusy, error = coupleError,
            onSave = { value ->
                coupleBusy = true; coupleError = ""
                scope.launch {
                    api.setGameLanguage(token, value)
                        .onSuccess {
                            viewModel.pairingRepository.onPartnerFound(de.nicgeon.couplesapp.core.network.PartnerStatus.Found(it))
                            // Die neue Vorgabe belegt die Wahl vor
                            GameLang.fromWire(it.gameLanguage)?.let { lang -> chosenLang = lang }
                            showCoupleLang = false
                        }
                        .onFailure { if (it is CancellationException) throw it; coupleError = t(R.string.couple_lang_error, it.userMessage()) }
                    coupleBusy = false
                }
            },
            onDismiss = { showCoupleLang = false }
        )
    }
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
    val shape = RoundedCornerShape(26.dp)
    GameCardFrame(
        LogoTone.VIOLET, radius = 26.dp, padding = PaddingValues(12.dp),
        modifier = Modifier.clip(shape).clickable(role = Role.Button, onClickLabel = t(R.string.games_history_open), onClick = onClick).semantics { contentDescription = t(R.string.games_section_history) + ". " + summary }
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.History, contentDescription = null, tint = LogoTone.VIOLET.cardColors().edge, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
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

/** Eine Zeile für ein Spiel als kleine Spielkarte: Logo, Name, Stand; bin ich dran, trägt sie die Marke „Du bist dran“ in der Farbe des Spiels. */
@Composable
private fun GameRow(game: GameInfo, partnerName: String, highlight: Boolean = false, trailingRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.fromWire(game.kind) ?: return
    val title = t(kind.title)
    val status = statusLine(game, partnerName)
    GameCardFrame(
        kind.tone, radius = 26.dp, padding = PaddingValues(12.dp),
        modifier = Modifier.clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClickLabel = t(R.string.games_open), onClick = onClick)
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GameLogoWithLang(kind, GameLang.fromWire(game.lang), 48.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (highlight) t(kind.blurb) else status, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            if (highlight) ToneChip(t(R.string.games_status_my_turn), kind.tone)
            if (trailingRemove != null) TextButton(onClick = trailingRemove, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.games_remove)) }
            else if (!highlight) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

/** Eine Einladung an mich: annehmen (volle Farbe des Spiels) oder ablehnen (Umriss). */
@Composable
private fun InviteRow(game: GameInfo, partnerName: String, busy: Boolean, onAccept: () -> Unit, onDecline: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.fromWire(game.kind) ?: return
    val lang = GameLang.fromWire(game.lang)
    GameCardFrame(kind.tone, radius = 26.dp, padding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GameLogoWithLang(kind, lang, 48.dp)
            Column(Modifier.weight(1f)) {
                Text(t(kind.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(t(R.string.games_status_invited_me, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        // Worauf man sich einlässt, bevor man annimmt: die Sprache der Wörter, ausgeschrieben
        if (lang != null) { Spacer(Modifier.height(10.dp)); LangStrip(lang, kind.tone) }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToneButton(t(R.string.games_accept), kind.tone, Modifier.weight(1f), enabled = !busy, onClick = onAccept)
            GhostButton(t(R.string.games_decline), Modifier.weight(1f), enabled = !busy, onClick = onDecline)
        }
    }
}

/** Meine Einladung, auf die noch keine Antwort kam: zurückziehen. */
@Composable
private fun WaitingInviteRow(game: GameInfo, partnerName: String, busy: Boolean, onWithdraw: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val kind = GameKind.fromWire(game.kind) ?: return
    GameCardFrame(kind.tone, radius = 26.dp, padding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GameLogoWithLang(kind, GameLang.fromWire(game.lang), 48.dp)
            Column(Modifier.weight(1f)) {
                Text(t(kind.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(t(R.string.games_status_invited_them, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            TextButton(onClick = onWithdraw, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.games_withdraw)) }
        }
    }
}

/** Eine Karte der Auswahl „Neues Spiel“ im Hochformat: Logo groß, Name, Zeile darunter. Tippen lädt den Partner ein. Läuft von der Art schon eins, ist sie ausgegraut. */
@Composable
private fun KindCard(kind: GameKind, open: Boolean, busy: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val enabled = !open && !busy
    GameCardFrame(
        kind.tone, radius = 24.dp, padding = PaddingValues(6.dp), fillHeight = true,
        modifier = modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).clickable(enabled = enabled, role = Role.Button, onClickLabel = t(R.string.games_invite), onClick = onClick)
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp, start = 4.dp, end = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GameLogo(kind, 64.dp, dimmed = !enabled)
            Text(
                t(kind.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant, modifier = Modifier.heightIn(min = 40.dp)
            )
            Text(if (open) t(R.string.games_already_open) else t(kind.blurb), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Das Spiel mit Kopfzeile, Stand, Brett und den Knöpfen darunter (beenden, Revanche). Holt den Stand bei jeder Änderung von [refresh] neu. */
@Composable
internal fun GameScreen(
    api: de.nicgeon.couplesapp.core.network.ApiClient, token: String, id: String, partnerName: String, refresh: Int,
    onBack: () -> Unit, onRematch: (String, String?) -> Unit, onGone: () -> Unit, knownInfo: GameInfo?, hapticsOn: Boolean = false, onFocus: (Boolean) -> Unit = {},
    totals: GameTotals? = null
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
            haptics = haptics,
            series = totals?.kinds?.firstOrNull { it.kind == d.game.kind }?.let { it.won to it.lost }
        )
    }
    val kind = current?.let { GameKind.fromWire(it.game.kind) }

    // Fokus-Modus (Zeichnen): das Blatt nimmt den ganzen Bildschirm, die Navigationsleiste der Startseite verschwindet mit
    val focus = current != null && kind != null && gameFocus(kind, current.game, current.state)
    val navHidden = current != null && kind != null && hidesNavigation(kind, current.game, current.state)
    DisposableEffect(navHidden) {
        onFocus(navHidden)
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
            kind?.let { GameLogo(it, 36.dp); Spacer(Modifier.width(10.dp)) }
            Text(kind?.let { t(it.title) } ?: "", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
            // Bei Spielen mit Wörtern steht die Sprache der Partie im Kopf
            val lang = GameLang.fromWire(current?.game?.lang ?: knownInfo?.lang)
            if (kind != null && lang != null) LangChip(lang, kind.tone)
        }
        if (current != null && ctx != null && kind != null) {
            StatusChip(current.game, partnerName, tone = kind.tone)
            if (error.isNotEmpty()) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
                    Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Jedes Spiel bringt seine Karte (Rahmen in der Farbe des Spiels) selbst mit
                GameBody(kind, ctx)
                if (current.game.isFinished) {
                    ToneButton(t(R.string.games_rematch), kind.tone, Modifier.fillMaxWidth()) { onRematch(kind.wire, current.game.lang) }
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

/** Alles, was ein Brett braucht: den Stand, wer ich bin, ob ich ziehen darf, und wie ich einen Zug abschicke. [photo] zeigt ein Foto des Paars (Memory). */
class GameCtx(
    val game: GameInfo, val state: JsonObject, val partnerName: String, val busy: Boolean, val send: (JsonObject) -> Unit,
    val photo: (@Composable (String, Modifier) -> Unit)? = null, val haptics: GameHaptics = GameHaptics.None,
    /** Wie oft ich und die andere Person dieses Spiel bisher gewonnen haben (aus dem Verlauf), für die Münzen bei Tic-Tac-Toe und Vier gewinnt; null, solange unbekannt. */
    val series: Pair<Int, Int>? = null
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
