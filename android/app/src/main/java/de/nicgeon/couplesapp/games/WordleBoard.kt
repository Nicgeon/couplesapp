package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.delay
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.remember
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Die Farben der Rückmeldung; zusätzlich steht ein Zeichen in der Kachel, damit sie auch ohne Farben lesbar ist. */
internal val WORDLE_GREEN = Color(0xFF3E8E5A)
internal val WORDLE_AMBER = Color(0xFFD9A21B)
/** Schrift auf Gelb: Weiß ist dort zu schwach (unter 3 : 1), dunkles Violett trägt mit über 7 : 1. */
internal val WORDLE_ON_AMBER = Color(0xFF241A4D)

/**
 * Wörter-Duell: beide raten dasselbe Wort aus fünf Buchstaben, abwechselnd, jeder höchstens sechsmal. Getippt wird wie im Original direkt im Feld:
 * die Buchstaben erscheinen in der aktuellen Zeile, darunter steht eine Bildschirmtastatur, deren Tasten die bekannten Farben tragen. Tippen geht auch,
 * solange die andere Person dran ist (so liegt das Wort schon bereit); abschicken kann man erst, wenn man dran ist.
 */
@Composable
internal fun WordleBoard(c: GameCtx, initialText: String = "") {
    val scheme = MaterialTheme.colorScheme
    val length = c.state.int("length") ?: 5
    val maxGuesses = c.state.int("maxGuesses") ?: 6
    val lang = c.state.str("lang") ?: "de"
    val mine = c.state.objs("mine").map { WordleGuess(it.str("w").orEmpty(), it.str("f").orEmpty()) }
    val theirs = c.state.objs("theirs").map { WordleGuess(it.str("w").orEmpty(), it.str("f").orEmpty()) }
    val target = c.state.str("target")
    val playing = c.game.isActive && mine.size < maxGuesses
    var text by rememberSaveable { mutableStateOf(initialText) }
    var hint by remember { mutableStateOf<Int?>(null) }
    val states = remember(mine) { WordleKeys.states(mine) }

    // Ist der Tipp angekommen, wird die Zeile leer; bis dahin bleiben die Buchstaben stehen (scheitert der Tipp, kann man ihn ändern)
    var seen by remember { mutableStateOf(mine.size) }
    LaunchedEffect(mine.size) { if (mine.size != seen) { text = ""; seen = mine.size } }
    // Im Bild, in dem der Tipp ankommt, steht der Text noch im Feld: nicht gleich noch einmal in die nächste Zeile schreiben
    val typedText = if (mine.size != seen) "" else text

    fun enter() {
        when {
            c.busy -> Unit
            text.length < length -> { hint = R.string.games_wordle_short; c.haptics.reject() }
            !c.myTurn -> { hint = R.string.games_wordle_wait; c.haptics.reject() }
            else -> { c.send(move("word" to text)); hint = null }
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (c.game.isFinished) ResultSeal(c, GameKind.WORDLE, sub = target?.let { t(R.string.games_wordle_target, it) })
        GameCardFrame(GameKind.WORDLE, padding = PaddingValues(horizontal = 12.dp, vertical = 26.dp)) {
            Text(t(R.string.games_wordle_hint, length, maxGuesses), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 14.dp))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.widthIn(max = 312.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                for (row in 0 until maxGuesses) {
                    val g = mine.getOrNull(row)
                    val typing = playing && row == mine.size
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        for (col in 0 until length) {
                            // Eine Stelle für getippt und abgeschickt: so dreht sich das Feld beim Abschicken um, statt neu zu erscheinen
                            val letter = if (typing) typedText.getOrNull(col) else g?.word?.getOrNull(col)
                            val feedback = if (typing) null else g?.feedback?.getOrNull(col)
                            WordleTile(letter, feedback, Modifier.weight(1f), typed = typing && letter != null, flipDelay = col * 130)
                        }
                    }
                }
            }
        }
        // Eine Zeile für Hinweise, damit das Feld nicht springt, wenn einer erscheint
        Text(
            hint?.let { id -> t(id, c.partnerName) }.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = scheme.error, textAlign = TextAlign.Center,
            modifier = Modifier.heightIn(min = 20.dp)
        )
        if (playing) {
            WordleKeyboard(
                lang = lang, states = states,
                onLetter = { letter -> text = WordleKeys.type(text, letter, length); hint = null; c.haptics.tick() },
                onErase = { text = WordleKeys.erase(text); hint = null; c.haptics.tick() },
                onEnter = ::enter
            )
        }
        // Die Tipps des Gegners nur als Farben (die Wörter würden beim Raten helfen)
        if (theirs.isNotEmpty()) {
            Text(t(R.string.games_wordle_theirs, c.partnerName, theirs.size), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics { contentDescription = t(R.string.games_wordle_theirs_cd, c.partnerName, theirs.size) }) {
                theirs.forEach { g ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.clearAndSetSemantics { }) {
                        g.feedback.forEach { f -> Box(Modifier.size(20.dp).background(feedbackColor(f), RoundedCornerShape(5.dp))) }
                    }
                }
            }
        }
    }
}

/**
 * Die Bildschirmtastatur: drei Reihen Buchstaben, darunter links „Raten“ und rechts Löschen. Jede Taste trägt die beste bekannte Farbe ihres Buchstabens.
 * Die Tasten sind schmal (zehn oder elf nebeneinander), aber 56 dp hoch, und die Tippfläche schließt lückenlos an die nächste an.
 */
@Composable
internal fun WordleKeyboard(lang: String, states: Map<Char, Char>, onLetter: (Char) -> Unit, onErase: () -> Unit, onEnter: () -> Unit) {
    val rows = WordleKeys.rows(lang)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        rows.forEachIndexed { index, letters ->
            Row(Modifier.fillMaxWidth()) {
                if (index == rows.lastIndex) WordleKey(Modifier.weight(1.6f), t(R.string.games_wordle_guess), null, null, t(R.string.games_wordle_guess), onEnter)
                letters.forEach { letter ->
                    val state = states[letter]
                    val description = if (state == null) t(R.string.games_wordle_key_cd, letter.toString())
                    else t(R.string.games_wordle_key_state_cd, letter.toString(), t(when (state) { 'c' -> R.string.games_wordle_right; 'p' -> R.string.games_wordle_elsewhere; else -> R.string.games_wordle_absent }))
                    WordleKey(Modifier.weight(1f), letter.toString(), null, state, description) { onLetter(letter) }
                }
                if (index == rows.lastIndex) WordleKey(Modifier.weight(1.6f), null, Icons.AutoMirrored.Filled.Backspace, null, t(R.string.games_wordle_erase), onErase)
            }
        }
    }
}

@Composable
private fun WordleKey(modifier: Modifier, label: String?, icon: ImageVector?, state: Char?, description: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bg = when (state) { 'c' -> WORDLE_GREEN; 'p' -> WORDLE_AMBER; 'a' -> scheme.outline; else -> lerp(scheme.surface, GameKind.WORDLE.tone.ink(CouplesTheme.extras.isDark), 0.18f) }
    val fg = when (state) { 'c', 'a' -> Color.White; 'p' -> WORDLE_ON_AMBER; else -> scheme.onSurface }
    // Die Tippfläche ist die ganze Zelle (56 dp hoch, ohne Lücke zur Nachbartaste); die sichtbare Taste sitzt mit etwas Rand darin
    Box(
        modifier.height(56.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description }.padding(horizontal = 2.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().background(bg, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            else Text(label.orEmpty(), color = fg, fontSize = if (label != null && label.length > 1) 12.sp else 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun feedbackColor(f: Char): Color = when (f) { 'c' -> WORDLE_GREEN; 'p' -> WORDLE_AMBER; else -> MaterialTheme.colorScheme.outline }

/** Eine Kachel. Kommt die Rückmeldung nachträglich dazu (Tipp abgeschickt), dreht sie sich nach [flipDelay] ms um: erst zur Kante, dann mit Farbe wieder auf. */
@Composable
private fun WordleTile(letter: Char?, feedback: Char?, modifier: Modifier, typed: Boolean = false, flipDelay: Int = 0) {
    val scheme = MaterialTheme.colorScheme
    val reduce = reduceMotion()
    var shown by remember { mutableStateOf(feedback) }
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(feedback) {
        if (feedback == shown) return@LaunchedEffect
        if (feedback == null || reduce) { shown = feedback; return@LaunchedEffect }
        delay(flipDelay.toLong())
        rotation.animateTo(90f, tween(150, easing = FastOutLinearInEasing))
        shown = feedback
        rotation.snapTo(-90f)
        rotation.animateTo(0f, tween(180, easing = LinearOutSlowInEasing))
    }
    val filled = shown != null && letter != null
    val bg = if (filled) feedbackColor(shown!!) else scheme.surface
    val fg = when { filled && shown == 'p' -> WORDLE_ON_AMBER; filled -> Color.White; else -> scheme.onSurface }
    val mark = when (shown) { 'c' -> "\u2713"; 'p' -> "~"; else -> "" }
    val tone = GameKind.WORDLE.tone.cardColors()
    // Ein getippter, noch nicht abgeschickter Buchstabe bekommt einen kräftigen Rand in der Farbe des Spiels
    val border = if (filled) bg else if (typed) tone.edge else lerp(scheme.surface, tone.edge, 0.35f)
    Surface(
        shape = RoundedCornerShape(12.dp), color = bg, border = BorderStroke(if (typed) 2.5.dp else 1.5.dp, border),
        modifier = modifier.aspectRatio(1f).graphicsLayer { rotationX = rotation.value; cameraDistance = 12f * density }.semantics {
            contentDescription = when {
                filled -> t(R.string.games_wordle_tile_cd, letter.toString(), t(when (shown) { 'c' -> R.string.games_wordle_right; 'p' -> R.string.games_wordle_elsewhere; else -> R.string.games_wordle_absent }))
                typed -> t(R.string.games_wordle_tile_typed_cd, letter.toString())
                else -> t(R.string.games_wordle_tile_empty)
            }
        }
    ) {
        Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
            Text(letter?.toString().orEmpty(), color = fg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            if (mark.isNotEmpty()) Text(mark, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(end = 5.dp, top = 2.dp))
        }
    }
}
