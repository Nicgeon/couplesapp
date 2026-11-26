package de.nicgeon.couplesapp.points

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R

/** Namen der Einträge der Shop-Rubriken (`wall:sage`), einschließlich der Standards; zum Katalog in [ShopSlots] gehört jeder Eintrag (Test in `ShopLookTest`). */
private val SLOT_ITEM_NAMES: Map<String, Int> = mapOf(
    "wall:lilac" to R.string.points_item_wall_lilac,
    "wall:sage" to R.string.points_item_wall_sage,
    "wall:blush" to R.string.points_item_wall_blush,
    "wall:sky" to R.string.points_item_wall_sky,
    "wall:butter" to R.string.points_item_wall_butter,
    "wall:clay" to R.string.points_item_wall_clay,
    "wall:mint" to R.string.points_item_wall_mint,
    "wall:cloud" to R.string.points_item_wall_cloud,
    "wall:stripes" to R.string.points_item_wall_stripes,
    "wall:dots" to R.string.points_item_wall_dots,
    "floor:planks" to R.string.points_item_floor_planks,
    "floor:oak" to R.string.points_item_floor_oak,
    "floor:herring" to R.string.points_item_floor_herring,
    "floor:checker" to R.string.points_item_floor_checker,
    "floor:terra" to R.string.points_item_floor_terra,
    "floor:slate" to R.string.points_item_floor_slate,
    "rug:oval" to R.string.points_item_rug_oval,
    "rug:rosy" to R.string.points_item_rug_rosy,
    "rug:round" to R.string.points_item_rug_round,
    "rug:striped" to R.string.points_item_rug_striped,
    "rug:heart" to R.string.points_item_rug_heart,
    "window:sky" to R.string.points_item_window_sky,
    "window:meadow" to R.string.points_item_window_meadow,
    "window:autumn" to R.string.points_item_window_autumn,
    "window:winter" to R.string.points_item_window_winter,
    "window:blossom" to R.string.points_item_window_blossom,
    "window:sea" to R.string.points_item_window_sea,
    "window:city" to R.string.points_item_window_city,
    "lamp:dome" to R.string.points_item_lamp_dome,
    "lamp:globe" to R.string.points_item_lamp_globe,
    "lamp:lantern" to R.string.points_item_lamp_lantern,
    "lamp:cone" to R.string.points_item_lamp_cone,
    "lamp:bell" to R.string.points_item_lamp_bell,
    "lamp:basket" to R.string.points_item_lamp_basket,
    "frame:wood" to R.string.points_item_frame_wood,
    "frame:white" to R.string.points_item_frame_white,
    "frame:gold" to R.string.points_item_frame_gold,
    "frame:black" to R.string.points_item_frame_black,
    "frame:polaroid" to R.string.points_item_frame_polaroid,
    "chair:classic" to R.string.points_item_chair_classic,
    "chair:wing" to R.string.points_item_chair_wing,
    "chair:beanbag" to R.string.points_item_chair_beanbag,
    "chair:wicker" to R.string.points_item_chair_wicker,
    "chair:rocker" to R.string.points_item_chair_rocker,
    "chair:boucle" to R.string.points_item_chair_boucle,
    "coat:honey" to R.string.points_item_coat_honey,
    "coat:cinnamon" to R.string.points_item_coat_cinnamon,
    "coat:silver" to R.string.points_item_coat_silver,
    "coat:cream" to R.string.points_item_coat_cream,
    "coat:night" to R.string.points_item_coat_night,
    "coat:lavender" to R.string.points_item_coat_lavender,
    "coat:mint" to R.string.points_item_coat_mint,
    "coat:rose" to R.string.points_item_coat_rose,
    "outfit:none" to R.string.points_item_outfit_none,
    "outfit:beanie" to R.string.points_item_outfit_beanie,
    "outfit:scarf" to R.string.points_item_outfit_scarf,
    "outfit:bow" to R.string.points_item_outfit_bow,
    "outfit:shades" to R.string.points_item_outfit_shades,
    "outfit:crown" to R.string.points_item_outfit_crown,
    "outfit:collar" to R.string.points_item_outfit_collar,
    "outfit:wreath" to R.string.points_item_outfit_wreath,
    "outfit:glasses" to R.string.points_item_outfit_glasses
)

@StringRes
fun slotItemNameRes(slot: String, id: String): Int = SLOT_ITEM_NAMES["$slot:$id"] ?: 0

/** Überschrift einer Rubrik im Shop. */
@StringRes
fun slotNameRes(slot: String): Int = when (slot) {
    ShopSlots.WALL -> R.string.points_slot_wall
    ShopSlots.FLOOR -> R.string.points_slot_floor
    ShopSlots.RUG -> R.string.points_slot_rug
    ShopSlots.WINDOW -> R.string.points_slot_window
    ShopSlots.LAMP -> R.string.points_slot_lamp
    ShopSlots.FRAME -> R.string.points_slot_frame
    ShopSlots.CHAIR -> R.string.points_slot_chair
    ShopSlots.COAT -> R.string.points_slot_coat
    ShopSlots.OUTFIT -> R.string.points_slot_outfit
    else -> R.string.points_slot_acc
}

/** Die Rubrik in der Einzahl („Wandfarbe“), für Zeilen wie „Wandfarbe · so sieht euer Zimmer dann aus“. */
@StringRes
fun slotOneNameRes(slot: String): Int = when (slot) {
    ShopSlots.WALL -> R.string.points_slot_one_wall
    ShopSlots.FLOOR -> R.string.points_slot_one_floor
    ShopSlots.RUG -> R.string.points_slot_one_rug
    ShopSlots.WINDOW -> R.string.points_slot_one_window
    ShopSlots.LAMP -> R.string.points_slot_one_lamp
    ShopSlots.FRAME -> R.string.points_slot_one_frame
    ShopSlots.CHAIR -> R.string.points_slot_one_chair
    ShopSlots.COAT -> R.string.points_slot_one_coat
    ShopSlots.OUTFIT -> R.string.points_slot_one_outfit
    else -> R.string.points_slot_one_acc
}

/** Teilt einen Schlüssel `wall:sage` in Rubrik und Kennung; null bei Zubehör (`monstera`) und Unbekanntem. */
fun splitItemKey(key: String): Pair<String, String>? {
    val slot = key.substringBefore(':', "")
    val id = key.substringAfter(':', "")
    return if (slot.isNotEmpty() && id.isNotEmpty() && ShopSlots.slot(slot) != null) slot to id else null
}
