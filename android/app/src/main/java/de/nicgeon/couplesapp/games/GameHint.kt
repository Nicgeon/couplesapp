package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.notify.AppForeground
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushEventType
import kotlinx.coroutines.delay

/** Ein Hinweis in der offenen App: welches Spiel (für das Logo) und der Satz („Ben lädt dich zu „Vier gewinnt“ ein“). */
data class GameHint(val kind: GameKind, val text: String)

/** Diese Aktionen will man auch in der offenen App bemerken; „beendet“ und „abgelehnt“ stehen nur in der Übersicht. */
private val HINT_ACTIONS = setOf("invite", "turn")

/** So lange bleibt der Hinweis stehen (die Einladung selbst wartet in der Übersicht weiter). */
private const val HINT_MS = 12_000L

/**
 * Macht aus einer Live-Meldung den Hinweis für die offene App, oder null, wenn sie keinen braucht (andere Art, andere Aktion, unbekanntes Spiel).
 * Der Satz ist derselbe wie in der Mitteilung; ohne Namen in der Nutzlast nimmt er [partnerName] aus dem Zwischenspeicher (rein, daher testbar).
 */
fun gameHintFor(event: PushEvent, partnerName: String?): GameHint? {
    if (event.type != PushEventType.GAME || event.action !in HINT_ACTIONS) return null
    val kind = event.kind?.let { GameKind.fromWire(it) } ?: return null
    return GameHint(kind, event.withLocalName(partnerName).body())
}

/**
 * Bei offener App zeigt Android keine Mitteilung: Damit eine Einladung oder „du bist dran“ nicht untergeht, erscheint oben ein ruhiger Hinweis
 * (kurz spürbar, mit dem Schalter für Vibration in Spielen; nur mit eingeschalteten Spiele-Meldungen). Auf der Spiele-Seite selbst entfällt er,
 * dort aktualisiert sich die Übersicht von allein.
 */
@Composable
fun GameHintHost(partnerName: String?, onGamesTab: Boolean, hapticsOn: Boolean, onOpen: () -> Unit) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf<GameHint?>(null) }
    var counter by remember { mutableIntStateOf(0) }
    val gamesOpen by rememberUpdatedState(onGamesTab)
    val name by rememberUpdatedState(partnerName)
    val haptics = rememberGameHaptics(hapticsOn)

    LaunchedEffect(Unit) {
        PushBus.events.collect { event ->
            if (gamesOpen || !AppForeground.visible) return@collect
            val hint = gameHintFor(event, name) ?: return@collect
            if (!NotifStore(context.applicationContext).loadPrefs().games) return@collect
            shown = hint
            counter++
        }
    }
    // Wer die Spiele öffnet, sieht die Einladung dort
    LaunchedEffect(onGamesTab) { if (onGamesTab) shown = null }
    // Jeder neue Hinweis startet Takt und Zeit neu
    LaunchedEffect(counter) {
        if (counter == 0) return@LaunchedEffect
        haptics.play(GameBeat.YOUR_TURN)
        delay(HINT_MS)
        shown = null
    }
    shown?.let { GameHintBanner(it, onOpen = { shown = null; onOpen() }, onClose = { shown = null }) }
}

/** Die Karte oben: Logo, Satz, „Öffnen“ und Schließen; beide Knöpfe mindestens 48 dp hoch, der Satz wird vorgelesen. */
@Composable
fun GameHintBanner(hint: GameHint, onOpen: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val extras = CouplesTheme.extras
    val sage = extras.sage
    val soft = lerp(scheme.surface, sage, if (extras.isDark) 0.22f else 0.18f)
    Box(modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.TopCenter) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = scheme.surface, shadowElevation = 12.dp,
            border = BorderStroke(1.5.dp, lerp(scheme.outlineVariant, sage, 0.55f)), modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GameLogo(hint.kind, 44.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        hint.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 3,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    Surface(shape = CircleShape, color = soft, border = BorderStroke(1.dp, sage), modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onOpen)) {
                        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                            Text(t(R.string.games_hint_open), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                        }
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = t(R.string.games_hint_close), tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
}
