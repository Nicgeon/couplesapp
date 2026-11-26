package de.nicgeon.couplesapp.points

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.home.RoomState
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.home.drawLivingRoomStill
import de.nicgeon.couplesapp.home.rememberCalendarKit
import de.nicgeon.couplesapp.home.withLook
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.widget.WidgetArt
import java.time.LocalTime

// Das Zimmer im Kleinen, mit einem Stück des Shops probeweise aufgestellt (Entwurf „Shop-Erweiterung“: Vorschau, Kacheln, Kauf-Blatt).
// Gezeichnet wird dieselbe Szene wie im Wohnzimmer-Widget (`drawLivingRoomStill`), nur ein Ausschnitt davon.

/** Ausschnitte der Szene in Entwurfskoordinaten (390 x 768). */
internal object ShopCrops {
    /** Das ganze Zimmer ohne den obersten Streifen, im Seitenverhältnis der Vorschau im Shop (130 : 213). */
    val FULL = Rect(0f, 96f, 390f, 736f)
    /** Sessel mit Haustier, im selben Seitenverhältnis. */
    val CHAIR = Rect(232f, 400f, 392f, 662f)
    /** Das Haustier groß. */
    val PET = Rect(248f, 440f, 376f, 650f)
    /** Die Wand, größer für das Kauf-Blatt. */
    val WALL_SHEET = Rect(0f, 96f, 390f, 516f)
    /** Der Boden und der Teppich, größer für das Kauf-Blatt. */
    val FLOOR_SHEET = Rect(0f, 330f, 390f, 750f)
    val CHAIR_SHEET = Rect(212f, 400f, 392f, 640f)
    val PET_SHEET = Rect(240f, 430f, 384f, 622f)

    /** Der Ausschnitt der Vorschau-Karte für eine Rubrik. */
    fun preview(slot: String): Rect = when (slot) {
        ShopSlots.CHAIR -> CHAIR
        ShopSlots.COAT, ShopSlots.OUTFIT -> PET
        else -> FULL
    }

    /** Der Ausschnitt des Kauf-Blatts. */
    fun sheet(slot: String): Rect = when (slot) {
        ShopSlots.FLOOR, ShopSlots.RUG -> FLOOR_SHEET
        ShopSlots.CHAIR -> CHAIR_SHEET
        ShopSlots.COAT, ShopSlots.OUTFIT -> PET_SHEET
        else -> WALL_SHEET
    }

    /** Der quadratische Ausschnitt einer Kachel: genau der Teil des Zimmers, in dem man das Stück erkennt. */
    fun tile(slot: String): Rect = when (slot) {
        ShopSlots.WALL -> Rect(116f, 100f, 266f, 250f)
        ShopSlots.FLOOR -> Rect(90f, 568f, 290f, 768f)
        ShopSlots.RUG -> Rect(45f, 554f, 345f, 854f)
        ShopSlots.WINDOW -> Rect(4f, 204f, 154f, 354f)
        ShopSlots.LAMP -> Rect(0f, 112f, 124f, 236f)
        ShopSlots.FRAME -> Rect(262f, 204f, 390f, 332f)
        ShopSlots.CHAIR -> Rect(212f, 456f, 392f, 636f)
        else -> Rect(248f, 450f, 376f, 578f)
    }
}

/**
 * Ein Ausschnitt [crop] des Wohnzimmers mit dem [look]; [species] ist das Haustier im Sessel. Das Fenster zeigt die Tageszeit des Geräts wie auf der Startseite.
 * Die Lampen leuchten in zwei festen Gefühlen, damit man ihre Schirme sieht (nicht in denen der beiden).
 */
@Composable
internal fun RoomPreview(look: ShopLook, species: String, crop: Rect, modifier: Modifier = Modifier, description: String? = null) {
    val extras = CouplesTheme.extras
    val dark = extras.isDark
    val context = LocalContext.current
    val kit = rememberCalendarKit()
    val font = remember(context) { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.figtree) }
    val label = t(R.string.room_kitchen)
    val windowTime = LocalCouplesUi.current.windowTime
    val tod = remember(windowTime, dark) { if (windowTime) TimeOfDay.forHour(LocalTime.now().hour) else if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY }
    val e = remember(extras, look) { extras.withLook(look) }
    val state = remember(look, species, tod) {
        RoomState(
            myMoodId = "HAPPY", partnerMoodId = "IN_LOVE", myMoodLabel = "", partnerMoodLabel = "", partnerName = "", petSpecies = species, petName = null,
            petPose = PetPose.IDLE, timeOfDay = tod, streakDays = 0, look = look
        )
    }
    val phase = de.nicgeon.couplesapp.pet.LocalPetPhase.current
    val pet = remember(species, look.coat, look.outfit, dark, phase) { WidgetArt.petBitmap(context, species, PetPose.IDLE, look, dark, 200, phase).asImageBitmap() }
    var m = modifier.aspectRatio(crop.width / crop.height).clipToBounds()
    if (description != null) m = m.semantics { contentDescription = description }
    Canvas(m) {
        val k = size.width / crop.width
        withTransform({ scale(k, k, pivot = Offset.Zero); translate(-crop.left, -crop.top) }) {
            drawLivingRoomStill(state, e, kit, font, label, pet, "")
        }
    }
}
