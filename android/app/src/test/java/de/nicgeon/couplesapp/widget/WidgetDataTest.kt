package de.nicgeon.couplesapp.widget

import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.network.CountdownsResponse
import de.nicgeon.couplesapp.core.network.DailyQuestion
import de.nicgeon.couplesapp.core.network.MoodResponse
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.network.StreakResponse
import de.nicgeon.couplesapp.points.PointsSummary
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDataTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val partner = PartnerStatus.Found(PartnerResponse("p1", "ben@example.org", displayName = "Ben", pairedAt = "2026-01-01T00:00:00Z"))
    private fun mood(id: String) = MoodStatus.Found(MoodResponse("u", id, "2026-10-14T08:00:00Z"))
    private val streak = Result.success(StreakResponse(current = 12, best = 31, todayMine = true, todayPartner = false, recentDays = emptyList()))
    private val pet = Result.success(PetResponse("Mimi", "cat", 70, 80, null, null, null))
    private val countdowns = Result.success(CountdownsResponse(listOf(CountdownItem("c1", "custom", "Urlaub", "2026-10-31", icon = "plane"))))
    private val daily = Result.success(DailyQuestion("2026-10-14", "q1", text = "Frage?", myAnswer = "Meine Antwort", partnerAnswered = true, partnerAnswer = "Seine Antwort"))
    private val full = WidgetFetch(partner, mood("IN_LOVE"), mood("RELAXED"), streak, pet, countdowns, daily)

    @Test fun `ein vollstaendiger Durchgang fuellt alles`() {
        val s = mergeSnapshot(WidgetSnapshot(), full, now = 1_000L)
        assertTrue(s.loggedIn && s.hasPartner)
        assertEquals("Ben", s.partnerName)
        assertEquals("IN_LOVE", s.myMood)
        assertEquals("RELAXED", s.partnerMood)
        assertEquals(WidgetStreak(12, 31, 0), s.streak)
        assertEquals("Mimi", s.pet?.name)
        assertEquals(1, s.countdowns?.size)
        assertEquals(1_000L, s.updatedAt)
        assertFalse(s.offline)
    }

    @Test fun `die Antworten der Frage des Tages gelangen nie in den Stand`() {
        val s = mergeSnapshot(WidgetSnapshot(), full, 1L)
        assertEquals(WidgetDaily("2026-10-14", "Frage?", mine = true, partner = true), s.daily)
        val stored = json.encodeToString(WidgetSnapshot.serializer(), s)
        assertFalse(stored.contains("Meine Antwort"))
        assertFalse(stored.contains("Seine Antwort"))
    }

    @Test fun `zerfallene Pflanze ist Stufe 3, welkend bleibt wie vom Server`() {
        val crumbled = full.copyWithStreak(Result.success(StreakResponse(0, 31, false, false, wilt = 2, crumbled = true, lostDays = 5, recentDays = emptyList())))
        assertEquals(3, mergeSnapshot(WidgetSnapshot(), crumbled, 1L).streak?.wilt)
        val wilting = full.copyWithStreak(Result.success(StreakResponse(12, 31, false, false, wilt = 1, recentDays = emptyList())))
        assertEquals(1, mergeSnapshot(WidgetSnapshot(), wilting, 1L).streak?.wilt)
    }

    @Test fun `der Punktestand kommt aus der Zusammenfassung, nur der eigene`() {
        val withPoints = WidgetFetch(partner, null, null, null, null, null, null, Result.success(PointsSummary(balance = 85, items = listOf("lights"))))
        val s = mergeSnapshot(WidgetSnapshot(), withPoints, 1L)
        assertEquals(WidgetPoints(85), s.points)
        // Gutgeschriebene Dinge des Paars (Zubehör) und der Stand des Partners gehören nicht in den Stand der Widgets
        assertFalse(json.encodeToString(WidgetSnapshot.serializer(), s).contains("lights"))
    }

    @Test fun `ein gescheiterter Abruf der Punkte laesst den alten Stand, ein negativer Stand bleibt negativ`() {
        val before = mergeSnapshot(WidgetSnapshot(), WidgetFetch(partner, null, null, null, null, null, null, Result.success(PointsSummary(20))), 1L)
        val failed = mergeSnapshot(before, WidgetFetch(partner, null, null, null, null, null, null, Result.failure(Exception("x"))), 2L)
        assertEquals(20, failed.points?.balance)
        val debt = mergeSnapshot(failed, WidgetFetch(partner, null, null, null, null, null, null, Result.success(PointsSummary(-30))), 3L)
        assertEquals(-30, debt.points?.balance)
    }

    @Test fun `ohne Partner verschwindet auch der Punktestand`() {
        val before = mergeSnapshot(WidgetSnapshot(), WidgetFetch(partner, null, null, null, null, null, null, Result.success(PointsSummary(20))), 1L)
        assertNull(mergeSnapshot(before, WidgetFetch(PartnerStatus.None, null, null, null, null, null, null), 2L).points)
    }

    @Test fun `die Zahl wird mit mehr Stellen kleiner`() {
        assertTrue(pointsNumberSize("85", true) > pointsNumberSize("850", true))
        assertTrue(pointsNumberSize("850", true) > pointsNumberSize("8500", true))
        assertTrue(pointsNumberSize("8500", true) > pointsNumberSize("85000", true))
        assertTrue(pointsNumberSize("85", true) > pointsNumberSize("85", false))
    }

    @Test fun `das Punkte-Widget ist als Ziel und als Art bekannt`() {
        assertTrue(WidgetTarget.isValid(WidgetTarget.POINTS))
        assertEquals(WidgetKind.POINTS, WidgetKind.fromProvider(PointsWidgetReceiver::class.java.name))
    }

    @Test fun `ohne Partner ist alles leer`() {
        val before = mergeSnapshot(WidgetSnapshot(), full, 1L)
        val after = mergeSnapshot(before, WidgetFetch(PartnerStatus.None, null, null, null, null, null, null), 2L)
        assertTrue(after.loggedIn)
        assertFalse(after.hasPartner)
        assertNull(after.partnerName); assertNull(after.myMood); assertNull(after.pet); assertNull(after.countdowns); assertNull(after.daily); assertNull(after.streak)
        assertEquals(2L, after.updatedAt)
    }

    @Test fun `was gescheitert ist, laesst den alten Wert stehen`() {
        val before = mergeSnapshot(WidgetSnapshot(), full, 1_000L)
        val partial = WidgetFetch(partner, MoodStatus.Error("x"), mood("HAPPY"), Result.failure(Exception("x")), pet, Result.failure(Exception("x")), Result.failure(Exception("x")))
        val after = mergeSnapshot(before, partial, 2_000L)
        assertEquals("IN_LOVE", after.myMood)       // gescheitert: alt
        assertEquals("HAPPY", after.partnerMood)     // geklappt: neu
        assertEquals(12, after.streak?.current)
        assertEquals(1, after.countdowns?.size)
        assertEquals("Frage?", after.daily?.text)
        assertEquals(2_000L, after.updatedAt)
        assertFalse(after.offline)
    }

    @Test fun `Stimmung ohne Eintrag leert die Lampe`() {
        val before = mergeSnapshot(WidgetSnapshot(), full, 1L)
        val after = mergeSnapshot(before, WidgetFetch(partner, MoodStatus.NotSet, MoodStatus.NotSet, null, null, null, null), 2L)
        assertNull(after.myMood); assertNull(after.partnerMood)
        assertEquals("Mimi", after.pet?.name) // nicht versucht: bleibt
    }

    @Test fun `ohne Netz bleibt alles, der Stand wird nur als alt gekennzeichnet`() {
        val before = mergeSnapshot(WidgetSnapshot(), full, 1_000L)
        val after = mergeSnapshot(before, WidgetFetch(PartnerStatus.Error("offline"), null, null, null, null, null, null), 9_000L)
        assertTrue(after.offline)
        assertEquals(1_000L, after.updatedAt)
        assertEquals("Ben", after.partnerName)
        assertEquals("IN_LOVE", after.myMood)
        assertEquals("Mimi", after.pet?.name)
    }

    @Test fun `Name des Partners im Widget, mit Spitzname`() {
        val withNick = PartnerStatus.Found(PartnerResponse("p1", "ben@example.org", displayName = "Ben", pairedAt = "2026-01-01T00:00:00Z", nickname = "Bärchen"))
        assertEquals("Bärchen", mergeSnapshot(WidgetSnapshot(), WidgetFetch(withNick, null, null, null, null, null, null), 1L).partnerName)
    }

    @Test fun `der Stand uebersteht Speichern und Lesen, auch mit unbekannten Feldern`() {
        val s = mergeSnapshot(WidgetSnapshot(), full, 5L)
        assertEquals(s, json.decodeFromString<WidgetSnapshot>(json.encodeToString(WidgetSnapshot.serializer(), s)))
        val future = """{"loggedIn":true,"hasPartner":true,"somethingNew":42,"updatedAt":7}"""
        assertEquals(WidgetSnapshot(loggedIn = true, hasPartner = true, updatedAt = 7), json.decodeFromString<WidgetSnapshot>(future))
    }

    private fun WidgetFetch.copyWithStreak(s: Result<StreakResponse>) = WidgetFetch(partner, myMood, partnerMood, s, pet, countdowns, daily)
}
