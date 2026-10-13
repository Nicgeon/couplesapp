package de.nicgeon.couplesapp.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.max
import kotlin.math.min

/** Dauer des Hineingehens (auf die Tür zu) und des Herauskommens im anderen Raum. */
internal const val WALK_IN_MS = 340
internal const val WALK_OUT_MS = 460

/**
 * Geht durch die Tür: Zuerst zoomt die Ansicht in den hellen Durchgang und das Licht der Tür wird heller, bis es alles überstrahlt;
 * dann wird der Raum gewechselt, und die Ansicht kommt aus der Tür des anderen Raums heraus, zoomt dabei zurück und das Licht klingt ab.
 * [walk] ist 0 in Ruhe, steigt beim Hineingehen auf 1 und läuft im neuen Raum von -1 wieder auf 0.
 */
@Composable
internal fun DoorWalkLayer(walk: () -> Float, dark: Boolean, blockTouches: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // Die Tür sitzt in der Szene an derselben Stelle wie in den Entwurfsmaßen (bodenbündig, gleichmäßig skaliert)
        val s = min(w / DESIGN_W, h / DESIGN_H)
        val cx = (w - DESIGN_W * s) / 2f + (DOOR_X0 + DOOR_W / 2f) * s
        val cy = (h - DESIGN_H * s) + (DOOR_Y0 + DOOR_YB) / 2f * s
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val v = walk()
                val k = if (v >= 0f) 1f + 2.4f * v else 1f + 1.1f * -v
                scaleX = k; scaleY = k
                transformOrigin = TransformOrigin(cx / size.width, cy / size.height)
            }
        ) { content() }
        val inner = if (dark) Color(0xFFFFD58A) else Color(0xFFFFF6DC)
        val outer = if (dark) Color(0xFFC98A3A) else Color(0xFFFFE3AA)
        Canvas(Modifier.fillMaxSize()) {
            val v = walk()
            val a = if (v >= 0f) ((v - 0.3f) / 0.7f).coerceIn(0f, 1f) else (-v / 0.8f).coerceIn(0f, 1f)
            if (a > 0f) {
                drawRect(
                    Brush.radialGradient(
                        listOf(inner.copy(alpha = a), outer.copy(alpha = a * 0.96f)),
                        center = Offset(cx, cy), radius = max(w, h) * 1.2f
                    )
                )
            }
        }
        // Während des Gehens keine Berührungen an die Szene lassen
        if (blockTouches) Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        })
    }
}

/** Der Ablauf des Durchgehens: hinein, Raum wechseln (unter dem Licht), heraus. */
internal suspend fun Animatable<Float, *>.walkThroughDoor(switchRoom: suspend () -> Unit) {
    animateTo(1f, tween(WALK_IN_MS, easing = FastOutLinearInEasing))
    switchRoom()
    snapTo(-1f)
    animateTo(0f, tween(WALK_OUT_MS, easing = LinearOutSlowInEasing))
}
