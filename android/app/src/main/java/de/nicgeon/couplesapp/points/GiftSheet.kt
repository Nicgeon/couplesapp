package de.nicgeon.couplesapp.points

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.theme.CaveatFamily
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import kotlinx.coroutines.launch

/**
 * Das Blatt zu einem Paket auf dem Teppich: Wer es bekommt, packt aus (was drin ist, zeigt sich erst dann, danach lässt es sich gleich einrichten);
 * wer es gekauft hat, sieht den Inhalt und kann es zurücknehmen, solange es zu ist. [onDone] bekommt den neuen Stand (null, wenn nichts zu holen war).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftSheet(
    gift: ShopGift, partnerName: String, api: ApiClient, token: String, look: ShopLook,
    onDone: (PointsSummary?) -> Unit, onDismiss: () -> Unit
) {
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    // Nach dem Auspacken: der Schlüssel des Stücks, das jetzt dem Paar gehört
    var openedKey by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh(after: () -> Unit = {}) = scope.launch {
        api.pointsSummary(token).onSuccess { after(); onDone(it) }.onFailure { after(); onDone(null) }
    }

    ModalBottomSheet(onDismissRequest = { if (openedKey != null) refresh() else onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val opened = openedKey
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconBadge(if (opened != null) Icons.Outlined.Check else Icons.Outlined.CardGiftcard, CouplesTheme.extras.rose, size = 52)
                Column {
                    Text(
                        when {
                            opened != null -> t(R.string.points_gift_opened_title)
                            gift.fromMe -> t(R.string.points_gift_title_mine, partnerName)
                            else -> t(R.string.points_gift_title_theirs, partnerName)
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        when {
                            opened != null -> t(R.string.points_gift_inside, itemName(opened))
                            gift.fromMe -> t(R.string.points_gift_sub_mine, partnerName)
                            else -> t(R.string.points_gift_sub_theirs)
                        },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Der Gruß; wer die Überraschung gekauft hat, sieht auch, was drin ist
            if (gift.message.isNotBlank() && opened == null) {
                PointsCard(padding = 14) { Text("„${gift.message}“", style = MaterialTheme.typography.titleMedium.copy(fontFamily = CaveatFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold)) }
            }
            if (gift.fromMe && opened == null) {
                PointsCard(padding = 14) { Text(t(R.string.points_gift_inside, itemName(gift.key)), style = MaterialTheme.typography.titleMedium) }
                Text(t(R.string.points_gift_take_back_info), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ErrorLine(error)

            when {
                opened != null -> {
                    // Gleich einrichten: nur Stücke der Rubriken lassen sich wählen, Zubehör steht ohnehin im Zimmer
                    val slot = opened.substringBefore(':', "")
                    val id = opened.substringAfter(':', "")
                    if (slot.isNotEmpty() && ShopSlots.slot(slot) != null && look.pick(slot) != id) {
                        PillButton(t(R.string.points_gift_apply_now), enabled = !busy) {
                            scope.launch {
                                busy = true; error = ""
                                api.setLook(token, slot, id).onSuccess { refresh() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
                                busy = false
                            }
                        }
                        TextButton(onClick = { refresh() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.points_gift_close)) }
                    } else PillButton(t(R.string.points_gift_close)) { refresh() }
                }
                gift.fromMe -> {
                    PillButton(t(R.string.points_gift_take_back), enabled = !busy) {
                        scope.launch {
                            busy = true; error = ""
                            api.giftAction(token, gift.id, "cancel").onSuccess { refresh() }.onFailure { error = t(R.string.points_error, it.userMessage()) }
                            busy = false
                        }
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.points_gift_close)) }
                }
                else -> {
                    PillButton(t(R.string.points_gift_unwrap), enabled = !busy) {
                        scope.launch {
                            busy = true; error = ""
                            api.giftAction(token, gift.id, "open").onSuccess { openedKey = gift.key }.onFailure { error = t(R.string.points_error, it.userMessage()) }
                            busy = false
                        }
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.points_gift_later)) }
                }
            }
        }
    }
}
