package de.nicgeon.couplesapp.pet

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.home.hatSpotFor
import de.nicgeon.couplesapp.points.ShopLook
import java.util.concurrent.ConcurrentHashMap

// Das Haustier mit Fellfarbe und Outfit aus dem Shop (Entwurf „Shop-Erweiterung“). Die Grundfiguren bleiben die Vektorgrafiken `pet_*`; die Fellfarbe tauscht ihre
// Farben aus, das Outfit liegt als Zeichnung darüber. Beides im 200er Raster der Grafiken.

/** Der Look des Paars für alle Stellen, an denen das Haustier erscheint (Haustier-Seite, Zimmerecke, Liste); die Startseite stellt ihn bereit. */
val LocalShopLook: ProvidableCompositionLocal<ShopLook> = staticCompositionLocalOf { ShopLook.Default }

@Composable
fun ProvideShopLook(look: ShopLook, content: @Composable () -> Unit) = CompositionLocalProvider(LocalShopLook provides look, content = content)

// ---------------------------------------------------------------------------------------------
// Fellfarben
// ---------------------------------------------------------------------------------------------

/** [body] und [dark] ersetzen Fell und Zeichnung; [cream] Bauch und Pfoten, [rose] Ohren und Nase, [eye] und [glint] die Augen, wo sie vom Standard abweichen. */
internal class CoatPalette(
    val body: Color, val dark: Color, val cream: Color? = null, val rose: Color? = null, val eye: Color? = null, val glint: Color? = null
)

private fun c(hex: Long) = Color(hex)

private class Coat(val cat: CoatPalette, val dog: CoatPalette)

private fun coat(cat: Pair<Long, Long>, dog: Pair<Long, Long>, cream: Long? = null, rose: Long? = null, eye: Boolean = false) = Coat(
    CoatPalette(c(cat.first), c(cat.second), cream?.let { c(it) }, rose?.let { c(it) }, if (eye) c(0xFFF2C14E) else null, if (eye) c(0xFF251B3A) else null),
    CoatPalette(c(dog.first), c(dog.second), cream?.let { c(it) }, rose?.let { c(it) }, if (eye) c(0xFFF2C14E) else null, if (eye) c(0xFF251B3A) else null)
)

/** Die Fellfarben im hellen Thema (Katze, Hund). */
private val COATS_LIGHT: Map<String, Coat> = mapOf(
    "cinnamon" to coat(0xFFB9693AL to 0xFF8A4A24L, 0xFF8A5C3CL to 0xFF5E3A22L),
    "silver" to coat(0xFF9AA3B8L to 0xFF6C7590L, 0xFFA8AEBFL to 0xFF7A8199L, cream = 0xFFF6F2FFL),
    "cream" to coat(0xFFEBD6B8L to 0xFFCDB088L, 0xFFE3C9A0L to 0xFFC0A06EL, cream = 0xFFFFFFFFL),
    "night" to coat(0xFF3F3860L to 0xFF2A2444L, 0xFF4A4268L to 0xFF2E2848L, eye = true),
    "lavender" to coat(0xFFA98AF0L to 0xFF7C5BD0L, 0xFFB79CFFL to 0xFF8566DDL),
    "mint" to coat(0xFF7FCBA6L to 0xFF4F9C78L, 0xFF8FD3B4L to 0xFF5BA583L),
    "rose" to coat(0xFFF2A3BCL to 0xFFD2708FL, 0xFFF4B2C6L to 0xFFD9809CL, rose = 0xFFC45678L)
)

/** Die Fellfarben im dunklen Thema: etwas heller, wie auch die Grundfarben der Nacht-Grafiken. */
private val COATS_DARK: Map<String, Coat> = mapOf(
    "cinnamon" to coat(0xFFD58650L to 0xFFA9612FL, 0xFFB07850L to 0xFF7C4F2EL),
    "silver" to coat(0xFFB9C1D6L to 0xFF8590ABL, 0xFFC4C9D8L to 0xFF99A0B8L, cream = 0xFFF6F2FFL),
    "cream" to coat(0xFFF6E7CFL to 0xFFDCC29AL, 0xFFF0DDBEL to 0xFFD2B685L, cream = 0xFFFFFFFFL),
    "night" to coat(0xFF6A5F9EL to 0xFF4A4178L, 0xFF7468ACL to 0xFF51477FL, eye = true),
    "lavender" to coat(0xFFB79CFFL to 0xFF8F72E8L, 0xFFC7B2FFL to 0xFF9A80EEL),
    "mint" to coat(0xFF8FDDB5L to 0xFF5DB88EL, 0xFFA3E4C2L to 0xFF6BC49CL),
    "rose" to coat(0xFFF6B0C6L to 0xFFD878A0L, 0xFFF8C0D2L to 0xFFE08AAAL, rose = 0xFFC45678L)
)

/** Die Farben des Fells [coat] für [species] im jeweiligen Thema; null beim Standard (Honig), dessen Farben schon in den Grafiken stehen. */
internal fun coatPalette(species: String, coat: String, dark: Boolean): CoatPalette? =
    (if (dark) COATS_DARK else COATS_LIGHT)[coat]?.let { if (species == "dog") it.dog else it.cat }

/** Grundfarben der Grafiken (Fell, Zeichnung, Ohren und Nase) im hellen und im dunklen Thema; die Nacht-Grafiken liegen in `drawable-night`. */
private class BaseColors(val body: Color, val dark: Color, val rose: Color)

private fun baseColors(species: String, dark: Boolean): BaseColors = when {
    species == "dog" && dark -> BaseColors(Color(0xFFE9A05A), Color(0xFFB9682A), Color(0xFFF28BA8))
    species == "dog" -> BaseColors(Color(0xFFD9803A), Color(0xFFA85A22), Color(0xFFE88AA8))
    dark -> BaseColors(Color(0xFFF2B75B), Color(0xFFC98A2E), Color(0xFFF28BA8))
    else -> BaseColors(Color(0xFFE9A23B), Color(0xFFB9791F), Color(0xFFE88AA8))
}

private val BASE_CREAM = Color(0xFFFFF3E0)
private val INK = Color(0xFF251B3A)
private val WHITE = Color(0xFFFFFFFF)

/** Ist das ein Auge (tintenfarbig, in Höhe der Augen)? In der Schlaf-Pose sitzt der Kopf tiefer. Reine Regel, damit sie sich testen lässt. */
internal fun isEyePath(color: Color, firstY: Float?, sleepy: Boolean): Boolean =
    color == INK && firstY != null && (if (sleepy) firstY in 140f..146f else firstY in 80f..90f)

/** Ist das der kleine weiße Lichtpunkt im Auge? */
internal fun isGlintPath(color: Color, firstY: Float?, smallArc: Boolean): Boolean = color == WHITE && firstY != null && firstY in 76f..86f && smallArc

private fun VectorPath.firstY(): Float? = (pathData.firstOrNull() as? PathNode.MoveTo)?.y
private fun VectorPath.smallArc(): Boolean = (pathData.getOrNull(1) as? PathNode.ArcTo)?.let { it.horizontalEllipseRadius <= 2.5f } == true

/** Dieselbe Figur in anderen Fellfarben: tauscht die Grundfarben der Grafik gegen die der Palette. */
internal fun ImageVector.withCoat(species: String, pose: PetPose, p: CoatPalette, dark: Boolean): ImageVector {
    val base = baseColors(species, dark)
    val sleepy = pose == PetPose.SLEEPY
    val b = ImageVector.Builder(name, defaultWidth, defaultHeight, viewportWidth, viewportHeight, tintColor, tintBlendMode, autoMirror)

    fun swap(color: Color, path: VectorPath): Color = when {
        color == base.body -> p.body
        color == base.dark -> p.dark
        color == BASE_CREAM && p.cream != null -> p.cream
        color == base.rose && p.rose != null -> p.rose
        p.eye != null && isEyePath(color, path.firstY(), sleepy) -> p.eye
        p.glint != null && isGlintPath(color, path.firstY(), path.smallArc()) -> p.glint
        else -> color
    }

    fun add(node: VectorNode) {
        when (node) {
            is VectorGroup -> {
                b.addGroup(node.name, node.rotation, node.pivotX, node.pivotY, node.scaleX, node.scaleY, node.translationX, node.translationY, node.clipPathData)
                node.forEach { add(it) }
                b.clearGroup()
            }
            is VectorPath -> b.addPath(
                node.pathData, node.pathFillType, node.name,
                (node.fill as? SolidColor)?.let { SolidColor(swap(it.value, node)) } ?: node.fill, node.fillAlpha,
                (node.stroke as? SolidColor)?.let { SolidColor(swap(it.value, node)) } ?: node.stroke, node.strokeAlpha,
                node.strokeLineWidth, node.strokeLineCap, node.strokeLineJoin, node.strokeLineMiter, node.trimPathStart, node.trimPathEnd, node.trimPathOffset
            )
        }
    }
    root.forEach { add(it) }
    return b.build()
}

private val vectors = ConcurrentHashMap<String, ImageVector>()

/** Die Ressourcen im Thema [dark] (die Nacht-Grafiken hängen an der Nachtstufe der Konfiguration, die App-Thema und System-Thema nicht immer teilen). */
internal fun themedResources(context: android.content.Context, dark: Boolean): Resources {
    val config = android.content.res.Configuration(context.resources.configuration).also {
        it.uiMode = (it.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (dark) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO)
    }
    return context.createConfigurationContext(config).resources
}

/** Die Grafik der Pose in der Fellfarbe [coat]; geladen und umgefärbt wird einmal je Kombination. */
internal fun petVector(context: android.content.Context, species: String, pose: PetPose, coat: String, dark: Boolean): ImageVector {
    val id = poseDrawable(species, pose)
    val palette = if (pose == PetPose.AWAY) null else coatPalette(species, coat, dark)
    return vectors.getOrPut("$id:${if (palette == null) "" else coat}:$dark") {
        val base = ImageVector.vectorResource(null, themedResources(context, dark), id)
        if (palette == null) base else base.withCoat(species, pose, palette, dark)
    }
}

// ---------------------------------------------------------------------------------------------
// Zeichnen eines Vektors ohne Komposition (für Widgets und Bilder)
// ---------------------------------------------------------------------------------------------

/** Zeichnet [v] mit seinen Gruppen-Transformationen; nötig, weil sich ein umgefärbter [ImageVector] außerhalb einer Komposition nicht anders zeigen lässt. */
internal fun DrawScope.drawVector(v: ImageVector) {
    v.root.forEach { drawVectorNode(it) }
}

private fun DrawScope.drawVectorNode(node: VectorNode) {
    when (node) {
        is VectorGroup -> withTransform({
            translate(node.translationX, node.translationY)
            rotate(node.rotation, Offset(node.pivotX, node.pivotY))
            scale(node.scaleX, node.scaleY, Offset(node.pivotX, node.pivotY))
        }) {
            if (node.clipPathData.isNotEmpty()) clipPath(node.clipPathData.toPath()) { node.forEach { drawVectorNode(it) } }
            else node.forEach { drawVectorNode(it) }
        }
        is VectorPath -> {
            val path = node.pathData.toPath().apply { fillType = node.pathFillType }
            node.fill?.let { drawPath(path, it, alpha = node.fillAlpha) }
            node.stroke?.let {
                drawPath(path, it, alpha = node.strokeAlpha, style = Stroke(node.strokeLineWidth, node.strokeLineMiter, node.strokeLineCap, node.strokeLineJoin))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Outfits
// ---------------------------------------------------------------------------------------------

private class OutfitColors(
    val red: Color, val cream: Color, val rose: Color, val roseDark: Color, val gold: Color, val goldDark: Color, val violet: Color, val ink: Color,
    val green: Color, val petalA: Color, val petalB: Color
)

private val OUTFIT_LIGHT = OutfitColors(
    c(0xFFD9484A), c(0xFFFFF3E0), c(0xFFD9547E), c(0xFF8A2146), c(0xFFE9B03B), c(0xFFB9791F), c(0xFF7A52D6), c(0xFF251B3A), c(0xFF4F8A66), c(0xFFE88AA8), c(0xFFE9A23B)
)
private val OUTFIT_DARK = OutfitColors(
    c(0xFFE86A6C), c(0xFFFFF3E0), c(0xFFF28BA8), c(0xFFC45678), c(0xFFF2B75B), c(0xFFC98A2E), c(0xFFB79CFF), c(0xFF251B3A), c(0xFF6BA886), c(0xFFF28BA8), c(0xFFF2B75B)
)

private fun DrawScope.rrect(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(color, Offset(x, y), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(r))

private fun DrawScope.oval(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
    drawOval(color, Offset(cx - rx, cy - ry), androidx.compose.ui.geometry.Size(rx * 2, ry * 2))

/** Stücke, die am Hals sitzen und beim Fressen nicht mit dem Kopf nach unten wandern. */
private fun neckOutfit(outfit: String) = outfit == "scarf" || outfit == "collar"

/**
 * Das Outfit [outfit] auf dem Haustier im 200er Raster der Grafik. Es sitzt auf dem Kopf: wo der Kopf in einer Pose hängt, bestimmt dieselbe Stelle wie beim Partyhut
 * der Jahrestag-Dekoration (`hatSpotFor`), die Schlaf-Pose zeigt ihn kleiner und tiefer. In der Pose „Weg“ (leerer Sessel) gibt es kein Outfit.
 */
internal fun DrawScope.drawPetOutfit(outfit: String, species: String, pose: PetPose, dark: Boolean) {
    if (outfit == "none" || ShopSlotsKnown.outfits.none { it == outfit }) return
    val spot = hatSpotFor(species, pose) ?: return
    val dx = spot.x - 100f
    val dy = (spot.y - 56f) * (if (pose == PetPose.EATING && neckOutfit(outfit)) 0.5f else 1f)
    val o = if (dark) OUTFIT_DARK else OUTFIT_LIGHT
    withTransform({ translate(dx, dy); scale(spot.k, spot.k, Offset(100f, 56f)) }) {
        when (outfit) {
            "beanie" -> {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(72f, 56f); quadraticTo(72f, 22f, 100f, 20f); quadraticTo(128f, 22f, 128f, 56f); close() }, o.red)
                rrect(o.cream, 68f, 50f, 64f, 13f, 6.5f)
                drawCircle(o.cream, 8f, Offset(100f, 17f))
            }
            "scarf" -> {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(62f, 112f); quadraticTo(100f, 128f, 138f, 112f); lineTo(134f, 128f); quadraticTo(100f, 144f, 66f, 128f); close() }, o.rose)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(120f, 126f); lineTo(132f, 160f); lineTo(116f, 164f); lineTo(110f, 130f); close() }, o.rose)
                drawPath(
                    androidx.compose.ui.graphics.Path().apply { moveTo(76f, 124f); lineTo(80f, 132f); moveTo(92f, 129f); lineTo(94f, 138f); moveTo(122f, 140f); lineTo(127f, 138f); moveTo(120f, 150f); lineTo(125f, 148f) },
                    o.cream, style = Stroke(3f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
            "bow" -> {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(126f, 52f); lineTo(108f, 40f); lineTo(108f, 64f); close() }, o.rose)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(126f, 52f); lineTo(144f, 40f); lineTo(144f, 64f); close() }, o.rose)
                drawCircle(o.roseDark, 5.5f, Offset(126f, 52f))
            }
            "shades" -> withTransform({ if (species == "dog") translate(0f, -1f) }) {
                rrect(o.ink, 68f, 77f, 30f, 19f, 8f)
                rrect(o.ink, 102f, 77f, 30f, 19f, 8f)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(98f, 85f); lineTo(102f, 85f); moveTo(68f, 82f); lineTo(58f, 79f); moveTo(132f, 82f); lineTo(142f, 79f) }, o.ink, style = Stroke(2.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(74f, 82f); lineTo(80f, 80f); moveTo(108f, 82f); lineTo(114f, 80f) }, Color.White, alpha = 0.6f, style = Stroke(2f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            "crown" -> {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(76f, 52f); lineTo(80f, 28f); lineTo(92f, 41f); lineTo(100f, 22f); lineTo(108f, 41f); lineTo(120f, 28f); lineTo(124f, 52f); close() }, o.gold)
                rrect(o.goldDark, 76f, 48f, 48f, 7f, 3f)
                drawCircle(o.rose, 3f, Offset(100f, 35f)); drawCircle(o.cream, 2.2f, Offset(86f, 42f)); drawCircle(o.cream, 2.2f, Offset(114f, 42f))
            }
            "collar" -> {
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(64f, 116f); quadraticTo(100f, 134f, 136f, 116f); lineTo(134f, 125f); quadraticTo(100f, 143f, 66f, 125f); close() }, o.violet)
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        moveTo(100f, 152f); cubicTo(91f, 146f, 87f, 142f, 90f, 137f); cubicTo(93f, 133f, 98f, 135f, 100f, 139f)
                        cubicTo(102f, 135f, 107f, 133f, 110f, 137f); cubicTo(113f, 142f, 109f, 146f, 100f, 152f); close()
                    },
                    o.rose
                )
            }
            "wreath" -> {
                listOf(76f to 52f, 88f to 44f, 112f to 44f, 124f to 52f).forEach { (x, y) -> oval(o.green, x, y, 8f, 4f) }
                listOf(68f to 58f, 96f to 43f, 132f to 58f).forEach { (x, y) -> drawCircle(o.petalA, 6f, Offset(x, y)) }
                listOf(80f to 48f, 104f to 42f, 120f to 48f).forEach { (x, y) -> drawCircle(o.petalB, 6f, Offset(x, y)) }
                listOf(68f to 58f, 96f to 43f, 132f to 58f, 80f to 48f, 104f to 42f, 120f to 48f).forEach { (x, y) -> drawCircle(o.cream, 2f, Offset(x, y)) }
            }
        }
    }
}

/** Die Kennungen der Outfits, damit eine unbekannte (neuere Server-Version) nichts zeichnet. */
private object ShopSlotsKnown {
    val outfits: List<String> = de.nicgeon.couplesapp.points.ShopSlots.slot(de.nicgeon.couplesapp.points.ShopSlots.OUTFIT)?.ids.orEmpty()
}

// ---------------------------------------------------------------------------------------------
// Das Bild des Haustiers
// ---------------------------------------------------------------------------------------------

/**
 * Das Haustier in seiner Pose, mit Fellfarbe und Outfit des Paars (aus [LocalShopLook], solange nichts anderes übergeben wird). Quadratisch, ein 200er Raster wie die Grafiken.
 * Ist das Tier weg (Pose „Weg“), zeigt es die leere Grafik ohne Fell und Outfit.
 */
@Composable
fun PetImage(species: String, pose: PetPose, modifier: Modifier = Modifier, look: ShopLook = LocalShopLook.current, contentDescription: String? = null) {
    val context = LocalContext.current
    val dark = CouplesTheme.extras.isDark
    val vector = remember(species, pose, look.coat, dark, context) { petVector(context, species, pose, look.coat, dark) }
    var m = modifier.aspectRatio(1f)
    if (contentDescription != null) m = m.semantics { this.contentDescription = contentDescription }
    Canvas(m) {
        scale(size.width / 200f, size.width / 200f, pivot = Offset.Zero) {
            drawVector(vector)
            if (pose != PetPose.AWAY) drawPetOutfit(look.outfit, species, pose, dark)
        }
    }
}
