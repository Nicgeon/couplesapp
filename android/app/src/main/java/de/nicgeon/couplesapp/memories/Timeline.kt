package de.nicgeon.couplesapp.memories

import de.nicgeon.couplesapp.core.network.MomentItem
import de.nicgeon.couplesapp.core.network.PhotoItem
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Ein Monat der Zeitleiste. [key] ist stabil (für die Liste), [label] z. B. "Oktober 2026". */
data class MonthGroup(val key: String, val label: String, val items: List<PhotoItem>)

/** Gruppiert die Fotos (neueste zuerst) nach Monat; die Reihenfolge der Fotos bleibt erhalten. */
fun groupByMonth(items: List<PhotoItem>, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): List<MonthGroup> {
    val out = LinkedHashMap<YearMonth, MutableList<PhotoItem>>()
    for (item in items) {
        val month = runCatching { YearMonth.from(Instant.parse(item.takenAt).atZone(zone)) }.getOrNull() ?: continue
        out.getOrPut(month) { mutableListOf() }.add(item)
    }
    return out.map { (month, list) ->
        MonthGroup(month.toString(), month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale) + " " + month.year, list)
    }
}

/** Was die Zeitleiste zeigt: alles zusammen oder nur Fotos, Fragen, Meilensteine (Meilensteine und Haustier-Ereignisse) oder gespielte Partien. */
enum class TimelineFilter { ALL, PHOTOS, QUESTIONS, MILESTONES, GAMES }

/** Eine Zeile der Zeitleiste: Monatsüberschrift, bis zu drei Fotos nebeneinander oder ein Moment. */
sealed interface TimelineRow {
    val key: String
    data class Header(override val key: String, val label: String, val count: Int) : TimelineRow
    data class Photos(override val key: String, val items: List<PhotoItem>) : TimelineRow
    data class Moment(override val key: String, val item: MomentItem) : TimelineRow
}

/**
 * Führt Fotos und Momente zu einer Zeitleiste zusammen, neueste zuerst, gegliedert nach Monaten. Innerhalb eines Tages stehen die Momente vor den
 * Fotos; aufeinanderfolgende Fotos bilden Reihen zu je drei, ein Moment unterbricht die Reihe. Fotos mit unlesbarem Datum fallen weg.
 */
fun buildTimeline(
    photos: List<PhotoItem>, moments: List<MomentItem>, filter: TimelineFilter, locale: Locale, zone: ZoneId = ZoneId.systemDefault()
): List<TimelineRow> {
    class Atom(val day: LocalDate, val moment: MomentItem?, val photo: PhotoItem?, val at: Long)
    val atoms = buildList {
        if (filter == TimelineFilter.ALL || filter == TimelineFilter.PHOTOS) photos.forEach { p ->
            runCatching { Instant.parse(p.takenAt) }.getOrNull()?.let { add(Atom(it.atZone(zone).toLocalDate(), null, p, it.toEpochMilli())) }
        }
        moments.filter {
            when (filter) {
                TimelineFilter.ALL -> true
                TimelineFilter.PHOTOS -> false
                TimelineFilter.QUESTIONS -> it.kind == "daily"
                TimelineFilter.MILESTONES -> it.kind != "daily" && it.kind != "game"
                TimelineFilter.GAMES -> it.kind == "game"
            }
        }.forEach { m -> runCatching { LocalDate.parse(m.day) }.getOrNull()?.let { add(Atom(it, m, null, Long.MAX_VALUE)) } }
    }
    // Neueste Tage zuerst; am selben Tag die Momente (in der Reihenfolge des Servers) vor den Fotos, die Fotos nach Aufnahmezeit
    val sorted = atoms.withIndex().sortedWith(
        compareByDescending<IndexedValue<Atom>> { it.value.day }.thenBy { if (it.value.moment != null) 0 else 1 }.thenByDescending { it.value.at }.thenBy { it.index }
    ).map { it.value }

    val rows = mutableListOf<TimelineRow>()
    var month: YearMonth? = null
    val pending = mutableListOf<PhotoItem>()
    var headerIndex = -1
    var count = 0
    var photoRows = 0
    fun flush() {
        pending.chunked(3).forEach { rows += TimelineRow.Photos("${month}#p${photoRows++}", it) }
        pending.clear()
    }
    for (atom in sorted) {
        val m = YearMonth.from(atom.day)
        if (m != month) {
            flush()
            if (headerIndex >= 0) rows[headerIndex] = (rows[headerIndex] as TimelineRow.Header).copy(count = count)
            month = m; count = 0
            headerIndex = rows.size
            rows += TimelineRow.Header(m.toString(), m.month.getDisplayName(TextStyle.FULL_STANDALONE, locale) + " " + m.year, 0)
        }
        count++
        if (atom.photo != null) pending += atom.photo
        else {
            flush()
            rows += TimelineRow.Moment("${m}#m${rows.size}", atom.moment!!)
        }
    }
    flush()
    if (headerIndex >= 0) rows[headerIndex] = (rows[headerIndex] as TimelineRow.Header).copy(count = count)
    return rows
}
