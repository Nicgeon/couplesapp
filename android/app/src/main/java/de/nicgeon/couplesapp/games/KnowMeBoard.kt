package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

/**
 * Wer kennt wen besser? in Raterunden: Eine Person beantwortet drei Fragen für sich (die andere sieht nichts), die andere rät Frage für Frage und sieht nach jedem
 * Tipp die Auflösung. Danach tauschen die Rollen. Der Server hält den Stand und die Regeln; hier steht nur, was zum Antworten und Raten gezeigt wird.
 */
@Composable
internal fun KnowMeBoard(c: GameCtx, preset: String = "", reveal: Int? = null, switchSeenAtStart: Boolean = false) {
    val v = remember(c.state) { knowView(c.state) }
    if (v == null) { KnowLegacy(c); return }
    val seat = c.seat
    var revealing by remember { mutableStateOf(reveal) }
    var switchSeen by rememberSaveable(c.game.id) { mutableStateOf(switchSeenAtStart) }
    // Ist mein Tipp neu angekommen, bleibt seine Auflösung stehen, bis ich weiter tippe
    val myGuessed = (0 until v.qs.size).filter { v.guesser(it) == seat && v.guessed.getOrNull(it) == true }
    var seenCount by remember { mutableIntStateOf(myGuessed.size) }
    LaunchedEffect(myGuessed.size) {
        if (myGuessed.size > seenCount) revealing = myGuessed.max()
        seenCount = myGuessed.size
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when (val stage = knowStage(v, seat, revealing, switchSeen)) {
            is KnowStage.Answer -> KnowAnswer(c, v, stage.from, preset)
            is KnowStage.Guess -> KnowGuess(c, v, stage.q, preset)
            is KnowStage.Reveal -> KnowReveal(c, v, stage.q) { revealing = null }
            KnowStage.Switch -> KnowSwitch(c, v) { switchSeen = true }
            KnowStage.WaitAnswer -> KnowWait(t(R.string.games_know_wait_answer_title, c.partnerName), t(R.string.games_know_wait_answer_body, c.partnerName), null)
            KnowStage.WaitGuess -> {
                val range = (0 until v.qs.size).filter { v.answerer(it) == seat }
                KnowWait(t(R.string.games_know_wait_guess_title, c.partnerName), t(R.string.games_know_wait_guess_body, c.partnerName), t(R.string.games_know_wait_progress, range.count { v.guessed.getOrNull(it) == true }, range.size))
            }
            KnowStage.Result -> KnowResult(c, v)
        }
    }
}

// ------------------------------------------------------------------ Bausteine

private val KNOW_TONE = LogoTone.PLUM

/** Eine Karte in Pflaume mit dem Inhalt untereinander (Frage, Antworten, Auflösung). */
@Composable
private fun KnowCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    GameCardFrame(GameKind.KNOWME, modifier = modifier, padding = PaddingValues(start = 16.dp, end = 16.dp, top = 36.dp, bottom = 34.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

/** „Frage 2 von 3“ mit drei Balken: die schon erledigten in der Hauptfarbe. */
@Composable
private fun KnowProgress(step: Int, total: Int) {
    val scheme = MaterialTheme.colorScheme
    val tone = KNOW_TONE.cardColors()
    Column(
        Modifier.semantics(mergeDescendants = true) { contentDescription = t(R.string.games_know_progress, step, total) },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(t(R.string.games_know_progress, step, total), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i -> Box(Modifier.weight(1f).height(7.dp).background(if (i < step) tone.edge else lerp(scheme.surface, tone.edge, 0.25f), CircleShape)) }
        }
    }
}

@Composable
private fun KnowQuestionText(title: String, hint: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// Farben für „knapp daneben“, in beiden Themen mit gutem Kontrast zur Schrift
private val NearInkLight = Color(0xFF5B3D00); private val NearInkDark = Color(0xFFF4DFAE)
private val NearEdgeLight = Color(0xFFC48A0C); private val NearEdgeDark = Color(0xFFE8B84A)
private val NearFillLight = Color(0xFFFBEFD2); private val NearFillDark = Color(0xFF4A3A14)

private enum class KnowVerdict { FULL, NEAR, MISS }

private fun verdictOf(points: Int?) = when (points) { KNOW_FULL -> KnowVerdict.FULL; KNOW_NEAR -> KnowVerdict.NEAR; else -> KnowVerdict.MISS }

@Composable
private fun verdictEdge(v: KnowVerdict): Color = when (v) {
    KnowVerdict.FULL -> CouplesTheme.extras.sage
    KnowVerdict.NEAR -> if (CouplesTheme.extras.isDark) NearEdgeDark else NearEdgeLight
    KnowVerdict.MISS -> MaterialTheme.colorScheme.error
}

@Composable
private fun verdictFill(v: KnowVerdict): Color {
    val scheme = MaterialTheme.colorScheme
    return when (v) {
        KnowVerdict.FULL -> lerp(scheme.surface, CouplesTheme.extras.sage, if (CouplesTheme.extras.isDark) 0.28f else 0.20f)
        KnowVerdict.NEAR -> if (CouplesTheme.extras.isDark) NearFillDark else NearFillLight
        KnowVerdict.MISS -> lerp(scheme.surface, scheme.error, if (CouplesTheme.extras.isDark) 0.22f else 0.10f)
    }
}

/** Das Zeichen vor einem Urteil: Haken, Strich oder Kreuz in einem Kreis. */
@Composable
private fun VerdictMark(v: KnowVerdict, size: Int = 26) {
    val dark = CouplesTheme.extras.isDark
    val ink = if (dark) Color(0xFF1A1230) else Color.White
    Box(Modifier.size(size.dp).background(verdictEdge(v), CircleShape), contentAlignment = Alignment.Center) {
        Icon(when (v) { KnowVerdict.FULL -> Icons.Filled.Check; KnowVerdict.NEAR -> Icons.Filled.Remove; KnowVerdict.MISS -> Icons.Filled.Close }, contentDescription = null, tint = ink, modifier = Modifier.size((size * 0.66f).dp))
    }
}

// ------------------------------------------------------------------ Eingaben

/** Eine Zeile zum Antippen (Auswahl oder Ding der Rangfolge): mindestens 52 dp hoch, ausgewählt mit kräftigem Rand. */
@Composable
private fun PickRow(label: String, selected: Boolean, enabled: Boolean, description: String, lead: @Composable (() -> Unit)? = null, tags: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tone = KNOW_TONE.cardColors()
    Surface(
        shape = RoundedCornerShape(18.dp), color = if (selected) tone.wash else scheme.surface,
        border = BorderStroke(if (selected) 2.5.dp else 1.5.dp, if (selected) tone.edge else lerp(scheme.surface, tone.edge, 0.35f)),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            lead?.invoke()
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, modifier = Modifier.weight(1f))
            tags()
        }
    }
}

@Composable
private fun ChoiceInput(q: KnowQ, draft: String, enabled: Boolean, onChange: (String) -> Unit) {
    val picked = draft.toIntOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        q.options.forEachIndexed { i, text -> PickRow(text, picked == i, enabled, text) { onChange(i.toString()) } }
    }
}

@Composable
private fun GaugeInput(q: KnowQ, draft: String, enabled: Boolean, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tone = KNOW_TONE.cardColors()
    val picked = draft.toIntOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in 1..KNOW_GAUGE_MAX) {
                val on = picked == k
                Surface(
                    shape = RoundedCornerShape(14.dp), color = if (on) tone.edge else scheme.surface, border = BorderStroke(if (on) 2.5.dp else 1.5.dp, if (on) tone.edge else lerp(scheme.surface, tone.edge, 0.35f)),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        .selectable(selected = on, enabled = enabled, role = Role.RadioButton, onClick = { onChange(k.toString()) })
                        .semantics { contentDescription = t(R.string.games_know_gauge_cd, k) + (q.ends.getOrNull(if (k == 1) 0 else if (k == KNOW_GAUGE_MAX) 1 else -1)?.let { ", $it" } ?: "") }
                ) { Box(contentAlignment = Alignment.Center) { Text(k.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = if (on) tone.ink else scheme.onSurface) } }
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(q.ends.getOrNull(0).orEmpty(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            Text(q.ends.getOrNull(1).orEmpty(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

/** Rangfolge: Man tippt die Dinge der Reihe nach an; die Nummer zeigt den Platz. Ein zweiter Tipp nimmt das Ding (und alles danach) wieder heraus. */
@Composable
private fun RankInput(q: KnowQ, draft: String, enabled: Boolean, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tone = KNOW_TONE.cardColors()
    val order = rankDraft(draft)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Zeigt, was als Nächstes dran ist: Ohne diese Zeile ist nicht klar, dass die Reihenfolge durch das Antippen entsteht
        Text(
            if (order.size < q.options.size) t(R.string.games_know_rank_next, order.size + 1, q.options.size) else t(R.string.games_know_rank_complete),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tone.edge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        q.options.forEachIndexed { i, text ->
            val place = order.indexOf(i).takeIf { it >= 0 }?.plus(1)
            val desc = if (place != null) t(R.string.games_know_rank_item_cd, text, place) else t(R.string.games_know_rank_item_open_cd, text)
            PickRow(text, place != null, enabled, desc, lead = {
                Box(Modifier.size(34.dp).background(if (place != null) tone.edge else scheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                    if (place != null) Text(place.toString(), color = tone.ink, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                }
            }) { onChange(rankTap(order, i).joinToString(",")) }
        }
        if (order.isNotEmpty() && enabled) TextButton(onClick = { onChange("") }, modifier = Modifier.heightIn(min = 48.dp)) { Text(t(R.string.games_know_rank_reset)) }
    }
}

@Composable
private fun KnowInput(q: KnowQ, draft: String, enabled: Boolean, onChange: (String) -> Unit) = when (q.kind) {
    KnowKind.CHOICE -> ChoiceInput(q, draft, enabled, onChange)
    KnowKind.GAUGE -> GaugeInput(q, draft, enabled, onChange)
    KnowKind.RANK -> RankInput(q, draft, enabled, onChange)
}

// ------------------------------------------------------------------ Antworten und Raten

@Composable
private fun KnowAnswer(c: GameCtx, v: KnowView, from: Int, preset: String) {
    var drafts by rememberSaveable(c.game.id, from) { mutableStateOf(List(KNOW_ROUND) { if (it == 0) preset else "" }) }
    var step by rememberSaveable(c.game.id, from) { mutableIntStateOf(0) }
    val q = v.qs.getOrNull(from + step) ?: return
    val value = draftValue(q.kind, q.options.size, drafts[step])
    val last = step == KNOW_ROUND - 1
    KnowCard {
        KnowProgress(step + 1, KNOW_ROUND)
        val hint = t(R.string.games_know_hint_answer, c.partnerName) + if (q.kind == KnowKind.RANK) " " + t(R.string.games_know_rank_answer_hint) else ""
        KnowQuestionText(q.self, hint)
        KnowInput(q, drafts[step], c.myTurn) { x -> drafts = drafts.toMutableList().also { it[step] = x } }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (step > 0) GhostButton(t(R.string.games_know_back), minHeight = 56.dp) { step -= 1 }
        ToneButton(
            if (last) t(R.string.games_know_submit_answers) else t(R.string.games_know_next), KNOW_TONE, Modifier.weight(1f),
            enabled = value != null && c.myTurn && (!last || (0 until KNOW_ROUND).all { draftValue(v.qs[from + it].kind, v.qs[from + it].options.size, drafts[it]) != null }), minHeight = 56.dp
        ) {
            if (!last) step += 1
            else c.send(move("type" to "answer", "values" to List<JsonElement>(KNOW_ROUND) { i -> draftValue(v.qs[from + i].kind, v.qs[from + i].options.size, drafts[i])!! }))
        }
    }
}

@Composable
private fun KnowGuess(c: GameCtx, v: KnowView, q: Int, preset: String) {
    val question = v.qs.getOrNull(q) ?: return
    var draft by rememberSaveable(c.game.id, q) { mutableStateOf(preset) }
    val value = draftValue(question.kind, question.options.size, draft)
    KnowCard {
        KnowProgress(q % KNOW_ROUND + 1, KNOW_ROUND)
        KnowQuestionText(question.aboutOther(c.partnerName), if (question.kind == KnowKind.RANK) t(R.string.games_know_rank_guess_hint, c.partnerName) else t(R.string.games_know_hint_guess, c.partnerName))
        KnowInput(question, draft, c.myTurn) { draft = it }
    }
    ToneButton(t(R.string.games_know_submit_guess), KNOW_TONE, Modifier.fillMaxWidth(), enabled = value != null && c.myTurn, minHeight = 56.dp) {
        value?.let { c.send(move("type" to "guess", "q" to q, "value" to it)) }
    }
}

// ------------------------------------------------------------------ Auflösung

@Composable
private fun Tag(text: String, color: Color) {
    val ink = if (CouplesTheme.extras.isDark) Color(0xFF1A1230) else Color.White
    Surface(shape = CircleShape, color = color) { Text(text, color = ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)) }
}

@Composable
private fun KnowReveal(c: GameCtx, v: KnowView, q: Int, onNext: () -> Unit) {
    val question = v.qs[q]
    val verdict = verdictOf(v.pts.getOrNull(q))
    val answer = v.ans.getOrNull(q); val guess = v.guess.getOrNull(q)
    val points = v.pts.getOrNull(q) ?: 0
    val title = when (verdict) { KnowVerdict.FULL -> t(R.string.games_know_verdict_full); KnowVerdict.NEAR -> t(R.string.games_know_verdict_near); KnowVerdict.MISS -> t(R.string.games_know_verdict_miss) }
    val sub = tPlural(R.plurals.games_know_points, points) + if (verdict == KnowVerdict.NEAR) ": " + t(if (question.kind == KnowKind.GAUGE) R.string.games_know_near_gauge else R.string.games_know_near_rank) else ""
    KnowCard {
        KnowProgress(q % KNOW_ROUND + 1, KNOW_ROUND)
        Text(question.aboutOther(c.partnerName), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Surface(
            shape = RoundedCornerShape(18.dp), color = verdictFill(verdict), border = BorderStroke(1.5.dp, verdictEdge(verdict)),
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VerdictMark(verdict)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(sub, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        RevealBody(question, answer, guess, c.partnerName, verdict)
    }
    ToneButton(t(R.string.games_know_next), KNOW_TONE, Modifier.fillMaxWidth(), minHeight = 56.dp, onClick = onNext)
}

/** Die Auflösung je Fragetyp: bei Auswahl beide Antworten markiert, beim Regler beide Stufen, bei der Rangfolge die richtige Reihenfolge mit meinem Platz daneben. */
@Composable
private fun RevealBody(q: KnowQ, answer: JsonElement?, guess: JsonElement?, partnerName: String, verdict: KnowVerdict) {
    val scheme = MaterialTheme.colorScheme
    val sage = CouplesTheme.extras.sage
    when (q.kind) {
        KnowKind.CHOICE -> {
            val a = answer?.asInt(); val g = guess?.asInt()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                q.options.forEachIndexed { i, text ->
                    val isAnswer = i == a; val isGuess = i == g
                    val state = when { isAnswer -> KnowVerdict.FULL; isGuess -> KnowVerdict.MISS; else -> null }
                    Surface(
                        shape = RoundedCornerShape(16.dp), color = state?.let { verdictFill(it) } ?: scheme.surface,
                        border = BorderStroke(if (state != null) 2.dp else 1.5.dp, state?.let { verdictEdge(it) } ?: scheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {
                            contentDescription = text + (if (isGuess) ", " + t(R.string.games_know_tag_guess) else "") + (if (isAnswer) ", " + t(R.string.games_know_tag_answer, partnerName) else "")
                        }
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (isGuess) Tag(t(R.string.games_know_tag_guess), if (isAnswer) sage else scheme.error)
                            if (isAnswer && !isGuess) Tag(t(R.string.games_know_tag_answer, partnerName), sage)
                        }
                    }
                }
            }
        }
        KnowKind.GAUGE -> {
            val a = answer?.asInt(); val g = guess?.asInt()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in 1..KNOW_GAUGE_MAX) {
                        val isAnswer = k == a; val isGuess = k == g
                        val state = when { isAnswer -> KnowVerdict.FULL; isGuess -> verdict; else -> null }
                        Surface(
                            shape = RoundedCornerShape(14.dp), color = state?.let { verdictFill(it) } ?: scheme.surface,
                            border = BorderStroke(if (state != null) 2.dp else 1.5.dp, state?.let { verdictEdge(it) } ?: scheme.outlineVariant),
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp).clearAndSetSemantics { }
                        ) { Box(contentAlignment = Alignment.Center) { Text(k.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold) } }
                    }
                }
                Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(q.ends.getOrNull(0).orEmpty(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Text(q.ends.getOrNull(1).orEmpty(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Text(t(R.string.games_know_legend_guess, g ?: 0) + "  ·  " + t(R.string.games_know_legend_answer, partnerName, a ?: 0), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        KnowKind.RANK -> {
            val order = (answer as? JsonArray)?.mapNotNull { it.asInt() }.orEmpty()
            val mine = (guess as? JsonArray)?.mapNotNull { it.asInt() }.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                order.forEachIndexed { place, item ->
                    val myPlace = mine.indexOf(item)
                    val same = myPlace == place
                    val state = if (same) KnowVerdict.FULL else KnowVerdict.MISS
                    val text = q.options.getOrNull(item).orEmpty()
                    val tag = if (same) null else t(R.string.games_know_rank_row_tag, myPlace + 1, partnerName, place + 1)
                    Surface(
                        shape = RoundedCornerShape(16.dp), color = verdictFill(state), border = BorderStroke(2.dp, verdictEdge(state)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) { contentDescription = t(R.string.games_know_rank_item_cd, text, place + 1) + (tag?.let { ", $it" } ?: "") }
                    ) {
                        Row(Modifier.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(34.dp).background(verdictEdge(state), CircleShape), contentAlignment = Alignment.Center) {
                                Text((place + 1).toString(), color = if (CouplesTheme.extras.isDark) Color(0xFF1A1230) else Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                            }
                            Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (tag != null) Tag(tag, scheme.error)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Wechsel, Warten, Ergebnis

@Composable
private fun KnowSwitch(c: GameCtx, v: KnowView, onGo: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val score = v.myScore(c.seat)
    val max = KNOW_ROUND * KNOW_FULL
    KnowCard {
        Text(t(R.string.games_know_switch_title, score, max), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(max) { i -> Box(Modifier.weight(1f).height(10.dp).background(if (i < score) KNOW_TONE.cardColors().edge else lerp(scheme.surface, KNOW_TONE.cardColors().edge, 0.25f), CircleShape)) }
        }
        Text(t(R.string.games_know_switch_body, c.partnerName), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
    }
    ToneButton(t(R.string.games_know_switch_go, c.partnerName), KNOW_TONE, Modifier.fillMaxWidth(), enabled = !c.busy, minHeight = 56.dp, onClick = onGo)
}

@Composable
private fun KnowWait(title: String, body: String, progress: String?) {
    KnowCard {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (progress != null) Text(progress, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = KNOW_TONE.cardColors().edge)
    }
}

@Composable
private fun KnowResult(c: GameCtx, v: KnowView) {
    val scheme = MaterialTheme.colorScheme
    val mine = v.myScore(c.seat); val theirs = v.myScore(1 - c.seat)
    val max = KNOW_ROUND * KNOW_FULL
    val headline = when (knowOutcome(mine, theirs)) {
        KnowOutcome.WIN -> t(R.string.games_know_result_win, c.partnerName)
        KnowOutcome.LOSE -> t(R.string.games_know_result_lose, c.partnerName)
        KnowOutcome.DRAW -> t(R.string.games_know_result_draw)
    }
    val outcome = knowOutcome(mine, theirs)
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.TopCenter) {
        GameSeal(when (outcome) { KnowOutcome.WIN -> SealKind.WIN; KnowOutcome.LOSE -> SealKind.LOSE; KnowOutcome.DRAW -> SealKind.DRAW }, KNOW_TONE, headline)
        if (outcome == KnowOutcome.WIN) ConfettiBurst(trigger = c.game.id, modifier = Modifier.matchParentSize())
    }
    ScoreTokens(mine, theirs, c.partnerName, KNOW_TONE, modifier = Modifier.fillMaxWidth())
    Text(t(R.string.games_know_score_of, max), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Recap(c, v, t(R.string.games_know_recap_mine), c.seat, mineGuesser = true)
    Recap(c, v, t(R.string.games_know_recap_theirs, c.partnerName), 1 - c.seat, mineGuesser = false)
}

/** Eine Liste der Fragen, die [guesser] getippt hat: Urteil, Frage, Tipp und Antwort. */
@Composable
private fun Recap(c: GameCtx, v: KnowView, title: String, guesser: Int, mineGuesser: Boolean) {
    val scheme = MaterialTheme.colorScheme
    KnowCard {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        (0 until v.qs.size).filter { v.guesser(it) == guesser }.forEach { q ->
            val question = v.qs[q]
            val verdict = verdictOf(v.pts.getOrNull(q))
            val points = v.pts.getOrNull(q) ?: 0
            val text = if (mineGuesser) question.aboutOther(c.partnerName) else question.self
            val detail = t(R.string.games_know_row_detail, knowValueText(question, v.guess.getOrNull(q)), knowValueText(question, v.ans.getOrNull(q)))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = "$text. $detail. " + tPlural(R.plurals.games_know_points, points) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VerdictMark(verdict)
                Column(Modifier.weight(1f)) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Text(points.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun KnowLegacy(c: GameCtx) {
    val scheme = MaterialTheme.colorScheme
    val scores = c.state.ints("scores").takeIf { it.size == 2 }
    KnowCard {
        Text(t(R.string.games_know_legacy), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (scores != null) ScoreTokens(scores[c.seat], scores[1 - c.seat], c.partnerName, KNOW_TONE)
        else Text(t(R.string.games_know_legacy_active), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
    }
}

