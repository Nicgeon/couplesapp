package de.nicgeon.couplesapp.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.games.GameLang
import de.nicgeon.couplesapp.games.LogoTone
import de.nicgeon.couplesapp.games.cardColors

/** Die Zeile in Konto > Paar: die Sprache, die ihr für Spiele mit Wörtern vorgebt (oder dass es keine Vorgabe gibt); tippen öffnet die Wahl. */
@Composable
internal fun CoupleLanguageRow(current: String?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val lang = GameLang.fromWire(current)
    val value = lang?.let { t(R.string.couple_lang_row_value, t(it.endonymRes)) } ?: t(R.string.couple_lang_row_none)
    val tile = LogoTone.TEAL.cardColors()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = t(R.string.couple_lang_row_cd, value) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(42.dp).background(tile.wash, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Language, contentDescription = null, tint = tile.edge, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(t(R.string.couple_lang_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(value, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurface)
    }
}

/** Das Blatt „Sprache für euch“. [onSave] bekommt „de“, „en“ oder null (keine Vorgabe). Beide dürfen es ändern, ohne dass die andere Person zustimmt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CoupleLanguageSheet(current: String?, busy: Boolean, error: String, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        CoupleLanguageSheetContent(current, busy, error, onSave)
    }
}

@Composable
internal fun CoupleLanguageSheetContent(current: String?, busy: Boolean, error: String, onSave: (String?) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var selected by remember { mutableStateOf(GameLang.fromWire(current)?.wire) }
    val tile = LogoTone.TEAL.cardColors()
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(46.dp).background(tile.wash, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Language, contentDescription = null, tint = tile.edge, modifier = Modifier.size(24.dp))
            }
            Text(t(R.string.couple_lang_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        }
        Text(t(R.string.couple_lang_intro), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Surface(shape = RoundedCornerShape(24.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).selectableGroup()) {
                GameLang.entries.forEachIndexed { i, lang ->
                    ChoiceRow(lang.code, t(lang.endonymRes), t(R.string.couple_lang_words_in, t(lang.nameRes)), selected == lang.wire, divider = i > 0) { selected = lang.wire }
                }
                ChoiceRow(null, t(R.string.couple_lang_none), t(R.string.couple_lang_none_sub), selected == null, divider = true) { selected = null }
            }
        }
        InfoLine(
            Icons.Outlined.Group,
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = scheme.onSurface)) { append(t(R.string.couple_lang_both_lead)) }
                append(" ")
                append(t(R.string.couple_lang_both_rest))
            }
        )
        InfoLine(Icons.Outlined.Info, buildAnnotatedString { append(t(R.string.couple_lang_scope)) })
        if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = scheme.error)
        PillButton(t(R.string.couple_lang_save), enabled = !busy && selected != GameLang.fromWire(current)?.wire) { onSave(selected) }
    }
}

/** Eine Wahl der Liste: Kürzel in einer Kachel (null: Symbol), Name, Zeile darunter, Auswahlpunkt. */
@Composable
private fun ChoiceRow(code: String?, name: String, sub: String, selected: Boolean, divider: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column {
        if (divider) androidx.compose.material3.HorizontalDivider(color = scheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.size(42.dp).background(scheme.primaryContainer, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                if (code != null) Text(code, fontWeight = FontWeight.ExtraBold, color = scheme.onPrimaryContainer)
                else Icon(Icons.Outlined.Language, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            RadioButton(selected = selected, onClick = null)
        }
    }
}

@Composable
private fun InfoLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: androidx.compose.ui.text.AnnotatedString) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
