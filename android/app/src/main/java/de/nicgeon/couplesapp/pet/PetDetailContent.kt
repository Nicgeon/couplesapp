package de.nicgeon.couplesapp.pet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PetHistoryItem
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import java.time.Duration
import java.time.Instant

/** Strichzeichnungen im 24er Raster (wie die Symbole der Countdowns); der zweite Wert ist der Faktor für die Strichstärke. */
internal enum class PetGlyph(val paths: List<Pair<String, Float>>) {
    BOWL(listOf("M4 12h16l-1.5 5.5A3 3 0 0 1 15.6 20H8.4a3 3 0 0 1-2.9-2.5z" to 1f, "M9 8.6h.01M12 7h.01M15 8.6h.01" to 1.33f)),
    BALL(listOf("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0-17 0z" to 1f, "M3.8 9.5c5.3 3 11.1 3 16.4 0" to 1f, "M12 3.5c-2.8 3.2-2.8 13.8 0 17" to 1f)),
    HEART(listOf("M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.4A4 4 0 0 1 19 10c0 5.6-7 10-7 10z" to 1f)),
    HOURGLASS(listOf("M7 4h10M7 20h10M8 4c0 5 8 5 8 8s-8 3-8 8M16 4c0 5-8 5-8 8s8 3 8 8" to 1f)),
    SPARK(listOf("M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z" to 1f)),
    RUN(listOf("M13 4.5 20.5 12 13 19.5M20 12H4" to 1f))
}

private val glyphPaths by lazy {
    PetGlyph.entries.associateWith { g -> g.paths.map { (d, factor) -> PathParser().parsePathString(d).toPath() to factor } }
}

/** Ein Symbol als Zeichnung (rein dekorativ: Text und Beschreibung daneben tragen die Bedeutung). */
@Composable
internal fun PetGlyphIcon(glyph: PetGlyph, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            glyphPaths.getValue(glyph).forEach { (path, factor) ->
                drawPath(path, tint, style = Stroke(2.1f * factor, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Farben einer Handlung: dieselben in Wertzeile, Aktionskachel und Verlauf (Füttern Honig, Spielen Türkis, Streicheln Rosé). */
internal class PetKindTone(val bg: Color, val fg: Color, val fill: Color, val glyph: PetGlyph)

@Composable
internal fun petKindTone(act: PetAct): PetKindTone {
    val e = CouplesTheme.extras
    val dark = e.isDark
    return when (act) {
        PetAct.FEED -> PetKindTone(if (dark) Color(0xFF3A2F2A) else Color(0xFFFFF3DD), if (dark) Color(0xFFFBE3B8) else Color(0xFF6B4310), e.honey, PetGlyph.BOWL)
        PetAct.PLAY -> PetKindTone(if (dark) Color(0xFF17404A) else Color(0xFFD6EEF1), if (dark) Color(0xFF7CC6D1) else Color(0xFF1B717C), if (dark) Color(0xFF4FB0BE) else Color(0xFF2F97A6), PetGlyph.BALL)
        PetAct.PAT -> PetKindTone(if (dark) Color(0xFF4A2A44) else Color(0xFFFBE3EA), if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E), e.rose, PetGlyph.HEART)
    }
}

private fun actOf(wire: String?): PetAct? = when (wire) {
    "FEED" -> PetAct.FEED
    "PLAY" -> PetAct.PLAY
    "PAT" -> PetAct.PAT
    else -> null
}

/**
 * Inhalt der Haustier-Seite ohne Netz und Zustand (damit der Render-Prüfstand ihn zeichnen kann): Kopf, Zimmerecke, Name, Hinweis,
 * Werte, Aktionskacheln (oder das Lockmittel, wenn das Tier weg ist) und Verlauf. Dialog und Blatt gehören dem Aufrufer.
 */
@Composable
internal fun PetDetailContent(
    pet: PetResponse?,
    loading: Boolean,
    partnerName: String,
    history: List<PetHistoryItem>,
    now: Instant,
    lureStage: Int,
    streakDays: Int?,
    lureBusy: Boolean,
    actionStatusText: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onFeed: () -> Unit,
    onPlay: () -> Unit,
    onPat: () -> Unit,
    onLure: () -> Unit,
    /** Alle Tiere; ab zweien steht oben die Auswahl */
    pets: List<PetResponse> = emptyList(),
    onPick: (String) -> Unit = {},
    /** Der Look des Paars (die Bilder der Auswahl tragen je Tier Fell und Outfit) */
    coupleLook: de.nicgeon.couplesapp.points.ShopLook = LocalShopLook.current
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(t(if (pets.size > 1) R.string.pets_title else R.string.common_haustier), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = t(R.string.pet_haustier_einstellungen)) }
        }

        if (pets.size > 1) PetChips(pets, pet?.id, coupleLook, onPick)

        if (pet == null && loading) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(t(R.string.pet_lade_haustier))
            }
        } else if (pet == null) {
            Text(t(R.string.pet_haustier_konnte_nicht_geladen_werden), modifier = Modifier.padding(8.dp))
        } else {
            val pose = displayPose(pet, now)
            val away = pet.status == "AWAY"
            val busyUntil = pet.busyUntil?.let { runCatching { Instant.parse(it) }.getOrNull() }?.takeIf { it.isAfter(now) }
            val tone = petTone(pet.status)

            // Tippen auf die Elemente startet die Aktion, aber nur, wenn sie gerade geht (sonst sagt die Kachel, warum nicht)
            val feedReady = !away && actionView(PetAct.FEED, pet.canFeedAgainAt, busyUntil, pet.status == "HUNGRY", now).mode.let { it == ActionMode.READY || it == ActionMode.HOT }
            val playReady = !away && actionView(PetAct.PLAY, pet.canPlayAgainAt, busyUntil, false, now).mode == ActionMode.READY
            val patReady = !away && actionView(PetAct.PAT, pet.canPetAgainAt, busyUntil, false, now).mode == ActionMode.READY
            PetCorner(
                species = pet.species, description = "${pet.name}, ${petPhaseLabel(pet.phase)}, ${poseLabel(pose)}", pose = pose, phase = PetPhase.of(pet.phase),
                extras = PetCornerExtras(
                    poseLabel(pose), poseDot(pet.status, pose), bowlHasFood(pet.status, pet.hunger),
                    light = if (petTone(pet.status) == null && pose != PetPose.EATING && pose != PetPose.PLAYING) CouplesTheme.extras.honey else null,
                    showBowl = pose != PetPose.EATING, showBall = pose != PetPose.PLAYING,
                    onBowl = if (feedReady) onFeed else null, onBall = if (playReady) onPlay else null, onPet = if (patReady) onPat else null
                )
            )

            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(pet.name, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                Text(t(R.string.pet_euer_gemeinsames_haustier), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PetGrowthCard(pet.phase, pet.ageDays)

            activityText(pet, partnerName, now)?.let { PetActivityRow(actOf(pet.activity), it) }
            tone?.let { NoticeCard(pet.status, pet.name, it) }

            if (away) {
                LureCard(stage = lureStage, currentDays = streakDays, busy = lureBusy, onLure = onLure)
            } else {
                PetStatsCard(pet)
                val hungry = pet.status == "HUNGRY"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PetActionTile(PetAct.FEED, t(R.string.pet_fuettern), actionView(PetAct.FEED, pet.canFeedAgainAt, busyUntil, hungry, now), Modifier.weight(1f), onFeed)
                    PetActionTile(PetAct.PLAY, t(R.string.pet_spielen), actionView(PetAct.PLAY, pet.canPlayAgainAt, busyUntil, hungry, now), Modifier.weight(1f), onPlay)
                    PetActionTile(PetAct.PAT, t(R.string.pet_streicheln), actionView(PetAct.PAT, pet.canPetAgainAt, busyUntil, hungry, now), Modifier.weight(1f), onPat)
                }
            }
            if (actionStatusText.isNotEmpty()) {
                Text(
                    actionStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            if (history.isNotEmpty()) PetHistorySection(history.take(8), partnerName, pet.name, now)
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** Die Auswahl der Tiere: je eine Pille mit Bild und Name; ein Punkt sagt, dass eines euch braucht (auch für den Bildschirmleser). */
@Composable
internal fun PetChips(pets: List<PetResponse>, selected: String?, look: de.nicgeon.couplesapp.points.ShopLook, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pets.forEach { p ->
            val on = p.id == selected
            // Das gewählte Tier ist immer zu sehen, auch wenn es weiter hinten steht (über ein Tier im Zimmer geöffnet)
            val view = androidx.compose.runtime.remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
            androidx.compose.runtime.LaunchedEffect(on) { if (on) view.bringIntoView() }
            val tone = petTone(p.status)
            val description = if (tone == null) p.name else p.name + ", " + poseLabel(displayPose(p))
            Surface(
                shape = CircleShape, color = if (on) scheme.primary else scheme.surface, contentColor = if (on) scheme.onPrimary else scheme.onSurface,
                border = BorderStroke(1.5.dp, if (on) scheme.primary else scheme.outlineVariant),
                modifier = Modifier.bringIntoViewRequester(view).heightIn(min = 48.dp).selectable(selected = on, role = Role.Tab) { onPick(p.id) }.semantics(mergeDescendants = true) { contentDescription = description }
            ) {
                Row(Modifier.heightIn(min = 48.dp).padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                        PetImage(
                            p.species, if (p.status == "AWAY") PetPose.AWAY else PetPose.IDLE, Modifier.size(32.dp), look = look.forPet(p.first, p.coat, p.outfit),
                            phase = PetPhase.of(p.phase), animate = false
                        )
                    }
                    Text(p.name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
                    if (tone != null) Box(Modifier.size(10.dp).clip(CircleShape).background(tone.iconBg).border(1.5.dp, scheme.surface, CircleShape))
                }
            }
        }
    }
}

/** Farbe des Punkts im Chip: Hinweisfarbe bei Hunger, Traurigkeit und Weglaufen, sonst Salbei (Honig beim Fressen, Türkis beim Spielen). */
@Composable
private fun poseDot(status: String, pose: PetPose): Color =
    petTone(status)?.iconBg ?: when (pose) {
        PetPose.EATING -> petKindTone(PetAct.FEED).fill
        PetPose.PLAYING -> petKindTone(PetAct.PLAY).fill
        else -> CouplesTheme.extras.sage
    }

/** „Ben füttert gerade …“ als ruhige Zeile unter dem Namen. */
@Composable
private fun PetActivityRow(act: PetAct?, text: String) {
    val scheme = MaterialTheme.colorScheme
    val tone = petKindTone(act ?: PetAct.PAT)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(scheme.primaryContainer)
            .padding(horizontal = 14.dp, vertical = 11.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(14.dp)).background(scheme.surface), contentAlignment = Alignment.Center) {
            PetGlyphIcon(tone.glyph, 21.dp, tone.fg)
        }
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
    }
}

@Composable
private fun PetStatsCard(pet: PetResponse) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PetStatRow(PetAct.FEED, t(R.string.pet_hunger), pet.hunger)
            PetStatRow(PetAct.PLAY, t(R.string.pet_verspieltheit), pet.happiness)
        }
    }
}

/** Eine Wertzeile: Kachel mit Symbol, Name, Zahl und Balken. Der Balken meldet sich dem Bildschirmleser als Fortschritt von 0 bis 100. */
@Composable
private fun PetStatRow(act: PetAct, label: String, value: Int) {
    val scheme = MaterialTheme.colorScheme
    val tone = petKindTone(act)
    val v = value.coerceIn(0, 100)
    val state = t(R.string.pet_stat_state, v)
    Column(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = label
            stateDescription = state
            progressBarRangeInfo = ProgressBarRangeInfo(v / 100f, 0f..1f)
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(15.dp)).background(tone.bg), contentAlignment = Alignment.Center) {
                PetGlyphIcon(tone.glyph, 22.dp, tone.fg)
            }
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$v", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(" / 100", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(scheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(v / 100f).height(10.dp).clip(CircleShape).background(tone.fill))
        }
    }
}

private fun cooldownText(remaining: Duration): String {
    val (n, minutes) = cooldownParts(remaining)
    return if (minutes) t(R.string.pet_cooldown_min, n) else t(R.string.pet_cooldown_sec, n)
}

/**
 * Eine Aktionskachel (mindestens 116 dp hoch, ganze Fläche tippbar): bereit mit Punkt, in Wartezeit mit Ring und Restzeit,
 * beschäftigt gedämpft. Hat das Tier Hunger, trägt Füttern einen Honig-Rahmen und den Text „Jetzt füttern“ (ohne Füllung).
 */
@Composable
private fun PetActionTile(act: PetAct, label: String, view: ActionView, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    val tone = petKindTone(act)
    val enabled = view.mode == ActionMode.READY || view.mode == ActionMode.HOT
    val status = when (view.mode) {
        ActionMode.READY -> t(R.string.pet_ready)
        ActionMode.HOT -> t(R.string.pet_feed_now)
        ActionMode.BUSY -> t(R.string.pet_busy_short)
        ActionMode.COOLING -> cooldownText(view.remaining ?: Duration.ZERO)
    }
    val shape = RoundedCornerShape(24.dp)
    val hot = view.mode == ActionMode.HOT
    val description = t(R.string.pet_action_cd, label, status)
    Column(
        modifier.heightIn(min = 116.dp).clip(shape).background(scheme.surface)
            .border(if (hot) 2.5.dp else 1.5.dp, if (hot) e.honey else scheme.outlineVariant, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)
    ) {
        when (view.mode) {
            ActionMode.COOLING -> PetCooldownRing(view.elapsed, tone)
            ActionMode.BUSY -> Box(Modifier.size(46.dp).clip(RoundedCornerShape(17.dp)).background(scheme.surfaceVariant), contentAlignment = Alignment.Center) {
                PetGlyphIcon(PetGlyph.HOURGLASS, 22.dp, scheme.onSurfaceVariant)
            }
            else -> Box(Modifier.size(46.dp).clip(RoundedCornerShape(17.dp)).background(tone.bg), contentAlignment = Alignment.Center) {
                PetGlyphIcon(tone.glyph, 24.dp, tone.fg)
            }
        }
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (enabled) Box(Modifier.size(8.dp).background(if (hot) e.honey else e.sage, CircleShape))
            Text(
                status, fontSize = 12.5.sp, maxLines = 1,
                fontWeight = if (hot) FontWeight.Bold else FontWeight.Normal,
                color = if (hot) (if (e.isDark) e.honey else Color(0xFF6B4310)) else scheme.onSurfaceVariant
            )
        }
    }
}

/** Ring um das Symbol: der abgelaufene Teil der Wartezeit füllt sich in der Farbe der Handlung. */
@Composable
private fun PetCooldownRing(elapsed: Float, tone: PetKindTone) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 4.dp.toPx()
            val inset = w / 2f
            val arc = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(tone.fg, -90f, 360f * elapsed.coerceIn(0f, 1f), false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        PetGlyphIcon(tone.glyph, 20.dp, tone.fg)
    }
}

/** Verlauf wie bei den Punkten: Kachel, Text, Zeit darunter, Trennlinien, kein Kasten. */
@Composable
private fun PetHistorySection(items: List<PetHistoryItem>, partnerName: String, petName: String, now: Instant) {
    Column {
        Text(
            t(R.string.pet_history_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(Modifier.height(2.dp))
        items.forEachIndexed { i, item -> PetHistoryRow(item, historyText(item, partnerName, petName), agoText(item.at, now), first = i == 0) }
    }
}

@Composable
private fun PetHistoryRow(item: PetHistoryItem, text: String, ago: String, first: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    val act = when (item.kind) {
        "pet_feed" -> PetAct.FEED
        "pet_play" -> PetAct.PLAY
        "pet_pat" -> PetAct.PAT
        else -> null
    }
    val (bg, fg, glyph) = if (act != null) {
        val tn = petKindTone(act); Triple(tn.bg, tn.fg, tn.glyph)
    } else if (item.kind == "pet_away") {
        Triple(if (e.isDark) Color(0xFF4A2A44) else Color(0xFFFBE3EA), if (e.isDark) Color(0xFFF28BA8) else Color(0xFFD9547E), PetGlyph.RUN)
    } else {
        Triple(if (e.isDark) Color(0xFF1F3A2B) else Color(0xFFE1F1E8), if (e.isDark) Color(0xFF8CC4A0) else Color(0xFF2E6B48), PetGlyph.SPARK)
    }
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        if (!first) HorizontalDivider(color = scheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(15.dp)).background(bg), contentAlignment = Alignment.Center) { PetGlyphIcon(glyph, 22.dp, fg) }
            Column(Modifier.weight(1f)) {
                Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(ago, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Phase und Alter des Tiers, sonst nichts (kein Ausblick auf die nächste Phase: wann es wächst, soll eine Überraschung bleiben). */
@Composable
internal fun PetGrowthCard(phase: Int, ageDays: Int) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.large, color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t(R.string.pet_phase_title), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                Text(petPhaseLabel(phase), style = MaterialTheme.typography.titleLarge)
            }
            androidx.compose.material3.VerticalDivider(Modifier.padding(horizontal = 16.dp).fillMaxHeight())
            Column(Modifier.weight(1f)) {
                Text(t(R.string.pet_age_title), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                Text(petAgeText(ageDays), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
