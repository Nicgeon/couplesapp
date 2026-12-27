package de.nicgeon.couplesapp.points

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.home.drawWallPattern
import de.nicgeon.couplesapp.home.wallPalette
import de.nicgeon.couplesapp.pet.PetImage
import de.nicgeon.couplesapp.pet.PetPose

// Der Zimmer-Reiter des Shops (Entwurf „Shop-Erweiterung“): oben die Rubriken, darunter die Vorschau des gewählten Stücks im Zimmer mit Kauf oder Anwenden,
// darunter alle Stücke der Rubrik als Kacheln. Zubehör (Pflanzen, Kerzen …) hat weiter sein eigenes Raster.

/** Die Rubrik „Zubehör“ gibt es neben den Rubriken des Katalogs. */
internal const val CAT_ACC = "acc"

/** Die Rubrik „Tiere“: ein weiteres Haustier aufnehmen. */
internal const val CAT_PETS = "pets"

internal val ROOM_CATS: List<String> = listOf(CAT_ACC) + ShopSlots.ALL.map { it.key }

/** Wie ein Stück der Rubrik gerade dasteht: im Zimmer, im Besitz (oder der kostenlose Standard) oder noch zu kaufen. */
internal enum class TileState { ACTIVE, OWNED, DEFAULT, BUY }

/** Zustand eines Stücks: der Standard und alles, was dem Paar gehört, lässt sich wählen; das Gewählte ist aktiv. Rein, damit es sich testen lässt. */
internal fun tileState(slot: ShopSlots.Slot, id: String, active: String, owned: Set<String>): TileState = when {
    id == active -> TileState.ACTIVE
    id == slot.default -> TileState.DEFAULT
    ShopSlots.itemKey(slot.key, id) in owned -> TileState.OWNED
    else -> TileState.BUY
}

/** Die Stücke einer Rubrik in Gruppen: bei den Wänden Farben und Tapeten, sonst eine Gruppe ohne Überschrift. */
internal fun roomGroups(slot: ShopSlots.Slot): List<Pair<Int?, List<String>>> =
    if (slot.key == ShopSlots.WALL) {
        val papers = listOf("stripes", "dots")
        listOf(R.string.points_room_section_colors to slot.all.filter { it !in papers }, R.string.points_room_section_papers to slot.all.filter { it in papers })
    } else listOf(null to slot.all)

@Composable
internal fun RoomTab(
    shop: ShopOverview, partnerName: String, species: String, busy: Boolean, actions: ShopActions, initialCat: String = CAT_ACC, pets: ShopPets? = null
) {
    var cat by rememberSaveable { mutableStateOf(initialCat) }
    RoomCategories(if (pets != null) listOf(CAT_PETS) + ROOM_CATS else ROOM_CATS, cat) { cat = it }
    val slot = ShopSlots.slot(cat)
    val pet = pets?.current
    when {
        cat == CAT_PETS && pets != null -> PetsShelf(pets, shop, busy, actions)
        slot == null -> AccessoryGrid(shop, partnerName, actions)
        // Fell und Outfit gehören zu einem Tier: Bei mehreren wählt man erst, für wen, und Vorschau und Kacheln zeigen dieses Tier
        (slot.key == ShopSlots.COAT || slot.key == ShopSlots.OUTFIT) && pet != null -> {
            if (pets.pets.size > 1) {
                Text(t(R.string.points_pet_for), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                de.nicgeon.couplesapp.pet.PetChips(pets.pets, pet.id, shop.shopLook, actions.onPickPet)
            }
            androidx.compose.runtime.CompositionLocalProvider(de.nicgeon.couplesapp.pet.LocalPetPhase provides de.nicgeon.couplesapp.pet.PetPhase.of(pet.phase)) {
                SlotShelf(slot, shop, partnerName, pet.species, busy, actions, shop.shopLook.forPet(pet.first, pet.coat, pet.outfit), pet.id)
            }
        }
        else -> SlotShelf(slot, shop, partnerName, species, busy, actions, shop.shopLook)
    }
}

@Composable
private fun RoomCategories(cats: List<String>, selected: String, onSelect: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).semantics { contentDescription = t(R.string.points_room_cats_cd) },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        cats.forEach { key ->
            val on = key == selected
            val label = t(when (key) { CAT_ACC -> R.string.points_slot_acc; CAT_PETS -> R.string.points_slot_pets; else -> slotNameRes(key) })
            Surface(
                shape = CircleShape, color = if (on) scheme.primary else scheme.surface, contentColor = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
                border = BorderStroke(1.5.dp, if (on) scheme.primary else scheme.outlineVariant),
                modifier = Modifier.heightIn(min = 48.dp).selectable(selected = on, role = Role.Tab) { onSelect(key) }
            ) {
                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Tiere

/** So lang darf der Name eines Tiers sein (wie im Backend). */
private const val PET_NAME_MAX = 50

/** Ein neues Tier aufnehmen: Art und Name, bezahlt aus dem Sparschwein; darunter, wer schon bei euch wohnt. */
@Composable
private fun PetsShelf(pets: ShopPets, shop: ShopOverview, busy: Boolean, actions: ShopActions) {
    var species by rememberSaveable { mutableStateOf("cat") }
    // Nach dem Einzug ist das Feld wieder leer (die Zahl der Tiere hat sich geändert)
    var name by rememberSaveable(pets.pets.size) { mutableStateOf("") }
    val first = pets.pets.firstOrNull()?.name ?: t(R.string.common_haustier)
    pets.adopted?.let { neu ->
        PointsCard(padding = 14) {
            Text(
                t(R.string.points_pets_adopted, neu), style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
            )
        }
    }
    PointsCard(padding = 16) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t(R.string.points_pets_title), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            Text(t(R.string.points_pets_text, first), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                de.nicgeon.couplesapp.pet.SpeciesCard("cat", t(R.string.pet_katze), species == "cat", Modifier.weight(1f)) { species = "cat" }
                de.nicgeon.couplesapp.pet.SpeciesCard("dog", t(R.string.pet_hund), species == "dog", Modifier.weight(1f)) { species = "dog" }
            }
            OutlinedTextField(value = name, onValueChange = { name = it.take(PET_NAME_MAX) }, singleLine = true, label = { Text(t(R.string.pet_name)) }, modifier = Modifier.fillMaxWidth())
            val missing = missingPoints(shop.balance, pets.price)
            PillButton(t(R.string.points_pets_adopt, pets.price), enabled = !busy && missing == 0 && pets.canAdopt && name.isNotBlank()) { actions.onAdopt(species, name.trim()) }
            Text(
                when {
                    !pets.canAdopt && missing == 0 -> t(R.string.pet_adopt_full)
                    missing > 0 -> t(R.string.points_shop_missing, missing)
                    else -> t(R.string.points_pets_info)
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
    }
    if (pets.pets.isNotEmpty()) {
        Text(t(R.string.points_pets_yours), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 4.dp))
        pets.pets.forEach { p ->
            PointsCard(padding = 12) {
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        val phase = de.nicgeon.couplesapp.pet.PetPhase.of(p.phase)
                        PetImage(p.species, PetPose.IDLE, Modifier.size(50.dp), look = shop.shopLook.forPet(p.first, p.coat, p.outfit), phase = phase, animate = false)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            t(if (p.species == "dog") R.string.pet_hund else R.string.pet_katze) + " · " + de.nicgeon.couplesapp.pet.petPhaseLabel(p.phase),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Rubrik mit Vorschau

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotShelf(
    slot: ShopSlots.Slot, shop: ShopOverview, partnerName: String, species: String, busy: Boolean, actions: ShopActions,
    /** Was gerade gilt: der Look des Zimmers, bei Fell und Outfit der des gewählten Tiers */
    current: ShopLook, petId: String = ""
) {
    val owned = shop.items.filter { it.owned }.map { it.key }.toSet()
    val active = current.pick(slot.key)
    // Welches Stück gerade in der Vorschau steht; gewechselt wird nur durch Tippen, nach dem Anwenden ist es das aktive
    var picked by rememberSaveable(slot.key, petId) { mutableStateOf<String?>(null) }
    val sel = picked?.takeIf { it in slot.all } ?: active
    val selItem = shop.items.firstOrNull { it.key == ShopSlots.itemKey(slot.key, sel) }
    val state = tileState(slot, sel, active, owned)
    val name = t(slotItemNameRes(slot.key, sel))

    PointsCard(padding = 12) {
        Row(Modifier.fillMaxWidth().heightIn(min = 213.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RoomPreview(
                current.with(slot.key, sel), species, ShopCrops.preview(slot.key),
                Modifier.width(130.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer).clearAndSetSemantics { }
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(t(R.string.points_room_preview).uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                Text(
                    t(slotOneNameRes(slot.key)) + when {
                        selItem?.owned == true && !selItem.boughtByMe -> " · " + t(R.string.points_item_owned_by, partnerName)
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                when (state) {
                    TileState.ACTIVE -> {
                        TonalPill(t(R.string.points_room_active), enabled = false) { }
                        Text(t(R.string.points_room_active_info), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    TileState.OWNED, TileState.DEFAULT -> {
                        PillButton(t(R.string.points_room_apply), enabled = !busy) { actions.onApplyLook(slot.key, sel) }
                        Text(t(R.string.points_room_apply_info, partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    TileState.BUY -> {
                        val price = selItem?.price ?: 0
                        val missing = missingPoints(shop.balance, price)
                        PillButton(t(R.string.points_room_buy, price), enabled = missing == 0 && !busy && selItem != null) { selItem?.let { actions.onBuyItem(it) } }
                        Text(
                            if (missing > 0) t(R.string.points_shop_missing, missing) else t(R.string.points_room_buy_info),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    roomGroups(slot).forEach { (title, ids) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(t(title), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 4.dp))
            // Drei Kacheln je Zeile, die sich die Breite teilen: auf breiten Telefonen und bei großer Schrift haben lange Namen so mehr Platz
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val tileWidth = ((maxWidth - 20.dp) / 3).coerceIn(84.dp, 128.dp)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ids.forEach { id ->
                        val itemState = tileState(slot, id, active, owned)
                        val price = shop.items.firstOrNull { it.key == ShopSlots.itemKey(slot.key, id) }?.price ?: 0
                        ShopTile(slot.key, id, itemState, price, selected = id == sel, look = current, species = species, width = tileWidth) { picked = id }
                    }
                }
            }
        }
    }
}

/** Eine Kachel: kleines Bild des Stücks im Zimmer, Name und Zustand. Antippen stellt es in die Vorschau. */
@Composable
private fun ShopTile(
    slot: String, id: String, state: TileState, price: Int, selected: Boolean, look: ShopLook, species: String, width: androidx.compose.ui.unit.Dp = 92.dp, onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val extras = CouplesTheme.extras
    val name = t(slotItemNameRes(slot, id))
    val description = when (state) {
        TileState.ACTIVE -> t(R.string.points_tile_cd_active, name)
        TileState.OWNED -> t(R.string.points_tile_cd_owned, name)
        TileState.DEFAULT -> t(R.string.points_tile_cd_default, name)
        TileState.BUY -> t(R.string.points_tile_cd_buy, name, price)
    }
    Column(
        Modifier.width(width).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier.size(width).clip(RoundedCornerShape(17.dp)).border(3.dp, if (selected) scheme.primary else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(17.dp)).padding(3.dp)
                .clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer)
        ) {
            val tileLook = look.with(slot, id)
            if (slot == ShopSlots.COAT || slot == ShopSlots.OUTFIT) {
                // Das Tier groß auf ruhigem Grund: im Zimmer wäre es zu klein, um die Farbe zu sehen
                PetImage(species, PetPose.IDLE, Modifier.size(width - 6.dp), look = tileLook, animate = false)
            } else if (slot == ShopSlots.WALL) {
                WallTile(id, Modifier.size(width - 6.dp))
            } else RoomPreview(tileLook, species, ShopCrops.tile(slot), Modifier.size(width - 6.dp))
            if (state == TileState.ACTIVE) {
                Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).background(extras.sage, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.surface, modifier = Modifier.size(14.dp))
                }
            }
        }
        de.nicgeon.couplesapp.core.ui.WordFitText(name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), maxLines = 2)
        when (state) {
            TileState.ACTIVE -> Text(t(R.string.points_room_active), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = extras.sage)
            TileState.OWNED -> Text(t(R.string.points_room_owned), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurfaceVariant)
            TileState.DEFAULT -> Text(t(R.string.points_room_default), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurfaceVariant)
            TileState.BUY -> Text(t(R.string.points_amount_cd, price), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = scheme.primary)
        }
    }
}

/** Eine Wandfarbe oder Tapete als Kachel: ein Stück Wand mit Sockelleiste, ohne Möbel davor. */
@Composable
private fun WallTile(id: String, modifier: Modifier) {
    val dark = CouplesTheme.extras.isDark
    val p = remember(id, dark) { wallPalette(id, dark) }
    Canvas(modifier) {
        val k = size.width / 100f
        scale(k, k, pivot = Offset.Zero) {
            clipRect(0f, 0f, 100f, 100f) {
                drawRect(p.wall, Offset.Zero, Size(100f, 74f))
                drawWallPattern(id, p, topY = 0f, bottomY = 74f)
                drawRect(p.low, Offset(0f, 74f), Size(100f, 26f))
                drawRect(p.base, Offset(0f, 71f), Size(100f, 5f), alpha = 0.7f)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- Zubehör

@Composable
private fun AccessoryGrid(shop: ShopOverview, partnerName: String, actions: ShopActions) {
    val extras = CouplesTheme.extras
    val items = ACCESSORY_KEYS.mapNotNull { key -> shop.items.firstOrNull { it.key == key } }
    items.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            row.forEach { item ->
                val name = itemName(item.key)
                val missing = missingPoints(shop.balance, item.price)
                PointsCard(modifier = Modifier.weight(1f), padding = 10) {
                    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (item.owned) soft(extras.sage) else MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        AccessoryArt(item.key, Modifier.fillMaxWidth(0.9f))
                    }
                    de.nicgeon.couplesapp.core.ui.WordFitText(name, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 8.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (item.owned) {
                            Row(Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {
                                contentDescription = name + ", " + (if (item.boughtByMe) t(R.string.points_item_owned) else t(R.string.points_item_owned_by, partnerName))
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = extras.sage, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(t(R.string.points_item_owned), style = MaterialTheme.typography.labelLarge, color = extras.sage)
                            }
                        } else {
                            PricePill(item.price, enabled = missing == 0, description = t(R.string.points_buy_title, name)) { actions.onBuyItem(item) }
                        }
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Hint(t(R.string.points_room_info))
}

// ---------------------------------------------------------------------------------------------------------------- Kauf-Blatt

/**
 * Kaufen eines Stücks oder Zubehörs: Vorschau, Preis, Stand danach. Optional als Überraschung für die andere Person (mit kurzem Gruß); [giftsOpen] sind die Pakete,
 * die schon im Zimmer liegen (höchstens [GIFTS_OPEN_MAX]). [onBuy] bekommt, ob es eine Überraschung ist, und den Gruß.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ItemBuySheet(
    item: ShopItem, balance: Int, partnerName: String, look: ShopLook, species: String, messageMax: Int, giftsOpen: Int, busy: Boolean, error: String,
    onBuy: (gift: Boolean, message: String) -> Unit, onDismiss: () -> Unit
) {
    var gift by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        ItemBuyContent(
            item, balance, partnerName, look, species, messageMax, giftsOpen, busy, error, gift, { gift = it }, message, { message = it.take(messageMax) },
            onBuy = { onBuy(it, message.trim()) }, onDismiss = onDismiss
        )
    }
}

/** Der Inhalt des Kauf-Blatts ohne eigenen Zustand (für den Render-Prüfstand). */
@Composable
internal fun ItemBuyContent(
    item: ShopItem, balance: Int, partnerName: String, look: ShopLook, species: String, messageMax: Int, giftsOpen: Int, busy: Boolean, error: String,
    gift: Boolean, onGift: (Boolean) -> Unit, message: String, onMessage: (String) -> Unit, onBuy: (gift: Boolean) -> Unit, onDismiss: () -> Unit
) {
    val split = splitItemKey(item.key)
    val name = itemName(item.key)
    val full = giftsOpen >= GIFTS_OPEN_MAX
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(Icons.Outlined.Chair, MaterialTheme.colorScheme.primary, size = 52)
            Column {
                Text(t(R.string.points_buy_title, name), style = MaterialTheme.typography.titleLarge)
                Text(
                    if (split != null) t(R.string.points_buy_sub_slot, t(slotOneNameRes(split.first))) else t(R.string.points_slot_one_acc),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            if (split != null) {
                val crop = ShopCrops.sheet(split.first)
                val width = (300f * crop.width / crop.height).coerceAtMost(284f)
                RoomPreview(look.with(split.first, split.second), species, crop, Modifier.width(width.dp).clearAndSetSemantics { })
            } else AccessoryArt(item.key, Modifier.fillMaxWidth(0.6f).padding(vertical = 14.dp))
        }
        PointsCard(padding = 14) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.points_buy_price), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoinIcon(Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(item.price.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(t(R.string.points_buy_after), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t(R.string.points_amount_cd, balance - item.price), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                }
            }
        }
        // Zu wenig Punkte: sagen, wie viele fehlen, statt nur den Knopf grau zu lassen
        if (balance < item.price) Text(t(R.string.points_shop_missing, item.price - balance), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        // Überraschung: das Stück erscheint als Paket und gehört dem Paar erst nach dem Auspacken
        PointsCard(padding = 12) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.CardGiftcard, CouplesTheme.extras.rose, size = 40)
                Text(t(R.string.points_surprise_switch, partnerName), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(checked = gift && !full, onCheckedChange = onGift, enabled = !full && !busy)
            }
            val info = when {
                full -> t(R.string.points_surprise_full)
                gift -> t(R.string.points_surprise_info, partnerName)
                split != null -> t(R.string.points_buy_info_look, partnerName)
                else -> t(R.string.points_room_info)
            }
            Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            if (gift && !full) {
                OutlinedTextField(
                    value = message, onValueChange = onMessage, singleLine = true,
                    label = { Text(t(R.string.points_surprise_message)) },
                    supportingText = { Text("${message.length} / $messageMax") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        }
        ErrorLine(error)
        val asGift = gift && !full
        PillButton(if (asGift) t(R.string.points_surprise_buy, item.price) else t(R.string.points_buy_btn, item.price), enabled = !busy && balance >= item.price) { onBuy(asGift) }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) }
    }
}
