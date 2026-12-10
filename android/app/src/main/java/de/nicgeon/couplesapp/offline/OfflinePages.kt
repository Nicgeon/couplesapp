package de.nicgeon.couplesapp.offline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.NotificationsPaused
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.softTones
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.PointsPage

// Die Seiten von „Zusammen offline“ (Roadmap Punkt 29), alle rein (Render-Test `OfflineRenderTest`): fragen (Blatt und Seite), gefragt, die Frage
// an mich (Karte oben auf der Startseite), die laufende Zeit und „Danach“. Ton ist Honig wie das Licht der Kerze; Schrift steht auf Honig dunkel
// (Weiß hätte zu wenig Kontrast), auf der weichen Fläche in der Tinte des Tons.

/** Schrift auf der kräftigen Honig-Fläche (mindestens 4,5 : 1 in hell und dunkel). */
private val OnHoney = Color(0xFF2B1A04)

/** Überschrift einer Gruppe in Großbuchstaben. */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() }
    )
}

/** Das Teelicht auf weicher Honig-Fläche (Kopf von Blatt und Karten). */
@Composable
private fun CandleTile(lit: Boolean, box: Int = 52) {
    Box(Modifier.size(box.dp).clip(RoundedCornerShape((box * 0.3f).dp)).background(softTones().honeySoft), contentAlignment = Alignment.Center) {
        TeaLight(lit = lit, dark = CouplesTheme.extras.isDark, size = (box * 0.7f).dp)
    }
}

/** Hauptschaltfläche in Honig (volle Breite, mindestens 52 dp). */
@Composable
private fun HoneyButton(label: String, icon: ImageVector?, busy: Boolean = false, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled && !busy, shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = softTones().honey, contentColor = OnHoney),
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        if (busy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = OnHoney)
        else if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        if (busy || icon != null) Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun QuietButton(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, shape = CircleShape, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 52.dp)
    ) { Text(label, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary) }
}

/** Eine Dauer zum Wählen: große Zahl, darunter „Minuten“. */
@Composable
private fun MinuteTile(minutes: Int, selected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val s = softTones()
    val scheme = MaterialTheme.colorScheme
    val desc = t(R.string.offline_minutes_long, minutes)
    Column(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp))
            .background(if (selected) s.honey else scheme.surface)
            .border(1.dp, if (selected) s.honey else scheme.outlineVariant, RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .clearAndSetSemantics { contentDescription = desc; this.selected = selected }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("$minutes", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = if (selected) OnHoney else scheme.onSurface)
        Text(t(R.string.offline_minutes_label), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (selected) OnHoney else scheme.onSurfaceVariant)
    }
}

/** Eine Zeile im Kasten „was passiert“. */
@Composable
private fun InfoLine(icon: ImageVector?, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        else Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { Icon(OfflineIcons.Candle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/**
 * Fragen (Blatt an der Kerze und Seite ohne offene Zeit): Dauer wählen, was passiert, „Ben fragen“. [declined]: die letzte Frage bekam vor Kurzem
 * „Nicht jetzt“; das steht ruhig darüber, ohne Vorwurf.
 */
@Composable
fun OfflineStartContent(
    partnerName: String, minutes: List<Int>, selected: Int, busy: Boolean, error: String, declined: Boolean,
    onSelect: (Int) -> Unit, onAsk: () -> Unit, modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CandleTile(lit = false)
            Column(Modifier.weight(1f)) {
                Text(t(R.string.offline_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
                Text(t(R.string.offline_sub), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        if (declined) {
            Text(
                t(R.string.offline_declined, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.surfaceContainerLow).padding(14.dp)
            )
        }
        SectionLabel(t(R.string.offline_how_long))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            minutes.forEach { m -> MinuteTile(m, m == selected, Modifier.weight(1f)) { onSelect(m) } }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (CouplesTheme.extras.isDark) scheme.surfaceContainerHigh else Color(0xFFF1ECFA)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InfoLine(Icons.Outlined.NotificationsPaused, t(R.string.offline_info_quiet))
            InfoLine(null, t(R.string.offline_info_candle))
            InfoLine(Icons.Outlined.Schedule, t(R.string.offline_info_early))
        }
        ErrorLine(error)
        HoneyButton(t(R.string.offline_ask, partnerName), Icons.AutoMirrored.Outlined.Send, busy = busy, enabled = selected in minutes, modifier = Modifier.fillMaxWidth(), onClick = onAsk)
        Text(t(R.string.offline_ask_note, partnerName), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** Ich habe gefragt: die Kerze wartet, die Frage lässt sich zurücknehmen. */
@Composable
fun OfflineAskedContent(partnerName: String, minutes: Int, busy: Boolean, error: String, onWithdraw: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(softTones().honeySoft).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TeaLight(lit = false, dark = CouplesTheme.extras.isDark, size = 56.dp)
        Text(t(R.string.offline_asked_title, partnerName), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(t(R.string.offline_asked_sub, minutes, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        ErrorLine(error)
        QuietButton(t(R.string.offline_withdraw), enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = onWithdraw)
    }
}

/** Die Frage an mich: oben auf der Startseite (und auf der Seite), „Bin dabei“ oder „Nicht jetzt“. */
@Composable
fun OfflineInviteCard(partnerName: String, minutes: Int, busy: Boolean, error: String, onAccept: () -> Unit, onDecline: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CandleTile(lit = false, box = 48)
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(t(R.string.offline_invite_title, partnerName), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                    Text(t(R.string.offline_invite_sub, minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ErrorLine(error)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HoneyButton(t(R.string.offline_accept), Icons.Outlined.Favorite, busy = busy, modifier = Modifier.weight(1f), onClick = onAccept)
                QuietButton(t(R.string.offline_decline), enabled = !busy, modifier = Modifier.weight(1f), onClick = onDecline)
            }
        }
    }
}

/** Die laufende Zeit: die Kerze brennt still, die Minuten, ein paar Ideen und „Früher beenden“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineRunningContent(minutesLeft: Int, busy: Boolean, error: String, onEnd: () -> Unit, modifier: Modifier = Modifier) {
    val s = softTones()
    val scheme = MaterialTheme.colorScheme
    val left = tPlural(R.plurals.offline_left, minutesLeft)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(12.dp))
        TeaLight(lit = true, dark = CouplesTheme.extras.isDark, size = 132.dp, modifier = Modifier.clearAndSetSemantics { contentDescription = t(R.string.offline_candle_lit) })
        Text(t(R.string.offline_running_title), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.semantics { heading() })
        Text(
            left, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 40.sp), color = s.honeyInk,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        Text(t(R.string.offline_running_text), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
        Spacer(Modifier.height(4.dp))
        SectionLabel(t(R.string.offline_ideas), Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OfflineLogic.IDEAS.forEach { idea ->
                Text(
                    t(idea), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.clip(CircleShape).border(1.dp, scheme.outlineVariant, CircleShape).background(scheme.surface).padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        ErrorLine(error)
        QuietButton(t(R.string.offline_end_early), enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), onClick = onEnd)
    }
}

/** „Danach“, bei beiden: wie lange es war, ob es zählt, und „Fertig“. Nie ein Vorwurf, auch nicht nach einem frühen Ende. */
@Composable
fun OfflineDoneCard(done: OfflineDone, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val s = softTones()
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(s.honeySoft).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(s.honey.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            TeaLight(lit = true, dark = CouplesTheme.extras.isDark, size = 46.dp)
        }
        Text(OfflineLogic.doneTitle(done), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(t(OfflineLogic.doneSub(done)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        HoneyButton(t(R.string.offline_done), null, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), onClick = onDone)
    }
}

/**
 * Die Seite: je nach Stand die laufende Zeit, die Frage an mich, meine wartende Frage oder das Fragen; „Danach“ steht oben, bis man „Fertig“ tippt.
 */
@Composable
fun OfflinePage(
    stage: OfflineStage, overview: OfflineOverview, partnerName: String, minutesLeft: Int, done: OfflineDone?, selected: Int, busy: Boolean, error: String,
    onBack: () -> Unit, onSelect: (Int) -> Unit, onAsk: () -> Unit, onWithdraw: () -> Unit, onAccept: () -> Unit, onDecline: () -> Unit, onEnd: () -> Unit, onDoneSeen: () -> Unit
) {
    PointsPage(title = t(R.string.offline_title), onBack = onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (done != null && stage != OfflineStage.RUNNING) OfflineDoneCard(done, onDoneSeen)
            when (stage) {
                OfflineStage.RUNNING -> OfflineRunningContent(minutesLeft, busy, error, onEnd)
                OfflineStage.INVITED -> OfflineInviteCard(partnerName, overview.invite?.minutes ?: 0, busy, error, onAccept, onDecline)
                OfflineStage.ASKED -> OfflineAskedContent(partnerName, overview.invite?.minutes ?: 0, busy, error, onWithdraw)
                OfflineStage.IDLE -> OfflineStartContent(partnerName, overview.minutes, selected, busy, error, overview.declined, onSelect, onAsk)
            }
        }
    }
}
