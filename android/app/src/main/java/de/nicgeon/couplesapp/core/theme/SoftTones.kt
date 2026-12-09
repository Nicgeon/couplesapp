package de.nicgeon.couplesapp.core.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Weiche Flächen und Tinten der Entwürfe für die Roadmap-Punkte 25 bis 30 (Hinweiskarten mit Symbol, Chips, Papier):
 * je Ton eine Fläche (`…Soft`) und eine Tinte für Schrift und Symbol darauf (mindestens 4,5 : 1), dazu ein kräftiger Ton für Flächen mit Symbol.
 */
@Immutable
class SoftTones(
    val teal: Color, val tealInk: Color, val tealSoft: Color,
    val honey: Color, val honeyInk: Color, val honeySoft: Color,
    val rose: Color, val roseInk: Color, val roseSoft: Color,
    val sage: Color, val sageSoft: Color,
    val dusk: Color, val duskSoft: Color,
    val tension: Color, val tensionSoft: Color,
    val paper: Color, val paperLine: Color
)

private val LightSoft = SoftTones(
    teal = Color(0xFF2F9FA6), tealInk = Color(0xFF1B717C), tealSoft = Color(0xFFDDF2F3),
    honey = Color(0xFFE9A23B), honeyInk = Color(0xFF8A520C), honeySoft = Color(0xFFFFF3DD),
    rose = Color(0xFFD9547E), roseInk = Color(0xFFB8325F), roseSoft = Color(0xFFFBE3EA),
    sage = Color(0xFF4F8A66), sageSoft = Color(0xFFE1F1E8),
    dusk = Color(0xFF5B6FB5), duskSoft = Color(0xFFE4E8F7),
    tension = Color(0xFFB4481F), tensionSoft = Color(0xFFFBE6DD),
    paper = Color(0xFFFFFBF1), paperLine = Color(0xFFEADFC8)
)

private val DarkSoft = SoftTones(
    teal = Color(0xFF6FCFD3), tealInk = Color(0xFF6FCFD3), tealSoft = Color(0xFF1F3A3E),
    honey = Color(0xFFF2B75B), honeyInk = Color(0xFFF2B75B), honeySoft = Color(0xFF3A2F2A),
    rose = Color(0xFFF28BA8), roseInk = Color(0xFFF28BA8), roseSoft = Color(0xFF4A2A44),
    sage = Color(0xFF8CC4A0), sageSoft = Color(0xFF253A33),
    dusk = Color(0xFF9DAEEA), duskSoft = Color(0xFF2B3158),
    tension = Color(0xFFF0885F), tensionSoft = Color(0xFF4A2B22),
    paper = Color(0xFF2E2540), paperLine = Color(0xFF4A3F63)
)

/** Die weichen Töne des aktuellen Themas. */
@Composable
fun softTones(): SoftTones = if (CouplesTheme.extras.isDark) DarkSoft else LightSoft
