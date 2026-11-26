package com.couplesapp

import com.couplesapp.debug.DebugCli
import com.couplesapp.routes.PetStatus
import com.couplesapp.routes.computeStreak
import com.couplesapp.routes.petStatus
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DebugCliTest {
    private val today = LocalDate.of(2026, 11, 16)

    @Test fun `ohne DEBUG_TOOLS bricht das Werkzeug ab, bevor es die Datenbank anfasst`() {
        val lines = mutableListOf<String>()
        assertEquals(2, DebugCli.run(listOf("status", "--couple", "a@b.de"), env = { null }, out = { lines += it }))
        assertTrue(lines.single().contains("DEBUG_TOOLS"))
        assertEquals(2, DebugCli.run(listOf("tick"), env = { "false" }, out = {}))
    }

    @Test fun `Hilfe geht immer`() {
        val lines = mutableListOf<String>()
        assertEquals(0, DebugCli.run(emptyList(), env = { null }, out = { lines += it }))
        assertTrue(lines.single().contains("debug tick"))
        assertTrue(lines.single().contains("debug points"))
    }

    @Test fun `Schalter versteht die üblichen Schreibweisen`() {
        listOf("true", "1", "yes", "ja", " TRUE ").forEach { assertTrue(DebugCli.enabled(it), it) }
        listOf(null, "", "false", "0", "nein").forEach { assertFalse(DebugCli.enabled(it), it.toString()) }
    }

    @Test fun `Optionen mit und ohne Wert`() {
        assertEquals(mapOf("couple" to "a@b.de", "ready" to "true", "status" to "away"), DebugCli.parseOptions(listOf("--couple", "a@b.de", "--ready", "--status", "away")))
        assertFailsWith<IllegalArgumentException> { DebugCli.parseOptions(listOf("status")) }
    }

    @Test fun `die gesetzte Zuwendung ergibt genau den gewünschten Zustand`() {
        val now = Instant.parse("2026-11-16T12:00:00Z")
        PetStatus.entries.forEach { st -> assertEquals(st, petStatus(DebugCli.careFor(st, now), null, now), st.name) }
        assertFailsWith<IllegalArgumentException> { DebugCli.parseStatus("müde") }
    }

    @Test fun `die geschriebenen Tage ergeben genau den gewünschten Streak`() {
        val ok = computeStreak(DebugCli.streakDays(12, DebugCli.StreakState.OK, today).toSet(), today)
        assertEquals(12, ok.current); assertEquals(0, ok.wilt); assertEquals(today, ok.lastJointDay)
        val open = computeStreak(DebugCli.streakDays(5, DebugCli.StreakState.OPEN, today).toSet(), today)
        assertEquals(5, open.current); assertEquals(0, open.wilt); assertEquals(today.minusDays(1), open.lastJointDay)
        assertEquals(1, computeStreak(DebugCli.streakDays(7, DebugCli.StreakState.WILT1, today).toSet(), today).wilt)
        assertEquals(2, computeStreak(DebugCli.streakDays(7, DebugCli.StreakState.WILT2, today).toSet(), today).wilt)
        val gone = computeStreak(DebugCli.streakDays(30, DebugCli.StreakState.CRUMBLED, today).toSet(), today)
        assertTrue(gone.crumbled); assertEquals(30, gone.lostDays)
        assertEquals(emptyList(), DebugCli.streakDays(0, DebugCli.StreakState.OK, today))
        assertEquals(DebugCli.StreakState.WILT2, DebugCli.parseStreakState("Wilt2"))
    }
}
