package de.nicgeon.couplesapp.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.size
import androidx.glance.layout.padding
import androidx.glance.layout.fillMaxSize
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign as GlanceTextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.text.style.TextAlign
import androidx.glance.layout.Alignment
import de.nicgeon.couplesapp.MainActivity
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.BricolageFamily
import de.nicgeon.couplesapp.core.theme.CaveatFamily

// ---------------------------------------------------------------- Farben (aus dem Entwurf „Widgets“, gleiche Töne wie die App)

/** Die Farben der Widgets in einem Thema. Wand und Boden stammen aus der Szene der App ([de.nicgeon.couplesapp.core.theme.couplesExtras]). */
class WidgetColors(
    val dark: Boolean,
    val surface: Color, val line: Color, val text: Color, val sub: Color, val primary: Color, val onPrimary: Color, val soft: Color, val softText: Color, val track: Color,
    val rose: Color, val roseSoft: Color, val honey: Color, val honeySoft: Color, val sage: Color, val sageSoft: Color,
    val wall: Color, val paper: Color, val paperInk: Color
) {
    /** Farbe und Fläche einer Berührung: Kuss rosé, Anstupsen salbei, Gedanke violett, Umarmung honig. */
    fun touchColor(kind: String): Color = when (kind) { "kiss" -> rose; "nudge" -> sage; "hug" -> honey; else -> primary }
    fun touchSoft(kind: String): Color = when (kind) { "kiss" -> roseSoft; "nudge" -> sageSoft; "hug" -> honeySoft; else -> soft }

    /** Kachel in der Farbe einer Stimmung: 22 % der Stimmungsfarbe auf der Kartenfläche. */
    fun moodTile(mood: Color): Color = lerp(surface, mood, 0.22f)
}

private val LightColors = WidgetColors(
    dark = false, surface = Color(0xFFFFFFFF), line = Color(0xFFDDD2EE), text = Color(0xFF251B3A), sub = Color(0xFF62577D), primary = Color(0xFF7A52D6),
    onPrimary = Color(0xFFFFFFFF), soft = Color(0xFFE9E0FA), softText = Color(0xFF4B2F94), track = Color(0xFFEDE6F7),
    rose = Color(0xFFD9547E), roseSoft = Color(0xFFFBE3EA), honey = Color(0xFFE9A23B), honeySoft = Color(0xFFFFF3DD), sage = Color(0xFF4F8A66), sageSoft = Color(0xFFE1F1E8),
    wall = Color(0xFFEADFF7), paper = Color(0xFFFFFBF1), paperInk = Color(0xFF7A4A10)
)

private val DarkColors = WidgetColors(
    dark = true, surface = Color(0xFF251C42), line = Color(0xFF3F3270), text = Color(0xFFF1ECFF), sub = Color(0xFFB9AEDB), primary = Color(0xFFB79CFF),
    onPrimary = Color(0xFF241A4D), soft = Color(0xFF3A2C6E), softText = Color(0xFFD9CCFF), track = Color(0xFF3F3270),
    rose = Color(0xFFF28BA8), roseSoft = Color(0xFF4A2A44), honey = Color(0xFFF2B75B), honeySoft = Color(0xFF3A2F2A), sage = Color(0xFF8CC4A0), sageSoft = Color(0xFF253A33),
    wall = Color(0xFF2A2050), paper = Color(0xFFF1E8D6), paperInk = Color(0xFF5A3A10)
)

fun widgetColors(dark: Boolean): WidgetColors = if (dark) DarkColors else LightColors

/** Dunkle Schrift auf dem hellen Papier des Zettels, in beiden Themen. */
val PaperText = Color(0xFF3A2410)

// ---------------------------------------------------------------- Tippziele

/** Wohin ein Tipp auf ein Widget oder eine Mitteilung führt (siehe AppViewModel.requestTarget und HomeScreen). */
object WidgetTarget {
    const val HOME = "home"
    const val MOOD = "mood"
    const val STREAK = "streak"
    const val PET = "pet"
    const val DAILY = "daily"
    const val COUNTDOWN = "countdown"
    const val QUIZ = "quiz"
    const val KITCHEN = "kitchen"
    const val TOUCH = "touch"
    const val MEMORIES = "memories"
    const val POINTS = "points"
    /** Die Story des Wochenrückblicks (Meldung „Euer Wochenrückblick ist da“) */
    const val REVIEW = "review"
    /** Die Pinnwand in der Küche (Meldungen zu Träumen und Zielen) */
    const val DREAMS = "dreams"
    /** Das gerade offene Wochengespräch (Meldungen „versiegelt“ und „Briefe offen“) */
    const val WEEK_TALK = "week_talk"
    /** Die Abenteuer-Karten (Meldungen zu Vorschlägen, Zusagen, Erlebtem) */
    const val ADVENTURES = "adventures"
    /** Das Dankbarkeitsglas (Meldungen zu Zetteln und Herzen) */
    const val THANKS = "thanks"
    /** Die guten Nachrichten (Meldungen zu neuen Nachrichten und Antworten; öffnet die neueste, die auf mich wartet) */
    const val GOOD_NEWS = "good_news"
    const val QUARREL = "quarrel"
    /** Zusammen offline (die Frage, „ist dabei“, das Ende) */
    const val OFFLINE = "offline"
    val ALL = setOf(HOME, MOOD, STREAK, PET, DAILY, COUNTDOWN, QUIZ, KITCHEN, TOUCH, MEMORIES, POINTS, REVIEW, DREAMS, WEEK_TALK, ADVENTURES, THANKS, GOOD_NEWS, QUARREL, OFFLINE)
    fun isValid(target: String?): Boolean = target != null && target in ALL
}

/**
 * Der Intent, der die App auf [target] öffnet. Die Adresse macht jeden Intent einzigartig (Intents unterscheiden sich sonst nicht
 * nach Zusatzangaben, und zwei Widgets bekämen dieselbe PendingIntent).
 */
fun targetIntent(context: Context, target: String): Intent = Intent(context, MainActivity::class.java).apply {
    action = MainActivity.ACTION_OPEN_TARGET
    data = Uri.parse("couplesapp://open/$target")
    putExtra(MainActivity.EXTRA_TARGET, target)
    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
}

fun openTarget(context: Context, target: String): Action = actionStartActivity(targetIntent(context, target))

// ---------------------------------------------------------------- Glance-Bausteine

/** Welche abgerundeten Flächen es gibt (res/drawable/widget_round_<dp>); andere Radien fallen auf die nächste größere. */
private val ROUND_RADII = listOf(4, 6, 13, 16, 17, 18, 20, 22, 28)

private fun roundDrawable(radiusDp: Int): Int = when (ROUND_RADII.firstOrNull { it >= radiusDp } ?: 28) {
    4 -> R.drawable.widget_round_4
    6 -> R.drawable.widget_round_6
    13 -> R.drawable.widget_round_13
    16 -> R.drawable.widget_round_16
    17 -> R.drawable.widget_round_17
    18 -> R.drawable.widget_round_18
    20 -> R.drawable.widget_round_20
    22 -> R.drawable.widget_round_22
    else -> R.drawable.widget_round_28
}

/**
 * Eine abgerundete, einfarbige Fläche mit Inhalt. Die Rundung steckt in einem getönten Bild unter dem Inhalt, so sieht sie auf jeder Android-Version
 * gleich aus (`cornerRadius` von Glance gilt erst ab Android 12). Tippen, Größe und Abstand außen gehören in [modifier], Abstände des Inhalts in diesen selbst.
 */
@Composable
internal fun RoundBox(
    color: Color, radius: Int, modifier: GlanceModifier = GlanceModifier, contentAlignment: Alignment = Alignment.TopStart, content: @Composable () -> Unit = {}
) {
    Box(modifier = modifier, contentAlignment = contentAlignment) {
        Image(
            ImageProvider(roundDrawable(radius)), contentDescription = null, colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(color)),
            contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize()
        )
        content()
    }
}

/**
 * Wurzel jedes Widgets: Grund, Rundung und (wenn gewünscht) ein Tipp auf die ganze Fläche. [background] kann [Color.Transparent] sein, wenn ein
 * Bild die ganze Fläche füllt (es trägt seine runden Ecken selbst).
 */
@Composable
internal fun WidgetRoot(
    c: WidgetColors, action: Action?, description: String?, background: Color = c.surface, padding: Dp = 14.dp, content: @Composable () -> Unit
) {
    var modifier = GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(WIDGET_RADIUS_DP.dp)
    if (description != null) modifier = modifier.semantics { contentDescription = description }
    if (action != null) modifier = modifier.clickable(action)
    Box(modifier = modifier) {
        if (background != Color.Transparent) {
            Image(
                ImageProvider(R.drawable.widget_round_28), contentDescription = null, colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(background)),
                contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize()
            )
        }
        Box(modifier = GlanceModifier.fillMaxSize().padding(padding)) { content() }
    }
}

@Composable
internal fun GText(
    text: String, color: Color, size: Float, bold: Boolean = false, align: GlanceTextAlign = GlanceTextAlign.Start, maxLines: Int = 1, modifier: GlanceModifier = GlanceModifier
) {
    Text(
        text, modifier = modifier, maxLines = maxLines,
        style = TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = if (bold) GlanceFontWeight.Bold else GlanceFontWeight.Medium, textAlign = align)
    )
}

/** Ein Bild mit seiner Größe in dp (die Bilder haben je nach Bildschirmdichte unterschiedlich viele Bildpunkte). */
class Art(val bitmap: Bitmap, val wDp: Float, val hDp: Float)

@Composable
internal fun ArtImage(art: Art, description: String?, modifier: GlanceModifier = GlanceModifier) {
    Image(ImageProvider(art.bitmap), contentDescription = description, modifier = modifier.size(art.wDp.dp, art.hDp.dp), contentScale = ContentScale.Fit)
}

/** Ein Bild, das die ganze Fläche des Widgets füllt (Haustier-Ecke, Kalender-Wand, Wohnzimmer). */
@Composable
internal fun FullBleedImage(art: Art, description: String?, modifier: GlanceModifier = GlanceModifier) {
    Image(ImageProvider(art.bitmap), contentDescription = description, modifier = modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

internal fun art(context: Context, bitmap: Bitmap): Art {
    val d = context.resources.displayMetrics.density
    return Art(bitmap, bitmap.width / d, bitmap.height / d)
}

/** Fertig gesetzter Text in einer der App-Schriften (siehe [WidgetArt.text]); Breite und Höhe ergeben sich aus dem Text. */
internal fun textArt(
    context: Context, text: String, family: FontFamily, weight: FontWeight, sizeSp: Float, color: Color, maxWidthDp: Float,
    maxLines: Int = 1, align: TextAlign = TextAlign.Start, lineHeightSp: Float = 0f
): Art {
    val bitmap = WidgetArt.text(context, text, family, weight, sizeSp, color, maxWidthDp, maxLines, align, lineHeightSp)
    return art(context, bitmap)
}

/** Zahlen und Titel: Bricolage Grotesque, extrafett. */
internal fun numberArt(context: Context, text: String, sizeSp: Float, color: Color, maxWidthDp: Float = 200f): Art =
    textArt(context, text, BricolageFamily, FontWeight.ExtraBold, sizeSp, color, maxWidthDp)

/** Die Handschrift des Zettels (Caveat). */
internal fun handArt(context: Context, text: String, sizeSp: Float, color: Color, maxWidthDp: Float, maxLines: Int, lineHeightSp: Float): Art =
    textArt(context, text, CaveatFamily, FontWeight.Bold, sizeSp, color, maxWidthDp, maxLines, TextAlign.Start, lineHeightSp)

/** Aus dem DpSize eines Widgets: ob es breit genug für die Querform ist (ab etwa drei Zellen). */
internal fun DpSize.isWide(): Boolean = width >= 250.dp

// ---------------------------------------------------------------- Nicht angemeldet, kein Partner

/**
 * Ohne Anmeldung oder ohne Partner gibt es nichts zu zeigen: ein ruhiger Hinweis, der die App öffnet. Sonst der Inhalt des Widgets.
 * Ein Widget zeigt nie Inhalte eines früheren Kontos: Beim Abmelden wird der Stand gelöscht.
 */
@Composable
internal fun WidgetGate(input: WidgetInput, c: WidgetColors, content: @Composable () -> Unit) {
    val message = when {
        !input.snap.loggedIn -> de.nicgeon.couplesapp.core.i18n.t(de.nicgeon.couplesapp.R.string.widget_bitte_in_der_app_einloggen)
        input.snap.updatedAt == 0L -> de.nicgeon.couplesapp.core.i18n.t(de.nicgeon.couplesapp.R.string.widget_loading)
        !input.snap.hasPartner -> de.nicgeon.couplesapp.core.i18n.t(de.nicgeon.couplesapp.R.string.widget_no_partner)
        else -> null
    }
    if (message == null) { content(); return }
    val context = androidx.glance.LocalContext.current
    WidgetRoot(c, openTarget(context, WidgetTarget.HOME), message) {
        androidx.glance.layout.Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = androidx.glance.layout.Alignment.Vertical.CenterVertically,
            horizontalAlignment = androidx.glance.layout.Alignment.Horizontal.CenterHorizontally
        ) {
            RoundBox(c.primary, 16, GlanceModifier.size(48.dp), Alignment.Center) {
                Image(
                    ImageProvider(de.nicgeon.couplesapp.R.drawable.ic_lightbulb), contentDescription = null,
                    colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(c.onPrimary)), modifier = GlanceModifier.size(26.dp)
                )
            }
            androidx.glance.layout.Spacer(GlanceModifier.size(8.dp))
            GText(message, c.text, 14f, bold = true, align = GlanceTextAlign.Center, maxLines = 3)
        }
    }
}

/** „Stand 14:02“, wenn der letzte Versuch zu laden gescheitert ist: der Stand stammt dann aus dem Zwischenspeicher. */
@Composable
internal fun StaleNote(input: WidgetInput, c: WidgetColors, modifier: GlanceModifier = GlanceModifier) {
    val time = staleTime(input.snap) ?: return
    val formatted = java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(de.nicgeon.couplesapp.core.i18n.AppLocale.locale()).format(time)
    GText(de.nicgeon.couplesapp.core.i18n.t(de.nicgeon.couplesapp.R.string.widget_stale, formatted), c.sub, 11f, modifier = modifier)
}
