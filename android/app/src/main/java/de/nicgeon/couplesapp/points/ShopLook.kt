package de.nicgeon.couplesapp.points

/**
 * Die Rubriken des Zimmer-Shops neben dem Zubehör: Wand, Boden, Teppich, Fensterblick, Lampenschirm, Bilderrahmen, Sessel, Fellfarbe und Outfit.
 * Von jeder Rubrik gilt immer genau ein Eintrag (der Standard, wenn nichts gewählt ist). Reihenfolge und Kennungen müssen zu `ShopCatalog` im Backend passen;
 * die Preise liefert der Server mit dem Shop. Ein neuer Eintrag braucht Zeichnung, Namen `points_item_<rubrik>_<kennung>` (de und en) und hier die Kennung.
 */
/** Höchstens so viele ungeöffnete Überraschungen liegen gleichzeitig im Zimmer (wie `GIFTS_OPEN_MAX` im Backend). */
const val GIFTS_OPEN_MAX = 3

object ShopSlots {
    class Slot(val key: String, val default: String, val ids: List<String>) {
        /** Standard zuerst, dann die kaufbaren Einträge in der Reihenfolge des Shops. */
        val all: List<String> get() = listOf(default) + ids
    }

    const val WALL = "wall"
    const val FLOOR = "floor"
    const val RUG = "rug"
    const val WINDOW = "window"
    const val LAMP = "lamp"
    const val FRAME = "frame"
    const val CHAIR = "chair"
    const val COAT = "coat"
    const val OUTFIT = "outfit"

    val ALL: List<Slot> = listOf(
        Slot(WALL, "lilac", listOf("sage", "blush", "sky", "butter", "clay", "mint", "cloud", "stripes", "dots")),
        Slot(FLOOR, "planks", listOf("oak", "herring", "checker", "terra", "slate")),
        Slot(RUG, "oval", listOf("rosy", "round", "striped", "heart")),
        Slot(WINDOW, "sky", listOf("meadow", "autumn", "winter", "blossom", "sea", "city")),
        Slot(LAMP, "dome", listOf("globe", "lantern", "cone", "bell", "basket")),
        Slot(FRAME, "wood", listOf("white", "gold", "black", "polaroid")),
        Slot(CHAIR, "classic", listOf("wing", "beanbag", "wicker", "rocker", "boucle")),
        Slot(COAT, "honey", listOf("cinnamon", "silver", "cream", "night", "lavender", "mint", "rose")),
        Slot(OUTFIT, "none", listOf("beanie", "scarf", "bow", "shades", "crown", "collar", "wreath", "glasses"))
    )

    private val byKey = ALL.associateBy { it.key }

    fun slot(key: String): Slot? = byKey[key]

    /** Schlüssel eines Eintrags in `couple_items`, `wall:sage`. */
    fun itemKey(slot: String, id: String) = "$slot:$id"
}

/** Der gewählte Look des Paars: je Rubrik die Kennung des gewählten Eintrags. Fehlt eine Rubrik oder ist die Kennung unbekannt (neuere Server-Version), gilt der Standard. */
data class ShopLook(val picks: Map<String, String> = emptyMap()) {
    fun pick(slot: String): String {
        val s = ShopSlots.slot(slot) ?: return ""
        val id = picks[slot]
        return if (id != null && id in s.ids) id else s.default
    }

    val wall get() = pick(ShopSlots.WALL)
    val floor get() = pick(ShopSlots.FLOOR)
    val rug get() = pick(ShopSlots.RUG)
    val window get() = pick(ShopSlots.WINDOW)
    val lamp get() = pick(ShopSlots.LAMP)
    val frame get() = pick(ShopSlots.FRAME)
    val chair get() = pick(ShopSlots.CHAIR)
    val coat get() = pick(ShopSlots.COAT)
    val outfit get() = pick(ShopSlots.OUTFIT)

    /** Derselbe Look mit einem anderen Eintrag in einer Rubrik (für Vorschau und Wahl, ohne zu warten). */
    fun with(slot: String, id: String): ShopLook = ShopLook(picks + (slot to id))

    /** Der Look, wie ihn ein Tier trägt: Beim ersten sind Fell und Outfit die des Paars, jedes weitere hat eigene. */
    fun forPet(first: Boolean, coat: String, outfit: String): ShopLook = if (first) this else with(ShopSlots.COAT, coat).with(ShopSlots.OUTFIT, outfit)

    companion object {
        val Default = ShopLook()

        /**
         * Der Look aus den Angaben des Servers. Ein Server vor der Erweiterung kennt nur das alte Zubehör `rug` (Teppich in Rosé), das damals sofort sichtbar war:
         * es gilt als gewählt, solange der Server noch keinen Teppich meldet.
         */
        fun of(look: Map<String, String>, items: List<String> = emptyList()): ShopLook {
            if ("rug" in items && ShopSlots.RUG !in look) return ShopLook(look + (ShopSlots.RUG to "rosy"))
            return ShopLook(look)
        }
    }
}
