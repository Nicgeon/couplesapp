package de.nicgeon.couplesapp.pet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Entwurf-Maße: Die Ecke ist 300 hoch gezeichnet und wird mit der tatsächlichen Höhe skaliert (die Quiz-Warteseite nimmt 200). */
private const val ROOM_DESIGN_H = 300f

/** Was die Zimmerecke der Detailseite zusätzlich zeigt: Stimmung als Chip, Napf (gefüllt oder leer) und den Ball (beim Fressen und Spielen bringt die Pose des Tiers ihren eigenen Napf und Knäuel mit, dann entfallen die auf dem Boden). Ohne sie (Quiz-Warteseite) bleibt es bei Zimmer, Lampe und Tier. */
internal class PetCornerExtras(
    val label: String, val dot: Color, val bowlFull: Boolean, val showBowl: Boolean = true, val showBall: Boolean = true,
    // Tippen auf Napf/Ball/Tier startet die Aktion; null, wenn sie gerade nicht geht (Wartezeit, beschäftigt) oder auf der Quiz-Warteseite
    val onBowl: (() -> Unit)? = null, val onBall: (() -> Unit)? = null, val onPet: (() -> Unit)? = null,
    /** Farbe des Lampenlichts; null = die Farbe des Punkts (Hunger, traurig, frisst, spielt). Geht es dem Tier gut, leuchtet die Lampe honigfarben */
    val light: Color? = null
)

/**
 * Zimmerecke mit dem Haustier im Stil des Wohnzimmers: Wand, Fliesenboden mit Sockelleiste, gesteppter Teppich, Hängelampe,
 * das Tier sitzt im Lampenlicht auf dem Teppich. Auch auf der Quiz-Warteseite genutzt.
 */
@Composable
internal fun PetCorner(
    species: String,
    description: String,
    pose: PetPose,
    modifier: Modifier = Modifier,
    height: Dp = 300.dp,
    petSize: Dp = 210.dp,
    extras: PetCornerExtras? = null,
    phase: Int = LocalPetPhase.current
) {
    val e = CouplesTheme.extras
    val dark = e.isDark
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(MaterialTheme.shapes.large)
    ) {
        // Der Lichtschein der Lampe nimmt die Stimmungsfarbe des Tiers an (ohne Stimmung: Honig)
        val glow = extras?.light ?: extras?.dot ?: e.honey
        Canvas(Modifier.matchParentSize()) { drawPetRoom(e, size.height / ROOM_DESIGN_H, glow) }
        // Fellfarbe und Outfit des Paars (Shop) kommen über LocalShopLook; ohne Wahl bleiben die Farben der Grafik
        // Am Jahrestag trägt das Tier auch hier seinen Partyhut, am Valentinstag den Haarreif (wie im Sessel der Wohnzimmer-Szene, nur größer); er wippt mit dem Kopf
        PetImage(
            species, pose, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).size(petSize), contentDescription = description, phase = phase,
            head = de.nicgeon.couplesapp.home.LocalHeadDeco.current
        )
        if (extras != null) {
            if (extras.showBowl) PetBowl(extras.bowlFull, Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 20.dp))
            if (extras.showBall) PetBall(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 22.dp))
            // Der Name der Stimmung steht schon in der Beschreibung des Tiers
            PetMoodChip(extras, Modifier.align(Alignment.TopStart).padding(14.dp).clearAndSetSemantics {})
            // Tippflächen über den Elementen (nur wenn die Aktion bereit ist): Napf füttern, Ball spielen, Tier streicheln
            extras.onBowl?.let { if (extras.showBowl) TapZone(Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 10.dp).size(66.dp, 58.dp), t(R.string.pet_fuettern), it) }
            extras.onBall?.let { if (extras.showBall) TapZone(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 12.dp).size(60.dp, 58.dp), t(R.string.pet_spielen), it) }
            extras.onPet?.let { TapZone(Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.42f).height(150.dp).padding(bottom = 18.dp), t(R.string.pet_streicheln), it) }
        }
    }
}

/** Unsichtbare Tippfläche über einem gezeichneten Element (mindestens 48 dp, mit Bildschirmleser-Text). */
@Composable
private fun TapZone(modifier: Modifier, label: String, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label })
}

@Composable
private fun PetMoodChip(extras: PetCornerExtras, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.clip(CircleShape).background(scheme.surface.copy(alpha = 0.92f)).padding(start = 11.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(9.dp).background(extras.dot, CircleShape))
        Text(extras.label, style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
    }
}

/** Das Zimmer in Entwurfsmaßen, [k] = tatsächliche Höhe / 300. */
private fun DrawScope.drawPetRoom(e: CouplesExtras, k: Float, glowColor: Color) {
    val w = size.width
    val h = size.height
    drawRect(e.wall)

    val floorH = 118f * k
    val floorTop = h - floorH
    drawRect(e.floor, Offset(0f, floorTop), Size(w, floorH))
    // Fliesenfugen: zwei waagerechte, dazu senkrechte alle 70
    val line = 2f * k
    drawRect(e.floorLine, Offset(0f, floorTop + 40f * k), Size(w, line))
    drawRect(e.floorLine, Offset(0f, floorTop + 84f * k), Size(w, line))
    var x = 0f
    while (x < w) { drawRect(e.floorLine, Offset(x, floorTop), Size(line, floorH)); x += 70f * k }
    drawRect(e.baseboard, Offset(0f, floorTop - 10f * k), Size(w, 10f * k))

    // Lichtschein der Lampe rechts oben und hinter dem Tier, in der Stimmungsfarbe des Tiers
    val glow = glowColor.copy(alpha = 0.30f)
    drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(w - 100f * k, 120f * k), 130f * k), 130f * k, Offset(w - 100f * k, 120f * k))
    drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(w / 2f, 159f * k), 150f * k), 150f * k, Offset(w / 2f, 159f * k))

    // Teppich mit gesteppter Kante, wie im Wohnzimmer
    drawRoundRect(e.rug, Offset(26f * k, h - 100f * k), Size(w - 52f * k, 88f * k), CornerRadius(44f * k))
    drawRoundRect(
        e.rugRing.copy(alpha = 0.8f), Offset(50f * k, h - 91f * k), Size(w - 100f * k, 70f * k), CornerRadius(35f * k),
        style = Stroke(3f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f * k, 7f * k)))
    )

    drawPetLamp(e, w - 46f * k - 70f * k, k)
}

/** Hängelampe wie im Entwurf (70 × 92): Kabel, Schirm in Honig, Lippe, Birne. */
private fun DrawScope.drawPetLamp(e: CouplesExtras, left: Float, k: Float) {
    val shade = if (e.isDark) Color(0xFFE6B02A) else Color(0xFFE3A92A)
    val lip = if (e.isDark) Color(0xFFB98A1E) else Color(0xFFB9831A)
    drawLine(e.cord, Offset(left + 35f * k, 0f), Offset(left + 35f * k, 46f * k), 2.5f * k)
    val body = Path().apply {
        moveTo(left + 10f * k, 70f * k)
        cubicTo(left + 10f * k, 54f * k, left + 22f * k, 46f * k, left + 35f * k, 46f * k)
        cubicTo(left + 48f * k, 46f * k, left + 60f * k, 54f * k, left + 60f * k, 70f * k)
        close()
    }
    drawPath(body, shade)
    drawRoundRect(lip, Offset(left + 12f * k, 68f * k), Size(46f * k, 5f * k), CornerRadius(2.5f * k))
    drawCircle(Color(0xFFFFE9B0), 6f * k, Offset(left + 35f * k, 79f * k))
}

/** Napf auf dem Boden: gefüllt mit Futter oder leer, je nach Sattheit (Entwurf 60 × 42). */
@Composable
private fun PetBowl(full: Boolean, modifier: Modifier) {
    val e = CouplesTheme.extras
    val dark = e.isDark
    val body = if (dark) Color(0xFFB55A80) else Color(0xFFD9547E)
    val inner = if (dark) Color(0xFF7E3858) else Color(0xFFA83A60)
    val kibble = if (dark) Color(0xFFD9A15A) else Color(0xFFB9741A)
    val shadow = Color.Black.copy(alpha = if (dark) 0.35f else 0.16f)
    val cd = t(if (full) R.string.pet_bowl_full else R.string.pet_bowl_empty)
    Canvas(modifier.size(60.dp, 42.dp).semantics { contentDescription = cd }) {
        scale(size.width / 60f, pivot = Offset.Zero) {
            drawOval(shadow, Offset(4f, 33f), Size(52f, 8f))
            val p = Path().apply {
                moveTo(6f, 19f); lineTo(54f, 19f); lineTo(50f, 34f)
                cubicTo(49.4f, 36.2f, 47.4f, 37.6f, 45.2f, 37.6f); lineTo(14.8f, 37.6f)
                cubicTo(12.6f, 37.6f, 10.6f, 36.2f, 10f, 34f); close()
            }
            drawPath(p, body)
            drawOval(inner, Offset(6f, 13.5f), Size(48f, 11f))
            if (full) listOf(20f to 15f, 29f to 12.5f, 38f to 15f, 25f to 17.5f, 33f to 17.5f).forEach { (cx, cy) -> drawCircle(kibble, 3.4f, Offset(cx, cy)) }
            drawLine(Color.White.copy(alpha = 0.28f), Offset(12f, 21.5f), Offset(15.6f, 32.5f), 2f, StrokeCap.Round)
        }
    }
}

/** Ball neben dem Teppich (Entwurf 42 × 42). */
@Composable
private fun PetBall(modifier: Modifier) {
    val dark = CouplesTheme.extras.isDark
    val fill = if (dark) Color(0xFF4FB0BE) else Color(0xFF2F97A6)
    val shadow = Color.Black.copy(alpha = if (dark) 0.35f else 0.16f)
    val cd = t(R.string.pet_ball)
    Canvas(modifier.size(42.dp).semantics { contentDescription = cd }) {
        scale(size.width / 42f, pivot = Offset.Zero) {
            drawOval(shadow, Offset(6f, 33.6f), Size(30f, 6.8f))
            drawCircle(fill, 16f, Offset(21f, 20f))
            val a = Path().apply { moveTo(6f, 15f); cubicTo(16f, 20f, 26f, 20f, 36f, 15f) }
            drawPath(a, Color.White.copy(alpha = 0.85f), style = Stroke(2.6f, cap = StrokeCap.Round))
            val b = Path().apply { moveTo(21f, 4f); cubicTo(16f, 10f, 16f, 30f, 21f, 36f) }
            drawPath(b, Color.White.copy(alpha = 0.45f), style = Stroke(2f, cap = StrokeCap.Round))
        }
    }
}
