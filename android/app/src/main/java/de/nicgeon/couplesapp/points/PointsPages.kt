package de.nicgeon.couplesapp.points

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

@Composable
internal fun Hint(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------------------------- Shop

internal class ShopActions(
    val onBack: () -> Unit, val onBuyItem: (ShopItem) -> Unit,
    /** Ein Stück der Rubrik [slot] für das Paar wählen (es gehört ihm schon oder ist der Standard) */
    val onApplyLook: (slot: String, id: String) -> Unit = { _, _ -> },
    /** Ein neues Tier zieht ein */
    val onAdopt: (species: String, name: String) -> Unit = { _, _ -> },
    /** Für welches Tier Fell und Outfit gerade ausgesucht werden */
    val onPickPet: (String) -> Unit = {}
)

/** Die Haustiere im Shop: was es kostet, eines aufzunehmen, wer schon da ist, und für wen ([picked]) man gerade Fell oder Outfit aussucht. [adopted] = eben eingezogen. */
internal class ShopPets(
    val pets: List<de.nicgeon.couplesapp.core.network.PetResponse>, val price: Int, val canAdopt: Boolean, val picked: String? = null, val adopted: String? = null
) {
    val current: de.nicgeon.couplesapp.core.network.PetResponse? get() = pets.firstOrNull { it.id == picked } ?: pets.firstOrNull()
}

/** Der Shop: alles fürs gemeinsame Zuhause, bezahlt aus dem Sparschwein. Oben der Stand, darunter die Rubriken des Zimmers. */
@Composable
internal fun ShopPage(
    shop: ShopOverview, partnerName: String, busy: Boolean, error: String, actions: ShopActions, petSpecies: String = "cat", roomCat: String = CAT_ACC,
    /** null, solange die Tiere nicht geladen sind (oder der Server nur eines kennt): dann fehlt die Rubrik „Tiere“ */
    pets: ShopPets? = null
) {
    PointsPage(title = t(R.string.points_shop_title), onBack = actions.onBack) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t(R.string.points_your_balance), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            BalanceChip(shop.balance)
        }
        Spacer(Modifier.height(2.dp))
        RoomTab(shop, partnerName, petSpecies, busy, actions, roomCat, pets)
        ErrorLine(error)
    }
}

/** Die Preis-Pille; zu teuer = grau und nicht antippbar. */
@Composable
internal fun PricePill(price: Int, enabled: Boolean, description: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape, color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description + ", " + t(R.string.points_amount_cd, price) }.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Text(price.toString(), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------- So füllt es sich

/**
 * Wie sich das Sparschwein füllt (Werte für das Paar: der gemeinsame Tag und eine Partie bringen beiden Personen Punkte), wofür ihr es leert und was
 * bewusst nicht dabei ist. Abenteuer (Roadmap Punkt 23) kommen hier dazu, sobald es sie gibt.
 */
@Composable
internal fun RulesPage(rules: PointRules, onBack: () -> Unit) {
    val extras = CouplesTheme.extras
    data class Rule(val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color, val title: String, val sub: String, val points: Int)
    val list = listOf(
        Rule(Icons.Outlined.AutoAwesome, extras.sage, t(R.string.points_rule_streak), t(R.string.points_rule_streak_sub), rules.streak * 2),
        Rule(Icons.Outlined.QuestionAnswer, extras.honey, t(R.string.points_rule_daily), t(R.string.points_rule_daily_sub), rules.daily),
        Rule(Icons.Outlined.Quiz, extras.violet, t(R.string.points_rule_quiz), t(R.string.points_rule_quiz_sub), rules.quiz),
        Rule(Icons.Outlined.SportsEsports, extras.dusk, t(R.string.points_rule_game), t(R.string.points_rule_game_sub), rules.game * 2),
        Rule(Icons.Outlined.Backpack, extras.honey, t(R.string.points_rule_adventure), t(R.string.points_rule_adventure_sub), rules.adventure * 2)
    )
    PointsPage(title = t(R.string.points_rules_title), onBack = onBack) {
        SectionTitle(t(R.string.points_rules_fill))
        PointsCard(padding = 16) {
            list.forEachIndexed { i, r ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    IconBadge(r.icon, r.tint, size = 40)
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall)
                        Text(r.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AmountText(r.points)
                }
            }
        }
        SectionTitle(t(R.string.points_rules_spend_title))
        Text(t(R.string.points_rules_spend), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        PointsCard(container = soft(extras.honey), border = null, padding = 16) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(t(R.string.points_rules_not_lead)) }
                    append(" ")
                    append(t(R.string.points_rules_not))
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Text(t(R.string.points_rules_cap, rules.activityCap * 2), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp), modifier = Modifier.padding(top = 4.dp, start = 4.dp))
}
