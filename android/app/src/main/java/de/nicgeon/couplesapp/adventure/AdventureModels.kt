package de.nicgeon.couplesapp.adventure

import kotlinx.serialization.Serializable

/** Eine Karte des Zeitraums (aus dem Katalog, Text in der Sprache der App); [status] und [adventureId], wenn ihr mit ihr schon etwas gemacht habt. */
@Serializable
data class HandCard(
    val key: String, val title: String, val line: String = "", val category: String = "home", val duration: String = "short", val cost: String = "free",
    val status: String? = null, val adventureId: String? = null
)

/**
 * Ein Abenteuer: [status] `saved` (gemerkt), `proposed` (vorgeschlagen; [proposedByMe] = von mir), `accepted` (mit Termin [planDate], einem Countdown)
 * oder `lived` (an [livedOn], mit Foto [photoId]). [own]: eigene Karte. [mine]: ich habe sie angelegt.
 */
@Serializable
data class Adventure(
    val id: String, val cardKey: String? = null, val title: String, val line: String = "", val category: String = "home", val duration: String = "short",
    val cost: String = "free", val status: String = "saved", val own: Boolean = false, val mine: Boolean = false, val proposedByMe: Boolean = false,
    val planDate: String? = null, val countdownId: String? = null, val livedOn: String? = null, val photoId: String? = null
)

/** Alles für die Seite: Karten bis [nextCycle], was läuft, was erlebt ist, die Stempel des Passes je Art und die Grenzen; [points] je Person fürs Erlebte. */
@Serializable
data class AdventuresOverview(
    val cycleStart: String = "", val nextCycle: String = "", val hand: List<HandCard> = emptyList(), val active: List<Adventure> = emptyList(),
    val lived: List<Adventure> = emptyList(), val livedTotal: Int = 0, val stamps: Map<String, Int> = emptyMap(), val titleMax: Int = 80, val max: Int = 30,
    val points: Int = 10
)

/** Neue Karte: [card] aus dem Katalog oder eine eigene ([title], Art, Dauer, Kosten); [propose] schlägt sie gleich vor, sonst wird sie gemerkt. */
@Serializable
data class AdventureRequest(
    val card: String? = null, val title: String? = null, val category: String? = null, val duration: String? = null, val cost: String? = null,
    val propose: Boolean = false
)

@Serializable
data class AdventureDateRequest(val date: String, val photoId: String? = null)
