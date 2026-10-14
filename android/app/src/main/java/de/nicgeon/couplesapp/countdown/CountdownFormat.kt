package de.nicgeon.couplesapp.countdown

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun fmt(de: String, en: String): DateTimeFormatter = DateTimeFormatter.ofPattern(if (AppLocale.language() == "de") de else en, AppLocale.locale())

/** „Sa., 12. Dez.“ (mit Jahr, wenn es nicht das laufende ist oder [alwaysYear] gesetzt ist). */
fun shortDate(date: LocalDate, today: LocalDate, alwaysYear: Boolean = false): String {
    val withYear = alwaysYear || date.year != today.year
    return (if (withYear) fmt("EEE, d. MMM yyyy", "EEE, MMM d, yyyy") else fmt("EEE, d. MMM", "EEE, MMM d")).format(date)
}

/** „Sa., 12. Dezember 2026“ (immer mit Jahr). */
fun longDate(date: LocalDate): String = fmt("EEE, d. MMMM yyyy", "EEE, MMMM d, yyyy").format(date)

/** Zahl mit Ordnungszeichen: „3.“ auf Deutsch, „3rd“ auf Englisch. */
fun ordinal(n: Int): String {
    if (AppLocale.language() == "de") return "$n."
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$n$suffix"
}

/** „3. Jahrestag“ / „3rd anniversary“; null, solange sich der Termin noch nicht gejährt hat. */
fun anniversaryNumber(years: Int): String? = if (years >= 1) t(R.string.countdown_anniv_nth, ordinal(years)) else null

/** „heute“, „morgen“, „in 17 Tagen“ oder „vor 9 Tagen“ (Kleinschreibung, für Zeilen und Chips). */
fun relativeDays(days: Int): String = when {
    days == 0 -> t(R.string.countdown_rel_today)
    days == 1 -> t(R.string.countdown_rel_tomorrow)
    days > 1 -> tPlural(R.plurals.countdown_in_days, days)
    else -> tPlural(R.plurals.countdown_days_ago, -days)
}

/** Name des Termins in der Oberfläche; der Jahrestag hat im Backend keinen und bekommt hier seine Bezeichnung in der Sprache der App. */
fun CountdownView.displayTitle(): String = item.title.ifBlank { t(R.string.countdown_anniversary) }
