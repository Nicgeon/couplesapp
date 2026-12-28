package de.nicgeon.couplesapp.mood

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.MoodIdsByFamily
import de.nicgeon.couplesapp.core.theme.MoodOnColor
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.core.theme.moodEdge
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import de.nicgeon.couplesapp.home.drawLamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal data class MoodOption(val id: String, @StringRes val labelRes: Int) {
    /** Text in der gewählten Sprache; bei einem unbekannten Stimmungs-Code (neuere Server-Version) der Code selbst. */
    val label: String get() = if (labelRes == 0) id else t(labelRes)
}

/** Namen aller Gefühle in der Sprache der App (de und en in den strings.xml, nie ein Fremdwort aus der anderen Sprache). */
private val MOOD_LABELS: Map<String, Int> = mapOf(
    "LONGING" to R.string.mood_sehnsuechtig, "GRATEFUL" to R.string.mood_dankbar, "CUTE" to R.string.mood_niedlich, "CUDDLY" to R.string.mood_kuschelig,
    "IN_LOVE" to R.string.mood_verliebt, "LOVED" to R.string.mood_geliebt, "FLIRTY" to R.string.mood_flirty,
    "HOPEFUL" to R.string.mood_hoffnungsvoll, "SILLY" to R.string.mood_albern, "HAPPY" to R.string.mood_happy, "PLAYFUL" to R.string.mood_verspielt,
    "AMAZING" to R.string.mood_grossartig, "PROUD" to R.string.mood_stolz, "EXCITED" to R.string.mood_aufgeregt, "MOTIVATED" to R.string.mood_motiviert,
    "CONFUSED" to R.string.mood_verwirrt, "FOCUSED" to R.string.mood_konzentriert, "SURPRISED" to R.string.mood_ueberrascht, "CURIOUS" to R.string.mood_neugierig,
    "INSPIRED" to R.string.mood_inspiriert, "ADVENTUROUS" to R.string.mood_abenteuerlustig,
    "COZY" to R.string.mood_gemuetlich, "OKAY" to R.string.mood_okay, "NEUTRAL" to R.string.mood_neutral, "CONTENT" to R.string.mood_zufrieden,
    "RELAXED" to R.string.mood_relaxed, "PEACEFUL" to R.string.mood_friedlich, "SAFE" to R.string.mood_geborgen,
    "PENSIVE" to R.string.mood_nachdenklich, "EMPTY" to R.string.mood_leer, "SAD" to R.string.mood_traurig, "LONELY" to R.string.mood_einsam,
    "BORED" to R.string.mood_gelangweilt, "TIRED" to R.string.common_muede, "DISAPPOINTED" to R.string.mood_enttaeuscht,
    "ANGRY" to R.string.mood_wuetend, "JEALOUS" to R.string.mood_eifersuechtig, "ANNOYED" to R.string.mood_genervt, "FRUSTRATED" to R.string.mood_frustriert,
    "STRESSED" to R.string.mood_gestresst, "OVERWHELMED" to R.string.mood_ueberfordert, "ANXIOUS" to R.string.mood_aengstlich, "SICK" to R.string.mood_krank,
    "EXHAUSTED" to R.string.mood_kaputt, "DRAINED" to R.string.mood_ausgelaugt, "RUN_DOWN" to R.string.mood_angeschlagen, "UNWELL" to R.string.mood_unwohl, "IN_PAIN" to R.string.mood_schmerzgeplagt
)

// Alle 48 Gefühle, nach Bereich und Farbfächer geordnet (siehe core/theme/MoodPalette.kt). Muss zu den ALLOWED_MOODS im Backend (MoodRoutes.kt)
// passen. internal statt private, damit Widgets und Tests dieselbe Liste nutzen statt sie ein zweites Mal zu pflegen.
internal val MOOD_OPTIONS: List<MoodOption> = MoodIdsByFamily.values.flatten().map { MoodOption(it, MOOD_LABELS.getValue(it)) }

private fun moodOptionFor(id: String): MoodOption =
    MOOD_OPTIONS.firstOrNull { it.id == id } ?: MoodOption(id, 0)

/** Name eines Gefühls, wenn die App es kennt; null bei einem unbekannten Code (neuere Server-Version), damit Meldungen keinen Rohcode zeigen. */
internal fun knownMoodLabel(id: String?): String? = MOOD_OPTIONS.firstOrNull { it.id == id }?.label

/** Der Farbname der Lampe zum Gefühl („Himbeere“), übersetzt; null bei einem unbekannten Gefühl. */
fun moodColorName(id: String?): String? = de.nicgeon.couplesapp.core.theme.moodColorNameOf(id)?.let { t(it) }

/** Die eigene Lampe für den Bildschirmleser: Gefühl, Farbe der Lampe und wie man es ändert. */
fun myLampDescription(id: String?, label: String): String =
    moodColorName(id)?.let { t(R.string.home_mood_me_color, label, it) } ?: t(R.string.home_stimmung_du_fuehlst_dich_tippen, label)

/** Die Lampe der anderen Person für den Bildschirmleser: Gefühl und Farbe der Lampe. */
fun partnerLampDescription(name: String, id: String?, label: String): String =
    moodColorName(id)?.let { t(R.string.home_mood_partner_color, name, label, it) } ?: t(R.string.home_stimmung_von, name, label)

/** [text] mit [part] fett (für den Farbnamen im Satz); ohne Treffer unverändert. */
internal fun boldPart(text: String, part: String?): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    append(text)
    val i = if (part.isNullOrEmpty()) -1 else text.indexOf(part)
    if (i >= 0) addStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold), i, i + part!!.length)
}

/** Anzeigename einer Stimmung; ohne Stimmung ein Gedankenstrich. */
internal fun moodLabelFor(id: String?): String = id?.let { moodOptionFor(it).label } ?: "–"

/**
 * Hält eine Live-Verbindung offen: sobald der Partner seine Stimmung
 * ändert, kommt das SOFORT hier an und landet im Cache (nicht nur in
 * lokalem State) - kein manuelles Aktualisieren nötig. Steigende Pause
 * statt fester 5s, damit eine dauerhaft schlechte Verbindung nicht
 * ständig neu anklopft.
 */
@Composable
internal fun MoodLiveEffect(apiClient: ApiClient, token: String, moodRepository: MoodRepository) {
    val scope = rememberCoroutineScope()
    // Mit dem Token als Schlüssel: Nach einer Erneuerung verbindet sich der Socket mit dem neuen Token
    LaunchedEffect(token) {
        var backoffMillis = 1000L
        while (isActive) {
            try {
                apiClient.connectMoodSocket(token) { updatedMood ->
                    scope.launch { moodRepository.cachePartnerMood(updatedMood) }
                }
                backoffMillis = 1000L // Verbindung stand zwischendurch - beim nächsten Abbruch wieder von vorne
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Verbindung verloren - unten wird mit steigender Pause erneut versucht.
                if (e.message?.contains("401") == true) apiClient.refreshToken(token)
            }
            delay(backoffMillis)
            backoffMillis = (backoffMillis * 2).coerceAtMost(8000L)
        }
    }
}

/** Auswahl "Wie fühlst du dich?" als Bottom-Sheet; schließt sich selbst nach der Wahl über [onDismiss]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoodPickerSheet(
    currentMood: String?, partnerName: String, recent: List<String>, reduceMotion: Boolean, onDismiss: () -> Unit, onSelect: (String) -> Unit,
    onHistory: (() -> Unit)? = null,
    /** Bei einem belastenden Gefühl: „Ruhe hilft“ (leer = noch nichts angegeben); null blendet den Link aus. */
    helpLine: String? = null,
    onHelp: () -> Unit = {}
) {
    // Das Blatt ist hoch und scrollt; deshalb gleich ganz offen
    val sheetBg = MaterialTheme.colorScheme.surfaceContainerLow
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = sheetBg) {
        MoodPicker(currentMood, partnerName, recent, reduceMotion, sheetBg, onSelect, onHistory = onHistory, helpLine = helpLine, onHelp = onHelp)
    }
}

private val SIDE = 20.dp

/**
 * Inhalt der Auswahl (Entwurf „Gefühle“): Titel, die Karte „Gerade“, die Reiter der sechs Bereiche (bleiben oben stehen und springen zum Bereich),
 * „Zuletzt“ und je Bereich alle Gefühle als Chips in ihrem eigenen Ton. Getrennt vom Blatt, damit der Render-Prüfstand ihn ohne Fenster zeichnen kann.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MoodPicker(
    currentMood: String?, partnerName: String, recent: List<String>, reduceMotion: Boolean, background: Color, onSelect: (String) -> Unit, modifier: Modifier = Modifier,
    onHistory: (() -> Unit)? = null,
    helpLine: String? = null,
    onHelp: () -> Unit = {}
) {
    val families = MoodFamily.entries
    val dark = CouplesTheme.extras.isDark
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val hasCard = moodColorOf(currentMood) != null
    val recentIds = remember(recent) { recent.filter { moodColorOf(it) != null }.take(MoodRecents.MAX) }
    // Positionen in der Liste: 0 Titel, [Karte], Reiter (bleiben oben), [Zuletzt], dann die sechs Bereiche
    val tabsIndex = if (hasCard) 2 else 1
    val firstSection = tabsIndex + 1 + (if (recentIds.isNotEmpty()) 1 else 0)
    var tabsHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val active by remember(firstSection) {
        derivedStateOf {
            if (!listState.canScrollForward && listState.firstVisibleItemIndex >= tabsIndex) return@derivedStateOf families.lastIndex
            val line = tabsHeight + with(density) { 24.dp.roundToPx() }
            val visible = listState.layoutInfo.visibleItemsInfo
            families.indices.lastOrNull { i ->
                val item = visible.firstOrNull { it.index == firstSection + i }
                if (item != null) item.offset <= line else listState.firstVisibleItemIndex > firstSection + i
            } ?: 0
        }
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item(key = "head") {
            Column(Modifier.padding(horizontal = SIDE).padding(top = 4.dp, bottom = 14.dp)) {
                Text(t(R.string.mood_wie_fuehlst_du_dich), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(t(R.string.mood_sheet_sub, partnerName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                // Der Verlauf gehört zur Wahl: wer sein Gefühl setzt, schaut gern zurück
                if (onHistory != null) TextButton(onClick = onHistory, modifier = Modifier.padding(top = 2.dp).heightIn(min = 48.dp)) { Text(t(R.string.mood_history_link), fontWeight = FontWeight.Bold) }
                // Was gerade hilft (Roadmap Punkt 27): jederzeit änderbar, solange das Gefühl belastend ist
                if (helpLine != null) TextButton(onClick = onHelp, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (helpLine.isEmpty()) t(R.string.gesture_help_title) else t(R.string.gesture_help_link_set, helpLine), fontWeight = FontWeight.Bold)
                }
            }
        }
        if (hasCard) item(key = "now") { CurrentCard(currentMood!!, partnerName, dark, Modifier.padding(horizontal = SIDE).padding(bottom = 16.dp)) }
        stickyHeader(key = "tabs") {
            Box(Modifier.fillMaxWidth().background(background).onSizeChanged { tabsHeight = it.height }.padding(vertical = 6.dp)) {
                AreaTabs(families, active, dark) { i ->
                    scope.launch {
                        val target = firstSection + i
                        if (reduceMotion) listState.scrollToItem(target, -tabsHeight) else listState.animateScrollToItem(target, -tabsHeight)
                    }
                }
            }
        }
        if (recentIds.isNotEmpty()) item(key = "recent") { RecentRow(recentIds, currentMood, dark, onSelect) }
        families.forEach { family ->
            item(key = family.name) { AreaSection(family, currentMood, dark, onSelect) }
        }
    }
}

/** Eine Pendelleuchte im Ton des Gefühls (dieselbe Zeichnung wie im Zuhause); [cord] hängt sie an ein Kabel von oben. Nur Schmuck, ohne Text für den Bildschirmleser. */
@Composable
internal fun MoodLampIcon(color: Color, width: Dp, modifier: Modifier = Modifier, cord: Dp = 0.dp) {
    val e = CouplesTheme.extras
    val unitDp = width.value / 84f
    val height = (70f * unitDp + cord.value).dp
    androidx.compose.foundation.Canvas(modifier.size(width, height).clearAndSetSemantics { }) {
        val unit = size.width / 84f
        val cordUnits = cord.toPx() / unit
        withTransform({ scale(unit, unit, pivot = Offset.Zero); translate(-14f, -(34f - cordUnits)) }) {
            clipRect(14f, 34f - cordUnits, 98f, 104f) { drawLamp(e, color, true) }
        }
    }
}

@Composable
private fun CurrentCard(id: String, partnerName: String, dark: Boolean, modifier: Modifier) {
    val color = moodColorOf(id) ?: return
    val family = moodFamilyOf(id) ?: return
    val label = moodLabelFor(id)
    val area = t(family.nameRes)
    val colorName = moodColorName(id)
    val sub = colorName?.let { t(R.string.mood_current_sub_color, partnerName, it) } ?: t(R.string.mood_current_sub, partnerName, label)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(color.copy(alpha = if (dark) 0.16f else 0.20f))
            .border(1.5.dp, color.copy(alpha = 0.6f), RoundedCornerShape(26.dp)).padding(12.dp, 12.dp, 16.dp, 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = t(R.string.mood_current_label) + ": " + label + ". " + sub },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(62.dp, 70.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.4f)), contentAlignment = Alignment.BottomCenter) {
            MoodLampIcon(color, 50.dp, cord = 24.dp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(t(R.string.mood_current_label).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(boldPart(sub, colorName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        Text(
            area, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.clip(CircleShape).background(family.soft(dark)).border(1.5.dp, family.tone(dark), CircleShape).padding(horizontal = 11.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AreaTabs(families: List<MoodFamily>, active: Int, dark: Boolean, onTab: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = SIDE), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        families.forEachIndexed { i, family ->
            val on = i == active
            val name = t(family.nameRes)
            val count = MoodIdsByFamily.getValue(family).size
            val outline = MaterialTheme.colorScheme.outlineVariant
            Row(
                Modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .background(if (on) family.soft(dark) else MaterialTheme.colorScheme.surface)
                    .border(if (on) 2.dp else 1.5.dp, if (on) family.tone(dark) else outline, CircleShape)
                    .selectable(selected = on, role = Role.Tab, onClick = { onTab(i) })
                    .semantics { contentDescription = t(R.string.mood_cd_tab, name, count) }
                    .padding(start = 14.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(family.tone(dark)))
                Text(name, fontSize = 14.5.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
                Text("$count", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentRow(ids: List<String>, current: String?, dark: Boolean, onSelect: (String) -> Unit) {
    Column(Modifier.padding(horizontal = SIDE).padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(t(R.string.mood_recent).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ids.forEach { id -> MoodChip(id, id == current, dark, onSelect) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AreaSection(family: MoodFamily, current: String?, dark: Boolean, onSelect: (String) -> Unit) {
    val ids = MoodIdsByFamily.getValue(family)
    Column(Modifier.padding(horizontal = SIDE).padding(top = 26.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(family.soft(dark)), contentAlignment = Alignment.Center) {
                MoodLampIcon(family.tone(dark), 26.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(t(family.nameRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(t(family.descRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Der Farbfächer des Bereichs als Streifen: ein Balken je Gefühl, in dessen Ton
            Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ids.forEach { id -> Box(Modifier.size(9.dp, 20.dp).clip(RoundedCornerShape(4.dp)).background(moodColorOf(id) ?: Color.Gray)) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ids.forEach { id -> MoodChip(id, id == current, dark, onSelect) }
        }
    }
}

/** Ein Gefühl als Chip: Punkt im eigenen Ton und Name; das gewählte füllt sich in diesem Ton und trägt ein Häkchen. Mindestens 48 dp hoch. */
@Composable
private fun MoodChip(id: String, selected: Boolean, dark: Boolean, onSelect: (String) -> Unit) {
    val color = moodColorOf(id) ?: return
    val family = moodFamilyOf(id) ?: return
    val label = moodLabelFor(id)
    val shape = CircleShape
    val base = Modifier.heightIn(min = 48.dp).clip(shape)
    val look = if (selected) base.background(color).border(2.dp, color, shape) else base.background(family.soft(dark)).border(1.5.dp, color.copy(alpha = 0.53f), shape)
    Row(
        look.selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(id) })
            .semantics { contentDescription = t(R.string.mood_cd_chip, label, t(family.nameRes)) }
            .padding(start = if (selected) 11.dp else 13.dp, end = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MoodOnColor, modifier = Modifier.size(18.dp))
        } else {
            // Im hellen Thema bekommt der Punkt eine feine dunklere Kante, sonst verschwinden helle Töne auf dem hellen Chip
            val dot = Modifier.size(16.dp).clip(CircleShape).background(color)
            Box(if (dark) dot else dot.border(1.5.dp, moodEdge(color), CircleShape))
        }
        Text(label, fontSize = 15.5.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (selected) MoodOnColor else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}
