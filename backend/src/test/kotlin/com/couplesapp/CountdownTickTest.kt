package com.couplesapp

import com.couplesapp.db.DatabaseFactory
import com.couplesapp.models.CoupleMembers
import com.couplesapp.models.Countdowns
import com.couplesapp.models.Couples
import com.couplesapp.models.PushSubscriptions
import com.couplesapp.models.Users
import com.couplesapp.push.PushDispatcher
import com.couplesapp.push.PushTarget
import com.couplesapp.push.PushTransport
import com.couplesapp.push.SendResult
import com.couplesapp.routes.CountdownMath
import com.couplesapp.routes.countdownTickAll
import com.couplesapp.routes.deleteCountdownData
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.Assume.assumeTrue
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Der stündliche Countdown-Tick gegen eine echte Postgres-Datenbank: Jahrestag wird angelegt, jede Meldung kommt je Termin und Datum genau einmal,
 * vor 9 Uhr kommt nichts, die Nutzlast enthält nie den Namen. Läuft nur mit `COUNTDOWN_DB_TEST=1` und den üblichen `DB_URL`, `DB_USER`, `DB_PASSWORD`.
 */
class CountdownTickTest {
    private class Capture : PushTransport {
        val sent = CopyOnWriteArrayList<Pair<String, String>>()
        override fun send(target: PushTarget, payload: String): SendResult { sent += target.target to payload; return SendResult.Delivered }
    }

    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(day: LocalDate, hour: Int) = ZonedDateTime.of(day, LocalTime.of(hour, 0), zone)

    private fun waitFor(cap: Capture, count: Int) {
        val end = System.currentTimeMillis() + 5000
        while (cap.sent.size < count && System.currentTimeMillis() < end) Thread.sleep(25)
    }

    @Test fun `Tick meldet Jahrestag und eigene Countdowns genau einmal und ohne Namen`() {
        assumeTrue("Nur mit Test-Datenbank (COUNTDOWN_DB_TEST=1)", System.getenv("COUNTDOWN_DB_TEST") == "1")
        DatabaseFactory.init()
        val capture = Capture()
        PushDispatcher.unifiedPush = capture
        val tag = UUID.randomUUID().toString().take(8)
        val today = LocalDate.of(2026, 10, 14)

        val (a, b, couple) = transaction {
            val ua = Users.insert { it[email] = "tick-a-$tag@test.invalid"; it[passwordHash] = "x" }[Users.id].value
            val ub = Users.insert { it[email] = "tick-b-$tag@test.invalid"; it[passwordHash] = "x" }[Users.id].value
            // Jahrestag in 7 Tagen, der dritte
            val c = Couples.insert { it[userAId] = ua; it[userBId] = ub; it[anniversaryDate] = today.plusDays(7).minusYears(3) }[Couples.id].value
            CoupleMembers.insert { it[userId] = ua; it[coupleId] = c }
            CoupleMembers.insert { it[userId] = ub; it[coupleId] = c }
            PushSubscriptions.insert { it[userId] = ua; it[deviceId] = "t"; it[type] = "unifiedpush"; it[target] = "https://push.example.invalid/a-$tag" }
            PushSubscriptions.insert { it[userId] = ub; it[deviceId] = "t"; it[type] = "unifiedpush"; it[target] = "https://push.example.invalid/b-$tag" }
            Triple(ua, ub, c)
        }
        try {
            // vor 9 Uhr: nichts
            countdownTickAll(at(today, 8))
            Thread.sleep(300)
            assertEquals(0, capture.sent.size, "vor 9 Uhr keine Meldung")

            // sieben Tage vorher: „d7“ für den Jahrestag an beide, mit Art und Jahren, aber ohne Namen
            countdownTickAll(at(today, 10))
            waitFor(capture, 2)
            assertEquals(2, capture.sent.size)
            assertEquals(setOf("https://push.example.invalid/a-$tag", "https://push.example.invalid/b-$tag"), capture.sent.map { it.first }.toSet())
            val p = capture.sent.first().second
            assertTrue("\"type\":\"countdown\"" in p && "\"action\":\"d7\"" in p && "\"kind\":\"anniversary\"" in p && "\"years\":\"3\"" in p, p)
            assertFalse("title" in p, "keine Inhalte in der Meldung")

            // dieselbe Stunde noch einmal: keine zweite Meldung
            countdownTickAll(at(today, 11))
            Thread.sleep(400)
            assertEquals(2, capture.sent.size, "Meldung kommt nur einmal")

            // ein eigener Countdown für morgen mit „1 Tag vorher“: nur er meldet, der Jahrestag (nur 7/30 Tage) nicht
            transaction {
                Countdowns.insert {
                    it[coupleId] = couple; it[kind] = "custom"; it[title] = "Geheimer Name"; it[eventDate] = today.plusDays(1)
                    it[icon] = "plane"; it[yearly] = false; it[remind] = CountdownMath.BIT_DAY; it[createdBy] = a
                }
            }
            countdownTickAll(at(today, 12))
            waitFor(capture, 4)
            assertEquals(4, capture.sent.size)
            val custom = capture.sent.last().second
            assertTrue("\"action\":\"d1\"" in custom && "\"kind\"" !in custom && "\"years\"" !in custom, custom)
            assertFalse("Geheimer Name" in custom, "der Name steht nie in der Meldung")

            // am Tag des Jahrestags: „d0“ mit dem dritten Jahr
            val day = today.plusDays(7)
            countdownTickAll(at(day, 9))
            waitFor(capture, 6)
            assertEquals(6, capture.sent.size)
            assertTrue("\"action\":\"d0\"" in capture.sent.last().second && "\"years\":\"3\"" in capture.sent.last().second, capture.sent.last().second)
            val keys = transaction { Countdowns.select { Countdowns.coupleId eq couple }.map { it[Countdowns.kind] to it[Countdowns.notifiedKey] } }.toMap()
            assertEquals("${day}/d0", keys["anniversary"])
        } finally {
            transaction {
                deleteCountdownData(couple)
                PushSubscriptions.deleteWhere { it.run { userId inList listOf(a, b) } }
                CoupleMembers.deleteWhere { it.run { coupleId eq couple } }
                Couples.deleteWhere { it.run { Couples.id eq couple } }
                Users.deleteWhere { it.run { Users.id inList listOf(a, b) } }
            }
        }
    }
}
