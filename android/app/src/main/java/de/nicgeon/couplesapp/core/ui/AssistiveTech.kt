package de.nicgeon.couplesapp.core.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Ein laufender Bedienhilfe-Dienst, wie ihn das System meldet: seine Art der Rückmeldung (`AccessibilityServiceInfo.FEEDBACK_*`) und seine Kennung. */
data class AssistiveService(val feedbackType: Int, val id: String)

/**
 * Braucht die Person eine Bedienung mit Knöpfen statt eines Fingerzeigs auf einen Punkt? Ja bei „Tippen und Entdecken“ (TalkBack), bei Diensten, die
 * vorlesen oder Braille ausgeben, und bei Schalter- und Sprachzugriff. Nein bei allem anderen, was sich ebenfalls als Bedienhilfe anmeldet
 * (Passwortmanager, Gestensteuerung, Automatisierung): Dort würde die zweite Bedienung nur stören (rein, damit es sich ohne Gerät prüfen lässt).
 */
fun needsButtonControls(touchExploration: Boolean, services: List<AssistiveService>): Boolean =
    touchExploration || services.any { s ->
        s.feedbackType and (AccessibilityServiceInfo.FEEDBACK_SPOKEN or AccessibilityServiceInfo.FEEDBACK_BRAILLE) != 0 ||
            BUTTON_SERVICES.any { s.id.contains(it, ignoreCase = true) }
    }

/** Teile der Kennung von Schalter- und Sprachzugriff (Google, Samsung). */
private val BUTTON_SERVICES = listOf("switchaccess", "voiceaccess", "universalswitch")

/**
 * Ist eine Bedienhilfe an, die Knöpfe braucht (siehe [needsButtonControls])? Dann zeigen Flächen, die sich nur mit dem Finger auf einem Punkt bedienen
 * lassen (etwa das Feld bei „Schiffe versenken“), eine zweite Bedienung mit Knöpfen. Der Wert folgt dem System, auch wenn ein Dienst bei offener App
 * ein- oder ausgeschaltet wird.
 */
@Composable
fun rememberAssistiveTech(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    fun read(): Boolean = manager != null && manager.isEnabled && runCatching {
        needsButtonControls(
            manager.isTouchExplorationEnabled,
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).map { AssistiveService(it.feedbackType, it.id ?: "") }
        )
    }.getOrDefault(manager.isTouchExplorationEnabled)
    var on by remember(manager) { mutableStateOf(read()) }
    DisposableEffect(manager) {
        val state = AccessibilityManager.AccessibilityStateChangeListener { on = read() }
        val touch = AccessibilityManager.TouchExplorationStateChangeListener { on = read() }
        manager?.addAccessibilityStateChangeListener(state)
        manager?.addTouchExplorationStateChangeListener(touch)
        on = read()
        onDispose { manager?.removeAccessibilityStateChangeListener(state); manager?.removeTouchExplorationStateChangeListener(touch) }
    }
    return on
}
