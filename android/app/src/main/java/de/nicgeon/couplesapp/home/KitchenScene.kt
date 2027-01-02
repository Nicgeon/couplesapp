package de.nicgeon.couplesapp.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.core.theme.CouplesExtras
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.thanks.drawThanksJar
import kotlin.math.min

/**
 * Die Küche (Entwurf „Wohnzimmer und Küche“): Kühlschrank mit dem Zettel der Frage des Tages, Pinnwand, Dankbarkeitsglas und Ideenglas (Listen) auf der
 * Arbeitsplatte, Küchentisch mit den Päckchen (Gutscheine) und dem Spielbrett, die Tür zurück ins Wohnzimmer. Gleiche Entwurfsmaße wie das Wohnzimmer.
 */
@Composable
fun KitchenScene(
    state: RoomState,
    onFridge: () -> Unit,
    onJar: () -> Unit,
    onTable: () -> Unit,
    onGames: () -> Unit = {},
    /** Pinnwand zwischen Fenster und Theke: Träume und Ziele */
    onBoard: () -> Unit = {},
    /** Das Dankbarkeitsglas auf der Arbeitsplatte */
    onThanks: () -> Unit = {},
    onDoor: () -> Unit,
    /** Platz oben für Karte und Raumwechsler: die Szene schrumpft nur, soweit er nicht ohnehin frei ist */
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** Ein Möbel wurde benutzt: sein Namensschild muss nicht mehr stehen */
    onTagUsed: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    /** Wo die Haustiere gerade sind (gemeinsam mit dem Wohnzimmer) */
    petHome: PetHomeHolder = remember { PetHomeHolder() },
    /** Ein Tier wurde angetippt (seine Kennung) */
    onPet: (String) -> Unit = {}
) {
    val themeExtras = CouplesTheme.extras
    // Wand und Boden der Küche folgen dem Look aus dem Shop wie das Wohnzimmer
    val extras = remember(themeExtras, state.look) { themeExtras.withLook(state.look) }
    val context = LocalContext.current
    val signFont = remember(context) { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.figtree) }
    val caveat = remember(context) { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.caveat_bold) }
    val livingLabel = t(R.string.room_living)
    val jarLabel = t(R.string.lists_jar_label)
    val reduce = LocalCouplesUi.current.reduceMotion
    val calendarKit = rememberCalendarKit()
    // Zuschneiden: Wand, Kacheln und Dielen sind größer als der Bildschirm gezeichnet und würden sonst beim Wischen ins Wohnzimmer ragen
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val s = min(widthPx / DESIGN_W, (heightPx - with(density) { topInset.toPx() }) / DESIGN_H)
        val originX = (widthPx - DESIGN_W * s) / 2f
        val originY = heightPx - DESIGN_H * s
        val use: (String, () -> Unit) -> (() -> Unit) = { id, action -> { onTagUsed(id); action() } }

        Box(
            Modifier.fillMaxSize().drawBehind { drawKitchen(extras, s, originX, originY, state.timeOfDay, livingLabel, signFont, state.deco, state.season, state.look, -originY / s) }
        )

        // Tür in der Mitte der Rückwand: zurück ins Wohnzimmer
        RoomObject(
            DOOR_X0 - 24f, DOOR_Y0 - 44f, DOOR_W + 40f, DOOR_YB - DOOR_Y0 + 62f, s, originX, originY,
            description = t(R.string.room_door_to, livingLabel), onClick = onDoor, lift = false
        ) { }

        // Kühlschrank mit Zettel: Frage des Tages (der Punkt auf dem Zettel pulsiert, solange die Frage offen ist)
        val notePulse = if (state.dailyOpen && !reduce) {
            rememberInfiniteTransition(label = "fridgeNotePulse").animateFloat(
                0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "fridgeNotePulse"
            ).value
        } else 0f
        RoomObject(
            12f, 268f, 108f, 312f, s, originX, originY,
            description = if (state.dailyOpen) t(R.string.daily_note_open) else t(R.string.kitchen_fridge_desc), onClick = use("fridge", onFridge)
        ) { withTransform({ translate(-12f, -268f) }) {
            drawFridge(extras, state.dailyOpen, notePulse)
            if (state.season.has(Season.VALENTINE)) drawFridgeHearts(extras.isDark)
        } }

        // Lebendige Möbel: was sich seit dem letzten Stand verändert hat, bewegt sich einmal (neuer Zettel, Stern, neue Idee); dazu ab und zu eine kleine
        // Bewegung im Leerlauf. Die Werte werden nur beim Zeichnen gelesen, dann zeichnet sich nur das eine Möbel neu.
        val scene = state.scene
        val motion = rememberLivelyMotion(scene)
        val ch = motion.changes

        // Pinnwand zwischen Fenster und Arbeitsplatte: Träume und Ziele (ein neuer Traum pendelt am Pin aus, ein angefeuertes Ziel bekommt einen Stern)
        val boardBeat = rememberIdleBeat(scene != null, 7_000, 13_000, 1_400)
        RoomObject(
            BOARD_X - 6f, BOARD_Y - 4f, BOARD_W + 12f, BOARD_H + 8f, s, originX, originY,
            description = LivelyTexts.describe(t(R.string.dreams_board_desc), LivelyTexts.board(scene?.board)), onClick = use("board", onBoard)
        ) {
            translate(6f, 4f) {
                drawLivelyBoard(
                    extras.isDark,
                    BoardLook(
                        scene?.board ?: SceneBoard(), arrive = motion.dream.progress(ch.newDream, scene), cheer = motion.cheer.progress(ch.cheer, scene),
                        idle = boardBeat.value, idleNote = boardBeat.count, loaded = scene != null
                    )
                )
            }
        }

        // Ideenglas auf der Arbeitsplatte: gemeinsame Listen (so viele Zettel wie offene Ideen, eine neue fällt hinein)
        val ideaBeat = rememberIdleBeat((scene?.ideas ?: 0) > 0, 10_000, 18_000, 1_100)
        RoomObject(
            328f, 408f, 62f, 64f, s, originX, originY,
            description = LivelyTexts.describe(t(R.string.lists_home_desc), LivelyTexts.ideas(scene?.ideas)), onClick = use("jar", onJar)
        ) {
            withTransform({ translate(-328f, -408f) }) {
                withTransform({ translate(306f, 404f); scale(0.86f, 0.86f, pivot = Offset.Zero) }) {
                    drawIdeaJar(extras, caveat, jarLabel, ideas = scene?.ideas ?: 0, drop = motion.idea.progress(ch.newIdea, scene), wobble = ideaBeat.value)
                }
            }
        }

        // Dankbarkeitsglas auf der Arbeitsplatte, links vor dem Ideenglas (kommt nach der Pinnwand, deren unteren Rand der Korken überdeckt);
        // es füllt sich mit den Zetteln, ein neuer fällt hinein, und solange einer an mich gefaltet ist, wackelt der Korken öfter
        val unread = state.thanksUnread > 0 || (scene?.thanks?.unread ?: 0) > 0
        val jarBeat = rememberIdleBeat(true, if (unread) 4_000 else 9_000, if (unread) 6_500 else 16_000, 1_200)
        RoomObject(
            THANKS_JAR_X, THANKS_JAR_Y, de.nicgeon.couplesapp.thanks.JAR_W, de.nicgeon.couplesapp.thanks.JAR_H, s, originX, originY,
            description = LivelyTexts.describe(
                if (unread) t(R.string.thanks_jar_scene_new, state.partnerName) else t(R.string.thanks_jar_scene),
                scene?.thanks?.let { t(SceneLogic.jarFill(it.notes).text) }
            ),
            onClick = use("thanks", onThanks), pulseKey = state.thanksUnread
        ) {
            drawThanksJar(
                extras.isDark, unread, papers = SceneLogic.jarPapers(scene?.thanks?.notes ?: 0), drop = motion.note.progress(ch.newNote, scene), wobble = jarBeat.value
            )
        }

        // Tiere auf Kühlschrank und Theke und an der Rückwand (hinter dem Tisch)
        PetsLayer(1, front = false, state, petHome, s, originX, originY, onPet)

        // Küchentisch mit zwei Stühlen und den Päckchen: Gutscheine (je offenem Gutschein an mich ein Päckchen, wartet einer auf mich, steht der Deckel offen)
        val giftBeat = rememberIdleBeat(state.giftsOpen > 0, if (state.giftConfirm) 4_000 else 8_000, if (state.giftConfirm) 6_000 else 14_000, 900)
        val cake = state.deco.stage >= 3
        RoomObject(
            40f, 576f, 310f, 172f, s, originX, originY,
            description = LivelyTexts.describe(t(R.string.kitchen_table_desc), LivelyTexts.gifts(state.giftsOpen, state.giftConfirm)), onClick = use("table", onTable)
        ) {
            withTransform({ translate(-40f, -576f) }) {
                drawKitchenTable(extras.isDark, cake = cake)
                // Am Valentinstag steht rechts auf dem Tisch eine Vase mit Rosen
                if (state.season.isDay(Season.VALENTINE)) withTransform({ translate(276f, 636f); scale(0.9f, 0.9f, Offset.Zero) }) { drawRoses(extras.isDark) }
                // Am Jahrestag rücken die Päckchen nach links, damit der Kuchen daneben Platz hat
                translate(95f + (if (cake) 76f else 100f), 622f + 22f) { drawLivelyGifts(extras.isDark, state.giftsOpen, state.giftConfirm, giftBeat.value) }
            }
        }

        // Spielbrett auf dem Küchentisch, links neben den Päckchen: Minispiele (kommt nach dem Tisch, damit ein Tippen hier das Brett trifft).
        // Eine Einladung liegt als Umschlag darauf, bin ich dran, schwebt mein Stein, ist die andere Person dran, steht eine Sanduhr daneben.
        val board = state.gameBoard
        val hover = rememberLoop(board == BoardGame.MY_TURN, 2_400)
        val turnBeat = rememberIdleBeat(board == BoardGame.THEIR_TURN, 6_000, 10_000, 1_200)
        val gameBeat = rememberIdleBeat(board == BoardGame.IDLE || board == BoardGame.INVITE, if (board == BoardGame.INVITE) 4_000 else 10_000, if (board == BoardGame.INVITE) 6_000 else 18_000, 900)
        RoomObject(
            98f, 596f, 66f, 62f, s, originX, originY,
            description = LivelyTexts.describe(t(R.string.games_board_desc), LivelyTexts.games(board, state.partnerName)), onClick = use("games", onGames)
        ) { withTransform({ translate(-98f, -596f) }) { translate(95f, 622f) { drawLivelyGameBoard(extras.isDark, board, hover.value, turnBeat.value, gameBeat.value) } } }

        // Tiere vor dem Tisch
        PetsLayer(1, front = true, state, petHome, s, originX, originY, onPet)

        // Am Jahrestag selbst: Schild „n Jahre“ über der Tür und Konfetti mit Herzen (feststehend); der Kuchen steht auf dem Tisch
        val plaqueText = remember(state.deco.years) { if (state.deco.years >= 1) tPlural(R.plurals.countdown_deco_years, state.deco.years) else "" }
        if (state.deco.stage >= 3) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                withTransform({ translate(originX, originY); scale(s, s, pivot = Offset.Zero) }) {
                    if (plaqueText.isNotEmpty()) drawPlaque(extras.isDark, plaqueText, calendarKit)
                    drawFestiveConfetti(extras.isDark, CONFETTI_KITCHEN)
                }
            }
        }

        // Namensschilder (roher Text) über den Möbeln
        RoomTags(
            room = 1, visible = state.tags, partnerName = state.partnerName, s = s, originX = originX, originY = originY,
            actions = mapOf(
                "fridge" to use("fridge", onFridge), "jar" to use("jar", onJar), "games" to use("games", onGames), "table" to use("table", onTable),
                "board" to use("board", onBoard), "thanks" to use("thanks", onThanks)
            )
        )
    }
}

private const val KITCHEN_FLOOR_Y = 570f

/** Das Dankbarkeitsglas (Ursprung in Entwurfskoordinaten): auf der Arbeitsplatte links, der Körper bei x 260 bis 298, unten auf der Platte (y 456). */
internal const val THANKS_JAR_X = 256f
internal const val THANKS_JAR_Y = 396f

private class KitchenColors(dark: Boolean) {
    val tile1 = if (dark) Color(0xFF33285E) else Color(0xFFF3E6F7)
    val tile2 = if (dark) Color(0xFF2A2050) else Color(0xFFE1D0EE)
    val cab = if (dark) Color(0xFFC98A2E) else Color(0xFFE9A23B)
    val cabDark = if (dark) Color(0xFF9F6B1E) else Color(0xFFC98A2E)
    val top = if (dark) Color(0xFFEFE6D3) else Color(0xFFFFFBF1)
    val frame = if (dark) Color(0xFFEDE8FA) else Color.White
    val floorB = if (dark) Color(0xFF33243D) else Color(0xFFD6B592)
    val wood = if (dark) Color(0xFF8A5C3C) else Color(0xFFB8895A)
    val woodDark = if (dark) Color(0xFF4A2F22) else Color(0xFF8C6238)
    val woodLight = if (dark) Color(0xFFA97B4C) else Color(0xFFD3A878)
    val primary = if (dark) Color(0xFFB79CFF) else Color(0xFF7A52D6)
    val rose = if (dark) Color(0xFFF28BA8) else Color(0xFFD9547E)
    val honey = if (dark) Color(0xFFF2B75B) else Color(0xFFE9A23B)
    val sage = if (dark) Color(0xFF8CC4A0) else Color(0xFF4F8A66)
    val dusk = if (dark) Color(0xFF9DAEEA) else Color(0xFF5B6FB5)
    val sub = if (dark) Color(0xFFB9AEDB) else Color(0xFF62577D)
    val text = if (dark) Color(0xFFF1ECFF) else Color(0xFF251B3A)
    val face = if (dark) Color(0xFFEDE8FA) else Color(0xFFFFFBF1)
    val fridge = if (dark) Color(0xFFA9C4D6) else Color(0xFFE6F0F3)
    val fridgeEdge = if (dark) Color(0xFF7F9DB4) else Color(0xFFB9CDD5)
    val fridgeHandle = if (dark) Color(0xFF6F8CA3) else Color(0xFF9AAEB8)
}

private fun DrawScope.drawKitchen(
    e: CouplesExtras, s: Float, ox: Float, oy: Float, tod: TimeOfDay, livingLabel: String, signFont: android.graphics.Typeface?, deco: AnniversaryDeco, season: SeasonDeco,
    look: ShopLook = ShopLook.Default, topY: Float = 0f
) {
    val dark = e.isDark
    val k = KitchenColors(dark)
    // Wand und Boden reichen bis an die Ränder
    val floorTop = oy + KITCHEN_FLOOR_Y * s
    drawRect(e.wall, Offset.Zero, Size(size.width, floorTop))
    drawRect(e.floor, Offset(0f, floorTop), Size(size.width, size.height - floorTop))
    withTransform({ translate(ox, oy); scale(s, s, pivot = Offset.Zero) }) {
        // Tapete über dem Fliesenspiegel
        drawWallPattern(look.wall, wallPalette(look.wall, dark), topY, bottomY = 330f)
        // Fliesenspiegel
        for (i in -8..21) for (j in 0 until 5) {
            rr(if (Math.floorMod(i + 11 + j, 2) == 0) k.tile1 else k.tile2, i * 30f, 330f + j * 30f, 30f, 30f, alpha = 0.7f)
        }
        rr(k.woodDark, -250f, 560f, 890f, 10f, alpha = 0.25f)
        // Boden: Fischgrät und Schachbrett wie im Wohnzimmer, sonst wechselnde Dielen (in der Standardfarbe wie immer)
        if (look.floor == "herring" || look.floor == "checker") drawFloorPattern(look.floor, floorPalette(look.floor, dark))
        else {
            val plank = if (look.floor == "planks") k.floorB else e.floorLine.copy(alpha = 0.5f)
            var x = -288f
            while (x < 640f) { rr(plank, x, KITCHEN_FLOOR_Y, 48f, 300f); x += 96f }
        }

        drawKitchenWindow(k, tod, dark)
        drawKitchenShelfAndClock(k)
        drawKitchenCounter(k)
        drawDoorway(dark, DoorHint.LIVING)
        drawDoorSign(dark, livingLabel, signFont)
        // Dekoration zum Jahrestag wie im Wohnzimmer: Wimpelkette und Ballons an der Wand (am Tag selbst mit freier Mitte für das Schild)
        if (deco.stage >= 1) drawBunting(dark, skipCenter = deco.stage >= 3 && deco.years >= 1)
        if (deco.stage >= 2) drawBalloons(dark)
        // Valentinstag: Girlande bis vor das Wandregal, Papierherzen am Fenster, am Tag selbst Rosenblätter
        if (season.has(Season.VALENTINE)) { drawHeartGarland(dark, kitchen = true); drawWindowHearts(dark, WINDOW_HEARTS_KITCHEN) }
        if (season.isDay(Season.VALENTINE)) drawPetals(dark, kitchen = true)
    }
}

private fun DrawScope.drawKitchenWindow(k: KitchenColors, tod: TimeOfDay, dark: Boolean) {
    val wx = 254f; val wy = 196f; val ww = 130f; val wh = 136f
    val (top, bottom) = when (tod) {
        TimeOfDay.DAY -> Color(0xFFBBD6F4) to Color(0xFFF8E6CC)
        TimeOfDay.EVENING -> Color(0xFF6C5CA8) to Color(0xFFF2A98A)
        TimeOfDay.NIGHT -> Color(0xFF0F0B2A) to Color(0xFF2A2060)
    }
    rr(k.frame, wx, wy, ww, wh, 12f)
    val pw = (ww - 16f) / 2f - 4f
    for (i in 0 until 2) {
        val px = wx + 8f + i * (ww - 16f) / 2f
        drawRoundRect(
            Brush.verticalGradient(listOf(top, bottom), startY = wy + 8f, endY = wy + wh - 8f),
            Offset(px, wy + 8f), Size(pw, wh - 16f), CornerRadius(5f)
        )
    }
    when (tod) {
        TimeOfDay.NIGHT -> {
            val star = Color(0xFFF1ECFF)
            for ((sx, sy, r) in listOf(Triple(276f, 224f, 1.5f), Triple(330f, 244f, 1.3f), Triple(364f, 222f, 1.5f), Triple(284f, 292f, 1.2f), Triple(366f, 292f, 1.2f)))
                drawCircle(star, r, Offset(sx, sy))
            drawCircle(Color(0xFFF5E6B8), 13f, Offset(346f, 224f))
            drawCircle(Color(0xFF16103A), 11f, Offset(351f, 221f))
        }
        TimeOfDay.EVENING -> {
            drawCircle(Color(0xFFFFD9A0), 19f, Offset(350f, 286f))
            drawOval(Color.White.copy(alpha = 0.35f), Offset(266f, 244f), Size(44f, 16f))
        }
        TimeOfDay.DAY -> {
            drawCircle(Color(0xFFFFE9B0), 19f, Offset(350f, 240f))
            drawOval(Color.White, Offset(266f, 286f), Size(44f, 16f))
            drawOval(Color.White, Offset(288f, 280f), Size(28f, 16f))
        }
    }
    rr(k.frame, wx - 8f, wy + wh - 4f, ww + 16f, 9f, 3f)
}

private fun DrawScope.drawKitchenShelfAndClock(k: KitchenColors) {
    // Regalbrett mit drei Kräutertöpfen über dem Fenster
    rr(k.woodDark, 258f, 170f, 124f, 6f, 3f)
    val leaf = Stroke(2.4f, cap = StrokeCap.Round)
    for ((px, col) in listOf(268f to k.rose, 306f to k.honey, 352f to k.primary)) {
        withTransform({ translate(px, 170f) }) {
            drawPath(Path().apply { moveTo(0f, -2f); lineTo(18f, -2f); lineTo(15f, -16f); lineTo(3f, -16f); close() }, col)
            drawPath(Path().apply {
                moveTo(9f, -16f); cubicTo(7f, -22f, 4f, -23f, 1f, -27f)
                moveTo(9f, -16f); cubicTo(10f, -24f, 12f, -25f, 14f, -29f)
                moveTo(9f, -16f); cubicTo(14f, -20f, 19f, -21f, 23f, -24f)
            }, k.sage, style = leaf)
        }
    }
    // Wanduhr über dem Kühlschrank
    withTransform({ translate(66f, 224f) }) {
        drawCircle(Color.Black.copy(alpha = 0.12f), 27f, Offset(0f, 2f))
        drawCircle(k.woodDark, 26f, Offset.Zero)
        drawCircle(k.face, 22.5f, Offset.Zero)
        for (i in 0 until 12) {
            withTransform({ rotate(i * 30f, Offset.Zero) }) {
                drawLine(k.sub, Offset(0f, -19f), Offset(0f, if (i % 3 == 0) -13f else -15f), if (i % 3 == 0) 2.4f else 1.6f, StrokeCap.Round)
            }
        }
        withTransform({ rotate(-30f, Offset.Zero) }) { drawLine(k.text, Offset.Zero, Offset(0f, -12f), 2.6f, StrokeCap.Round) }
        withTransform({ rotate(100f, Offset.Zero) }) { drawLine(k.text, Offset.Zero, Offset(0f, -17f), 1.8f, StrokeCap.Round) }
        drawCircle(k.rose, 2f, Offset.Zero)
    }
}

private fun DrawScope.drawKitchenCounter(k: KitchenColors) {
    val cx0 = 248f; val cw = 142f
    rr(k.cab, cx0, 468f, cw, 102f, 6f)
    for (i in 0 until 2) {
        rr(k.cabDark, cx0 + 8f + i * 68f, 480f, 62f, 84f, 4f, alpha = 0.55f)
        drawCircle(k.top, 3.5f, Offset(cx0 + 8f + i * 68f + (if (i % 2 == 0) 50f else 12f), 520f))
    }
    rr(k.top, cx0 - 6f, 456f, cw + 6f, 14f, 5f)
    // Links auf der Platte steht das Dankbarkeitsglas (eigenes Möbel, siehe THANKS_JAR_X), rechts das Ideenglas
}

/** Lage der Pinnwand (Entwurf): unter der Fensterbank, über Dankbarkeitsglas und Ideenglas. */
internal const val BOARD_X = 262f
internal const val BOARD_Y = 340f
internal const val BOARD_W = 120f
internal const val BOARD_H = 62f

/** Kühlschrank (Entwurf, 92 x 290) mit Magneten und dem Zettel der Frage des Tages. */
private fun DrawScope.drawFridge(e: CouplesExtras, dailyOpen: Boolean, pulse: Float) {
    val k = KitchenColors(e.isDark)
    withTransform({ translate(20f, 276f) }) {
        ellipse(Color.Black, 46f, 294f, 54f, 7f, alpha = if (e.isDark) 0.35f else 0.18f)
        rr(k.fridge, 0f, 0f, 92f, 290f, 12f)
        drawRoundRect(k.fridgeEdge, Offset.Zero, Size(92f, 290f), CornerRadius(12f), style = Stroke(3f))
        rr(k.fridgeEdge, 0f, 92f, 92f, 5f)
        rr(k.fridgeHandle, 74f, 34f, 6f, 40f, 3f)
        rr(k.fridgeHandle, 74f, 122f, 6f, 70f, 3f)
        // Magnete und ein kleiner Merkzettel
        drawCircle(k.rose, 6f, Offset(14f, 36f))
        drawCircle(k.primary, 6f, Offset(46f, 204f))
        withTransform({ rotate(5f, Offset(69f, 41f)) }) {
            rr(Color.White, 56f, 30f, 26f, 22f, 2f)
            drawLine(if (e.isDark) Color(0xFF3F3270) else Color(0xFFDDD2EE), Offset(60f, 38f), Offset(78f, 38f), 2f, StrokeCap.Round)
            drawLine(if (e.isDark) Color(0xFF3F3270) else Color(0xFFDDD2EE), Offset(60f, 44f), Offset(72f, 44f), 2f, StrokeCap.Round)
        }
        // Zettel der Frage des Tages
        withTransform({ translate(8f, 102f); scale(0.74f, 0.74f, pivot = Offset.Zero) }) { drawDailyNote(e, dailyOpen, pulse, ring = k.fridge) }
    }
}

/** Küchentisch (Entwurf): Holzplatte mit Beinen und Querstreben, zwei Stühle in Seitenansicht, der Läufer (und am Jahrestag der Kuchen); die Päckchen zeichnet [drawLivelyGifts]. */
private fun DrawScope.drawKitchenTable(dark: Boolean, cake: Boolean = false) {
    val k = KitchenColors(dark)
    withTransform({ translate(95f, 622f) }) {
        ellipse(Color.Black, 100f, 112f, 124f, 9f, alpha = if (dark) 0.35f else 0.16f)
        // Stühle: links nach rechts blickend, rechts gespiegelt
        fun chair(sgn: Float, x: Float) = withTransform({ translate(x, 0f); scale(sgn, 1f, pivot = Offset.Zero) }) {
            rr(k.dusk, 0f, 4f, 9f, 66f, 4f)
            rr(Color.White, 0f, 4f, 9f, 12f, 4f, alpha = 0.2f)
            rr(k.dusk, 0f, 56f, 42f, 9f, 4f)
            rr(k.woodDark, 2f, 65f, 6f, 42f, 2f)
            rr(k.woodDark, 34f, 65f, 6f, 42f, 2f)
        }
        chair(1f, -50f); chair(-1f, 250f)
        // hintere Beine, Platte, Zarge, vordere Beine, Querstrebe
        rr(k.woodDark, 22f, 30f, 8f, 74f, 2f, alpha = 0.6f); rr(k.woodDark, 170f, 30f, 8f, 74f, 2f, alpha = 0.6f)
        rr(k.woodDark, 26f, 80f, 148f, 4f, alpha = 0.45f)
        drawPath(Path().apply { moveTo(14f, 12f); lineTo(186f, 12f); lineTo(200f, 32f); lineTo(0f, 32f); close() }, k.woodLight)
        rr(k.wood, 0f, 32f, 200f, 14f)
        rr(Color.White, 0f, 32f, 200f, 4f, alpha = 0.22f)
        rr(k.woodDark, 14f, 46f, 172f, 8f, 2f, alpha = 0.55f)
        rr(k.woodDark, 6f, 46f, 12f, 66f, 3f); rr(k.woodDark, 182f, 46f, 12f, 66f, 3f)
        rr(Color.White, 6f, 46f, 3f, 66f, 1.5f, alpha = 0.14f); rr(Color.White, 182f, 46f, 3f, 66f, 1.5f, alpha = 0.14f)
        rr(k.wood, 18f, 86f, 164f, 5f, 2f)
        // Läufer
        drawPath(Path().apply { moveTo(70f, 12f); lineTo(130f, 12f); lineTo(134f, 32f); lineTo(66f, 32f); close() }, k.rose, alpha = 0.35f)
        // Am Jahrestag selbst: der Kuchen rechts neben den Päckchen
        if (cake) withTransform({ translate(140f - 22f, 24f - 40f); scale(1.2f, 1.2f, pivot = Offset(22f, 40f)) }) { drawCake(dark) }
    }
}
