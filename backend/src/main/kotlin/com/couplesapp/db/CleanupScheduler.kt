package com.couplesapp.db

import com.couplesapp.models.Couples
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.PasswordResetTokens
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Löscht abgelaufene Invite- und Passwort-Reset-Codes periodisch, damit die
 * Tabellen nicht unbegrenzt wachsen. Abgelaufene Codes sind ohnehin nutzlos,
 * egal ob sie eingelöst wurden oder nicht. Räumt außerdem Paar-Datensätze
 * auf, die schon länger getrennt sind.
 */
object CleanupScheduler {
    private const val COUPLE_RETENTION_DAYS = 30L

    private val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "cleanup-expired-codes").apply { isDaemon = true }
    }

    fun start() {
        executor.scheduleWithFixedDelay(
            { runCatching { cleanupExpiredCodes() } },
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
            Couples.deleteWhere { it.run { Couples.dissolvedAt less coupleRetentionThreshold } }
        }
    }
}
