package de.nicgeon.couplesapp.pet

import androidx.annotation.DrawableRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

enum class PetPose { IDLE, HAPPY, EATING, PLAYING, SLEEPY }

/** Mittelwert aus Hunger/Verspieltheit: SLEEPY statt eines erzwungenen "traurigen" Gesichts, das die Sticker-Packs nicht haben - vernachlässigt wirkt hier müde/schlafend. */
fun basePose(hunger: Int, happiness: Int): PetPose {
    val average = (hunger + happiness) / 2
    return when {
        average >= 75 -> PetPose.HAPPY
        average >= 35 -> PetPose.IDLE
        else -> PetPose.SLEEPY
    }
}

@androidx.annotation.StringRes
fun poseLabelRes(pose: PetPose): Int = when (pose) {
    PetPose.HAPPY -> R.string.pet_gluecklich
    PetPose.IDLE -> R.string.pet_entspannt
    PetPose.SLEEPY -> R.string.common_muede
    PetPose.EATING -> R.string.pet_frisst_gerade
    PetPose.PLAYING -> R.string.pet_spielt_gerade
}

fun poseLabel(pose: PetPose): String = t(poseLabelRes(pose))

// Wie lange die Reaktions-Pose nach einer Aktion stehen bleibt, bevor sie
// wieder der aus den Statuswerten berechneten Basis-Laune weicht - je
// nachdem, wie lange die Aktion selbst "gefühlt" dauert.
const val EATING_POSE_DURATION_MS = 90_000L
const val PLAYING_POSE_DURATION_MS = 10_000L
const val PATTING_POSE_DURATION_MS = 8_000L

@DrawableRes
fun poseDrawable(species: String, pose: PetPose): Int = when (species) {
    "dog" -> when (pose) {
        PetPose.IDLE -> R.drawable.pet_dog_idle
        PetPose.HAPPY -> R.drawable.pet_dog_happy
        PetPose.EATING -> R.drawable.pet_dog_eating
        PetPose.PLAYING -> R.drawable.pet_dog_playing
        PetPose.SLEEPY -> R.drawable.pet_dog_sleepy
    }
    else -> when (pose) {
        PetPose.IDLE -> R.drawable.pet_cat_idle
        PetPose.HAPPY -> R.drawable.pet_cat_happy
        PetPose.EATING -> R.drawable.pet_cat_eating
        PetPose.PLAYING -> R.drawable.pet_cat_playing
        PetPose.SLEEPY -> R.drawable.pet_cat_sleepy
    }
}
