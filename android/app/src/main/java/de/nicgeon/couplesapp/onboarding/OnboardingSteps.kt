package de.nicgeon.couplesapp.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.AppearanceBody
import de.nicgeon.couplesapp.account.ChoiceCard
import de.nicgeon.couplesapp.account.LanguageCard
import de.nicgeon.couplesapp.account.PillButton
import de.nicgeon.couplesapp.account.SettingsCard
import de.nicgeon.couplesapp.account.StatusText
import de.nicgeon.couplesapp.account.StreakHourRow
import de.nicgeon.couplesapp.account.SwitchRow
import de.nicgeon.couplesapp.account.ThemePreview
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.session.UiPrefs
import de.nicgeon.couplesapp.games.GameLang
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.pet.SpeciesCard

// --- 1. Willkommen und Sprache ---

@Composable
fun WelcomeBody() {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(110.dp).clip(RoundedCornerShape(32.dp)).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Favorite, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(60.dp))
        }
        Text(
            t(R.string.onboarding_welcome_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() }
        )
        Text(t(R.string.onboarding_welcome_text), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    LanguageCard()
}

// --- 2. Mitteilungen ---

/** Die zu Schaltern zusammengefassten Meldungsarten: Gruppe, Titel, Erklärung. */
private val NOTIF_GROUPS: List<Triple<NotifGroup, Int, Int>> = listOf(
    Triple(NotifGroup.MOOD_TOUCH, R.string.onboarding_group_mood, R.string.onboarding_group_mood_hint),
    Triple(NotifGroup.DAILY_QUIZ, R.string.onboarding_group_daily, R.string.onboarding_group_daily_hint),
    Triple(NotifGroup.CARE, R.string.onboarding_group_care, R.string.onboarding_group_care_hint),
    Triple(NotifGroup.MORE, R.string.onboarding_group_more, R.string.onboarding_group_more_hint)
)

/** [providerCard] ist die Wahl des Übertragungswegs (dieselbe Karte wie in Konto > Mitteilungen); sie fragt Android bei Bedarf selbst nach der Erlaubnis. */
@Composable
fun NotifsBody(prefs: NotifPrefs, onPrefs: (NotifPrefs) -> Unit, providerCard: @Composable () -> Unit) {
    providerCard()
    SettingsCard {
        NOTIF_GROUPS.forEach { (group, title, hint) ->
            SwitchRow(t(title), t(hint), prefs.isOn(group)) { onPrefs(prefs.withGroup(group, it)) }
        }
        if (prefs.streak) StreakHourRow(prefs.streakHour) { onPrefs(prefs.copy(streakHour = it)) }
        SwitchRow(t(R.string.notif_names_lock_title), t(R.string.notif_names_lock_hint), prefs.lockNames) { onPrefs(prefs.copy(lockNames = it)) }
    }
    InfoNote(t(R.string.onboarding_notifs_permission_note))
}

// --- 3. Datenschutz der Anzeige ---

@Composable
fun PrivacyBody(screenshotProtection: Boolean, onScreenshotProtection: (Boolean) -> Unit) {
    SettingsCard {
        SwitchRow(t(R.string.account_screen_protect), t(R.string.account_screen_protect_hint), screenshotProtection, onScreenshotProtection)
    }
    SettingsCard {
        Text(t(R.string.onboarding_privacy_data_title), style = MaterialTheme.typography.titleMedium)
        Text(t(R.string.onboarding_privacy_data_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    InfoNote(t(R.string.onboarding_privacy_no_lock))
}

// --- 4. Darstellung ---

@Composable
fun LookBody(ui: UiPrefs, update: ((UiPrefs) -> UiPrefs) -> Unit) {
    AppearanceBody(ui, update)
}

// --- 5. Widgets ---

/** [previews] zeigt zwei echte Widgets (wie Konto > Widgets); ohne Unterstützung des Startbildschirms erklärt ein Hinweis den Weg von Hand. */
@Composable
fun WidgetsBody(canPin: Boolean, onAdd: () -> Unit, previews: @Composable () -> Unit) {
    SettingsCard { previews() }
    SettingsCard {
        Text(t(R.string.onboarding_widgets_title), style = MaterialTheme.typography.titleMedium)
        Text(t(R.string.onboarding_widgets_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (canPin) PillButton(t(R.string.onboarding_widgets_add), tonal = true, onClick = onAdd)
        else Text(t(R.string.widget_pin_unsupported), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    InfoNote(t(R.string.onboarding_widgets_more))
}

// --- 6. Du und dein Partner ---

/** Was der Schritt anzeigt: der eigene Name, entweder schon der Partner, ein erzeugter Code oder die Wahl zwischen Einladen und Eingeben. */
data class PartnerStepState(
    val name: String,
    /** Name des Partners, sobald das Paar verknüpft ist; sonst null */
    val partner: String? = null,
    /** Erzeugter Einladungscode und seine Gültigkeit (schon formatiert) */
    val code: String? = null,
    val validUntil: String? = null,
    val joinInput: String = "",
    val message: String = "",
    val busy: Boolean = false
)

class PartnerStepActions(
    val onName: (String) -> Unit,
    val onInvite: () -> Unit,
    val onJoinInput: (String) -> Unit,
    val onJoin: () -> Unit,
    val onShare: () -> Unit,
    val onCopy: () -> Unit
)

@Composable
fun PartnerBody(state: PartnerStepState, actions: PartnerStepActions) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = state.name,
        onValueChange = { actions.onName(it.take(MAX_NAME)) },
        label = { Text(t(R.string.onboarding_your_name)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    )
    when {
        state.partner != null -> SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DoneMark(true)
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.onboarding_connected_with, state.partner), style = MaterialTheme.typography.titleMedium)
                    Text(t(R.string.onboarding_connected_text), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
        state.code != null -> {
            SettingsCard {
                Text(t(R.string.onboarding_your_code), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text(
                    state.code, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
                state.validUntil?.let {
                    Text(t(R.string.pairing_gueltig_bis, it), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(t(R.string.onboarding_share), Modifier.weight(1f), onClick = actions.onShare)
                    PillButton(t(R.string.onboarding_copy), Modifier.weight(1f), tonal = true, onClick = actions.onCopy)
                }
            }
            SettingsCard {
                Text(t(R.string.onboarding_waiting_title), style = MaterialTheme.typography.titleMedium)
                Text(t(R.string.onboarding_waiting_text), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        else -> {
            // Die volle Hauptfarbe trägt immer das, was gerade dran ist: erst das Erzeugen, mit einem eingegebenen Code das Verbinden
            val hasCode = state.joinInput.isNotBlank()
            SettingsCard {
                Text(t(R.string.onboarding_invite_title), style = MaterialTheme.typography.titleMedium)
                Text(t(R.string.onboarding_invite_text), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                PillButton(t(R.string.pairing_einladungscode_erzeugen), tonal = hasCode, enabled = !state.busy, onClick = actions.onInvite)
            }
            Text(t(R.string.pairing_oder), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            SettingsCard {
                Text(t(R.string.onboarding_join_title), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = state.joinInput,
                    onValueChange = { actions.onJoinInput(it.uppercase().take(MAX_CODE)) },
                    label = { Text(t(R.string.pairing_code_deines_partners)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                PillButton(t(R.string.pairing_mit_partner_verbinden), tonal = !hasCode, enabled = !state.busy && hasCode, onClick = actions.onJoin)
            }
        }
    }
    StatusText(state.message)
}

/** Grenzen der Eingaben (der Server prüft sie auch: Anzeigename 100, Einladungscode kurz). */
const val MAX_NAME = 100
const val MAX_CODE = 16

// --- 7. Haustier ---

// --- 7. Sprache für euch ---

/**
 * Die Sprache, die ihr für Spiele mit Wörtern vorgebt. [noticeTitle] und [noticeSub] stehen über der Wahl, wenn für euch schon eine eingestellt ist; [shown] ist die
 * gewählte Sprache, null heißt „bei jeder Partie entscheiden“.
 */
@Composable
fun LanguageBody(noticeTitle: String?, noticeSub: String?, shown: GameLang?, onSelect: (GameLang) -> Unit, onEach: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (noticeTitle != null) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(scheme.primaryContainer).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DoneMark(true)
            Column(Modifier.weight(1f)) {
                Text(noticeTitle, style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer)
                if (noticeSub != null) Text(noticeSub, style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
            }
        }
    }
    SettingsCard {
        Text(t(R.string.onboarding_lang_label), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
            GameLang.entries.forEach { lang ->
                ChoiceCard(label = t(lang.endonymRes), selected = shown == lang, modifier = Modifier.weight(1f), onClick = { onSelect(lang) }) {
                    Text(lang.code, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = shown == null, role = Role.RadioButton, onClick = onEach),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RadioButton(selected = shown == null, onClick = null)
            Text(t(R.string.onboarding_lang_each), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
    InfoNote(t(R.string.onboarding_lang_shared))
    InfoNote(t(R.string.onboarding_lang_scope))
}

/** [banner] steht über der Wahl, wenn man eben erst verbunden wurde. */
@Composable
fun PetBody(banner: String?, species: String, onSpecies: (String) -> Unit, name: String, onName: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (banner != null) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(scheme.primaryContainer).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DoneMark(true)
            Text(banner, style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer, modifier = Modifier.weight(1f))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        SpeciesCard("cat", t(R.string.pet_katze), species == "cat", Modifier.weight(1f)) { onSpecies("cat") }
        SpeciesCard("dog", t(R.string.pet_hund), species == "dog", Modifier.weight(1f)) { onSpecies("dog") }
    }
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(MAX_PET_NAME)) },
        label = { Text(t(R.string.pet_name)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    )
    InfoNote(t(R.string.onboarding_pet_shared))
}

const val MAX_PET_NAME = 50

// --- 8. Fertig ---

/** Eine Zeile der Zusammenfassung: erledigt (Haken) oder noch offen (Uhr). */
data class DoneRow(@StringRes val title: Int, val value: String, val done: Boolean)

@Composable
fun DoneBody(rows: List<DoneRow>) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(30.dp)).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(52.dp))
        }
    }
    SettingsCard {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DoneMark(row.done)
                Column(Modifier.weight(1f)) {
                    Text(t(row.title), style = MaterialTheme.typography.titleMedium)
                    Text(row.value, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
    InfoNote(t(R.string.onboarding_done_later))
}

/** Haken für Erledigtes, Uhr für Offenes. Der Zustand steht zusätzlich im Text der Zeile (nicht nur in der Farbe). */
@Composable
private fun DoneMark(done: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(if (done) scheme.primary else scheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (done) Icons.Outlined.Check else Icons.Outlined.Schedule, contentDescription = null,
            tint = if (done) scheme.onPrimary else scheme.onSurfaceVariant, modifier = Modifier.size(16.dp)
        )
    }
}

// --- Kurzfassung für ein neues Gerät ---

/** Meldungen an/aus, Bildschirmschutz und Design: das, was zu einem Gerät gehört; Name, Paar und Haustier hängen am Konto und sind schon da. */
@Composable
fun ShortBody(
    notifOn: Boolean, onNotifOn: (Boolean) -> Unit, providerCard: @Composable () -> Unit,
    screenshotProtection: Boolean, onScreenshotProtection: (Boolean) -> Unit,
    themeMode: String, onTheme: (String) -> Unit
) {
    SettingsCard {
        SwitchRow(t(R.string.onboarding_short_notifs), t(R.string.onboarding_short_notifs_hint), notifOn, onNotifOn)
        SwitchRow(t(R.string.account_screen_protect), t(R.string.account_screen_protect_hint), screenshotProtection, onScreenshotProtection)
    }
    if (notifOn) providerCard()
    SettingsCard {
        Text(t(R.string.account_design), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("system" to t(R.string.account_system), "light" to t(R.string.account_hell), "dark" to t(R.string.account_dunkel)).forEach { (id, label) ->
                ChoiceCard(label, themeMode == id, Modifier.weight(1f), onClick = { onTheme(id) }) { ThemePreview(id) }
            }
        }
    }
}
