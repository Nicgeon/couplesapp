package de.nicgeon.couplesapp.gesture

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import java.time.Instant
import java.time.ZoneId

/**
 * Auf Gesten antworten (Roadmap Punkt 27), rein und getestet: was bei belastenden Gefühlen hilft, die festen Antworten auf eine Geste und die
 * Reaktionen auf die Antwort zur Frage des Tages. Alles sind Schlüssel; die Sätze stehen in den Strings.
 */
object GestureLogic {
    /** Was gerade hilft: zuhören, ablenken, anpacken, Ruhe (dieselben Schlüssel wie `GestureMath.HELPS` im Backend). */
    val HELPS = listOf("listen", "distract", "tackle", "rest")
    /** Antworten auf „Erzähl mir davon“ (auf „Brauchst du was?“ die vier Dinge und „Alles gut, danke“). */
    val TELL_ANSWERS = listOf("tonight", "call", "thanks")
    const val FINE = "fine"
    /** „Ich weiß gerade selbst nicht, was ich brauche“ — als Antwort auf „Brauchst du was?“, setzt keine Hilfe an der Lampe. */
    const val UNSURE = "unsure"
    /** Reaktionen auf eine Antwort zur Frage des Tages: „Das wusste ich nicht“, Herz, „Erzähl mehr“. */
    val REACTIONS = listOf("new", "heart", "more")

    /** Nach einem Gefühl aus „Stille“ oder „Anspannung“ fragt die App, was gerade hilft. */
    fun offersHelp(moodId: String?): Boolean = moodFamilyOf(moodId).let { it == MoodFamily.QUIET || it == MoodFamily.TENSION }

    /** Die Antworten, die zu einer Geste passen. */
    fun answersFor(kind: String): List<String> = if (kind == "need") HELPS + listOf(UNSURE, FINE) else TELL_ANSWERS

    fun isHelp(key: String?): Boolean = key in HELPS

    @StringRes fun helpLabel(key: String?): Int? = when (key) {
        "listen" -> R.string.gesture_help_listen
        "distract" -> R.string.gesture_help_distract
        "tackle" -> R.string.gesture_help_tackle
        "rest" -> R.string.gesture_help_rest
        else -> null
    }

    @StringRes fun helpSub(key: String): Int = when (key) {
        "listen" -> R.string.gesture_help_listen_sub
        "distract" -> R.string.gesture_help_distract_sub
        "tackle" -> R.string.gesture_help_tackle_sub
        else -> R.string.gesture_help_rest_sub
    }

    /** „Ruhe hilft“: die kurze Zeile an der Lampe und in der Liste. */
    @StringRes fun helpsLine(key: String?): Int? = when (key) {
        "listen" -> R.string.gesture_helps_listen
        "distract" -> R.string.gesture_helps_distract
        "tackle" -> R.string.gesture_helps_tackle
        "rest" -> R.string.gesture_helps_rest
        else -> null
    }

    /** Text einer Antwort auf eine Geste (die vier Hilfen, „Alles gut, danke“, „Heute Abend“, „Ruf mich kurz an“, „Danke“). */
    @StringRes fun answerLabel(key: String?): Int? = helpLabel(key) ?: when (key) {
        FINE -> R.string.gesture_answer_fine
        UNSURE -> R.string.gesture_answer_unsure
        "tonight" -> R.string.gesture_answer_tonight
        "call" -> R.string.gesture_answer_call
        "thanks" -> R.string.gesture_answer_thanks
        else -> null
    }

    /** Die Geste als Zitat („Brauchst du was?“, „Erzähl mir davon.“). */
    @StringRes fun kindQuote(kind: String): Int = if (kind == "need") R.string.gesture_quote_need else R.string.gesture_quote_tell

    @StringRes fun reactionLabel(key: String?): Int? = when (key) {
        "new" -> R.string.gesture_reaction_new
        "heart" -> R.string.gesture_reaction_heart
        "more" -> R.string.gesture_reaction_more
        else -> null
    }

    /** Ein zweiter Tipp auf dieselbe Reaktion nimmt sie zurück, ein Tipp auf eine andere ersetzt sie. */
    fun toggledReaction(current: String?, tapped: String): String? = if (current == tapped) null else tapped

    /** Die Geste, die oben auf der Startseite auf meine Antwort wartet (null, wenn keine oder eine unbekannte Art). */
    fun waiting(o: GesturesOverview?): GestureDto? = o?.toMe?.takeIf { it.answer == null && (it.kind == "need" || it.kind == "tell") }

    /** Seit wann die Stimmung gilt: heute nur die Uhrzeit, sonst Tag und Uhrzeit (Formatierung in der Oberfläche). */
    fun sameDay(iso: String?, now: Instant, zone: ZoneId): Boolean = runCatching {
        Instant.parse(iso).atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
    }.getOrDefault(false)
}
