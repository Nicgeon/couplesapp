package de.nicgeon.couplesapp.pet

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Wie weit der Kopf der sitzenden Grafik beim Gehen nach vorn und nach unten rückt (er schaut weiter zu euch). */
private const val HEAD_DX = 42f
private const val HEAD_DY = 2f
private const val HEAD_SCALE = 0.86f
private val HEAD_PIVOT = Offset(100f, 86f)

/** Um die Mitte des Rumpfs neigt sich das Tier im Sprung. */
private val TILT_PIVOT = Offset(92f, 133f)

private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

/**
 * Das Haustier im Gehen, von der Seite und nach rechts, im 200er Raster der Grafiken: Kopf und Farben kommen aus der sitzenden Figur [shape] (Pose Entspannt),
 * neu sind nur Rumpf, Beine und Schwanz. [t] 0..1 ist ein Schrittpaar (0 = steht). Phase, Fell und Outfit bleiben wie im Sitzen. Mit [jump] springt es statt
 * zu gehen: geduckt, gestreckt oder beim Landen.
 */
internal fun DrawScope.drawWalkingPet(shape: PetShape, species: String, phase: Int, t: Float, outfit: String, dark: Boolean, head: de.nicgeon.couplesapp.home.HeadDeco = de.nicgeon.couplesapp.home.HeadDeco.NONE, shadow: Boolean = true, jump: PetJump? = null) {
    val rig = petRig(species, PetPose.IDLE) ?: return
    val swing = sin(2 * PI * t).toFloat()
    val crouch = jump?.crouch ?: 0f
    val air = jump?.air ?: 0f
    val tilt = jump?.tilt ?: 0f
    // Geduckt sinkt der Rumpf zwischen die Beine
    val bob = -2.2f * abs(swing) + 15f * crouch
    val tail = shape.paths[1].stroke ?: return
    val body = shape.paths[2].fill ?: return
    val cream = shape.paths[3].fill ?: return
    val (whole, headSize) = phaseShape(phase)
    withTransform({ if (whole != 1f) scale(whole, whole, PET_GROUND) }) {
        // Der Schatten bleibt am Boden: in der Luft ist keiner
        if (shadow && air < 1f) drawOval(Color.Black, Offset(38f, 178f), Size(116f, 14f), alpha = 0.18f * (1f - air))

        fun leg(hipX: Float, s: Float, far: Boolean) {
            val hip = Offset(hipX, 146f + bob)
            // Im Sprung zeigen die Vorderbeine nach vorn und die Hinterbeine nach hinten; das hintere Bein eines Paars eilt etwas nach
            val front = hipX > 100f
            val reach = (if (front) jump?.front else jump?.hind) ?: 0f
            val angle = reach * (if (far) 62f else 74f) * (PI.toFloat() / 180f) * if (front) 1f else -1f
            val length = 30f - 9f * air * (1f - reach)
            val foot = if (air > 0f) Offset(lerp(hipX, hipX + length * sin(angle), air), lerp(176f, hip.y + length * cos(angle), air)) else Offset(hipX + 15f * s, 176f)
            fun paw(color: Brush, alpha: Float) = withTransform({ rotate(-angle * air * 180f / PI.toFloat() * 0.7f, foot) }) { drawOval(color, Offset(foot.x - 9f, foot.y - 3f), Size(22f, 13f), alpha = alpha) }
            drawLine(body, hip, foot, 17f, StrokeCap.Round)
            paw(cream, 1f)
            // Die hinteren Beine liegen im Schatten des Rumpfs
            if (far) { drawLine(Color.Black, hip, foot, 17f, StrokeCap.Round, alpha = 0.16f); paw(SolidColor(Color.Black), 0.10f) }
        }
        val tailPath = Path().apply {
            if (species == "dog") { moveTo(50f, 122f + bob); cubicTo(34f, 116f, 28f, 104f, 30f - 5f * swing, 90f) }
            else {
                // Im Sprung weht der Schwanz hinterher
                moveTo(50f, 126f + bob); cubicTo(18f, 126f, lerp(16f, 10f, air), lerp(100f, 118f, air), lerp(28f, 2f, air), lerp(88f, 112f, air))
                cubicTo(lerp(36f, -6f, air), lerp(80f, 108f, air), lerp(38f + 4f * swing, -12f, air), lerp(70f, 100f, air), lerp(30f + 5f * swing, -16f, air), lerp(60f, 90f, air))
            }
        }
        withTransform({ if (tilt != 0f) rotate(tilt, TILT_PIVOT) }) {
            drawPath(tailPath, tail, style = Stroke(14f, cap = StrokeCap.Round))
            leg(70f, -swing, true); leg(120f, swing, true)
            drawRoundRect(body, Offset(38f, 104f + bob), Size(108f, 58f), CornerRadius(29f))
            drawOval(cream, Offset(70f, 150f + bob), Size(46f, 11f), alpha = 0.55f)
            leg(56f, swing, false); leg(130f, -swing, false)

            withTransform({
                // Der Kopf geht mit, schaut aber weiter zu euch statt in den Himmel
                if (tilt != 0f) rotate(-tilt * 0.55f, Offset(HEAD_PIVOT.x + HEAD_DX - 14f, HEAD_PIVOT.y + HEAD_DY + 22f))
                translate(HEAD_DX + 3f * crouch, HEAD_DY + bob * if (jump == null) 1.6f else 1.1f)
                scale(HEAD_SCALE, HEAD_SCALE, HEAD_PIVOT)
                if (headSize != 1f) scale(headSize, headSize, rig.headPivot)
            }) {
                for (p in shape.paths) if (p.index in rig.head) {
                    p.fill?.let { drawPath(p.path, it, alpha = p.fillAlpha) }
                    if (p.stroke != null && p.strokeStyle != null) drawPath(p.path, p.stroke, alpha = p.strokeAlpha, style = p.strokeStyle)
                }
                drawHeadWear(species, PetPose.IDLE, phase, outfit, dark, head, neck = true)
            }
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
