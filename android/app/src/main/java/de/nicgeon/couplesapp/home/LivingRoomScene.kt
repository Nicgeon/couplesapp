package de.nicgeon.couplesapp.home

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.poseDrawable
import de.nicgeon.couplesapp.streak.PLANT_BASE_Y
import de.nicgeon.couplesapp.streak.PLANT_H
import de.nicgeon.couplesapp.streak.PLANT_W
import de.nicgeon.couplesapp.streak.drawPlant
import de.nicgeon.couplesapp.streak.plantDescription
import de.nicgeon.couplesapp.streak.plantStage
import kotlin.math.min
import kotlin.math.roundToInt
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/** Tageszeit für das Fenster in der Szene (nach der Uhrzeit des Geräts, unabhängig vom Hell/Dunkel-Theme). */
enum class TimeOfDay {
    DAY, EVENING, NIGHT;

    companion object {
        fun forHour(hour: Int): TimeOfDay = when (hour) {
            in 7..16 -> DAY
            in 17..20, 5, 6 -> EVENING
            else -> NIGHT
        }
    }
}

/** Alles, was die Szene anzeigt - die Szene selbst kennt weder Repositories noch Navigation. */
data class RoomState(
    val myMoodId: String?,
    val partnerMoodId: String?,
    val myMoodLabel: String,
    val partnerMoodLabel: String,
    val partnerName: String,
    val petSpecies: String?,
    val petName: String?,
    val petPose: PetPose,
    val timeOfDay: TimeOfDay,
    val streakDays: Int = 0,
    // 0 gesund, 1 welkt, 2 welkt stark, 3 zerfallen
    val plantWilt: Int = 0,
    // Zufälliges gemeinsames Foto für den Bilderrahmen (null = noch keins oder noch nicht geladen)
    val frameImage: androidx.compose.ui.graphics.ImageBitmap? = null,
    // Heutige Frage des Tages noch unbeantwortet: Punkt auf dem Zettel
    val dailyOpen: Boolean = false
)

/** Entwurfsmaße aus dem Designkonzept (390 x 768 dp ohne Navigationsleiste); alles wird gleichmäßig auf die Bildschirmbreite skaliert. */
private const val DESIGN_W = 390f
private const val DESIGN_H = 768f
private const val FLOOR_Y = 566f

/** Reihenfolge, in der die Streak-Sterne im Nachthimmel auftauchen (innerhalb der Scheiben, abseits von Mond und Pflanze). */
private val EXTRA_STARS: List<Pair<Float, Float>> = listOf(
    148f to 212f, 168f to 164f, 206f to 176f, 224f to 214f, 244f to 190f, 182f to 232f, 190f to 160f, 228f to 188f,
    214f to 244f, 246f to 266f, 146f to 186f, 236f to 266f, 200f to 268f, 156f to 270f, 176f to 282f, 246f to 286f,
    162f to 236f, 240f to 222f, 220f to 168f, 150f to 160f, 204f to 218f, 236f to 204f, 172f to 180f, 244f to 246f,
    196f to 242f, 160f to 192f, 224f to 276f, 188f to 188f, 240f to 160f, 212f to 286f
)

@Composable
fun LivingRoomScene(
    state: RoomState,
    onMyLamp: () -> Unit,
    onPartnerLamp: () -> Unit,
    onShelf: () -> Unit,
    onChair: () -> Unit,
    onGift: () -> Unit,
    onPlant: () -> Unit = {},
    onFrame: () -> Unit = {},
    onDaily: () -> Unit = {},
    shootingStar: Boolean = false,
    onShootingStarDone: () -> Unit = {},
    modifier: Modifier = Modifier,
    overlay: @Composable () -> Unit = {}
) {
    val extras = CouplesTheme.extras
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        // Gleichmäßig skalieren; ist der Bildschirm höher als der Entwurf, wächst die Wand nach oben, die Möbel bleiben am Boden.
        val s = min(widthPx / DESIGN_W, heightPx / DESIGN_H)
        val originX = (widthPx - DESIGN_W * s) / 2f
        val originY = heightPx - DESIGN_H * s

        val myLamp = rememberLamp(state.myMoodId, extras)
        val partnerLamp = rememberLamp(state.partnerMoodId, extras)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRoom(extras, s, originX, originY, myLamp.glow, partnerLamp.glow, state.timeOfDay, state.streakDays)
                }
        )

        // Pendelleuchten: links du, rechts der Partner
        RoomObject(6f, 104f, 112f, 110f, s, originX, originY,
            description = t(R.string.home_stimmung_du_fuehlst_dich_tippen, state.myMoodLabel),
            onClick = onMyLamp, pulseKey = state.myMoodId, lift = false
        ) { drawLamp(extras, myLamp.shade, myLamp.on) }
        RoomObject(272f, 104f, 112f, 110f, s, originX, originY,
            description = t(R.string.home_stimmung_von, state.partnerName, state.partnerMoodLabel),
            onClick = onPartnerLamp, pulseKey = state.partnerMoodId, lift = false
        ) { drawLamp(extras, partnerLamp.shade, partnerLamp.on) }

        // Regal (Quiz), Sessel mit Haustier, Beistelltisch mit Geschenk (Gutscheine)
        RoomObject(14f, 380f, 112f, 210f, s, originX, originY, description = t(R.string.common_quiz), onClick = onShelf) { drawShelf(extras) }
        RoomObject(125f, 430f, 140f, 200f, s, originX, originY,
            description = state.petName?.let { t(R.string.home_haustier, it, petMoodWord(state.petPose)) } ?: t(R.string.common_haustier),
            onClick = onChair
        ) { drawChair(extras) }
        if (state.petSpecies != null) {
            PetOnChair(state, extras, s, originX, originY)
        }
        RoomObject(276f, 470f, 108f, 170f, s, originX, originY, description = t(R.string.common_gutscheine), onClick = onGift) { drawTable(extras) }

        // Streak-Pflanze: der Topf steht auf dem Fensterbrett (Oberkante y = 300), nicht davor in der Luft
        val plantScale = 0.62f
        val plantStage = plantStage(state.streakDays)
        RoomObject(
            128f, 301f - PLANT_BASE_Y * plantScale, PLANT_W * plantScale, PLANT_H * plantScale, s, originX, originY,
            description = t(R.string.home_streak_tage_in_folge_tippen, state.streakDays, plantDescription(state.streakDays, state.plantWilt)),
            onClick = onPlant
        ) { scale(plantScale, plantScale, pivot = Offset.Zero) { drawPlant(plantStage, extras.isDark, state.plantWilt) } }

        // Bilderrahmen an der Wand rechts: nimmt das Format des Fotos an (16:9 oder 1:1), Tippen öffnet die Erinnerungen
        val frameWide = state.frameImage?.let { it.width.toFloat() / it.height >= 1.4f } ?: true
        RoomObject(
            276f, 224f, 108f, 104f, s, originX, originY,
            description = t(R.string.memories_frame_description), onClick = onFrame
        ) {
            // Mittelpunkt bleibt gleich, nur Breite und Höhe wechseln
            if (frameWide) drawPhotoFrame(extras, 0f, 18f, 108f, 66f, state.frameImage, wide = true)
            else drawPhotoFrame(extras, 12f, 9f, 84f, 84f, state.frameImage, wide = false)
        }

        // Zettel an der Wand links: Frage des Tages
        RoomObject(
            24f, 232f, 90f, 92f, s, originX, originY,
            description = if (state.dailyOpen) t(R.string.daily_note_open) else t(R.string.daily_title), onClick = onDaily
        ) { drawDailyNote(extras, state.dailyOpen) }

        if (shootingStar) ShootingStar(s, originX, originY, onShootingStarDone)

        overlay()
    }
}

private fun petMoodWord(pose: PetPose): String = when (pose) {
    PetPose.HAPPY -> t(R.string.home_gluecklich)
    PetPose.SLEEPY -> t(R.string.home_muede)
    else -> de.nicgeon.couplesapp.pet.poseLabel(pose)
}

/** Das Haustier sitzt im Sessel: dieselben Vektorgrafiken wie auf der Haustier-Seite (Farben stecken in den Grafiken). */
@Composable
private fun PetOnChair(state: RoomState, extras: CouplesExtras, s: Float, originX: Float, originY: Float) {
    val density = LocalDensity.current
    val sizeDp = with(density) { (100f * s).toDp() }
    // Chair-Ursprung (125|430); die Figur sitzt mittig auf dem Kissen, die Pfoten auf Höhe der Sitzfläche.
    val x = originX + (125f + 70f - 50f) * s
    val y = originY + (430f + 134f - 100f) * s
    Image(
        painter = painterResource(poseDrawable(state.petSpecies ?: "cat", state.petPose)),
        contentDescription = null,
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(sizeDp)
    )
}

private class LampLook(val shade: Color, val glow: Pair<Color, Float>, val on: Boolean)

/** Lampenfarbe und Wandlicht folgen der Stimmungsfamilie und gehen sanft ineinander über. */
@Composable
private fun rememberLamp(moodId: String?, extras: CouplesExtras): LampLook {
    val family = moodFamilyOf(moodId)
    val target = when {
        family == null -> extras.lampOff
        extras.isDark -> family.dark
        else -> family.light
    }
    val duration = if (LocalCouplesUi.current.reduceMotion) 0 else 700
    val shade by animateColorAsState(target, tween(duration), label = "lampShade")
    val glowAlpha by animateFloatAsState(if (family == null) 0f else extras.glowAlpha, tween(duration), label = "lampGlow")
    return LampLook(shade, shade to glowAlpha, family != null)
}

/**
 * Ein antippbarer Gegenstand: in Entwurfskoordinaten platziert, mindestens 48 dp groß, mit Bildschirmleser-Text,
 * hebt sich beim Drücken leicht an und pulsiert einmal, wenn sich [pulseKey] ändert (z. B. neue Stimmung des Partners).
 */
@Composable
private fun RoomObject(
    x: Float, y: Float, w: Float, h: Float,
    s: Float, originX: Float, originY: Float,
    description: String,
    onClick: () -> Unit,
    pulseKey: Any? = null,
    lift: Boolean = true,
    draw: DrawScope.() -> Unit
) {
    val density = LocalDensity.current
    val ui = LocalCouplesUi.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val liftPx by animateFloatAsState(
        if (pressed && lift && !ui.reduceMotion) -4f * s else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "lift"
    )
    val pulse = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(pulseKey) {
        if (first) {
            first = false
        } else if (ui.pulseLamps && !ui.reduceMotion) {
            pulse.animateTo(1.12f, spring(stiffness = Spring.StiffnessMedium))
            pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }
    val wDp = with(density) { (w * s).toDp() }
    val hDp = with(density) { (h * s).toDp() }
    Box(
        modifier = Modifier
            .offset { IntOffset((originX + x * s).roundToInt(), (originY + y * s + liftPx).roundToInt()) }
            .size(wDp, hDp)
            .graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            scale(s, s, pivot = Offset.Zero) { draw() }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Zeichnen (Entwurfskoordinaten, 1 Einheit = 1 dp bei 390 dp Breite)
// ---------------------------------------------------------------------------------------------

private fun DrawScope.rr(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 0f, alpha: Float = 1f) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r), alpha = alpha)

private fun DrawScope.ellipse(color: Color, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float = 1f) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha = alpha)

private fun DrawScope.glow(color: Color, alpha: Float, cx: Float, cy: Float, rx: Float, ry: Float) {
    if (alpha <= 0f) return
    withTransform({ scale(1f, ry / rx, pivot = Offset(cx, cy)) }) {
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), Offset(cx, cy), rx),
            radius = rx, center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawRoom(
    e: CouplesExtras, s: Float, ox: Float, oy: Float,
    du: Pair<Color, Float>, ben: Pair<Color, Float>, tod: TimeOfDay, streakDays: Int
) {
    // Wand und Boden reichen bis an die Ränder, auch wenn der Bildschirm höher/breiter ist als der Entwurf
    val floorTop = oy + FLOOR_Y * s
    drawRect(e.wall, Offset.Zero, Size(size.width, floorTop))
    drawRect(e.floor, Offset(0f, floorTop), Size(size.width, size.height - floorTop))
    withTransform({ translate(ox, oy); scale(s, s, pivot = Offset.Zero) }) {
        rr(e.wallLow, -200f, 470f, 790f, 96f)
        rr(e.baseboard, -200f, 466f, 790f, 5f, alpha = 0.5f)
        glow(du.first, du.second, 62f, 262f, 140f, 170f)
        glow(ben.first, ben.second, 328f, 262f, 140f, 170f)
        drawWindow(e, tod, streakDays)
        rr(e.baseboard, -200f, 560f, 790f, 10f)
        // Dielen
        val line = e.floorLine.copy(alpha = 0.7f)
        listOf(604f, 646f, 700f, 764f, 832f).forEach { drawLine(line, Offset(-200f, it), Offset(590f, it), 2f) }
        listOf(
            Triple(570f, 604f, listOf(70f, 250f)), Triple(604f, 646f, listOf(150f, 320f)),
            Triple(646f, 700f, listOf(40f, 210f)), Triple(700f, 764f, listOf(100f, 280f)),
            Triple(764f, 832f, listOf(180f))
        ).forEach { (top, bottom, xs) -> xs.forEach { x -> drawLine(line, Offset(x, top), Offset(x, bottom), 2f) } }
        // Teppich
        ellipse(e.rug, 195f, 704f, 178f, 58f)
        drawOval(
            e.rugRing, Offset(195f - 150f, 704f - 44f), Size(300f, 88f),
            style = Stroke(3f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 9f)))
        )
    }
}

private fun DrawScope.drawWindow(e: CouplesExtras, tod: TimeOfDay, streakDays: Int) {
    val (top, bottom) = when (tod) {
        TimeOfDay.DAY -> Color(0xFFBBD6F4) to Color(0xFFF8E6CC)
        TimeOfDay.EVENING -> Color(0xFF6C5CA8) to Color(0xFFF2A98A)
        TimeOfDay.NIGHT -> Color(0xFF0F0B2A) to Color(0xFF2A2060)
    }
    rr(e.windowFrame, 131f, 146f, 128f, 158f, 12f)
    drawRoundRect(
        Brush.verticalGradient(listOf(top, bottom), startY = 154f, endY = 296f),
        Offset(139f, 154f), Size(112f, 142f), CornerRadius(6f)
    )
    when (tod) {
        TimeOfDay.NIGHT -> {
            val star = Color(0xFFF1ECFF)
            listOf(152f to 170f, 176f to 196f, 160f to 250f, 232f to 168f, 238f to 240f, 186f to 272f)
                .forEachIndexed { i, (x, y) -> drawCircle(star, if (i % 2 == 0) 1.6f else 1.2f, Offset(x, y)) }
            drawCircle(Color(0xFFF5E6B8), 15f, Offset(212f, 196f))
            drawCircle(Color(0xFF1B1544), 12f, Offset(218f, 192f))
            // pro Streak-Tag ein weiterer Stern (bis 30)
            repeat(streakDays.coerceIn(0, EXTRA_STARS.size)) { i ->
                val (x, y) = EXTRA_STARS[i]
                drawCircle(star, if (i % 3 == 0) 1.5f else 1.1f, Offset(x, y))
            }
        }
        TimeOfDay.EVENING -> {
            drawCircle(Color(0xFFFFD9A0), 22f, Offset(212f, 262f))
            ellipse(Color.White, 170f, 226f, 24f, 8f, alpha = 0.35f)
        }
        TimeOfDay.DAY -> {
            drawCircle(Color(0xFFFFE9B0), 26f, Offset(212f, 204f))
            ellipse(Color.White, 170f, 250f, 26f, 9f)
            ellipse(Color.White, 184f, 244f, 16f, 9f)
        }
    }
    rr(e.windowFrame, 192f, 154f, 6f, 142f)
    rr(e.windowFrame, 139f, 222f, 112f, 6f)
    rr(e.windowFrame, 125f, 300f, 140f, 9f, 3f)
}

private fun DrawScope.drawLamp(e: CouplesExtras, shade: Color, on: Boolean) {
    drawLine(e.cord, Offset(56f, -104f), Offset(56f, 38f), 3f)
    val dome = Path().apply {
        moveTo(18f, 78f)
        quadraticTo(18f, 38f, 56f, 36f)
        quadraticTo(94f, 38f, 94f, 78f)
        close()
    }
    drawPath(dome, shade)
    val shine = Path().apply { moveTo(30f, 70f); quadraticTo(32f, 48f, 52f, 42f) }
    drawPath(shine, Color.White.copy(alpha = 0.35f), style = Stroke(3f, cap = StrokeCap.Round))
    val bulb = if (on) e.bulb else e.bulb.copy(alpha = 0.35f)
    ellipse(bulb, 56f, 78f, 38f, 5f, alpha = 0.95f)
    if (on) drawCircle(e.bulb, 16f, Offset(56f, 86f), alpha = 0.22f)
    drawCircle(bulb, 8f, Offset(56f, 84f))
}

private fun DrawScope.drawShelf(e: CouplesExtras) {
    ellipse(Color.Black, 56f, 204f, 54f, 6f, alpha = e.shadowAlpha)
    rr(e.wood, 4f, 0f, 104f, 198f, 8f)
    rr(e.woodDark, 10f, 8f, 92f, 182f, 4f)
    rr(e.wood, 10f, 66f, 92f, 5f)
    rr(e.wood, 10f, 128f, 92f, 5f)
    // oberes Fach
    rr(e.violet, 14f, 28f, 10f, 38f); rr(e.rose, 25f, 34f, 8f, 32f); rr(e.honey, 34f, 24f, 12f, 42f)
    rr(e.sage, 47f, 36f, 9f, 30f); rr(e.dusk, 57f, 30f, 11f, 36f); rr(e.violet, 69f, 38f, 9f, 28f)
    val leaning = Path().apply { moveTo(82f, 66f); lineTo(88f, 30f); lineTo(98f, 32f); lineTo(92f, 66f); close() }
    drawPath(leaning, e.rose)
    // mittleres Fach: Spielschachteln und Pflanze
    rr(e.rose, 14f, 78f, 60f, 16f, 2f); rr(e.honey, 18f, 94f, 56f, 16f, 2f); rr(e.violet, 16f, 110f, 62f, 18f, 2f)
    drawCircle(e.onViolet, 4f, Offset(47f, 119f), style = Stroke(2f))
    rr(e.dusk, 82f, 110f, 14f, 18f, 3f)
    val plant = Path().apply {
        moveTo(89f, 110f); cubicTo(86f, 98f, 90f, 92f, 94f, 88f)
        moveTo(89f, 110f); cubicTo(92f, 100f, 86f, 94f, 84f, 90f)
    }
    drawPath(plant, e.sage, style = Stroke(3f, cap = StrokeCap.Round))
    // unteres Fach
    rr(e.sage, 14f, 150f, 10f, 40f); rr(e.violet, 25f, 144f, 12f, 46f); rr(e.honey, 38f, 152f, 9f, 38f)
    rr(e.rose, 48f, 146f, 12f, 44f); rr(e.dusk, 61f, 154f, 9f, 36f); rr(e.honey, 76f, 162f, 20f, 28f, 3f)
}

private fun DrawScope.drawChair(e: CouplesExtras) {
    ellipse(Color.Black, 70f, 196f, 62f, 7f, alpha = e.shadowAlpha)
    rr(e.chairDark, 16f, 30f, 108f, 120f, 30f)
    rr(e.chair, 4f, 84f, 28f, 84f, 14f)
    rr(e.chair, 108f, 84f, 28f, 84f, 14f)
    rr(e.chairLight, 24f, 112f, 92f, 36f, 14f)
    rr(e.chair, 20f, 142f, 100f, 26f, 10f)
    rr(e.woodDark, 26f, 166f, 9f, 28f, 3f)
    rr(e.woodDark, 105f, 166f, 9f, 28f, 3f)
}

private fun DrawScope.drawTable(e: CouplesExtras) {
    ellipse(Color.Black, 54f, 166f, 48f, 6f, alpha = e.shadowAlpha)
    val legs = Path().apply { moveTo(22f, 96f); lineTo(16f, 160f); moveTo(86f, 96f); lineTo(92f, 160f) }
    drawPath(legs, e.woodDark, style = Stroke(6f, cap = StrokeCap.Round))
    rr(e.woodMid, 16f, 138f, 76f, 6f, 3f)
    rr(e.wood, 6f, 86f, 96f, 10f, 5f)
    // Geschenk
    rr(e.rose, 30f, 58f, 48f, 28f, 4f)
    rr(e.roseDark, 26f, 46f, 56f, 13f, 4f)
    rr(e.honey, 51f, 46f, 6f, 40f)
    val bow = Path().apply {
        moveTo(54f, 46f); cubicTo(40f, 26f, 28f, 40f, 44f, 46f)
        moveTo(54f, 46f); cubicTo(68f, 26f, 80f, 40f, 64f, 46f)
    }
    drawPath(bow, e.honey, style = Stroke(3.5f, cap = StrokeCap.Round))
}

/** Sternschnuppe quer durch die rechte Fensterscheibe, einmalig an Meilenstein-Tagen. */
@Composable
private fun ShootingStar(s: Float, originX: Float, originY: Float, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1400))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        val alpha = if (t < 0.15f) t / 0.15f else (1f - t) / 0.85f
        withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) {
            val from = Offset(246f, 158f)
            val to = Offset(196f, 204f)
            val head = Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)
            val tail = Offset(from.x + (to.x - from.x) * (t - 0.25f).coerceAtLeast(0f), from.y + (to.y - from.y) * (t - 0.25f).coerceAtLeast(0f))
            drawLine(Color(0xFFF5E6B8).copy(alpha = alpha * 0.9f), tail, head, 2f, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = alpha), 3f, head)
        }
    }
}


/**
 * Bilderrahmen mit Aufhängung (Entwurf: Bilderrahmen 16:9 und 1:1). Das Foto wird mittig auf das Format des Rahmens zugeschnitten
 * (16:9 oder 1:1), nie gestaucht; ohne Foto steht eine kleine Zeichnung im Rahmen.
 */
private fun DrawScope.drawPhotoFrame(e: CouplesExtras, x: Float, y: Float, w: Float, h: Float, image: androidx.compose.ui.graphics.ImageBitmap?, wide: Boolean) {
    val wood = if (e.isDark) Color(0xFF8A5C3C) else Color(0xFFB07A4E)
    val woodDark = if (e.isDark) Color(0xFF4A2F22) else Color(0xFF7E5233)
    val mat = if (e.isDark) Color(0xFF251C42) else Color(0xFFFFFFFF)
    val shadow = Color.Black.copy(alpha = if (e.isDark) 0.35f else 0.18f)
    // Aufhängung: zwei Fäden zu einem Nagel
    val nailX = x + w / 2
    val nailY = y - if (wide) 11f else 8f
    val wireTop = if (wide) y + 0f else y + 0f
    drawPath(Path().apply {
        moveTo(x + w * 0.28f, wireTop); lineTo(nailX, nailY); lineTo(x + w * 0.72f, wireTop)
    }, woodDark.copy(alpha = 0.8f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(woodDark, 1.8f, Offset(nailX, nailY))
    drawRoundRect(shadow, Offset(x + 2f, y + 4f), Size(w, h), CornerRadius(3f))
    drawRoundRect(wood, Offset(x, y), Size(w, h), CornerRadius(3f))
    drawRoundRect(woodDark, Offset(x + 3f, y + 3f), Size(w - 6f, h - 6f), CornerRadius(1.5f))
    drawRoundRect(mat, Offset(x + 4f, y + 4f), Size(w - 8f, h - 8f), CornerRadius(1f))
    val ix = x + 6f; val iy = y + 6f; val iw = w - 12f; val ih = h - 12f
    if (image != null) {
        // mittig auf das Seitenverhältnis des Ausschnitts zuschneiden
        val target = iw / ih
        val srcRatio = image.width.toFloat() / image.height
        val (sw, sh) = if (srcRatio > target) (image.height * target).toInt() to image.height else image.width to (image.width / target).toInt()
        clipRect(ix, iy, ix + iw, iy + ih) {
            drawImage(
                image,
                srcOffset = androidx.compose.ui.unit.IntOffset((image.width - sw) / 2, (image.height - sh) / 2),
                srcSize = androidx.compose.ui.unit.IntSize(sw, sh),
                dstOffset = androidx.compose.ui.unit.IntOffset(ix.toInt(), iy.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(iw.toInt(), ih.toInt())
            )
        }
    } else clipRect(ix, iy, ix + iw, iy + ih) {
        if (wide) {
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFF6C177), Color(0xFFEB6F92)), startY = iy, endY = iy + ih), Offset(ix, iy), Size(iw, ih))
            drawCircle(Color(0xFFFFE9B0), 8f, Offset(ix + iw * 0.75f, iy + ih * 0.3f))
            drawPath(Path().apply {
                moveTo(ix, iy + ih); lineTo(ix, iy + ih * 0.37f); quadraticTo(ix + iw * 0.19f, iy + ih * 0.0f, ix + iw * 0.375f, iy + ih * 0.33f)
                quadraticTo(ix + iw * 0.55f, iy + ih * 0.37f, ix + iw * 0.7f, iy + ih * 0.35f); lineTo(ix + iw, iy + ih * 0.2f); lineTo(ix + iw, iy + ih); close()
            }, Color(0xFF31748F))
            drawPath(Path().apply {
                moveTo(ix, iy + ih); lineTo(ix, iy + ih * 0.8f); quadraticTo(ix + iw * 0.25f, iy + ih * 0.55f, ix + iw * 0.45f, iy + ih * 0.8f); lineTo(ix + iw, iy + ih * 0.7f); lineTo(ix + iw, iy + ih); close()
            }, Color(0xFF26233A).copy(alpha = 0.85f))
        } else {
            drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF9CCFD8), Color(0xFFC4A7E7)), start = Offset(ix, iy), end = Offset(ix + iw, iy + ih)), Offset(ix, iy), Size(iw, ih))
            drawCircle(Color(0xFFF2B75B), 7f, Offset(ix + iw * 0.33f, iy + ih * 0.39f))
            drawPath(Path().apply { moveTo(ix + iw * 0.17f, iy + ih); lineTo(ix + iw * 0.17f, iy + ih * 0.7f); quadraticTo(ix + iw * 0.17f, iy + ih * 0.54f, ix + iw * 0.33f, iy + ih * 0.54f); quadraticTo(ix + iw * 0.5f, iy + ih * 0.54f, ix + iw * 0.5f, iy + ih * 0.7f); lineTo(ix + iw * 0.5f, iy + ih); close() }, Color(0xFFB8325F))
            drawCircle(Color(0xFFF6C177), 6.5f, Offset(ix + iw * 0.69f, iy + ih * 0.44f))
            drawPath(Path().apply { moveTo(ix + iw * 0.54f, iy + ih); lineTo(ix + iw * 0.54f, iy + ih * 0.74f); quadraticTo(ix + iw * 0.54f, iy + ih * 0.58f, ix + iw * 0.69f, iy + ih * 0.58f); quadraticTo(ix + iw * 0.85f, iy + ih * 0.58f, ix + iw * 0.85f, iy + ih * 0.74f); lineTo(ix + iw * 0.85f, iy + ih); close() }, Color(0xFF4F8A66))
        }
    }
    // Glasreflex
    drawPath(Path().apply { moveTo(ix, iy); lineTo(ix + iw * 0.32f, iy); lineTo(ix + iw * 0.1f, iy + ih); lineTo(ix, iy + ih); close() }, Color.White.copy(alpha = 0.1f))
}


/** Gelber Haftzettel mit Fragezeichen und Stecknadel; ein roter Punkt zeigt, dass die heutige Frage noch offen ist. */
private fun DrawScope.drawDailyNote(e: CouplesExtras, open: Boolean) {
    val paper = if (e.isDark) Color(0xFFD9A95A) else Color(0xFFFFD98A)
    val ink = if (e.isDark) Color(0xFF4A2F10) else Color(0xFF8A5A14)
    val pin = Color(0xFFD94F6B)
    withTransform({ rotate(-5f, pivot = Offset(45f, 46f)) }) {
        drawRoundRect(Color.Black.copy(alpha = if (e.isDark) 0.35f else 0.16f), Offset(8f, 14f), Size(74f, 70f), CornerRadius(5f))
        drawRoundRect(paper, Offset(6f, 10f), Size(74f, 70f), CornerRadius(5f))
        // Fragezeichen
        val q = Path().apply {
            moveTo(31f, 36f)
            cubicTo(31f, 22f, 55f, 22f, 55f, 36f)
            cubicTo(55f, 45f, 43f, 46f, 43f, 56f)
        }
        drawPath(q, ink, style = Stroke(5f, cap = StrokeCap.Round))
        drawCircle(ink, 3.2f, Offset(43f, 67f))
        // Stecknadel
        drawCircle(pin, 5.5f, Offset(43f, 14f))
        drawCircle(Color.White.copy(alpha = 0.5f), 1.8f, Offset(41.5f, 12.5f))
    }
    if (open) {
        drawCircle(Color.White, 10f, Offset(80f, 14f))
        drawCircle(pin, 7.5f, Offset(80f, 14f))
    }
}
