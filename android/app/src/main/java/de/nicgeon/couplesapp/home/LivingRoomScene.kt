package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.adventure.drawBackpack
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.StrokeJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.core.theme.moodEdge
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.points.ShopGift
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.pet.poseDrawable
import de.nicgeon.couplesapp.streak.PLANT_BASE_Y
import de.nicgeon.couplesapp.streak.PLANT_H
import de.nicgeon.couplesapp.streak.PLANT_W
import de.nicgeon.couplesapp.streak.drawPlant
import de.nicgeon.couplesapp.streak.plantDescription
import de.nicgeon.couplesapp.streak.plantStage
import kotlin.math.min
import kotlin.math.roundToInt
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.offline.drawTeaLight
import de.nicgeon.couplesapp.gesture.drawHelpBadge

/** Tageszeit für das Fenster in der Szene (nach der Uhrzeit des Geräts, unabhängig vom Hell/Dunkel-Theme). */
enum class TimeOfDay {
    DAY, EVENING, NIGHT;

    companion object {
        fun forHour(hour: Int): TimeOfDay = when (hour) {
            in 7..16 -> DAY
            in 17..20, 5, 6 -> EVENING
            else -> NIGHT
        }
    }
}

/** Alles, was die Szene anzeigt - die Szene selbst kennt weder Repositories noch Navigation. */
data class RoomState(
    val myMoodId: String?,
    val partnerMoodId: String?,
    val myMoodLabel: String,
    val partnerMoodLabel: String,
    val partnerName: String,
    val petSpecies: String?,
    val petName: String?,
    val petPose: PetPose,
    val timeOfDay: TimeOfDay,
    // Wachstumsphase des Tiers (0 Baby bis 3 Alt)
    val petPhase: Int = de.nicgeon.couplesapp.pet.PetPhase.ADULT,
    val streakDays: Int = 0,
    // 0 gesund, 1 welkt, 2 welkt stark, 3 zerfallen
    val plantWilt: Int = 0,
    // Zufälliges gemeinsames Foto für den Bilderrahmen (null = noch keins oder noch nicht geladen)
    val frameImage: androidx.compose.ui.graphics.ImageBitmap? = null,
    // Heutige Frage des Tages noch unbeantwortet: Punkt auf dem Zettel
    val dailyOpen: Boolean = false,
    /** Die offene Frage des Tages ist eine von damals (Roadmap Punkt 28) */
    val dailyRepeat: Boolean = false,
    // Ein neuer Wochenrückblick liegt bereit: der Vogel auf dem Bilderrahmen bringt einen Brief
    val reviewNew: Boolean = false,
    // Der Abreißkalender an der Wand: nächster Termin, leeres Blatt oder (noch nicht geladen) gar nicht
    val countdown: de.nicgeon.couplesapp.countdown.CountdownCalendar = de.nicgeon.couplesapp.countdown.CountdownCalendar.Hidden,
    // Dekoration zum Jahrestag (Wimpelkette, Ballons, am Tag selbst alles); keine, wenn der Nutzer sie abgeschaltet hat
    val deco: AnniversaryDeco = AnniversaryDeco(),
    // Saisonale Dekoration (Valentinstag), eigener Schalter; nie zusammen mit der zum Jahrestag (SeasonDeco.of)
    val season: SeasonDeco = SeasonDeco(),
    // Punktestand für das Sparschwein auf dem Teppich (null = noch nicht geladen) und gekauftes Zubehör, das im Zimmer erscheint
    val points: Int? = null,
    val items: Set<String> = emptySet(),
    // Der Look aus dem Shop (Wand, Boden, Teppich, Fensterblick, Lampenschirm, Rahmen, Sessel, Fellfarbe, Outfit) und die ungeöffneten Überraschungen auf dem Teppich
    val look: ShopLook = ShopLook.Default,
    val gifts: List<ShopGift> = emptyList(),
    // Namensschilder an den Möbeln, die gerade zu sehen sind (Kennungen siehe ROOM_TAGS); leer = keine
    val tags: Set<String> = emptySet(),
    // Abenteuer-Vorschläge der anderen Person, die auf mich warten (die Karte am Rucksack trägt dann einen rosé Punkt)
    val adventureWaiting: Int = 0,
    // Danke-Zettel an mich, die noch gefaltet sind (ein rosé Zettel lehnt dann am Glas auf der Arbeitsplatte)
    val thanksUnread: Int = 0,
    /** Was gerade hilft (Roadmap Punkt 27): ein kleines Zeichen an der Lampe, null ohne Angabe */
    val myHelp: String? = null,
    val partnerHelp: String? = null,
    /** Zusammen offline (Roadmap Punkt 29): die Kerze auf dem Regal brennt, solange die Zeit läuft */
    val offlineLit: Boolean = false,
    /** Lebendige Möbel: Stand von Pinnwand, Rucksack, Glas und Ideenglas (null = noch nicht geladen, dann wie leer) */
    val scene: HomeScene? = null,
    /** Was auf dem Spielbrett liegt (Einladung, ich bin dran, die andere Person ist dran) */
    val gameBoard: BoardGame = BoardGame.IDLE,
    /** Offene Gutscheine an mich als Päckchen auf dem Tisch (0 bis 3) und ob einer auf meine Bestätigung wartet */
    val giftsOpen: Int = 0,
    val giftConfirm: Boolean = false,
    /** Wie viel vom Teelicht noch übrig ist (1 = gerade angezündet) und die Minuten bis zum Ende */
    val offlineLeft: Float = 1f,
    val offlineMinutesLeft: Int? = null,
    /** Alle Haustiere in der Wohnung (leer = nur das eine aus [petSpecies], etwa im Widget); wo sie sind, weiß der [PetHomeHolder] */
    val pets: List<ScenePet> = emptyList()
) {
    /** Was Haustiere und Vogel zu einem Anlass auf dem Kopf tragen */
    internal val headDeco: HeadDeco get() = HeadDeco.of(deco, season)
}

/** Entwurfsmaße aus dem Designkonzept (390 x 768 dp ohne Navigationsleiste); alles wird gleichmäßig auf die Bildschirmbreite skaliert. */
internal const val DESIGN_W = 390f
internal const val DESIGN_H = 768f
private const val FLOOR_Y = 566f

/** Sessel mit Haustier rechts neben der Tür. */
internal const val CHAIR_X = 242f

/** Der Rucksack der Abenteuer (Ursprung in Entwurfskoordinaten): vor dem Regal, der Körper steht bei x 100 bis 142 auf dem Boden (unten bei y 606). */
internal const val BACKPACK_X = 92f
internal const val BACKPACK_Y = 540f

/** Das Teelicht von „Zusammen offline“ steht oben auf dem Regal, rechts (Mitte des Fußes in Entwurfskoordinaten; die Oberkante des Regals ist y 380). */
internal const val CANDLE_CX = 112f
internal const val CANDLE_BOTTOM = 380f
internal const val CANDLE_SCALE = 0.9f

/** Das Haustier sitzt als 100er Bild im Sessel (Ursprung in Entwurfseinheiten), der Partyhut zur Jahrestag-Dekoration richtet sich danach. */
internal const val PET_X = CHAIR_X + 70f - 50f
internal const val PET_Y = 430f + 134f - 100f
internal const val PET_SIZE = 100f

/** Das Fenster mit der Streak-Pflanze sitzt links neben der Tür: 10 % kleiner und tiefer als im ersten Entwurf (Sims auf y = 351). */
internal const val WINDOW_SCALE = 0.9f
internal const val WINDOW_LEFT = 20f
internal const val WINDOW_TOP = 212f
internal const val WINDOW_SILL_Y = WINDOW_TOP + (300f - 146f) * WINDOW_SCALE
internal fun windowX(oldX: Float) = WINDOW_LEFT + (oldX - 131f) * WINDOW_SCALE

/** Legt die Zeichnung des Fensters (Entwurfskoordinaten des alten Fensters) an seinen neuen Platz. */
private fun DrawScope.withWindow(block: DrawScope.() -> Unit) =
    withTransform({ translate(WINDOW_LEFT, WINDOW_TOP); scale(WINDOW_SCALE, WINDOW_SCALE, pivot = Offset.Zero); translate(-131f, -146f) }) { block() }

/** Reihenfolge, in der die Streak-Sterne im Nachthimmel auftauchen (innerhalb der Scheiben, abseits von Mond und Pflanze). */
private val EXTRA_STARS: List<Pair<Float, Float>> = listOf(
    148f to 212f, 168f to 164f, 206f to 176f, 224f to 214f, 244f to 190f, 182f to 232f, 190f to 160f, 228f to 188f,
    214f to 244f, 246f to 266f, 146f to 186f, 236f to 266f, 200f to 268f, 156f to 270f, 176f to 282f, 246f to 286f,
    162f to 236f, 240f to 222f, 220f to 168f, 150f to 160f, 204f to 218f, 236f to 204f, 172f to 180f, 244f to 246f,
    196f to 242f, 160f to 192f, 224f to 276f, 188f to 188f, 240f to 160f, 212f to 286f
)

@Composable
fun LivingRoomScene(
    state: RoomState,
    onMyLamp: () -> Unit,
    onPartnerLamp: () -> Unit,
    onShelf: () -> Unit,
    onChair: () -> Unit,
    onPlant: () -> Unit = {},
    onFrame: () -> Unit = {},
    onReview: () -> Unit = {},
    onCountdown: () -> Unit = {},
    onPoints: () -> Unit = {},
    /** Ein Paket auf dem Teppich wurde angetippt */
    onGift: (ShopGift) -> Unit = {},
    onDoor: () -> Unit = {},
    /** Der Rucksack vor dem Regal: die Abenteuer-Karten */
    onBackpack: () -> Unit = {},
    /** Das Teelicht auf dem Regal: zusammen offline */
    onCandle: () -> Unit = {},
    shootingStar: Boolean = false,
    onShootingStarDone: () -> Unit = {},
    /** Platz oben für Karte und Raumwechsler: die Szene schrumpft nur, soweit er nicht ohnehin frei ist */
    topInset: Dp = 0.dp,
    /** Ein Möbel wurde benutzt: sein Namensschild muss nicht mehr stehen */
    onTagUsed: (String) -> Unit = {},
    /** Höhe in Pixeln, die Kopf, Heute-Karte und Raumwechsler von oben überdecken: Wandschmuck an der Decke (Lichterkette) hängt darunter */
    topCoverPx: Float = 0f,
    modifier: Modifier = Modifier,
    /** Wo die Haustiere gerade sind (gemeinsam mit der Küche) */
    petHome: PetHomeHolder = remember { PetHomeHolder() },
    /** Ein Tier wurde angetippt (seine Kennung) */
    onPet: (String) -> Unit = { onChair() },
    overlay: @Composable () -> Unit = {}
) {
    val themeExtras = CouplesTheme.extras
    // Wand, Boden und Teppich nach dem gewählten Look; der Standard ergibt genau die bisherigen Farben
    val extras = remember(themeExtras, state.look) { themeExtras.withLook(state.look) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val signFont = remember(context) { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.figtree) }
    val kitchenLabel = t(R.string.room_kitchen)
    val calendarKit = rememberCalendarKit()
    // Letzte Berührung irgendwo in der Szene (nur beobachtet, nichts wird abgefangen): nach 20 Sekunden Ruhe spielt der Vogel
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    BoxWithConstraints(
        // Zuschneiden: die Wand ist größer als der Bildschirm gezeichnet und würde sonst beim Wischen in den Nachbarraum ragen
        modifier = modifier.fillMaxSize().clipToBounds().pointerInput(Unit) {
            awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); lastTouch = System.currentTimeMillis() } }
        }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        // Gleichmäßig skalieren; ist der Bildschirm höher als der Entwurf, wächst die Wand nach oben, die Möbel bleiben am Boden.
        val s = min(widthPx / DESIGN_W, (heightPx - with(density) { topInset.toPx() }) / DESIGN_H)
        val originX = (widthPx - DESIGN_W * s) / 2f
        val originY = heightPx - DESIGN_H * s
        // Entwurfshöhe, ab der die Wand frei ist: auf hohen Telefonen 0, wenn die Szene Platz nach oben hat; sonst liegt die Decke hinter der Karte
        val freeWallTop = ((topCoverPx - originY) / s).coerceAtLeast(0f)
        val use: (String, () -> Unit) -> (() -> Unit) = { id, action -> { onTagUsed(id); action() } }

        val myLamp = rememberLamp(state.myMoodId, extras)
        val partnerLamp = rememberLamp(state.partnerMoodId, extras)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRoom(extras, s, originX, originY, myLamp.glow, partnerLamp.glow, state.timeOfDay, state.streakDays, kitchenLabel, signFont, state.deco, state.season, state.look, lightsTop = if ("lights" in state.items) freeWallTop else null, topY = -originY / s)
                }
        )

        // Pendelleuchten: links du, rechts der Partner; was gerade hilft, steht als kleines Zeichen oben rechts am Schirm (Roadmap Punkt 27)
        val badgeFill = androidx.compose.material3.MaterialTheme.colorScheme.surface
        val badgeTone = de.nicgeon.couplesapp.core.theme.MoodFamily.QUIET.tone(extras.isDark)
        val myHelpPainter = state.myHelp?.let { androidx.compose.ui.graphics.vector.rememberVectorPainter(de.nicgeon.couplesapp.gesture.helpIcon(it)) }
        val partnerHelpPainter = state.partnerHelp?.let { androidx.compose.ui.graphics.vector.rememberVectorPainter(de.nicgeon.couplesapp.gesture.helpIcon(it)) }
        val myHelpText = de.nicgeon.couplesapp.gesture.helpsText(state.myHelp)?.let { " $it." }.orEmpty()
        val partnerHelpText = de.nicgeon.couplesapp.gesture.helpsText(state.partnerHelp)?.let { " $it." }.orEmpty()
        RoomObject(6f, 104f, 112f, 110f, s, originX, originY,
            description = de.nicgeon.couplesapp.mood.myLampDescription(state.myMoodId, state.myMoodLabel) + myHelpText,
            onClick = use("lamp_me", onMyLamp), pulseKey = state.myMoodId, lift = false
        ) {
            drawLamp(extras, myLamp.shade, myLamp.on, state.look.lamp)
            myHelpPainter?.let { drawHelpBadge(it, HELP_BADGE_X, HELP_BADGE_Y, HELP_BADGE_R, badgeFill, badgeTone) }
        }
        RoomObject(272f, 104f, 112f, 110f, s, originX, originY,
            description = de.nicgeon.couplesapp.mood.partnerLampDescription(state.partnerName, state.partnerMoodId, state.partnerMoodLabel) + partnerHelpText + " " + t(R.string.gesture_lamp_tap),
            onClick = use("lamp_partner", onPartnerLamp), pulseKey = state.partnerMoodId, lift = false
        ) {
            drawLamp(extras, partnerLamp.shade, partnerLamp.on, state.look.lamp)
            partnerHelpPainter?.let { drawHelpBadge(it, HELP_BADGE_X, HELP_BADGE_Y, HELP_BADGE_R, badgeFill, badgeTone) }
        }

        // Tür in der Mitte der Rückwand: führt in die Küche (gezeichnet im Hintergrund, hier nur die Tippfläche samt Schild)
        RoomObject(
            DOOR_X0 - 24f, DOOR_Y0 - 44f, DOOR_W + 40f, DOOR_YB - DOOR_Y0 + 62f, s, originX, originY,
            description = t(R.string.room_door_to, kitchenLabel), onClick = onDoor, lift = false
        ) { }

        // Regal (Quiz) und Sessel mit Haustier
        RoomObject(14f, 380f, 112f, 210f, s, originX, originY, description = t(R.string.common_quiz), onClick = use("shelf", onShelf)) { drawShelf(extras) }
        // Abenteuer: der Rucksack vor der rechten Ecke des Regals, neben der offenen Tür. Schlaff ohne Plan, eine Karte steckt heraus, wenn ein Vorschlag
        // auf mich wartet (dann wippt er öfter), prall gepackt für ein angenommenes Abenteuer (hüpft einmal, wenn es dazukommt), Aufnäher für Erlebtes
        val pack = SceneLogic.pack(state.scene?.pack, state.adventureWaiting)
        val packMotion = rememberLivelyMotion(state.scene)
        val packBeat = rememberIdleBeat(true, if (pack.card) 3_500 else 9_000, if (pack.card) 5_000 else 15_000, 900)
        RoomObject(
            BACKPACK_X, BACKPACK_Y, de.nicgeon.couplesapp.adventure.BACKPACK_W + 4f, de.nicgeon.couplesapp.adventure.BACKPACK_H, s, originX, originY,
            description = LivelyTexts.describe(t(R.string.adventure_pack_desc), LivelyTexts.pack(pack, state.partnerName)),
            onClick = use("backpack", onBackpack), pulseKey = state.adventureWaiting
        ) {
            val packed = packMotion.pack.progress(packMotion.changes.packed, state.scene)
            // Wippen im Leerlauf (mit Karte stärker) und ein Hüpfer beim Packen
            val sway = (if (pack.card) 5f else 3f) * damped(packBeat.value, 2f)
            translate(0f, -6f * hop(if (packed < 1f) packed else 0f)) { drawBackpack(extras.isDark, pack, sway) }
        }
        // Zusammen offline: ein Teelicht oben auf dem Regal; es brennt still, solange ihr offline seid, wiegt die Flamme langsam und brennt herunter
        // (die Tippfläche ist mit 50 × 48 größer als die Zeichnung)
        val flame = rememberLoop(state.offlineLit, 3_000)
        RoomObject(
            CANDLE_CX - 25f, CANDLE_BOTTOM - 46f, 50f, 48f, s, originX, originY,
            description = LivelyTexts.describe(
                if (state.offlineLit) t(R.string.offline_candle_desc_lit) else t(R.string.offline_candle_desc, state.partnerName),
                LivelyTexts.candle(state.offlineLit, state.offlineMinutesLeft)
            ),
            onClick = use("candle", onCandle), pulseKey = state.offlineLit
        ) {
            val sway = if (state.offlineLit) 4f * kotlin.math.sin(flame.value * 2f * Math.PI.toFloat()) else 0f
            drawTeaLight(25f, 46f, CANDLE_SCALE, state.offlineLit, extras.isDark, left = state.offlineLeft, sway = sway)
        }
        RoomObject(CHAIR_X, 430f, 140f, 200f, s, originX, originY,
            description = petsDescription(state.scenePets()), onClick = use("chair", onChair)
        ) { drawChairModel(state.look.chair, extras) }
        // Kissen fürs Tier (Zubehör aus dem Shop) liegt unter dem Haustier
        RoomCushionLayer(state.items, extras, s, originX, originY)
        // Sind alle Tiere weggelaufen, bleibt der Sessel leer (nur ein Haar auf dem Kissen)
        val pets = state.scenePets()
        if (pets.isNotEmpty() && pets.all { it.away }) EmptyChair(state, s, originX, originY)
        val petTap: (String) -> Unit = { id -> onTagUsed("chair"); onPet(id) }

        // Streak-Pflanze: der Topf steht auf dem Fensterbrett (Oberkante siehe WINDOW_SILL_Y), nicht davor in der Luft
        val plantScale = 0.62f * WINDOW_SCALE
        val plantStage = plantStage(state.streakDays)
        RoomObject(
            windowX(128f), WINDOW_SILL_Y + 1f - PLANT_BASE_Y * plantScale, PLANT_W * plantScale, PLANT_H * plantScale, s, originX, originY,
            description = t(R.string.home_streak_tage_in_folge_tippen, state.streakDays, plantDescription(state.streakDays, state.plantWilt)),
            onClick = use("plant", onPlant)
        ) { scale(plantScale, plantScale, pivot = Offset.Zero) { drawPlant(plantStage, extras.isDark, state.plantWilt) } }

        // Tiere auf dem Sessel, der Fensterbank und vor der Tür
        PetsLayer(0, front = false, state, petHome, s, originX, originY, petTap)

        // Gekauftes Zubehör (Lichterkette, Monstera, Kerzen, Rahmen, Kaktus, Ball) und das Sparschwein auf dem Teppich
        RoomAccessoriesLayer(state.items, extras, s, originX, originY)
        RoomObject(
            PIGGY_X, PIGGY_Y, PIGGY_OBJ_W, PIGGY_OBJ_H, s, originX, originY,
            description = t(R.string.points_piggy_cd, state.points ?: 0), onClick = use("piggy", onPoints), pulseKey = state.points
        ) { drawPiggyWithTag(extras, state.points, calendarKit) }
        // Überraschungen für das Paar liegen als Pakete auf dem Teppich (höchstens drei); wer sie angetippt hat, packt aus oder nimmt zurück
        state.gifts.take(GIFT_SPOTS.size).forEachIndexed { i, gift ->
            val spot = GIFT_SPOTS[i]
            RoomObject(
                spot.x, spot.y, GIFT_W, GIFT_H, s, originX, originY,
                description = if (gift.fromMe) t(R.string.points_gift_cd_mine) else t(R.string.points_gift_cd_theirs, state.partnerName),
                onClick = { onGift(gift) }
            ) { drawGiftBox(extras.isDark) }
        }

        // Tiere auf dem Teppich, vor allem anderen
        PetsLayer(0, front = true, state, petHome, s, originX, originY, petTap)

        // Bilderrahmen an der Wand rechts: nimmt das Format des Fotos an (16:9 oder 1:1), Tippen öffnet die Erinnerungen.
        // Oben auf dem Rahmen sitzt der Vogel des Wochenrückblicks und zieht ihn schief; nach 20 Sekunden Ruhe hüpft er hin und her.
        val frameWide = state.frameImage?.let { it.width.toFloat() / it.height >= 1.4f } ?: true
        val reduce = LocalCouplesUi.current.reduceMotion
        val baseTilt = if (state.reviewNew) 6f else 3f
        val tilt = remember { Animatable(baseTilt) }
        val hopFrom = remember { mutableFloatStateOf(0f) }      // 0 = rechte Ecke, 1 = linke Seite
        val hopTo = remember { mutableFloatStateOf(0f) }
        val jump = remember { Animatable(0f) }
        var facingRight by remember { mutableStateOf(false) }
        var awake by remember { mutableStateOf(state.reviewNew) }
        // Der Rahmen hängt am Nagel; Maße des gezeichneten Rahmens (Objektkoordinaten)
        val nailX = 54f
        val nailY = if (frameWide) 7f else 1f
        val edgeY = if (frameWide) 18f else 9f
        val feetRight = if (frameWide) 82f else 76f
        val feetLeft = if (frameWide) 26f else 38f
        fun birdPos() = hopFrom.floatValue + (hopTo.floatValue - hopFrom.floatValue) * jump.value
        fun airHeight() = kotlin.math.sin(Math.PI * jump.value).toFloat() * 18f

        LaunchedEffect(state.reviewNew, reduce) {
            awake = state.reviewNew
            hopFrom.floatValue = 0f; hopTo.floatValue = 0f; jump.snapTo(0f); facingRight = false
            tilt.snapTo(baseTilt)
            if (reduce) return@LaunchedEffect
            val scope = this
            suspend fun hop(to: Float) {
                facingRight = to < hopFrom.floatValue
                hopTo.floatValue = to
                scope.launch { tilt.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                jump.snapTo(0f)
                jump.animateTo(1f, tween(520, easing = LinearEasing))
                hopFrom.floatValue = to; jump.snapTo(0f)
                facingRight = to >= 0.5f
                // Der Rahmen schaukelt nach der Landung aus und kommt auf der Seite des Vogels zur Ruhe
                scope.launch { tilt.animateTo(baseTilt * (1f - 2f * to), spring(dampingRatio = 0.2f, stiffness = Spring.StiffnessVeryLow)) }
            }
            var nextSmallHop = System.currentTimeMillis() + 12_000
            while (true) {
                val now = System.currentTimeMillis()
                if (now - lastTouch >= IDLE_BEFORE_PLAY_MS) {
                    // Nach 20 Sekunden Ruhe: wach werden und hin und her springen, bis wieder jemand tippt
                    awake = true
                    hop(1f)
                    delay(2200)
                    if (System.currentTimeMillis() - lastTouch < IDLE_BEFORE_PLAY_MS) { hop(0f); awake = state.reviewNew; delay(1000); continue }
                    hop(0f)
                    delay((5000..9000).random().toLong())
                } else if (state.reviewNew && now >= nextSmallHop) {
                    // Brief da: ab und zu ein kleiner Hüpfer auf der Stelle
                    scope.launch { tilt.animateTo(baseTilt - 3f, spring(stiffness = Spring.StiffnessHigh)); tilt.animateTo(baseTilt, spring(dampingRatio = 0.25f, stiffness = Spring.StiffnessVeryLow)) }
                    jump.animateTo(1f, tween(380, easing = LinearEasing)); jump.snapTo(0f)
                    nextSmallHop = System.currentTimeMillis() + (9_000..16_000).random()
                } else delay(500)
            }
        }
        RoomObject(
            276f, 224f, 108f, 104f, s, originX, originY,
            description = t(R.string.memories_frame_description), onClick = use("frame", onFrame)
        ) {
            // Mittelpunkt bleibt gleich, nur Breite und Höhe wechseln; der ganze Rahmen dreht sich um den Nagel
            withTransform({ rotate(tilt.value, pivot = Offset(nailX, nailY)) }) {
                if (frameWide) drawPhotoFrame(extras, 0f, 18f, 108f, 66f, state.frameImage, wide = true, style = frameStyle(state.look.frame, extras.isDark))
                else drawPhotoFrame(extras, 12f, 9f, 84f, 84f, state.frameImage, wide = false, style = frameStyle(state.look.frame, extras.isDark))
            }
        }
        // Der Vogel: sitzt mit den Füßen auf der Oberkante und dreht sich mit dem Rahmen mit
        BirdObject(
            anchorX = {
                val fx = feetRight + (feetLeft - feetRight) * birdPos()
                val rad = Math.toRadians(tilt.value.toDouble())
                val dx = fx - nailX; val dy = edgeY - nailY
                276f + nailX + (dx * kotlin.math.cos(rad) - dy * kotlin.math.sin(rad)).toFloat()
            },
            anchorY = {
                val fx = feetRight + (feetLeft - feetRight) * birdPos()
                val rad = Math.toRadians(tilt.value.toDouble())
                val dx = fx - nailX; val dy = edgeY - nailY
                224f + nailY + (dx * kotlin.math.sin(rad) + dy * kotlin.math.cos(rad)).toFloat() - airHeight()
            },
            rotation = { tilt.value + (if (jump.value > 0f) (if (facingRight) 14f else -14f) * kotlin.math.sin(Math.PI * jump.value).toFloat() else 0f) },
            airborne = { jump.value > 0f },
            facingRight = facingRight, awake = awake, hasLetter = state.reviewNew, head = state.headDeco,
            s = s, originX = originX, originY = originY,
            description = if (state.reviewNew) t(R.string.review_note_new) else t(R.string.review_title),
            onClick = use("bird", onReview)
        )

        // Abreißkalender mit dem nächsten Countdown: rechts an der Wand unter dem Bilderrahmen. Der Jahrestag aus Konto > Paar ist immer dabei, sobald es ein Datum gibt.
        val countdown = state.countdown
        if (countdown !is CountdownCalendar.Hidden) {
            val calendarDescription = when {
                countdown !is CountdownCalendar.Next -> t(R.string.countdown_cal_desc_empty)
                countdown.days == 0 -> t(R.string.countdown_cal_desc_today, countdown.name)
                countdown.days == 1 -> t(R.string.countdown_cal_desc_tomorrow, countdown.name)
                else -> tPlural(R.plurals.countdown_cal_desc_in, countdown.days, countdown.name)
            }
            RoomObject(CAL_X, CAL_Y, CAL_W, CAL_H, s, originX, originY, description = calendarDescription, onClick = use("calendar", onCountdown)) { drawCountdownCalendar(extras, countdown, calendarKit) }
        }
        // Am Jahrestag selbst: Schild „n Jahre“ über der Tür, Konfetti mit Herzen und der Partyhut des Haustiers (der Vogel trägt seinen selbst)
        val plaqueText = remember(state.deco.years) { if (state.deco.years >= 1) tPlural(R.plurals.countdown_deco_years, state.deco.years) else "" }
        if (state.deco.stage >= 3) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) {
                    if (plaqueText.isNotEmpty()) drawPlaque(extras.isDark, plaqueText, calendarKit)
                    drawFestiveConfetti(extras.isDark, CONFETTI_LIVING)
                    // Den Partyhut trägt das Tier selbst (PetsLayer), damit er mit dem Kopf wippt
                }
            }
        } else if (countdown is CountdownCalendar.Next && countdown.days == 0) {
            // Am Tag eines anderen Termins liegt Konfetti im Zimmer: feststehend, nichts blinkt
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) { drawRoomConfetti(extras.isDark) }
            }
        }

        // Namensschilder (roher Text): ganz oben über den Möbeln, unter Sternschnuppe und Overlay
        RoomTags(
            room = 0, visible = state.tags, partnerName = state.partnerName, s = s, originX = originX, originY = originY,
            actions = mapOf(
                "lamp_me" to use("lamp_me", onMyLamp), "lamp_partner" to use("lamp_partner", onPartnerLamp), "plant" to use("plant", onPlant),
                "shelf" to use("shelf", onShelf), "chair" to use("chair", onChair), "piggy" to use("piggy", onPoints), "frame" to use("frame", onFrame),
                "bird" to use("bird", onReview), "calendar" to use("calendar", onCountdown), "backpack" to use("backpack", onBackpack),
                "candle" to use("candle", onCandle)
            ),
            ids = if (state.countdown is CountdownCalendar.Hidden) ROOM_TAG_IDS - "calendar" else ROOM_TAG_IDS
        )

        if (shootingStar) ShootingStar(s, originX, originY, onShootingStarDone)

        overlay()
    }
}

private fun petMoodWord(pose: PetPose): String = when (pose) {
    PetPose.HAPPY -> t(R.string.home_gluecklich)
    PetPose.SLEEPY -> t(R.string.home_muede)
    else -> de.nicgeon.couplesapp.pet.poseLabel(pose)
}

/** Der leere Sessel, solange alle Tiere weggelaufen sind. */
@Composable
private fun EmptyChair(state: RoomState, s: Float, originX: Float, originY: Float) {
    val sizeDp = with(LocalDensity.current) { (PET_SIZE * s).toDp() }
    val x = originX + PET_X * s
    val y = originY + (PET_Y + chairPetDy(state.look.chair)) * s
    de.nicgeon.couplesapp.pet.PetImage("cat", PetPose.AWAY, Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(sizeDp), look = state.look)
}

/** Was der Sessel sagt: Das Tier darauf hat seine eigene Beschreibung (es kann auch gerade woanders sein). */
private fun petsDescription(pets: List<ScenePet>): String =
    if (pets.size == 1 && pets[0].away) t(R.string.home_haustier, pets[0].name, petMoodWord(pets[0].pose)) else t(R.string.pets_chair_desc)

internal class LampLook(val shade: Color, val glow: Pair<Color, Float>, val on: Boolean)

/** Lampenfarbe und Stärke des Wandlichts für eine Stimmung: jedes Gefühl hat seinen eigenen Ton, ohne Stimmung bleibt die Lampe aus. */
internal fun lampLook(moodId: String?, extras: CouplesExtras): LampLook {
    val color = moodColorOf(moodId)
    val shade = color ?: extras.lampOff
    return LampLook(shade, shade to (if (color == null) 0f else extras.glowAlpha), color != null)
}

/** Lampenfarbe und Wandlicht folgen dem Ton des Gefühls und gehen sanft ineinander über. */
@Composable
private fun rememberLamp(moodId: String?, extras: CouplesExtras): LampLook {
    val target = lampLook(moodId, extras)
    val duration = if (LocalCouplesUi.current.reduceMotion) 0 else 700
    val shade by animateColorAsState(target.shade, tween(duration), label = "lampShade")
    val glowAlpha by animateFloatAsState(target.glow.second, tween(duration), label = "lampGlow")
    return LampLook(shade, shade to glowAlpha, target.on)
}

/**
 * Das Wohnzimmer als Standbild (für das Wohnzimmer-Widget): dieselben Zeichnungen wie [LivingRoomScene], in Entwurfskoordinaten (390 breit),
 * ohne Tippflächen und ohne Bewegung. Den Ausschnitt legt der Aufrufer mit translate und scale fest. [petImage] ist das Haustier als fertiges Bild
 * (null: kein Haustier im Sessel), [plaque] der Text des Schilds am Jahrestag.
 */
internal fun DrawScope.drawLivingRoomStill(
    state: RoomState, e: CouplesExtras, kit: CalendarKit, signFont: android.graphics.Typeface?, kitchenLabel: String,
    petImage: androidx.compose.ui.graphics.ImageBitmap?, plaque: String
) {
    val du = lampLook(state.myMoodId, e)
    val ben = lampLook(state.partnerMoodId, e)
    // Wand und Boden weit über den Entwurf hinaus: das Standbild richtet sich nach dem Maßstab, nicht nach der Fenstergröße
    rr(e.wall, -600f, -600f, 1590f, 600f + FLOOR_Y)
    rr(e.floor, -600f, FLOOR_Y, 1590f, 900f)
    drawRoom(e, 1f, 0f, 0f, du.glow, ben.glow, state.timeOfDay, state.streakDays, kitchenLabel, signFont, state.deco, state.season, state.look, topY = -300f)
    withTransform({ translate(6f, 104f) }) { drawLamp(e, du.shade, du.on, state.look.lamp) }
    withTransform({ translate(272f, 104f) }) { drawLamp(e, ben.shade, ben.on, state.look.lamp) }
    withTransform({ translate(14f, 380f) }) { drawShelf(e) }
    drawTeaLight(CANDLE_CX, CANDLE_BOTTOM, CANDLE_SCALE, state.offlineLit, e.isDark, left = state.offlineLeft)
    withTransform({ translate(CHAIR_X, 430f) }) { drawChairModel(state.look.chair, e) }
    petImage?.let {
        drawImage(it, dstOffset = IntOffset(PET_X.roundToInt(), (PET_Y + chairPetDy(state.look.chair)).roundToInt()), dstSize = androidx.compose.ui.unit.IntSize(PET_SIZE.roundToInt(), PET_SIZE.roundToInt()))
    }
    val plantScale = 0.62f * WINDOW_SCALE
    withTransform({ translate(windowX(128f), WINDOW_SILL_Y + 1f - PLANT_BASE_Y * plantScale); scale(plantScale, plantScale, pivot = Offset.Zero) }) {
        drawPlant(plantStage(state.streakDays), e.isDark, state.plantWilt)
    }
    // Rahmen am Nagel und der Vogel auf der Oberkante: die Grundstellung der Szene (leicht schief, Vogel rechts, schlafend)
    val tilt = 3f
    val nailX = 54f; val nailY = 7f; val edgeY = 18f; val feetX = 82f
    withTransform({ translate(276f, 224f); rotate(tilt, pivot = Offset(nailX, nailY)) }) { drawPhotoFrame(e, 0f, 18f, 108f, 66f, null, wide = true, style = frameStyle(state.look.frame, e.isDark)) }
    val rad = Math.toRadians(tilt.toDouble())
    val dx = feetX - nailX; val dy = edgeY - nailY
    val birdX = 276f + nailX + (dx * kotlin.math.cos(rad) - dy * kotlin.math.sin(rad)).toFloat()
    val birdY = 224f + nailY + (dx * kotlin.math.sin(rad) + dy * kotlin.math.cos(rad)).toFloat()
    withTransform({ translate(birdX - 30f, birdY - 50f) }) { drawBird(e, tilt, facingRight = false, awake = false, hasLetter = false, airborne = false, sparkle = 0.5f, head = state.headDeco) }
    val countdown = state.countdown
    if (countdown !is CountdownCalendar.Hidden) withTransform({ translate(CAL_X, CAL_Y) }) { drawCountdownCalendar(e, countdown, kit) }
    val petHead = state.headDeco.withOutfit(state.look.outfit)
    if (petHead != HeadDeco.NONE) state.petSpecies?.let { drawPetHat(e.isDark, it, state.petPose, chairPetDy(state.look.chair), state.petPhase, petHead) }
    if (state.deco.stage >= 3) {
        if (plaque.isNotEmpty()) drawPlaque(e.isDark, plaque, kit)
        drawFestiveConfetti(e.isDark, CONFETTI_LIVING)
    } else if (countdown is CountdownCalendar.Next && countdown.days == 0) {
        drawRoomConfetti(e.isDark)
    }
}

/**
 * Ein antippbarer Gegenstand: in Entwurfskoordinaten platziert, mindestens 48 dp groß, mit Bildschirmleser-Text,
 * hebt sich beim Drücken leicht an und pulsiert einmal, wenn sich [pulseKey] ändert (z. B. neue Stimmung des Partners).
 */
@Composable
internal fun RoomObject(
    x: Float, y: Float, w: Float, h: Float,
    s: Float, originX: Float, originY: Float,
    description: String,
    onClick: () -> Unit,
    pulseKey: Any? = null,
    lift: Boolean = true,
    draw: DrawScope.() -> Unit
) {
    val density = LocalDensity.current
    val ui = LocalCouplesUi.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val liftPx by animateFloatAsState(
        if (pressed && lift && !ui.reduceMotion) -4f * s else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "lift"
    )
    val pulse = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(pulseKey) {
        if (first) {
            first = false
        } else if (ui.pulseLamps && !ui.reduceMotion) {
            pulse.animateTo(1.12f, spring(stiffness = Spring.StiffnessMedium))
            pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }
    val wDp = with(density) { (w * s).toDp() }
    val hDp = with(density) { (h * s).toDp() }
    Box(
        modifier = Modifier
            .offset { IntOffset((originX + x * s).roundToInt(), (originY + y * s + liftPx).roundToInt()) }
            .size(wDp, hDp)
            .graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            scale(s, s, pivot = Offset.Zero) { draw() }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Zeichnen (Entwurfskoordinaten, 1 Einheit = 1 dp bei 390 dp Breite)
// ---------------------------------------------------------------------------------------------

internal fun DrawScope.rr(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 0f, alpha: Float = 1f) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r), alpha = alpha)

internal fun DrawScope.ellipse(color: Color, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float = 1f) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha = alpha)

private fun DrawScope.glow(color: Color, alpha: Float, cx: Float, cy: Float, rx: Float, ry: Float) {
    if (alpha <= 0f) return
    withTransform({ scale(1f, ry / rx, pivot = Offset(cx, cy)) }) {
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), Offset(cx, cy), rx),
            radius = rx, center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawRoom(
    e: CouplesExtras, s: Float, ox: Float, oy: Float,
    du: Pair<Color, Float>, ben: Pair<Color, Float>, tod: TimeOfDay, streakDays: Int,
    kitchenLabel: String, signFont: android.graphics.Typeface?, deco: AnniversaryDeco, season: SeasonDeco, look: ShopLook = ShopLook.Default,
    /** Die Lichterkette hängt, wenn sie gekauft ist, ab dieser Entwurfshöhe (unter der Karte) quer über die Rückwand; null = keine */
    lightsTop: Float? = null,
    /** Oberste sichtbare Entwurfshöhe: auf hohen Telefonen reicht die Wand über den Entwurf hinaus nach oben, das Muster der Tapete auch */
    topY: Float = 0f
) {
    // Wand und Boden reichen bis an die Ränder, auch wenn der Bildschirm höher/breiter ist als der Entwurf
    val floorTop = oy + FLOOR_Y * s
    drawRect(e.wall, Offset.Zero, Size(size.width, floorTop))
    drawRect(e.floor, Offset(0f, floorTop), Size(size.width, size.height - floorTop))
    withTransform({ translate(ox, oy); scale(s, s, pivot = Offset.Zero) }) {
        // Tapete (Streifen oder Pünktchen) liegt auf der Wandfarbe, unter allem anderen
        drawWallPattern(look.wall, wallPalette(look.wall, e.isDark), topY)
        rr(e.wallLow, -200f, 470f, 790f, 96f)
        rr(e.baseboard, -200f, 466f, 790f, 5f, alpha = 0.5f)
        glow(du.first, du.second, 62f, 262f, 140f, 170f)
        glow(ben.first, ben.second, 328f, 262f, 140f, 170f)
        withWindow {
            drawWindow(e, tod, streakDays, look.window)
            if (season.has(Season.VALENTINE)) drawWindowHearts(e.isDark, WINDOW_HEARTS_LIVING)
        }
        rr(e.baseboard, -200f, 560f, 790f, 10f)
        // Boden: Dielen, Eiche, Fischgrät, Schachbrett, Terrakotta oder Schiefer
        drawFloorPattern(look.floor, floorPalette(look.floor, e.isDark))
        // Teppich
        drawRug(look.rug, rugPalette(look.rug, e.isDark))
        // Tür in der Mitte der Rückwand (Blick in die Küche) mit Schild
        drawDoorway(e.isDark, DoorHint.KITCHEN)
        drawDoorSign(e.isDark, kitchenLabel, signFont)
        // Dekoration zum Jahrestag: Wimpelkette und Ballons hängen an der Wand, hinter Lampen und Möbeln; am Tag selbst hängt das Schild in der Mitte
        if (deco.stage >= 1) drawBunting(e.isDark, skipCenter = deco.stage >= 3 && deco.years >= 1)
        if (deco.stage >= 2) drawBalloons(e.isDark)
        // Valentinstag: Herzgirlande an der Wand, am Tag selbst Rosenblätter auf Boden und Teppich
        if (season.has(Season.VALENTINE)) drawHeartGarland(e.isDark)
        if (season.isDay(Season.VALENTINE)) drawPetals(e.isDark, kitchen = false)
        // Lichterkette (Zubehör aus dem Shop): hinter den Lampen, direkt unter dem Streifen, den die Karte oben überdeckt
        if (lightsTop != null) withTransform({ translate(0f, lightsTop) }) { drawRoomLights(e.isDark) }
    }
}

private fun DrawScope.drawWindow(e: CouplesExtras, tod: TimeOfDay, streakDays: Int, view: String = "sky") {
    // Mit einem Fensterblick aus dem Shop kommen Mond und Sterne erst nach der abgedunkelten Szenerie, sonst schluckt sie die Nacht
    val scenery = view != "sky"
    val (top, bottom) = when (tod) {
        TimeOfDay.DAY -> Color(0xFFBBD6F4) to Color(0xFFF8E6CC)
        TimeOfDay.EVENING -> Color(0xFF6C5CA8) to Color(0xFFF2A98A)
        TimeOfDay.NIGHT -> Color(0xFF0F0B2A) to Color(0xFF2A2060)
    }
    rr(e.windowFrame, 131f, 146f, 128f, 158f, 12f)
    drawRoundRect(
        Brush.verticalGradient(listOf(top, bottom), startY = 154f, endY = 296f),
        Offset(139f, 154f), Size(112f, 142f), CornerRadius(6f)
    )
    when (tod) {
        TimeOfDay.NIGHT -> if (!scenery) {
            val star = Color(0xFFF1ECFF)
            listOf(152f to 170f, 176f to 196f, 160f to 250f, 232f to 168f, 238f to 240f, 186f to 272f)
                .forEachIndexed { i, (x, y) -> drawCircle(star, if (i % 2 == 0) 1.6f else 1.2f, Offset(x, y)) }
            drawCircle(Color(0xFFF5E6B8), 15f, Offset(212f, 196f))
            drawCircle(Color(0xFF1B1544), 12f, Offset(218f, 192f))
            // pro Streak-Tag ein weiterer Stern (bis 30)
            repeat(streakDays.coerceIn(0, EXTRA_STARS.size)) { i ->
                val (x, y) = EXTRA_STARS[i]
                drawCircle(star, if (i % 3 == 0) 1.5f else 1.1f, Offset(x, y))
            }
        }
        TimeOfDay.EVENING -> {
            drawCircle(Color(0xFFFFD9A0), 22f, Offset(212f, 262f))
            ellipse(Color.White, 170f, 226f, 24f, 8f, alpha = 0.35f)
        }
        TimeOfDay.DAY -> {
            drawCircle(Color(0xFFFFE9B0), 26f, Offset(212f, 204f))
            ellipse(Color.White, 170f, 250f, 26f, 9f)
            ellipse(Color.White, 184f, 244f, 16f, 9f)
        }
    }
    if (scenery) {
        drawWindowScenery(view, tod)
        if (tod == TimeOfDay.NIGHT) drawNightSkyOverScenery(EXTRA_STARS.take(streakDays.coerceIn(0, EXTRA_STARS.size)))
    }
    rr(e.windowFrame, 192f, 154f, 6f, 142f)
    rr(e.windowFrame, 139f, 222f, 112f, 6f)
    rr(e.windowFrame, 125f, 300f, 140f, 9f, 3f)
}

/** Lage des Zeichens „was hilft“ im Raster der Lampe (oben rechts am Schirm). */
private const val HELP_BADGE_X = 96f
private const val HELP_BADGE_Y = 34f
private const val HELP_BADGE_R = 14f

internal fun DrawScope.drawLamp(e: CouplesExtras, shade: Color, on: Boolean, shape: String = "dome") {
    drawLine(e.cord, Offset(56f, -104f), Offset(56f, 38f), 3f)
    drawLampShade(shape, shade, if (on && !e.isDark) moodEdge(shade) else null)
    val bulb = if (on) e.bulb else e.bulb.copy(alpha = 0.35f)
    ellipse(bulb, 56f, 78f, 38f, 5f, alpha = 0.95f)
    if (on) drawCircle(e.bulb, 16f, Offset(56f, 86f), alpha = 0.22f)
    drawCircle(bulb, 8f, Offset(56f, 84f))
}

private fun DrawScope.drawShelf(e: CouplesExtras) {
    ellipse(Color.Black, 56f, 204f, 54f, 6f, alpha = e.shadowAlpha)
    rr(e.wood, 4f, 0f, 104f, 198f, 8f)
    rr(e.woodDark, 10f, 8f, 92f, 182f, 4f)
    rr(e.wood, 10f, 66f, 92f, 5f)
    rr(e.wood, 10f, 128f, 92f, 5f)
    // oberes Fach
    rr(e.violet, 14f, 28f, 10f, 38f); rr(e.rose, 25f, 34f, 8f, 32f); rr(e.honey, 34f, 24f, 12f, 42f)
    rr(e.sage, 47f, 36f, 9f, 30f); rr(e.dusk, 57f, 30f, 11f, 36f); rr(e.violet, 69f, 38f, 9f, 28f)
    val leaning = Path().apply { moveTo(82f, 66f); lineTo(88f, 30f); lineTo(98f, 32f); lineTo(92f, 66f); close() }
    drawPath(leaning, e.rose)
    // mittleres Fach: Spielschachteln und Pflanze
    rr(e.rose, 14f, 78f, 60f, 16f, 2f); rr(e.honey, 18f, 94f, 56f, 16f, 2f); rr(e.violet, 16f, 110f, 62f, 18f, 2f)
    drawCircle(e.onViolet, 4f, Offset(47f, 119f), style = Stroke(2f))
    rr(e.dusk, 82f, 110f, 14f, 18f, 3f)
    val plant = Path().apply {
        moveTo(89f, 110f); cubicTo(86f, 98f, 90f, 92f, 94f, 88f)
        moveTo(89f, 110f); cubicTo(92f, 100f, 86f, 94f, 84f, 90f)
    }
    drawPath(plant, e.sage, style = Stroke(3f, cap = StrokeCap.Round))
    // unteres Fach
    rr(e.sage, 14f, 150f, 10f, 40f); rr(e.violet, 25f, 144f, 12f, 46f); rr(e.honey, 38f, 152f, 9f, 38f)
    rr(e.rose, 48f, 146f, 12f, 44f); rr(e.dusk, 61f, 154f, 9f, 36f); rr(e.honey, 76f, 162f, 20f, 28f, 3f)
}

/** Sternschnuppe quer durch die rechte Fensterscheibe, einmalig an Meilenstein-Tagen. */
@Composable
private fun ShootingStar(s: Float, originX: Float, originY: Float, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1400))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        val alpha = if (t < 0.15f) t / 0.15f else (1f - t) / 0.85f
        withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) { withWindow {
            val from = Offset(246f, 158f)
            val to = Offset(196f, 204f)
            val head = Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)
            val tail = Offset(from.x + (to.x - from.x) * (t - 0.25f).coerceAtLeast(0f), from.y + (to.y - from.y) * (t - 0.25f).coerceAtLeast(0f))
            drawLine(Color(0xFFF5E6B8).copy(alpha = alpha * 0.9f), tail, head, 2f, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = alpha), 3f, head)
        } }
    }
}


/**
 * Bilderrahmen mit Aufhängung (Entwurf: Bilderrahmen 16:9 und 1:1). Das Foto wird mittig auf das Format des Rahmens zugeschnitten
 * (16:9 oder 1:1), nie gestaucht; ohne Foto steht eine kleine Zeichnung im Rahmen.
 */
private fun DrawScope.drawPhotoFrame(
    e: CouplesExtras, x: Float, y: Float, w: Float, h: Float, image: androidx.compose.ui.graphics.ImageBitmap?, wide: Boolean, style: FrameStyle = frameStyle("wood", e.isDark)
) {
    val wood = style.outer
    val woodDark = style.inner
    val mat = style.mat
    val shadow = Color.Black.copy(alpha = if (e.isDark) 0.35f else 0.18f)
    // Aufhängung: zwei Fäden zu einem Nagel
    val nailX = x + w / 2
    val nailY = y - if (wide) 11f else 8f
    val wireTop = if (wide) y + 0f else y + 0f
    // Der Polaroid klebt mit Tape an der Wand, ohne Faden
    if (!style.tape) {
        drawPath(Path().apply {
            moveTo(x + w * 0.28f, wireTop); lineTo(nailX, nailY); lineTo(x + w * 0.72f, wireTop)
        }, woodDark.copy(alpha = 0.8f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawCircle(woodDark, 1.8f, Offset(nailX, nailY))
    }
    drawRoundRect(shadow, Offset(x + 2f, y + 4f), Size(w, h), CornerRadius(3f))
    drawRoundRect(wood, Offset(x, y), Size(w, h), CornerRadius(3f))
    drawRoundRect(woodDark, Offset(x + 3f, y + 3f), Size(w - 6f, h - 6f), CornerRadius(1.5f))
    drawRoundRect(mat, Offset(x + 4f, y + 4f), Size(w - 8f, h - 8f), CornerRadius(1f))
    val ix = x + 6f; val iy = y + 6f; val iw = w - 12f; val ih = h - 12f
    if (image != null) {
        // mittig auf das Seitenverhältnis des Ausschnitts zuschneiden
        val target = iw / ih
        val srcRatio = image.width.toFloat() / image.height
        val (sw, sh) = if (srcRatio > target) (image.height * target).toInt() to image.height else image.width to (image.width / target).toInt()
        clipRect(ix, iy, ix + iw, iy + ih) {
            drawImage(
                image,
                srcOffset = androidx.compose.ui.unit.IntOffset((image.width - sw) / 2, (image.height - sh) / 2),
                srcSize = androidx.compose.ui.unit.IntSize(sw, sh),
                dstOffset = androidx.compose.ui.unit.IntOffset(ix.toInt(), iy.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(iw.toInt(), ih.toInt())
            )
        }
    } else clipRect(ix, iy, ix + iw, iy + ih) {
        if (wide) {
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFF6C177), Color(0xFFEB6F92)), startY = iy, endY = iy + ih), Offset(ix, iy), Size(iw, ih))
            drawCircle(Color(0xFFFFE9B0), 8f, Offset(ix + iw * 0.75f, iy + ih * 0.3f))
            drawPath(Path().apply {
                moveTo(ix, iy + ih); lineTo(ix, iy + ih * 0.37f); quadraticTo(ix + iw * 0.19f, iy + ih * 0.0f, ix + iw * 0.375f, iy + ih * 0.33f)
                quadraticTo(ix + iw * 0.55f, iy + ih * 0.37f, ix + iw * 0.7f, iy + ih * 0.35f); lineTo(ix + iw, iy + ih * 0.2f); lineTo(ix + iw, iy + ih); close()
            }, Color(0xFF31748F))
            drawPath(Path().apply {
                moveTo(ix, iy + ih); lineTo(ix, iy + ih * 0.8f); quadraticTo(ix + iw * 0.25f, iy + ih * 0.55f, ix + iw * 0.45f, iy + ih * 0.8f); lineTo(ix + iw, iy + ih * 0.7f); lineTo(ix + iw, iy + ih); close()
            }, Color(0xFF26233A).copy(alpha = 0.85f))
        } else {
            drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF9CCFD8), Color(0xFFC4A7E7)), start = Offset(ix, iy), end = Offset(ix + iw, iy + ih)), Offset(ix, iy), Size(iw, ih))
            drawCircle(Color(0xFFF2B75B), 7f, Offset(ix + iw * 0.33f, iy + ih * 0.39f))
            drawPath(Path().apply { moveTo(ix + iw * 0.17f, iy + ih); lineTo(ix + iw * 0.17f, iy + ih * 0.7f); quadraticTo(ix + iw * 0.17f, iy + ih * 0.54f, ix + iw * 0.33f, iy + ih * 0.54f); quadraticTo(ix + iw * 0.5f, iy + ih * 0.54f, ix + iw * 0.5f, iy + ih * 0.7f); lineTo(ix + iw * 0.5f, iy + ih); close() }, Color(0xFFB8325F))
            drawCircle(Color(0xFFF6C177), 6.5f, Offset(ix + iw * 0.69f, iy + ih * 0.44f))
            drawPath(Path().apply { moveTo(ix + iw * 0.54f, iy + ih); lineTo(ix + iw * 0.54f, iy + ih * 0.74f); quadraticTo(ix + iw * 0.54f, iy + ih * 0.58f, ix + iw * 0.69f, iy + ih * 0.58f); quadraticTo(ix + iw * 0.85f, iy + ih * 0.58f, ix + iw * 0.85f, iy + ih * 0.74f); lineTo(ix + iw * 0.85f, iy + ih); close() }, Color(0xFF4F8A66))
        }
    }
    // Glasreflex
    drawPath(Path().apply { moveTo(ix, iy); lineTo(ix + iw * 0.32f, iy); lineTo(ix + iw * 0.1f, iy + ih); lineTo(ix, iy + ih); close() }, Color.White.copy(alpha = 0.1f))
    if (style.tape) drawFrameTape(nailX, y + 1f)
}


internal fun Path.heart(cx: Float, cy: Float, k: Float) {
    moveTo(cx, cy + 5f * k)
    cubicTo(cx - 8f * k, cy - 1f * k, cx - 4f * k, cy - 7f * k, cx, cy - 3f * k)
    cubicTo(cx + 4f * k, cy - 7f * k, cx + 8f * k, cy - 1f * k, cx, cy + 5f * k)
    close()
}

private fun DrawScope.sparkle(x: Float, y: Float, r: Float, color: Color) {
    drawPath(Path().apply {
        moveTo(x, y - r); quadraticBezierTo(x, y, x + r, y); quadraticBezierTo(x, y, x, y + r)
        quadraticBezierTo(x, y, x - r, y); quadraticBezierTo(x, y, x, y - r); close()
    }, color)
}

/**
 * Zettel für die Frage des Tages (Entwurf „Notizzettel“, 96 x 104): honigfarbener Haftzettel mit Eselsohr und rosa Washi-Tape,
 * dahinter ein liniertes lila Blatt, das Fragezeichen trägt ein Herz als Punkt. Aufkleber oben rechts: Herz-Punkt = noch offen
 * (pulsiert mit [pulse] 0..1), grüner Haken = beantwortet.
 */
internal fun DrawScope.drawDailyNote(e: CouplesExtras, open: Boolean, pulse: Float, ring: Color? = null) {
    val dark = e.isDark
    val honeyTop = Color(0xFFFFD98A)
    val honeyBot = if (dark) Color(0xFFE39B3C) else Color(0xFFF0B04F)
    val foldA = if (dark) Color(0xFFFFE3A8) else Color(0xFFFFE8B8)
    val foldB = if (dark) Color(0xFFA8691C) else Color(0xFFC9852A)
    val ink = if (dark) Color(0xFF3A2410) else Color(0xFF7A4A10)
    val back = if (dark) Color(0xFF6B5BA8) else Color(0xFFCDBBF2)
    val backLine = if (dark) Color(0xFFB79CFF) else Color(0xFF8E6BE0)
    val tape = if (dark) Color(0xFFF28BA8) else Color(0xFFF29BB5)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFB8325F)
    val sage = if (dark) Color(0xFF8CC4A0) else Color(0xFF4F8A66)
    val wall = ring ?: if (dark) Color(0xFF2A2050) else Color(0xFFEADFF7)
    val spark = if (dark) Color(0xFFFFE9B0) else Color.White
    val shadow = Color.Black.copy(alpha = if (dark) 0.35f else 0.18f)

    // hinterer Zettel
    withTransform({ rotate(7f, Offset(52f, 56f)) }) {
        drawRoundRect(shadow.copy(alpha = shadow.alpha * 0.7f), Offset(19.5f, 16.5f), Size(62f, 70f), CornerRadius(4f))
        drawRoundRect(back, Offset(18f, 14f), Size(62f, 70f), CornerRadius(4f))
        for (ly in listOf(44f, 54f, 64f)) drawLine(backLine.copy(alpha = 0.7f), Offset(60f, ly), Offset(74f, ly), 1.6f, StrokeCap.Round)
    }
    // vorderer Zettel
    withTransform({ rotate(-5f, Offset(46f, 56f)) }) {
        fun body(dx: Float, dy: Float) = Path().apply {
            moveTo(10f + dx, 20f + dy); lineTo(76f + dx, 20f + dy); quadraticBezierTo(79f + dx, 20f + dy, 79f + dx, 23f + dy)
            lineTo(79f + dx, 75f + dy); lineTo(65f + dx, 89f + dy); lineTo(10f + dx, 89f + dy)
            quadraticBezierTo(7f + dx, 89f + dy, 7f + dx, 86f + dy); lineTo(7f + dx, 23f + dy)
            quadraticBezierTo(7f + dx, 20f + dy, 10f + dx, 20f + dy); close()
        }
        drawPath(body(2f, 3.5f), shadow)
        drawPath(body(0f, 0f), Brush.linearGradient(listOf(honeyTop, honeyBot), Offset(7f, 20f), Offset(30f, 89f)))
        drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(7f, 20f), Size(72f, 12f), CornerRadius(3f))
        // Eselsohr
        drawPath(Path().apply {
            moveTo(79f, 75f); lineTo(65f, 89f); lineTo(62f, 87.6f); lineTo(62f, 78f); quadraticBezierTo(62f, 75f, 65f, 75f); close()
        }, Brush.linearGradient(listOf(foldA, foldB), Offset(62f, 75f), Offset(79f, 89f)))
        // Fragezeichen mit Herz als Punkt
        drawPath(Path().apply {
            moveTo(32f, 50f); cubicTo(32f, 36f, 56f, 34f, 56f, 47f); cubicTo(56f, 56f, 44f, 57f, 44f, 66f)
        }, ink, style = Stroke(6.5f, cap = StrokeCap.Round))
        drawPath(Path().apply { heart(44f, 76f, 0.95f) }, rose)
        drawPath(Path().apply {
            moveTo(18f, 88f); quadraticBezierTo(23f, 85f, 28f, 88f); quadraticBezierTo(33f, 91f, 38f, 88f)
        }, ink.copy(alpha = 0.3f), style = Stroke(1.8f, cap = StrokeCap.Round))
        // Washi-Tape
        withTransform({ rotate(-3f, Offset(44f, 20f)) }) {
            drawRoundRect(tape.copy(alpha = 0.92f), Offset(22f, 12f), Size(44f, 14f), CornerRadius(1.5f))
            for (sx in listOf(28f, 38f, 48f, 58f)) drawLine(Color.White.copy(alpha = 0.4f), Offset(sx, 14f), Offset(sx + 6f, 24f), 2.4f)
            drawRect(Color.White.copy(alpha = 0.18f), Offset(22f, 12f), Size(44f, 5f))
        }
    }
    sparkle(14f, 36f, 5f, spark.copy(alpha = 0.95f))
    sparkle(8f, 50f, 2.8f, spark.copy(alpha = 0.8f))
    // Aufkleber
    if (open) {
        drawCircle(rose.copy(alpha = 0.22f * (1f - pulse)), 7.5f + 5.5f * pulse + 2f, Offset(82f, 26f))
        drawCircle(wall, 9.5f, Offset(82f, 26f))
        drawCircle(rose, 7.5f, Offset(82f, 26f))
        drawPath(Path().apply { heart(82f, 26f, 0.5f) }, Color.White)
    } else {
        drawCircle(wall, 10f, Offset(82f, 26f))
        drawCircle(sage, 8f, Offset(82f, 26f))
        drawPath(Path().apply { moveTo(78.3f, 26.2f); lineTo(81f, 28.8f); lineTo(86f, 23.4f) }, Color.White,
            style = Stroke(2.2f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** Nach 20 Sekunden Ruhe in der Szene fängt der Vogel an, auf dem Rahmen hin und her zu springen. */
private const val IDLE_BEFORE_PLAY_MS = 20_000L

/**
 * Der Vogel des Wochenrückblicks (Entwurf „Vogel auf dem Bilderrahmen“). Position, Drehung und Sprunghöhe kommen als Funktionen, damit
 * die Animation nur Layout und Zeichnen auslöst. Der Anker ist der Punkt zwischen den Füßen in Entwurfskoordinaten der Szene.
 */
@Composable
private fun BirdObject(
    anchorX: () -> Float, anchorY: () -> Float, rotation: () -> Float, airborne: () -> Boolean,
    facingRight: Boolean, awake: Boolean, hasLetter: Boolean, head: HeadDeco,
    s: Float, originX: Float, originY: Float, description: String, onClick: () -> Unit
) {
    val density = LocalDensity.current
    val extras = CouplesTheme.extras
    val pulse = if (hasLetter && !LocalCouplesUi.current.reduceMotion) {
        rememberInfiniteTransition(label = "birdSparkle").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "birdSparkle"
        ).value
    } else 0.5f
    Box(
        modifier = Modifier
            .offset { IntOffset((originX + (anchorX() - 30f) * s).roundToInt(), (originY + (anchorY() - 50f) * s).roundToInt()) }
            .size(with(density) { (60f * s).toDp() }, with(density) { (56f * s).toDp() })
            .semantics { contentDescription = description }
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, role = Role.Button, onClick = onClick)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            scale(s, s, pivot = Offset.Zero) { drawBird(extras, rotation(), facingRight, awake, hasLetter, airborne(), pulse, head) }
        }
    }
}

/** Singvogel, Füße bei (30, 47) im Entwurf; schaut nach links, [facingRight] spiegelt ihn. Mit Brief im Schnabel, wenn [hasLetter]. */
private fun DrawScope.drawBird(e: CouplesExtras, rotationDeg: Float, facingRight: Boolean, awake: Boolean, hasLetter: Boolean, airborne: Boolean, sparkle: Float, head: HeadDeco = HeadDeco.NONE) {
    val dark = e.isDark
    val bird = if (dark) Color(0xFFB79CFF) else Color(0xFF7A52D6)
    val birdDark = if (dark) Color(0xFF8F78E0) else Color(0xFF5E3DB0)
    val belly = Color(0xFFFFF1DC)
    val wing = if (dark) Color(0xFF7A5FD0) else Color(0xFF5436A8)
    val beak = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    val cheek = if (dark) Color(0xFFF28BA8) else Color(0xFFF29BB5)
    val eye = if (dark) Color(0xFF1A1230) else Color(0xFF251B3A)
    val leg = if (dark) Color(0xFFC98A2E) else Color(0xFFC9852A)
    val paper = if (dark) Color(0xFFF7F0E2) else Color(0xFFFFFBF2)
    val paperEdge = if (dark) Color(0xFFCDBA94) else Color(0xFFE4D3B3)
    val seal = if (dark) Color(0xFFF28BA8) else Color(0xFFB8325F)
    val spark = if (dark) Color(0xFFFFE9B0) else Color.White
    // Anker (Füße) in die Mitte der Zeichenfläche legen, drehen und ggf. spiegeln
    withTransform({
        translate(30f, 50f)
        rotate(rotationDeg, pivot = Offset.Zero)
        scale(0.9f * (if (facingRight) -1f else 1f), 0.9f, pivot = Offset.Zero)
        translate(-30f, -47f)
    }) {
        if (!airborne) drawOval(Color.Black.copy(alpha = if (dark) 0.25f else 0.12f), Offset(13f, 46f), Size(34f, 5f))
        val legStroke = Stroke(1.8f, cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(27f, 40f); lineTo(27f, 47f); moveTo(33f, 40f); lineTo(33f, 47f); moveTo(25f, 47f); lineTo(30f, 47f); moveTo(31f, 47f); lineTo(36f, 47f) }, leg, style = legStroke)
        drawPath(Path().apply { moveTo(44f, 30f); quadraticBezierTo(56f, 36f, 54f, 48f); quadraticBezierTo(47f, 44f, 40f, 38f); close() }, wing)
        drawPath(Path().apply {
            moveTo(18f, 28f); quadraticBezierTo(18f, 12f, 32f, 12f); quadraticBezierTo(46f, 12f, 46f, 28f); quadraticBezierTo(46f, 42f, 32f, 42f); quadraticBezierTo(18f, 42f, 18f, 28f); close()
        }, bird)
        drawPath(Path().apply { moveTo(20f, 31f); quadraticBezierTo(22f, 42f, 33f, 42f); quadraticBezierTo(42f, 41f, 44f, 32f); quadraticBezierTo(36f, 36f, 28f, 34f); quadraticBezierTo(22f, 33f, 20f, 31f); close() }, belly)
        drawPath(Path().apply { moveTo(33f, 24f); quadraticBezierTo(44f, 24f, 44f, 33f); quadraticBezierTo(44f, 40f, 36f, 40f); quadraticBezierTo(38f, 32f, 33f, 24f); close() }, wing)
        drawPath(Path().apply { moveTo(26f, 12f); quadraticBezierTo(27f, 6f, 31f, 8f); quadraticBezierTo(31f, 11f, 34f, 11f); close() }, birdDark)
        drawPath(Path().apply { moveTo(31f, 9f); quadraticBezierTo(32f, 4f, 36f, 6f) }, birdDark, style = Stroke(2f, cap = StrokeCap.Round))
        if (awake) {
            drawCircle(eye, 2.9f, Offset(24f, 22f)); drawCircle(Color.White, 1f, Offset(23.2f, 21.1f))
        } else {
            drawPath(Path().apply { moveTo(21.2f, 22f); quadraticBezierTo(24f, 25f, 26.8f, 22f) }, eye, style = Stroke(1.8f, cap = StrokeCap.Round))
        }
        drawOval(cheek.copy(alpha = 0.75f), Offset(18.8f, 24.9f), Size(6.4f, 4.2f))
        drawPath(Path().apply { moveTo(16f, 24f); lineTo(9f, 27f); lineTo(16f, 29.5f); close() }, beak)
        // Jahrestag: ein kleiner Partyhut auf dem Kopf (dreht und hüpft mit dem Vogel)
        when (head) {
            HeadDeco.PARTY_HAT -> drawPartyHat(31f, 13.5f, festiveColors(dark)[0], k = 0.69f, rot = 8f)
            HeadDeco.HEART_BAND -> drawHeartBand(31f, 13.5f, dark, k = 0.42f, rot = 8f)
            HeadDeco.NONE -> {}
        }
        if (hasLetter) {
            withTransform({ rotate(-14f, Offset(9f, 36f)) }) {
                drawRoundRect(paper, Offset(-5f, 29f), Size(22f, 15f), CornerRadius(2f))
                drawRoundRect(paperEdge, Offset(-5f, 29f), Size(22f, 15f), CornerRadius(2f), style = Stroke(1f))
                drawPath(Path().apply { moveTo(-5f, 30f); lineTo(6f, 38f); lineTo(17f, 30f) }, paperEdge, style = Stroke(1.2f, join = StrokeJoin.Round))
                drawPath(Path().apply { heart(6f, 38.4f, 0.5f) }, seal)
            }
            sparkle(52f, 10f, 4f + 2f * sparkle, spark.copy(alpha = 0.95f))
            sparkle(44f, 2f, 2.2f + 1.2f * (1f - sparkle), spark.copy(alpha = 0.8f))
        } else if (!awake) {
            drawIntoCanvas { c ->
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = spark.toArgb(); alpha = 230; textSize = 8f; typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                }
                c.nativeCanvas.drawText("z", 38f, 9f, paint)
            }
        }
    }
}

/** Plätze der Zettel im Ideenglas (Versatz von der Mitte, Höhe) und ihre Neigung, von unten nach oben. */
private val IDEA_SPOTS = listOf(-20f to 60f, 20f to 60f, -12f to 43f, 12f to 44f, 0f to 37f, -21f to 51f, 21f to 51f, -6f to 30f, 16f to 31f, -18f to 32f)
private val IDEA_ROTS = listOf(-14f, 8f, -6f, 18f, -12f, 10f, -20f, 6f, 14f, -8f)

/**
 * Ideenglas mit bunten Zetteln (Entwurf „Listen-Objekt“, Variante C, ca. 60 x 56). Lebendige Möbel: so viele Zettel wie offene Einträge in euren Listen
 * ([ideas], höchstens zehn), leer mit einem kleinen Herz, wenn alles erledigt ist; [drop] lässt den neuesten hineinfallen (0 = oben, 1 = liegt),
 * [wobble] ist ein Schlag im Leerlauf (der Deckel wackelt kurz).
 */
internal fun DrawScope.drawIdeaJar(e: CouplesExtras, font: android.graphics.Typeface?, label: String, ideas: Int = 5, drop: Float = 1f, wobble: Float = 0f) {
    val dark = e.isDark
    val glass = (if (dark) Color(0xFF6F8FB5) else Color(0xFFDDEFF5)).copy(alpha = 0.55f)
    val glassEdge = if (dark) Color(0xFF9DBBDD) else Color(0xFF9CC9D8)
    val lid = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    val lidDark = Color(0xFFC98A2E)
    val ink = if (dark) Color(0xFF5A3A10) else Color(0xFF7A4A10)
    val paper = if (dark) Color(0xFFF1E8D6) else Color(0xFFFFFBF1)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFB8325F)
    val notes = if (dark) listOf(Color(0xFFEBA3BA), Color(0xFFF2C979), Color(0xFF9FD1B5), Color(0xFFAEB9EE))
    else listOf(Color(0xFFF9B4C8), Color(0xFFFFD98A), Color(0xFFBFE3CF), Color(0xFFC9D2F5))
    drawOval(Color.Black.copy(alpha = if (dark) 0.38f else 0.20f), Offset(30f, 62.5f), Size(60f, 11f))
    val body = Path().apply {
        moveTo(34f, 22f); quadraticBezierTo(30f, 28f, 30f, 40f); lineTo(30f, 62f); quadraticBezierTo(30f, 68f, 38f, 68f)
        lineTo(82f, 68f); quadraticBezierTo(90f, 68f, 90f, 62f); lineTo(90f, 40f); quadraticBezierTo(90f, 28f, 86f, 22f); close()
    }
    drawPath(body, glass)
    // Zettel im Glas von unten nach oben, so viele wie offene Ideen (die ersten vier so, dass das Etikett sie nicht verdeckt)
    val n = ideas.coerceIn(0, IDEA_SPOTS.size)
    for (i in 0 until n) {
        val (dx, y0) = IDEA_SPOTS[i]
        val y = if (i == n - 1 && drop < 1f) 14f + (y0 - 14f) * (1f - (1f - drop) * (1f - drop)) else y0
        val rot = IDEA_ROTS[i] + if (i == n - 1 && drop < 1f) 50f * (1f - drop) else 0f
        withTransform({ translate(60f + dx, y); rotate(rot, Offset.Zero) }) {
            drawRoundRect(notes[i % 4], Offset(-8f, -6f), Size(16f, 12f), CornerRadius(1.5f))
            drawLine(ink.copy(alpha = 0.35f), Offset(-5f, -2f), Offset(5f, -2f), 1f, StrokeCap.Round)
            drawLine(ink.copy(alpha = 0.35f), Offset(-5f, 2f), Offset(2f, 2f), 1f, StrokeCap.Round)
        }
    }
    if (n == 0) drawPath(Path().apply { heart(60f, 40f, 1.5f) }, rose.copy(alpha = 0.55f))
    drawPath(body, glassEdge, style = Stroke(2f))
    drawPath(Path().apply { moveTo(36f, 30f); quadraticBezierTo(34f, 44f, 35f, 60f) }, Color.White.copy(alpha = 0.6f), style = Stroke(3f, cap = StrokeCap.Round))
    // Deckel: hebt sich, solange ein Zettel hineinfällt, und wackelt im Leerlauf kurz
    val lift = if (drop < 1f) (if (drop < 0.12f) drop / 0.12f else if (drop > 0.85f) (1f - drop) / 0.15f else 1f) else 0f
    withTransform({ translate(0f, -4f * lift); rotate(-14f * lift + 3f * damped(wobble, 2f), Offset(33f, 22f)) }) {
        drawRoundRect(lid, Offset(33f, 12f), Size(54f, 11f), CornerRadius(3.5f))
        drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(33f, 12f), Size(54f, 3.5f), CornerRadius(1.7f))
        drawRoundRect(lidDark.copy(alpha = 0.6f), Offset(33f, 19.5f), Size(54f, 3.5f), CornerRadius(1.7f))
    }
    // Etikett
    withTransform({ rotate(-3f, Offset(60f, 55f)) }) {
        drawRoundRect(paper, Offset(46f, 49f), Size(28f, 13f), CornerRadius(2f))
        drawIntoCanvas { c ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = ink.toArgb(); textSize = 11f; textAlign = android.graphics.Paint.Align.CENTER
                typeface = font ?: android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }
            c.nativeCanvas.drawText(label, 60f, 58.8f, paint)
        }
    }
}
