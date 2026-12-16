package com.couplesapp.routes

import com.couplesapp.push.PushDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Meldung bei neuen Fotos in den Erinnerungen (Roadmap „Später bedenken“ von Punkt 5): Lädt jemand Fotos hoch, bekommt die andere Person
 * eine Meldung mit der Anzahl, nie das Foto oder die Bildunterschrift. Fotos kurz nacheinander werden gebündelt ([BATCH]), und zwischen zwei
 * Meldungen derselben Person liegen mindestens [GAP]; was in der Pause dazukommt, sammelt sich für die nächste Meldung.
 */
object PhotoNoticeMath {
    val BATCH: Duration = Duration.ofMinutes(2)
    val GAP: Duration = Duration.ofMinutes(30)

    /** Wann die Meldung einer Runde rausgeht, die mit einem Foto zu [firstUpload] begann: nach [BATCH], aber nicht vor [GAP] nach [lastSent]. */
    fun sendAt(firstUpload: Instant, lastSent: Instant?): Instant {
        val batchEnd = firstUpload.plus(BATCH)
        val gapEnd = lastSent?.plus(GAP) ?: return batchEnd
        return if (gapEnd.isAfter(batchEnd)) gapEnd else batchEnd
    }
}

/**
 * Sammelt die Fotos je hochladender Person und gibt je Runde eine Meldung über [send] (Person, Anzahl). Liegt nur im Speicher: Nach einem
 * Neustart fehlt höchstens die Meldung einer laufenden Runde. [schedule] und [clock] sind für Tests austauschbar.
 */
class PhotoNotices(
    private val clock: () -> Instant = Instant::now,
    private val schedule: (delayMs: Long, block: () -> Unit) -> Unit,
    private val send: (from: UUID, count: Int) -> Unit
) {
    private class Round { @Volatile var count = 0 }

    private val rounds = ConcurrentHashMap<UUID, Round>()
    private val lastSent = ConcurrentHashMap<UUID, Instant>()

    /** Ein Foto von [from] ist angekommen. */
    fun added(from: UUID) {
        val now = clock()
        lastSent.entries.removeIf { it.value.plus(PhotoNoticeMath.GAP).isBefore(now) }
        var started = false
        rounds.compute(from) { _, r -> (r ?: Round().also { started = true }).also { it.count++ } }
        if (!started) return
        val at = PhotoNoticeMath.sendAt(now, lastSent[from])
        schedule(Duration.between(now, at).toMillis().coerceAtLeast(0)) {
            val round = rounds.remove(from) ?: return@schedule
            lastSent[from] = clock()
            send(from, round.count)
        }
    }

    /** Wie viele Runden gerade warten (für Tests). */
    internal fun pending(): Int = rounds.size
}

private val log = LoggerFactory.getLogger("PhotoNotices")
private val noticeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Die eine Instanz des Servers: meldet der anderen Person des Paars, sofern es sie noch gibt. */
val photoNotices = PhotoNotices(
    schedule = { ms, block -> noticeScope.launch { delay(ms); runCatching(block).onFailure { log.warn("Foto-Meldung fehlgeschlagen ({})", it.javaClass.simpleName) } } },
    send = { from, count ->
        findPartnerId(from)?.let { partner -> PushDispatcher.notify(partner, "photo", "action" to "added", "count" to count.toString(), from = from) }
    }
)
