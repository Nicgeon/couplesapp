package de.nicgeon.couplesapp.dreams

import kotlinx.serialization.Serializable

/**
 * Ein gemeinsamer Traum der Pinnwand. [status] `dream`, `plan` (mit Termin [planDate], einem Countdown) oder `lived` (an [livedOn], mit Foto [photoId]);
 * [horizon] `year`, `five`, `someday`; [category] `travel`, `exp`, `home`, `learn`, `family`, `other`. [mine]: ich habe ihn angepinnt.
 */
@Serializable
data class Dream(
    val id: String, val title: String, val category: String = "other", val horizon: String = "someday", val status: String = "dream", val mine: Boolean = false,
    val planDate: String? = null, val countdownId: String? = null, val livedOn: String? = null, val photoId: String? = null, val createdAt: String = ""
)

/** Das Jahresgespräch um den Jahrestag: offen ([due]), schon geführt ([done]), und die Zahlen des Jahres. */
@Serializable
data class YearTalk(
    val due: Boolean = false, val done: Boolean = false, val day: String? = null, val years: Int = 0,
    val lived: Int = 0, val days: Int = 0, val goalsDone: Int = 0
)

@Serializable
data class DreamsOverview(val dreams: List<Dream> = emptyList(), val max: Int = 60, val titleMax: Int = 80, val yearTalk: YearTalk = YearTalk())

@Serializable
data class DreamRequest(val title: String? = null, val category: String? = null, val horizon: String? = null)

@Serializable
data class DreamPlanRequest(val date: String)

@Serializable
data class DreamLivedRequest(val date: String, val photoId: String? = null)

/** Eine Anfeuerung: feste Art `can`, `proud` oder `help`. */
@Serializable
data class Cheer(val kind: String, val fromMe: Boolean = false, val at: String = "")

/** Ein persönliches Ziel; [step] ist der nächste kleine Schritt. [cheeredToday]: was ich heute schon geschickt habe. */
@Serializable
data class Goal(
    val id: String, val title: String, val step: String = "", val mine: Boolean = false, val status: String = "open", val createdAt: String = "",
    val doneAt: String? = null, val cheers: List<Cheer> = emptyList(), val cheeredToday: List<String> = emptyList()
)

@Serializable
data class GoalsOverview(
    val mine: List<Goal> = emptyList(), val partner: List<Goal> = emptyList(), val done: List<Goal> = emptyList(),
    val max: Int = 10, val titleMax: Int = 80, val stepMax: Int = 120
)

@Serializable
data class GoalRequest(val title: String? = null, val step: String? = null)

@Serializable
data class CheerRequest(val kind: String)
