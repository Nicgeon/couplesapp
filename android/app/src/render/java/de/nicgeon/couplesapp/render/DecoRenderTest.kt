package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.home.HeadDeco
import de.nicgeon.couplesapp.home.LocalHeadDeco
import de.nicgeon.couplesapp.home.SeasonDeco
import de.nicgeon.couplesapp.home.KitchenScene
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.home.TimeOfDay
import de.nicgeon.couplesapp.pet.PetCorner
import de.nicgeon.couplesapp.pet.PetPose
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Die Jahrestag-Dekoration in allen Stufen (7 Tage: Wimpelkette, 3 Tage: plus Ballons, am Tag selbst: alles), Wohnzimmer und Küche, hell, dunkel und Abend. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class DecoRenderTest : RenderTestBase() {
    private fun cal(stage: Int) = when (stage) {
        1 -> CountdownCalendar.Next("Jahrestag", "ring", 7, true, 3)
        2 -> CountdownCalendar.Next("Jahrestag", "ring", 3, true, 3)
        else -> CountdownCalendar.Next("Jahrestag", "ring", 0, true, 3)
    }

    private fun living(
        name: String, dark: Boolean, stage: Int, years: Int = 3, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY,
        species: String = "cat", pose: PetPose = PetPose.IDLE, lang: String = "de"
    ) = render(name, dark, 390, 768, lang = lang) {
        LivingRoomScene(
            state = sampleState(dark, time, cal(stage), AnniversaryDeco(stage, years), species, pose),
            onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {}
        )
    }

    private fun kitchen(name: String, dark: Boolean, stage: Int, years: Int = 3, time: TimeOfDay = if (dark) TimeOfDay.NIGHT else TimeOfDay.DAY, lang: String = "de") =
        render(name, dark, 390, 768, lang = lang) {
            KitchenScene(state = sampleState(dark, time, cal(stage), AnniversaryDeco(stage, years)), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})
        }

    @Test fun living7Light() = living("deco_living7_light", false, 1)
    @Test fun living7Dark() = living("deco_living7_dark", true, 1)
    @Test fun living3Light() = living("deco_living3_light", false, 2)
    @Test fun living3Dark() = living("deco_living3_dark", true, 2)
    @Test fun living0Light() = living("deco_living0_light", false, 3)
    @Test fun living0Dark() = living("deco_living0_dark", true, 3)
    @Test fun living0Evening() = living("deco_living0_evening", false, 3, time = TimeOfDay.EVENING)
    @Test fun kitchen7Light() = kitchen("deco_kitchen7_light", false, 1)
    @Test fun kitchen3Dark() = kitchen("deco_kitchen3_dark", true, 2)
    @Test fun kitchen0Light() = kitchen("deco_kitchen0_light", false, 3)
    @Test fun kitchen0Dark() = kitchen("deco_kitchen0_dark", true, 3)

    // Sonderfälle: englisches Schild, große Zahl, erster Jahrestag, noch ohne Jahre
    @Test fun livingEnglish() = living("deco_living0_en", false, 3, lang = "en")
    @Test fun livingYear1English() = living("deco_living0_year1_en", false, 3, years = 1, lang = "en")
    @Test fun livingYear25() = living("deco_living0_year25", false, 3, years = 25)
    @Test fun livingYear0() = living("deco_living0_year0", false, 3, years = 0)
    @Test fun kitchenEnglish() = kitchen("deco_kitchen0_en", false, 3, years = 12, lang = "en")

    /** Der Hut auf jeder Pose von Katze und Hund (nur der Sessel, nah ran): Fenster 390 × 768, die Szene wird je Pose neu gezeichnet. */
    private fun pose(name: String, species: String, pose: PetPose) = living(name, false, 3, species = species, pose = pose)

    @Test fun catIdle() = pose("deco_pet_cat_idle", "cat", PetPose.IDLE)
    @Test fun catHappy() = pose("deco_pet_cat_happy", "cat", PetPose.HAPPY)
    @Test fun catEating() = pose("deco_pet_cat_eating", "cat", PetPose.EATING)
    @Test fun catPlaying() = pose("deco_pet_cat_playing", "cat", PetPose.PLAYING)
    @Test fun catSleepy() = pose("deco_pet_cat_sleepy", "cat", PetPose.SLEEPY)
    @Test fun catAway() = pose("deco_pet_cat_away", "cat", PetPose.AWAY)
    @Test fun dogIdle() = pose("deco_pet_dog_idle", "dog", PetPose.IDLE)
    @Test fun dogHappy() = pose("deco_pet_dog_happy", "dog", PetPose.HAPPY)
    @Test fun dogEating() = pose("deco_pet_dog_eating", "dog", PetPose.EATING)
    @Test fun dogPlaying() = pose("deco_pet_dog_playing", "dog", PetPose.PLAYING)
    @Test fun dogSleepy() = pose("deco_pet_dog_sleepy", "dog", PetPose.SLEEPY)

    // Küche an gewöhnlichen Tagen: auf dem Tisch steht nur das Geschenk (Symbol der Gutscheine), mit Dekoration zusätzlich der Kuchen
    @Test fun kitchenPlainLight() = render("deco_kitchen_plain_light", false, 390, 768) {
        KitchenScene(state = sampleState(false), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})
    }
    @Test fun kitchenPlainDark() = render("deco_kitchen_plain_dark", true, 390, 768) {
        KitchenScene(state = sampleState(true), onFridge = {}, onJar = {}, onTable = {}, onDoor = {})
    }

    // Detail-Seite des Haustiers (Zimmerecke): am Jahrestag mit Partyhut, sonst ohne
    private fun corner(name: String, dark: Boolean, deco: AnniversaryDeco, species: String, pose: PetPose) = render(name, dark, 390, 300) {
        androidx.compose.runtime.CompositionLocalProvider(LocalHeadDeco provides HeadDeco.of(deco, SeasonDeco())) {
            PetCorner(species = species, description = "Mimi", pose = pose, modifier = Modifier.padding(16.dp))
        }
    }

    @Test fun cornerCatLight() = corner("deco_corner_cat_light", false, AnniversaryDeco(3, 3), "cat", PetPose.IDLE)
    @Test fun cornerCatDark() = corner("deco_corner_cat_dark", true, AnniversaryDeco(3, 3), "cat", PetPose.HAPPY)
    @Test fun cornerCatEating() = corner("deco_corner_cat_eating", false, AnniversaryDeco(3, 3), "cat", PetPose.EATING)
    @Test fun cornerCatSleepy() = corner("deco_corner_cat_sleepy", false, AnniversaryDeco(3, 3), "cat", PetPose.SLEEPY)
    @Test fun cornerDogLight() = corner("deco_corner_dog_light", false, AnniversaryDeco(3, 3), "dog", PetPose.IDLE)
    @Test fun cornerDogPlaying() = corner("deco_corner_dog_playing", false, AnniversaryDeco(3, 3), "dog", PetPose.PLAYING)
    @Test fun cornerDogSleepy() = corner("deco_corner_dog_sleepy", true, AnniversaryDeco(3, 3), "dog", PetPose.SLEEPY)
    @Test fun cornerAway() = corner("deco_corner_away", false, AnniversaryDeco(3, 3), "cat", PetPose.AWAY)
    @Test fun cornerNoHatBefore() = corner("deco_corner_nohat_stage2", false, AnniversaryDeco(2, 3), "cat", PetPose.IDLE)
    @Test fun cornerNoHatPlain() = corner("deco_corner_nohat_plain", false, AnniversaryDeco(), "cat", PetPose.IDLE)
}
