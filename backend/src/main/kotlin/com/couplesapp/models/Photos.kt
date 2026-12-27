package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.CurrentTimestamp
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Foto im eigenen Speicher eines Paars (Quelle "own"). Die Dateien liegen unter PHOTO_DIR/<couple_id>/<id>.jpg und
 * <id>.thumb.jpg. Bewusst ohne Fremdschlüssel: Löschen von Konto oder Paar räumt Zeilen und Dateien gemeinsam auf.
 */
object Photos : UUIDTable("photos") {
    val coupleId = uuid("couple_id").index()
    val uploadedBy = uuid("uploaded_by")
    val caption = varchar("caption", 200).nullable()
    // Aufnahmezeit laut Gerät (vor dem Entfernen der Metadaten); null = unbekannt, dann zählt createdAt
    val takenAt = timestamp("taken_at").nullable()
    val width = integer("width")
    val height = integer("height")
    val bytes = long("bytes")
    // SHA-256 der Originaldatei, um dasselbe Bild nicht zweimal zu speichern (nachträglich ergänzt, daher nullable)
    val contentHash = varchar("content_hash", 64).nullable().index()
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
}

/** Welche Quelle ein Paar für Fotos nutzt: eigener Speicher oder eine Immich-Instanz (Schlüssel verschlüsselt). */
object PhotoSources : UUIDTable("photo_sources") {
    val coupleId = uuid("couple_id").uniqueIndex()
    val type = varchar("type", 12).default("own")
    val immichUrl = varchar("immich_url", 500).nullable()
    val immichKeyEnc = text("immich_key_enc").nullable()
    val immichAlbumId = varchar("immich_album_id", 64).nullable()
    val immichAlbumName = varchar("immich_album_name", 200).nullable()
    val updatedAt = timestamp("updated_at").defaultExpression(CurrentTimestamp())
}

/**
 * Ein offener Vorschlag für die Fotoquelle des Paars: Eine Person füllt aus (z. B. die Immich-Daten), die andere nimmt an. Ändert die andere ihn,
 * ersetzt ihre Fassung den Vorschlag und die erste Person wird erneut gefragt. Bis zur Annahme gilt die bisherige Quelle. Der Schlüssel liegt
 * verschlüsselt wie in [PhotoSources] und wird nie zurückgegeben.
 */
object PhotoSourceProposals : UUIDTable("photo_source_proposals") {
    val coupleId = uuid("couple_id").uniqueIndex()
    val proposedBy = uuid("proposed_by")
    val type = varchar("type", 12)
    val immichUrl = varchar("immich_url", 500).nullable()
    val immichKeyEnc = text("immich_key_enc").nullable()
    val immichAlbumId = varchar("immich_album_id", 64).nullable()
    val immichAlbumName = varchar("immich_album_name", 200).nullable()
    val createdAt = timestamp("created_at").defaultExpression(CurrentTimestamp())
}
