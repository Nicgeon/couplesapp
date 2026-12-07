package de.nicgeon.couplesapp.points

import kotlinx.serialization.Serializable

/**
 * Die Werte des Sparschweins; sie kommen vom Server mit der Übersicht, damit Anzeige und Buchung übereinstimmen. [streak], [quiz] und [game] gelten je Person
 * (der gemeinsame Tag bringt dem Sparschwein also das Doppelte), [daily] je Antwort, [activityCap] je Person und Tag.
 */
@Serializable
data class PointRules(
    val streak: Int = 5, val daily: Int = 3, val quiz: Int = 5, val game: Int = 3, val activityCap: Int = 20, val adventure: Int = 10,
    val reasonMax: Int = 60, val titleMax: Int = 40, val wishesMax: Int = 20
)

/**
 * Eine Buchung im Sparschwein. [byPartner]: der Partner hat sie ausgelöst (z. B. einen Kauf); gemeinsame Aktivitäten fasst der Server zu einer Zeile
 * zusammen (false). [ref] siehe Backend (`streak:…`, `game:<id>`, `item:<zubehör>`, `gift:<id>` …), bei Partien steht die Art des Spiels in [reason].
 * Ältere Buchungen (Schenken, Abziehen, Wiedergutmachung, Zurücksetzen) bleiben im Verlauf stehen.
 */
@Serializable
data class PointEntry(
    val id: String, val kind: String, val amount: Int, val reason: String = "", val joke: Boolean = false, val byPartner: Boolean = false,
    val ref: String? = null, val reverted: Boolean = false, val createdAt: String = ""
)

/** Was diese Woche (ab Montag) ins Sparschwein kam: Punkte und wie viele gemeinsame Tage, Antworten, Quizze und Partien dahinterstehen. */
@Serializable
data class PointsWeek(val points: Int = 0, val days: Int = 0, val daily: Int = 0, val quiz: Int = 0, val games: Int = 0, val adventures: Int = 0)

/** Das gemeinsame Sparschwein: [balance] gilt für beide. */
@Serializable
data class PointsOverview(
    val balance: Int, val history: List<PointEntry> = emptyList(), val rules: PointRules = PointRules(), val items: List<String> = emptyList(),
    val look: Map<String, String> = emptyMap(), val gifts: List<ShopGift> = emptyList(), val week: PointsWeek = PointsWeek()
)

/** Eine ungeöffnete Überraschung: [fromMe] habe ich sie gekauft (sonst ist sie für mich). Was drin ist, steht in [key]; die Szene zeigt nur das Paket. */
@Serializable
data class ShopGift(val id: String, val key: String, val fromMe: Boolean, val message: String = "", val createdAt: String = "")

/** Stand, gekauftes Zubehör und Einträge, der gewählte Look je Rubrik (der Standard fehlt) und die Pakete im Zimmer: genug für die Startseite. */
@Serializable
data class PointsSummary(
    val balance: Int, val items: List<String> = emptyList(), val look: Map<String, String> = emptyMap(), val gifts: List<ShopGift> = emptyList()
) {
    /** Der Look der Szenen; ein Server vor der Erweiterung kennt nur den alten Teppich `rug` (Rosé), der damals sofort sichtbar war. */
    val shopLook: ShopLook get() = ShopLook.of(look, items)
}

@Serializable
data class ShopItem(val key: String, val price: Int, val owned: Boolean = false, val boughtByMe: Boolean = false)

@Serializable
data class ShopOverview(
    val balance: Int, val items: List<ShopItem> = emptyList(), val rules: PointRules = PointRules(),
    val look: Map<String, String> = emptyMap(), val gifts: List<ShopGift> = emptyList()
) {
    /** Der Look der Szenen; ein Server vor der Erweiterung kennt nur den alten Teppich (siehe [ShopLook.of]). */
    val shopLook: ShopLook get() = ShopLook.of(look, items.filter { it.owned }.map { it.key })
}

/** Wählt den Eintrag einer Rubrik; [item] leer = der Standard der Rubrik. */
@Serializable
data class LookRequest(val slot: String, val item: String = "")

/** Kauf eines Zubehörs oder Eintrags; mit [gift] als Überraschung für die andere Person, [message] ist der kurze Gruß dazu. */
@Serializable
data class ItemBuyRequest(val gift: Boolean = false, val message: String = "")

/** Ein Wunsch: [mine] ist meiner (sonst der des Partners); [status] open oder fulfilled, erfüllt von mir ([fulfilledByMe]) oder dem Partner, mit [voucher] als Gutschein. */
@Serializable
data class Wish(
    val id: String, val title: String, val mine: Boolean, val status: String = "open", val voucher: Boolean = false, val fulfilledByMe: Boolean = false,
    val createdAt: String = "", val fulfilledAt: String? = null
)

/** Der Wunschzettel: meine offenen Wünsche, die offenen des Partners und die zuletzt erfüllten beider (neueste zuerst). */
@Serializable
data class WishesOverview(
    val mine: List<Wish> = emptyList(), val partner: List<Wish> = emptyList(), val fulfilled: List<Wish> = emptyList(), val max: Int = 20, val titleMax: Int = 40
)

@Serializable
data class WishRequest(val title: String)

@Serializable
data class FulfillRequest(val voucher: Boolean = false)
