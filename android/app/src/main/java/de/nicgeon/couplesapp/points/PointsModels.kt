package de.nicgeon.couplesapp.points

import kotlinx.serialization.Serializable

/** Die Werte des Punktesystems; sie kommen vom Server mit der Übersicht, damit Anzeige und Buchung übereinstimmen. */
@Serializable
data class PointRules(
    val streak: Int = 5, val daily: Int = 3, val quiz: Int = 5, val pet: Int = 1, val petPerDay: Int = 3, val hug: Int = 2, val activityCap: Int = 20,
    val giftMax: Int = 100, val priceMin: Int = 5, val priceMax: Int = 500, val offersMax: Int = 12, val reasonMax: Int = 60, val titleMax: Int = 40, val resetHours: Int = 24
)

/** Eine Buchung auf dem eigenen Stand. [byPartner]: der Partner hat sie gebucht. [ref] siehe Backend (`streak:…`, `purchase:…`, `amends:<id>:<art>`, `item:<zubehör>`). */
@Serializable
data class PointEntry(
    val id: String, val kind: String, val amount: Int, val reason: String = "", val joke: Boolean = false, val byPartner: Boolean = false,
    val ref: String? = null, val reverted: Boolean = false, val createdAt: String = ""
)

/** [mine]: ich schulde es; sonst habe ich die Wiedergutmachung vorgeschlagen. [status]: open, reported. */
@Serializable
data class Amends(val id: String, val kind: String, val title: String = "", val points: Int, val status: String, val mine: Boolean, val createdAt: String = "")

@Serializable
data class ResetPreview(val current: Int, val after: Int, val entries: List<PointEntry> = emptyList())

@Serializable
data class PointsOverview(
    val balance: Int, val partnerBalance: Int, val history: List<PointEntry> = emptyList(), val amends: List<Amends> = emptyList(),
    val resetPreview: ResetPreview? = null, val rules: PointRules = PointRules(), val items: List<String> = emptyList()
)

/** Stand und gekauftes Zubehör, genug für die Startseite. */
@Serializable
data class PointsSummary(val balance: Int, val items: List<String> = emptyList())

@Serializable
data class AmendsRequest(val kind: String, val title: String = "", val points: Int)

@Serializable
data class GiveRequest(val kind: String, val amount: Int, val reason: String = "", val joke: Boolean = false, val amends: AmendsRequest? = null)

/** [voucher]: beim Kauf stellt der Anbietende einen Gutschein bei BonBon aus (Reiter „Gutscheine“ des Shops). */
@Serializable
data class Offer(val id: String, val title: String, val price: Int, val voucher: Boolean = false)

@Serializable
data class Purchase(val id: String, val title: String, val price: Int, val status: String, val mine: Boolean, val createdAt: String = "", val voucher: Boolean = false)

@Serializable
data class ShopItem(val key: String, val price: Int, val owned: Boolean = false, val boughtByMe: Boolean = false)

@Serializable
data class ShopOverview(
    val balance: Int, val partnerOffers: List<Offer> = emptyList(), val myOffers: List<Offer> = emptyList(), val purchases: List<Purchase> = emptyList(),
    val items: List<ShopItem> = emptyList(), val rules: PointRules = PointRules()
)

@Serializable
data class OfferRequest(val title: String, val price: Int, val voucher: Boolean? = null)

@Serializable
data class BuyRequest(val offerId: String)
