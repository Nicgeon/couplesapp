package de.nicgeon.couplesapp.memories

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.MomentItem
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.games.GameLogo
import de.nicgeon.couplesapp.games.resultText
import de.nicgeon.couplesapp.games.tone
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Die Überschrift eines Moments in der Zeitleiste (Meilensteine, Haustier); Fragen tragen ihren eigenen Text. */
fun momentTitle(m: MomentItem): String = when (m.kind) {
    "milestone" -> when (m.code) {
        "streak" -> t(R.string.moment_streak, m.n)
        "anniversary" -> tPlural(R.plurals.moment_anniversary, m.n)
        else -> t(R.string.moment_joined)
    }
    "pet" -> (m.petName ?: t(R.string.moment_pet_default)).let { name ->
        when (m.code) {
            "away" -> t(R.string.moment_pet_away, name)
            "adopted" -> t(R.string.moment_pet_adopted, name)
            "grew" -> t(
                when (m.n) {
                    1 -> R.string.moment_pet_grew_young
                    3 -> R.string.moment_pet_grew_old
                    else -> R.string.moment_pet_grew_adult
                },
                name
            )
            else -> t(R.string.moment_pet_returned, name)
        }
    }
    "talk" -> tPlural(R.plurals.moment_year_talk, m.n)
    "offline" -> tPlural(R.plurals.moment_offline, m.n)
    else -> m.text.orEmpty()
}

/** Ein kurzer Satz unter dem Meilenstein; null, wo es nichts dazu zu sagen gibt. */
fun momentNote(m: MomentItem): String? = when {
    m.kind == "milestone" && m.code == "streak" -> t(R.string.moment_streak_note)
    m.kind == "milestone" && m.code == "anniversary" -> t(R.string.moment_anniversary_note)
    m.kind == "milestone" && m.code == "joined" -> t(R.string.moment_joined_note)
    m.kind == "dream" -> t(R.string.moment_dream_note)
    m.kind == "adventure" -> t(R.string.moment_adventure_note)
    m.kind == "talk" -> t(R.string.moment_talk_note)
    m.kind == "offline" -> t(R.string.moment_offline_note)
    else -> null
}

private fun dayLabel(iso: String): String = runCatching {
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(AppLocale.locale()).format(LocalDate.parse(iso))
}.getOrDefault(iso)

/**
 * Eine Karte der Zeitleiste. Frage des Tages: die Frage mit den Antworten (aufgeklappt ganz, sonst drei Zeilen); Meilensteine und Haustier-Ereignisse
 * als schmale Karte mit Symbol. [expanded] und [onToggle] gelten nur für Fragen.
 */
@Composable
fun MomentCard(m: MomentItem, partnerName: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val extras = CouplesTheme.extras
    if (m.kind == "daily") {
        val lines = if (expanded) Int.MAX_VALUE else 3
        Surface(
            shape = RoundedCornerShape(22.dp), color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClickLabel = t(R.string.moment_toggle), onClick = onToggle)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = extras.honey, modifier = Modifier.size(18.dp))
                    Text(
                        listOfNotNull(dayLabel(m.day), when (m.askedBy) { "me" -> t(R.string.daily_own_label_me); "partner" -> t(R.string.daily_own_label_partner, partnerName); else -> null }).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f, fill = false)
                    )
                    if (m.repeatOf != null) de.nicgeon.couplesapp.daily.RepeatChip(t(R.string.daily_repeat_chip))
                }
                Text(m.text.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                m.repeatOf?.let { Text(t(R.string.daily_repeat_first, dayLabel(it)), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
                m.myAnswer?.let { Text(t(R.string.daily_history_you, it), style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis) }
                m.partnerAnswer?.let { Text(t(R.string.daily_history_partner, partnerName, it), style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis) }
            }
        }
    } else if (m.kind == "good_news") {
        // Eine gute Nachricht: nur der Text und die Antwort (die Story ist nach 24 Stunden weg), auf warmem Grund mit Sonne
        val tones = de.nicgeon.couplesapp.core.theme.softTones()
        val lines = if (expanded) Int.MAX_VALUE else 3
        Surface(
            shape = RoundedCornerShape(22.dp), color = tones.honeySoft, border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClickLabel = t(R.string.moment_toggle), onClick = onToggle)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = tones.honeyInk, modifier = Modifier.size(18.dp))
                    Text(
                        listOfNotNull(
                            if (m.askedBy == "me") t(R.string.moment_goodnews_from_me) else t(R.string.moment_goodnews_from, partnerName),
                            de.nicgeon.couplesapp.mood.knownMoodLabel(m.code)?.lowercase(AppLocale.locale()), dayLabel(m.day)
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant
                    )
                }
                Text(m.text.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                m.myAnswer?.let { Text(t(R.string.daily_history_you, it), style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis) }
                m.partnerAnswer?.let { Text(t(R.string.daily_history_partner, partnerName, it), style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis) }
            }
        }
    } else if (m.kind == "game") {
        // Eine gespielte Partie: das Logo des Spiels, der Name und wer gewonnen hat
        val game = m.code?.let { GameKind.fromWire(it) }
        val tint = game?.tone?.ink(extras.isDark) ?: scheme.primary
        Row(
            modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tint.copy(alpha = if (extras.isDark) 0.22f else 0.14f)).padding(horizontal = 14.dp, vertical = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (game != null) GameLogo(game, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(game?.let { t(it.title) } ?: t(R.string.games_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(listOf(t(resultText(m.result), partnerName), dayLabel(m.day)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    } else {
        val (icon, tint) = momentIcon(m)
        Row(
            modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tint.copy(alpha = if (extras.isDark) 0.22f else 0.16f)).padding(horizontal = 14.dp, vertical = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(momentTitle(m), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(listOfNotNull(dayLabel(m.day), momentNote(m)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun momentIcon(m: MomentItem): Pair<ImageVector, Color> {
    return when {
        m.kind == "pet" -> Icons.Outlined.Pets to Color(0xFF7A52D6)
        m.kind == "dream" -> Icons.Outlined.PushPin to Color(0xFF1B717C)
        m.kind == "adventure" -> Icons.Outlined.Backpack to Color(0xFFB9741A)
        m.kind == "talk" -> Icons.Outlined.Forum to Color(0xFFB9741A)
        m.kind == "offline" -> de.nicgeon.couplesapp.offline.OfflineIcons.Candle to Color(0xFFB9741A)
        m.code == "streak" -> Icons.Outlined.Spa to Color(0xFF3F8A66)
        m.code == "anniversary" -> Icons.Outlined.AutoAwesome to Color(0xFFB8325F)
        else -> Icons.Outlined.Favorite to Color(0xFFB8325F)
    }
}
