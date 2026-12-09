package de.nicgeon.couplesapp.goodnews

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.theme.MoodFamily
import de.nicgeon.couplesapp.core.theme.moodFamilyOf
import de.nicgeon.couplesapp.mood.knownMoodLabel
import de.nicgeon.couplesapp.thanks.ThanksLogic
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Reine Regeln der guten Nachrichten (Roadmap Punkt 25), getestet in `GoodNewsLogicTest`. */
object GoodNewsLogic {
    /** Anfänge beim Schreiben, wenn einem keiner einfällt. */
    val STARTERS = listOf(R.string.goodnews_starter_guess, R.string.goodnews_starter_finally, R.string.goodnews_starter_imagine)

    /** Antwort-Anstöße, die nachfragen statt nur zu nicken (aktiv-konstruktiv antworten). */
    val PROMPTS = listOf(R.string.goodnews_prompt_felt, R.string.goodnews_prompt_celebrate, R.string.goodnews_prompt_all, R.string.goodnews_prompt_hardest)

    /** Das Stimmungsblatt bietet „Freu dich mit mir!“ nur nach einem Gefühl aus dem Bereich Freude an. */
    fun offersAfterMood(mood: String?): Boolean = moodFamilyOf(mood) == MoodFamily.JOY

    /** Ein Anfang zum Weiterschreiben (ohne Auslassungspunkte, mit Leerzeichen dahinter); ersetzt das Feld nur, wenn es leer ist. */
    fun withStarter(current: String, starter: String): String =
        if (current.isBlank()) ThanksLogic.ideaStart(starter) else current

    /**
     * Ein Anstoß kommt an den Anfang der Antwort: Er ersetzt einen schon gesetzten Anstoß aus [prompts] und lässt den eigenen Text dahinter stehen.
     * Ein zweites Tippen auf denselben Anstoß nimmt ihn wieder heraus.
     */
    fun withPrompt(current: String, prompt: String, prompts: List<String>): String {
        val trimmed = current.trimStart()
        val existing = prompts.firstOrNull { trimmed.startsWith(it) }
        val rest = existing?.let { trimmed.removePrefix(it).trimStart() } ?: trimmed
        if (existing == prompt) return rest
        return if (rest.isEmpty()) "$prompt " else "$prompt $rest"
    }

    /** Der Anstoß, mit dem die Antwort gerade beginnt (für die Markierung des Chips); null ohne. */
    fun activePrompt(current: String, prompts: List<String>): String? = prompts.firstOrNull { current.trimStart().startsWith(it) }

    /** Text wie auf dem Server: Leerraum zusammengezogen, ohne Steuerzeichen; zählt Zeichen (Codepunkte). */
    fun clean(raw: String): String = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()

    fun length(raw: String): Int = raw.codePointCount(0, raw.length)

    /** Nachrichten an mich, die noch auf meine Antwort warten (neueste zuerst wie geliefert). */
    fun waiting(o: GoodNewsOverview): List<GoodNewsItem> = o.items.filter { !it.mine && it.reply == null }

    /** Die Story läuft noch. */
    fun storyActive(item: GoodNewsItem, now: Instant = Instant.now()): Boolean =
        item.video?.expiresAt?.let { runCatching { Instant.parse(it).isAfter(now) }.getOrNull() } == true

    /** Wie viele Stunden die Story noch läuft (aufgerundet, mindestens 1); null ohne laufende Story. */
    fun storyHoursLeft(item: GoodNewsItem, now: Instant = Instant.now()): Int? {
        val end = item.video?.expiresAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
        val minutes = Duration.between(now, end).toMinutes()
        if (minutes <= 0) return null
        return ((minutes + 59) / 60).toInt().coerceAtLeast(1)
    }

    /** Wann: „gerade eben“, „vor 5 Min.“, „vor 3 Std.“, sonst wie beim Dankbarkeitsglas (gestern, Wochentag, Datum). */
    fun whenLabel(createdAt: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(), locale: Locale = AppLocale.locale()): String {
        val at = runCatching { Instant.parse(createdAt) }.getOrNull() ?: return ""
        val minutes = Duration.between(at, now).toMinutes()
        val sameDay = at.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
        return when {
            minutes < 1 -> t(R.string.goodnews_when_now)
            minutes < 60 -> tPlural(R.plurals.goodnews_when_minutes, minutes.toInt())
            sameDay -> tPlural(R.plurals.goodnews_when_hours, (minutes / 60).toInt())
            else -> ThanksLogic.dayLabel(createdAt, now, zone, locale)
        }
    }

    /** Die Zeile unter einer Nachricht: „von Anna · stolz · vor 5 Min.“ bzw. „von dir · vor 20 Min.“. */
    fun metaLine(item: GoodNewsItem, partnerName: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String = listOfNotNull(
        if (item.mine) t(R.string.goodnews_from_me) else t(R.string.goodnews_from, partnerName),
        knownMoodLabel(item.mood)?.lowercase(AppLocale.locale()),
        whenLabel(item.createdAt, now, zone)
    ).joinToString(" · ")
}
