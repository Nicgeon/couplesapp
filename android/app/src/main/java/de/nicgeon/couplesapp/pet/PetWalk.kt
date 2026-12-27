package de.nicgeon.couplesapp.pet

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Wie weit der Kopf der sitzenden Grafik beim Gehen nach vorn und nach unten rückt (er schaut weiter zu euch). */
private const val HEAD_DX = 42f
private const val HEAD_DY = 2f
private const val HEAD_SCALE = 0.86f
private val HEAD_PIVOT = Offset(100f, 86f)

/**
 * Das Haustier im Gehen, von der Seite und nach rechts, im 200er Raster der Grafiken: Kopf und Farben kommen aus der sitzenden Figur [shape] (Pose Entspannt),
 * neu sind nur Rumpf, Beine und Schwanz. [t] 0..1 ist ein Schrittpaar (0 = steht). Phase, Fell und Outfit bleiben wie im Sitzen.
 */
internal fun DrawScope.drawWalkingPet(shape: PetShape, species: String, phase: Int, t: Float, outfit: String, dark: Boolean, partyHat: Boolean = false, shadow: Boolean = true) {
    val rig = petRig(species, PetPose.IDLE) ?: return
    val swing = sin(2 * PI * t).toFloat()
    val bob = -2.2f * abs(swing)
    val tail = shape.paths[1].stroke ?: return
    val body = shape.paths[2].fill ?: return
    val cream = shape.paths[3].fill ?: return
    val (whole, headSize) = phaseShape(phase)
    withTransform({ if (whole != 1f) scale(whole, whole, PET_GROUND) }) {
        if (shadow) drawOval(Color.Black, Offset(38f, 178f), Size(116f, 14f), alpha = 0.18f)

        fun leg(hipX: Float, s: Float, far: Boolean) {
            val hip = Offset(hipX, 146f + bob)
            val foot = Offset(hipX + 15f * s, 176f)
            drawLine(body, hip, foot, 17f, StrokeCap.Round)
            drawOval(cream, Offset(foot.x - 9f, 173f), Size(22f, 13f))
            // Die hinteren Beine liegen im Schatten des Rumpfs
            if (far) { drawLine(Color.Black, hip, foot, 17f, StrokeCap.Round, alpha = 0.16f); drawOval(Color.Black, Offset(foot.x - 9f, 173f), Size(22f, 13f), alpha = 0.10f) }
        }
        val tailPath = Path().apply {
            if (species == "dog") { moveTo(50f, 122f + bob); cubicTo(34f, 116f, 28f, 104f, 30f - 5f * swing, 90f) }
            else { moveTo(50f, 126f + bob); cubicTo(18f, 126f, 16f, 100f, 28f, 88f); cubicTo(36f, 80f, 38f + 4f * swing, 70f, 30f + 5f * swing, 60f) }
        }
        drawPath(tailPath, tail, style = Stroke(14f, cap = StrokeCap.Round))
        leg(70f, -swing, true); leg(120f, swing, true)
        drawRoundRect(body, Offset(38f, 104f + bob), Size(108f, 58f), CornerRadius(29f))
        drawOval(cream, Offset(70f, 150f + bob), Size(46f, 11f), alpha = 0.55f)
        leg(56f, swing, false); leg(130f, -swing, false)

        withTransform({
            translate(HEAD_DX, HEAD_DY + bob * 1.6f)
            scale(HEAD_SCALE, HEAD_SCALE, HEAD_PIVOT)
            if (headSize != 1f) scale(headSize, headSize, rig.headPivot)
        }) {
            for (p in shape.paths) if (p.index in rig.head) {
                p.fill?.let { drawPath(p.path, it, alpha = p.fillAlpha) }
                if (p.stroke != null && p.strokeStyle != null) drawPath(p.path, p.stroke, alpha = p.strokeAlpha, style = p.strokeStyle)
            }
            drawHeadWear(species, PetPose.IDLE, phase, outfit, dark, partyHat, neck = true)
        }
    }
}

/** Der Ball beim gemeinsamen Spielen (Wollknäuel in Rosé), Mitte im Ursprung, Halbmesser 9 Entwurfseinheiten. */
internal fun DrawScope.drawPlayBall(dark: Boolean, rot: Float) {
    val main = if (dark) Color(0xFFF28BA8) else Color(0xFFE88AA8)
    val line = if (dark) Color(0xFFFFD9E4) else Color(0xFFFBE3EA)
    withTransform({ rotate(rot, Offset.Zero) }) {
        drawCircle(main, 9f, Offset.Zero)
        val s = Stroke(1.5f, cap = StrokeCap.Round)
        drawArc(line, 200f, 140f, false, Offset(-7f, -3.5f), Size(14f, 10f), style = s)
        drawArc(line, 200f, 140f, false, Offset(-7f, 0.5f), Size(14f, 10f), style = s)
        drawArc(line, 20f, 140f, false, Offset(-7f, -9f), Size(14f, 9f), style = s)
    }
}
