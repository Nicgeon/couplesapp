package de.nicgeon.couplesapp.quarrel

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import java.time.Duration
import java.time.Instant

/**
 * Reine Regeln von „Wenn’s knirscht“ (Roadmap Punkt 26), getestet in `QuarrelLogicTest`. Bewusst ohne Punkte, Streak und Zahlen je Person:
 * nichts davon erscheint im Rückblick, in der Zeitleiste oder einer Statistik.
 */
object QuarrelLogic {
    /** Anfänge zum Versöhnen; der Satz selbst ist ein eigener Text (Entscheidung des Nutzers), diese Sätze helfen nur beim Anfangen. */
    val STARTERS = listOf(
        R.string.quarrel_starter_overreacted, R.string.quarrel_starter_restart, R.string.quarrel_starter_understand, R.string.quarrel_starter_sorry,
        R.string.quarrel_starter_love, R.string.quarrel_starter_together, R.string.quarrel_starter_right
    )

    /** Gefühle für „Sanft anfangen“ (Ich-Botschaft statt Vorwurf); in der Form, die hinter „Ich fühle mich“ passt. */
    val FEELINGS = listOf(
        R.string.quarrel_feel_hurt, R.string.quarrel_feel_left_out, R.string.quarrel_feel_stressed, R.string.quarrel_feel_alone, R.string.quarrel_feel_sad
    )

    /** Die festen Antworten auf einen Satz (Schlüssel wie im Backend). */
    val REPLIES = listOf("yes", "later", "thanks")

    @StringRes
    fun replyLabel(key: String?): Int? = when (key) {
        "yes" -> R.string.quarrel_reply_yes
        "later" -> R.string.quarrel_reply_later
        "thanks" -> R.string.quarrel_reply_thanks
        else -> null
    }

    /** Text wie auf dem Server: Leerraum zusammengezogen, ohne Steuerzeichen. */
    fun clean(raw: String): String = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()

    /** Zeichen (Codepunkte), wie der Server zählt. */
    fun length(raw: String): Int = raw.codePointCount(0, raw.length)

    /** Ein Anfang kommt hinten an den Text (oder steht allein im leeren Feld); ein zweites Tippen nimmt ihn wieder heraus. */
    fun withStarter(current: String, starter: String): String {
        val trimmed = current.trim()
        if (starter.isBlank()) return current
        if (trimmed.contains(starter)) return clean(trimmed.replace(starter, " "))
        return if (trimmed.isEmpty()) starter else "$trimmed $starter"
    }

    fun hasStarter(current: String, starter: String): Boolean = starter.isNotBlank() && current.contains(starter)

    /** Sätze an mich, die noch auf meine Antwort warten (neueste zuerst wie geliefert). */
    fun waiting(o: QuarrelOverview): List<ReconcileNote> = o.notes.filter { !it.mine && it.reply == null }

    private fun instant(s: String?): Instant? = s?.let { runCatching { Instant.parse(it) }.getOrNull() }

    /** Die Auszeit läuft noch. */
    fun running(p: QuarrelPause?, now: Instant = Instant.now()): Boolean = instant(p?.endsAt)?.isAfter(now) == true

    /** Ende der Auszeit, wenn sie noch läuft (für die Erinnerung). */
    fun endOf(p: QuarrelPause?, now: Instant = Instant.now()): Instant? = instant(p?.endsAt)?.takeIf { it.isAfter(now) }

    /** Minuten bis zum Ende, aufgerundet (in der letzten Minute 1); 0, wenn vorbei. */
    fun minutesLeft(p: QuarrelPause?, now: Instant = Instant.now()): Int {
        val end = instant(p?.endsAt) ?: return 0
        val seconds = Duration.between(now, end).seconds
        if (seconds <= 0) return 0
        return ((seconds + 59) / 60).toInt()
    }

    /** Wie viel der Auszeit schon vorbei ist (0 bis 1), für den Ring. */
    fun elapsed(p: QuarrelPause?, now: Instant = Instant.now()): Float {
        val start = instant(p?.startedAt) ?: return 0f
        val end = instant(p?.endsAt) ?: return 0f
        val total = Duration.between(start, end).toMillis().toFloat()
        if (total <= 0f) return 1f
        return (Duration.between(start, now).toMillis() / total).coerceIn(0f, 1f)
    }

    /** Ohne Satzzeichen am Ende und ohne ein vorangestelltes „weil“/„because“ (das steht schon im Satz). */
    internal fun part(raw: String, lead: String? = null): String {
        var s = clean(raw).trimEnd('.', '!', '?', '…', ' ')
        if (lead != null && s.lowercase().startsWith("$lead ")) s = s.substring(lead.length + 1).trimStart()
        return s
    }

    /** Ein Wunsch, der mit „dass“, „wenn“ oder „ob“ beginnt, bekommt im Deutschen ein Komma („Ich wünsche mir, dass …“). */
    internal fun wishNeedsComma(wish: String): Boolean = wish.trimStart().substringBefore(' ').lowercase() in setOf("dass", "wenn", "ob")

    /**
     * Sanft anfangen: aus Gefühl, Grund und Wunsch ein Satz in Ich-Form („Ich fühle mich übergangen, weil … Ich wünsche mir, dass …“).
     * Ohne Gefühl kein erster Satz (der Grund allein wäre wieder ein Vorwurf); leer, wenn noch nichts da ist.
     */
    fun gentleSentence(feeling: String?, because: String, wish: String): String {
        val reason = part(because, t(R.string.quarrel_gentle_because_word).lowercase())
        val w = part(wish)
        val first = when {
            feeling.isNullOrBlank() -> null
            reason.isEmpty() -> t(R.string.quarrel_gentle_feel, feeling)
            else -> t(R.string.quarrel_gentle_feel_because, feeling, reason)
        }
        val second = when {
            w.isEmpty() -> null
            wishNeedsComma(w) -> t(R.string.quarrel_gentle_wish_comma, w)
            else -> t(R.string.quarrel_gentle_wish, w)
        }
        return listOfNotNull(first, second).joinToString(" ")
    }
}
