package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

/**
 * Buchungen des Punktesystems. Der Stand einer Person ist die Summe ihrer Buchungen, es wird nie etwas überschrieben (nur [reverted] markiert,
 * was ein Zurücksetzen zurückgenommen hat). [kind]: `activity` (Punkte für Gemeinsames), `gift` und `deduct` (vom Partner), `purchase` und `refund`
 * (Shop), `amends` (bestätigte Wiedergutmachung) und `reset` (Gegenbuchung des Zurücksetzens). [actorId] ist die Person, die gebucht hat
 * (der Partner bei Geschenk, Abzug, Wiedergutmachung, Zurücksetzen), bei Aktivitäten und Käufen null. [ref] macht Aktivitäten idempotent
 * (`streak:<Tag>`, `daily:<Tag>`, `quiz:<Paket>`, `pet:<Tag>:<n>`, `hug:<Minute>`) und verweist sonst auf Kauf, Zubehör oder Wiedergutmachung.
 * Bewusst ohne Fremdschlüssel (wie Events und Listen): Konto- und Paarlöschung räumen gezielt auf (siehe deletePointsData).
 */
object PointEntries : UUIDTable("point_entries") {
    val coupleId = uuid("couple_id").index()
    val userId = uuid("user_id").index()
    val actorId = uuid("actor_id").nullable()
    val kind = varchar("kind", 12)
    val amount = integer("amount")
    val reason = varchar("reason", 60).default("")
    val joke = bool("joke").default(false)
    val ref = varchar("ref", 64).nullable()
    val reverted = bool("reverted").default(false)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(userId, ref)
    }
}

/** Ein Angebot im Shop: [ownerId] bietet dem Partner etwas an, das dieser mit Punkten kaufen kann („Massage“, 50). */
object ShopOffers : UUIDTable("shop_offers") {
    val coupleId = uuid("couple_id").index()
    val ownerId = uuid("owner_id")
    val title = varchar("title", 40)
    val price = integer("price")
    /** Ein Angebot, das beim Kauf als Gutschein (BonBon) ausgestellt wird; die Ausstellung macht die App des Anbietenden. */
    val voucher = bool("voucher").default(false)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}

/** Ein Kauf eines Angebots. [title] und [price] sind der Stand beim Kauf (das Angebot kann sich danach ändern). [status]: `open`, `fulfilled`, `returned`. */
object ShopPurchases : UUIDTable("shop_purchases") {
    val coupleId = uuid("couple_id").index()
    val buyerId = uuid("buyer_id")
    val ownerId = uuid("owner_id")
    val title = varchar("title", 40)
    val price = integer("price")
    val status = varchar("status", 12).default("open")
    /** Stand des Angebots beim Kauf: ein Gutschein, den der Anbietende noch ausstellen muss. */
    val voucher = bool("voucher").default(false)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val resolvedAt = timestamp("resolved_at").nullable()
}

/** Gekauftes Zubehör fürs Wohnzimmer. Gehört dem Paar, bezahlt hat [buyerId]. */
object CoupleItems : UUIDTable("couple_items") {
    val coupleId = uuid("couple_id").index()
    val itemKey = varchar("item_key", 24)
    val buyerId = uuid("buyer_id")
    val price = integer("price")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(coupleId, itemKey)
    }
}

/**
 * Der Look von Zimmer und Tier: je Rubrik ([slot], z. B. `wall`, `chair`, `coat`) der gewählte Eintrag [pick] (die Kennung ohne Rubrik, z. B. `sage`).
 * Ohne Zeile gilt der Standard der Rubrik. Beide Personen dürfen wählen (ohne Freigabe, die letzte Wahl gilt), gewählt werden kann nur, was dem Paar gehört.
 */
object CoupleLook : UUIDTable("couple_look") {
    val coupleId = uuid("couple_id").index()
    val slot = varchar("slot", 12)
    val pick = varchar("pick", 16)
    val updatedBy = uuid("updated_by").nullable()
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(coupleId, slot)
    }
}

/**
 * Eine Überraschung: [giverId] kauft [itemKey] für das Paar, aber das Stück erscheint erst, wenn [receiverId] das Paket auspackt. Bis dahin sind
 * die Punkte abgebucht, und das Paket steht als Geschenk im Zimmer. [status]: `open`, `opened` (ausgepackt, das Stück gehört jetzt dem Paar) und
 * `cancelled` (der Schenkende hat es zurückgenommen, die Punkte kommen zurück). Der Gruß [message] steht nie in einer Push-Meldung.
 */
object ShopGifts : UUIDTable("shop_gifts") {
    val coupleId = uuid("couple_id").index()
    val giverId = uuid("giver_id")
    val receiverId = uuid("receiver_id")
    val itemKey = varchar("item_key", 24)
    val price = integer("price")
    val message = varchar("message", 60).default("")
    val status = varchar("status", 12).default("open")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val resolvedAt = timestamp("resolved_at").nullable()
}

/**
 * Eine Wiedergutmachung: [proposerId] schlägt [debtorId] etwas Gutes vor (z. B. beim Abziehen). [kind] ist ein Eintrag des Katalogs
 * (`date`, `breakfast` …) oder `custom` mit eigenem [title]. [status]: `open`, `reported` (erledigt gemeldet), `confirmed`, `cancelled`.
 * Bei der Bestätigung bekommt [debtorId] die [points] gutgeschrieben.
 */
object Amends : UUIDTable("amends") {
    val coupleId = uuid("couple_id").index()
    val debtorId = uuid("debtor_id")
    val proposerId = uuid("proposer_id")
    val kind = varchar("kind", 16)
    val title = varchar("title", 40).default("")
    val points = integer("points")
    val status = varchar("status", 12).default("open")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val reportedAt = timestamp("reported_at").nullable()
    val confirmedAt = timestamp("confirmed_at").nullable()
}

/**
 * Ein Wunsch auf dem Wunschzettel: [ownerId] würde sich darüber freuen, die andere Person kann ihn erfüllen (ohne Preis, nie gezählt oder verglichen).
 * [status]: `open` oder `fulfilled` ([fulfilledBy], [fulfilledAt], mit [voucher] als Gutschein über BonBon). Zurückgezogene Wünsche werden gelöscht.
 */
object Wishes : UUIDTable("wishes") {
    val coupleId = uuid("couple_id").index()
    val ownerId = uuid("owner_id")
    val title = varchar("title", 40)
    val status = varchar("status", 12).default("open")
    val voucher = bool("voucher").default(false)
    val fulfilledBy = uuid("fulfilled_by").nullable()
    val fulfilledAt = timestamp("fulfilled_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}
