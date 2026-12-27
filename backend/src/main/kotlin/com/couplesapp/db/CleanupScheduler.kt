package com.couplesapp.db

import com.couplesapp.models.Couples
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

    /** Eine stündliche Arbeit: Kurzname (für `debug tick --only …`), Name fürs Log und was sie tut. */
    internal class Job(val key: String, val name: String, val block: () -> Unit)

    /** Alle stündlichen Arbeiten in ihrer Reihenfolge; dieselbe Liste nutzt das Debug-Werkzeug (`debug tick`). */
    internal val JOBS: List<Job> = listOf(
        Job("codes", "Codes und getrennte Paare aufräumen") { cleanupExpiredCodes() },
        Job("events", "Alte Ereignisse kürzen") { com.couplesapp.routes.pruneEvents() },
        Job("decay", "Haustier-Werte senken") { decayPetStats() },
        Job("sessions", "Sitzungen aufräumen") { com.couplesapp.security.SessionService.cleanup() },
        Job("limits", "Begrenzungen aufräumen") { com.couplesapp.security.AuthLimits.sweep() },
        Job("pets", "Haustier und Streak melden") { tickPets() },
        Job("daily", "Frage des Tages") { com.couplesapp.routes.dailyTickAll() },
        Job("review", "Wochenrückblick") { com.couplesapp.routes.weeklyReviewTickAll() },
        Job("countdowns", "Countdowns") { com.couplesapp.routes.countdownTickAll() },
        Job("games", "Alte Spiele aufräumen") { com.couplesapp.routes.deleteStaleGames() },
        Job("stories", "Abgelaufene Video-Stories löschen") { com.couplesapp.routes.expireStories() },
        Job("pauses", "Abgelaufene Auszeiten vergessen") { com.couplesapp.routes.sweepQuarrelPauses() },
        Job("offline", "Abgelaufene Offline-Zeiten abschließen") { com.couplesapp.routes.finishDueOffline() }
    )

    /** Führt die Arbeiten einmal aus ([keys] null = alle); gibt die Namen der ausgeführten zurück. */
    internal fun runOnce(keys: Set<String>? = null): List<String> =
        JOBS.filter { keys == null || it.key in keys }.map { job(it.name, it.block); it.name }

    fun start() {
        executor.scheduleWithFixedDelay({ runOnce() }, 1, 1, TimeUnit.HOURS)
    }

    fun stop() {
        executor.shutdown()
    }

    private val log = org.slf4j.LoggerFactory.getLogger(CleanupScheduler::class.java)

    /**
     * Eine stündliche Arbeit, deren Fehler die anderen nicht aufhält und trotzdem im Log stehen (früher blieb ein dauerhaft scheiterndes Aufräumen
     * unbemerkt). Nur Art und kurze Meldung des Fehlers, nie Inhalte.
     */
    private fun job(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            log.warn("Stündliche Arbeit „{}“ ist fehlgeschlagen ({}): {}", name, e.javaClass.simpleName, e.message?.lineSequence()?.firstOrNull()?.take(200))
        }
    }

    internal fun cleanupExpiredCodes() {
        val now = Instant.now()
        val coupleRetentionThreshold = now.minus(COUPLE_RETENTION_DAYS, ChronoUnit.DAYS)
        transaction {
            InviteCodes.deleteWhere { it.run { InviteCodes.expiresAt less now } }
            PasswordResetTokens.deleteWhere { it.run { PasswordResetTokens.expiresAt less now } }
            // dissolvedAt < threshold schließt nicht getrennte Paare (dissolvedAt
            // ist dort null) automatisch aus - SQL-Vergleiche mit NULL sind nie wahr.
            val expiredCouples = Couples.select { Couples.dissolvedAt less coupleRetentionThreshold }.map { it[Couples.id].value }
            // Alles, was am getrennten Paar hing (auch Haustier und eigene Quizze), dieselbe Stelle wie bei der Kontolöschung
            expiredCouples.forEach { com.couplesapp.routes.deleteCoupleData(it) }
            Couples.deleteWhere { it.run { Couples.dissolvedAt less coupleRetentionThreshold } }
        }
    }

    /** Hungrig, traurig, weggelaufen: jede Stufe wird einmal gemeldet (siehe petTick). Nur für verbundene Paare: Wer sich getrennt hat, bekommt keine Meldungen mehr. */
    private fun tickPets() {
        val active = com.couplesapp.routes.activeCoupleIds()
        val coupleIds = transaction { Pets.selectAll().map { it[Pets.coupleId].value } }.distinct().filter { it in active }
        coupleIds.forEach {
            runCatching { petTick(it) }
            runCatching { com.couplesapp.routes.streakTick(it) }
        }
    }

    /** Einfacher fester Abzug pro Lauf statt Zeitraum-Berechnung - der Job läuft ohnehin zuverlässig stündlich. */
    private fun decayPetStats() {
        val active = com.couplesapp.routes.activeCoupleIds()
        transaction {
            Pets.selectAll().filter { it[Pets.coupleId].value in active }.forEach { row ->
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
