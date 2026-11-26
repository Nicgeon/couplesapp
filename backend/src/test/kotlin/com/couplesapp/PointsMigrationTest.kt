package com.couplesapp

import com.couplesapp.db.DatabaseFactory
import com.couplesapp.models.Amends
import com.couplesapp.models.PointEntries
import com.couplesapp.models.ShopOffers
import com.couplesapp.models.ShopPurchases
import com.couplesapp.models.Wishes
import com.couplesapp.routes.PointsEngine
import com.couplesapp.routes.migrateSharedPoints
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.Assume.assumeTrue
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Der Übergang zum gemeinsamen Sparschwein (Roadmap Punkt 20) gegen eine echte Postgres-Datenbank: Er läuft bei jedem Start über die Daten aller Paare,
 * muss also wiederholbar sein und darf nichts doppelt buchen. Läuft nur mit `COUNTDOWN_DB_TEST=1` und den üblichen `DB_URL`, `DB_USER`, `DB_PASSWORD`.
 */
class PointsMigrationTest {
    @Test fun `Offene Kaeufe werden Wuensche mit Rueckbuchung, Wiedergutmachungen schliessen, Angebote fallen weg`() {
        assumeTrue("Nur mit Test-Datenbank (COUNTDOWN_DB_TEST=1)", System.getenv("COUNTDOWN_DB_TEST") == "1")
        DatabaseFactory.init()
        val couple = UUID.randomUUID()
        val anna = UUID.randomUUID()
        val ben = UUID.randomUUID()
        transaction {
            // Früher: zwei Stände, Ben hatte 100, Anna 30; Ben hat eine Massage (50) gekauft, noch offen, und Kino (20) schon eingelöst
            PointEntries.insert { it[coupleId] = couple; it[userId] = ben; it[actorId] = anna; it[kind] = "gift"; it[amount] = 100 }
            PointEntries.insert { it[coupleId] = couple; it[userId] = anna; it[kind] = "activity"; it[amount] = 30; it[ref] = "daily:x" }
            PointEntries.insert { it[coupleId] = couple; it[userId] = ben; it[kind] = "purchase"; it[amount] = -50 }
            PointEntries.insert { it[coupleId] = couple; it[userId] = ben; it[kind] = "purchase"; it[amount] = -20 }
            ShopOffers.insert { it[coupleId] = couple; it[ownerId] = anna; it[title] = "Massage"; it[price] = 50 }
            ShopPurchases.insert { it[coupleId] = couple; it[buyerId] = ben; it[ownerId] = anna; it[title] = "Massage"; it[price] = 50 }
            ShopPurchases.insert { it[coupleId] = couple; it[buyerId] = ben; it[ownerId] = anna; it[title] = "Kino"; it[price] = 20; it[status] = "fulfilled" }
            Amends.insert { it[coupleId] = couple; it[debtorId] = ben; it[proposerId] = anna; it[kind] = "breakfast"; it[points] = 20 }
            Amends.insert { it[coupleId] = couple; it[debtorId] = ben; it[proposerId] = anna; it[kind] = "date"; it[points] = 10; it[status] = "reported" }
            Amends.insert { it[coupleId] = couple; it[debtorId] = ben; it[proposerId] = anna; it[kind] = "walk"; it[points] = 5; it[status] = "confirmed" }
        }
        assertEquals(60, PointsEngine.balance(couple), "vorher: beide Stände zusammen")

        migrateSharedPoints()
        migrateSharedPoints()   // beim nächsten Start noch einmal: nichts doppelt

        assertEquals(110, PointsEngine.balance(couple), "der offene Kauf kommt zurück ins Sparschwein, einmal")
        val wishes = transaction { Wishes.select { Wishes.coupleId eq couple }.map { Triple(it[Wishes.ownerId], it[Wishes.title], it[Wishes.status]) } }
        assertEquals(listOf(Triple(ben, "Massage", "open")), wishes, "der offene Kauf ist ein Wunsch von Ben, einmal")
        val purchases = transaction { ShopPurchases.select { ShopPurchases.coupleId eq couple }.associate { it[ShopPurchases.title] to it[ShopPurchases.status] } }
        assertEquals(mapOf("Massage" to "converted", "Kino" to "fulfilled"), purchases, "der eingelöste Kauf bleibt im Verlauf")
        val amends = transaction { Amends.select { Amends.coupleId eq couple }.associate { it[Amends.kind] to it[Amends.status] } }
        assertEquals(mapOf("breakfast" to "closed", "date" to "closed", "walk" to "confirmed"), amends, "offene und gemeldete Wiedergutmachungen schließen, erledigte bleiben")
        assertEquals(0L, transaction { ShopOffers.select { ShopOffers.coupleId eq couple }.count() }, "Angebote gibt es nicht mehr")
        val refunds = transaction { PointEntries.select { (PointEntries.coupleId eq couple) and (PointEntries.kind eq "refund") }.map { it[PointEntries.userId] to it[PointEntries.amount] } }
        assertEquals(listOf(ben to 50), refunds, "die Rückbuchung steht bei Ben im Verlauf")
    }
}
