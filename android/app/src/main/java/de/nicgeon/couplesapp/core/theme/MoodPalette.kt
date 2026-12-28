package de.nicgeon.couplesapp.core.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import de.nicgeon.couplesapp.R

/**
 * Die sechs Bereiche der Gefühle (Entwurf „Gefühle“). Jeder Bereich hat eine Grundfarbe (Reiter, Überschrift, Rückblick) und innerhalb davon
 * hat jedes Gefühl seinen eigenen Ton ([moodColorOf]); die Lampe leuchtet in genau diesem Ton.
 */
enum class MoodFamily(
    val light: Color, val dark: Color, val tile: Color, val softLight: Color, val softDark: Color,
    @StringRes val nameRes: Int, @StringRes val descRes: Int
) {
    AFFECTION(Color(0xFFD9547E), Color(0xFFF28BA8), Color(0xFFE0628C), Color(0xFFFBE3EA), Color(0xFF4A2A44), R.string.mood_area_affection, R.string.mood_area_affection_sub),
    JOY(Color(0xFFE9A23B), Color(0xFFF2B75B), Color(0xFFEBA93F), Color(0xFFFFF3DD), Color(0xFF3A2F2A), R.string.mood_area_joy, R.string.mood_area_joy_sub),
    WONDER(Color(0xFF2F9FA6), Color(0xFF6FCFD3), Color(0xFF45B0B6), Color(0xFFDDF2F3), Color(0xFF1F3A3E), R.string.mood_area_wonder, R.string.mood_area_wonder_sub),
    CALM(Color(0xFF5FA77C), Color(0xFF8CC4A0), Color(0xFF6FB08B), Color(0xFFE1F1E8), Color(0xFF253A33), R.string.mood_area_calm, R.string.mood_area_calm_sub),
    QUIET(Color(0xFF5B6FB5), Color(0xFF9DAEEA), Color(0xFF7A8DD1), Color(0xFFE4E8F7), Color(0xFF2B3158), R.string.mood_area_quiet, R.string.mood_area_quiet_sub),
    TENSION(Color(0xFFC4532B), Color(0xFFF0885F), Color(0xFFDB6A3E), Color(0xFFFBE6DD), Color(0xFF4A2B22), R.string.mood_area_tension, R.string.mood_area_tension_sub);

    fun tone(dark: Boolean): Color = if (dark) this.dark else light
    fun soft(dark: Boolean): Color = if (dark) softDark else softLight
}

/**
 * Alle 48 Gefühle: Bereich und Ton, je Bereich in der Reihenfolge des Farbfächers (Farbton läuft durch den Bereich, die Helligkeit wechselt,
 * damit auch Nachbarn gut zu unterscheiden sind). Das ist zugleich die Reihenfolge in der Auswahl. Die Bezeichner müssen zu den ALLOWED_MOODS
 * im Backend (MoodRoutes.kt) passen; die Töne sind in hellem und dunklem Thema dieselben (Helligkeit ab 0,63, darauf trägt [MoodOnColor]).
 */
private val MoodFans: List<Pair<MoodFamily, List<Pair<String, Long>>>> = listOf(
    MoodFamily.AFFECTION to listOf(
        "LONGING" to 0xFFCF85CD, "GRATEFUL" to 0xFFFEB7EF, "CUTE" to 0xFFF298D4, "CUDDLY" to 0xFFFECEE6,
        "IN_LOVE" to 0xFFD5749F, "LOVED" to 0xFFFEAAC4, "FLIRTY" to 0xFFF38AA2
    ),
    MoodFamily.JOY to listOf(
        "HOPEFUL" to 0xFFF8AF3D, "SILLY" to 0xFFFFC260, "HAPPY" to 0xFFE1A51F, "PLAYFUL" to 0xFFFEE1A6,
        "AMAZING" to 0xFFFFD97B, "PROUD" to 0xFFEBC23E, "EXCITED" to 0xFFD7B62A, "MOTIVATED" to 0xFFF0D653
    ),
    MoodFamily.WONDER to listOf(
        "CONFUSED" to 0xFF6FE6D6, "FOCUSED" to 0xFF47C6C1, "SURPRISED" to 0xFF10A6AC, "CURIOUS" to 0xFF8AF1FF,
        "INSPIRED" to 0xFF5DD1EB, "ADVENTUROUS" to 0xFF40B0D2
    ),
    MoodFamily.CALM to listOf(
        "COZY" to 0xFF9EC36D, "OKAY" to 0xFF7AA95A, "NEUTRAL" to 0xFFB4F2A5, "CONTENT" to 0xFF8FD791,
        "RELAXED" to 0xFF6ABC7F, "PEACEFUL" to 0xFF43A26D, "SAFE" to 0xFF81E9B8
    ),
    MoodFamily.QUIET to listOf(
        "PENSIVE" to 0xFF6DB9FF, "EMPTY" to 0xFFB0D2FF, "SAD" to 0xFF5E87D7, "LONELY" to 0xFF859FF6,
        "BORED" to 0xFFB1BBFF, "TIRED" to 0xFFDADAFF, "DISAPPOINTED" to 0xFF9987E0
    ),
    MoodFamily.TENSION to listOf(
        "ANGRY" to 0xFFE06965, "JEALOUS" to 0xFFF77F6F, "ANNOYED" to 0xFFFE9F89, "FRUSTRATED" to 0xFFFFC0AC,
        "STRESSED" to 0xFFD16634, "OVERWHELMED" to 0xFFE67D40, "ANXIOUS" to 0xFFFA944D, "SICK" to 0xFFFEB47A,
        // Wenn der Körper nicht mitmacht: gedämpfte Erdtöne hinter dem Fächer
        "EXHAUSTED" to 0xFFA68D76, "DRAINED" to 0xFFC1AE91, "RUN_DOWN" to 0xFFCE8987, "UNWELL" to 0xFFC8975D, "IN_PAIN" to 0xFFB98415
    )
)

/** Die Gefühle je Bereich in der Reihenfolge des Farbfächers. */
val MoodIdsByFamily: Map<MoodFamily, List<String>> = MoodFans.associate { (family, moods) -> family to moods.map { it.first } }

private val MoodFamilies: Map<String, MoodFamily> = MoodFans.flatMap { (family, moods) -> moods.map { it.first to family } }.toMap()

/** Eigener Ton je Gefühl. */
val MoodColors: Map<String, Color> = MoodFans.flatMap { (_, moods) -> moods.map { (id, argb) -> id to Color(argb) } }.toMap()

fun moodFamilyOf(id: String?): MoodFamily? = id?.let { MoodFamilies[it] }

/** Ton des Gefühls; null bei einem unbekannten Bezeichner (zum Beispiel ein neueres Gefühl vom Partner mit älterer App). */
fun moodColorOf(id: String?): Color? = id?.let { MoodColors[it] }

/** Farbname je Gefühl („Himbeere“, „Terrakotta“): steht neben dem Gefühl, nie statt seiner (Stimmungsblatt, Lampe der anderen Person, Bildschirmleser). */
private val MoodColorNames: Map<String, Int> = mapOf(
    "LONGING" to R.string.mood_color_longing,
    "GRATEFUL" to R.string.mood_color_grateful,
    "CUTE" to R.string.mood_color_cute,
    "CUDDLY" to R.string.mood_color_cuddly,
    "IN_LOVE" to R.string.mood_color_in_love,
    "LOVED" to R.string.mood_color_loved,
    "FLIRTY" to R.string.mood_color_flirty,
    "HOPEFUL" to R.string.mood_color_hopeful,
    "SILLY" to R.string.mood_color_silly,
    "HAPPY" to R.string.mood_color_happy,
    "PLAYFUL" to R.string.mood_color_playful,
    "AMAZING" to R.string.mood_color_amazing,
    "PROUD" to R.string.mood_color_proud,
    "EXCITED" to R.string.mood_color_excited,
    "MOTIVATED" to R.string.mood_color_motivated,
    "CONFUSED" to R.string.mood_color_confused,
    "FOCUSED" to R.string.mood_color_focused,
    "SURPRISED" to R.string.mood_color_surprised,
    "CURIOUS" to R.string.mood_color_curious,
    "INSPIRED" to R.string.mood_color_inspired,
    "ADVENTUROUS" to R.string.mood_color_adventurous,
    "COZY" to R.string.mood_color_cozy,
    "OKAY" to R.string.mood_color_okay,
    "NEUTRAL" to R.string.mood_color_neutral,
    "CONTENT" to R.string.mood_color_content,
    "RELAXED" to R.string.mood_color_relaxed,
    "PEACEFUL" to R.string.mood_color_peaceful,
    "SAFE" to R.string.mood_color_safe,
    "PENSIVE" to R.string.mood_color_pensive,
    "EMPTY" to R.string.mood_color_empty,
    "SAD" to R.string.mood_color_sad,
    "LONELY" to R.string.mood_color_lonely,
    "BORED" to R.string.mood_color_bored,
    "TIRED" to R.string.mood_color_tired,
    "DISAPPOINTED" to R.string.mood_color_disappointed,
    "ANGRY" to R.string.mood_color_angry,
    "JEALOUS" to R.string.mood_color_jealous,
    "ANNOYED" to R.string.mood_color_annoyed,
    "FRUSTRATED" to R.string.mood_color_frustrated,
    "STRESSED" to R.string.mood_color_stressed,
    "OVERWHELMED" to R.string.mood_color_overwhelmed,
    "ANXIOUS" to R.string.mood_color_anxious,
    "SICK" to R.string.mood_color_sick,
    "EXHAUSTED" to R.string.mood_color_exhausted,
    "DRAINED" to R.string.mood_color_drained,
    "RUN_DOWN" to R.string.mood_color_run_down,
    "UNWELL" to R.string.mood_color_unwell,
    "IN_PAIN" to R.string.mood_color_in_pain
)

/** Der Farbname des Gefühls als Textressource; null bei einem unbekannten Bezeichner. */
@StringRes
fun moodColorNameOf(id: String?): Int? = id?.let { MoodColorNames[it] }

/** Schrift auf einem Gefühlston (gewählter Chip): dunkel, trägt auf allen 48 Tönen mit mindestens 4,5 : 1. */
val MoodOnColor = Color(0xFF1B0B2B)

/** Dunklere Kante desselben Tons, damit helle Töne auf hellem Grund (Punkt, Lampe) nicht verschwimmen. */
fun moodEdge(color: Color): Color = lerp(color, MoodOnColor, 0.4f)
