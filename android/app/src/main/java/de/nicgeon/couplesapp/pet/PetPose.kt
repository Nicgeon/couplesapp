package de.nicgeon.couplesapp.pet

import androidx.annotation.DrawableRes
import de.nicgeon.couplesapp.R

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

@DrawableRes
fun poseDrawable(species: String, pose: PetPose): Int = when (species) {
    "dog" -> when (pose) {
        PetPose.IDLE -> R.drawable.pet_dog_idle
        PetPose.HAPPY -> R.drawable.pet_dog_happy
        // Keine eigene Hund-am-Napf-Illustration - Sitzpose + pet_bowl
        // obendrauf (siehe PetScene), analog zur Katze.
        PetPose.EATING -> R.drawable.pet_dog_idle
        PetPose.PLAYING -> R.drawable.pet_dog_playing
        PetPose.SLEEPY -> R.drawable.pet_dog_sleeping
    }
    else -> when (pose) {
        PetPose.IDLE -> R.drawable.pet_cat_idle
        PetPose.HAPPY -> R.drawable.pet_cat_happy
        PetPose.EATING -> R.drawable.pet_cat_eating
        PetPose.PLAYING -> R.drawable.pet_cat_playing
        PetPose.SLEEPY -> R.drawable.pet_cat_sleeping
    }
}
