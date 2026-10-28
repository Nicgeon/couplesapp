package de.nicgeon.couplesapp.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Das Kürzel der Sprache („DE“, „EN“) unter dem Logo einer Spielkarte: ruhige Marke in der Tönung des Spiels. Der Bildschirmleser liest den Namen der Sprache. */
@Composable
internal fun LangBadge(lang: GameLang, tone: LogoTone, modifier: Modifier = Modifier) {
    val colors = tone.cardColors()
    Text(
        lang.code,
        modifier = modifier.background(colors.wash, CircleShape).border(1.5.dp, colors.edge, CircleShape).padding(horizontal = 8.dp, vertical = 1.dp)
            .clearAndSetSemantics { contentDescription = t(R.string.games_lang_words_in, t(lang.nameRes)) },
        color = MaterialTheme.colorScheme.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1
    )
}

/** Das Logo eines Spiels, bei Spielen mit Wörtern mit dem Kürzel der Sprache darunter ([lang] null: nur das Logo). */
@Composable
internal fun GameLogoWithLang(kind: GameKind, lang: GameLang?, size: androidx.compose.ui.unit.Dp) {
    if (lang == null) {
        GameLogo(kind, size)
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        GameLogo(kind, size)
        LangBadge(lang, kind.tone)
    }
}

/** In der Einladung ausgeschrieben: „Wörter auf Deutsch“, damit man vor dem Annehmen weiß, worauf man sich einlässt. */
@Composable
internal fun LangStrip(lang: GameLang, tone: LogoTone, modifier: Modifier = Modifier) {
    val colors = tone.cardColors()
    Row(
        modifier.fillMaxWidth().background(colors.wash, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Text(t(R.string.games_lang_words_in, t(lang.nameRes)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Die Sprache der Partie im Kopf des Spiels (neben dem Namen). */
@Composable
internal fun LangChip(lang: GameLang, tone: LogoTone, modifier: Modifier = Modifier) {
    val colors = tone.cardColors()
    Row(
        modifier.background(colors.wash, CircleShape).border(1.5.dp, colors.edge, CircleShape).padding(start = 9.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
            .clearAndSetSemantics { contentDescription = t(R.string.games_lang_chip_cd, t(lang.nameRes)) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
        Text(t(lang.endonymRes), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Das Blatt beim Einladen zu einem Spiel mit Wörtern (Wörter-Duell): Sprache wählen, dann einladen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GameLanguageSheet(
    kind: GameKind, partnerName: String, selected: GameLang, couple: GameLang?, busy: Boolean,
    onSelect: (GameLang) -> Unit, onInvite: () -> Unit, onChangeCouple: () -> Unit, onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        GameLanguageSheetContent(kind, partnerName, selected, couple, busy, onSelect, onInvite, onChangeCouple, onDismiss)
    }
}

/** Der Inhalt des Blatts ohne Netz und ohne Fenster (für den Render-Prüfstand). [couple] ist die Vorgabe des Paars, null = keine. */
@Composable
internal fun GameLanguageSheetContent(
    kind: GameKind, partnerName: String, selected: GameLang, couple: GameLang?, busy: Boolean,
    onSelect: (GameLang) -> Unit, onInvite: () -> Unit, onChangeCouple: () -> Unit, onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GameLogo(kind, 52.dp)
            Column(Modifier.weight(1f)) {
                Text(t(kind.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Text(t(R.string.games_lang_sheet_sub, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        Text(t(R.string.games_lang_sheet_intro, partnerName), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Text(t(R.string.games_lang_label), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GameLang.entries.forEach { lang -> LangOption(lang, kind.tone, lang == selected, Modifier.weight(1f)) { onSelect(lang) } }
        }
        DefaultRow(couple, onChangeCouple)
        ToneButton(t(R.string.games_lang_invite, partnerName), kind.tone, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.Send, enabled = !busy, minHeight = 54.dp, onClick = onInvite)
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t(R.string.common_abbrechen)) }
    }
}

/** Eine der beiden Sprachen als große Wahlkarte: Kürzel, Name, Art der Tastatur; die gewählte trägt Farbe, Rahmen und Haken. */
@Composable
private fun LangOption(lang: GameLang, tone: LogoTone, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = tone.cardColors()
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.heightIn(min = 104.dp).clip(shape)
            .background(if (selected) colors.wash else scheme.surface, shape)
            .border(if (selected) BorderStroke(2.dp, colors.edge) else BorderStroke(1.5.dp, scheme.outlineVariant), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Column(Modifier.fillMaxWidth().align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lang.code, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
            Text(t(lang.endonymRes), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.onSurface, textAlign = TextAlign.Center)
            Text(t(lang.keyboardRes), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (selected) {
            Box(Modifier.align(Alignment.TopEnd).size(22.dp).background(colors.edge, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.ink, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** „Vorgabe von euch“: die Sprache aus Konto > Paar (oder dass es keine gibt); tippen öffnet die Wahl dafür. */
@Composable
private fun DefaultRow(couple: GameLang?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val value = couple?.let { t(it.endonymRes) } ?: t(R.string.games_lang_default_none)
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape, color = scheme.surface, border = BorderStroke(1.5.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(shape)
            .clickable(role = Role.Button, onClickLabel = if (couple != null) t(R.string.games_lang_default_change) else t(R.string.games_lang_default_set), onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = t(R.string.games_lang_default_cd, value) }
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Outlined.Language, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(t(R.string.games_lang_default_label), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                if (couple != null) t(R.string.games_lang_default_change) else t(R.string.games_lang_default_set),
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.primary
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}
