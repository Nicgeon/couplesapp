package com.couplesapp.routes

import com.couplesapp.models.CoupleItems
import com.couplesapp.models.CoupleLook
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

/**
 * Die Rubriken des Zimmer-Shops neben dem Zubehör ([PointRules.ITEMS]): Wände, Böden, Teppiche, Fensterblick, Lampenschirme, Rahmen, Sessel, Fellfarben
 * und Haustier-Outfits. Von jeder Rubrik ist immer genau ein Eintrag aktiv ([Slot.default], wenn nichts gewählt ist). Der Standard kostet nichts und
 * steht immer zur Wahl; alles andere gehört nach dem Kauf dem Paar und lässt sich jederzeit kostenlos wechseln.
 *
 * Der Schlüssel eines gekauften Eintrags in `couple_items` ist `<rubrik>:<kennung>` (`wall:sage`). Neue Einträge hier ergänzen, in der App zeichnen und
 * mit Namen (`points_item_<rubrik>_<kennung>`) in beiden Sprachen versehen; eine neue Rubrik braucht außerdem einen Platz im Look der Szene.
 */
object ShopCatalog {
    class Slot(val key: String, val default: String, val items: Map<String, Int>)

    val SLOTS: List<Slot> = listOf(
        Slot(
            "wall", "lilac", linkedMapOf(
                "sage" to 40, "blush" to 40, "sky" to 40, "butter" to 40, "clay" to 40, "mint" to 40, "cloud" to 40,
                // Tapeten
                "stripes" to 60, "dots" to 60
            )
        ),
        Slot("floor", "planks", linkedMapOf("oak" to 50, "herring" to 60, "checker" to 50, "terra" to 50, "slate" to 50)),
        Slot("rug", "oval", linkedMapOf("rosy" to 30, "round" to 30, "striped" to 35, "heart" to 45)),
        Slot("window", "sky", linkedMapOf("meadow" to 50, "autumn" to 50, "winter" to 50, "blossom" to 60, "sea" to 60, "city" to 60)),
        Slot("lamp", "dome", linkedMapOf("globe" to 35, "lantern" to 35, "cone" to 35, "bell" to 35, "basket" to 45)),
        Slot("frame", "wood", linkedMapOf("white" to 25, "gold" to 40, "black" to 25, "polaroid" to 30)),
        Slot("chair", "classic", linkedMapOf("wing" to 90, "beanbag" to 70, "wicker" to 100, "rocker" to 110, "boucle" to 120)),
        Slot("coat", "honey", linkedMapOf("cinnamon" to 50, "silver" to 50, "cream" to 50, "night" to 60, "lavender" to 90, "mint" to 90, "rose" to 90)),
        Slot("outfit", "none", linkedMapOf("beanie" to 40, "scarf" to 40, "bow" to 30, "shades" to 40, "crown" to 60, "collar" to 35, "wreath" to 50, "glasses" to 45))
    )

    private val bySlot = SLOTS.associateBy { it.key }

    fun slot(key: String): Slot? = bySlot[key]

    fun key(slot: String, id: String) = "$slot:$id"

    /** Alle kaufbaren Einträge der Rubriken: Schlüssel zu Preis, in der Reihenfolge der Rubriken. */
    val PRICES: Map<String, Int> = LinkedHashMap<String, Int>().also { m -> SLOTS.forEach { s -> s.items.forEach { (id, price) -> m[key(s.key, id)] = price } } }

    /** Preis eines Zubehörs oder eines Eintrags der Rubriken; null, wenn es das nicht gibt. */
    fun price(itemKey: String): Int? = PointRules.ITEMS[itemKey] ?: PRICES[itemKey]

    /** Darf [id] in der Rubrik [slot] gewählt werden? Der Standard immer, sonst nur, was dem Paar gehört ([owned] sind die Schlüssel in `couple_items`). */
    fun pickable(slot: String, id: String, owned: Set<String>): Boolean {
        val s = bySlot[slot] ?: return false
        return id == s.default || (id in s.items && key(slot, id) in owned)
    }
}

/**
 * Einmalig und idempotent beim Start: Der frühere Zubehör-Teppich `rug` (Teppich in Rosé) ist jetzt der Teppich `rug:rosy` in der Rubrik Teppiche.
 * Wer ihn schon hatte, behält ihn, und er bleibt angewendet, denn früher war er sofort sichtbar.
 */
fun migrateRosyRug() {
    transaction {
        val couples = CoupleItems.select { CoupleItems.itemKey eq "rug" }.map { it[CoupleItems.coupleId] }
        couples.forEach { cid ->
            CoupleItems.update({ (CoupleItems.coupleId eq cid) and (CoupleItems.itemKey eq "rug") }) { it[itemKey] = ShopCatalog.key("rug", "rosy") }
            val picked = CoupleLook.select { (CoupleLook.coupleId eq cid) and (CoupleLook.slot eq "rug") }.count() > 0
            if (!picked) CoupleLook.insert {
                it[coupleId] = cid
                it[slot] = "rug"
                it[pick] = "rosy"
            }
        }
    }
}
