package de.nicgeon.couplesapp.adventure

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Symbol und Ton einer Art (wie im Entwurf: Lernen Violett, Draußen Salbei, Kochen Honig, Kultur Türkis, Nervenkitzel Rosé, Zu Hause Dämmerblau). */
@Composable
internal fun adventureLook(category: String): Pair<ImageVector, Color> {
    val e = CouplesTheme.extras
    return when (category) {
        "learn" -> Icons.AutoMirrored.Outlined.MenuBook to e.violet
        "outdoor" -> Icons.Outlined.Landscape to e.sage
        "cook" -> Icons.Outlined.Restaurant to e.honey
        "culture" -> Icons.Outlined.TheaterComedy to (if (e.isDark) Color(0xFF7CC6D1) else Color(0xFF1B717C))
        "thrill" -> Icons.Outlined.Bolt to e.rose
        else -> Icons.Outlined.Weekend to e.dusk
    }
}

/** Die getönte Fläche einer Art (im Dunkeln kräftiger, damit sie sich vom Grund abhebt, ohne zu blenden). */
@Composable
internal fun adventureTint(tone: Color): Color = tone.copy(alpha = if (CouplesTheme.extras.isDark) 0.24f else 0.16f)

/** Kopf einer Karte: Fläche in der Farbe der Art, großes Symbol ([big] mittig, sonst rechts), kleine Punkte und das Schild der Art. */
@Composable
internal fun CardHead(category: String, height: Dp, big: Boolean = false, modifier: Modifier = Modifier) {
    val (icon, tone) = adventureLook(category)
    val tint = adventureTint(tone)
    val surface = androidx.compose.material3.MaterialTheme.colorScheme.surface
    Box(modifier.fillMaxWidth().height(height).background(tint).clearAndSetSemantics { }) {
        Canvas(Modifier.fillMaxSize()) {
            listOf(Triple(0.09f, 0.24f, 3f), Triple(0.9f, 0.3f, 4f), Triple(0.82f, 0.75f, 2.5f), Triple(0.2f, 0.8f, 2f)).forEach { (fx, fy, r) ->
                drawCircle(tone.copy(alpha = 0.35f), r * density, Offset(size.width * fx, size.height * fy))
            }
        }
        Icon(
            icon, contentDescription = null, tint = tone,
            modifier = Modifier.align(if (big) Alignment.Center else Alignment.CenterEnd).padding(end = if (big) 0.dp else 18.dp).size(if (big) 54.dp else 38.dp)
        )
        Surface(shape = CircleShape, color = surface, contentColor = tone, modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
            Text(t(AdventureLogic.categoryLabel(category)), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
}

/** Ein Stempel des Passes: voll in der Farbe der Art mit Zahl, sonst gestrichelt und leer. */
@Composable
internal fun Stamp(category: String, count: Int, size: Dp = 54.dp) {
    val (icon, tone) = adventureLook(category)
    val on = count > 0
    val line = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
    val muted = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.size(size + 8.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size).clip(CircleShape).background(if (on) adventureTint(tone) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 2.5.dp.toPx()
                drawCircle(if (on) tone else line, this.size.minDimension / 2f - w / 2f, center, style = Stroke(w, pathEffect = if (on) null else PathEffect.dashPathEffect(floatArrayOf(8f, 7f))))
            }
            Icon(icon, contentDescription = null, tint = if (on) tone else muted, modifier = Modifier.size(size * 0.46f))
        }
        if (on) {
            Box(Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(tone), contentAlignment = Alignment.Center) {
                Text("$count", color = androidx.compose.material3.MaterialTheme.colorScheme.surface, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/**
 * Der gepackte Rucksack der Szene in Objektkoordinaten (Breite [BACKPACK_W], Höhe [BACKPACK_H]): Riemen, Körper, Klappe, Tasche, Schnalle, eine Isomatte
 * oben und eine Karte, die links herausschaut. [waiting]: ein Vorschlag wartet, die Karte trägt dann einen rosé Punkt.
 */
internal const val BACKPACK_W = 52f
internal const val BACKPACK_H = 66f

internal fun DrawScope.drawBackpack(dark: Boolean, waiting: Boolean) {
    val body = if (dark) Color(0xFFC98A2E) else Color(0xFFE9A23B)
    val shade = if (dark) Color(0xFF8E5F1C) else Color(0xFFB9741A)
    val strap = if (dark) Color(0xFF6B4430) else Color(0xFF8E5F3A)
    val pocket = if (dark) Color(0xFFE9A23B) else Color(0xFFF3BA5D)
    // Schatten auf dem Boden
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(4f, BACKPACK_H - 6f), Size(48f, 10f))
    // Tragegriff
    drawPath(Path().apply { moveTo(18f, 18f); cubicTo(18f, 6f, 38f, 6f, 38f, 18f) }, strap, style = Stroke(4f))
    // Karte, die links herausschaut
    rotate(-14f, Offset(12f, 16f)) {
        drawRoundRect(Color.White, Offset(2f, 2f), Size(20f, 27f), CornerRadius(3f))
        drawRoundRect(Color(0xFFDDD2EE), Offset(2f, 2f), Size(20f, 27f), CornerRadius(3f), style = Stroke(1.5f))
        drawRoundRect(if (waiting) Color(0xFFD9547E) else Color(0xFFB9AEDB), Offset(5f, 5f), Size(14f, 10f), CornerRadius(2f))
        drawLine(Color(0xFFB9AEDB), Offset(5f, 19f), Offset(19f, 19f), 1.4f)
        drawLine(Color(0xFFB9AEDB), Offset(5f, 23f), Offset(15f, 23f), 1.4f)
    }
    // Körper, Klappe, Tasche, Schnalle
    drawRoundRect(body, Offset(8f, 16f), Size(42f, 50f), CornerRadius(13f))
    drawLine(shade, Offset(8f, 35f), Offset(50f, 35f), 2.5f)
    drawRoundRect(pocket, Offset(16f, 42f), Size(26f, 17f), CornerRadius(6f))
    drawRoundRect(shade, Offset(16f, 42f), Size(26f, 17f), CornerRadius(6f), style = Stroke(2f))
    drawRoundRect(shade, Offset(25f, 29f), Size(8f, 10f), CornerRadius(2f))
    // Isomatte oben
    drawRoundRect(Color(0xFF5FA77C), Offset(11f, 9f), Size(36f, 9f), CornerRadius(4.5f))
    drawLine(Color(0xFF3F7A57), Offset(15f, 13.5f), Offset(43f, 13.5f), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
}

/** Kleine Karte in der Ecke einer Zeile: rund, getönt, mit dem Symbol der Art. */
@Composable
internal fun CategoryBadge(category: String, size: Dp = 42.dp) {
    val (icon, tone) = adventureLook(category)
    Box(Modifier.size(size).clip(RoundedCornerShape(15.dp)).background(adventureTint(tone)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(size * 0.52f))
    }
}
