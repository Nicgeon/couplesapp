package de.nicgeon.couplesapp.thanks

import kotlinx.serialization.Serializable

/**
 * Ein Danke-Zettel aus meiner Sicht. [mine]: ich habe ihn geschrieben. Einen Zettel an mich, den ich noch nicht aufgefaltet habe, liefert der Server ohne
 * Text ([text] leer), bis ich ihn auffalte. [heart]: die andere Person hat sich mit einem Herz darüber gefreut.
 */
@Serializable
data class ThanksNote(
    val id: String,
    val text: String = "",
    val color: String = "honey",
    val mine: Boolean = false,
    val createdAt: String = "",
    val read: Boolean = false,
    val heart: Boolean = false
)

/** Das Glas: alle Zettel beider (neueste zuerst), wie viele an mich noch gefaltet sind, die Grenzen und wie viele ich heute schon geschrieben habe. */
@Serializable
data class ThanksOverview(
    val notes: List<ThanksNote> = emptyList(),
    val unread: Int = 0,
    val textMax: Int = 140,
    val perDay: Int = 10,
    val writtenToday: Int = 0,
    val colors: List<String> = emptyList()
)

@Serializable
data class ThanksRequest(val text: String, val color: String)

/** Ein Zettel der Woche im Brief des Rückblicks und im Wochengespräch (eigene immer, an mich nur aufgefaltete); [day] ist das Datum. */
@Serializable
data class WeekThanks(val text: String, val color: String = "honey", val mine: Boolean = false, val day: String = "", val heart: Boolean = false)
