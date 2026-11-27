package de.nicgeon.couplesapp.talk

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Wo ein Wochengespräch steht: noch nicht offen, ich schreibe, ich warte auf die andere Person, beide Briefe offen, vorbei. */
enum class TalkStage { SOON, WRITE, WAITING, OPEN, CLOSED }

/** Was ich gerade schreibe: immer drei Zeilen für die Dinge, die ich geschätzt habe (leere zählen nicht). */
data class TalkDraft(val thanks: List<String> = listOf("", "", ""), val wentWell: String = "", val wish: String = "", val date: String = "") {
    fun withThanks(i: Int, text: String): TalkDraft = copy(thanks = thanks.toMutableList().also { it[i] = text })
}

/** Reine Regeln und Texte des Wochengesprächs (getestet in `TalkLogicTest`). */
object TalkLogic {
    fun stage(t: WeekTalk, now: Instant = Instant.now()): TalkStage = when {
        t.mineSealed && t.partnerSealed -> TalkStage.OPEN
        t.open && t.mineSealed -> TalkStage.WAITING
        t.open -> TalkStage.WRITE
        runCatching { now < Instant.parse(t.opensAt) }.getOrDefault(false) -> TalkStage.SOON
        else -> TalkStage.CLOSED
    }

    /** Für die Heute-Karte: die andere Person hat versiegelt, ich noch nicht, und es ist offen. Sonst wird nie nachgehakt. */
    fun partnerWaiting(t: WeekTalk?): Boolean = t != null && t.open && t.partnerSealed && !t.mineSealed

    /** Story und Brief zeigen den Einstieg, solange man schreiben kann, und danach, wenn beide Briefe offen sind. */
    fun showEntry(t: WeekTalk?): Boolean = t != null && (t.open || (t.mineSealed && t.partnerSealed))

    /** Die Zeile unter „Euer Wochengespräch“. */
    fun entrySub(t: WeekTalk, partnerName: String): String = when (stage(t)) {
        TalkStage.OPEN -> t(R.string.talk_card_open)
        TalkStage.WAITING -> t(R.string.talk_card_sealed)
        else -> if (t.partnerSealed) t(R.string.talk_card_minutes) + " · " + t(R.string.talk_card_partner_done, partnerName) else t(R.string.talk_card_minutes)
    }

    /** Der Knopf des Einstiegs: beginnen, weiterschreiben, ansehen (versiegelt) oder die offenen Briefe lesen. */
    @StringRes fun entryButton(t: WeekTalk): Int = when (stage(t)) {
        TalkStage.OPEN -> R.string.talk_read
        TalkStage.WAITING -> R.string.talk_view
        else -> if (hasText(t.mine)) R.string.talk_continue else R.string.talk_start
    }

    fun hasText(a: TalkAnswers?): Boolean = a != null && (a.thanks.any { it.isNotBlank() } || a.wentWell.isNotBlank() || a.wish.isNotBlank() || a.date.isNotBlank())

    fun draftOf(a: TalkAnswers?): TalkDraft =
        if (a == null) TalkDraft() else TalkDraft((a.thanks + listOf("", "", "")).take(3), a.wentWell, a.wish, a.date)

    /** Wie der Server bereinigt: Leerraum zusammengefasst, Steuerzeichen raus, Rand weg (so löst ein bereinigter Stand kein neues Speichern aus). */
    fun norm(s: String): String = s.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()

    fun request(week: String, d: TalkDraft, seal: Boolean) =
        WeekTalkRequest(week, d.thanks.map(::norm).filter { it.isNotEmpty() }, norm(d.wentWell), norm(d.wish), norm(d.date), seal)

    /** Versiegeln geht erst mit mindestens einem Ding, das ich geschätzt habe. */
    fun canSeal(d: TalkDraft): Boolean = d.thanks.any { it.isNotBlank() }

    /** Ob sich der Entwurf vom gespeicherten Stand unterscheidet (Leerraum am Rand zählt nicht). */
    fun changed(d: TalkDraft, saved: TalkAnswers?): Boolean = request("", d, false).let { r ->
        val s = saved ?: TalkAnswers()
        r.thanks != s.thanks || r.wentWell != s.wentWell || r.wish != s.wish || r.date != s.date
    }

    /** Wie viele Dinge ihr euch zusammen gesagt habt (für den Brief). */
    fun thanksCount(t: WeekTalk): Int = t.mine?.thanks.orEmpty().size + t.partner?.thanks.orEmpty().size

    /** Die Date-Pläne beider (der der anderen Person zuerst), ohne leere und doppelte. */
    fun dates(t: WeekTalk): List<String> = listOfNotNull(t.partner?.date, t.mine?.date).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /** „Woche vom 23. bis 29. November“ / „Week of November 23 – 29“ (über Monats- und Jahresgrenzen mit Monat bzw. Jahr). */
    fun weekLine(week: String, locale: Locale = AppLocale.locale()): String {
        val start = runCatching { LocalDate.parse(week) }.getOrNull() ?: return week
        val end = start.plusDays(6)
        val de = locale.language == "de"
        val sameMonth = start.month == end.month
        val sameYear = start.year == end.year
        val from = DateTimeFormatter.ofPattern(
            when {
                de && sameMonth -> "d."
                de && sameYear -> "d. MMMM"
                de -> "d. MMMM yyyy"
                sameYear -> "MMMM d"
                else -> "MMMM d, yyyy"
            }, locale
        ).format(start)
        val to = DateTimeFormatter.ofPattern(if (de) "d. MMMM" else if (sameMonth) "d" else "MMMM d", locale).format(end)
        return t(R.string.talk_week_range, from, to)
    }

    /** Wie viele Zeichen noch gehen; null, solange es mehr als [warnAt] sind (dann zeigt das Feld nichts). */
    fun charsLeft(text: String, max: Int, warnAt: Int = 20): Int? {
        val left = max - text.codePointCount(0, text.length)
        return if (left <= warnAt) left.coerceAtLeast(0) else null
    }

    /** Kürzt eine Eingabe auf [max] Zeichen (Emoji zählen als ein Zeichen, wie auf dem Server). */
    fun clip(text: String, max: Int): String =
        if (text.codePointCount(0, text.length) <= max) text else text.substring(0, text.offsetByCodePoints(0, max))
}
