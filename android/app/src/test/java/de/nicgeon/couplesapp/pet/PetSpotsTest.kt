package de.nicgeon.couplesapp.pet

import de.nicgeon.couplesapp.pet.PetSpot.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PetSpotsTest {
    private fun cat(i: Int, stays: Boolean = false) = PetGuest("c$i", cat = true, stays = stays)
    private fun dog(i: Int, stays: Boolean = false) = PetGuest("d$i", cat = false, stays = stays)

    /** Lässt die Wohnung [seconds] lang laufen und ruft [check] bei jedem Schritt auf. */
    private fun run(guests: List<PetGuest>, seconds: Int, seed: Int = 1, blocked: Set<PetSpot> = emptySet(), room: Int = 0, check: (PetHome, PetHome, Long) -> Unit): PetHome {
        val rnd = Random(seed)
        var h = PetSpots.settle(guests, blocked, 0, rnd)
        var now = 0L
        while (now < seconds * 1000L) {
            now += 100
            val next = PetSpots.step(h, guests, blocked, now, rnd, room)
            check(h, next, now)
            h = next
        }
        return h
    }

    @Test fun `das erste Tier sitzt im Sessel, das zweite auf dem Teppich`() {
        val h = PetSpots.settle(listOf(cat(1), dog(1)))
        assertEquals(CHAIR, h.of("c1")!!.spot)
        assertEquals(RUG_MID, h.of("d1")!!.spot)
    }

    @Test fun `beim Start sind sie jedes Mal woanders, das erste immer im Wohnzimmer`() {
        for (first in listOf(cat(1), dog(1))) for (blocked in listOf(emptySet(), PetSpots.GIFT_BLOCKED)) {
            val seen = HashSet<PetSpot>()
            for (seed in 1..200) {
                val guests = listOf(first, dog(2), cat(2), cat(3))
                val h = PetSpots.settle(guests, blocked, seed = seed)
                val spots = h.at.map { it.spot }
                assertEquals(guests.size, spots.toSet().size)
                assertTrue(spots.none { it in blocked })
                assertTrue(h.at.filter { it.id.startsWith("d") }.none { it.spot.high })
                assertEquals(0, h.of(first.id)!!.spot.room)
                assertEquals("gleicher Start, gleiche Plätze", spots, PetSpots.settle(guests, blocked, seed = seed).at.map { it.spot })
                seen += h.of(first.id)!!.spot
            }
            assertTrue("immer derselbe Platz: $seen", seen.size >= if (blocked.isEmpty()) 4 else 2)
        }
    }

    @Test fun `je Platz höchstens ein Tier, und Hunde bleiben unten`() {
        val guests = listOf(cat(1), dog(1), cat(2), dog(2), cat(3), dog(3), dog(4))
        for (seed in 1..6) run(guests, 1200, seed) { _, h, _ ->
            val used = h.at.map { it.spot } + h.at.mapNotNull { it.to }
            assertEquals("Platz doppelt: ${h.at}", used.size, used.toSet().size)
            h.at.filter { it.id.startsWith("d") }.forEach { assertFalse("Hund auf ${it.spot}", it.spot.high || it.to?.high == true) }
            assertTrue("höchstens eines läuft", h.at.count { it.walking } <= 1)
            assertEquals(guests.size, h.at.size)
        }
    }

    @Test fun `Tiere laufen nur über Wege und kommen in beide Räume`() {
        val rooms = HashSet<Int>()
        val seen = HashSet<PetSpot>()
        run(listOf(cat(1)), 6000) { old, h, _ ->
            val a = old.of("c1")!!; val b = h.of("c1")!!
            if (a.spot != b.spot) assertTrue("${a.spot} nach ${b.spot}", b.spot in PetSpots.neighbours(a.spot))
            rooms += b.spot.room; seen += b.spot
        }
        assertEquals(setOf(0, 1), rooms)
        assertTrue("besucht nur $seen", seen.size >= 9)
    }

    @Test fun `Pakete halten den Teppich frei`() {
        run(listOf(cat(1), dog(1), cat(2)), 900, blocked = PetSpots.GIFT_BLOCKED) { _, h, _ ->
            assertTrue(h.at.none { it.spot in PetSpots.GIFT_BLOCKED || it.to in PetSpots.GIFT_BLOCKED })
        }
        // Kommt ein Paket dazu, räumt das Tier den Teppich
        val g = listOf(cat(1), dog(1))
        val h = PetSpots.step(PetSpots.settle(g), g, PetSpots.GIFT_BLOCKED, 100, Random(1), 0)
        assertEquals(2, h.at.size)
        assertTrue(h.of("d1")!!.spot !in PetSpots.GIFT_BLOCKED)
    }

    @Test fun `ein Paket auf dem Teppich beendet das Spiel dort`() {
        val g = listOf(cat(1), dog(1))
        val playing = PetHome(listOf(PetAt("c1", RUG_MID, nextAt = 60_000), PetAt("d1", RUG_RIGHT, nextAt = 60_000)), play = PetPlay("c1", "d1", 0, PetSpots.PLAY_MS), nextPlayAt = 0, swapAt = Long.MAX_VALUE)
        assertNotNull("ohne Paket geht es weiter", PetSpots.step(playing, g, emptySet(), 1_000, Random(1), 0).play)
        for (seed in 1..20) {
            val h = PetSpots.step(playing, g, PetSpots.GIFT_BLOCKED, 1_000, Random(seed), 0)
            assertNull(h.play)
            assertEquals(2, h.at.size)
        }
    }

    @Test fun `müde oder beschäftigte Tiere bleiben, wo sie sind`() {
        run(listOf(cat(1, stays = true), dog(1)), 1200) { _, h, _ ->
            assertEquals(CHAIR, h.of("c1")!!.spot)
            assertNull(h.of("c1")!!.to)
            assertNull(h.play)
        }
    }

    @Test fun `zwei Tiere finden zum Spielen zusammen und hören wieder auf`() {
        var starts = 0; var ends = 0
        run(listOf(cat(1), dog(1)), 1800) { old, h, now ->
            if (old.play == null && h.play != null) {
                starts++
                val l = h.of(h.play!!.left)!!; val r = h.of(h.play!!.right)!!
                assertTrue("${l.spot} ${r.spot}", (l.spot to r.spot) in PetSpots.PLAY_PAIRS)
                assertFalse(l.walking || r.walking)
            }
            if (old.play != null && h.play == null) { ends++; assertTrue(now - old.play!!.start >= PetSpots.PLAY_MS) }
        }
        assertTrue("nur $starts Spiele in einer halben Stunde", starts >= 5)
        assertTrue(ends in (starts - 1)..starts)
    }

    @Test fun `ein einzelnes Tier spielt nicht allein mit sich`() {
        run(listOf(cat(1)), 900) { _, h, _ -> assertNull(h.play); assertNull(h.date) }
    }

    @Test fun `mehr Tiere als Plätze wechseln sich im anderen Raum ab`() {
        val guests = (1..8).map { cat(it) } + (1..8).map { dog(it) }
        val seen = HashSet<String>()
        run(guests, 3600, room = 0) { old, h, _ ->
            assertEquals(PetSpot.entries.size, h.at.size)
            h.at.forEach { seen += it.id }
            val gone = old.at.filter { h.of(it.id) == null }
            assertTrue("vor den Augen verschwunden", gone.all { it.spot.room == 1 })
        }
        assertEquals(guests.size, seen.size)
    }

    @Test fun `ohne Bewegung bringt die Runde des Tages andere Tiere in die Räume`() {
        val guests = (1..15).map { cat(it) }
        val a = PetSpots.settle(guests, turn = 0).at.map { it.id }.toSet()
        val b = PetSpots.settle(guests, turn = 1).at.map { it.id }.toSet()
        assertEquals(12, a.size); assertEquals(12, b.size)
        assertTrue(a != b)
        // Gleiche Eingabe, gleiche Verteilung
        assertEquals(PetSpots.settle(guests, turn = 1).at.map { it.spot }, PetSpots.settle(guests, turn = 1).at.map { it.spot })
    }

    @Test fun `eine Katze macht dem letzten Hund unten Platz`() {
        val guests = (1..3).map { cat(it) } + (1..9).map { dog(it) }
        val h = PetSpots.settle(guests)
        assertEquals(12, h.at.size)
        assertTrue(h.at.filter { it.id.startsWith("d") }.none { it.spot.high })
    }

    @Test fun `neue Tiere nehmen einen freien Platz, weggelaufene verschwinden`() {
        val two = listOf(cat(1), dog(1))
        val h = PetSpots.step(PetSpots.settle(two), two + cat(2), emptySet(), 100, Random(1), 0)
        assertNotNull(h.of("c2"))
        assertNull(PetSpots.step(h, listOf(dog(1)), emptySet(), 200, Random(1), 0).of("c1"))
    }

    @Test fun `die Wege haben keine Sprünge`() {
        for (w in PetSpots.WAYS) for ((from, to) in listOf(w.a to w.b, w.b to w.a)) {
            val p = PetAt("x", from, to, 0, 2_000)
            var last = PetSpots.frame(p, 0)
            assertEquals(from.x, last.x, 0.5f); assertEquals(from.y, last.y, 0.5f)
            for (now in 10L..2_000L step 10) {
                val f = PetSpots.frame(p, now)
                if (f.room == last.room) assertTrue("$from nach $to bei $now: $last $f", abs(f.x - last.x) < 6f && abs(f.y - last.y) < 9f && abs(f.size - last.size) < 3f)
                else assertTrue("Raumwechsel nur hinter der Zarge", last.inDoor && f.inDoor)
                last = f
            }
            assertEquals(to.x, last.x, 0.5f); assertEquals(to.y, last.y, 0.5f); assertEquals(to.room, last.room)
        }
    }

    private val jumps = PetSpots.WAYS.filter { it.kind == WayKind.JUMP }.flatMap { listOf(it.a to it.b, it.b to it.a) }

    @Test fun `vor dem Absprung duckt es sich am Platz, nach dem Landen federt es am Ziel nach`() {
        for ((from, to) in jumps) {
            val p = PetAt("x", from, to, 0, 1_000)
            val before = PetSpots.frame(p, 180); val after = PetSpots.frame(p, 800)
            assertTrue("$from nach $to", before.jump!!.crouch > 0.9f && before.jump!!.air == 0f && after.jump!!.crouch > 0.5f && after.jump!!.air == 0f)
            assertEquals(from.y, before.y - before.lift, 0.1f); assertEquals(to.y, after.y - after.lift, 0.1f)
            for (f in listOf(0f, 1f)) assertEquals("Anfang und Ende sind ein ruhiger Stand", PetJump(), PetSpots.jumpPose(from, to, f).let { it.copy(tilt = it.tilt + 0f) })
        }
    }

    @Test fun `in der Luft streckt es sich, hinauf mit der Nase nach oben, hinunter nach unten`() {
        for ((from, to) in jumps) {
            val poses = (0..100).map { PetSpots.jumpPose(from, to, it / 100f) }
            val up = to.y < from.y
            assertTrue("$from nach $to", poses.maxOf { it.front } > 0.8f && poses.maxOf { it.hind } > 0.8f)
            assertTrue("$from nach $to", if (up) poses.minOf { it.tilt } < -25f && poses.all { it.tilt <= 0f } else poses.maxOf { it.tilt } > 18f && poses.all { it.tilt >= 0f })
            for ((a, b) in (0..1_300 step 16).map { PetSpots.jumpPose(from, to, it / 1_300f) }.zipWithNext())
                assertTrue("kein Ruck: $a $b", abs(a.crouch - b.crouch) < 0.35f && abs(a.air - b.air) < 0.35f && abs(a.front - b.front) < 0.35f && abs(a.hind - b.hind) < 0.35f && abs(a.tilt - b.tilt) < 12f)
        }
    }

    @Test fun `im Sessel sitzt es erst nach dem Sprung ganz`() {
        val up = PetAt("x", RUG_RIGHT, CHAIR, 0, 1_000); val down = PetAt("x", CHAIR, RUG_RIGHT, 0, 1_000)
        assertEquals(listOf(0f, 1f, 1f, 0f, 1f, 0f), listOf(PetSpots.seated(up, 0), PetSpots.seated(up, 1_000), PetSpots.seated(down, 0), PetSpots.seated(down, 1_000),
            PetSpots.seated(PetAt("x", CHAIR), 5), PetSpots.seated(PetAt("x", RUG_MID), 5)))
        assertTrue(PetSpots.seated(up, 500) in 0.3f..0.7f)
    }

    @Test fun `beim Spielen beginnen und enden beide auf ihrem Platz und springen nicht`() {
        for ((l, r) in PetSpots.PLAY_PAIRS) for (isLeft in listOf(true, false)) {
            val me = if (isLeft) l else r
            val play = PetPlay("a", "b", 0, PetSpots.PLAY_MS)
            var last = PetSpots.playFrame(play, isLeft, l, r, 0)
            assertEquals(me.x, last.x, 1f); assertEquals(me.y, last.y, 1f)
            for (now in 16L..PetSpots.PLAY_MS step 16) {
                val f = PetSpots.playFrame(play, isLeft, l, r, now)
                assertTrue("$me bei $now: $last $f", abs(f.x - last.x) < 6f && abs(f.y - last.y) < 6f && abs(f.size - last.size) < 5f)
                last = f
            }
            assertEquals(me.x, last.x, 1f); assertEquals(me.y, last.y, 1f)
        }
    }

    @Test fun `die Haustier-Seite zeigt das gewünschte Tier, sonst das, das euch braucht`() {
        fun pet(id: String, status: String) = de.nicgeon.couplesapp.core.network.PetResponse(id, "cat", 50, 50, null, null, null, status = status, id = id)
        val pets = listOf(pet("a", "OK"), pet("b", "SAD"), pet("c", "HUNGRY"))
        assertEquals("c", shownPet(pets, "c")!!.id)
        assertEquals("b", shownPet(pets, null)!!.id)
        assertEquals("b", shownPet(pets, "weg")!!.id)
        assertEquals("a", shownPet(pets.take(1), null)!!.id)
        assertNull(shownPet(emptyList(), null))
    }
}
