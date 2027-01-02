package de.nicgeon.couplesapp.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.couplesExtras
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.countdown.SymbolTone
import de.nicgeon.couplesapp.countdown.drawSymbol
import de.nicgeon.couplesapp.countdown.symbolOf
import de.nicgeon.couplesapp.home.DESIGN_W
import de.nicgeon.couplesapp.home.PET_SIZE
import de.nicgeon.couplesapp.home.RoomState
import de.nicgeon.couplesapp.home.createCalendarKit
import de.nicgeon.couplesapp.home.drawCountdownCalendar
import de.nicgeon.couplesapp.home.drawLamp
import de.nicgeon.couplesapp.home.drawLivingRoomStill
import de.nicgeon.couplesapp.home.HeadDeco
import de.nicgeon.couplesapp.home.drawPetHatInImage
import de.nicgeon.couplesapp.home.lampLook
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.drawPetOutfit
import de.nicgeon.couplesapp.pet.petVector
import de.nicgeon.couplesapp.pet.drawPet
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.home.withLook
import de.nicgeon.couplesapp.points.drawPiggy
import de.nicgeon.couplesapp.streak.PLANT_H
import de.nicgeon.couplesapp.streak.PLANT_W
import de.nicgeon.couplesapp.streak.drawPlant
import de.nicgeon.couplesapp.touch.drawTouchIcon
import de.nicgeon.couplesapp.touch.touchIconAspect
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Welche Ecken eines Bildes abgerundet sind (Bilder, die den Rand des Widgets füllen, tragen die Rundung selbst, auch vor Android 12). */
internal class Corners(val tl: Boolean = true, val tr: Boolean = true, val br: Boolean = true, val bl: Boolean = true) {
    companion object {
        val ALL = Corners()
        val LEFT = Corners(tr = false, br = false)
        val NONE = Corners(false, false, false, false)
    }
}

/** Radius der Widget-Ecken in dp, wie im Entwurf. */
internal const val WIDGET_RADIUS_DP = 28f

/**
 * Zeichnungen der Widgets als Bilder: Glance kann nur fertige Bilder und Layouts, keine freie Zeichenfläche. Dieselben Zeichenfunktionen wie die
 * Szenen der App, im gewählten Thema (nicht dem des Systems), mit Maßen in dp. Die Bilder sind auf einen Speicherrahmen begrenzt, denn die Widgets
 * teilen sich mit dem Startbildschirm einen kleinen Bildspeicher.
 */
internal object WidgetArt {
    /** Höchstzahl an Bildpunkten je Bild (rund 4 MB): Ein Widget wird für Hoch- und Querformat je einmal gezeichnet, und der Bildspeicher der Remote-Views ist knapp. */
    const val MAX_PIXELS = 1_000_000

    /** Bildpunkte je dp für ein Bild dieser Größe: die Bildschirmdichte, bei sehr großen Bildern kleiner. */
    fun pxPerDp(context: Context, wDp: Float, hDp: Float): Float {
        val d = context.resources.displayMetrics.density
        val px = wDp * d * hDp * d
        return if (px > MAX_PIXELS) d * sqrt(MAX_PIXELS / px) else d
    }

    fun bitmap(wPx: Int, hPx: Int, draw: DrawScope.() -> Unit): Bitmap {
        val image = ImageBitmap(wPx.coerceAtLeast(1), hPx.coerceAtLeast(1))
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) { draw() }
        return image.asAndroidBitmap()
    }

    private fun DrawScope.clipCorners(radiusPx: Float, corners: Corners, block: DrawScope.() -> Unit) {
        val none = CornerRadius.Zero
        val r = CornerRadius(radiusPx)
        val path = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, if (corners.tl) r else none, if (corners.tr) r else none, if (corners.br) r else none, if (corners.bl) r else none))
        }
        clipPath(path) { block() }
    }

    /** Eine Vektorgrafik der App im gewünschten Thema (hell oder dunkel, unabhängig vom System) als Bild. */
    fun drawableBitmap(context: Context, @DrawableRes id: Int, dark: Boolean, sizePx: Int): Bitmap {
        val config = Configuration(context.resources.configuration).also {
            it.uiMode = (it.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        }
        val drawable = ContextCompat.getDrawable(context.createConfigurationContext(config), id)!!
        val bitmap = Bitmap.createBitmap(sizePx.coerceAtLeast(1), sizePx.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, bitmap.width, bitmap.height)
        drawable.draw(android.graphics.Canvas(bitmap))
        return bitmap
    }

    /** Das Haustier in seiner Pose mit Fellfarbe und Outfit des Paars als Bild (die Widgets zeigen es als Bitmap). */
    fun petBitmap(context: Context, species: String, pose: PetPose, look: ShopLook, dark: Boolean, sizePx: Int, phase: Int = de.nicgeon.couplesapp.pet.PetPhase.ADULT): Bitmap {
        val shape = de.nicgeon.couplesapp.pet.petShape(context, species, pose, look.coat, dark, phase)
        return bitmap(sizePx, sizePx) {
            scale(size.width / 200f, size.width / 200f, pivot = Offset.Zero) {
                drawPet(shape, species, pose, phase, null, if (pose == PetPose.AWAY) "none" else look.outfit, dark)
            }
        }
    }

    // ---------------------------------------------------------------- Pflanze
    fun plant(context: Context, stage: Int, dark: Boolean, wilt: Int, heightDp: Float): Bitmap {
        val k = pxPerDp(context, heightDp * PLANT_W / PLANT_H, heightDp)
        return bitmap((heightDp * PLANT_W / PLANT_H * k).roundToInt(), (heightDp * k).roundToInt()) {
            scale(size.height / PLANT_H, pivot = Offset.Zero) { drawPlant(stage, dark, wilt) }
        }
    }

    // ---------------------------------------------------------------- Sparschwein
    /** Das Sparschwein der Punkte (110 x 88 Raster, ohne fallende Münze) in der Höhe [heightDp]. */
    fun piggy(context: Context, dark: Boolean, heightDp: Float): Bitmap {
        val widthDp = heightDp * 110f / 88f
        val k = pxPerDp(context, widthDp, heightDp)
        return bitmap((widthDp * k).roundToInt(), (heightDp * k).roundToInt()) {
            scale(size.height / 88f, pivot = Offset.Zero) { drawPiggy(dark, coin = false) }
        }
    }

    // ---------------------------------------------------------------- Haustier in der Zimmerecke
    /**
     * Wand, Boden und Teppich wie auf der Haustier-Seite, das Tier sitzt im Lampenlicht davor. [hat] setzt ihm Partyhut (Jahrestag) oder Haarreif (Valentinstag) auf.
     * Das Bild ist [wDp] breit; die Zimmerecke belegt davon die linken [artWidthDp], der Rest wird mit [rightFill] gefüllt (breites Widget mit Text daneben).
     */
    fun petCorner(
        context: Context, species: String, pose: PetPose, dark: Boolean, wDp: Float, hDp: Float, petDp: Float, hat: HeadDeco,
        corners: Corners = Corners.ALL, artWidthDp: Float = wDp, rightFill: Color? = null, look: ShopLook = ShopLook.Default,
        phase: Int = de.nicgeon.couplesapp.pet.PetPhase.ADULT
    ): Bitmap {
        val k = pxPerDp(context, wDp, hDp)
        val e = couplesExtras(dark).withLook(look)
        val petPx = (petDp * k).roundToInt()
        val pet = petBitmap(context, species, pose, look, dark, petPx, phase).asImageBitmap()
        return bitmap((wDp * k).roundToInt(), (hDp * k).roundToInt()) {
            clipCorners(WIDGET_RADIUS_DP * k, corners) {
                val floor = hDp * 0.37f
                scale(k, k, pivot = Offset.Zero) {
                    if (rightFill != null) drawRect(rightFill, Offset.Zero, Size(wDp, hDp))
                    drawRect(e.wall, Offset.Zero, Size(artWidthDp, hDp))
                    drawRect(e.floor, Offset(0f, hDp - floor), Size(artWidthDp, floor))
                    drawRect(e.baseboard, Offset(0f, hDp - floor - 8f), Size(artWidthDp, 8f))
                    val rugH = floor * 0.76f
                    val rugInset = minOf(30f, artWidthDp * 0.12f)
                    drawOval(e.rug, Offset(rugInset, hDp - 14f - rugH), Size(artWidthDp - 2 * rugInset, rugH))
                    val glowR = (petDp + 10f) / 2f
                    val glowCenter = Offset(artWidthDp / 2f, hDp - 14f - petDp / 2f)
                    drawCircle(Brush.radialGradient(listOf(e.honey.copy(alpha = if (dark) 0.28f else 0.25f), Color.Transparent), glowCenter, glowR), glowR, glowCenter)
                }
                val left = ((artWidthDp - petDp) / 2f * k).roundToInt()
                val top = ((hDp - 14f - petDp) * k).roundToInt()
                drawImage(pet, dstOffset = IntOffset(left, top), dstSize = IntSize(petPx, petPx))
                if (hat != HeadDeco.NONE) withTransform({ translate(left.toFloat(), top.toFloat()); scale(petPx / PET_SIZE, petPx / PET_SIZE, pivot = Offset.Zero) }) { drawPetHatInImage(dark, species, pose, phase, hat) }
            }
        }
    }

    // ---------------------------------------------------------------- Abreißkalender
    /**
     * Der Kalender auf der Wandfarbe; [calendarDp] ist seine Höhe samt Block und Abzeichen. Das Bild ist [wDp] breit; die Wandfläche belegt die linken
     * [panelWidthDp], der Rest wird mit [rightFill] gefüllt (breites Widget mit der Liste daneben).
     */
    fun calendarPanel(
        context: Context, face: CountdownCalendar, dark: Boolean, wDp: Float, hDp: Float, calendarDp: Float,
        corners: Corners = Corners.ALL, panelWidthDp: Float = wDp, rightFill: Color? = null
    ): Bitmap {
        val k = pxPerDp(context, wDp, hDp)
        val e = couplesExtras(dark)
        val kit = createCalendarKit(context)
        return bitmap((wDp * k).roundToInt(), (hDp * k).roundToInt()) {
            clipCorners(WIDGET_RADIUS_DP * k, corners) {
                if (rightFill != null) drawRect(rightFill)
                drawRect(e.wall, Offset.Zero, Size(panelWidthDp * k, size.height))
                // Das Blatt belegt das Raster 0..80 x 0..96, mit Rand −6..86 und −8..104 wie im Entwurf
                val s = calendarDp * k / 112f
                val x0 = (panelWidthDp * k - 92f * s) / 2f + 6f * s
                val y0 = (size.height - 112f * s) / 2f + 8f * s
                withTransform({ translate(x0, y0); scale(s, s, pivot = Offset.Zero) }) { drawCountdownCalendar(e, face, kit) }
            }
        }
    }

    /** Die Kachel eines Symbols (Zeile der Countdown-Liste): getönter Grund, das Symbol darin. */
    fun symbolTile(context: Context, icon: String, dark: Boolean, sizeDp: Float, dim: Boolean = false): Bitmap {
        val k = pxPerDp(context, sizeDp, sizeDp)
        val e = couplesExtras(dark)
        val color = when (symbolOf(icon).tone) {
            SymbolTone.ROSE -> e.rose
            SymbolTone.HONEY -> e.honey
            SymbolTone.DUSK -> e.dusk
            SymbolTone.SAGE -> e.sage
            SymbolTone.PRIMARY -> widgetColors(dark).primary
        }
        val px = (sizeDp * k).roundToInt()
        return bitmap(px, px) {
            val alpha = if (dim) 0.55f else 1f
            drawRoundRect(color.copy(alpha = 0.16f * alpha), Offset.Zero, size, CornerRadius(px * 0.32f))
            val s = px * 0.5f / 24f
            withTransform({ translate(px * 0.25f, px * 0.25f); scale(s, s, pivot = Offset.Zero) }) { drawSymbol(icon, color.copy(alpha = alpha), 2.2f) }
        }
    }

    // ---------------------------------------------------------------- Lampe, Berührung
    /** Eine Pendelleuchte in der Farbe der Stimmung; [cordDp] > 0 hängt sie an ein Kabel von oben. */
    fun lamp(context: Context, moodId: String?, dark: Boolean, widthDp: Float, cordDp: Float = 0f): Bitmap {
        val e = couplesExtras(dark)
        val look = lampLook(moodId, e)
        // Die Lampe belegt x 14..98 und y 34..104 der Entwurfsmaße; mit Kabel reicht sie nach oben
        val unit = widthDp / 84f
        val cordUnits = cordDp / unit
        val heightDp = (70f + cordUnits) * unit
        val k = pxPerDp(context, widthDp, heightDp)
        return bitmap((widthDp * k).roundToInt(), (heightDp * k).roundToInt()) {
            withTransform({ scale(unit * k, unit * k, pivot = Offset.Zero); translate(-14f, -(34f - cordUnits)) }) {
                clipRectTo(14f, 34f - cordUnits, 98f, 104f) { drawLamp(e, look.shade, look.on) }
            }
        }
    }

    private fun DrawScope.clipRectTo(l: Float, t: Float, r: Float, b: Float, block: DrawScope.() -> Unit) =
        clipRect(l, t, r, b) { block() }

    fun touchIcon(context: Context, kind: String, color: Color, widthDp: Float): Bitmap {
        val heightDp = widthDp * touchIconAspect(kind)
        val k = pxPerDp(context, widthDp, heightDp)
        return bitmap((widthDp * k).roundToInt(), (heightDp * k).roundToInt()) { drawTouchIcon(kind, color) }
    }

    // ---------------------------------------------------------------- Wohnzimmer
    /**
     * Das Wohnzimmer als Standbild für ein Widget der Größe [wDp] x [hDp]: die Szene füllt die Breite, in der Höhe zeigt es den unteren Teil
     * (Lampen, Fenster, Möbel); bei niedrigen Widgets fehlt oben ein Stück.
     */
    fun room(context: Context, state: RoomState, dark: Boolean, wDp: Float, hDp: Float, plaque: String, corners: Corners = Corners.ALL): Bitmap {
        val k = pxPerDp(context, wDp, hDp)
        val e = couplesExtras(dark).withLook(state.look)
        val kit = createCalendarKit(context)
        val unit = wDp / DESIGN_W
        val top = roomTop(wDp, hDp)
        val petImage = state.petSpecies?.let { petBitmap(context, it, state.petPose, state.look, dark, (PET_SIZE * unit * k).roundToInt(), state.petPhase).asImageBitmap() }
        val font = ResourcesCompat.getFont(context, R.font.figtree)
        return bitmap((wDp * k).roundToInt(), (hDp * k).roundToInt()) {
            clipCorners(WIDGET_RADIUS_DP * k, corners) {
                withTransform({ scale(unit * k, unit * k, pivot = Offset.Zero); translate(0f, -top) }) {
                    drawLivingRoomStill(state, e, kit, font, de.nicgeon.couplesapp.core.i18n.t(R.string.room_kitchen), petImage, plaque)
                }
            }
        }
    }

    /** Wo ein Punkt der Szene (Entwurfskoordinaten) im Widget landet, in dp: für die Tippflächen. */
    fun roomPoint(wDp: Float, hDp: Float, x: Float, y: Float): Pair<Float, Float> {
        val unit = wDp / DESIGN_W
        return x * unit to (y - roomTop(wDp, hDp)) * unit
    }

    /**
     * Oberkante des Ausschnitts in Entwurfskoordinaten: Hohe Widgets zeigen die Szene bis zu den Füßen des Sessels (y 600), niedrige schneiden oben
     * ab, aber nie so weit, dass die Pflanze auf dem Fensterbrett (ab y 262) fehlt.
     */
    fun roomTop(wDp: Float, hDp: Float): Float = max(40f, minOf(600f - hDp / (wDp / DESIGN_W), 255f))

    // ---------------------------------------------------------------- Schrift
    /** Eine Schaltfläche mit Beschriftung („Antworten“): Grund und Text in einem Bild, so passt sie sich dem Text an und ist auf jeder Android-Version rund. */
    @OptIn(ExperimentalTextApi::class)
    fun pill(context: Context, label: String, background: Color, textColor: Color, sizeSp: Float = 14f, padHDp: Float = 15f, padVDp: Float = 8f, maxWidthDp: Float = 220f): Bitmap {
        val dm = context.resources.displayMetrics
        val density = Density(dm.density, context.resources.configuration.fontScale.coerceIn(0.85f, 1.3f))
        val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr, 4)
        val style = TextStyle(fontFamily = de.nicgeon.couplesapp.core.theme.FigtreeFamily, fontWeight = FontWeight.Bold, fontSize = sizeSp.sp, color = textColor)
        val padH = padHDp * dm.density
        val padV = padVDp * dm.density
        val layout = measurer.measure(
            AnnotatedString(label), style, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
            constraints = Constraints(maxWidth = ((maxWidthDp - 2 * padHDp) * dm.density).roundToInt().coerceAtLeast(1)), layoutDirection = LayoutDirection.Ltr, density = density
        )
        val w = (layout.size.width + 2 * padH).roundToInt()
        val h = (layout.size.height + 2 * padV).roundToInt()
        return bitmap(w, h) {
            drawRoundRect(background, Offset.Zero, Size(w.toFloat(), h.toFloat()), CornerRadius(h / 2f))
            drawText(layout, topLeft = Offset(padH, padV))
        }
    }

    /**
     * Ein Text in einer der Schriften der App als Bild (Zahlen in Bricolage, der Zettel in Handschrift): Glance-Texte kennen nur die Systemschrift.
     * Breite und Höhe ergeben sich aus dem Text, höchstens [maxWidthDp] breit; die Schriftgröße folgt der Einstellung des Geräts.
     */
    @OptIn(ExperimentalTextApi::class)
    fun text(
        context: Context, text: String, family: FontFamily, weight: FontWeight, sizeSp: Float, color: Color, maxWidthDp: Float,
        maxLines: Int = 1, align: TextAlign = TextAlign.Start, lineHeightSp: Float = 0f, letterSpacingSp: Float = 0f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val density = Density(dm.density, context.resources.configuration.fontScale.coerceIn(0.85f, 1.3f))
        val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr, 4)
        val style = TextStyle(
            fontFamily = family, fontWeight = weight, fontSize = sizeSp.sp, color = color, textAlign = align,
            lineHeight = if (lineHeightSp > 0f) lineHeightSp.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
            letterSpacing = if (letterSpacingSp != 0f) letterSpacingSp.sp else androidx.compose.ui.unit.TextUnit.Unspecified
        )
        val layout = measurer.measure(
            AnnotatedString(text), style, overflow = TextOverflow.Ellipsis, softWrap = maxLines > 1, maxLines = maxLines,
            constraints = Constraints(maxWidth = (maxWidthDp * dm.density).roundToInt().coerceAtLeast(1)), layoutDirection = LayoutDirection.Ltr, density = density
        )
        return bitmap(layout.size.width, layout.size.height) { drawText(layout) }
    }
}
