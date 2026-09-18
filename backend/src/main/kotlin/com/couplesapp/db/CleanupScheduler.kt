package com.couplesapp.db

import com.couplesapp.models.InviteCodes
import com.couplesapp.models.PasswordResetTokens
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Löscht abgelaufene Invite- und Passwort-Reset-Codes periodisch, damit die
 * Tabellen nicht unbegrenzt wachsen. Abgelaufene Codes sind ohnehin nutzlos,
 * egal ob sie eingelöst wurden oder nicht.
 */
object CleanupScheduler {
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
        transaction {
            InviteCodes.deleteWhere { it.run { InviteCodes.expiresAt less now } }
            PasswordResetTokens.deleteWhere { it.run { PasswordResetTokens.expiresAt less now } }
        }
    }
}
