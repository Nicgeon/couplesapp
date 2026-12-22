package de.nicgeon.couplesapp.core.ui

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Farben der leisen Schaltflächen: ein ruhiges Violett neben der vollen Hauptfarbe. Die Vorgabe von Material nimmt unsere Zweitfarbe (Rosé), und die
 * sieht im dunklen Thema wie eine Warnung aus.
 */
@Composable
fun tonalButtonColors(): ButtonColors = ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
)
