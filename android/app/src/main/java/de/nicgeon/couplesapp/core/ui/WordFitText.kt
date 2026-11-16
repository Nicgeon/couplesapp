package de.nicgeon.couplesapp.core.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

/**
 * Ein Text in einem engen Feld (Kachel, Knopf, Segment), der nie mitten im Wort umbricht: Passt ein Wort bei großer Systemschrift nicht in die Zeile
 * („Himmelblau“, „Wiedergutmachung“), wird die Schrift schrittweise kleiner, höchstens bis [minScale]. Gezeichnet wird erst, wenn die Größe steht, damit nichts springt.
 */
@Composable
fun WordFitText(
    text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, maxLines: Int = 2,
    textAlign: TextAlign? = null, minScale: Float = 0.7f
) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var ready by remember(text, style) { mutableStateOf(false) }
    Text(
        text, color = color, maxLines = maxLines, textAlign = textAlign,
        style = if (scale < 1f) style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale) else style,
        onTextLayout = { r ->
            if (scale > minScale && (r.hasVisualOverflow || breaksInsideWord(r, text))) scale = (scale - 0.05f).coerceAtLeast(minScale)
            else ready = true
        },
        modifier = modifier.drawWithContent { if (ready) drawContent() }
    )
}

/** Endet eine Zeile mitten in einem Wort (Buchstabe vor und nach dem Umbruch)? */
internal fun breaksInsideWord(r: TextLayoutResult, text: String): Boolean =
    (0 until r.lineCount - 1).any { line -> breaksInsideWord(text, r.getLineEnd(line)) }

/** Rein, für den Test: Umbruch an [end] zerreißt ein Wort. */
internal fun breaksInsideWord(text: String, end: Int): Boolean =
    end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
