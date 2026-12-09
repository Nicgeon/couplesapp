package de.nicgeon.couplesapp.goodnews

import kotlinx.serialization.Serializable

/** Das Video einer guten Nachricht als Story: Größe und Ablauf (ISO-Zeit); nach 24 Stunden liefert der Server es nicht mehr. */
@Serializable
data class GoodNewsVideo(val bytes: Int = 0, val expiresAt: String = "")

/** Eine gute Nachricht aus meiner Sicht. [mine]: ich habe sie geteilt; [mood]: das Gefühl, mit dem sie geteilt wurde (fester Bezeichner). */
@Serializable
data class GoodNewsItem(
    val id: String,
    val text: String = "",
    val mood: String? = null,
    val mine: Boolean = false,
    val createdAt: String = "",
    val read: Boolean = false,
    val reply: String? = null,
    val replyAt: String? = null,
    val video: GoodNewsVideo? = null
)

/** Alle guten Nachrichten beider (neueste zuerst), was an mich noch ungelesen und unbeantwortet ist, und die Grenzen des Servers. */
@Serializable
data class GoodNewsOverview(
    val items: List<GoodNewsItem> = emptyList(),
    val unread: Int = 0,
    val unanswered: Int = 0,
    val textMax: Int = 200,
    val replyMax: Int = 300,
    val perDay: Int = 10,
    val sentToday: Int = 0,
    val videoMaxSeconds: Int = 20,
    val videoMaxBytes: Int = 12 * 1024 * 1024
)

@Serializable
data class GoodNewsRequest(val text: String, val mood: String? = null, val videoId: String? = null)

@Serializable
data class GoodNewsReplyRequest(val text: String)

@Serializable
data class GoodNewsVideoUpload(val videoId: String)
