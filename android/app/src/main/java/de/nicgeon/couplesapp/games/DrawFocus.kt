package de.nicgeon.couplesapp.games

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

private val DRAW_TONE = LogoTone.HONEY

/**
 * Zeichnen im Fokus-Modus: kein Rahmen, keine Zuganzeige, keine Navigationsleiste. Oben das Wort und „Fertig“, darunter das Blatt über die ganze Breite,
 * die Farben in zwei Reihen und die Werkzeuge. Zurück fragt nur, wenn schon etwas gemalt ist. Das Bild liegt in `rememberSaveable` und überlebt eine Drehung.
 */
@Composable
internal fun DrawFocusScreen(c: GameCtx, onBack: () -> Unit, notice: String = "", scroll: Boolean = true) {
    val word = c.state.str("word").orEmpty()
    val round = c.state.int("round") ?: 0
    var pixels by rememberSaveable(c.game.id, round) { mutableStateOf(PixelArt.blank()) }
    var color by rememberSaveable { mutableStateOf('1') }
    var tool by rememberSaveable { mutableStateOf(DrawTool.BRUSH.name) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val ink = PixelArt.hasInk(pixels)
    BackHandler(enabled = ink) { confirmLeave = true }

    DrawFocusContent(
        word = word, round = minOf(round + 1, c.state.int("rounds") ?: 4), rounds = c.state.int("rounds") ?: 4, partnerName = c.partnerName,
        pixels = pixels, color = color, tool = DrawTool.valueOf(tool), enabled = c.myTurn, canFinish = c.myTurn && PixelArt.isValid(pixels), notice = notice, scroll = scroll,
        onPaint = { index -> pixels = applyTool(DrawTool.valueOf(tool), pixels, index, color) },
        onColor = { color = it; if (DrawTool.valueOf(tool) == DrawTool.ERASER) tool = DrawTool.BRUSH.name },
        onTool = { tool = it.name },
        onClear = { if (PixelArt.painted(pixels) >= CLEAR_CONFIRM_FROM) confirmClear = true else pixels = PixelArt.blank() },
        onFinish = { c.send(move("type" to "draw", "pixels" to pixels)) },
        onBack = { if (ink) confirmLeave = true else onBack() }
    )
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(t(R.string.games_draw_discard_title)) },
            text = { Text(t(R.string.games_draw_discard_text)) },
            confirmButton = { TextButton(onClick = { confirmLeave = false; onBack() }) { Text(t(R.string.games_draw_discard)) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(t(R.string.games_draw_keep)) } }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(t(R.string.games_draw_clear_title)) },
            text = { Text(t(R.string.games_draw_clear_text)) },
            confirmButton = { TextButton(onClick = { pixels = PixelArt.blank(); confirmClear = false }) { Text(t(R.string.games_draw_clear_all)) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

/** Ab so vielen bemalten Pixeln fragt „Alles löschen“ nach (ein paar Striche sind schnell neu gemacht). */
private const val CLEAR_CONFIRM_FROM = 30

/** Der Inhalt des Fokus-Modus ohne eigenen Zustand (für den Render-Prüfstand). */
@Composable
internal fun DrawFocusContent(
    word: String, round: Int, rounds: Int, partnerName: String, pixels: String, color: Char, tool: DrawTool, enabled: Boolean, canFinish: Boolean, notice: String, scroll: Boolean = true,
    onPaint: (Int) -> Unit, onColor: (Char) -> Unit, onTool: (DrawTool) -> Unit, onClear: () -> Unit, onFinish: () -> Unit, onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val colors = DRAW_TONE.cardColors()
    Column(
        Modifier.fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal = if (scroll) 16.dp else 0.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading(); contentDescription = t(R.string.games_draw_your_word, word) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t(R.string.games_draw_your_word_label), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                Text(word, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, lineHeight = 30.sp, textAlign = TextAlign.Center)
            }
            ToneButton(t(R.string.games_draw_done), DRAW_TONE, icon = Icons.Filled.Check, enabled = canFinish, minHeight = 48.dp, onClick = onFinish)
        }
        if (notice.isNotEmpty()) {
            Surface(shape = MaterialTheme.shapes.medium, color = scheme.errorContainer) {
                Text(notice, style = MaterialTheme.typography.bodyMedium, color = scheme.onErrorContainer, modifier = Modifier.fillMaxWidth().padding(14.dp))
            }
        }
        // Das Blatt: dicker Rand in der Farbe des Spiels, die Fläche reicht fast an die Bildschirmränder
        val frame = RoundedCornerShape(18.dp)
        Box(Modifier.fillMaxWidth().clip(frame).border(3.dp, colors.edge, frame)) {
            PixelGrid(
                pixels, Modifier.fillMaxWidth(), editable = enabled, description = t(R.string.games_draw_canvas_cd), outline = false,
                dragPaints = tool != DrawTool.FILL, onPaint = onPaint
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            ToneChip(t(R.string.games_draw_round, round, rounds), DRAW_TONE, filled = false)
            Text(
                t(R.string.games_draw_next_guesser, partnerName), color = scheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.background(scheme.surfaceVariant, CircleShape).padding(horizontal = 14.dp, vertical = 3.dp)
            )
        }
        Palette(color = color, tool = tool, onColor = onColor)
        Tools(tool = tool, onTool = onTool, onClear = onClear)
    }
}

/** Zwölf runde Farbfelder in zwei Reihen; die gewählte trägt einen Ring in der Farbe des Spiels. */
@Composable
private fun Palette(color: Char, tool: DrawTool, onColor: (Char) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val edge = DRAW_TONE.cardColors().edge
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FOCUS_PALETTE.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { ch ->
                    val selected = ch == color && tool != DrawTool.ERASER
                    val swatch = PixelArt.colorOf(ch)
                    Box(
                        Modifier.size(44.dp)
                            .then(if (selected) Modifier.drawBehind { drawCircle(edge, radius = size.minDimension / 2f + 4.5.dp.toPx(), style = Stroke(3.dp.toPx())) } else Modifier)
                            .clip(CircleShape).background(swatch).border(1.5.dp, lerp(scheme.onSurfaceVariant, swatch, 0.35f), CircleShape)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { onColor(ch) })
                            .semantics { contentDescription = t(R.string.games_draw_color, PixelArt.DIGITS.indexOf(ch)) }
                    )
                }
            }
        }
    }
}

/** Pinsel, Radierer, Füllen und „Alles löschen“, je 48 dp. */
@Composable
private fun Tools(tool: DrawTool, onTool: (DrawTool) -> Unit, onClear: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
        ToolButton(Icons.Filled.Brush, t(R.string.games_draw_tool_brush), tool == DrawTool.BRUSH) { onTool(DrawTool.BRUSH) }
        ToolButton(eraserIcon, t(R.string.games_draw_tool_eraser), tool == DrawTool.ERASER) { onTool(DrawTool.ERASER) }
        ToolButton(Icons.Filled.FormatColorFill, t(R.string.games_draw_tool_fill), tool == DrawTool.FILL) { onTool(DrawTool.FILL) }
        ToolButton(Icons.Filled.Delete, t(R.string.games_draw_clear_all), false, onClick = onClear)
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val colors = DRAW_TONE.cardColors()
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(48.dp).clip(shape).background(if (selected) colors.edge else scheme.surface, shape)
            .border(2.dp, if (selected) colors.edge else scheme.outlineVariant, shape)
            .selectable(selected = selected, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) colors.ink else scheme.onSurface, modifier = Modifier.size(24.dp))
    }
}

/** Das Radiergummi-Symbol (Material hat es nur in den Symbolen, nicht in den Icons). */
private val eraserIcon: ImageVector by lazy {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).addPath(
        pathData = PathParser().parsePathString(
            "M15.14 3c-.51 0-1.02.2-1.41.59L2.59 14.73c-.78.77-.78 2.04 0 2.83L5.03 20h7.66l8.72-8.72c.79-.78.79-2.05 0-2.83l-4.85-4.86c-.39-.39-.9-.59-1.42-.59zM6.47 20l-3.2-3.2 6.18-6.18 4.01 4.01L9.4 20H6.47z"
        ).toNodes(),
        fill = SolidColor(Color.Black)
    ).build()
}
