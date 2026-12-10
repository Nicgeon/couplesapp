package de.nicgeon.couplesapp.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlin.math.roundToInt

/**
 * Ein Namensschild an einem Möbel: [id] merkt sich, ob es schon weggetippt ist, [room] ist der Raum (0 Wohnzimmer, 1 Küche),
 * die Mitte steht in Entwurfskoordinaten der Szene (390 × 768).
 */
internal class RoomTagSpec(val id: String, val room: Int, val cx: Float, val cy: Float)

internal val ROOM_TAGS: List<RoomTagSpec> = listOf(
    RoomTagSpec("lamp_me", 0, 62f, 206f),
    RoomTagSpec("lamp_partner", 0, 322f, 203f),
    RoomTagSpec("plant", 0, 76f, 366f),
    RoomTagSpec("shelf", 0, 70f, 556f),
    RoomTagSpec("chair", 0, 315f, 644f),
    RoomTagSpec("piggy", 0, 92f, 756f),
    RoomTagSpec("frame", 0, 325f, 324f),
    RoomTagSpec("bird", 0, 290f, 231f),
    RoomTagSpec("calendar", 0, 337f, 447f),
    RoomTagSpec("backpack", 0, 121f, 618f),
    RoomTagSpec("candle", 0, 157f, 368f),
    RoomTagSpec("fridge", 1, 66f, 556f),
    RoomTagSpec("jar", 1, 359f, 492f),
    RoomTagSpec("board", 1, 338f, 404f),
    RoomTagSpec("thanks", 1, 280f, 486f),
    RoomTagSpec("games", 1, 118f, 612f),
    RoomTagSpec("table", 1, 262f, 612f)
)

/** Alle Kennungen: so viele Schilder gibt es, so viele können in Konto > Darstellung ausgeblendet sein. */
internal val ROOM_TAG_IDS: Set<String> = ROOM_TAGS.map { it.id }.toSet()

/** Wie viele der Schilder schon weg sind (nur echte Kennungen zählen, ältere oder fremde Einträge nicht). */
internal fun hiddenTagCount(seen: Set<String>): Int = seen.count { it in ROOM_TAG_IDS }

/** Die Schilder, die gerade zu sehen sind: alle, solange der Schalter an ist, minus die schon benutzten; sonst keins. */
internal fun visibleTags(enabled: Boolean, seen: Set<String>): Set<String> = if (enabled) ROOM_TAG_IDS - seen else emptySet()

/** Der Text eines Schilds; beim Partner steht sein Name dabei (gekürzt, damit das Schild neben der Lampe Platz hat). */
internal fun roomTagText(id: String, partnerName: String): String = when (id) {
    "lamp_me" -> t(R.string.tag_mood_me)
    "lamp_partner" -> t(R.string.tag_mood_partner, partnerName.trim().substringBefore(' ').take(12))
    "plant" -> t(R.string.tag_streak)
    "shelf" -> t(R.string.tag_quiz)
    "chair" -> t(R.string.tag_pet)
    "piggy" -> t(R.string.tag_points)
    "frame" -> t(R.string.tag_memories)
    "bird" -> t(R.string.tag_review)
    "calendar" -> t(R.string.tag_countdown)
    "backpack" -> t(R.string.tag_adventure)
    "candle" -> t(R.string.tag_offline)
    "thanks" -> t(R.string.tag_thanks)
    "fridge" -> t(R.string.tag_daily)
    "jar" -> t(R.string.tag_lists)
    "board" -> t(R.string.tag_board)
    "games" -> t(R.string.tag_games)
    "table" -> t(R.string.tag_vouchers)
    else -> ""
}

/**
 * Die Namensschilder eines Raums als roher Text mit hellem (im Dunkeln dunklem) Saum, ohne Rahmen und ohne Bewegung. Sie sind für den Bildschirmleser
 * unsichtbar (die Möbel tragen ihre Beschreibung schon) und wirken beim Tippen wie das Möbel: [actions] bildet die Kennung auf dessen Tippen ab.
 * [ids] nennt die Schilder, die dieser Raum gerade zeigen darf (zum Beispiel ohne Kalender, solange es keinen gibt).
 */
@Composable
internal fun RoomTags(
    room: Int, visible: Set<String>, partnerName: String, s: Float, originX: Float, originY: Float,
    actions: Map<String, () -> Unit>, ids: Set<String> = ROOM_TAG_IDS
) {
    ROOM_TAGS.filter { it.room == room && it.id in visible && it.id in ids }.forEach { spec ->
        RoomTag(roomTagText(spec.id, partnerName), spec.cx, spec.cy, s, originX, originY, actions[spec.id] ?: {})
    }
}

@Composable
private fun RoomTag(text: String, cx: Float, cy: Float, s: Float, originX: Float, originY: Float, onClick: () -> Unit) {
    val dark = CouplesTheme.extras.isDark
    val ink = if (dark) Color(0xFFD9CCFF) else Color(0xFF4B2F94)
    val halo = if (dark) Color(0xFF1A1230) else Color.White
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.1.sp)
    // Zwei Schichten mit eigener Farbe: der Saum ist der Text in Saumfarbe, mehrfach leicht versetzt unter den Text gelegt
    val inkLayout = remember(text, style, ink) { measurer.measure(text, style.copy(color = ink)) }
    val haloLayout = remember(text, style, halo) { measurer.measure(text, style.copy(color = halo)) }
    val density = LocalDensity.current
    val padX = with(density) { 6.dp.toPx() }
    val padY = with(density) { 4.dp.toPx() }
    val boxW = inkLayout.size.width + 2 * padX
    val boxH = inkLayout.size.height + 2 * padY
    val left = originX + cx * s - boxW / 2f
    val top = originY + cy * s - boxH / 2f
    val interaction = remember { MutableInteractionSource() }
    Canvas(
        Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(with(density) { DpSize(boxW.toDp(), boxH.toDp()) })
            .clearAndSetSemantics { }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        val at = Offset(padX, padY)
        val r = 1.5.dp.toPx()
        val d = r * 0.7f
        listOf(r to 0f, -r to 0f, 0f to r, 0f to -r, d to d, -d to d, d to -d, -d to -d).forEach { (dx, dy) ->
            drawText(haloLayout, topLeft = Offset(at.x + dx, at.y + dy))
        }
        drawText(inkLayout, topLeft = at)
    }
}
