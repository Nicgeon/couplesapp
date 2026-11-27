package de.nicgeon.couplesapp.dreams

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.points.ErrorLine
import de.nicgeon.couplesapp.points.FilledPill
import de.nicgeon.couplesapp.points.IconBadge
import de.nicgeon.couplesapp.points.PointsCard
import de.nicgeon.couplesapp.points.PointsPage
import de.nicgeon.couplesapp.points.PointsSegments
import de.nicgeon.couplesapp.points.SectionTitle
import de.nicgeon.couplesapp.points.possessive
import de.nicgeon.couplesapp.points.soft
import de.nicgeon.couplesapp.points.wishSince
import java.time.LocalDate

internal const val PIN_TAB_DREAMS = 0
internal const val PIN_TAB_GOALS = 1

/** Was die Pinnwand von außen tut; die Seite selbst kennt kein Netz. */
internal class PinboardActions(
    val onBack: () -> Unit, val onTab: (Int) -> Unit, val onNewDream: () -> Unit, val onOpenDream: (Dream) -> Unit, val onYearTalk: () -> Unit,
    val onNewGoal: () -> Unit, val onEditGoal: (Goal) -> Unit, val onGoalDone: (Goal) -> Unit, val onCheer: (Goal, String) -> Unit
)

/** Symbol und Ton einer Art von Traum (wie im Entwurf: Reisen Türkis, Erleben Rosé, Zuhause Honig, Lernen Violett, Familie Salbei). */
@Composable
internal fun categoryLook(c: String): Pair<ImageVector, Color> {
    val e = CouplesTheme.extras
    return when (c) {
        "travel" -> Icons.Outlined.Flight to e.dusk
        "exp" -> Icons.Outlined.AutoAwesome to e.rose
        "home" -> Icons.Outlined.Home to e.honey
        "learn" -> Icons.AutoMirrored.Outlined.MenuBook to e.violet
        "family" -> Icons.Outlined.Groups to e.sage
        else -> Icons.Outlined.StarOutline to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * Die Pinnwand: Reiter „Träume“ (gemeinsam, nach Horizont, darunter die erlebten als Polaroids) und „Ziele“ (meine mit den Anfeuerungen, die der
 * anderen Person zum Anfeuern, das Geschaffte). Oben lädt eine Karte zum Jahresgespräch ein, solange es dran ist. [photo] zeichnet ein Foto der
 * Erinnerungen (im Render-Test ein Platzhalter). [myInitial] und [partnerInitial] stehen am Traum, wer ihn angepinnt hat.
 */
@Composable
internal fun PinboardPage(
    tab: Int, dreams: DreamsOverview, goals: GoalsOverview, partnerName: String, myInitial: String, partnerInitial: String, today: LocalDate,
    busy: Boolean, error: String, actions: PinboardActions, photo: @Composable (String, Modifier) -> Unit
) {
    PointsPage(title = t(R.string.dreams_title), onBack = actions.onBack) {
        val talk = dreams.yearTalk
        if (talk.due && !talk.done) YearTalkInvite(talk, actions.onYearTalk)
        PointsSegments(listOf(t(R.string.dreams_tab_dreams), t(R.string.dreams_tab_goals)), tab, actions.onTab)
        if (tab == PIN_TAB_DREAMS) DreamsTab(dreams, myInitial, partnerInitial, today, busy, actions, photo)
        else GoalsTab(goals, partnerName, busy, actions)
        ErrorLine(error)
    }
}

@Composable
private fun YearTalkInvite(talk: YearTalk, onOpen: () -> Unit) {
    val e = CouplesTheme.extras
    Surface(
        shape = MaterialTheme.shapes.large, color = soft(e.honey), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onOpen)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Outlined.Forum, e.honey, size = 42)
            Column(Modifier.weight(1f)) {
                Text(t(R.string.dreams_talk_invite), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(tPlural(R.plurals.dreams_talk_invite_sub, talk.years), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Intro(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun DreamsTab(
    o: DreamsOverview, myInitial: String, partnerInitial: String, today: LocalDate, busy: Boolean, actions: PinboardActions, photo: @Composable (String, Modifier) -> Unit
) {
    Intro(t(R.string.dreams_intro))
    FilledPill(t(R.string.dreams_add), Icons.Outlined.PushPin, Modifier.fillMaxWidth(), enabled = !busy) { actions.onNewDream() }
    val groups = DreamsLogic.grouped(o.dreams)
    if (groups.isEmpty()) PointsCard(padding = 16) { Text(t(R.string.dreams_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    groups.forEach { (horizon, list) ->
        Row(verticalAlignment = Alignment.Bottom) {
            Box(Modifier.weight(1f)) { SectionTitle(t(DreamsLogic.horizonLabel(horizon))) }
            Text(list.size.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 4.dp))
        }
        PointsCard(padding = 14) {
            list.forEachIndexed { i, d -> DreamRow(d, if (d.mine) myInitial else partnerInitial, !d.mine, today, first = i == 0) { actions.onOpenDream(d) } }
        }
    }
    val lived = DreamsLogic.lived(o.dreams)
    if (lived.isNotEmpty()) {
        SectionTitle(t(R.string.dreams_lived_title))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            lived.forEachIndexed { i, d -> Polaroid(d, if (i % 2 == 0) -1.5f else 1.5f, today, photo) { actions.onOpenDream(d) } }
        }
    }
}

@Composable
internal fun Initial(letter: String, partner: Boolean) {
    val e = CouplesTheme.extras
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(if (partner) e.honey else MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) { Text(letter, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
}

@Composable
private fun DreamRow(d: Dream, initial: String, partner: Boolean, today: LocalDate, first: Boolean, onClick: () -> Unit) {
    val (icon, tone) = categoryLook(d.category)
    val state = DreamsLogic.stateLine(d, today)
    if (!first) Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClickLabel = t(R.string.dreams_open_cd)) { onClick() }
            .semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon, tone, size = 40)
        Column(Modifier.weight(1f)) {
            Text(d.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            StateChip(d.status, state)
        }
        Initial(initial, partner)
    }
}

@Composable
internal fun StateChip(status: String, text: String) {
    val e = CouplesTheme.extras
    val (bg, fg, icon) = when (status) {
        "plan" -> Triple(soft(e.honey), MaterialTheme.colorScheme.onSurface, Icons.Outlined.Event)
        "lived" -> Triple(soft(e.sage), MaterialTheme.colorScheme.onSurface, Icons.Outlined.Check)
        else -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, null)
    }
    Row(Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)) }
        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = fg)
    }
}

private val caveat = FontFamily(Font(R.font.caveat_bold))

@Composable
private fun Polaroid(d: Dream, tilt: Float, today: LocalDate, photo: @Composable (String, Modifier) -> Unit, onClick: () -> Unit) {
    val (icon, tone) = categoryLook(d.category)
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.width(118.dp).rotate(if (de.nicgeon.couplesapp.core.theme.LocalCouplesUi.current.reduceMotion) 0f else tilt)
            .semantics(mergeDescendants = true) { contentDescription = d.title + ", " + DreamsLogic.stateLine(d, today) }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(Modifier.padding(6.dp)) {
            val id = d.photoId
            if (id != null) photo(id, Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(8.dp)))
            else Box(Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(8.dp)).background(soft(tone)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(30.dp))
            }
            Text(d.title, fontFamily = caveat, fontSize = 19.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp, start = 2.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Ziele

@Composable
private fun GoalsTab(o: GoalsOverview, partnerName: String, busy: Boolean, actions: PinboardActions) {
    Intro(t(R.string.goals_intro))
    SectionTitle(t(R.string.goals_mine))
    PointsCard(padding = 14) {
        if (o.mine.isEmpty()) Text(t(R.string.goals_mine_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
        o.mine.forEachIndexed { i, g -> MyGoal(g, partnerName, first = i == 0, busy = busy, actions = actions) }
        val full = o.mine.size >= o.max
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = !full && !busy, role = Role.Button) { actions.onNewGoal() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val c = if (full) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
            Icon(Icons.Outlined.Add, contentDescription = null, tint = c)
            Text(if (full) t(R.string.goals_full, o.max) else t(R.string.goals_add), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c)
        }
    }
    SectionTitle(t(R.string.goals_partner, possessive(partnerName)))
    PointsCard(padding = 14) {
        if (o.partner.isEmpty()) Text(t(R.string.goals_partner_empty, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
        o.partner.forEachIndexed { i, g -> PartnerGoal(g, first = i == 0, busy = busy) { kind -> actions.onCheer(g, kind) } }
    }
    if (o.done.isNotEmpty()) {
        SectionTitle(t(R.string.goals_done_title))
        PointsCard(padding = 14) {
            o.done.forEachIndexed { i, g ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).then(if (g.mine) Modifier.clickable(role = Role.Button) { actions.onEditGoal(g) } else Modifier)
                        .semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconBadge(Icons.Outlined.EmojiEvents, CouplesTheme.extras.honey, size = 40)
                    Column(Modifier.weight(1f)) {
                        Text(g.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            (if (g.mine) t(R.string.goals_done_by_me) else partnerName) + " · " + DreamsLogic.doneWhen(g.doneAt),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyGoal(g: Goal, partnerName: String, first: Boolean, busy: Boolean, actions: PinboardActions) {
    val e = CouplesTheme.extras
    if (!first) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Outlined.Flag, MaterialTheme.colorScheme.primary, size = 40)
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                if (g.step.isNotEmpty()) Text(t(R.string.goals_step_line, g.step), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Text(wishSince(g.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { actions.onEditGoal(g) }, enabled = !busy) {
                Icon(Icons.Outlined.Edit, contentDescription = t(R.string.goals_edit_cd, g.title), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        g.cheers.filter { !it.fromMe }.take(2).forEach { c ->
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(soft(e.rose)).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(cheerIcon(c.kind), contentDescription = null, tint = e.rose, modifier = Modifier.size(18.dp))
                Text(t(R.string.goals_cheer_from, partnerName, t(DreamsLogic.cheerLabel(c.kind))), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(DreamsLogic.cheerWhen(c.at), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        de.nicgeon.couplesapp.points.TonalIconPill(t(R.string.goals_done_btn), Icons.Outlined.Check, Modifier.fillMaxWidth(), enabled = !busy) { actions.onGoalDone(g) }
    }
}

@Composable
internal fun cheerIcon(kind: String): ImageVector = when (kind) {
    "proud" -> Icons.Outlined.StarOutline
    "help" -> Icons.Outlined.Handshake
    else -> Icons.Outlined.ThumbUp
}

@Composable
private fun PartnerGoal(g: Goal, first: Boolean, busy: Boolean, onCheer: (String) -> Unit) {
    val e = CouplesTheme.extras
    if (!first) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
            IconBadge(Icons.Outlined.Flag, e.dusk, size = 40)
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                if (g.step.isNotEmpty()) Text(t(R.string.goals_step_line, g.step), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(t(R.string.goals_cheer_label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DreamsLogic.CHEERS.forEach { k ->
                val sent = k in g.cheeredToday
                val label = t(DreamsLogic.cheerLabel(k))
                Surface(
                    shape = RoundedCornerShape(16.dp), color = if (sent) soft(e.sage) else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (sent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f).heightIn(min = 60.dp)
                        .semantics { contentDescription = if (sent) t(R.string.goals_cheer_sent_cd, label) else t(R.string.goals_cheer_cd, label) }
                        .clickable(enabled = !busy && !sent, role = Role.Button) { onCheer(k) }
                ) {
                    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(if (sent) Icons.Outlined.Check else cheerIcon(k), contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
