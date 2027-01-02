package de.nicgeon.couplesapp.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.inPetHead
import kotlin.math.abs
import kotlin.math.hypot

// Dekoration zum Jahrestag (Entwurf „Jahrestag-Dekoration“): Wimpelkette und Herzballons an der Tür hinter den Möbeln, am Tag selbst das Schild „n Jahre“,
// Konfetti, Partyhüte auf Haustier und Vogel und in der Küche der Kuchen auf dem Tisch. Alles steht still, nichts blinkt. Gezeichnet in Entwurfskoordinaten der Szenen
// (390 × 768); welche Stufe gilt, steht in AnniversaryDeco (Paket countdown).

private class DecoColors(val dark: Boolean) {
    /** Schnur der Wimpel und Ballons (dieselbe Farbe wie gedämpfter Text). */
    val sub = if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D)

    /** Aufhängepunkt der Ballons am Türrahmen. */
    val woodD = if (dark) Color(0xFF4A2F22) else Color(0xFF8C6238)
    val pen = festiveColors(dark)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val plaqueText = if (dark) Color(0xFF3A1024) else Color.White
}

// ---------------------------------------------------------------------------------------------
// Wimpelkette: eine Girlande von links nach rechts über die Rückwand, hinter den Lampen
// ---------------------------------------------------------------------------------------------

/** 13 Wimpel auf einer Kurve von (−6|146) über (195|206) nach (396|146); [skipCenter] lässt die Mitte frei, wo das Schild hängt. */
internal fun DrawScope.drawBunting(dark: Boolean, skipCenter: Boolean) {
    val c = DecoColors(dark)
    drawPath(Path().apply { moveTo(-6f, 146f); quadraticTo(195f, 206f, 396f, 146f) }, c.sub, alpha = 0.8f, style = Stroke(1.6f, cap = StrokeCap.Round))
    val n = 13
    for (i in 0 until n) {
        val t = 0.035f + i * (0.93f / (n - 1))
        val u = 1f - t
        val x = u * u * -6f + 2f * t * u * 195f + t * t * 396f
        val y = u * u * 146f + 2f * t * u * 206f + t * t * 146f
        var dx = 2f * u * (195f + 6f) + 2f * t * (396f - 195f)
        var dy = 2f * u * (206f - 146f) + 2f * t * (146f - 206f)
        val len = hypot(dx, dy)
        dx /= len; dy /= len
        if (skipCenter && abs(x - 195f) < 34f) continue
        // Der Wimpel hängt senkrecht zur Schnur nach unten
        var nx = -dy
        var ny = dx
        if (ny < 0f) { nx = -nx; ny = -ny }
        val ax = x - 9f * dx; val ay = y - 9f * dy
        val bx = x + 9f * dx; val by = y + 9f * dy
        val cx = x + 22f * nx * 0.55f; val cy = y + 22f * ny
        drawPath(Path().apply { moveTo(ax, ay); lineTo(bx, by); lineTo(cx, cy); close() }, c.pen[i % c.pen.size])
        drawPath(Path().apply { moveTo(ax, ay); lineTo((ax + bx) / 2f, (ay + by) / 2f); lineTo(cx, cy); close() }, Color.White, alpha = 0.16f)
    }
}

// ---------------------------------------------------------------------------------------------
// Herzballons an den oberen Ecken des Türrahmens (links und rechts gespiegelt)
// ---------------------------------------------------------------------------------------------

private class Balloon(val x: Float, val y: Float, val color: Color, val k: Float, val rot: Float)

private val balloonBody: Path by lazy {
    Path().apply { moveTo(0f, 18f); cubicTo(-26f, -2f, -18f, -26f, 0f, -12f); cubicTo(18f, -26f, 26f, -2f, 0f, 18f); close() }
}
private val balloonShine: Path by lazy { Path().apply { moveTo(-13f, -9f); cubicTo(-16f, -4f, -14f, 2f, -9f, 6f) } }
private val balloonKnot: Path by lazy { Path().apply { moveTo(-3f, 18.5f); lineTo(3f, 18.5f); lineTo(0f, 24f); close() } }

private fun DrawScope.heartBalloon(b: Balloon) {
    withTransform({ translate(b.x, b.y); rotate(b.rot, Offset.Zero); scale(b.k, b.k, Offset.Zero) }) {
        drawPath(balloonBody, b.color)
        drawPath(balloonShine, Color.White, alpha = 0.5f, style = Stroke(3f, cap = StrokeCap.Round))
        drawPath(balloonKnot, b.color)
    }
}

/** Je drei Herzballons an einem Anker links (150|233) und rechts (246|233) vom Türrahmen. */
internal fun DrawScope.drawBalloons(dark: Boolean) {
    val c = DecoColors(dark)
    for ((ax, ay, sg) in listOf(Triple(150f, 233f, -1f), Triple(246f, 233f, 1f))) {
        val balloons = listOf(
            Balloon(ax + sg * 14f, ay - 52f, c.pen[0], 1.0f, sg * -6f),
            Balloon(ax + sg * 38f, ay - 30f, c.pen[1], 0.92f, sg * 8f),
            Balloon(ax + sg * 6f, ay - 22f, c.pen[3], 0.86f, sg * -2f)
        )
        balloons.forEach { b ->
            drawPath(
                Path().apply { moveTo(ax, ay); cubicTo(ax + sg * 4f, ay - 10f, b.x - sg * 3f, b.y + 30f, b.x, b.y + 24f * b.k) },
                c.sub, alpha = 0.75f, style = Stroke(1.2f)
            )
        }
        balloons.forEach { heartBalloon(it) }
        drawCircle(c.woodD, 2.6f, Offset(ax, ay))
    }
}

// ---------------------------------------------------------------------------------------------
// Schild „n Jahre“ über der Tür (am Tag selbst)
// ---------------------------------------------------------------------------------------------

/** Das Schild hängt mittig über der Tür an zwei kurzen Schnüren; [text] ist „3 Jahre“ (in der Sprache der App), die Schrift passt sich der Breite an. */
internal fun DrawScope.drawPlaque(dark: Boolean, text: String, kit: CalendarKit) {
    val c = DecoColors(dark)
    drawPath(Path().apply { moveTo(180f, 175f); lineTo(184f, 164f); moveTo(210f, 175f); lineTo(206f, 164f) }, c.sub, style = Stroke(1.2f))
    withTransform({ translate(166f, 170f) }) {
        rr(Color.Black, 1f, 3f, 58f, 30f, 9f, alpha = 0.16f)
        rr(c.rose, 0f, 0f, 58f, 30f, 9f)
        rr(Color.White, 0f, 0f, 58f, 12f, 9f, alpha = 0.16f)
        fitText(kit, text, 29f, 21.5f, 15f, NumberFontFamily, FontWeight.ExtraBold, c.plaqueText, maxWidth = 50f)
    }
}

// ---------------------------------------------------------------------------------------------
// Partyhut: auf dem Kopf von Katze, Hund und Vogel
// ---------------------------------------------------------------------------------------------

private val hatCone: Path by lazy { Path().apply { moveTo(-10f, 0f); lineTo(10f, 0f); lineTo(0f, -26f); close() } }
private val hatStripes: Path by lazy { Path().apply { moveTo(-6f, -8f); lineTo(6f, -8f); moveTo(-3.2f, -17f); lineTo(3.2f, -17f) } }

/** Ein Partyhut mit seinem Fußpunkt bei ([x]|[y]), um [rot] Grad gedreht und um [k] skaliert; [dot] ist die Farbe von Streifen und Bommel. */
internal fun DrawScope.drawPartyHat(x: Float, y: Float, col: Color, k: Float = 1f, rot: Float = 0f, dot: Color = Color.White) {
    withTransform({ translate(x, y); rotate(rot, Offset.Zero); scale(k, k, Offset.Zero) }) {
        drawPath(hatCone, col)
        drawPath(hatStripes, dot, alpha = 0.85f, style = Stroke(2.2f, cap = StrokeCap.Round))
        drawCircle(dot, 3.4f, Offset(0f, -27f))
        rr(col, -11f, -1f, 22f, 3.4f, 1.7f, alpha = 0.85f)
    }
}

/** Partyhut (honigfarben) oder Haarreif mit Herzen am Fußpunkt ([x]|[y]), für Haustiere. */
internal fun DrawScope.drawHeadDeco(head: HeadDeco, x: Float, y: Float, k: Float, rot: Float, dark: Boolean) = when (head) {
    HeadDeco.NONE -> Unit
    HeadDeco.PARTY_HAT -> drawPartyHat(x, y, festiveColors(dark)[1], k, rot)
    HeadDeco.HEART_BAND -> drawHeartBand(x, y, dark, k, rot)
}

/** Wo der Hut auf der Pose sitzt, im 200er Raster der Haustier-Grafik: Fußpunkt (x, y), Neigung und Größe. */
internal class HatSpot(val x: Float, val y: Float, val rot: Float, val k: Float)

internal fun hatSpotFor(species: String, pose: PetPose): HatSpot? = hatSpot(species, pose)

private fun hatSpot(species: String, pose: PetPose): HatSpot? = when {
    pose == PetPose.AWAY -> null // der Sessel ist leer
    species == "dog" -> when (pose) {
        PetPose.EATING -> HatSpot(100f, 88f, 6f, 1f)
        PetPose.PLAYING -> HatSpot(94f, 54f, 6f, 1f)
        PetPose.SLEEPY -> HatSpot(72f, 120f, -10f, 0.9f)
        else -> HatSpot(100f, 54f, 6f, 1f)
    }
    else -> when (pose) {
        PetPose.EATING -> HatSpot(100f, 90f, 6f, 1f)
        PetPose.PLAYING -> HatSpot(96f, 56f, 6f, 1f)
        PetPose.SLEEPY -> HatSpot(76f, 116f, -10f, 0.9f)
        else -> HatSpot(100f, 56f, 6f, 1f)
    }
}

/**
 * Der Schmuck zu einem Anlass ([head], sonst der Partyhut) auf der Pose, gezeichnet im Koordinatensystem des Haustier-Bildes: Ursprung links oben, [PET_SIZE] Einheiten breit
 * (die Grafik hat ein 200er Raster). Wer das Bild größer zeigt (Detail-Seite), skaliert vorher um Breite / [PET_SIZE]. Bei leerem Sessel (Tier ist weg) kein Hut.
 */
internal fun DrawScope.drawPetHatInImage(dark: Boolean, species: String, pose: PetPose, phase: Int = de.nicgeon.couplesapp.pet.PetPhase.ADULT, head: HeadDeco = HeadDeco.PARTY_HAT) {
    val spot = hatSpot(species, pose) ?: return
    // Der Hut sitzt auf dem Kopf: in der Wachstumsphase wächst und wandert er mit ihm (Kopf im 200er Raster der Grafik)
    val k = PET_SIZE / 200f
    withTransform({ scale(k, k, Offset.Zero) }) {
        inPetHead(species, pose, phase, null) {
            withTransform({ scale(1f / k, 1f / k, Offset.Zero) }) { drawHeadDeco(head, spot.x * k, spot.y * k, spot.k, spot.rot, dark) }
        }
    }
}

/** Der Schmuck des Haustiers im Sessel der Wohnzimmer-Szene (Standbild). */
internal fun DrawScope.drawPetHat(dark: Boolean, species: String, pose: PetPose, seatDy: Float = 0f, phase: Int = de.nicgeon.couplesapp.pet.PetPhase.ADULT, head: HeadDeco = HeadDeco.PARTY_HAT) {
    withTransform({ translate(PET_X, PET_Y + seatDy) }) { drawPetHatInImage(dark, species, pose, phase, head) }
}

// ---------------------------------------------------------------------------------------------
// Konfetti mit kleinen Herzen
// ---------------------------------------------------------------------------------------------

internal class Confetto(val x: Float, val y: Float, val rot: Float, val heart: Boolean = false)

internal val CONFETTI_LIVING = listOf(
    Confetto(24f, 560f, 20f), Confetto(70f, 612f, -30f), Confetto(112f, 640f, 15f, true), Confetto(150f, 600f, 40f), Confetto(214f, 630f, -20f), Confetto(252f, 650f, 25f, true),
    Confetto(300f, 628f, -35f), Confetto(350f, 606f, 10f), Confetto(338f, 700f, 30f), Confetto(60f, 700f, -15f, true), Confetto(186f, 698f, 35f), Confetto(120f, 262f, 20f, true),
    Confetto(270f, 268f, -15f), Confetto(350f, 380f, 25f), Confetto(30f, 372f, -30f, true), Confetto(230f, 380f, 10f), Confetto(110f, 440f, 30f), Confetto(206f, 470f, -25f, true)
)

internal val CONFETTI_KITCHEN = listOf(
    Confetto(60f, 600f, 20f), Confetto(110f, 656f, -25f, true), Confetto(160f, 640f, 15f), Confetto(244f, 662f, 30f), Confetto(310f, 612f, -20f, true), Confetto(350f, 650f, 25f),
    Confetto(36f, 650f, -35f), Confetto(200f, 596f, 10f), Confetto(130f, 280f, 20f, true), Confetto(230f, 300f, -15f), Confetto(330f, 360f, 30f)
)

internal fun DrawScope.drawFestiveConfetti(dark: Boolean, points: List<Confetto>) {
    val colors = festiveColors(dark)
    points.forEachIndexed { i, p ->
        val col = colors[i % colors.size]
        if (p.heart) {
            drawPath(
                Path().apply {
                    moveTo(p.x, p.y + 4f); cubicTo(p.x - 5f, p.y, p.x - 3f, p.y - 4f, p.x, p.y - 1.6f)
                    cubicTo(p.x + 3f, p.y - 4f, p.x + 5f, p.y, p.x, p.y + 4f); close()
                },
                col, alpha = 0.9f
            )
        } else {
            withTransform({ rotate(p.rot, Offset(p.x + 2.5f, p.y + 4f)) }) { rr(col, p.x, p.y, 5f, 8f, 1.5f, alpha = 0.88f) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Kuchen auf dem Küchentisch (am Tag selbst)
// ---------------------------------------------------------------------------------------------

private val cakeDripsLower: Path by lazy { PathParser().parsePathString("M2 28q5 6 10 0q5 6 10 0q5 6 10 0q5 6 10 0").toPath() }
private val cakeDripsUpper: Path by lazy { PathParser().parsePathString("M6 20q4 4 8 0q4 4 8 0q4 4 8 0q4 4 8 0").toPath() }

/** Zweistöckiger Kuchen mit drei Kerzen (44 breit, 43 hoch, Fußpunkt bei y = 40), gezeichnet am aktuellen Ursprung; er steht in der Küche auf dem Tisch. */
internal fun DrawScope.drawCake(dark: Boolean) {
    val c = DecoColors(dark)
    ellipse(Color.Black, 22f, 40f, 26f, 3.5f, alpha = if (dark) 0.35f else 0.16f)
    rr(c.rose, 2f, 22f, 40f, 18f, 4f)
    drawPath(cakeDripsLower, Color.White, alpha = 0.85f)
    rr(Color(0xFFFFF3DD), 6f, 12f, 32f, 12f, 4f)
    drawPath(cakeDripsUpper, c.rose, alpha = 0.5f)
    for ((x, col) in listOf(10f to Color(0xFF7A52D6), 20f to Color(0xFF5FA77C), 30f to Color(0xFFE9A23B))) {
        rr(col, x, 2f, 3f, 11f, 1.5f)
        ellipse(Color(0xFFFFC857), x + 1.5f, 0f, 2.4f, 3.4f)
    }
}
