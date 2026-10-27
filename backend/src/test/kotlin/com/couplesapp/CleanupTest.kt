package com.couplesapp

import com.couplesapp.db.CleanupScheduler
import com.couplesapp.db.DatabaseFactory
import com.couplesapp.models.CoupleMembers
import com.couplesapp.models.Couples
import com.couplesapp.models.Events
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.Pets
import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import com.couplesapp.models.Users
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.Assume.assumeTrue
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Das stündliche Aufräumen gegen eine echte Postgres-Datenbank: Ein Paar, das länger als die Aufbewahrungsfrist getrennt ist, verschwindet samt Haustier
 * und eigenen Quizzen (beide hängen per Fremdschlüssel am Paar; blieben sie stehen, scheiterte das Löschen des Paars, und mit ihm das ganze Aufräumen,
 * auch das der abgelaufenen Codes). Ein verbundenes Paar bleibt unberührt. Läuft nur mit `COUNTDOWN_DB_TEST=1` und den üblichen `DB_URL`, `DB_USER`, `DB_PASSWORD`.
 */
class CleanupTest {
    private class Pair(val a: UUID, val b: UUID, val couple: UUID)

    private fun makeCouple(tag: String, dissolvedDaysAgo: Long?): Pair = transaction {
        val a = Users.insert { it[email] = "cl-a-$tag@test.invalid"; it[passwordHash] = "x" }[Users.id].value
        val b = Users.insert { it[email] = "cl-b-$tag@test.invalid"; it[passwordHash] = "x" }[Users.id].value
        val c = Couples.insert {
            it[userAId] = a; it[userBId] = b
            if (dissolvedDaysAgo != null) it[dissolvedAt] = Instant.now().minus(dissolvedDaysAgo, ChronoUnit.DAYS)
        }[Couples.id].value
        // Aufgelöste Paare haben keine Mitglieder mehr (siehe /pairing/unpair)
        if (dissolvedDaysAgo == null) {
            CoupleMembers.insert { it[userId] = a; it[coupleId] = c }
            CoupleMembers.insert { it[userId] = b; it[coupleId] = c }
        }
        Pets.insert { it[coupleId] = c }
        Events.insert { it[coupleId] = c; it[kind] = "touch" }
        val pack = QuizPacks.insert { it[title] = "Unser Quiz"; it[coupleId] = c }[QuizPacks.id].value
        val question = QuizQuestions.insert { it[packId] = pack; it[type] = "MULTIPLE_CHOICE"; it[prompt] = "Frage?"; it[optionsJson] = "[\"a\",\"b\"]" }[QuizQuestions.id].value
        QuizAnswers.insert { it[questionId] = question; it[userId] = a; it[selectedOptionIndex] = 0 }
        Pair(a, b, c)
    }

    private fun exists(couple: UUID) = transaction { !Couples.select { Couples.id eq couple }.empty() }
    private fun hasPet(couple: UUID) = transaction { !Pets.select { Pets.coupleId eq couple }.empty() }
    private fun hasPack(couple: UUID) = transaction { !QuizPacks.select { QuizPacks.coupleId eq couple }.empty() }

    @Test fun `Getrennte Paare verschwinden nach der Frist samt Haustier und Quiz, verbundene bleiben`() {
        assumeTrue("Nur mit Test-Datenbank (COUNTDOWN_DB_TEST=1)", System.getenv("COUNTDOWN_DB_TEST") == "1")
        DatabaseFactory.init()
        val tag = UUID.randomUUID().toString().take(8)
        val old = makeCouple("old-$tag", dissolvedDaysAgo = 40)
        val recent = makeCouple("new-$tag", dissolvedDaysAgo = 5)
        val active = makeCouple("act-$tag", dissolvedDaysAgo = null)
        // Ein abgelaufener Code im selben Lauf: Er darf nicht am Fehler eines anderen Teils hängen bleiben
        val expiredCode = "T" + tag.uppercase().take(5)
        transaction { InviteCodes.insert { it[code] = expiredCode; it[userId] = active.a; it[expiresAt] = Instant.now().minusSeconds(60) } }

        CleanupScheduler.cleanupExpiredCodes()

        assertTrue(!exists(old.couple), "das lange getrennte Paar ist weg")
        assertTrue(!hasPet(old.couple) && !hasPack(old.couple), "Haustier und eigenes Quiz sind mit weg")
        assertTrue(exists(recent.couple) && hasPet(recent.couple) && hasPack(recent.couple), "ein erst kurz getrenntes Paar bleibt in der Aufbewahrungsfrist")
        assertTrue(exists(active.couple) && hasPet(active.couple) && hasPack(active.couple), "ein verbundenes Paar bleibt unberührt")
        assertEquals(0, transaction { InviteCodes.select { InviteCodes.code eq expiredCode }.count() }.toInt(), "der abgelaufene Code ist weg")
    }
}
