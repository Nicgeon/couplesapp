package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.core.network.PetHistoryItem
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.PetHomeHolder
import de.nicgeon.couplesapp.home.RoomList
import de.nicgeon.couplesapp.home.ScenePet
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.pet.PetAt
import de.nicgeon.couplesapp.pet.PetDetailContent
import de.nicgeon.couplesapp.pet.PetHome
import de.nicgeon.couplesapp.pet.PetPhase
import de.nicgeon.couplesapp.pet.PetPlay
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.PetSpot
import de.nicgeon.couplesapp.pet.PetSpots
import de.nicgeon.couplesapp.points.CAT_PETS
import de.nicgeon.couplesapp.points.PointRules
import de.nicgeon.couplesapp.points.ShopActions
import de.nicgeon.couplesapp.points.ShopItem
import de.nicgeon.couplesapp.points.ShopOverview
import de.nicgeon.couplesapp.points.ShopPage
import de.nicgeon.couplesapp.points.ShopPets
import de.nicgeon.couplesapp.points.ShopSlots
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

private val mimi = ScenePet("m", "Mimi", "cat", PetPose.IDLE)
private val bello = ScenePet("b", "Bello", "dog", PetPose.HAPPY, coat = "cinnamon", outfit = "scarf")
private val luna = ScenePet("l", "Luna", "cat", PetPose.IDLE, phase = PetPhase.BABY, coat = "night")
private val oskar = ScenePet("o", "Oskar", "dog", PetPose.SLEEPY, phase = PetPhase.OLD)

private fun crowd(): List<ScenePet> = listOf(mimi, bello, luna, oskar) +
    listOf("cat" to "cream", "dog" to "honey", "cat" to "cinnamon", "dog" to "night", "cat" to "honey", "dog" to "honey", "cat" to "night", "cat" to "honey")
        .mapIndexed { i, (s, c) -> ScenePet("x$i", "Tier $i", s, if (i % 2 == 0) PetPose.HAPPY else PetPose.IDLE, coat = c, outfit = if (i == 1) "crown" else "none") }

@Composable
private fun Room(kitchen: Boolean, dark: Boolean, pets: List<ScenePet>, holder: PetHomeHolder, deco: AnniversaryDeco = AnniversaryDeco()) {
    val state = sampleState(dark, if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY).copy(pets = pets, deco = deco)
    if (kitchen) KitchenScene(state = state, onFridge = {}, onJar = {}, onTable = {}, onDoor = {}, petHome = holder)
    else LivingRoomScene(state = state, onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}, onDoor = {}, petHome = holder)
}

/** Mehrere Haustiere in Wohnzimmer und Küche, auf der Haustier-Seite, in der Liste und im Shop. Bilder in `app/build/render/pets_*.png`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class PetsRenderTest : RenderTestBase() {
    /** Jeder Platz besetzt: so sieht man, ob eines ein Möbel verdeckt oder daneben steht. */
    private val everywhere = crowd().let { all ->
        val cats = all.filter { it.species == "cat" }.toMutableList(); val dogs = all.filter { it.species == "dog" }.toMutableList()
        PetHomeHolder(PetHome(PetSpot.entries.map { s -> PetAt((if (s.high || dogs.isEmpty()) cats.removeAt(0) else dogs.removeAt(0)).id, s) }))
    }

    private fun room(name: String, kitchen: Boolean, dark: Boolean, pets: List<ScenePet>, holder: PetHomeHolder, deco: AnniversaryDeco = AnniversaryDeco()) =
        render(name, dark, 390, 768) { Room(kitchen, dark, pets, holder, deco) }

    @Test fun livingFullLight() = room("pets_living_full_light", false, false, crowd(), everywhere)
    @Test fun livingFullDark() = room("pets_living_full_dark", false, true, crowd(), everywhere)
    @Test fun kitchenFullLight() = room("pets_kitchen_full_light", true, false, crowd(), everywhere)
    @Test fun kitchenFullDark() = room("pets_kitchen_full_dark", true, true, crowd(), everywhere)
    @Test fun livingTwo() = room("pets_living_two_light", false, false, listOf(mimi, bello), PetHomeHolder())
    @Test fun livingParty() = room("pets_living_party_light", false, false, listOf(mimi, bello), PetHomeHolder(), AnniversaryDeco(3, 3))
    @Test fun livingAllAway() = room("pets_living_away_light", false, false, listOf(mimi.copy(pose = PetPose.AWAY), bello.copy(pose = PetPose.AWAY)), PetHomeHolder())

    private val list = listOf(mimi, bello, luna, oskar)
    @Test fun listLight() = render("pets_list_light", false, 390, 768) {
        Surface(color = MaterialTheme.colorScheme.background) { RoomList(state = sampleState(false, TimeOfDay.DAY).copy(pets = crowd()), onMood = {}, onPet = {}, onQuiz = {}, onVouchers = {}) }
    }
}

/** Bewegung als Filmstreifen: Laufen, Springen, durch die Tür gehen und das gemeinsame Spiel (Ball, Fangen, Freude), je sechs Bilder. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1170dp-h1536dp-mdpi")
class PetsSequenceRenderTest : RenderTestBase() {
    private fun strip(name: String, kitchen: Boolean, pets: List<ScenePet>, dark: Boolean = false, frames: List<Pair<PetHome, Long>>) = render(name, dark, 1170, 1536) {
        Column { frames.chunked(3).forEach { row -> Row { row.forEach { (h, now) -> Box(Modifier.size(390.dp, 768.dp)) { Room(kitchen, dark, pets, PetHomeHolder(h, now)) } } } } }
    }

    private fun walk(name: String, kitchen: Boolean, pet: ScenePet, from: PetSpot, to: PetSpot, ms: Long, dark: Boolean = false, range: LongRange = 0L..ms) = strip(
        name, kitchen, listOf(pet), dark, (0..5).map { i -> PetHome(listOf(PetAt(pet.id, from, to, 0, ms))) to range.first + (range.last - range.first) * i / 5 }
    )

    @Test fun walkRug() = walk("pets_seq_walk", false, mimi, PetSpot.HALL, PetSpot.RUG_RIGHT, 2_000)
    @Test fun walkDog() = walk("pets_seq_walk_dog", true, bello, PetSpot.FRIDGE, PetSpot.TABLE_LEFT, 2_600)
    @Test fun walkOldDark() = walk("pets_seq_walk_old", true, oskar, PetSpot.TABLE_LEFT, PetSpot.TABLE_RIGHT, 2_600, dark = true)
    @Test fun walkDark() = walk("pets_seq_walk_dark", false, mimi, PetSpot.HALL, PetSpot.RUG_RIGHT, 2_000, dark = true)
    @Test fun walkOldCat() = walk("pets_seq_walk_old_cat", true, luna.copy(phase = 3), PetSpot.TABLE_LEFT, PetSpot.TABLE_RIGHT, 2_600)
    @Test fun jumpFridge() = walk("pets_seq_jump", true, luna, PetSpot.FRIDGE, PetSpot.FRIDGE_TOP, 1_000)
    @Test fun doorOut() = walk("pets_seq_door_out", false, mimi, PetSpot.HALL, PetSpot.KITCHEN_DOOR, 3_200, range = 0L..1_590L)
    @Test fun doorIn() = walk("pets_seq_door_in", true, mimi, PetSpot.HALL, PetSpot.KITCHEN_DOOR, 3_200, range = 1_610L..3_200L)

    private fun play(name: String, kitchen: Boolean, a: ScenePet, b: ScenePet, times: List<Long>, dark: Boolean = false) {
        val (l, r) = PetSpots.PLAY_PAIRS[if (kitchen) 1 else 0]
        val home = PetHome(listOf(PetAt(a.id, l), PetAt(b.id, r)), play = PetPlay(a.id, b.id, 0, PetSpots.PLAY_MS))
        strip(name, kitchen, listOf(a, b), dark, times.map { home to it })
    }

    @Test fun playBall() = play("pets_seq_play_ball", false, mimi, bello, listOf(800, 1_200, 1_600, 2_000, 2_400, 3_000))
    @Test fun playChase() = play("pets_seq_play_chase", true, bello, luna, listOf(10_400, 11_600, 12_600, 13_600, 14_800, 16_800), dark = true)
}

/** Die Seite mit der Auswahl und die Shop-Rubrik „Tiere“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1280dp-xhdpi")
class PetsPagesRenderTest : RenderTestBase() {
    private val now = Instant.parse("2026-01-10T12:00:00Z")
    private fun pet(id: String, name: String, species: String, status: String = "OK", coat: String = "honey", outfit: String = "none", phase: Int = 2) =
        PetResponse(name, species, 72, 64, null, null, null, status = status, phase = phase, id = id, first = id == "a", coat = coat, outfit = outfit)

    private val pets = listOf(pet("a", "Mimi", "cat"), pet("b", "Bello", "dog", coat = "cinnamon", outfit = "scarf"), pet("c", "Luna", "cat", "HUNGRY", coat = "night", phase = 0), pet("d", "Oskar", "dog", phase = 3))

    private fun page(name: String, dark: Boolean, id: String, lang: String = "de") = render(name, dark, 390, 1280, lang = lang) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val p = pets.first { it.id == id }
            val look = de.nicgeon.couplesapp.points.ShopLook.Default
            androidx.compose.runtime.CompositionLocalProvider(de.nicgeon.couplesapp.pet.LocalShopLook provides look.forPet(p.first, p.coat, p.outfit)) {
                PetDetailContent(
                    pet = p, loading = false, partnerName = "Ben", history = listOf(PetHistoryItem("pet_adopted", "partner", now.minusSeconds(7200).toString())), now = now, lureStage = 4,
                    streakDays = 14, lureBusy = false, actionStatusText = "", onBack = {}, onSettings = {}, onFeed = {}, onPlay = {}, onPat = {}, onLure = {}, pets = pets, coupleLook = look
                )
            }
        }
    }

    @Test fun pageLight() = page("pets_page_light", false, "a")
    @Test fun pageDark() = page("pets_page_dark", true, "b")
    @Test fun pageEnglish() = page("pets_page_en", false, "c", "en")

    private val items = ShopSlots.ALL.flatMap { slot -> slot.ids.map { ShopItem(ShopSlots.itemKey(slot.key, it), 40, owned = it == "cinnamon" || it == "night" || it == "scarf", boughtByMe = true) } }

    private fun shop(name: String, dark: Boolean, cat: String, balance: Int = 180, lang: String = "de", adopted: String? = null, picked: String? = null) = render(name, dark, 390, 1280, frames = 4, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            ShopPage(ShopOverview(balance, items, PointRules()), "Ben", false, "", ShopActions({}, {}), roomCat = cat, pets = ShopPets(pets, 150, true, picked, adopted))
        }
    }

    @Test fun shopLight() = shop("pets_shop_light", false, CAT_PETS)
    @Test fun shopDark() = shop("pets_shop_dark", true, CAT_PETS, adopted = "Oskar")
    @Test fun shopPoorEnglish() = shop("pets_shop_poor_en", false, CAT_PETS, balance = 60, lang = "en")
    @Test fun coatForDog() = shop("pets_shop_coat", false, ShopSlots.COAT, picked = "b")
}
