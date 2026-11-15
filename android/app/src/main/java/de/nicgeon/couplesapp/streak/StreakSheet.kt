package de.nicgeon.couplesapp.streak

import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.core.i18n.tPlural
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.StreakResponse
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/**
 * Lädt den Streak beim Öffnen der Startseite; null, solange unbekannt (offline, noch nicht geladen). Neu geholt wird er, wenn sich [refreshKey] ändert,
 * die App wieder in den Vordergrund kommt und bei jeder Live-Meldung (die andere Person hat etwas getan, das den Tag erfüllen kann).
 * [refreshKey] muss sich ändern, sobald der Server die eigene Aktion kennt (nicht schon bei der lokalen Vorab-Anzeige), sonst sieht die Abfrage den alten Stand.
 */
@Composable
fun rememberStreak(apiClient: ApiClient, token: String, refreshKey: Any? = null): StreakResponse? {
    var streak by remember { mutableStateOf<StreakResponse?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { PushBus.events.collect { tick++ } }
    LaunchedEffect(token, refreshKey, tick) {
        apiClient.streak(token).onSuccess { streak = it }
    }
    return streak
}

/** Streak-Blatt: Pflanze, Stand von heute, letzte 14 Tage und was als Nächstes wächst. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakSheet(streak: StreakResponse?, partnerName: String, onDismiss: () -> Unit) {
    val extras = CouplesTheme.extras
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (streak == null) {
            // Noch nicht geladen oder nicht erreichbar (z. B. offline, oder das Backend kennt /streak noch nicht)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlantImage(0, Modifier.width(96.dp))
                Text(t(R.string.streak_streak_gerade_nicht_verfuegbar), style = MaterialTheme.typography.titleMedium)
                Text(
                    t(R.string.streak_der_stand_konnte_nicht_geladen),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@ModalBottomSheet
        }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val plantWilt = if (streak.crumbled) 3 else streak.wilt
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.background).padding(horizontal = 14.dp).padding(top = 8.dp)
                ) { PlantImage(streak.current, Modifier.width(96.dp), plantWilt) }
                Column(modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = t(R.string.streak_a11y, tPlural(R.plurals.unit_days, streak.current), tPlural(R.plurals.unit_days, streak.best))
                }) {
                    Text(streak.current.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp)
                    Text(tPlural(R.plurals.streak_in_a_row_label, streak.current), style = MaterialTheme.typography.titleMedium)
                    Text(t(R.string.streak_best, tPlural(R.plurals.unit_days, streak.best)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (plantWilt > 0) WiltNotice(plantWilt, streak.lostDays)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TodayCard(t(R.string.common_du), streak.todayMine, Modifier.weight(1f))
                TodayCard(partnerName, streak.todayPartner, Modifier.weight(1f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t(R.string.streak_letzte_14_tage), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val days = streak.recentDays
                val joint = days.map { it.mine && it.partner }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    days.forEachIndexed { i, d ->
                        val both = joint[i]
                        val isToday = i == days.lastIndex
                        val welk = !both && d.wilted
                        val color = when {
                            both -> MaterialTheme.colorScheme.primary
                            welk -> welkColor(extras.isDark).copy(alpha = 0.75f)
                            d.mine || d.partner -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val shape = RoundedCornerShape(9.dp)
                        Box(
                            modifier = Modifier.weight(1f).height(26.dp).clip(shape).background(if (isToday && !both) MaterialTheme.colorScheme.background else color)
                                .then(if (isToday && !both) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legend(t(R.string.streak_beide_aktiv), MaterialTheme.colorScheme.primary)
                    Legend(t(R.string.streak_welktag), welkColor(extras.isDark))
                    Legend(t(R.string.streak_heute_offen), MaterialTheme.colorScheme.outline)
                }
            }

            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val next = daysToNextStage(streak.current)
                    Text(
                        next?.let { (n, what) -> t(R.string.streak_next, tPlural(R.plurals.unit_days, n), what) } ?: t(R.string.streak_fully_grown),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        t(R.string.streak_ein_tag_zaehlt_wenn_ihr) + t(R.string.streak_welk_rule),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayCard(who: String, done: Boolean, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
        border = if (done) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(who, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(if (done) t(R.string.streak_heute_erledigt) else t(R.string.streak_fehlt_noch), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun Legend(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(10.dp).height(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun welkColor(dark: Boolean): Color = if (dark) Color(0xFFA68B5B) else Color(0xFFC9A76B)

/** Hinweis im Streak-Blatt, solange die Pflanze welkt oder zerfallen ist (Entwurf: Streak welkt und zerfällt). */
@Composable
private fun WiltNotice(wilt: Int, lostDays: Int) {
    val dark = CouplesTheme.extras.isDark
    val (bg, line, title, text) = when (wilt) {
        3 -> if (dark) listOf(Color(0xFF2E2A33), Color(0xFF4E4658), Color(0xFFE6DCCB), Color(0xFFB8AC9A))
        else listOf(Color(0xFFF1ECE6), Color(0xFFD8CDBF), Color(0xFF4A3C2C), Color(0xFF6A5A47))
        else -> if (dark) listOf(Color(0xFF3A2F2A), Color(0xFF6B5338), Color(0xFFFBE3B8), Color(0xFFE3CBA4))
        else listOf(Color(0xFFFFF3DD), Color(0xFFF0D3A0), Color(0xFF6B4310), Color(0xFF7A5826))
    }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(shape).background(bg).border(1.5.dp, line, shape).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            when (wilt) { 1 -> t(R.string.streak_wilt1_title); 2 -> t(R.string.streak_wilt2_title); else -> t(R.string.streak_crumbled_title) },
            style = MaterialTheme.typography.titleMedium, color = title
        )
        Text(
            when (wilt) { 1 -> t(R.string.streak_wilt1_text); 2 -> t(R.string.streak_wilt2_text); else -> t(R.string.streak_crumbled_text) },
            style = MaterialTheme.typography.bodyMedium, color = text
        )
    }
}
