package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PetHistoryItem
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.LocalAnniversaryDeco
import de.nicgeon.couplesapp.pet.PetCorner
import de.nicgeon.couplesapp.pet.PetDetailContent
import de.nicgeon.couplesapp.pet.PetPose
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.runtime.CompositionLocalProvider
import java.time.Instant

/** Die Haustier-Seite in den vier Zuständen des Entwurfs (Alltag, „Ben füttert gerade“, hungrig, weggelaufen), hell und dunkel, dazu die englische Fassung und die Quiz-Ecke. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1280dp-xhdpi")
class PetDetailRenderTest : RenderTestBase() {
    private val now = Instant.parse("2026-01-10T12:00:00Z")

    private fun pet(
        species: String = "cat", hunger: Int = 72, happiness: Int = 64, status: String = "OK",
        canFeedAgainAt: String? = null, canPlayAgainAt: String? = null, canPetAgainAt: String? = null,
        activity: String? = null, activityBy: String? = null, busyUntil: String? = null
    ) = PetResponse(
        "Mimi", species, hunger, happiness, canFeedAgainAt, canPlayAgainAt, canPetAgainAt, activity, activityBy,
        activity?.let { now.plusSeconds(30).toString() }, busyUntil, status, null
    )

    private fun hist(vararg items: Pair<String, Pair<String, Long>>) =
        items.map { (kind, who) -> PetHistoryItem(kind, who.first, now.minusSeconds(who.second).toString()) }

    private val normalHistory = hist(
        "pet_feed" to ("partner" to 12 * 60), "pet_pat" to ("me" to 3 * 3600), "pet_play" to ("partner" to 5 * 3600), "pet_feed" to ("me" to 26 * 3600)
    )

    private fun page(name: String, dark: Boolean, pet: PetResponse, history: List<PetHistoryItem>, lang: String = "de", lureStage: Int = 4) =
        render(name, dark, 390, 1280, lang = lang) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                PetDetailContent(
                    pet = pet, loading = false, partnerName = "Ben", history = history, now = now, lureStage = lureStage, streakDays = 14,
                    lureBusy = false, actionStatusText = "", onBack = {}, onSettings = {}, onFeed = {}, onPlay = {}, onPat = {}, onLure = {}
                )
            }
        }

    private val idle get() = pet(canPlayAgainAt = now.plusSeconds(4 * 60).toString())
    private val busy get() = pet(hunger = 78, activity = "FEED", activityBy = "partner", busyUntil = now.plusSeconds(30).toString())
    private val hungry get() = pet(species = "dog", hunger = 22, happiness = 58, status = "HUNGRY")
    private val away get() = pet(status = "AWAY")
    private val awayHistory = hist("pet_away" to ("partner" to 3 * 3600), "pet_feed" to ("partner" to 50 * 3600), "pet_pat" to ("me" to 52 * 3600), "pet_play" to ("partner" to 70 * 3600))

    @Test fun idleLight() = page("pet_idle_light", false, idle, normalHistory)
    @Test fun idleDark() = page("pet_idle_dark", true, idle, normalHistory)
    @Test fun busyLight() = page("pet_busy_light", false, busy, normalHistory)
    @Test fun busyDark() = page("pet_busy_dark", true, busy, normalHistory)
    @Test fun hungryLight() = page("pet_hungry_light", false, hungry, normalHistory)
    @Test fun hungryDark() = page("pet_hungry_dark", true, hungry, normalHistory)
    @Test fun awayLight() = page("pet_away_light", false, away, awayHistory)
    @Test fun awayDark() = page("pet_away_dark", true, away, awayHistory)
    @Test fun awayEmptyPlant() = page("pet_away_empty_light", false, away, awayHistory, lureStage = 0)
    @Test fun idleEnglish() = page("pet_idle_en", false, idle, normalHistory, lang = "en")
    @Test fun hungryEnglishDark() = page("pet_hungry_en_dark", true, hungry, normalHistory, lang = "en")

    /** Am Jahrestag trägt das Tier auch hier seinen Hut (Detailseite und Quiz-Warteseite teilen sich die Ecke). */
    @Test fun anniversaryHat() = render("pet_anniversary_light", false, 390, 420) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            CompositionLocalProvider(LocalAnniversaryDeco provides AnniversaryDeco(3, 2)) {
                PetCorner(species = "cat", description = "Mimi", pose = PetPose.HAPPY)
            }
        }
    }

    /** Die Ecke der Quiz-Warteseite: kleiner, ohne Napf, Ball und Chip. */
    @Test fun quizCorner() = render("pet_quiz_corner_dark", true, 390, 300) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            PetCorner(species = "dog", description = "Mimi", pose = PetPose.IDLE, height = 200.dp, petSize = 160.dp)
        }
    }
}
