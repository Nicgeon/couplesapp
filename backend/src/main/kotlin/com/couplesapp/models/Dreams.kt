package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Ein gemeinsamer Traum der Pinnwand (Roadmap Punkt 21): gehört dem Paar, beide dürfen ihn ändern. [horizon] `year`, `five` oder `someday`, [category]
 * `travel`, `exp`, `home`, `learn`, `family` oder `other`, [status] `dream`, `plan` (mit Termin als Countdown [countdownId]) oder `lived` (an [livedOn],
 * mit einem Foto der Erinnerungen [photoId]). Nichts läuft ab.
 */
object Dreams : UUIDTable("dreams") {
    val coupleId = uuid("couple_id").index()
    val createdBy = uuid("created_by")
    val title = varchar("title", 80)
    val category = varchar("category", 12).default("other")
    val horizon = varchar("horizon", 8).default("someday")
    val status = varchar("status", 8).default("dream")
    val countdownId = uuid("countdown_id").nullable()
    val livedOn = date("lived_on").nullable()
    val photoId = varchar("photo_id", 64).nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
}

/** Ein persönliches Ziel einer Person ([ownerId]), ohne Frist; [step] ist der nächste kleine Schritt. [status] `open` oder `done`. */
object Goals : UUIDTable("goals") {
    val coupleId = uuid("couple_id").index()
    val ownerId = uuid("owner_id")
    val title = varchar("title", 80)
    val step = varchar("step", 120).default("")
    val status = varchar("status", 8).default("open")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val doneAt = timestamp("done_at").nullable()
}

/** Anfeuern: eine feste Reaktion ([kind] `can`, `proud`, `help`) der anderen Person auf ein Ziel; nie ein freier Text. */
object GoalCheers : UUIDTable("goal_cheers") {
    val goalId = uuid("goal_id").index()
    val coupleId = uuid("couple_id").index()
    val fromId = uuid("from_id")
    val kind = varchar("kind", 8)
    val day = date("day")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}

/** Ein geführtes Jahresgespräch: je Paar und Jahrestag ([occurrence]) höchstens eins; [years] ist das Jahr der Beziehung, das gefeiert wurde. */
object YearTalks : UUIDTable("year_talks") {
    val coupleId = uuid("couple_id").index()
    val occurrence = date("occurrence")
    val years = integer("years")
    val doneBy = uuid("done_by")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}
