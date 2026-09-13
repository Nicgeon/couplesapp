package de.nicgeon.couplesapp.core.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

// Angelehnt an die "Cozy Couples"-Screenshots: tiefes Navy/Lila als
// Hintergrund, helles Lila als Akzent, Karten in einem etwas helleren Lila.
val CouplesBackground = Color(0xFF161235)
val CouplesSurface = Color(0xFF211B4E)
val CouplesSurfaceVariant = Color(0xFF2C2564)
val CouplesPrimary = Color(0xFFB79CFF)
val CouplesOnPrimary = Color(0xFF241A4D)
val CouplesSecondary = Color(0xFFEC7FC0)
val CouplesOnBackground = Color(0xFFEAE6FF)

val CouplesDarkColorScheme = darkColorScheme(
    primary = CouplesPrimary,
    onPrimary = CouplesOnPrimary,
    secondary = CouplesSecondary,
    onSecondary = CouplesOnPrimary,
    background = CouplesBackground,
    onBackground = CouplesOnBackground,
    surface = CouplesSurface,
    onSurface = CouplesOnBackground,
    surfaceVariant = CouplesSurfaceVariant,
    onSurfaceVariant = CouplesOnBackground,
    error = Color(0xFFFF8A8A)
)

// Eine Farbe pro Stimmung - wiederverwendet auf dem Mood-Screen für die
// Karten, damit jede Stimmung optisch ihren "eigenen" Ton hat wie im Vorbild.
val MoodColors = mapOf(
    "HAPPY" to Color(0xFFFBD46D),
    "IN_LOVE" to Color(0xFFEC7FC0),
    "EXCITED" to Color(0xFF7EE0B0),
    "NEUTRAL" to Color(0xFFB7B4E0),
    "TIRED" to Color(0xFF8FA6D6),
    "STRESSED" to Color(0xFFF6A45C),
    "SAD" to Color(0xFF6FA8E8),
    "ANGRY" to Color(0xFFF07A6E),
    "SICK" to Color(0xFFA7D96C)
)
