package de.nicgeon.couplesapp.adventure

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.dreams.DreamsLogic
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Reine Regeln und Texte der Abenteuer-Karten (getestet in `AdventureLogicTest`). */
object AdventureLogic {
    val CATEGORIES = listOf("learn", "outdoor", "cook", "culture", "thrill", "home")
    val DURATIONS = listOf("short", "half", "day")
    val COSTS = listOf("free", "low", "some")

    @StringRes fun categoryLabel(c: String): Int = when (c) {
        "learn" -> R.string.adventure_cat_learn
        "outdoor" -> R.string.adventure_cat_outdoor
        "cook" -> R.string.adventure_cat_cook
        "culture" -> R.string.adventure_cat_culture
        "thrill" -> R.string.adventure_cat_thrill
        else -> R.string.adventure_cat_home
    }

    @StringRes fun durationLabel(d: String): Int = when (d) {
        "half" -> R.string.adventure_dur_half
        "day" -> R.string.adventure_dur_day
        else -> R.string.adventure_dur_short
    }

    @StringRes fun costLabel(c: String): Int = when (c) {
        "low" -> R.string.adventure_cost_low
        "some" -> R.string.adventure_cost_some
        else -> R.string.adventure_cost_free
    }

    /** Vorschläge der anderen Person, die auf mich warten (Heute-Karte, Verteiler, Rucksack). */
    fun waitingForMe(o: AdventuresOverview?): List<Adventure> = o?.active.orEmpty().filter { it.status == "proposed" && !it.proposedByMe }

    /** „Euer nächstes Abenteuer“: was vorgeschlagen oder angenommen ist (die Vorschläge an mich stehen extra oben). */
    fun upcoming(o: AdventuresOverview): List<Adventure> = o.active.filter { it.status == "accepted" || (it.status == "proposed" && it.proposedByMe) }

    fun saved(o: AdventuresOverview): List<Adventure> = o.active.filter { it.status == "saved" }

    /** Wann neue Karten kommen: „neue morgen“, „neue in 9 Tagen“. */
    fun nextCardsLine(nextCycle: String, today: LocalDate): String {
        val next = runCatching { LocalDate.parse(nextCycle) }.getOrNull() ?: return ""
        val days = ChronoUnit.DAYS.between(today, next).toInt().coerceAtLeast(1)
        return tPlural(R.plurals.adventure_next_in, days)
    }

    /** Der Stand als kurzer Text: „gemerkt“, „wartet auf Ben“, „Ben schlägt es vor“, „angenommen“, „geplant · 6. Dez. · noch 9 Tage“, „erlebt · 6. Dez.“. */
    fun stateLine(a: Adventure, partnerName: String, today: LocalDate, locale: Locale = AppLocale.locale()): String = when (a.status) {
        "saved" -> t(R.string.adventure_state_saved)
        "proposed" -> if (a.proposedByMe) t(R.string.adventure_state_waiting, partnerName) else t(R.string.adventure_state_proposed, partnerName)
        "accepted" -> planLine(a, today, locale)?.let { t(R.string.adventure_state_planned, it) } ?: t(R.string.adventure_state_accepted)
        "lived" -> a.livedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { t(R.string.adventure_state_lived, DreamsLogic.shortDate(it, today, locale)) }
            ?: t(R.string.adventure_state_lived_plain)
        else -> ""
    }

    /** Termin und Abstand wie bei den Träumen: „6. Dez. · noch 9 Tage“; null ohne Termin. */
    fun planLine(a: Adventure, today: LocalDate, locale: Locale = AppLocale.locale()): String? =
        DreamsLogic.planLine(de.nicgeon.couplesapp.dreams.Dream(a.id, a.title, planDate = a.planDate), today, locale)

    /** Die Stempel des Passes in fester Reihenfolge der Arten (fehlende Arten mit 0). */
    fun stamps(o: AdventuresOverview): List<Pair<String, Int>> = CATEGORIES.map { it to (o.stamps[it] ?: 0) }

    /** Wie viele Arten schon einen Stempel haben. */
    fun kindsDone(o: AdventuresOverview): Int = stamps(o).count { it.second > 0 }

    /** Die Zeile des Passes: „7 Abenteuer erlebt, 4 von 6 Arten“ (ohne Erlebtes: Einladung). */
    fun passLine(o: AdventuresOverview): String =
        if (o.livedTotal == 0) t(R.string.adventure_pass_none) else t(R.string.adventure_pass_line, tPlural(R.plurals.adventure_lived_count, o.livedTotal), kindsDone(o), CATEGORIES.size)

    /** Die Zeile in Liste und Verteiler: ein Vorschlag wartet, sonst der nächste Termin, sonst die Einladung. */
    fun homeLine(o: AdventuresOverview?, partnerName: String, today: LocalDate): String {
        val waiting = waitingForMe(o)
        if (waiting.isNotEmpty()) return t(R.string.today_adventure_title, partnerName)
        val next = o?.active.orEmpty().filter { it.status == "accepted" && it.planDate != null }.minByOrNull { it.planDate!! }
        return next?.let { n -> planLine(n, today)?.let { "${n.title} · $it" } } ?: t(R.string.adventure_list_subtitle)
    }
}
