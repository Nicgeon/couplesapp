package de.nicgeon.couplesapp.core.ui

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Ist ein Bedienhilfe-Dienst an (Bildschirmleser, Schalterzugriff, Sprachsteuerung)? Dann zeigen Flächen, die sich nur mit dem Finger auf einem
 * Punkt bedienen lassen (etwa das Feld bei „Schiffe versenken“), eine zweite Bedienung mit Knöpfen. Wer keinen Dienst nutzt, sieht davon nichts.
 * Der Wert folgt dem System, auch wenn der Dienst bei offener App ein- oder ausgeschaltet wird.
 */
@Composable
fun rememberAssistiveTech(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var on by remember(manager) { mutableStateOf(manager?.isEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.AccessibilityStateChangeListener { on = it }
        manager?.addAccessibilityStateChangeListener(listener)
        on = manager?.isEnabled == true
        onDispose { manager?.removeAccessibilityStateChangeListener(listener) }
    }
    return on
}
