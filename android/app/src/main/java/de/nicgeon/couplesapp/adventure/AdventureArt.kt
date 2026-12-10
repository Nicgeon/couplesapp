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
import androidx.compose.ui.graphics.nativeCanvas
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
 * Der Rucksack der Szene in Objektkoordinaten (Breite [BACKPACK_W], Höhe [BACKPACK_H]), Lebendige Möbel: schlapp, wenn nichts geplant ist; eine Karte
 * steckt heraus, solange ein Vorschlag auf mich wartet ([PackView.card]); prall mit Schlafsack, Isomatte und Flasche, sobald ein Abenteuer angenommen
 * ist, der Anhänger zählt die Tage bis zum Termin; ein Aufnäher je erlebter Art. [sway]: Neigung in Grad um die Bodenmitte (Wippen).
 */
internal const val BACKPACK_W = 52f
internal const val BACKPACK_H = 66f

internal fun DrawScope.drawBackpack(dark: Boolean, look: de.nicgeon.couplesapp.home.PackView, sway: Float = 0f) {
    val body = if (dark) Color(0xFFC98A2E) else Color(0xFFE9A23B)
    val shade = if (dark) Color(0xFF8E5F1C) else Color(0xFFB9741A)
    val strap = if (dark) Color(0xFF6B4430) else Color(0xFF8E5F3A)
    val pocket = if (dark) Color(0xFFE9A23B) else Color(0xFFF3BA5D)
    val teal = if (dark) Color(0xFF6FCFD3) else Color(0xFF2F9FA6)
    val dusk = if (dark) Color(0xFF9DAEEA) else Color(0xFF5B6FB5)
    val slack = !look.packed && !look.card
    // Schatten auf dem Boden
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(2f, BACKPACK_H - 6f), Size(52f, 10f))
    rotate(sway, Offset(29f, BACKPACK_H)) {
        if (slack) {
            // Eingesunken: nichts drin, kein Gepäck oben, der Griff liegt flach
            drawPath(Path().apply { moveTo(20f, 36f); cubicTo(20f, 27f, 38f, 27f, 38f, 36f) }, strap, style = Stroke(4f))
            val sack = Path().apply { moveTo(8f, 66f); lineTo(50f, 66f); cubicTo(54f, 52f, 52f, 40f, 44f, 36f); lineTo(14f, 36f); cubicTo(6f, 40f, 4f, 52f, 8f, 66f); close() }
            drawPath(sack, body)
            val flap = Path().apply { moveTo(13f, 36f); lineTo(45f, 36f); cubicTo(46f, 44f, 40f, 50f, 29f, 50f); cubicTo(18f, 50f, 12f, 44f, 13f, 36f); close() }
            drawPath(flap, pocket)
            drawPath(flap, shade, style = Stroke(1.6f))
            drawLine(shade, Offset(14f, 58f), Offset(22f, 56f), 1.4f)
            drawLine(shade, Offset(36f, 57f), Offset(44f, 59f), 1.4f)
        } else {
            val packed = look.packed
            val w = if (packed) 48f else 42f
            val x0 = if (packed) 5f else 8f
            drawPath(Path().apply { moveTo(18f, 18f); cubicTo(18f, 6f, 38f, 6f, 38f, 18f) }, strap, style = Stroke(4f))
            if (look.card) {
                // Die Karte des Vorschlags steckt links heraus, rosé markiert
                rotate(-14f, Offset(12f, 16f)) {
                    drawRoundRect(Color.White, Offset(2f, 2f), Size(20f, 27f), CornerRadius(3f))
                    drawRoundRect(Color(0xFFDDD2EE), Offset(2f, 2f), Size(20f, 27f), CornerRadius(3f), style = Stroke(1.5f))
                    drawRoundRect(Color(0xFFD9547E), Offset(5f, 5f), Size(14f, 10f), CornerRadius(2f))
                    drawLine(Color(0xFFB9AEDB), Offset(5f, 19f), Offset(19f, 19f), 1.4f)
                    drawLine(Color(0xFFB9AEDB), Offset(5f, 23f), Offset(15f, 23f), 1.4f)
                }
            }
            if (packed) {
                // Flasche seitlich
                drawRoundRect(teal, Offset(47f, 30f), Size(8f, 20f), CornerRadius(3f))
                drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(48.5f, 27f), Size(5f, 4f), CornerRadius(1.5f))
                drawLine(Color.White.copy(alpha = 0.5f), Offset(49.5f, 33f), Offset(49.5f, 46f), 1.2f)
            }
            // Körper, Klappe, Tasche, Schnalle
            drawRoundRect(body, Offset(x0, 16f), Size(w, 50f), CornerRadius(if (packed) 16f else 13f))
            drawLine(shade, Offset(x0, 35f), Offset(x0 + w, 35f), 2.5f)
            drawRoundRect(pocket, Offset(16f, 42f), Size(26f, 17f), CornerRadius(6f))
            drawRoundRect(shade, Offset(16f, 42f), Size(26f, 17f), CornerRadius(6f), style = Stroke(2f))
            drawRoundRect(shade, Offset(25f, 29f), Size(8f, 10f), CornerRadius(2f))
            // Gepackt: ein Schlafsack über der Isomatte
            if (packed) {
                drawRoundRect(dusk, Offset(9f, 1f), Size(40f, 10f), CornerRadius(5f))
                drawLine(Color.White.copy(alpha = 0.35f), Offset(14f, 6f), Offset(44f, 6f), 1.2f)
            }
            drawRoundRect(Color(0xFF5FA77C), Offset(11f, 9f), Size(36f, 9f), CornerRadius(4.5f))
            drawLine(Color(0xFF3F7A57), Offset(15f, 13.5f), Offset(43f, 13.5f), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
        }
        // Aufnäher je erlebter Art (wie die Stempel im Pass)
        val spots = if (slack) listOf(14f to 54f, 44f to 54f, 22f to 61f, 36f to 61f, 29f to 54f, 29f to 61f)
        else listOf(14f to 24f, 44f to 24f, 12f to 52f, 46f to 52f, 29f to 63f, 29f to 22f)
        look.patches.take(spots.size).forEachIndexed { i, cat ->
            val (px, py) = spots[i]
            drawCircle(Color.White, 5.2f, Offset(px, py))
            drawCircle(adventureTone(cat, dark), 4.2f, Offset(px, py))
            drawCircle(Color.White.copy(alpha = 0.85f), 3.2f, Offset(px, py), style = Stroke(0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.2f, 1.2f))))
        }
        // Anhänger mit den Tagen bis zum Termin (gezeichnete Ziffern, Zahlen sind keine Inhalte)
        val days = look.days
        if (look.packed && days != null) {
            drawLine(if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D), Offset(38f, 12f), Offset(44f, 22f), 1f)
            rotate(-8f, Offset(44f, 22f)) {
                drawRoundRect(Color.White, Offset(38f, 21f), Size(15f, 12f), CornerRadius(2.5f))
                drawRoundRect(teal, Offset(38f, 21f), Size(15f, 12f), CornerRadius(2.5f), style = Stroke(1.1f))
                // Am Tag selbst trägt der Anhänger ein Herz statt einer Null
                if (days == 0) drawPath(de.nicgeon.couplesapp.home.heartShape(45.5f, 26.6f, 2.6f), teal)
                else drawContext.canvas.nativeCanvas.drawText(
                    if (days > 99) "99+" else days.toString(), 45.5f, 30.6f,
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFF1B717C.toInt(); textSize = if (days > 99) 6.5f else 8.5f; textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                )
            }
        }
    }
}

/** Ton eines Aufnähers je Art des Abenteuers (dieselben Töne wie die Stempel im Pass, `adventureLook`). */
private fun adventureTone(category: String, dark: Boolean): Color = when (category) {
    "learn" -> if (dark) Color(0xFFB79CFF) else Color(0xFF7A52D6)
    "outdoor" -> if (dark) Color(0xFF8CC4A0) else Color(0xFF4F8A66)
    "cook" -> if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    "culture" -> if (dark) Color(0xFF7CC6D1) else Color(0xFF1B717C)
    "thrill" -> if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    else -> if (dark) Color(0xFF9DAEEA) else Color(0xFF5B6FB5)
}

/** Kleine Karte in der Ecke einer Zeile: rund, getönt, mit dem Symbol der Art. */
@Composable
internal fun CategoryBadge(category: String, size: Dp = 42.dp) {
    val (icon, tone) = adventureLook(category)
    Box(Modifier.size(size).clip(RoundedCornerShape(15.dp)).background(adventureTint(tone)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(size * 0.52f))
    }
}
