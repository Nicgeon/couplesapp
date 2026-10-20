package de.nicgeon.couplesapp.mood

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.network.MoodDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Der Zeitraum des Stimmungsverlaufs: Woche mit großen Feldern, Monat und drei Monate als schmale Streifen. */
enum class MoodRange(val days: Int, @StringRes val label: Int) {
    WEEK(7, R.string.mood_history_week), MONTH(30, R.string.mood_history_month), QUARTER(90, R.string.mood_history_quarter);

    /** Die Woche zeigt jeden Tag als eigenes Feld mit Wochentag; längere Zeiträume sind ein Streifen. */
    val tall: Boolean get() = this == WEEK
}

/** Nur die Tage, an denen mindestens eine Person ein Gefühl gesetzt hat, neueste zuerst (die Liste „Tag für Tag“). */
internal fun daysWithEntries(days: List<MoodDay>): List<MoodDay> = days.filter { it.mine != null || it.partner != null }.asReversed()

/** Wie viele Tage ohne Eintrag der Streifen einer Person hat (für den Bildschirmleser, der die Farben nicht sieht). */
internal fun gapCount(moods: List<String?>): Int = moods.count { it == null }

/** Ein Buchstabe für den Wochentag unter dem Feld der Woche („M“, „D“ …). */
internal fun weekdayLetter(date: LocalDate, locale: Locale): String = date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale)

/** Datum einer Zeile der Liste, z. B. „Mo 14. Okt“ oder „Mon 14 Oct“. */
internal fun dayRowLabel(date: LocalDate, locale: Locale): String =
    date.format(DateTimeFormatter.ofPattern(if (locale.language == "de") "EEE d. MMM" else "EEE d MMM", locale))

/** Liest das Datum eines Tages; null, wenn es nicht lesbar ist. */
internal fun parseDay(day: String): LocalDate? = runCatching { LocalDate.parse(day) }.getOrNull()
