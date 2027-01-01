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

    private fun name(id: UUID, thumb: Boolean) = if (thumb) "$id.thumb.jpg" else "$id.jpg"

    /** Schreibt eine Foto-Datei verschlüsselt (erst in eine Zwischendatei, dann umbenennen). */
    fun write(coupleId: UUID, id: UUID, thumb: Boolean, plain: ByteArray) {
        val target = file(coupleId, id, thumb)
        target.parentFile.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(PhotoFileCrypto.encrypt(coupleId, name(id, thumb), plain))
        java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    }

    /** Liest und entschlüsselt eine Foto-Datei; null, wenn sie fehlt oder sich nicht entschlüsseln lässt. */
    fun read(coupleId: UUID, id: UUID, thumb: Boolean): ByteArray? {
        val f = file(coupleId, id, thumb)
        if (!f.isFile) return null
        return PhotoFileCrypto.decrypt(coupleId, name(id, thumb), f.readBytes())
    }

    /**
     * Beim Start: prüft, ob der Schlüssel noch zu den vorhandenen Dateien passt (Probedatei `.keycheck`), und verschlüsselt
     * ältere Fotos, die noch als einfache JPEG-Dateien liegen. Wirft bei geändertem Schlüssel, damit nichts vermischt wird.
     */
    fun startup(rootDir: File = root, secret: String = PhotoFileCrypto.secret()): Int {
        val probeCouple = UUID(0, 0)
        val probe = File(rootDir, ".keycheck")
        if (probe.isFile) {
            val ok = PhotoFileCrypto.decrypt(probeCouple, ".keycheck", probe.readBytes(), secret)?.let { String(it) == "ok" } == true
            check(ok) {
                "Der Schlüssel für die Fotos hat sich geändert (PHOTO_KEY / SECRETS_KEY / JWT_SECRET). Die vorhandenen Fotos wären unlesbar. " +
                    "Setze SECRETS_KEY auf den bisherigen Wert (z. B. das alte JWT_SECRET), bevor du das Geheimnis wechselst."
            }
        } else {
            runCatching { rootDir.mkdirs(); probe.writeBytes(PhotoFileCrypto.encrypt(probeCouple, ".keycheck", "ok".toByteArray(), secret)) }
        }
        var migrated = 0
        rootDir.listFiles { f -> f.isDirectory }?.forEach { dir ->
            val couple = runCatching { UUID.fromString(dir.name) }.getOrNull() ?: return@forEach
            dir.listFiles { f -> f.isFile && f.name.endsWith(".jpg") }?.forEach { f ->
                runCatching {
                    val data = f.readBytes()
                    if (PhotoFileCrypto.isEncrypted(data)) return@runCatching
                    val enc = PhotoFileCrypto.encrypt(couple, f.name, data, secret)
                    check(PhotoFileCrypto.decrypt(couple, f.name, enc, secret)?.contentEquals(data) == true)
                    val tmp = File(dir, f.name + ".tmp")
                    tmp.writeBytes(enc)
                    java.nio.file.Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
                    migrated++
                }
            }
        }
        return migrated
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

    override fun count(): Int = transaction { Photos.select { Photos.coupleId eq coupleId }.count().toInt() }

    override fun random(): PhotoItem? = transaction {
        Photos.select { Photos.coupleId eq coupleId }.orderBy(org.jetbrains.exposed.sql.Random()).limit(1).firstOrNull()?.toItem()
    }

    private fun idOrNull(id: String): UUID? = runCatching { UUID.fromString(id) }.getOrNull()

    override fun content(id: String, thumb: Boolean): PhotoContent? {
        val uuid = idOrNull(id) ?: return null
        // Der Pfad entsteht nur aus Paar-ID und Foto-ID aus der Datenbank, nie aus Eingaben
        val exists = transaction { Photos.select { (Photos.id eq uuid) and (Photos.coupleId eq coupleId) }.any() }
        if (!exists) return null
        return PhotoFiles.read(coupleId, uuid, thumb)?.let { PhotoContent(it, "image/jpeg") }
    }

    override fun add(bytes: ByteArray, caption: String?, takenAt: Instant?): PhotoItem {
        // Gleiches Bild schon da? Dann nichts Neues speichern, sondern das bestehende zurückgeben.
        val hash = PhotoHash.of(bytes)
        transaction { Photos.select { (Photos.coupleId eq coupleId) and (Photos.contentHash eq hash) }.firstOrNull()?.toItem() }
            ?.let { return it.copy(duplicate = true) }
        val processed = ImageProcessing.process(bytes)
        val size = (processed.jpeg.size + processed.thumb.size).toLong()
        if (usedBytes() + size > PhotoFiles.quotaBytes) throw QuotaExceededException()
        val id = UUID.randomUUID()
        val dir = PhotoFiles.dir(coupleId)
        PhotoFiles.write(coupleId, id, false, processed.jpeg)
        PhotoFiles.write(coupleId, id, true, processed.thumb)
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
                    it[contentHash] = hash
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
