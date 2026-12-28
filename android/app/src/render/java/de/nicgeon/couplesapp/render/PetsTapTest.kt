package de.nicgeon.couplesapp.render

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.PetHomeHolder
import de.nicgeon.couplesapp.home.PetsAtHome
import de.nicgeon.couplesapp.home.ScenePet
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.pet.PetAt
import de.nicgeon.couplesapp.pet.PetHome
import de.nicgeon.couplesapp.pet.PetPlay
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.PetSpot
import de.nicgeon.couplesapp.pet.PetSpots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Die Haustiere mit echten Fingertipps: Jedes öffnet sich selbst, auch nachdem es umgezogen ist, spielt oder dazukam; und die Uhr der Startseite lässt sie wirklich los. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class PetsTapTest {
    @get:Rule val rule = createComposeRule()

    private val mimi = ScenePet("m", "Mimi", "cat", PetPose.IDLE)
    private val bello = ScenePet("b", "Bello", "dog", PetPose.IDLE)
    private val luna = ScenePet("l", "Luna", "cat", PetPose.IDLE)
    private val tapped = mutableListOf<String>()

    @Before fun german() {
        AppLocale.init(ApplicationProvider.getApplicationContext())
        AppLocale.setLanguage(ApplicationProvider.getApplicationContext(), "de")
    }

    private fun tap(description: String) {
        rule.onNode(hasContentDescription(description)).assertHeightIsAtLeast(48.dp).performTouchInput { click() }
        rule.waitForIdle()
    }

    @Test fun jedesTierOeffnetSich() {
        val holder = PetHomeHolder(PetHome(listOf(PetAt("m", PetSpot.CHAIR), PetAt("b", PetSpot.RUG_MID))))
        val pets = androidx.compose.runtime.mutableStateOf(listOf(mimi, bello))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            LivingRoomScene(state = sampleState(false, TimeOfDay.DAY).copy(pets = pets.value), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = { tapped += "chair" }, onDoor = {}, petHome = holder, onPet = { tapped += it })
        }
        rule.mainClock.advanceTimeBy(100)
        tap("Mimi, Entspannt, im Sessel")
        tap("Bello, Entspannt, auf dem Teppich")
        assertEquals(listOf("m", "b"), tapped)

        // Umgezogen und beim Spielen: Beschreibung und Tippfläche ziehen mit
        holder.home = PetHome(listOf(PetAt("m", PetSpot.RUG_MID), PetAt("b", PetSpot.RUG_RIGHT)), play = PetPlay("m", "b", 0, PetSpots.PLAY_MS))
        holder.now = 1_000
        rule.mainClock.advanceTimeBy(100)
        tap("Bello, spielt mit Mimi, auf dem Teppich")
        assertEquals("b", tapped.last())

        // Ein drittes Tier zieht ein: Danach dürfen die ersten beiden nicht an ihrem alten Stand hängen
        pets.value = listOf(mimi, bello, luna)
        holder.home = PetHome(listOf(PetAt("m", PetSpot.SILL), PetAt("b", PetSpot.CHAIR), PetAt("l", PetSpot.HALL)))
        rule.mainClock.advanceTimeBy(100)
        tap("Mimi, Entspannt, auf der Fensterbank"); tap("Bello, Entspannt, im Sessel"); tap("Luna, Entspannt, vor der Tür")
        assertEquals(listOf("m", "b", "l"), tapped.takeLast(3))
    }

    @Test fun kuecheHoheplaetze() {
        val holder = PetHomeHolder(PetHome(listOf(PetAt("m", PetSpot.FRIDGE_TOP), PetAt("l", PetSpot.COUNTER_TOP))))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            KitchenScene(state = sampleState(false, TimeOfDay.DAY).copy(pets = listOf(mimi, luna)), onFridge = {}, onJar = {}, onTable = {}, onDoor = {}, petHome = holder, onPet = { tapped += it })
        }
        rule.mainClock.advanceTimeBy(100)
        tap("Mimi, Entspannt, oben auf dem Kühlschrank"); tap("Luna, Entspannt, auf der Theke")
        assertEquals(listOf("m", "l"), tapped)
    }

    @Test fun dieUhrLaesstSieLos() {
        // Beide sind ausgeruht: Beim ersten Schritt läuft eines los, und nie laufen zwei zugleich
        val holder = PetHomeHolder(PetHome(listOf(PetAt("m", PetSpot.CHAIR), PetAt("b", PetSpot.RUG_MID)), nextPlayAt = Long.MAX_VALUE, swapAt = Long.MAX_VALUE))
        rule.mainClock.autoAdvance = false
        rule.setContent { PetsAtHome(holder, sampleState(false, TimeOfDay.DAY).copy(pets = listOf(mimi, bello)), 0) }
        rule.mainClock.advanceTimeBy(200)
        assertTrue("niemand läuft: ${holder.home.at}", holder.home.at.count { it.walking } == 1)
    }

    @Test fun platzBleibtBeimZurueckkehren() {
        // Wer von einer Seite zurückkommt, hat die Tiere erst nach einem Augenblick wieder: Bis dahin darf ihr Platz nicht verloren gehen
        val holder = PetHomeHolder(PetHome(listOf(PetAt("m", PetSpot.TABLE_LEFT, nextAt = Long.MAX_VALUE)), nextPlayAt = Long.MAX_VALUE, swapAt = Long.MAX_VALUE))
        val pets = androidx.compose.runtime.mutableStateOf(listOf(mimi))
        var seen = listOf(mimi)
        rule.mainClock.autoAdvance = false
        rule.setContent { seen = pets.value; PetsAtHome(holder, sampleState(false, TimeOfDay.DAY).copy(petSpecies = null, pets = pets.value), 0) }
        fun show(list: List<ScenePet>) {
            rule.runOnUiThread { pets.value = list; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
            rule.mainClock.advanceTimeBy(200)
            assertEquals("nicht neu zusammengesetzt", list, seen)
        }
        rule.mainClock.advanceTimeBy(200)
        show(emptyList())
        show(listOf(mimi))
        assertEquals(PetSpot.TABLE_LEFT, holder.home.of("m")?.spot)

        // Weggelaufen heißt dagegen wirklich weg
        show(listOf(mimi.copy(pose = PetPose.AWAY)))
        assertEquals(null, holder.home.of("m"))
    }
}
