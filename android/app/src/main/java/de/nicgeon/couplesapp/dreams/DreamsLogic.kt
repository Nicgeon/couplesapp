package de.nicgeon.couplesapp.dreams

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Reine Regeln und Texte der Pinnwand (getestet in `DreamsLogicTest`). */
object DreamsLogic {
    val HORIZONS = listOf("year", "five", "someday")
    val CATEGORIES = listOf("travel", "exp", "home", "learn", "family", "other")
    val CHEERS = listOf("can", "proud", "help")

    @StringRes fun horizonLabel(h: String): Int = when (h) {
        "year" -> R.string.dreams_horizon_year
        "five" -> R.string.dreams_horizon_five
        else -> R.string.dreams_horizon_someday
    }

    @StringRes fun categoryLabel(c: String): Int = when (c) {
        "travel" -> R.string.dreams_cat_travel
        "exp" -> R.string.dreams_cat_exp
        "home" -> R.string.dreams_cat_home
        "learn" -> R.string.dreams_cat_learn
        "family" -> R.string.dreams_cat_family
        else -> R.string.dreams_cat_other
    }

    @StringRes fun cheerLabel(k: String): Int = when (k) {
        "proud" -> R.string.dreams_cheer_proud
        "help" -> R.string.dreams_cheer_help
        else -> R.string.dreams_cheer_can
    }

    /** Die offenen Träume nach Horizont (dieses Jahr, in fünf Jahren, irgendwann), nur Gruppen mit Inhalt, in jeder Gruppe die ältesten zuerst. */
    fun grouped(dreams: List<Dream>): List<Pair<String, List<Dream>>> =
        HORIZONS.map { h -> h to dreams.filter { it.status != "lived" && it.horizon == h } }.filter { it.second.isNotEmpty() }

    /** Die erlebten Träume, das neueste Erlebnis zuerst. */
    fun lived(dreams: List<Dream>): List<Dream> = dreams.filter { it.status == "lived" }.sortedByDescending { it.livedOn ?: "" }

    /** Tage bis zum Termin (0 = heute); null ohne lesbaren Termin. */
    fun daysUntil(planDate: String?, today: LocalDate): Int? =
        planDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { ChronoUnit.DAYS.between(today, it).toInt() }

    /** Ein Tag kurz: „15. Feb.“ / „Feb 15“, in einem anderen Jahr mit Jahr. */
    fun shortDate(d: LocalDate, today: LocalDate, locale: Locale = AppLocale.locale()): String {
        val de = locale.language == "de"
        val pattern = when {
            d.year == today.year -> if (de) "d. MMM" else "MMM d"
            else -> if (de) "d. MMM yyyy" else "MMM d, yyyy"
        }
        return d.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    /** Termin und Abstand: „15. Feb. 2027 · noch 80 Tage“; null ohne lesbaren Termin. */
    fun planLine(d: Dream, today: LocalDate, locale: Locale = AppLocale.locale()): String? {
        val date = d.planDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val days = ChronoUnit.DAYS.between(today, date).toInt()
        val left = when {
            days <= 0 -> t(R.string.dreams_days_today)
            days == 1 -> t(R.string.dreams_days_tomorrow)
            else -> tPlural(R.plurals.dreams_days_left, days)
        }
        return shortDate(date, today, locale) + " · " + left
    }

    /** Der Stand als kurzer Text: „geträumt“, „geplant · 15. Feb. 2027 · noch 80 Tage“, „erlebt · 3. Juni“. */
    fun stateLine(d: Dream, today: LocalDate, locale: Locale = AppLocale.locale()): String = when (d.status) {
        "plan" -> planLine(d, today, locale)?.let { t(R.string.dreams_state_plan_on, it) } ?: t(R.string.dreams_state_plan)
        "lived" -> d.livedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { t(R.string.dreams_state_lived_on, shortDate(it, today, locale)) }
            ?: t(R.string.dreams_state_lived)
        else -> t(R.string.dreams_state_dream)
    }

    /** Wann ein Ziel geschafft wurde, grob: „im Juni“ im laufenden Jahr, sonst „im Juni 2025“. */
    fun doneWhen(doneAt: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(), locale: Locale = AppLocale.locale()): String {
        val at = doneAt?.let { runCatching { Instant.parse(it).atZone(zone).toLocalDate() }.getOrNull() } ?: return ""
        val today = now.atZone(zone).toLocalDate()
        val pattern = if (at.year == today.year) "LLLL" else "LLLL yyyy"
        return t(R.string.dreams_done_in, at.format(DateTimeFormatter.ofPattern(pattern, locale)))
    }

    /** Wie lange eine Anfeuerung her ist: „heute“, „gestern“, sonst das Datum. */
    fun cheerWhen(at: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(), locale: Locale = AppLocale.locale()): String {
        val day = runCatching { Instant.parse(at).atZone(zone).toLocalDate() }.getOrNull() ?: return ""
        val today = now.atZone(zone).toLocalDate()
        return when (ChronoUnit.DAYS.between(day, today)) {
            0L -> t(R.string.wishes_day_today)
            1L -> t(R.string.wishes_day_yesterday)
            else -> shortDate(day, today, locale)
        }
    }

    /** Vorschläge fürs Jahresgespräch: offene Träume, die noch nicht „dieses Jahr“ dran sind (zuerst die aus fünf Jahren). */
    fun talkCandidates(dreams: List<Dream>): List<Dream> =
        dreams.filter { it.status != "lived" && it.horizon != "year" }.sortedBy { HORIZONS.indexOf(it.horizon) }

    /** Ideen für den ersten Traum; ein Tipp füllt das Feld. */
    val IDEAS: List<Int> = listOf(R.string.dreams_idea_stars, R.string.dreams_idea_music, R.string.dreams_idea_noplan, R.string.dreams_idea_cabin)
}
