package com.couplesapp.security

import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * Einfache Begrenzung im Speicher (eine Instanz des Backends): höchstens [max] Ereignisse je Schlüssel im Zeitfenster.
 * Nach einem Neustart beginnt sie von vorn; das reicht gegen Durchprobieren, ersetzt aber keine Firewall.
 */
class RateLimiter(private val max: Int, private val window: Duration, private val clock: () -> Long = System::currentTimeMillis) {
    private val events = ConcurrentHashMap<String, ArrayDeque<Long>>()

    init { all.add(this) }

    companion object {
        /** Alle Begrenzungen, damit der Aufräumer auch die in den Routen (je Adresse, Upload, Antworten) erreicht. */
        val all = java.util.concurrent.CopyOnWriteArrayList<RateLimiter>()
    }

    private fun prune(queue: ArrayDeque<Long>, now: Long) {
        val cutoff = now - window.toMillis()
        while (queue.isNotEmpty() && queue.first() <= cutoff) queue.removeFirst()
    }

    /** Zählt ein Ereignis. Gibt null zurück, wenn es noch erlaubt ist, sonst die Sekunden bis es wieder geht. */
    fun hit(key: String): Long? {
        val now = clock()
        val queue = events.computeIfAbsent(key) { ArrayDeque() }
        synchronized(queue) {
            prune(queue, now)
            if (queue.size >= max) return ((queue.first() + window.toMillis() - now + 999) / 1000).coerceAtLeast(1)
            queue.addLast(now)
            return null
        }
    }

    /** Wie viele Sekunden noch gesperrt, ohne ein Ereignis zu zählen; null = frei. */
    fun blockedFor(key: String): Long? {
        val now = clock()
        val queue = events[key] ?: return null
        synchronized(queue) {
            prune(queue, now)
            return if (queue.size >= max) ((queue.first() + window.toMillis() - now + 999) / 1000).coerceAtLeast(1) else null
        }
    }

    fun reset(key: String) { events.remove(key) }

    /** Entfernt leere Schlüssel, damit die Map nicht unbegrenzt wächst. */
    fun sweep() {
        val now = clock()
        events.entries.removeIf { (_, queue) -> synchronized(queue) { prune(queue, now); queue.isEmpty() } }
    }
}

/** Die Begrenzungen der Anmelde-Endpunkte an einer Stelle. */
object AuthLimits {
    /** Fehlgeschlagene Anmeldungen je E-Mail: danach 15 Minuten Pause (auch bei richtigem Passwort). */
    val loginFailuresPerEmail = RateLimiter(8, Duration.ofMinutes(15))
    val loginPerIp = RateLimiter(30, Duration.ofMinutes(10))
    val registerPerIp = RateLimiter(10, Duration.ofHours(1))
    /**
     * Registrierungen mit einer schon vergebenen Adresse (die Antwort 409 verrät, dass es ein Konto gibt): wenige je Adresse und Stunde und insgesamt,
     * damit sich daran nicht durchzählen lässt, wer hier ein Konto hat. Danach kommt dieselbe Antwort wie bei zu vielen Versuchen (429).
     */
    val registerConflictsPerIp = RateLimiter(3, Duration.ofHours(1))
    val registerConflictsTotal = RateLimiter(60, Duration.ofHours(1))
    val forgotPerIp = RateLimiter(10, Duration.ofHours(1))
    val forgotPerEmail = RateLimiter(3, Duration.ofHours(1))
    val resetPerIp = RateLimiter(20, Duration.ofHours(1))
    /** Falsche Reset-Codes je E-Mail; danach werden die offenen Codes ungültig. */
    val resetFailuresPerEmail = RateLimiter(5, Duration.ofMinutes(15))
    val refreshPerIp = RateLimiter(120, Duration.ofMinutes(10))
    val passwordChangeFailures = RateLimiter(8, Duration.ofMinutes(15))
    /** Falsche Einladungscodes je Nutzer: verhindert das Durchprobieren der Codes. */
    val joinFailures = RateLimiter(8, Duration.ofMinutes(30))

    fun sweep() = RateLimiter.all.forEach { it.sweep() }
}
