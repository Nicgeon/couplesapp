package de.nicgeon.couplesapp.pet

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Das Haustier in Teilen (Entwurf „Haustier wächst“): Die Grafiken `pet_*` bleiben, wie sie sind; hier steht je Pose, welche ihrer Pfade (in der Reihenfolge der Datei,
// ab 0 gezählt) Kopf, Schwanz, Ohr, Augen, Pfote, Ball, Herzen und „Zzz“ sind und um welchen Punkt (im 200er Raster, außerhalb aller Gruppen der Datei) sie sich bewegen.
// Daraus entstehen die Phasen (Baby mit großem Kopf, Jungtier, Erwachsen, Alt) und die Bewegung je Pose. Tag- und Nacht-Grafik haben dieselben Pfade
// (`PetRigTest` prüft das an den echten Dateien); wer eine Grafik ändert, prüft hier die Nummern.

/** Ein beweglicher Teil des Tiers. */
enum class PetPart { TAIL, BODY, EAR, EYES, PAW, BALL, FLOAT, ZZZ }

/** Die Teile einer Pose: der Kopf (zusammenhängende Pfade [head] um [headPivot], den Hals) und die übrigen Teile mit ihren Pfaden und Drehpunkten. */
class PetRig(val head: IntRange, val headPivot: Offset, val parts: Map<PetPart, Pair<Set<Int>, Offset>>) {
    /** Zu welchem Teil der Pfad [index] gehört (ohne den Kopf); null = keinem. */
    fun partOf(index: Int): PetPart? = parts.entries.firstOrNull { index in it.value.first }?.key
    fun pivotOf(part: PetPart): Offset = parts[part]?.second ?: headPivot
}

private fun rig(head: IntRange, pivot: Offset, vararg parts: Pair<PetPart, Pair<Set<Int>, Offset>>) = PetRig(head, pivot, mapOf(*parts))
private infix fun Set<Int>.at(p: Offset) = this to p

/** Die Teile der Pose [pose] von [species]; null in der Pose „Weg“ (leerer Sessel). */
fun petRig(species: String, pose: PetPose): PetRig? = if (species == "dog") when (pose) {
    PetPose.IDLE -> rig(6..16, Offset(100f, 118f), PetPart.TAIL to (setOf(1) at Offset(142f, 164f)), PetPart.BODY to (setOf(2, 3) at Offset(100f, 184f)), PetPart.EYES to (setOf(11, 12, 13, 14) at Offset(100f, 82f)))
    PetPose.HAPPY -> rig(7..17, Offset(100f, 118f), PetPart.TAIL to (setOf(1) at Offset(142f, 164f)), PetPart.FLOAT to (setOf(18) at Offset(100f, 60f)))
    PetPose.EATING -> rig(4..9, Offset(100f, 150f), PetPart.TAIL to (setOf(1) at Offset(144f, 160f)))
    PetPose.PLAYING -> rig(
        8..18, Offset(96f, 118f), PetPart.TAIL to (setOf(1) at Offset(140f, 164f)), PetPart.PAW to (setOf(6, 7) at Offset(114f, 152f)),
        PetPart.BALL to (setOf(19, 20) at Offset(146f, 166f)), PetPart.EYES to (setOf(12, 13, 14, 15) at Offset(96f, 82f))
    )
    PetPose.SLEEPY -> rig(3..8, Offset(60f, 166f), PetPart.TAIL to (setOf(2) at Offset(164f, 158f)), PetPart.ZZZ to (setOf(11, 12) at Offset(140f, 80f)))
    PetPose.AWAY -> null
} else when (pose) {
    PetPose.IDLE -> rig(
        6..19, Offset(100f, 118f), PetPart.TAIL to (setOf(1) at Offset(140f, 168f)), PetPart.BODY to (setOf(2, 3) at Offset(100f, 184f)),
        PetPart.EAR to (setOf(6, 8) at Offset(76f, 62f)), PetPart.EYES to (setOf(13, 14, 15, 16) at Offset(100f, 86f))
    )
    PetPose.HAPPY -> rig(6..19, Offset(100f, 118f), PetPart.TAIL to (setOf(1) at Offset(140f, 168f)), PetPart.FLOAT to (setOf(20, 21) at Offset(100f, 60f)))
    PetPose.EATING -> rig(4..12, Offset(100f, 150f), PetPart.TAIL to (setOf(1) at Offset(142f, 166f)))
    PetPose.PLAYING -> rig(
        7..19, Offset(96f, 118f), PetPart.TAIL to (setOf(1) at Offset(138f, 168f)), PetPart.PAW to (setOf(5, 6) at Offset(118f, 150f)),
        PetPart.BALL to (setOf(20, 21, 22) at Offset(146f, 166f)), PetPart.EYES to (setOf(14, 15, 16, 17) at Offset(96f, 86f))
    )
    PetPose.SLEEPY -> rig(4..11, Offset(62f, 166f), PetPart.TAIL to (setOf(2) at Offset(58f, 176f)), PetPart.ZZZ to (setOf(14, 15) at Offset(140f, 80f)))
    PetPose.AWAY -> null
}

// ---------------------------------------------------------------------------------------------
// Phasen
// ---------------------------------------------------------------------------------------------

/** Wachstumsphasen wie im Backend (`PetGrowthMath`): 0 Baby, 1 Jungtier, 2 Erwachsen, 3 Alt. */
object PetPhase {
    const val BABY = 0
    const val YOUNG = 1
    const val ADULT = 2
    const val OLD = 3
    fun of(value: Int?): Int = (value ?: ADULT).coerceIn(BABY, OLD)
}

/** Der Name der Phase (Baby, Jungtier, Erwachsen, Alt). */
fun petPhaseLabel(phase: Int): String = de.nicgeon.couplesapp.core.i18n.t(
    when (PetPhase.of(phase)) {
        PetPhase.BABY -> de.nicgeon.couplesapp.R.string.pet_phase_baby
        PetPhase.YOUNG -> de.nicgeon.couplesapp.R.string.pet_phase_young
        PetPhase.OLD -> de.nicgeon.couplesapp.R.string.pet_phase_old
        else -> de.nicgeon.couplesapp.R.string.pet_phase_adult
    }
)

/** Das Alter in Worten: am ersten Tag „neu“, bis 59 Tage in Tagen, dann in Monaten, ab einem Jahr in Jahren und Monaten. */
fun petAgeText(days: Int): String {
    val d = days.coerceAtLeast(0)
    fun plural(id: Int, n: Int) = de.nicgeon.couplesapp.core.i18n.tPlural(id, n)
    return when {
        d == 0 -> de.nicgeon.couplesapp.core.i18n.t(de.nicgeon.couplesapp.R.string.pet_age_new)
        d < 60 -> plural(de.nicgeon.couplesapp.R.plurals.pet_age_days, d)
        d < 365 -> plural(de.nicgeon.couplesapp.R.plurals.pet_age_months, d / 30)
        else -> {
            val years = d / 365
            val months = (d % 365) / 30
            plural(de.nicgeon.couplesapp.R.plurals.pet_age_years, years) + (if (months > 0) ", " + plural(de.nicgeon.couplesapp.R.plurals.pet_age_months, months) else "")
        }
    }
}

/** Wie groß das Tier in Phase [phase] ist (um die Pfoten, 1 = erwachsen) und wie groß der Kopf im Verhältnis zum Körper (Kindchenschema). */
fun phaseShape(phase: Int): Pair<Float, Float> = when (PetPhase.of(phase)) {
    PetPhase.BABY -> 0.60f to 1.30f
    PetPhase.YOUNG -> 0.80f to 1.12f
    else -> 1f to 1f
}

/** Der Punkt, um den das ganze Tier wächst: in der Mitte zwischen den Pfoten, auf dem Boden. */
val PET_GROUND = Offset(100f, 186f)

// ---------------------------------------------------------------------------------------------
// Bewegung
// ---------------------------------------------------------------------------------------------

/** Eine Bewegung um den Drehpunkt eines Teils: Drehung in Grad, Streckung, Verschiebung (im 200er Raster). */
data class PetMove(val rot: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val dx: Float = 0f, val dy: Float = 0f) {
    val isIdentity: Boolean get() = rot == 0f && sx == 1f && sy == 1f && dx == 0f && dy == 0f
    companion object { val None = PetMove() }
}

/** Weiche Welle von 0 nach 1 und zurück mit der Dauer [period] (Sekunden). */
private fun wave(t: Float, period: Float): Float = (0.5f - 0.5f * cos(2f * PI.toFloat() * t / period))
private fun swing(t: Float, period: Float): Float = sin(2f * PI.toFloat() * t / period)
private fun cycle(t: Float, period: Float): Float = ((t % period) + period) % period / period
private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

/** Ein kurzer Ausschlag in [from, to] eines Zyklus (0 bis 1): hin und zurück, sonst 0. */
private fun blip(p: Float, from: Float, to: Float): Float {
    if (p < from || p > to) return 0f
    val f = (p - from) / (to - from)
    return if (f < 0.5f) f * 2f else (1f - f) * 2f
}

/**
 * Die Bewegung des Teils [part] in der Pose [pose] zur Zeit [t] (Sekunden). Ruhig und gleichmäßig, nichts blinkt: Entspannt atmet, pendelt mit dem Schwanz,
 * blinzelt alle paar Sekunden (Katze: Ohr zuckt); Glücklich wedelt, Herzchen schweben; Frisst wedelt langsam; Spielt tatzt nach dem Ball; Müde wedelt kaum, die Zzz steigen.
 */
fun petPartMove(pose: PetPose, part: PetPart, t: Float): PetMove = when (pose) {
    PetPose.IDLE -> when (part) {
        PetPart.BODY -> PetMove(sy = 1f + 0.035f * wave(t, 3.4f))
        PetPart.TAIL -> PetMove(rot = lerp(-5f, 6f, wave(t, 3f)))
        PetPart.EYES -> PetMove(sy = 1f - 0.88f * blip(cycle(t, 5f), 0.9f, 0.98f))
        PetPart.EAR -> cycle(t, 6f).let { p -> PetMove(rot = -10f * blip(p, 0.68f, 0.74f) + 4f * blip(p, 0.74f, 0.8f)) }
        else -> PetMove.None
    }
    PetPose.HAPPY -> when (part) {
        PetPart.TAIL -> PetMove(rot = 14f * swing(t, 1.1f))
        PetPart.FLOAT -> PetMove(dy = -8f * wave(t, 3.6f))
        else -> PetMove.None
    }
    PetPose.EATING -> if (part == PetPart.TAIL) PetMove(rot = lerp(-5f, 6f, wave(t, 3f))) else PetMove.None
    PetPose.PLAYING -> when (part) {
        PetPart.PAW -> PetMove(rot = lerp(8f, -22f, wave(t, 1.6f)))
        PetPart.BALL -> wave(t, 1.6f).let { w -> PetMove(rot = lerp(-20f, 25f, w), dx = lerp(-3f, 5f, w)) }
        PetPart.TAIL -> PetMove(rot = 14f * swing(t, 1.4f))
        PetPart.EYES -> PetMove(sy = 1f - 0.88f * blip(cycle(t, 4f), 0.9f, 0.98f))
        else -> PetMove.None
    }
    PetPose.SLEEPY -> when (part) {
        PetPart.ZZZ -> wave(t, 6.4f).let { w -> PetMove(dx = 4f * w, dy = -9f * w) }
        PetPart.TAIL -> PetMove(rot = 3f * swing(t, 6f))
        else -> PetMove.None
    }
    PetPose.AWAY -> PetMove.None
}

/** Die Bewegung des Kopfes (um den Hals): Glücklich wippt, Frisst taucht in den Napf und wieder hoch. */
fun petHeadMove(pose: PetPose, t: Float): PetMove = when (pose) {
    PetPose.HAPPY -> wave(t, 1.8f).let { w -> PetMove(rot = lerp(-2f, 2f, w), dy = -4f * w) }
    PetPose.EATING -> cycle(t, 1.2f).let { p ->
        val w = when {
            p < 0.45f -> p / 0.45f
            p < 0.6f -> 1f
            else -> 1f - (p - 0.6f) / 0.4f
        }
        val smooth = w * w * (3f - 2f * w)
        PetMove(rot = 5f * smooth, dy = 6f * smooth)
    }
    else -> PetMove.None
}

/** Die Bewegung des ganzen Tiers (um die Pfoten): Müde atmet tief und langsam. */
fun petWholeMove(pose: PetPose, t: Float): PetMove =
    if (pose == PetPose.SLEEPY) wave(t, 4.6f).let { w -> PetMove(sx = 1f + 0.015f * w, sy = 1f + 0.05f * w) } else PetMove.None
