package de.nicgeon.couplesapp.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Zählt, wie oft man in die App zurückgekommen ist, als Schlüssel für `LaunchedEffect`: Was eine Seite beim Öffnen holt, holt sie damit auch nach dem
 * Zurückkehren neu. Im Hintergrund gehen Abfragen oft verloren (Android schaltet das Netz ab), eine Live-Meldung allein reicht deshalb nicht.
 */
@Composable
fun rememberResumes(): Int {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        // Beim Anmelden meldet der Lebenszyklus den laufenden Zustand gleich nach: das erste ON_RESUME ist der Start, den der Aufrufer schon abdeckt
        var first = true
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { if (first) first = false else resumes++ } }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return resumes
}
