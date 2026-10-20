package com.couplesapp.db

import com.couplesapp.models.Couples
import com.couplesapp.models.Events
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.PasswordResetTokens
import com.couplesapp.models.Pets
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import com.couplesapp.routes.petTick
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Läuft stündlich: löscht abgelaufene Invite- und Passwort-Reset-Codes,
 * damit die Tabellen nicht unbegrenzt wachsen (abgelaufene Codes sind
 * ohnehin nutzlos, egal ob eingelöst oder nicht), räumt Paar-Datensätze
 * auf, die schon länger getrennt sind, und lässt die Haustier-Werte mit
 * der Zeit sinken, wenn niemand sich kümmert.
 */
object CleanupScheduler {
    private const val COUPLE_RETENTION_DAYS = 30L
    private const val PET_DECAY_PER_HOUR = 4

    private val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "cleanup-expired-codes").apply { isDaemon = true }
    }

    fun start() {
        executor.scheduleWithFixedDelay(
            {
                runCatching { cleanupExpiredCodes() }
                runCatching { decayPetStats() }
                runCatching { com.couplesapp.security.SessionService.cleanup() }
                runCatching { com.couplesapp.security.AuthLimits.sweep() }
                runCatching { tickPets() }
                runCatching { com.couplesapp.routes.dailyTickAll() }
                runCatching { com.couplesapp.routes.weeklyReviewTickAll() }
                runCatching { com.couplesapp.routes.countdownTickAll() }
                runCatching { com.couplesapp.routes.deleteStaleGames() }
            },
            1, 1, TimeUnit.HOURS
        )
    }

    fun stop() {
        executor.shutdown()
    }

    private fun cleanupExpiredCodes() {
        val now = Instant.now()
        val coupleRetentionThreshold = now.minus(COUPLE_RETENTION_DAYS, ChronoUnit.DAYS)
        transaction {
            InviteCodes.deleteWhere { it.run { InviteCodes.expiresAt less now } }
            PasswordResetTokens.deleteWhere { it.run { PasswordResetTokens.expiresAt less now } }
            // dissolvedAt < threshold schließt nicht getrennte Paare (dissolvedAt
            // ist dort null) automatisch aus - SQL-Vergleiche mit NULL sind nie wahr.
            val expiredCouples = Couples.select { Couples.dissolvedAt less coupleRetentionThreshold }.map { it[Couples.id].value }
            if (expiredCouples.isNotEmpty()) {
                Events.deleteWhere { it.run { Events.coupleId inList expiredCouples } }
                com.couplesapp.models.PhotoSources.deleteWhere { it.run { com.couplesapp.models.PhotoSources.coupleId inList expiredCouples } }
                com.couplesapp.models.PhotoSourceProposals.deleteWhere { it.run { com.couplesapp.models.PhotoSourceProposals.coupleId inList expiredCouples } }
                expiredCouples.forEach { com.couplesapp.photos.PhotoFiles.deleteAll(it); com.couplesapp.routes.deleteDailyData(it); com.couplesapp.routes.deleteListData(it); com.couplesapp.routes.deleteCountdownData(it); com.couplesapp.routes.deletePointsData(it); com.couplesapp.routes.deleteGameData(it) }
            }
            Couples.deleteWhere { it.run { Couples.dissolvedAt less coupleRetentionThreshold } }
        }
    }

    /** Hungrig, traurig, weggelaufen: jede Stufe wird einmal gemeldet (siehe petTick). */
    private fun tickPets() {
        val coupleIds = transaction { Pets.selectAll().map { it[Pets.coupleId].value } }
        coupleIds.forEach {
            runCatching { petTick(it) }
            runCatching { com.couplesapp.routes.streakTick(it) }
        }
    }

    /** Einfacher fester Abzug pro Lauf statt Zeitraum-Berechnung - der Job läuft ohnehin zuverlässig stündlich. */
    private fun decayPetStats() {
        transaction {
            Pets.selectAll().forEach { row ->
                val petId = row[Pets.id]
                val newHunger = (row[Pets.hunger] - PET_DECAY_PER_HOUR).coerceAtLeast(0)
                val newHappiness = (row[Pets.happiness] - PET_DECAY_PER_HOUR).coerceAtLeast(0)
                Pets.update({ Pets.id eq petId }) {
                    it[hunger] = newHunger
                    it[happiness] = newHappiness
                }
            }
        }
    }
}
