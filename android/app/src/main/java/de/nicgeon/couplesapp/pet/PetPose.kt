package de.nicgeon.couplesapp.pet

import androidx.annotation.DrawableRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

enum class PetPose { IDLE, HAPPY, EATING, PLAYING, SLEEPY, AWAY }

/** Mittelwert aus Hunger/Verspieltheit: SLEEPY statt eines erzwungenen "traurigen" Gesichts, das die Sticker-Packs nicht haben - vernachlässigt wirkt hier müde/schlafend. */
fun basePose(hunger: Int, happiness: Int, status: String = "OK"): PetPose {
    if (status == "AWAY") return PetPose.AWAY
    if (status == "HUNGRY" || status == "SAD") return PetPose.SLEEPY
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
    PetPose.AWAY -> R.string.pet_pose_away
}

fun poseLabel(pose: PetPose): String = t(poseLabelRes(pose))

// Wie lange die Reaktions-Pose nach einer Aktion stehen bleibt, bevor sie
// wieder der aus den Statuswerten berechneten Basis-Laune weicht - je
// nachdem, wie lange die Aktion selbst "gefühlt" dauert.
const val EATING_POSE_DURATION_MS = 90_000L
const val PLAYING_POSE_DURATION_MS = 10_000L
const val PATTING_POSE_DURATION_MS = 8_000L

@DrawableRes
fun poseDrawable(species: String, pose: PetPose): Int = if (pose == PetPose.AWAY) R.drawable.pet_away else when (species) {
    "dog" -> when (pose) {
        PetPose.IDLE -> R.drawable.pet_dog_idle
        PetPose.HAPPY -> R.drawable.pet_dog_happy
        PetPose.EATING -> R.drawable.pet_dog_eating
        PetPose.PLAYING -> R.drawable.pet_dog_playing
        PetPose.SLEEPY, PetPose.AWAY -> R.drawable.pet_dog_sleepy
    }
    else -> when (pose) {
        PetPose.IDLE -> R.drawable.pet_cat_idle
        PetPose.HAPPY -> R.drawable.pet_cat_happy
        PetPose.EATING -> R.drawable.pet_cat_eating
        PetPose.PLAYING -> R.drawable.pet_cat_playing
        PetPose.SLEEPY, PetPose.AWAY -> R.drawable.pet_cat_sleepy
    }
}

/** Pose fürs Anzeigen: läuft gerade eine Aktion (von wem auch immer), zeigt das Tier sie; sonst die Grundstimmung. */
fun displayPose(pet: de.nicgeon.couplesapp.core.network.PetResponse, now: java.time.Instant = java.time.Instant.now()): PetPose {
    if (pet.status != "AWAY") {
        val ends = pet.activityEndsAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
        if (ends != null && ends.isAfter(now)) {
            when (pet.activity) {
                "FEED" -> return PetPose.EATING
                "PLAY" -> return PetPose.PLAYING
                "PAT" -> return PetPose.HAPPY
            }
        }
    }
    return basePose(pet.hunger, pet.happiness, pet.status)
}
