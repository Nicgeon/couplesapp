package de.nicgeon.couplesapp.daily

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.DailyQuestion
import de.nicgeon.couplesapp.core.theme.CaveatFamily
import de.nicgeon.couplesapp.core.theme.softTones

/** Zeichen „Von damals“ oder „Wiederholt“: Türkis mit Pfeilkreis, auch im Verlauf und in der Zeitleiste. */
@Composable
internal fun RepeatChip(text: String, onSurface: Boolean = false) {
    val tones = softTones()
    Row(
        Modifier.clip(CircleShape).background(if (onSurface) MaterialTheme.colorScheme.surface else tones.tealSoft).padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(Icons.Outlined.Repeat, contentDescription = null, tint = tones.tealInk, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = tones.tealInk)
    }
}

/** Ruhige Karte mit Symbol in einem weichen Ton (Hinweis vor dem Antworten, Einladung zum Reden). */
@Composable
internal fun SoftCard(icon: ImageVector, ink: Color, soft: Color, title: String, text: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(soft).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Vor der heutigen Antwort: die Antworten von damals kommen erst danach. */
@Composable
internal fun RepeatBeforeNotice(originDay: String) {
    val tones = softTones()
    SoftCard(Icons.Outlined.Repeat, tones.tealInk, tones.tealSoft, t(R.string.daily_repeat_before_title), t(R.string.daily_repeat_before_text, monthYear(originDay)))
}

/**
 * Nach der heutigen Antwort: je Person „Damals“ (auf Papier, in Handschrift) und „Heute“ nebeneinander.
 * Die heutige Antwort der anderen Person bleibt verdeckt, bis sie auch geantwortet hat; haben beide geantwortet, lädt eine Karte zum Reden ein.
 */
@Composable
internal fun RepeatPairs(q: DailyQuestion, partnerName: String, onEdit: (() -> Unit)?) {
    val repeat = q.repeat ?: return
    val tones = softTones()
    val then = t(R.string.daily_repeat_then, monthYear(repeat.day))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(t(R.string.daily_repeat_pair_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
        PairRow(t(R.string.daily_repeat_you), then, repeat.myAnswer, q.myAnswer, locked = false)
        if (onEdit != null) {
            TextButton(onClick = onEdit, modifier = Modifier.align(Alignment.End).height(48.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(t(R.string.daily_repeat_edit), modifier = Modifier.padding(start = 6.dp))
            }
        }
        PairRow(partnerName, then, repeat.partnerAnswer, q.partnerAnswer, locked = q.partnerAnswer == null)
        if (repeatStage(q.myAnswer, q.partnerAnswer) == RepeatStage.BOTH) {
            SoftCard(Icons.Outlined.Forum, tones.honeyInk, tones.honeySoft, t(R.string.daily_repeat_talk_title), t(R.string.daily_repeat_talk_text))
        }
    }
}

@Composable
private fun PairRow(who: String, thenLabel: String, then: String?, now: String?, locked: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(who.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PairCell(thenLabel, then, paper = true, locked = false, modifier = Modifier.weight(1f).fillMaxHeight())
            PairCell(t(R.string.daily_repeat_now), now, paper = false, locked = locked, modifier = Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun PairCell(head: String, body: String?, paper: Boolean, locked: Boolean, modifier: Modifier) {
    val tones = softTones()
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (paper) tones.paper else scheme.surface,
        border = BorderStroke(1.5.dp, when { paper -> tones.paperLine; locked -> scheme.outlineVariant; else -> scheme.primary }),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(head.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp, color = scheme.onSurfaceVariant)
            when {
                locked -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(t(R.string.daily_repeat_pending), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant)
                }
                body == null -> Text(t(R.string.daily_repeat_none), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                paper -> Text(body, style = TextStyle(fontFamily = CaveatFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 22.sp, color = scheme.onSurface))
                else -> Text(body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            }
        }
    }
}

/** „März 2026“ in der Sprache der App. */
internal fun monthYear(iso: String): String = runCatching {
    val d = java.time.LocalDate.parse(iso)
    d.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, de.nicgeon.couplesapp.core.i18n.AppLocale.locale()) + " " + d.year
}.getOrDefault("")
