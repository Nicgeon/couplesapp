package de.nicgeon.couplesapp.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/**
 * Ein kurzes, abklingendes Wackeln des Bildschirms nach links und rechts (Schiff getroffen oder versenkt). Es dauert knapp 0,4 Sekunden, bleibt klein
 * und flackert nicht; wer „Weniger Bewegung“ eingeschaltet hat, bekommt es nicht (das entscheidet der Aufrufer).
 */
class ScreenShake {
    private val progress = Animatable(0f)
    private var strength by mutableFloatStateOf(0f)

    /** Der aktuelle Versatz in dp; liest den Animationsstand, gehört also in den Zeichenschritt (`graphicsLayer`). */
    val offsetDp: Float
        get() = shakeOffsetDp(progress.value, strength)

    suspend fun play(strength: Float) {
        if (strength <= 0f) return
        this.strength = strength.coerceAtMost(1f)
        progress.snapTo(0f)
        try {
            progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        } finally {
            // Wird das Wackeln abgebrochen (ein neuer Stand kommt dazwischen), darf der Bildschirm nicht schief stehen bleiben
            withContext(NonCancellable) { progress.snapTo(0f) }
        }
    }

    companion object {
        const val DURATION_MS = 380
        const val MAX_DP = 9f
        const val CYCLES = 3
    }
}

/** Der Versatz zum Fortschritt [progress] (0 bis 1) bei Stärke [strength] (0 bis 1): eine abklingende Schwingung, vorn und hinten ohne Versatz. */
fun shakeOffsetDp(progress: Float, strength: Float): Float {
    if (progress <= 0f || progress >= 1f || strength <= 0f) return 0f
    return (strength.coerceAtMost(1f) * ScreenShake.MAX_DP * (1f - progress) * sin(progress * ScreenShake.CYCLES * 2f * PI)).toFloat()
}

@Composable
fun rememberScreenShake(): ScreenShake = remember { ScreenShake() }
