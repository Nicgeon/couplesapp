@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package de.nicgeon.couplesapp.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R

// Designkonzept "Dämmerlicht": warmes Violett (Flieder) auf Aubergine bzw. Lila-Weiß,
// Honig als Lichtfarbe, Rosé für Zuneigung. Hell und Dunkel sind gleichrangig.

// --- Dunkel · Abendlicht ---
val CouplesBackground = Color(0xFF1A1230)
val CouplesSurface = Color(0xFF251C42)
val CouplesSurfaceVariant = Color(0xFF31265A)
val CouplesPrimary = Color(0xFFB79CFF)
val CouplesOnPrimary = Color(0xFF241A4D)
val CouplesSecondary = Color(0xFFF28BA8)
val CouplesOnBackground = Color(0xFFF1ECFF)

val CouplesDarkColorScheme = darkColorScheme(
    primary = CouplesPrimary,
    onPrimary = CouplesOnPrimary,
    primaryContainer = Color(0xFF3A2C6E),
    onPrimaryContainer = Color(0xFFD9CCFF),
    secondary = CouplesSecondary,
    onSecondary = Color(0xFF2B0F1A),
    secondaryContainer = Color(0xFF4A2335),
    onSecondaryContainer = Color(0xFFF7B7C9),
    tertiary = Color(0xFF8CC4A0),
    onTertiary = Color(0xFF16301F),
    background = CouplesBackground,
    onBackground = CouplesOnBackground,
    surface = CouplesSurface,
    onSurface = CouplesOnBackground,
    surfaceVariant = CouplesSurfaceVariant,
    onSurfaceVariant = Color(0xFFB9AEDB),
    surfaceContainerLowest = CouplesBackground,
    surfaceContainerLow = CouplesSurface,
    surfaceContainer = CouplesSurface,
    surfaceContainerHigh = CouplesSurfaceVariant,
    surfaceContainerHighest = Color(0xFF3A2F68),
    outline = Color(0xFF6F63A0),
    outlineVariant = Color(0xFF3F3270),
    error = Color(0xFFFF8A8A),
    errorContainer = Color(0xFF5A2B20),
    onErrorContainer = Color(0xFFFBE1D6)
)

// --- Hell · Lila Morgenlicht ---
val CouplesLightColorScheme = lightColorScheme(
    primary = Color(0xFF7A52D6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9E0FA),
    onPrimaryContainer = Color(0xFF4B2F94),
    secondary = Color(0xFFB8325F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF8DCE5),
    onSecondaryContainer = Color(0xFF7D1F40),
    tertiary = Color(0xFF4F8A66),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F3FB),
    onBackground = Color(0xFF251B3A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF251B3A),
    surfaceVariant = Color(0xFFEDE6F7),
    onSurfaceVariant = Color(0xFF62577D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDE6F7),
    surfaceContainerHighest = Color(0xFFE4DAF2),
    outline = Color(0xFF8C80A8),
    outlineVariant = Color(0xFFDDD2EE),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFBE1D6),
    onErrorContainer = Color(0xFF8A3416)
)

val CouplesShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

// --- Schriften: Bricolage Grotesque für Titel und Zahlen, Figtree für alles andere (beide OFL, siehe About-Seite) ---
internal val BricolageFamily = FontFamily(
    Font(R.font.bricolage_grotesque, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.bricolage_grotesque, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.bricolage_grotesque, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800)))
)

internal val FigtreeFamily = FontFamily(
    Font(R.font.figtree, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.figtree, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.figtree, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.figtree, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)

/** Handschrift für den Zettel der Frage des Tages und den Kalender (Caveat, OFL). */
internal val CaveatFamily = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))

private fun TextStyle.display() = copy(fontFamily = BricolageFamily, fontWeight = FontWeight.ExtraBold)
private fun TextStyle.heading() = copy(fontFamily = BricolageFamily, fontWeight = FontWeight.Bold)
private fun TextStyle.body() = copy(fontFamily = FigtreeFamily)

private val BaseTypography = Typography()

val CouplesTypography = Typography(
    displayLarge = BaseTypography.displayLarge.display(),
    displayMedium = BaseTypography.displayMedium.display(),
    displaySmall = BaseTypography.displaySmall.display(),
    headlineLarge = BaseTypography.headlineLarge.heading(),
    headlineMedium = BaseTypography.headlineMedium.heading(),
    headlineSmall = BaseTypography.headlineSmall.heading(),
    titleLarge = BaseTypography.titleLarge.heading(),
    titleMedium = BaseTypography.titleMedium.body().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.body().copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = BaseTypography.bodyLarge.body(),
    bodyMedium = BaseTypography.bodyMedium.body(),
    bodySmall = BaseTypography.bodySmall.body(),
    labelLarge = BaseTypography.labelLarge.body().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.body().copy(fontWeight = FontWeight.SemiBold),
    labelSmall = BaseTypography.labelSmall.body().copy(fontWeight = FontWeight.Medium)
)

/** Farben der Wohnzimmer-Szene auf der Startseite (siehe home/LivingRoomScene.kt), getrennt für Hell und Dunkel. */
data class CouplesExtras(
    val isDark: Boolean,
    val wall: Color,
    val wallLow: Color,
    val baseboard: Color,
    val floor: Color,
    val floorLine: Color,
    val rug: Color,
    val rugRing: Color,
    val wood: Color,
    val woodMid: Color,
    val woodDark: Color,
    val cord: Color,
    val chair: Color,
    val chairDark: Color,
    val chairLight: Color,
    val windowFrame: Color,
    val bulb: Color,
    val glowAlpha: Float,
    val shadowAlpha: Float,
    val rose: Color,
    val roseDark: Color,
    val violet: Color,
    val onViolet: Color,
    val honey: Color,
    val sage: Color,
    val dusk: Color,
    val lampOff: Color
)

private val DarkExtras = CouplesExtras(
    isDark = true,
    wall = Color(0xFF2A2050), wallLow = Color(0xFF241A46), baseboard = Color(0xFF1A1230),
    floor = Color(0xFF3A2A44), floorLine = Color(0xFF2E2036), rug = Color(0xFF4A3A86), rugRing = Color(0xFF8F78E0),
    wood = Color(0xFF8A5C3C), woodMid = Color(0xFF6B4430), woodDark = Color(0xFF4A2F22), cord = Color(0xFF6B5BA8),
    chair = Color(0xFF6B4FC4), chairDark = Color(0xFF52389F), chairLight = Color(0xFF8566DD),
    windowFrame = Color(0xFF4A3E7C), bulb = Color(0xFFFFF3D0),
    glowAlpha = 0.55f, shadowAlpha = 0.35f,
    rose = Color(0xFFF28BA8), roseDark = Color(0xFFB8325F), violet = Color(0xFFB79CFF), onViolet = Color(0xFF241A4D),
    honey = Color(0xFFF2B75B), sage = Color(0xFF8CC4A0), dusk = Color(0xFF9DAEEA),
    lampOff = Color(0xFF6B5BA8)
)

private val LightExtras = CouplesExtras(
    isDark = false,
    wall = Color(0xFFEADFF7), wallLow = Color(0xFFDFD0F0), baseboard = Color(0xFFC9B6E6),
    floor = Color(0xFFE2C4A4), floorLine = Color(0xFFCDA983), rug = Color(0xFFCDBBF2), rugRing = Color(0xFF8E6BE0),
    wood = Color(0xFFB07A4E), woodMid = Color(0xFF966339), woodDark = Color(0xFF7E5233), cord = Color(0xFF8F7BC0),
    chair = Color(0xFF7A52D6), chairDark = Color(0xFF5E3DB0), chairLight = Color(0xFF9674E6),
    windowFrame = Color(0xFFFFFFFF), bulb = Color(0xFFFFF3D0),
    glowAlpha = 0.38f, shadowAlpha = 0.18f,
    rose = Color(0xFFB8325F), roseDark = Color(0xFF8A2146), violet = Color(0xFF7A52D6), onViolet = Color(0xFFFFFFFF),
    honey = Color(0xFFE9A23B), sage = Color(0xFF4F8A66), dusk = Color(0xFF5B6FB5),
    lampOff = Color(0xFF8F7BC0)
)

/** Die Szenenfarben eines Themas ohne Zusammensetzung, etwa für die Widgets, die ihr Thema selbst wählen. */
fun couplesExtras(dark: Boolean): CouplesExtras = if (dark) DarkExtras else LightExtras

/** Einstellungen zur Darstellung der Szene und der Bewegung (Konto > Darstellung). */
data class CouplesUi(
    val pulseLamps: Boolean = true,
    val windowTime: Boolean = true,
    val reduceMotion: Boolean = false
)

val LocalCouplesUi = staticCompositionLocalOf { CouplesUi() }
val LocalCouplesExtras = staticCompositionLocalOf { DarkExtras }

object CouplesTheme {
    val extras: CouplesExtras
        @Composable get() = LocalCouplesExtras.current
}

/** Folgt dem System-Theme (Hell/Dunkel); [darkTheme] erlaubt Previews und Tests, es zu erzwingen. */
@Composable
fun CouplesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    ui: CouplesUi = CouplesUi(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalCouplesExtras provides if (darkTheme) DarkExtras else LightExtras,
        LocalCouplesUi provides ui
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) CouplesDarkColorScheme else CouplesLightColorScheme,
            typography = CouplesTypography,
            shapes = CouplesShapes,
            content = content
        )
    }
}

/** Die fünf Stimmungsfamilien: jede Stimmung leuchtet im Licht ihrer Familie (Hell- und Dunkelton). */
enum class MoodFamily(val light: Color, val dark: Color, val tile: Color) {
    AFFECTION(Color(0xFFD9547E), Color(0xFFF28BA8), Color(0xFFE0628C)),
    JOY(Color(0xFFE9A23B), Color(0xFFF2B75B), Color(0xFFEBA93F)),
    CALM(Color(0xFF5FA77C), Color(0xFF8CC4A0), Color(0xFF6FB08B)),
    QUIET(Color(0xFF5B6FB5), Color(0xFF9DAEEA), Color(0xFF7A8DD1)),
    TENSION(Color(0xFFC4532B), Color(0xFFF0885F), Color(0xFFDB6A3E))
}

private val MoodFamilies: Map<String, MoodFamily> = mapOf(
    "IN_LOVE" to MoodFamily.AFFECTION, "FLIRTY" to MoodFamily.AFFECTION, "CUDDLY" to MoodFamily.AFFECTION,
    "CUTE" to MoodFamily.AFFECTION, "GRATEFUL" to MoodFamily.AFFECTION,
    "HAPPY" to MoodFamily.JOY, "EXCITED" to MoodFamily.JOY, "AMAZING" to MoodFamily.JOY,
    "PLAYFUL" to MoodFamily.JOY, "PROUD" to MoodFamily.JOY,
    "RELAXED" to MoodFamily.CALM, "OKAY" to MoodFamily.CALM, "NEUTRAL" to MoodFamily.CALM,
    "TIRED" to MoodFamily.QUIET, "BORED" to MoodFamily.QUIET, "LONELY" to MoodFamily.QUIET, "SAD" to MoodFamily.QUIET,
    "STRESSED" to MoodFamily.TENSION, "ANGRY" to MoodFamily.TENSION, "ANXIOUS" to MoodFamily.TENSION, "SICK" to MoodFamily.TENSION
)

fun moodFamilyOf(id: String?): MoodFamily? = id?.let { MoodFamilies[it] }

/** Mittelton der Familie, der auf hellem wie dunklem Grund trägt (Auswahl-Kacheln, Widget). */
val MoodColors: Map<String, Color> = MoodFamilies.mapValues { it.value.tile }
