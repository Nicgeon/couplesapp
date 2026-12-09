package de.nicgeon.couplesapp.quarrel

import kotlinx.serialization.Serializable

/** Eine laufende Auszeit aus meiner Sicht; [mine] heißt, ich habe sie genommen. Zeiten als ISO-Zeit. */
@Serializable
data class QuarrelPause(val mine: Boolean = false, val minutes: Int = 0, val startedAt: String = "", val endsAt: String = "")

/** Ein Satz, der die Hand reicht. [reply] ist der Schlüssel der festen Antwort (`yes`, `later`, `thanks`) oder null. */
@Serializable
data class ReconcileNote(
    val id: String,
    val text: String = "",
    val mine: Boolean = false,
    val createdAt: String = "",
    val read: Boolean = false,
    val reply: String? = null,
    val replyAt: String? = null
)

/** Die Seite „Wenn’s knirscht“: meine und die Auszeit der anderen Person, die letzten Sätze beider (neueste zuerst), Grenzen des Servers. */
@Serializable
data class QuarrelOverview(
    val myPause: QuarrelPause? = null,
    val partnerPause: QuarrelPause? = null,
    val notes: List<ReconcileNote> = emptyList(),
    val waiting: Int = 0,
    val textMax: Int = 300,
    val perDay: Int = 10,
    val sentToday: Int = 0,
    val minutes: List<Int> = listOf(20, 25, 30),
    val replies: List<String> = listOf("yes", "later", "thanks")
)

@Serializable
data class QuarrelPauseRequest(val minutes: Int)

@Serializable
data class ReconcileRequest(val text: String)

@Serializable
data class ReconcileReplyRequest(val reply: String)
