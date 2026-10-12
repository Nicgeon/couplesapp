package de.nicgeon.couplesapp.memories

import de.nicgeon.couplesapp.core.network.PhotoItem
import java.time.Instant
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
