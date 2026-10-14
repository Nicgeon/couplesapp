package de.nicgeon.couplesapp.countdown

import de.nicgeon.couplesapp.core.network.CountdownItem
import java.time.Instant
import java.time.LocalDate
import java.time.Year
import java.time.ZoneId
import java.time.temporal.ChronoUnit

const val KIND_ANNIVERSARY = "anniversary"

/** Die acht Symbole eines Countdowns, in der Reihenfolge der Auswahl. */
val COUNTDOWN_ICONS = listOf("heart", "ring", "plane", "gift", "cake", "home", "ticket", "star")

/** Wählbare Vorlaufzeiten in Tagen; am Tag selbst gibt es immer eine Meldung. */
val COUNTDOWN_REMIND_OPTIONS = listOf(1, 7, 30)
val COUNTDOWN_DEFAULT_REMIND = listOf(7)
const val COUNTDOWN_MAX_TITLE = 60

/**
 * Rechenregeln der Countdowns, dieselben wie im Backend (CountdownMath). Die App rechnet damit für die Anzeige selbst nach der Uhr des Geräts,
 * damit Zeitzonen und der Tageswechsel bei offener App nichts verschieben.
 */
object CountdownCalc {
    /** 29. Februar fällt in Jahren ohne Schalttag auf den 28. */
    fun occurrenceIn(date: LocalDate, year: Int): LocalDate =
        if (date.monthValue == 2 && date.dayOfMonth == 29 && !Year.isLeap(year.toLong())) LocalDate.of(year, 2, 28)
        else LocalDate.of(year, date.monthValue, date.dayOfMonth)

    /**
     * Nächster Termin ab [today] (heute zählt mit). Einmalige Termine bleiben bei ihrem Datum, auch wenn es vorbei ist; ein Termin in der
     * Zukunft zählt auch jährlich erst ab seinem Datum. Jährliche Termine in der Vergangenheit springen aufs nächste Jahr.
     */
    fun nextOccurrence(date: LocalDate, yearly: Boolean, today: LocalDate): LocalDate {
        if (!yearly || date >= today) return date
        val thisYear = occurrenceIn(date, today.year)
        return if (thisYear >= today) thisYear else occurrenceIn(date, today.year + 1)
    }

    fun daysLeft(next: LocalDate, today: LocalDate): Int = ChronoUnit.DAYS.between(today, next).toInt()

    /** Wie oft sich der Termin zum Zeitpunkt [next] gejährt hat (beim Jahrestag: „dritter Jahrestag“); 0 bei Terminen in der Zukunft. */
    fun years(date: LocalDate, next: LocalDate): Int = (next.year - date.year).coerceAtLeast(0)

    /**
     * Wie viel der Wartezeit schon vorbei ist (0 bis 1): bei jährlichen Terminen seit dem letzten Mal, sonst seit dem Anlegen ([created]).
     * Fehlt der Start (kein Anlegedatum), bleibt der Balken leer.
     */
    fun progress(date: LocalDate, next: LocalDate, yearly: Boolean, today: LocalDate, created: LocalDate?): Float {
        val start = if (yearly && next.year > date.year) occurrenceIn(date, next.year - 1) else created ?: return 0f
        val total = ChronoUnit.DAYS.between(start, next)
        if (total <= 0) return 1f
        return (ChronoUnit.DAYS.between(start, today).toFloat() / total).coerceIn(0f, 1f)
    }

    /** Das Anlegedatum aus dem ISO-Zeitpunkt des Servers in der Zeitzone des Geräts; null bei Unbrauchbarem. */
    fun createdDate(iso: String, zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
        runCatching { Instant.parse(iso).atZone(zone).toLocalDate() }.getOrNull()
}

/** Ein Countdown mit allem, was die Anzeige am heutigen Tag braucht. [days] ist negativ bei vergangenen einmaligen Terminen. */
data class CountdownView(
    val item: CountdownItem, val date: LocalDate, val next: LocalDate, val days: Int, val years: Int, val past: Boolean, val progress: Float
) {
    val isAnniversary: Boolean get() = item.kind == KIND_ANNIVERSARY
    val id: String get() = item.id
}

/** Rechnet die Liste des Servers für [today] durch und ordnet sie: bevorstehende nach Tagen (der Jahrestag vor gleichem Tag), dann vergangene, jüngste zuerst. */
fun List<CountdownItem>.toViews(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<CountdownView> {
    val views = mapNotNull { item ->
        val date = runCatching { LocalDate.parse(item.date) }.getOrNull() ?: return@mapNotNull null
        val yearly = item.yearly || item.kind == KIND_ANNIVERSARY
        val next = CountdownCalc.nextOccurrence(date, yearly, today)
        CountdownView(
            item = item, date = date, next = next, days = CountdownCalc.daysLeft(next, today),
            years = if (yearly) CountdownCalc.years(date, next) else 0, past = !yearly && date < today,
            progress = CountdownCalc.progress(date, next, yearly, today, CountdownCalc.createdDate(item.createdAt, zone))
        )
    }
    return views.filter { !it.past }.sortedWith(compareBy<CountdownView> { it.days }.thenBy { if (it.isAnniversary) 0 else 1 }.thenBy { it.item.title.lowercase() }) +
        views.filter { it.past }.sortedByDescending { it.date }
}

/** Der nächste bevorstehende Termin (heute zählt mit); null, wenn es keinen gibt. */
fun List<CountdownView>.nextUpcoming(): CountdownView? = firstOrNull { !it.past }

/** Was der Abreißkalender an der Wohnzimmerwand zeigt. */
sealed interface CountdownCalendar {
    /** Noch nicht geladen: der Kalender hängt noch nicht (kein Springen von „Neu“ zum Termin). */
    data object Hidden : CountdownCalendar

    /** Kein bevorstehender Termin: ein leeres „Neu“-Blatt lädt zum Anlegen ein. */
    data object Empty : CountdownCalendar

    /** Der nächste Termin: [name] (beim Jahrestag dessen Bezeichnung), sein Symbol, die Tage bis dahin (0 = heute) und bei jährlichen Terminen, der wievielte es wird ([years]). */
    data class Next(val name: String, val icon: String, val days: Int, val anniversary: Boolean, val years: Int = 0) : CountdownCalendar
}

/** Der Kalender für den nächsten bevorstehenden Termin; [anniversaryName] ersetzt den leeren Namen des Jahrestags. */
fun List<CountdownView>.toCalendar(anniversaryName: String): CountdownCalendar =
    nextUpcoming()?.let { CountdownCalendar.Next(it.item.title.ifBlank { anniversaryName }, it.item.icon, it.days, it.isAnniversary, it.years) } ?: CountdownCalendar.Empty

/** Zuletzt geladene Countdowns dieses Partners (nur im Speicher, siehe AppViewModel.countdownCache): der Wandkalender steht sofort da, wenn man auf die Startseite zurückkommt. */
data class CountdownCache(val partnerId: String, val items: List<CountdownItem>)

/**
 * Dekoration des Zuhauses zum Jahrestag (Entwurf „Jahrestag-Dekoration“): [stage] 0 = nichts, 1 = Wimpelkette (ab 7 Tagen vorher), 2 = zusätzlich Herzballons an der
 * Tür (ab 3 Tagen vorher), 3 = am Tag selbst alles (Schild „n Jahre“, Konfetti, Partyhüte auf Haustier und Vogel, Kuchen in der Küche). Am Tag danach ist alles wieder weg.
 * [years] ist die Zahl des Jahrestags (für das Schild); 0, wenn sich der Termin noch nicht gejährt hat.
 */
data class AnniversaryDeco(val stage: Int = 0, val years: Int = 0) {
    val active: Boolean get() = stage > 0

    companion object {
        /** Stufe nach den Tagen bis zum nächsten Jahrestag (0 = heute). */
        fun stageFor(days: Int): Int = when {
            days == 0 -> 3
            days in 1..3 -> 2
            days in 4..7 -> 1
            else -> 0
        }
    }
}

/** Die Dekoration für den Jahrestag in dieser Liste; nur der Jahrestag schmückt, eigene Termine nicht. */
fun List<CountdownView>.anniversaryDeco(): AnniversaryDeco =
    firstOrNull { it.isAnniversary }?.let { AnniversaryDeco(AnniversaryDeco.stageFor(it.days), it.years) }?.takeIf { it.active } ?: AnniversaryDeco()
