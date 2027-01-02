package de.nicgeon.couplesapp.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.LocalCouplesUi
import de.nicgeon.couplesapp.pet.PetFrame
import de.nicgeon.couplesapp.pet.PetGuest
import de.nicgeon.couplesapp.pet.PetHome
import de.nicgeon.couplesapp.pet.PetPhase
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.PetSpot
import de.nicgeon.couplesapp.pet.PetSpots
import de.nicgeon.couplesapp.pet.displayPose
import de.nicgeon.couplesapp.pet.drawPet
import de.nicgeon.couplesapp.pet.drawPlayBall
import de.nicgeon.couplesapp.pet.drawWalkingPet
import de.nicgeon.couplesapp.pet.petShape
import de.nicgeon.couplesapp.pet.poseLabel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

/** Ein Haustier in der Wohnung: was zum Zeichnen und für die Beschreibung nötig ist. [busy] = es frisst, spielt oder wird gerade gestreichelt. */
data class ScenePet(
    val id: String, val name: String, val species: String, val pose: PetPose, val phase: Int = PetPhase.ADULT, val coat: String = "honey", val outfit: String = "none",
    val busy: Boolean = false
) {
    val away: Boolean get() = pose == PetPose.AWAY

    /** Müde und gerade versorgte Tiere bleiben sitzen, alle anderen dürfen durch die Wohnung laufen. */
    fun guest() = PetGuest(id, cat = species != "dog", stays = busy || pose == PetPose.SLEEPY)

    companion object {
        /** [look] ist der Look des Paars: Beim ersten Tier gelten sein Fell und Outfit, weitere haben eigene. */
        fun of(pet: PetResponse, look: de.nicgeon.couplesapp.points.ShopLook): ScenePet {
            val own = look.forPet(pet.first, pet.coat, pet.outfit)
            val pose = displayPose(pet)
            val running = pet.activityEndsAt?.let { runCatching { java.time.Instant.parse(it).isAfter(java.time.Instant.now()) }.getOrDefault(false) } ?: false
            return ScenePet(pet.id, pet.name, pet.species, pose, PetPhase.of(pet.phase), own.coat, own.outfit, busy = running && pet.status != "AWAY")
        }
    }
}

/**
 * Wo gerade welches Tier ist; lebt im ViewModel, damit beim Wechsel des Raums und beim Zurückkommen niemand springt. [now] läuft nur, solange sich etwas bewegt.
 * [seed] bestimmt, wo sie beim Start der App sind (0 = die feste Verteilung des Prüfstands); er bleibt, damit schon das erste Bild stimmt.
 */
@Stable
class PetHomeHolder(home: PetHome = PetHome(), now: Long = 0, val seed: Int = 0) {
    var home by mutableStateOf(home)
    var now by mutableLongStateOf(now)
}

/** Die Tiere der Szene: alle aus dem Stand, oder das eine aus den alten Feldern (Render-Prüfstand). */
internal fun RoomState.scenePets(): List<ScenePet> = pets.ifEmpty {
    petSpecies?.let { listOf(ScenePet("", petName.orEmpty(), it, petPose, petPhase, look.coat, look.outfit)) } ?: emptyList()
}

private fun RoomState.blockedSpots(): Set<PetSpot> = if (gifts.isEmpty()) emptySet() else PetSpots.GIFT_BLOCKED

/** Ein Stand für einen Start der App: Die Tiere sind jedes Mal woanders. */
fun freshPetHome() = PetHomeHolder(seed = Random.nextInt(1, Int.MAX_VALUE))

/** Der wievielte Tag: Bei „Bewegung reduzieren“ wechseln sich überzählige Tiere damit täglich ab. */
private fun turnOfDay(): Int = java.time.LocalDate.now().toEpochDay().toInt()

/**
 * Lässt die Tiere durch die Wohnung laufen, solange die Startseite zu sehen ist (Regeln: [PetSpots]). Bei „Bewegung reduzieren“ sitzt jedes fest auf seinem Platz.
 */
@Composable
internal fun PetsAtHome(holder: PetHomeHolder, state: RoomState, room: Int) {
    val reduce = LocalCouplesUi.current.reduceMotion
    val pets = state.scenePets()
    val guests = pets.filter { !it.away }.map { it.guest() }
    // Nach jeder Rückkehr auf die Startseite kommen die Tiere erst einen Augenblick später aus dem Zwischenspeicher: So lange behält jedes seinen Platz
    val loaded = pets.isNotEmpty()
    val blocked = state.blockedSpots()
    val currentRoom by rememberUpdatedState(room)
    LaunchedEffect(holder, loaded, guests, blocked, reduce) {
        if (!loaded) return@LaunchedEffect
        if (reduce) {
            holder.home = PetSpots.settle(guests, blocked, turn = turnOfDay(), seed = holder.seed)
            return@LaunchedEffect
        }
        val rnd = Random(System.nanoTime())
        if (holder.home.at.isEmpty()) holder.home = PetSpots.settle(guests, blocked, System.currentTimeMillis(), rnd, turnOfDay(), holder.seed)
        while (true) {
            val now = System.currentTimeMillis()
            holder.home = PetSpots.step(holder.home, guests, blocked, now, rnd, currentRoom)
            holder.now = now
            if (holder.home.busy) withFrameMillis { } else delay((PetSpots.nextEvent(holder.home, now) - now).coerceIn(50, 2_000))
        }
    }
}

/** Vor dieser Linie steht ein Tier vor Tisch und Teppich, dahinter hinter ihnen. */
private const val FRONT_Y = 640f

/**
 * Die Tiere eines Raums, hinten oder vorn ([front]: vor dem Küchentisch, auf dem Teppich), nach Tiefe sortiert. Jedes ist antippbar (mindestens 48 dp) und sagt dem
 * Bildschirmleser, wer es ist, wie es ihm geht und wo es sitzt.
 */
@Composable
internal fun PetsLayer(room: Int, front: Boolean, state: RoomState, holder: PetHomeHolder, s: Float, originX: Float, originY: Float, onPet: (String) -> Unit) {
    val pets = state.scenePets()
    val guests = pets.filter { !it.away }.map { it.guest() }
    val blocked = state.blockedSpots()
    val chairDy = chairPetDy(state.look.chair)
    // Solange noch nichts läuft (erstes Bild, Prüfstand), gilt die feste Verteilung
    val settled = remember(guests, blocked, holder) { PetSpots.settle(guests, blocked, turn = turnOfDay(), seed = holder.seed) }
    val homeState = remember(settled, holder) { derivedStateOf { holder.home.takeIf { it.at.isNotEmpty() } ?: settled } }
    fun frameOf(id: String): PetFrame? {
        val h = homeState.value
        val at = h.of(id) ?: return null
        val play = h.play
        val f = if (play != null && h.inPlay(id)) {
            val l = h.of(play.left)?.spot ?: return null
            val r = h.of(play.right)?.spot ?: return null
            PetSpots.playFrame(play, id == play.left, l, r, holder.now)
        } else PetSpots.frame(at, holder.now)
        // Im Sitzsack sinkt es tiefer ein, im Schaukelstuhl liegt eine Decke
        return f.copy(y = f.y + chairDy * PetSpots.seated(at, holder.now))
    }
    val shown by remember(pets.map { it.id }, settled, room, front, chairDy) {
        derivedStateOf {
            pets.mapNotNull { p -> frameOf(p.id)?.let { p.id to it } }.filter { it.second.room == room && (it.second.y > FRONT_Y) == front }.sortedBy { it.second.y }.map { it.first }
        }
    }
    shown.forEach { id ->
        val pet = pets.firstOrNull { it.id == id } ?: return@forEach
        key(id) {
            RoomPet(pet, holder, homeState, { frameOf(id) }, state, s, originX, originY, pets) { onPet(id) }
        }
    }
    if (front) PlayBallLayer(room, holder, homeState, s, originX, originY)
}

@Composable
private fun RoomPet(
    pet: ScenePet, holder: PetHomeHolder, home: State<PetHome>, frame: () -> PetFrame?, state: RoomState, s: Float, originX: Float, originY: Float,
    pets: List<ScenePet>, onClick: () -> Unit
) {
    val context = LocalContext.current
    val dark = CouplesTheme.extras.isDark
    val reduce = LocalCouplesUi.current.reduceMotion
    val shape = remember(pet.species, pet.pose, pet.coat, dark, pet.phase, context) { petShape(context, pet.species, pet.pose, pet.coat, dark, pet.phase) }
    val idle = remember(pet.species, pet.coat, dark, pet.phase, context) { petShape(context, pet.species, PetPose.IDLE, pet.coat, dark, pet.phase) }
    val playing = remember(pet.species, pet.coat, dark, pet.phase, context) { petShape(context, pet.species, PetPose.PLAYING, pet.coat, dark, pet.phase) }
    val happy = remember(pet.species, pet.coat, dark, pet.phase, context) { petShape(context, pet.species, PetPose.HAPPY, pet.coat, dark, pet.phase) }
    val time = remember { mutableFloatStateOf(0f) }
    if (!reduce) LaunchedEffect(pet.pose) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
    }
    val hat = state.deco.stage >= 3

    // Eigene Ebene, damit sich beim Bewegen nur dieses Stück neu zeichnet und nicht das ganze Zimmer
    Spacer(Modifier.fillMaxSize().graphicsLayer { }.drawBehind {
        val f = frame() ?: return@drawBehind
        val t = if (reduce) null else time.floatValue
        withTransform({ translate(originX, originY); scale(s, s, Offset.Zero) }) {
            val draw: DrawScope.() -> Unit = {
                val k = f.size / 200f
                withTransform({
                    // Die Pfoten stehen in der Grafik bei (100, 186)
                    translate(f.x - 100f * k, f.y - 186f * k - f.lift)
                    scale(k, k, Offset.Zero)
                    if (f.left) scale(-1f, 1f, Offset(100f, 100f))
                }) {
                    val h = home.value
                    val play = h.play?.takeIf { h.inPlay(pet.id) }
                    when {
                        f.step != null -> drawWalkingPet(idle, pet.species, pet.phase, f.step, pet.outfit, dark, hat, shadow = f.jump != null || f.lift < 12f, jump = f.jump)
                        play != null -> {
                            val ms = holder.now - play.start
                            if (PetSpots.playPart(ms) == 0) {
                                // Die Pfote schlägt im Takt des Balls (Zyklus der Pose: 1,6 s, oben bei der Hälfte)
                                val beat = ms / 1000f / PetSpots.BALL_CYCLE * 1.6f + if (pet.id == play.left) 0.8f else 0f
                                drawPet(playing, pet.species, PetPose.PLAYING, pet.phase, beat, pet.outfit, dark, hat, hideBall = true)
                            } else drawPet(happy, pet.species, PetPose.HAPPY, pet.phase, t, pet.outfit, dark, hat)
                        }
                        else -> drawPet(shape, pet.species, pet.pose, pet.phase, t, pet.outfit, dark, hat)
                    }
                }
            }
            if (f.inDoor) clipRect(DOOR_X0, DOOR_Y0, DOOR_X0 + DOOR_W, DOOR_YB + 6f) { draw() } else draw()
        }
    })

    // Die Tippfläche folgt dem Tier und ist auch auf den kleinen Plätzen mindestens 48 dp groß
    val density = LocalDensity.current
    val at by remember(pet.id, home) { derivedStateOf { home.value.of(pet.id)?.let { it.to ?: it.spot } } }
    val spot = at ?: return
    val partner by remember(pet.id, home) { derivedStateOf { home.value.play?.let { p -> if (p.left == pet.id) p.right else if (p.right == pet.id) p.left else null } } }
    val size = with(density) { (spot.size * s * 0.8f).toDp() }.coerceAtLeast(48.dp)
    val half = with(density) { size.toPx() / 2f }
    val mood = partner?.let { id -> pets.firstOrNull { it.id == id } }?.let { t(R.string.pet_plays_with, it.name) } ?: poseLabel(pet.pose)
    val description = t(R.string.pet_scene_desc, pet.name, mood, t(spot.label))
    Box(
        Modifier
            .offset {
                val f = frame()
                if (f == null) IntOffset.Zero
                else IntOffset((originX + f.x * s - half).roundToInt(), (originY + (f.y - f.lift - f.size * 0.42f) * s - half).roundToInt())
            }
            .size(size)
            .semantics { contentDescription = description }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
    )
}

/** Der Ball, den sich zwei zuwerfen: über beiden Tieren. */
@Composable
private fun PlayBallLayer(room: Int, holder: PetHomeHolder, home: State<PetHome>, s: Float, originX: Float, originY: Float) {
    val dark = CouplesTheme.extras.isDark
    val on by remember(room, home) { derivedStateOf { home.value.let { h -> h.play != null && h.of(h.play.left)?.spot?.room == room } } }
    if (!on) return
    // Eigene Ebene, damit sich beim Bewegen nur dieses Stück neu zeichnet und nicht das ganze Zimmer
    Spacer(Modifier.fillMaxSize().graphicsLayer { }.drawBehind {
        val h = home.value
        val play = h.play ?: return@drawBehind
        val l = h.of(play.left)?.spot ?: return@drawBehind
        val r = h.of(play.right)?.spot ?: return@drawBehind
        val b = PetSpots.ball(play, l, r, holder.now) ?: return@drawBehind
        withTransform({ translate(originX, originY); scale(s, s, Offset.Zero); translate(b.x, b.y) }) { drawPlayBall(dark, b.rot) }
    })
}
