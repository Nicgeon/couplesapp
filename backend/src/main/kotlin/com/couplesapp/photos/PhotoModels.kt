package com.couplesapp.photos

import kotlinx.serialization.Serializable

@Serializable
data class PhotoItem(
    val id: String,
    // Aufnahmezeit (sonst Hochladezeit), ISO-8601
    val takenAt: String,
    // "me" | "partner" | null (Immich kennt den Absender nicht)
    val by: String? = null,
    val caption: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    // true, wenn dasselbe Bild schon vorhanden war und nichts Neues gespeichert wurde
    val duplicate: Boolean = false
)

/** [total] = alle Fotos der Quelle, nicht nur die dieser Seite. */
@Serializable
data class PhotoListResponse(val items: List<PhotoItem>, val hasMore: Boolean, val total: Int? = null)

@Serializable
data class PhotoSourceResponse(
    // "own" | "immich"
    val type: String,
    val canUpload: Boolean,
    val usedBytes: Long? = null,
    val limitBytes: Long? = null,
    val immichHost: String? = null,
    val immichAlbum: String? = null,
    // Falls die Quelle gerade nicht erreichbar ist
    val problem: String? = null,
    // Ein offener Vorschlag für eine andere Quelle; bis zur Annahme gilt die oben genannte
    val proposal: PhotoSourceProposalDto? = null
)

/** Der offene Vorschlag ohne Schlüssel. [mine]: von mir; dann wartet er auf die andere Person, sonst muss ich ihn annehmen oder ändern. */
@Serializable
data class PhotoSourceProposalDto(
    val mine: Boolean,
    // "own" | "immich"
    val type: String,
    val immichHost: String? = null,
    val immichAlbum: String? = null
)

@Serializable
data class SetPhotoSourceRequest(
    val type: String,
    val url: String? = null,
    val apiKey: String? = null,
    val albumId: String? = null,
    // Statt eines vorhandenen Albums ein neues anlegen
    val newAlbumName: String? = null
)

@Serializable
data class ImmichAlbumsRequest(val url: String, val apiKey: String)

@Serializable
data class ImmichAlbum(val id: String, val name: String, val count: Int = 0)

@Serializable
data class ImmichAlbumsResponse(val albums: List<ImmichAlbum>)

@Serializable
data class PatchPhotoRequest(val caption: String? = null)

class PhotoContent(val bytes: ByteArray, val contentType: String)

/** SHA-256 der Originaldatei als Hex, um gleiche Bilder zu erkennen. Rein und getestet. */
object PhotoHash {
    fun of(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

class QuotaExceededException : Exception("Speicher voll")

/** Die gewählte Quelle ist nicht erreichbar oder lehnt ab (z. B. Immich offline, Schlüssel ungültig). */
class SourceUnavailableException(message: String) : Exception(message)

/** Schnittstelle der Fotoquellen: eigener Speicher und Immich liefern dasselbe, die App merkt den Unterschied nicht. */
interface PhotoSource {
    val type: String
    val canUpload: Boolean
    fun list(before: java.time.Instant?, limit: Int): List<PhotoItem>
    /** Wie viele Fotos es insgesamt gibt. */
    fun count(): Int
    fun content(id: String, thumb: Boolean): PhotoContent?
    fun add(bytes: ByteArray, caption: String?, takenAt: java.time.Instant?): PhotoItem
    fun remove(id: String): Boolean
    fun setCaption(id: String, caption: String?): Boolean
    /** Ein zufälliges Foto, z. B. für den Bilderrahmen im Wohnzimmer. */
    fun random(): PhotoItem? = list(null, 200).randomOrNull()
}

private const val SAME_TIME_MAX = 50

/**
 * Eine Seite der Zeitleiste. Weiterblättern geht über den Zeitpunkt des letzten Fotos (`before`): Haben mehrere Fotos genau dieselbe Zeit (Serienaufnahmen),
 * kommen sie alle auf dieselbe Seite, sonst fehlten die übrigen für immer. Eine Seite kann deshalb etwas länger sein als [limit].
 */
fun PhotoSource.page(before: java.time.Instant?, limit: Int): PhotoListResponse {
    val items = list(before, limit + SAME_TIME_MAX + 1)
    var end = minOf(limit, items.size)
    while (end in 1 until items.size && items[end].takenAt == items[end - 1].takenAt) end++
    // Reicht dieselbe Zeit über alles Geholte hinaus, kommt trotzdem noch etwas: das Blättern darf dort nicht enden
    return PhotoListResponse(items.take(end), items.size > end || items.size > limit + SAME_TIME_MAX, count())
}
