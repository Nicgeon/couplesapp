package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * Die Haustiere eines Paars (nicht pro Nutzer). [ord] nummeriert sie in der Reihenfolge ihres Einzugs: 0 ist das erste Tier. Es zieht von selbst ein,
 * gilt für Apps, die nur ein Tier kennen, und trägt, was am Paar hängt (Streak-Abzug, Streak-Meldung; Fell und Outfit stehen im Look des Paars).
 * Der eindeutige Index auf [coupleId] aus der Zeit mit einem Tier fällt beim Start weg (siehe dropSinglePetConstraint).
 */
object Pets : UUIDTable("pets") {
    val coupleId = reference("couple_id", Couples)
    val ord = integer("ord").default(0)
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

    // Aktuelle Aktion: "FEED" | "PLAY" | "PAT", wer sie ausführt und bis wann sie dauert.
    val activity = varchar("activity", 10).nullable()
    val activityBy = uuid("activity_by").nullable()
    val activityEndsAt = timestamp("activity_ends_at").nullable()
    // Bis dahin sind alle Aktionen gesperrt (Dauer der Aktion plus kurzes Abklingen)
    val busyUntil = timestamp("busy_until").nullable()
    // Letzte Zuwendung durch eines der beiden; null = noch nie (gilt ab Anlegen)
    val lastCareAt = timestamp("last_care_at").nullable()
    // Gesetzt, solange das Tier weggelaufen ist
    val awaySince = timestamp("away_since").nullable()
    // Höchste schon gemeldete Stufe (0 = keine, 1 = hungrig, 2 = traurig, 3 = weg), damit jede Warnung nur einmal kommt
    val warnedStage = integer("warned_stage").default(0)

    // Wie viele Streak-Tage durch das Locken mit einem Pflanzenstück abgezogen wurden, und an welchem Tag das zuletzt war.
    // Gilt nur für die Streak-Serie, in der dieser Tag liegt (siehe effectiveStreak).
    val streakSpent = integer("streak_spent").default(0)
    val streakSpentDay = date("streak_spent_day").nullable()

    // Zuletzt gemeldeter Zustand der Streak-Pflanze ("<letzter gemeinsamer Tag>:<Stufe>"), damit jede Warnung nur einmal kommt
    val streakNotice = varchar("streak_notice", 40).nullable()

    // Wachstum (siehe PetGrowthMath, Werte in Hundertsteln): Stand, Grundtempo, bis zu welchem Tag eingerechnet ist,
    // die Pflegen des laufenden Tags und der Tag der Adoption (null = Tier aus der Zeit vor dem Wachstum, backfillPetGrowth rechnet nach)
    val growth = integer("growth").default(0)
    val growthBase = integer("growth_base").default(100)
    val growthDay = date("growth_day").nullable()
    val careDay = date("care_day").nullable()
    val careCount = integer("care_count").default(0)
    val adoptedAt = timestamp("adopted_at").nullable()

    // Fellfarbe und Outfit der weiteren Tiere (Kennungen der Rubriken coat und outfit); null = Standard. Das erste Tier trägt den Look des Paars (CoupleLook).
    val coat = varchar("coat", 16).nullable()
    val outfit = varchar("outfit", 16).nullable()

    init {
        uniqueIndex(coupleId, ord)
    }
}
