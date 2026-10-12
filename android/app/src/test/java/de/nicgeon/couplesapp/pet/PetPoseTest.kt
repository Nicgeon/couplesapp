package de.nicgeon.couplesapp.pet

import de.nicgeon.couplesapp.core.network.PetResponse
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class PetPoseTest {
    private val now = Instant.parse("2026-01-10T12:00:00Z")
    private fun pet(status: String = "OK", activity: String? = null, endsAt: Instant? = null, hunger: Int = 80, happiness: Int = 80) =
        PetResponse("Mimi", "cat", hunger, happiness, null, null, null, activity, "partner", endsAt?.toString(), null, status, null)

    @Test fun `laufende Aktion bestimmt die Pose`() {
        assertEquals(PetPose.EATING, displayPose(pet(activity = "FEED", endsAt = now.plusSeconds(10)), now))
        assertEquals(PetPose.PLAYING, displayPose(pet(activity = "PLAY", endsAt = now.plusSeconds(10)), now))
    }

    @Test fun `abgelaufene Aktion faellt auf die Grundstimmung zurueck`() {
        assertEquals(PetPose.HAPPY, displayPose(pet(activity = "FEED", endsAt = now.minusSeconds(1)), now))
    }

    @Test fun `Vernachlaessigung macht muede, Weglaufen zeigt das leere Kissen`() {
        assertEquals(PetPose.SLEEPY, displayPose(pet(status = "SAD"), now))
        assertEquals(PetPose.AWAY, displayPose(pet(status = "AWAY", activity = "FEED", endsAt = now.plusSeconds(5)), now))
    }
}
