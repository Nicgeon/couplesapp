package de.nicgeon.couplesapp.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.min

/** Dauer des Hineingehens (auf die Tür zu) und des Herauskommens im anderen Raum. */
internal const val WALK_IN_MS = 420
internal const val WALK_OUT_MS = 520

/** Wie weit die Ansicht auf die Tür zugeht (1 = Ruhe, 1,5 = die Tür ist anderthalbmal so groß). */
private const val WALK_ZOOM = 0.5f

/** Sanftes Anfahren und Abbremsen, damit der Wechsel ruhig wirkt (Geschwindigkeit ist am Anfang und Ende null). */
private val WalkEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/**
 * Geht durch die Tür: Die Ansicht geht langsam auf die Tür zu (zoomt sanft hinein), der Raum wechselt, und im neuen Raum
 * kommt die Ansicht aus dessen Tür heraus und zoomt wieder zurück. Es gibt bewusst keine Überblendung und kein Aufhellen:
 * nur Bewegung, ohne Helligkeitswechsel (kein Flackern, kein Blenden im dunklen Modus).
 * [walk] ist 0 in Ruhe, steigt beim Hineingehen auf 1 und läuft im neuen Raum von -1 wieder auf 0.
 */
@Composable
internal fun DoorWalkLayer(walk: () -> Float, blockTouches: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // Die Tür sitzt in der Szene an derselben Stelle wie in den Entwurfsmaßen (bodenbündig, gleichmäßig skaliert)
        val s = min(w / DESIGN_W, h / DESIGN_H)
        val cx = (w - DESIGN_W * s) / 2f + (DOOR_X0 + DOOR_W / 2f) * s
        val cy = (h - DESIGN_H * s) + (DOOR_Y0 + DOOR_YB) / 2f * s
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val k = 1f + WALK_ZOOM * kotlin.math.abs(walk())
                scaleX = k; scaleY = k
                transformOrigin = TransformOrigin(cx / size.width, cy / size.height)
            }
        ) { content() }
        // Während des Gehens keine Berührungen an die Szene lassen
        if (blockTouches) Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        })
    }
}

/** Der Ablauf des Durchgehens: hinein, Raum wechseln (bei gleichem Zoom), heraus. */
internal suspend fun Animatable<Float, *>.walkThroughDoor(switchRoom: suspend () -> Unit) {
    animateTo(1f, tween(WALK_IN_MS, easing = WalkEasing))
    switchRoom()
    snapTo(-1f)
    animateTo(0f, tween(WALK_OUT_MS, easing = WalkEasing))
}
