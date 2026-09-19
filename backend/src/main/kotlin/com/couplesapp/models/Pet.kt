package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp

/** Ein Haustier pro Paar (nicht pro Nutzer) - uniqueIndex analog zu Moods.userId. */
object Pets : UUIDTable("pets") {
    val coupleId = reference("couple_id", Couples).uniqueIndex()
    val name = varchar("name", 50).default("Euer Haustier")
    val species = varchar("species", 10).default("cat")
    val hunger = integer("hunger").default(100)
    val happiness = integer("happiness").default(100)
    // Nullable statt eines Erstellungs-Zeitstempels als Default, damit ein
    // frisch angelegtes Haustier sofort gefüttert werden kann, statt schon
    // die Abklingzeit ab dem Anlegen abwarten zu müssen (siehe PetRoutes.kt).
    val lastFedAt = timestamp("last_fed_at").nullable()
    val lastPlayedAt = timestamp("last_played_at").nullable()
    val lastPetAt = timestamp("last_pet_at").nullable()
}
