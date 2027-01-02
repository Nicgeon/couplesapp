package de.nicgeon.couplesapp.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.pet.PetDetailContent
import de.nicgeon.couplesapp.pet.PetImage
import de.nicgeon.couplesapp.pet.PetPhase
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.drawPet
import de.nicgeon.couplesapp.pet.petShape
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.points.ShopSlots
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * Das Haustier wächst (Entwurf „Haustier wächst“): alle Phasen von Katze und Hund, jede Pose als Baby und alt, Outfits und Brille, der Partyhut, die Bewegung als
 * Filmstreifen (eine Zeile je Pose, Bilder in gleichen Abständen) und die Haustier-Seite mit Phase und Alter. Bilder in `app/build/render/pet_grow_*.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1400dp-xhdpi")
class PetGrowthRenderTest : RenderTestBase() {
    private val poses = listOf(PetPose.IDLE, PetPose.HAPPY, PetPose.EATING, PetPose.PLAYING, PetPose.SLEEPY)

    /** Ein Standbild des Tiers zur Zeit [t] (null = ohne Bewegung), direkt gezeichnet, damit die Bilder nicht von der Uhr abhängen. */
    @Composable
    private fun Still(species: String, pose: PetPose, phase: Int, t: Float?, sizeDp: Int = 72, outfit: String = "none", hat: Boolean = false, coat: String = "default") {
        val context = LocalContext.current
        val dark = CouplesTheme.extras.isDark
        val shape = petShape(context, species, pose, coat, dark, phase)
        Canvas(Modifier.size(sizeDp.dp)) { scale(size.width / 200f, size.width / 200f, pivot = Offset.Zero) { drawPet(shape, species, pose, phase, t, outfit, dark, if (hat) de.nicgeon.couplesapp.home.HeadDeco.PARTY_HAT else de.nicgeon.couplesapp.home.HeadDeco.NONE) } }
    }

    private fun sheet(name: String, dark: Boolean, lang: String = "de", content: @Composable () -> Unit) = render(name, dark, 390, 1400, lang = lang) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
        }
    }

    @Composable
    private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge)

    private fun phases(name: String, dark: Boolean) = sheet(name, dark) {
        for (species in listOf("cat", "dog")) {
            Label("$species: Baby, Jungtier, Erwachsen, Alt")
            Row { (0..3).forEach { Still(species, PetPose.IDLE, it, null, 92) } }
        }
        Label("Baby in jeder Pose")
        Row { poses.forEach { Still("cat", it, PetPhase.BABY, null) } }
        Row { poses.forEach { Still("dog", it, PetPhase.BABY, null) } }
        Label("Alt in jeder Pose")
        Row { poses.forEach { Still("cat", it, PetPhase.OLD, null) } }
        Row { poses.forEach { Still("dog", it, PetPhase.OLD, null) } }
        Label("Outfits, Brille, Partyhut, Fellfarbe")
        Row {
            Still("cat", PetPose.IDLE, PetPhase.BABY, null, outfit = "crown")
            Still("dog", PetPose.IDLE, PetPhase.YOUNG, null, outfit = "glasses")
            Still("cat", PetPose.IDLE, PetPhase.OLD, null, outfit = "glasses")
            Still("cat", PetPose.EATING, PetPhase.BABY, null, outfit = "scarf")
            Still("dog", PetPose.HAPPY, PetPhase.BABY, null, hat = true)
        }
        Row {
            Still("cat", PetPose.SLEEPY, PetPhase.BABY, null, hat = true)
            Still("dog", PetPose.PLAYING, PetPhase.OLD, null, outfit = "beanie")
            Still("cat", PetPose.IDLE, PetPhase.OLD, null, coat = "night")
            Still("dog", PetPose.IDLE, PetPhase.OLD, null, coat = "silver", outfit = "collar")
            Still("cat", PetPose.HAPPY, PetPhase.YOUNG, null, coat = "rose", outfit = "bow")
        }
    }
    @Test fun phasesLight() = phases("pet_grow_phases_light", false)
    @Test fun phasesDark() = phases("pet_grow_phases_dark", true)

    /** Filmstreifen: je Pose eine Zeile mit fünf Bildern über eine Bewegung hinweg (die Zeiten treffen Wedeln, Tauchen, Tatzen, Blinzeln). */
    private fun motion(name: String, dark: Boolean, species: String, phase: Int) = sheet(name, dark) {
        val times = mapOf(
            PetPose.IDLE to listOf(0f, 0.75f, 1.5f, 4.6f, 4.25f),
            PetPose.HAPPY to listOf(0f, 0.27f, 0.55f, 0.9f, 1.8f),
            PetPose.EATING to listOf(0f, 0.25f, 0.55f, 0.85f, 1.1f),
            PetPose.PLAYING to listOf(0f, 0.4f, 0.8f, 1.2f, 3.65f),
            PetPose.SLEEPY to listOf(0f, 1.15f, 2.3f, 3.2f, 6.4f)
        )
        for (pose in poses) {
            Label("$pose: " + times.getValue(pose).joinToString(" | ") { "%.2f s".format(it) })
            Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) { times.getValue(pose).forEach { Still(species, pose, phase, it, 74, hat = pose == PetPose.HAPPY) } }
        }
    }
    @Test fun motionCat() = motion("pet_grow_motion_cat", false, "cat", PetPhase.ADULT)
    @Test fun motionDogBabyDark() = motion("pet_grow_motion_dog_baby_dark", true, "dog", PetPhase.BABY)

    // Die Szene: Baby im Sessel mit Partyhut am Jahrestag, altes Tier mit Brille
    private fun scene(name: String, dark: Boolean, phase: Int, look: ShopLook = ShopLook.Default, species: String = "cat", deco: AnniversaryDeco = AnniversaryDeco()) =
        render(name, dark, 390, 768) {
            LivingRoomScene(state = sampleState(dark, species = species, deco = deco).copy(petPhase = phase, look = look), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
        }
    @Test fun sceneBabyHat() = scene("pet_grow_scene_baby_hat", false, PetPhase.BABY, deco = AnniversaryDeco(stage = 3, years = 2))
    @Test fun sceneOldGlassesDark() = scene("pet_grow_scene_old_dark", true, PetPhase.OLD, ShopLook(mapOf(ShopSlots.OUTFIT to "glasses")), species = "dog")

    // Die Haustier-Seite: nur Phase und Alter
    private val now = Instant.parse("2026-01-10T12:00:00Z")
    private fun page(name: String, dark: Boolean, phase: Int, age: Int, lang: String = "de") = render(name, dark, 390, 1280, lang = lang) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            PetDetailContent(
                pet = PetResponse("Mimi", "cat", 72, 64, null, null, null, status = "OK", phase = phase, ageDays = age), loading = false, partnerName = "Ben",
                history = emptyList(), now = now, lureStage = 4, streakDays = 14, lureBusy = false, actionStatusText = "",
                onBack = {}, onSettings = {}, onFeed = {}, onPlay = {}, onPat = {}, onLure = {}
            )
        }
    }
    @Test fun pageYoung() = page("pet_grow_page_young", false, PetPhase.YOUNG, 23)
    @Test fun pageBabyDark() = page("pet_grow_page_baby_dark", true, PetPhase.BABY, 0)
    @Test fun pageOldEnglish() = page("pet_grow_page_old_en", false, PetPhase.OLD, 430, lang = "en")
}
