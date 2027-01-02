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
import de.nicgeon.couplesapp.home.drawHeadDeco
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

/** Silberne Schnauze und blassere Ohren des alten Tiers (Phase „Alt“), je Thema. */
private fun oldSilver(dark: Boolean) = if (dark) Color(0xFFD9D4E3) else Color(0xFFE4E0EA)
private fun oldRose(dark: Boolean) = if (dark) Color(0xFFE9A9BE) else Color(0xFFE7B8C8)

/**
 * Dieselbe Figur in anderen Fellfarben ([p], null = Standard) und, mit [old], im Alters-Look: Am Kopf werden Schnauze und Wangen silbern, Ohren und Nase blasser.
 * Tauscht nur Farben, die Pfade bleiben in ihrer Reihenfolge (die Teile in `PetRig` zählen sie).
 */
internal fun ImageVector.restyled(species: String, pose: PetPose, p: CoatPalette?, old: Boolean, dark: Boolean): ImageVector {
    val base = baseColors(species, dark)
    val sleepy = pose == PetPose.SLEEPY
    val head = if (old) petRig(species, pose)?.head else null
    val b = ImageVector.Builder(name, defaultWidth, defaultHeight, viewportWidth, viewportHeight, tintColor, tintBlendMode, autoMirror)
    var index = -1

    fun coat(color: Color, path: VectorPath): Color = if (p == null) color else when {
        color == base.body -> p.body
        color == base.dark -> p.dark
        color == BASE_CREAM && p.cream != null -> p.cream
        color == base.rose && p.rose != null -> p.rose
        p.eye != null && isEyePath(color, path.firstY(), sleepy) -> p.eye
        p.glint != null && isGlintPath(color, path.firstY(), path.smallArc()) -> p.glint
        else -> color
    }

    fun swap(color: Color, path: VectorPath): Color {
        val inHead = head != null && index in head
        return when {
            inHead && (color == BASE_CREAM || (p?.cream != null && color == p.cream)) -> oldSilver(dark)
            inHead && color == base.rose -> oldRose(dark)
            else -> coat(color, path)
        }
    }

    fun add(node: VectorNode) {
        when (node) {
            is VectorGroup -> {
                b.addGroup(node.name, node.rotation, node.pivotX, node.pivotY, node.scaleX, node.scaleY, node.translationX, node.translationY, node.clipPathData)
                node.forEach { add(it) }
                b.clearGroup()
            }
            is VectorPath -> { index++; b.addPath(
                node.pathData, node.pathFillType, node.name,
                (node.fill as? SolidColor)?.let { SolidColor(swap(it.value, node)) } ?: node.fill, node.fillAlpha,
                (node.stroke as? SolidColor)?.let { SolidColor(swap(it.value, node)) } ?: node.stroke, node.strokeAlpha,
                node.strokeLineWidth, node.strokeLineCap, node.strokeLineJoin, node.strokeLineMiter, node.trimPathStart, node.trimPathEnd, node.trimPathOffset
            ) }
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

/** Die Grafik der Pose in der Fellfarbe [coat] (und mit [old] im Alters-Look); geladen und umgefärbt wird einmal je Kombination. */
internal fun petVector(context: android.content.Context, species: String, pose: PetPose, coat: String, dark: Boolean, old: Boolean = false): ImageVector {
    val id = poseDrawable(species, pose)
    val palette = if (pose == PetPose.AWAY) null else coatPalette(species, coat, dark)
    val aged = old && pose != PetPose.AWAY
    return vectors.getOrPut("$id:${if (palette == null) "" else coat}:$dark:$aged") {
        val base = ImageVector.vectorResource(null, themedResources(context, dark), id)
        if (palette == null && !aged) base else base.restyled(species, pose, palette, aged, dark)
    }
}

private val shapes = ConcurrentHashMap<ImageVector, PetShape>()

/** Die Grafik in Teilen zum Zeichnen (einmal je Grafik). */
internal fun petShape(context: android.content.Context, species: String, pose: PetPose, coat: String, dark: Boolean, phase: Int): PetShape =
    petVector(context, species, pose, coat, dark, old = PetPhase.of(phase) == PetPhase.OLD).let { v -> shapes.getOrPut(v) { PetShape.of(v) } }

// ---------------------------------------------------------------------------------------------
// Zeichnen eines Vektors ohne Komposition (für Widgets und Bilder)
// ---------------------------------------------------------------------------------------------

/** Eine Gruppe der Grafik (Verschiebung, Drehung, Streckung um ihren Drehpunkt), wie sie in der Datei steht. */
internal class PetGroupOp(val tx: Float, val ty: Float, val rot: Float, val px: Float, val py: Float, val sx: Float, val sy: Float)

/** Ein Pfad der Grafik mit seiner Nummer, seinen Farben und den Gruppen darüber (von außen nach innen). */
internal class PetShapePath(
    val index: Int, val path: androidx.compose.ui.graphics.Path, val fill: androidx.compose.ui.graphics.Brush?, val fillAlpha: Float,
    val stroke: androidx.compose.ui.graphics.Brush?, val strokeAlpha: Float, val strokeStyle: Stroke?, val groups: List<PetGroupOp>
)

/** Die Grafik flach als Liste von Pfaden, damit sich jeder Teil einzeln bewegen lässt (die Pfade sind fertig gebaut, gezeichnet wird je Bild nur noch). */
internal class PetShape(val paths: List<PetShapePath>) {
    companion object {
        fun of(v: ImageVector): PetShape {
            val out = mutableListOf<PetShapePath>()
            fun walk(node: VectorNode, groups: List<PetGroupOp>) {
                when (node) {
                    is VectorGroup -> {
                        val g = PetGroupOp(node.translationX, node.translationY, node.rotation, node.pivotX, node.pivotY, node.scaleX, node.scaleY)
                        node.forEach { walk(it, groups + g) }
                    }
                    is VectorPath -> out += PetShapePath(
                        out.size, node.pathData.toPath().apply { fillType = node.pathFillType }, node.fill, node.fillAlpha, node.stroke, node.strokeAlpha,
                        if (node.stroke != null) Stroke(node.strokeLineWidth, node.strokeLineMiter, node.strokeLineCap, node.strokeLineJoin) else null, groups
                    )
                }
            }
            v.root.forEach { walk(it, emptyList()) }
            return PetShape(out)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawTransform.move(m: PetMove, pivot: Offset) {
    if (m.isIdentity) return
    translate(m.dx, m.dy)
    rotate(m.rot, pivot)
    scale(m.sx, m.sy, pivot)
}

/** Das ganze Tier in Phase [phase] (Größe um die Pfoten) samt der Bewegung des ganzen Körpers zur Zeit [t] (null = Standbild). */
private fun androidx.compose.ui.graphics.drawscope.DrawTransform.wholeFrame(pose: PetPose, phase: Int, t: Float?) {
    val (s, _) = phaseShape(phase)
    if (s != 1f) scale(s, s, PET_GROUND)
    if (t != null) move(petWholeMove(pose, t), PET_GROUND)
}

/** Der Kopf: größer im Verhältnis zum Körper (Baby, Jungtier) und seine Bewegung (wippen, in den Napf tauchen). */
private fun androidx.compose.ui.graphics.drawscope.DrawTransform.headFrame(rig: PetRig, pose: PetPose, phase: Int, t: Float?) {
    val (_, h) = phaseShape(phase)
    if (h != 1f) scale(h, h, rig.headPivot)
    if (t != null) move(petHeadMove(pose, t), rig.headPivot)
}

/**
 * Zeichnet [block] im Rahmen des Kopfes (im 200er Raster): Was hier liegt, wächst und bewegt sich mit dem Kopf (Outfits, Partyhut, Brauen des alten Tiers).
 * Ohne Kopf (leerer Sessel) passiert nichts.
 */
internal fun DrawScope.inPetHead(species: String, pose: PetPose, phase: Int, t: Float?, block: DrawScope.() -> Unit) {
    val rig = petRig(species, pose) ?: return
    withTransform({ wholeFrame(pose, phase, t); headFrame(rig, pose, phase, t) }) { block() }
}

/**
 * Das Haustier im 200er Raster: die Grafik [shape] in Phase [phase], zur Zeit [t] bewegt (null = Standbild), darüber das Outfit [outfit] und auf Wunsch
 * der Partyhut. Outfits am Hals folgen dem Körper, alles andere dem Kopf.
 */
internal fun DrawScope.drawPet(
    shape: PetShape, species: String, pose: PetPose, phase: Int, t: Float?, outfit: String, dark: Boolean, head: de.nicgeon.couplesapp.home.HeadDeco = de.nicgeon.couplesapp.home.HeadDeco.NONE,
    /** Ohne den eigenen Ball der Pose „Spielt“: Beim gemeinsamen Spielen fliegt ein Ball zwischen beiden */
    hideBall: Boolean = false
) {
    val rig = petRig(species, pose)
    withTransform({ wholeFrame(pose, phase, t) }) {
        for (p in shape.paths) {
            val inHead = rig != null && p.index in rig.head
            val part = rig?.partOf(p.index)
            if (hideBall && part == PetPart.BALL) continue
            withTransform({
                if (inHead) headFrame(rig!!, pose, phase, t)
                if (part != null && t != null) move(petPartMove(pose, part, t), rig!!.pivotOf(part))
                for (g in p.groups) {
                    translate(g.tx, g.ty)
                    rotate(g.rot, Offset(g.px, g.py))
                    scale(g.sx, g.sy, Offset(g.px, g.py))
                }
            }) {
                p.fill?.let { drawPath(p.path, it, alpha = p.fillAlpha) }
                if (p.stroke != null && p.strokeStyle != null) drawPath(p.path, p.stroke, alpha = p.strokeAlpha, style = p.strokeStyle)
            }
        }
        if (rig != null && neckOutfit(outfit)) drawPetOutfit(outfit, species, pose, dark)
    }
    if (rig == null) return
    inPetHead(species, pose, phase, t) { drawHeadWear(species, pose, phase, outfit, dark, head, neck = false) }
}

/** Was im Rahmen des Kopfes liegt: die silbernen Brauen des alten Tiers, das Outfit (am Hals nur mit [neck], im Gehen) und der Schmuck zu einem Anlass. */
internal fun DrawScope.drawHeadWear(species: String, pose: PetPose, phase: Int, outfit: String, dark: Boolean, head: de.nicgeon.couplesapp.home.HeadDeco, neck: Boolean) {
    if (PetPhase.of(phase) == PetPhase.OLD) drawOldBrows(species, pose, dark)
    if (neck || !neckOutfit(outfit)) drawPetOutfit(outfit, species, pose, dark)
    val deco = head.withOutfit(outfit)
    if (deco == de.nicgeon.couplesapp.home.HeadDeco.NONE) return
    val spot = hatSpotFor(species, pose) ?: return
    val k = 200f / de.nicgeon.couplesapp.home.PET_SIZE
    withTransform({ scale(k, k, Offset.Zero) }) { drawHeadDeco(deco, spot.x / k, spot.y / k, spot.k, spot.rot, dark) }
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
            // Runde Brille wie die Sonnenbrille vor den Augen, aber mit hellen Gläsern
            "glasses" -> withTransform({ if (species == "dog") translate(0f, -1f) }) {
                val rim = Stroke(2.8f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(Color.White, 12f, Offset(83f, 86f), alpha = 0.28f)
                drawCircle(Color.White, 12f, Offset(117f, 86f), alpha = 0.28f)
                drawCircle(o.ink, 12f, Offset(83f, 86f), style = rim)
                drawCircle(o.ink, 12f, Offset(117f, 86f), style = rim)
                drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(95f, 84f); quadraticTo(100f, 80f, 105f, 84f); moveTo(71f, 84f); lineTo(60f, 80f); moveTo(129f, 84f); lineTo(140f, 80f) }, o.ink, style = rim)
            }
        }
    }
}

/** Silberne Brauen des alten Tiers über den Augen (im Rahmen des Kopfes, wie die Outfits); die Schlaf-Pose hat die Augen zu und bekommt keine. */
internal fun DrawScope.drawOldBrows(species: String, pose: PetPose, dark: Boolean) {
    if (pose == PetPose.SLEEPY || pose == PetPose.AWAY) return
    val spot = hatSpotFor(species, pose) ?: return
    val brow = if (dark) Color(0xFFE9E5F2) else Color(0xFFCFC9D8)
    withTransform({ translate(spot.x - 100f, spot.y - 56f + (if (species == "dog") -3f else 0f)); scale(spot.k, spot.k, Offset(100f, 56f)) }) {
        drawPath(
            androidx.compose.ui.graphics.Path().apply { moveTo(75f, 74f); quadraticTo(83f, 68f, 91f, 73f); moveTo(109f, 73f); quadraticTo(117f, 68f, 125f, 74f) },
            brow, style = Stroke(3.4f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}

/** Die Kennungen der Outfits, damit eine unbekannte (neuere Server-Version) nichts zeichnet. */
private object ShopSlotsKnown {
    val outfits: List<String> = de.nicgeon.couplesapp.points.ShopSlots.slot(de.nicgeon.couplesapp.points.ShopSlots.OUTFIT)?.ids.orEmpty()
}

// ---------------------------------------------------------------------------------------------
// Das Bild des Haustiers
// ---------------------------------------------------------------------------------------------

/** Die Wachstumsphase des Tiers des Paars für alle Stellen, an denen es erscheint (die Startseite stellt sie aus dem Cache bereit; ohne Angabe erwachsen). */
val LocalPetPhase: ProvidableCompositionLocal<Int> = staticCompositionLocalOf { PetPhase.ADULT }

/**
 * Das Haustier in seiner Pose, mit Fellfarbe und Outfit des Paars (aus [LocalShopLook], solange nichts anderes übergeben wird) und in seiner Wachstumsphase
 * [phase]. Quadratisch, ein 200er Raster wie die Grafiken. Mit [animate] bewegt es sich ruhig je Pose (atmen, blinzeln, wedeln …); „Bewegung reduzieren“ hält es still.
 * [head] setzt Partyhut (Jahrestag) oder Haarreif (Valentinstag) auf den Kopf (er wippt mit). Ist das Tier weg (Pose „Weg“), zeigt es die leere Grafik ohne Fell und Outfit.
 */
@Composable
fun PetImage(
    species: String, pose: PetPose, modifier: Modifier = Modifier, look: ShopLook = LocalShopLook.current, contentDescription: String? = null,
    phase: Int = LocalPetPhase.current, animate: Boolean = true, head: de.nicgeon.couplesapp.home.HeadDeco = de.nicgeon.couplesapp.home.HeadDeco.NONE
) {
    val context = LocalContext.current
    val dark = CouplesTheme.extras.isDark
    val shape = remember(species, pose, look.coat, dark, phase, context) { petShape(context, species, pose, look.coat, dark, phase) }
    val moving = animate && pose != PetPose.AWAY && !de.nicgeon.couplesapp.core.theme.LocalCouplesUi.current.reduceMotion
    val time = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    if (moving) androidx.compose.runtime.LaunchedEffect(pose) {
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
    }
    var m = modifier.aspectRatio(1f)
    if (contentDescription != null) m = m.semantics { this.contentDescription = contentDescription }
    Canvas(m) {
        scale(size.width / 200f, size.width / 200f, pivot = Offset.Zero) {
            drawPet(shape, species, pose, phase, if (moving) time.floatValue else null, if (pose == PetPose.AWAY) "none" else look.outfit, dark, if (pose == PetPose.AWAY) de.nicgeon.couplesapp.home.HeadDeco.NONE else head)
        }
    }
}
