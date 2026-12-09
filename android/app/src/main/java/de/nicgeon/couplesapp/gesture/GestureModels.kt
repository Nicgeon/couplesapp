package de.nicgeon.couplesapp.gesture

import kotlinx.serialization.Serializable

/** Eine Geste an der Lampe (Roadmap Punkt 27): `tell` („Erzähl mir davon“) oder `need` („Brauchst du was?“); [answer] ist ein fester Schlüssel. */
@Serializable
data class GestureDto(val id: String, val kind: String, val createdAt: String, val answer: String? = null, val answeredAt: String? = null)

/** [toMe]: die offene Geste an mich (oben auf der Startseite), [fromMe]: meine letzte samt Antwort (im Blatt der anderen Lampe). */
@Serializable
data class GesturesOverview(val toMe: GestureDto? = null, val fromMe: GestureDto? = null)

@Serializable internal data class GestureRequest(val kind: String)
@Serializable internal data class GestureAnswerRequest(val answer: String)
@Serializable internal data class MoodHelpRequest(val help: String?)
@Serializable internal data class DailyReactionRequest(val reaction: String?, val day: String? = null)
