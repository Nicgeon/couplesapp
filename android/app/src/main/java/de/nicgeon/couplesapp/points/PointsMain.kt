package de.nicgeon.couplesapp.points

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Was die Punkte-Seite von außen tut; die Seite selbst kennt weder Netz noch Navigation. */
internal class PointsActions(val onBack: () -> Unit, val onShop: () -> Unit, val onWishes: () -> Unit, val onRules: () -> Unit)

/**
 * Die Punkte-Seite: euer gemeinsames Sparschwein, was diese Woche dazukam, Shop und Wunschzettel, wie es sich füllt, und der Verlauf.
 * [names] steht unter dem Stand („Anna & Ben“); leer, wenn der eigene Name fehlt.
 */
@Composable
internal fun PointsMainPage(overview: PointsOverview, partnerName: String, names: String, actions: PointsActions) {
    val extras = CouplesTheme.extras
    PointsPage(title = t(R.string.points_title), onBack = actions.onBack) {
        Hero(overview.balance, names)
        PointsCard(container = soft(extras.sage), border = null, padding = 14) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = extras.sage, modifier = Modifier.size(18.dp))
                Text(weekLine(overview.week, overview.rules.streak * 2), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledPill(t(R.string.points_shop), Icons.Outlined.ShoppingBag, Modifier.weight(1f)) { actions.onShop() }
            TonalIconPill(t(R.string.points_wishes), Icons.Outlined.StarOutline, Modifier.weight(1f)) { actions.onWishes() }
        }
        PointsCard(padding = 12) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { actions.onRules() }
            ) {
                IconBadge(Icons.Outlined.Info, MaterialTheme.colorScheme.primary, size = 40)
                Text(t(R.string.points_rules_link), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(t(R.string.points_history), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 19.sp), modifier = Modifier.padding(top = 4.dp))
        if (overview.history.isEmpty()) {
            Text(t(R.string.points_history_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column {
                overview.history.forEachIndexed { i, e -> HistoryRow(e, partnerName, first = i == 0) }
            }
        }
    }
}

@Composable
private fun Hero(balance: Int, names: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PiggyBank(Modifier.width(92.dp), coin = balance > 0)
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = t(R.string.points_balance_label) + ": " + pointsSpoken(balance) }) {
                Text(t(R.string.points_balance_label).uppercase(), style = MaterialTheme.typography.labelSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (balance < 0) "−${-balance}" else balance.toString(),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp, fontWeight = FontWeight.ExtraBold), maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    CoinIcon(Modifier.size(26.dp))
                }
                Text(if (names.isEmpty()) t(R.string.points_hero_sub_plain) else t(R.string.points_hero_sub, names), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Die volle Taste mit Symbol (Shop), mindestens 52 dp hoch. */
@Composable
internal fun FilledPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        shape = CircleShape, color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.heightIn(min = 52.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            de.nicgeon.couplesapp.core.ui.WordFitText(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), textAlign = TextAlign.Center)
        }
    }
}

/** Die ruhige Taste mit Symbol in Flieder (Wunschzettel), mindestens 52 dp hoch. */
@Composable
internal fun TonalIconPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (enabled) 1f else 0.5f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (enabled) 1f else 0.5f),
        modifier = modifier.heightIn(min = 52.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            de.nicgeon.couplesapp.core.ui.WordFitText(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), textAlign = TextAlign.Center)
        }
    }
}

/** Kurzer Text wie im Backend bereinigt und gekürzt. */
internal fun cleanText(raw: String, max: Int): String {
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    if (cleaned.codePointCount(0, cleaned.length) <= max) return cleaned
    return cleaned.substring(0, cleaned.offsetByCodePoints(0, max)).trimEnd()
}

