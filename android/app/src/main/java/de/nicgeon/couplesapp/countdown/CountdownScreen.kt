package de.nicgeon.couplesapp.countdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.CountdownBody
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.PatchCountdownBody
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.home.drawCountdownCalendar
import de.nicgeon.couplesapp.home.rememberCalendarKit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Das heutige Datum nach der Uhr des Geräts; wechselt um Mitternacht, auch wenn die Seite offen bleibt. */
@Composable
fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            delay((Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + 1_000).coerceAtLeast(1_000))
            today = LocalDate.now()
        }
    }
    return today
}

/** Welches Blatt gerade offen ist. */
private sealed interface Sheet {
    data object New : Sheet
    data class Edit(val id: String) : Sheet
}

/**
 * Countdown-Seite: die Tage bis zu euren Terminen. Der Jahrestag aus Konto > Paar ist immer dabei. Beide dürfen Termine anlegen, ändern und
 * löschen; Änderungen des Partners erscheinen live. Rechnet die Tage selbst nach der Uhr des Geräts (siehe [CountdownCalc]).
 */
@Composable
fun CountdownScreen(viewModel: AppViewModel, token: String, onBack: () -> Unit, onOpenCouple: () -> Unit) {
    val api = viewModel.apiClient
    val scope = rememberCoroutineScope()
    val today = rememberToday()
    val pairing = viewModel.pairingRepository
    val partnerStatus by remember(pairing, token) { pairing.observePartnerStatus(token) }.collectAsState(initial = Resource.Loading(null))
    val partner = (partnerStatus.data as? PartnerStatus.Found)?.partner
    val partnerName = partner?.displayName ?: partner?.email?.substringBefore('@') ?: t(R.string.common_partner)
    val meName = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: t(R.string.common_du)

    var loaded by remember { mutableStateOf<List<CountdownItem>?>(null) }
    var error by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val partnerId = partner?.partnerId
    val items = loaded ?: viewModel.countdownCache?.takeIf { it.partnerId == partnerId }?.items

    LaunchedEffect(token, tick, reload, partnerId) {
        api.countdowns(token)
            .onSuccess { r ->
                loaded = r.countdowns; error = ""
                if (partnerId != null) viewModel.countdownCache = de.nicgeon.couplesapp.countdown.CountdownCache(partnerId, r.countdowns)
            }
            .onFailure { if (items == null) error = it.userMessage().ifBlank { t(R.string.countdown_load_failed) } }
    }
    // Live: der Partner ändert etwas, wir laden neu (mit steigender Pause bei Verbindungsproblemen)
    LaunchedEffect(token) {
        var backoff = 1000L
        while (isActive) {
            try { api.connectCountdownsSocket(token) { tick++ }; backoff = 1000L } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (e.message?.contains("401") == true) api.refreshToken(token)
            }
            delay(backoff); backoff = (backoff * 2).coerceAtMost(8000L)
        }
    }

    val views = items?.toViews(today)
    val open = (sheet as? Sheet.Edit)?.let { s -> views?.firstOrNull { it.id == s.id } }
    CountdownPage(
        views = views, today = today, error = error, partnerName = partnerName, meName = meName,
        onBack = onBack, onAdd = { sheet = Sheet.New }, onOpen = { sheet = Sheet.Edit(it.id) },
        onSetAnniversary = onOpenCouple, onRetry = { error = ""; reload++ }
    )

    if (sheet == Sheet.New) {
        CountdownEditSheet(
            initial = null, today = today, partnerName = partnerName, onDismiss = { sheet = null },
            onSave = { body -> api.createCountdown(token, body).fold({ sheet = null; reload++; null }, { it.userMessage() }) }
        )
    }
    open?.let { v ->
        if (v.isAnniversary) {
            AnniversarySheet(
                view = v, partnerName = partnerName, onDismiss = { sheet = null },
                onChangeDate = { sheet = null; onOpenCouple() },
                onSave = { remind -> api.patchCountdown(token, v.id, PatchCountdownBody(remind = remind)).fold({ sheet = null; reload++; null }, { it.userMessage() }) }
            )
        } else {
            CountdownEditSheet(
                initial = v, today = today, partnerName = partnerName, onDismiss = { sheet = null },
                onSave = { body ->
                    api.patchCountdown(token, v.id, PatchCountdownBody(body.title, body.date, body.icon, body.yearly, body.remind))
                        .fold({ sheet = null; reload++; null }, { it.userMessage() })
                },
                onDelete = { api.deleteCountdown(token, v.id).fold({ sheet = null; reload++; null }, { it.userMessage() }) }
            )
        }
    }
}

/** Die Seite ohne Netz und Zustand, damit sie sich im Render-Prüfstand mit Beispieldaten zeigen lässt. [views] ist null, solange geladen wird. */
@Composable
fun CountdownPage(
    views: List<CountdownView>?, today: LocalDate, error: String, partnerName: String, meName: String,
    onBack: () -> Unit, onAdd: () -> Unit, onOpen: (CountdownView) -> Unit, onSetAnniversary: () -> Unit, onRetry: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        TopBar(onBack, onAdd)
        when {
            views == null && error.isNotEmpty() -> Column(
                Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
            ) {
                Text(error, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                OutlinedButton(onClick = onRetry, shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.countdown_retry), fontWeight = FontWeight.Bold) }
            }
            views == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            views.isEmpty() -> EmptyState(onAdd, onSetAnniversary)
            else -> Overview(views, today, partnerName, meName, onAdd, onOpen, onSetAnniversary)
        }
    }
}

@Composable
private fun Overview(
    views: List<CountdownView>, today: LocalDate, partnerName: String, meName: String,
    onAdd: () -> Unit, onOpen: (CountdownView) -> Unit, onSetAnniversary: () -> Unit
) {
    val upcoming = views.filter { !it.past }
    val past = views.filter { it.past }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val hero = upcoming.firstOrNull()
        if (hero != null) HeroCard(hero, partnerName, meName) { onOpen(hero) }
        val rest = upcoming.drop(1)
        if (rest.isNotEmpty()) {
            SectionTitle(t(R.string.countdown_section_next))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { rest.forEach { CountdownRow(it, today) { onOpen(it) } } }
        }
        if (past.isNotEmpty()) {
            SectionTitle(t(R.string.countdown_section_past))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { past.forEach { CountdownRow(it, today) { onOpen(it) } } }
        }
        if (views.none { it.isAnniversary }) {
            SectionTitle(t(R.string.countdown_section_default))
            AnniversaryMissingRow(onSetAnniversary)
        }
        DashedButton(t(R.string.countdown_new), onAdd, Modifier.padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 20.dp))
    }
}

@Composable
private fun TopBar(onBack: () -> Unit, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
        Text(
            t(R.string.countdown_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f), maxLines = 1, textAlign = TextAlign.Center
        )
        IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = t(R.string.countdown_new), tint = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(AppLocale.locale()), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
    )
}

/** Gestrichelter Rahmen, wie ihn der Entwurf für „etwas fehlt, hier geht es los“ nutzt. */
private fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color, radius: androidx.compose.ui.unit.Dp, width: androidx.compose.ui.unit.Dp = 2.dp) = drawBehind {
    val w = width.toPx()
    drawRoundRect(
        color, topLeft = Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w), cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx())))
    )
}

@Composable
private fun DashedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).dashedBorder(scheme.outlineVariant, 26.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 16.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = scheme.primary); Spacer(Modifier.width(10.dp))
        Text(text, color = scheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

/** Anzeige „von Ben“ in der Held-Karte: Initial in Farbe, dazu der Name. Beim Jahrestag (ohne Urheber) entfällt sie. */
@Composable
private fun ByChip(view: CountdownView, partnerName: String, meName: String) {
    val by = view.item.by ?: return
    val name = if (by == "me") t(R.string.countdown_from_you) else t(R.string.countdown_from, partnerName)
    val initial = (if (by == "me") meName else partnerName).firstOrNull()?.uppercaseChar()?.toString().orEmpty()
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(scheme.surface).border(1.dp, scheme.outlineVariant, CircleShape).padding(start = 5.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(if (by == "me") scheme.primary else CouplesTheme.extras.honey), contentAlignment = Alignment.Center) {
            Text(initial, color = if (by == "me") scheme.onPrimary else androidx.compose.ui.graphics.Color(0xFF251B3A), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Text(name, color = scheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1)
    }
}

/** Zahl der Tage mit Einheit rechts in Held-Karte und Zeile: „17 Tage“, „1 Tag“, bei 0 „Heute“. */
@Composable
private fun DaysBadge(days: Int, big: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.End) {
        if (days == 0) {
            Text(
                t(R.string.countdown_today), color = CouplesTheme.extras.rose, fontWeight = FontWeight.ExtraBold,
                style = if (big) MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp, lineHeight = 40.sp) else MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
        } else {
            Text(
                "$days", color = scheme.primary, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                style = if (big) MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp, lineHeight = 62.sp, letterSpacing = (-2.7).sp)
                else MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 26.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.ExtraBold)
            )
            Text(
                tPlural(R.plurals.countdown_unit_days, days), color = scheme.onSurfaceVariant, fontWeight = if (big) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = if (big) 15.sp else 12.sp, modifier = Modifier.padding(top = if (big) 4.dp else 3.dp)
            )
        }
    }
}

@Composable
private fun HeroCard(v: CountdownView, partnerName: String, meName: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(30.dp)
    val title = v.displayTitle()
    val date = longDate(v.next)
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(0f to scheme.primaryContainer, 0.78f to scheme.surface, 1f to scheme.surface))
            .border(1.5.dp, scheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $date, ${relativeDays(v.days)}" }
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            SymbolTile(v.item.icon, 52.dp)
            ByChip(v, partnerName, meName)
        }
        // Die große Zahl bringt oben schon Luft mit (Zeilenhöhe der Schrift), deshalb hier kein weiterer Abstand
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 25.sp, lineHeight = 27.sp), fontWeight = FontWeight.ExtraBold, maxLines = 3)
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                    Text(date, color = scheme.onSurfaceVariant, fontSize = 14.5.sp)
                }
            }
            DaysBadge(v.days, big = true)
        }
        Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(scheme.surfaceVariant)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(v.progress).clip(RoundedCornerShape(4.dp)).background(scheme.primary))
        }
    }
}

@Composable
private fun YearlyChip() {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.padding(start = 8.dp).clip(CircleShape).background(scheme.primaryContainer).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Outlined.Repeat, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(12.dp))
        Text(t(R.string.countdown_yearly_chip), color = scheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
    }
}

@Composable
private fun CountdownRow(v: CountdownView, today: LocalDate, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val title = v.displayTitle()
    val sub = when {
        v.past -> shortDate(v.date, today)
        v.isAnniversary -> t(R.string.countdown_sub_anniversary, shortDate(v.next, today))
        else -> shortDate(v.next, today)
    }
    val spoken = "$title, $sub, ${relativeDays(v.days)}"
    Surface(
        shape = shape, color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().alpha(if (v.past) 0.72f else 1f).clip(shape)
            .clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = spoken }
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 11.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SymbolTile(v.item.icon, 48.dp, dim = v.past)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 16.5.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false), color = if (v.past) scheme.onSurfaceVariant else scheme.onSurface)
                    if (v.item.yearly || v.isAnniversary) YearlyChip()
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp), maxLines = 2)
            }
            if (v.past) Text(relativeDays(v.days), color = scheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            else DaysBadge(v.days, big = false)
        }
    }
}

/** Der Standard-Countdown „Jahrestag“, solange das Paar kein Datum festgelegt hat: gestrichelt, „Festlegen“ führt zu Konto > Paar. */
@Composable
private fun AnniversaryMissingRow(onSet: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape).dashedBorder(scheme.outlineVariant, 22.dp).clickable(role = Role.Button, onClick = onSet)
            .semantics(mergeDescendants = true) { contentDescription = "${t(R.string.countdown_anniversary)}, ${t(R.string.countdown_anniv_unset)}, ${t(R.string.countdown_anniv_set)}" }
            .padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SymbolTile("ring", 48.dp)
        Column(Modifier.weight(1f)) {
            Text(t(R.string.countdown_anniversary), style = MaterialTheme.typography.titleMedium, fontSize = 16.5.sp)
            Text(t(R.string.countdown_anniv_unset), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
        }
        Text(
            t(R.string.countdown_anniv_set), color = scheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            modifier = Modifier.clip(CircleShape).background(scheme.primaryContainer).padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/** Noch kein Countdown (auch kein Jahrestag): das leere Kalenderblatt lädt zum ersten Termin ein. */
@Composable
private fun EmptyState(onAdd: () -> Unit, onSetAnniversary: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    val kit = rememberCalendarKit()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = 18.dp).size(236.dp).clip(CircleShape).background(e.wall), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(170.dp, 204.dp)) {
                scale(size.width / 92f, pivot = Offset.Zero) { translate(6f, 8f) { drawCountdownCalendar(e, CountdownCalendar.Empty, kit) } }
            }
        }
        Text(
            t(R.string.countdown_empty_title), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp), fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 22.dp, start = 36.dp, end = 36.dp), textAlign = TextAlign.Center
        )
        Text(
            t(R.string.countdown_empty_text), color = scheme.onSurfaceVariant, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 36.dp, end = 36.dp)
        )
        SectionTitle(t(R.string.countdown_section_default))
        Box(Modifier.fillMaxWidth()) { AnniversaryMissingRow(onSetAnniversary) }
        Row(
            Modifier.padding(top = 22.dp, bottom = 24.dp).heightIn(min = 52.dp).clip(CircleShape).background(scheme.primary).clickable(role = Role.Button, onClick = onAdd).padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = scheme.onPrimary)
            Text(t(R.string.countdown_empty_first), color = scheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}
