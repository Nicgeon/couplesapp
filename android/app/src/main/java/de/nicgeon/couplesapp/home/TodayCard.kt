package de.nicgeon.couplesapp.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Symbol und Farbe je Art: dieselben Töne wie die Möbel (Violett Spiele, Honig Frage, Rosé Haustier und Gutscheine, Salbei Pflanze, Dämmerblau Termine). */
internal class TodayLook(val icon: ImageVector, val bg: Color, val fg: Color)

@Composable
private fun todayLook(entry: TodayEntry): TodayLook {
    val e = CouplesTheme.extras
    val onStrong = if (e.isDark) Color(0xFF241A4D) else Color.White
    // Eine Frage von damals in Türkis mit Pfeilkreis wie das Zeichen auf der Seite
    if (entry.repeat) return de.nicgeon.couplesapp.core.theme.softTones().let { TodayLook(Icons.Outlined.Repeat, it.teal, if (e.isDark) Color(0xFF12302F) else Color.White) }
    return when (entry.kind) {
        TodayKind.OFFLINE -> TodayLook(de.nicgeon.couplesapp.offline.OfflineIcons.Candle, e.honey, Color(0xFF251B3A))
        TodayKind.QUARREL -> TodayLook(Icons.Outlined.Handshake, e.sage, onStrong)
        TodayKind.GOOD_NEWS -> TodayLook(Icons.Outlined.WbSunny, e.honey, Color(0xFF251B3A))
        TodayKind.GAME -> TodayLook(Icons.Outlined.SportsEsports, e.violet, e.onViolet)
        TodayKind.DAILY -> TodayLook(Icons.Outlined.QuestionAnswer, e.honey, Color(0xFF251B3A))
        TodayKind.PET -> TodayLook(Icons.Outlined.Pets, e.rose, onStrong)
        TodayKind.STREAK -> TodayLook(Icons.Outlined.Eco, e.sage, onStrong)
        TodayKind.REVIEW -> TodayLook(Icons.Outlined.MailOutline, e.rose, onStrong)
        TodayKind.WEEK_TALK -> TodayLook(Icons.Outlined.Verified, e.rose, onStrong)
        TodayKind.THANKS -> TodayLook(Icons.AutoMirrored.Outlined.StickyNote2, e.rose, onStrong)
        TodayKind.ADVENTURE -> TodayLook(Icons.Outlined.Backpack, e.honey, Color(0xFF251B3A))
        TodayKind.YEAR_TALK -> TodayLook(Icons.Outlined.Forum, e.honey, Color(0xFF251B3A))
        TodayKind.VOUCHER -> TodayLook(Icons.Outlined.ConfirmationNumber, e.rose, onStrong)
        TodayKind.COUNTDOWN -> TodayLook(Icons.Outlined.HourglassTop, e.dusk, onStrong)
    }
}

@Composable
internal fun TodayTile(look: TodayLook, size: androidx.compose.ui.unit.Dp, radius: androidx.compose.ui.unit.Dp, iconSize: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(look.bg), contentAlignment = Alignment.Center) {
        Icon(look.icon, contentDescription = null, tint = look.fg, modifier = Modifier.size(iconSize))
    }
}

/**
 * Die „Heute“-Karte unter der Begrüßung: das Wichtigste, was gerade offen ist (Symbol, Titel, eine Zeile); rechts „+n“ für den Rest, das [onMore]
 * öffnet. Ist nichts offen, steht eine ruhige Zeile. Beide Tippflächen sind mindestens 48 dp hoch.
 */
@Composable
internal fun TodayCard(entries: List<TodayEntry>, onOpen: (TodayEntry) -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp), color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        val first = entries.firstOrNull()
        if (first == null) {
            val e = CouplesTheme.extras
            val calm = TodayLook(Icons.Outlined.Check, e.sage, if (e.isDark) Color(0xFF16301F) else Color.White)
            Row(
                Modifier.heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TodayTile(calm, 36.dp, 13.dp, 20.dp)
                Column {
                    Text(t(R.string.today_calm_title), fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp)
                    Text(t(R.string.today_calm_sub), fontSize = 12.sp, lineHeight = 15.sp, color = scheme.onSurfaceVariant)
                }
            }
        } else {
            val more = entries.size - 1
            Row(Modifier.height(IntrinsicSize.Min).heightIn(min = 52.dp)) {
                Row(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(role = Role.Button) { onOpen(first) }
                        .semantics(mergeDescendants = true) { contentDescription = "${first.title}, ${first.sub}" }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TodayTile(todayLook(first), 36.dp, 13.dp, 20.dp)
                    Column(Modifier.weight(1f)) {
                        Text(first.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(first.sub, fontSize = 12.sp, lineHeight = 15.sp, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (more > 0) {
                    val cd = tPlural(R.plurals.today_more_cd, more)
                    Column(
                        Modifier.width(66.dp).fillMaxHeight().background(scheme.primaryContainer)
                            .clickable(role = Role.Button, onClick = onMore)
                            .semantics { contentDescription = cd },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Text("+$more", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = scheme.onPrimaryContainer)
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

/** Das Blatt „Heute offen“: alles, was offen ist, mit je einer Taste, die dorthin führt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodaySheet(entries: List<TodayEntry>, onOpen: (TodayEntry) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        TodaySheetContent(entries, onOpen)
    }
}

@Composable
internal fun TodaySheetContent(entries: List<TodayEntry>, onOpen: (TodayEntry) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text(t(R.string.today_sheet_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
        Text(
            tPlural(R.plurals.today_sheet_count, entries.size), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
        )
        entries.forEachIndexed { i, entry ->
            if (i > 0) HorizontalDivider(color = scheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TodayTile(todayLook(entry), 44.dp, 16.dp, 24.dp)
                Column(Modifier.weight(1f)) {
                    Text(entry.title, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, lineHeight = 19.sp)
                    Text(entry.sub, fontSize = 13.sp, lineHeight = 16.sp, color = scheme.onSurfaceVariant)
                }
                Box(
                    Modifier.heightIn(min = 48.dp).clip(CircleShape).background(scheme.primaryContainer)
                        .clickable(role = Role.Button) { onOpen(entry) }
                        .semantics { contentDescription = "${actionLabel(entry.kind)}: ${entry.title}" }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(actionLabel(entry.kind), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = scheme.onPrimaryContainer, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun actionLabel(kind: TodayKind): String = when (kind) {
    TodayKind.GAME -> t(R.string.today_action_play)
    TodayKind.DAILY -> t(R.string.today_action_answer)
    else -> t(R.string.today_action_open)
}
