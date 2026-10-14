package de.nicgeon.couplesapp.countdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Hinweis am Tag selbst („Heute ist es so weit!“), ruhig und schließbar: Tippen öffnet die Countdown-Seite, das Kreuz blendet ihn für heute aus.
 * Beim Jahrestag steht darin, wie lange das Paar zusammen ist.
 */
@Composable
fun CountdownTodayBanner(today: CountdownCalendar.Next, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val rose = CouplesTheme.extras.rose
    val shape = RoundedCornerShape(22.dp)
    val title = if (today.anniversary) t(R.string.countdown_banner_anniversary) else t(R.string.countdown_banner_title)
    val sub = if (today.anniversary && today.years >= 1) tPlural(R.plurals.notify_anniversary_body, today.years) else today.name
    Surface(
        shape = shape, color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant), shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth().clip(shape).clickable(role = Role.Button, onClick = onOpen).semantics(mergeDescendants = true) { contentDescription = "$title $sub" }
    ) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(rose.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Celebration, contentDescription = null, tint = rose, modifier = Modifier.size(25.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Close, contentDescription = t(R.string.countdown_banner_close), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Hält die Live-Verbindung der Countdowns offen: Ändert der Partner etwas (einen Termin oder das Datum des Jahrestags), kommt [onChange].
 * Bei Verbindungsproblemen wird mit steigender Pause neu verbunden.
 */
@Composable
fun CountdownLiveEffect(api: ApiClient, token: String, onChange: () -> Unit) {
    val latest by rememberUpdatedState(onChange)
    LaunchedEffect(token) {
        var backoff = 1000L
        while (isActive) {
            try { api.connectCountdownsSocket(token) { latest() }; backoff = 1000L } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (e.message?.contains("401") == true) api.refreshToken(token)
            }
            delay(backoff); backoff = (backoff * 2).coerceAtMost(8000L)
        }
    }
}

/**
 * Die Countdowns für Wandkalender und Dekoration der Startseite: sofort aus dem Speicher, dann frisch vom Server, und live, wenn der Partner etwas ändert.
 * null, solange es noch nichts gibt.
 */
@Composable
fun rememberHomeCountdowns(viewModel: AppViewModel, token: String, partnerId: String): List<CountdownItem>? {
    var tick by remember { mutableIntStateOf(0) }
    CountdownLiveEffect(viewModel.apiClient, token) { tick++ }
    LaunchedEffect(token, partnerId, tick) {
        viewModel.apiClient.countdowns(token).onSuccess { viewModel.countdownCache = CountdownCache(partnerId, it.countdowns) }
    }
    return viewModel.countdownCache?.takeIf { it.partnerId == partnerId }?.items
}

/**
 * Die Dekoration zum Jahrestag für alle Seiten unter der Startseite, die das Haustier zeigen (die Detail-Seite trägt am Jahrestag auch den Hut).
 * HomeScreen stellt sie bereit; ohne Anbieter gibt es keine Dekoration.
 */
val LocalAnniversaryDeco = compositionLocalOf { AnniversaryDeco() }

/** Rechnet die Dekoration aus dem zuletzt geladenen Stand der Countdowns, der Uhr des Geräts und dem Schalter unter Konto > Darstellung. */
@Composable
fun rememberAnniversaryDeco(viewModel: AppViewModel): AnniversaryDeco {
    val today = rememberToday()
    val items = viewModel.countdownCache?.items
    val on = viewModel.ui.anniversaryDeco
    return remember(items, today, on) { if (on) items?.toViews(today)?.anniversaryDeco() ?: AnniversaryDeco() else AnniversaryDeco() }
}
