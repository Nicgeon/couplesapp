package com.couplesapp.photos

import com.couplesapp.models.Photos
import org.jetbrains.exposed.sql.Coalesce
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.sum
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.io.File
import java.time.Instant
import java.util.UUID

/** Wo die Dateien liegen: PHOTO_DIR (Docker-Volume), je Paar ein Ordner. */
object PhotoFiles {
    val root: File get() = File(System.getenv("PHOTO_DIR")?.takeIf { it.isNotBlank() } ?: "/data/photos")

    fun dir(coupleId: UUID) = File(root, coupleId.toString())
    fun file(coupleId: UUID, id: UUID, thumb: Boolean) = File(dir(coupleId), if (thumb) "$id.thumb.jpg" else "$id.jpg")

    /** Löscht alle Fotos eines Paars (Zeilen und Dateien); für Konto- und Paarlöschung. */
    fun deleteAll(coupleId: UUID) {
        transaction { Photos.deleteWhere { it.run { Photos.coupleId eq coupleId } } }
        runCatching { dir(coupleId).deleteRecursively() }
    }

    val quotaBytes: Long get() = (System.getenv("PHOTO_QUOTA_MB")?.toLongOrNull() ?: 2048L) * 1024 * 1024
}

/** Fotos im Speicher dieses Backends (Quelle "own"). */
class OwnPhotoSource(private val coupleId: UUID, private val viewerId: UUID) : PhotoSource {
    override val type = "own"
    override val canUpload = true

    private val sortKey = Coalesce(Photos.takenAt, Photos.createdAt)

    private fun org.jetbrains.exposed.sql.ResultRow.toItem() = PhotoItem(
        id = this[Photos.id].value.toString(),
        takenAt = (this[Photos.takenAt] ?: this[Photos.createdAt]).toString(),
        by = if (this[Photos.uploadedBy] == viewerId) "me" else "partner",
        caption = this[Photos.caption],
        width = this[Photos.width],
        height = this[Photos.height]
    )

    fun usedBytes(): Long = transaction {
        Photos.slice(Photos.bytes.sum()).select { Photos.coupleId eq coupleId }.single()[Photos.bytes.sum()] ?: 0L
    }

    override fun list(before: Instant?, limit: Int): List<PhotoItem> = transaction {
        val query = Photos.select { (Photos.coupleId eq coupleId) and (if (before != null) (sortKey less before) else org.jetbrains.exposed.sql.Op.TRUE) }
        query.orderBy(sortKey to SortOrder.DESC).limit(limit).map { it.toItem() }
    }

    override fun random(): PhotoItem? = transaction {
        Photos.select { Photos.coupleId eq coupleId }.orderBy(org.jetbrains.exposed.sql.Random()).limit(1).firstOrNull()?.toItem()
    }

    private fun idOrNull(id: String): UUID? = runCatching { UUID.fromString(id) }.getOrNull()

    override fun content(id: String, thumb: Boolean): PhotoContent? {
        val uuid = idOrNull(id) ?: return null
        // Der Pfad entsteht nur aus Paar-ID und Foto-ID aus der Datenbank, nie aus Eingaben
        val exists = transaction { Photos.select { (Photos.id eq uuid) and (Photos.coupleId eq coupleId) }.any() }
        if (!exists) return null
        val file = PhotoFiles.file(coupleId, uuid, thumb)
        return if (file.isFile) PhotoContent(file.readBytes(), "image/jpeg") else null
    }

    override fun add(bytes: ByteArray, caption: String?, takenAt: Instant?): PhotoItem {
        val processed = ImageProcessing.process(bytes)
        val size = (processed.jpeg.size + processed.thumb.size).toLong()
        if (usedBytes() + size > PhotoFiles.quotaBytes) throw QuotaExceededException()
        val id = UUID.randomUUID()
        val dir = PhotoFiles.dir(coupleId).also { it.mkdirs() }
        File(dir, "$id.jpg").writeBytes(processed.jpeg)
        File(dir, "$id.thumb.jpg").writeBytes(processed.thumb)
        return try {
            transaction {
                Photos.insert {
                    it[Photos.id] = id
                    it[Photos.coupleId] = this@OwnPhotoSource.coupleId
                    it[uploadedBy] = viewerId
                    it[Photos.caption] = caption
                    it[Photos.takenAt] = takenAt
                    it[width] = processed.width
                    it[height] = processed.height
                    it[Photos.bytes] = size
                }
                Photos.select { Photos.id eq id }.single().toItem()
            }
        } catch (e: Exception) {
            File(dir, "$id.jpg").delete(); File(dir, "$id.thumb.jpg").delete()
            throw e
        }
    }

    override fun remove(id: String): Boolean {
        val uuid = idOrNull(id) ?: return false
        // Lokale Kopie: Innerhalb von deleteWhere würde "coupleId" sonst die Spalte der Tabelle meinen (Bedingung immer wahr)
        val owner = coupleId
        val deleted = transaction { Photos.deleteWhere { it.run { (Photos.id eq uuid) and (Photos.coupleId eq owner) } } } > 0
        if (deleted) {
            PhotoFiles.file(coupleId, uuid, false).delete()
            PhotoFiles.file(coupleId, uuid, true).delete()
        }
        return deleted
    }

    override fun setCaption(id: String, caption: String?): Boolean {
        val uuid = idOrNull(id) ?: return false
        return transaction { Photos.update({ (Photos.id eq uuid) and (Photos.coupleId eq coupleId) }) { it[Photos.caption] = caption } } > 0
    }
}
