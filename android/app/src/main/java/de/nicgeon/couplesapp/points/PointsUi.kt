package de.nicgeon.couplesapp.points

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Rahmen einer Punkte-Seite: Zurück-Pfeil, Titel in der Mitte, rechts eine Aktion (zum Beispiel das Menü). */
@Composable
internal fun PointsPage(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { action() }
        }
        content()
        Spacer(Modifier.height(16.dp))
    }
}

/** Eine weiße Karte mit feinem Rand. */
@Composable
internal fun PointsCard(
    modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surface, border: Color? = MaterialTheme.colorScheme.outlineVariant,
    padding: Int = 18, content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large, color = container, border = border?.let { BorderStroke(1.5.dp, it) },
        modifier = modifier.fillMaxWidth()
    ) { Column(Modifier.padding(padding.dp), content = content) }
}

/** Weicher Farbton aus einer Zierfarbe, in beiden Themen lesbar. */
@Composable
internal fun soft(color: Color): Color = color.copy(alpha = if (CouplesTheme.extras.isDark) 0.22f else 0.16f)

/** Der Betrag einer Buchung: grün bei Plus, rosé bei Minus. */
@Composable
internal fun AmountText(amount: Int, modifier: Modifier = Modifier) {
    val extras = CouplesTheme.extras
    Text(
        pointsSigned(amount), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp),
        color = if (amount >= 0) extras.sage else extras.rose,
        modifier = modifier.semantics { contentDescription = pointsSpoken(amount) }
    )
}

/** Münze und Zahl in einer Pille, zum Beispiel der Stand oben im Shop. */
@Composable
internal fun BalanceChip(balance: Int, modifier: Modifier = Modifier) {
    val extras = CouplesTheme.extras
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.clip(CircleShape).background(soft(extras.honey)).padding(horizontal = 14.dp, vertical = 7.dp)
            .semantics(mergeDescendants = true) { contentDescription = t(R.string.points_amount_cd, balance) }
    ) {
        CoinIcon(Modifier.size(20.dp))
        Spacer(Modifier.width(7.dp))
        Text(balance.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Reiter wie im Entwurf: eine runde Leiste, der gewählte Reiter gefüllt, jeder mindestens 48 dp hoch. */
@Composable
internal fun PointsSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .semantics { this.selected = on }
                        .clickable(role = Role.Tab) { onSelect(i) }
                ) {
                    // Bei großer Schrift darf der Name in zwei Zeilen stehen („Von / Claudi“), statt abgeschnitten zu werden
                    de.nicgeon.couplesapp.core.ui.WordFitText(
                        label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), maxLines = 2, textAlign = TextAlign.Center,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/** Die runde Plakette mit Symbol links in einer Zeile. */
@Composable
internal fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Int = 42) {
    Box(modifier.size(size.dp).clip(MaterialTheme.shapes.small).background(soft(tint)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.52f).dp))
    }
}

internal fun EntrySource.icon(): ImageVector = when (this) {
    EntrySource.STREAK -> Icons.Outlined.AutoAwesome
    EntrySource.DAILY -> Icons.Outlined.QuestionAnswer
    EntrySource.QUIZ -> Icons.Outlined.Quiz
    EntrySource.GAME -> Icons.Outlined.SportsEsports
    EntrySource.ADVENTURE -> Icons.Outlined.Backpack
    EntrySource.PET -> Icons.Outlined.Pets
    EntrySource.HUG -> Icons.Outlined.TouchApp
    EntrySource.GIFT -> Icons.Outlined.CardGiftcard
    EntrySource.DEDUCT -> Icons.Outlined.Remove
    EntrySource.BOUGHT -> Icons.Outlined.ShoppingBag
    EntrySource.ITEM -> Icons.Outlined.Chair
    EntrySource.NEW_PET -> Icons.Outlined.Pets
    EntrySource.SURPRISE -> Icons.Outlined.CardGiftcard
    EntrySource.SURPRISE_BACK -> Icons.Outlined.Undo
    EntrySource.REFUND -> Icons.Outlined.Undo
    EntrySource.AMENDS -> Icons.Outlined.Favorite
    EntrySource.RESET -> Icons.Outlined.Restore
    EntrySource.DEBUG -> Icons.Outlined.BugReport
    EntrySource.OTHER -> Icons.Outlined.Check
}

@Composable
internal fun EntrySource.tint(): Color {
    val extras = CouplesTheme.extras
    return when (this) {
        EntrySource.STREAK, EntrySource.PET -> extras.sage
        EntrySource.DAILY -> extras.honey
        EntrySource.QUIZ, EntrySource.BOUGHT, EntrySource.ITEM, EntrySource.NEW_PET, EntrySource.SURPRISE, EntrySource.RESET, EntrySource.DEBUG, EntrySource.OTHER -> extras.violet
        EntrySource.GAME -> extras.dusk
        EntrySource.ADVENTURE -> extras.honey
        EntrySource.HUG, EntrySource.GIFT, EntrySource.DEDUCT, EntrySource.AMENDS -> extras.rose
        EntrySource.REFUND, EntrySource.SURPRISE_BACK -> extras.sage
    }
}

/** Eine Zeile im Verlauf. */
@Composable
internal fun HistoryRow(entry: PointEntry, partnerName: String, first: Boolean, modifier: Modifier = Modifier) {
    val source = entry.source()
    Column(modifier) {
        if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}
        ) {
            IconBadge(source.icon(), source.tint(), size = 40)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.title(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                    if (entry.joke) Tag(t(R.string.points_tag_joke), CouplesTheme.extras.honey)
                    if (entry.reverted) Tag(t(R.string.points_tag_undone), MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(entry.subtitle(partnerName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AmountText(entry.amount)
        }
    }
}

@Composable
internal fun Tag(text: String, tint: Color) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 6.dp).clip(CircleShape).background(soft(tint)).padding(horizontal = 8.dp, vertical = 1.dp)
    )
}

/** Die ruhige zweite Taste in Flieder (die Standard-Taste „tonal“ der Konto-Seiten ist rosé), mindestens 52 dp hoch. */
@Composable
internal fun TonalPill(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, fontSize: androidx.compose.ui.unit.TextUnit = 16.sp, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (enabled) 1f else 0.5f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = if (enabled) 1f else 0.5f),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.heightIn(min = 52.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            de.nicgeon.couplesapp.core.ui.WordFitText(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = fontSize), textAlign = TextAlign.Center)
        }
    }
}

/** Wenn der Server einen Fehler meldet. */
@Composable
internal fun ErrorLine(text: String) {
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}
