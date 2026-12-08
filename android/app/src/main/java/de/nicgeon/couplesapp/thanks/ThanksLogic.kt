package de.nicgeon.couplesapp.thanks

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.dreams.DreamsLogic
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.random.Random

/** Reine Regeln und Texte des Dankbarkeitsglases (getestet in `ThanksLogicTest`). Nie gezählt: keine Zahl je Person. */
object ThanksLogic {
    val COLORS = listOf("honey", "rose", "sage", "sky", "lilac")

    /** Anfänge, wenn einem keiner einfällt; ein Tipp schreibt sie ins Feld. */
    val IDEAS = listOf(R.string.thanks_idea_1, R.string.thanks_idea_2, R.string.thanks_idea_3)

    /** Zettel an mich, die ich noch nicht aufgefaltet habe (neueste zuerst). */
    fun unreadForMe(o: ThanksOverview?): List<ThanksNote> = o?.notes.orEmpty().filter { !it.mine && !it.read }

    /** „Aus dem Glas“: was beide lesen können, also eigene und aufgefaltete (neueste zuerst). */
    fun inJar(o: ThanksOverview): List<ThanksNote> = o.notes.filter { it.mine || it.read }

    /** Zurücknehmen geht beim eigenen Zettel, solange er noch nicht aufgefaltet ist. */
    fun canWithdraw(n: ThanksNote): Boolean = n.mine && !n.read

    fun canWrite(o: ThanksOverview): Boolean = o.writtenToday < o.perDay

    /** „Einen Zettel ziehen“ gibt es, sobald zwei Zettel zum Wiederlesen im Glas liegen. */
    fun canDraw(o: ThanksOverview): Boolean = inJar(o).size >= 2

    /**
     * Ein Zettel zum Wiederlesen, zufällig: am liebsten einer, der älter ist als [minAgeDays] Tage, sonst irgendeiner aus dem Glas; nie zweimal
     * derselbe hintereinander ([exclude]), solange es einen anderen gibt.
     */
    fun draw(notes: List<ThanksNote>, now: Instant, random: Random, exclude: String? = null, minAgeDays: Long = 30): ThanksNote? {
        val pool = notes.filter { it.mine || it.read }
        if (pool.isEmpty()) return null
        val others = pool.filter { it.id != exclude }.ifEmpty { pool }
        val old = others.filter { n -> runCatching { Duration.between(Instant.parse(n.createdAt), now).toDays() >= minAgeDays }.getOrDefault(false) }
        val from = old.ifEmpty { others }
        return from[random.nextInt(from.size)]
    }

    /** Wie viele Zettel das Glas zeigt: so viele, wie darin liegen, aber höchstens [max] (eine Zahl steht nirgends). */
    fun papers(o: ThanksOverview, max: Int = 14): Int = o.notes.size.coerceAtMost(max)

    /** Wann ein Zettel kam: „heute“, „gestern“, der Wochentag in der letzten Woche, sonst das Datum. */
    fun dayLabel(createdAt: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(), locale: Locale = AppLocale.locale()): String {
        val day = runCatching { Instant.parse(createdAt).atZone(zone).toLocalDate() }.getOrNull() ?: return ""
        val today = now.atZone(zone).toLocalDate()
        return dayOf(day, today, locale)
    }

    fun dayOf(day: LocalDate, today: LocalDate, locale: Locale = AppLocale.locale()): String = when (val d = ChronoUnit.DAYS.between(day, today)) {
        0L -> t(R.string.wishes_day_today)
        1L -> t(R.string.wishes_day_yesterday)
        in 2L..6L -> day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
        else -> DreamsLogic.shortDate(day, today, locale)
    }

    /** Ein Anfang zum Weiterschreiben: „Danke, dass du …“ wird zu „Danke, dass du “ (ohne die Auslassungspunkte, mit Leerzeichen dahinter). */
    fun ideaStart(idea: String): String = idea.trimEnd().removeSuffix("…").removeSuffix("...").trimEnd() + " "

    /** Der kurze Wochentag eines Tages (`2026-12-08`): „Di.“ / „Tue“; leer, wenn der Tag nicht lesbar ist. */
    fun weekDay(day: String, locale: Locale = AppLocale.locale()): String =
        runCatching { LocalDate.parse(day).dayOfWeek.getDisplayName(TextStyle.SHORT, locale) }.getOrDefault("")

    /** „von Ben“ / „von dir“. */
    fun fromLine(mine: Boolean, partnerName: String): String = if (mine) t(R.string.thanks_from_me) else t(R.string.thanks_from, partnerName)
}
