package de.nicgeon.couplesapp.account

import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.tPlural
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.QuizPackResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.session.UiPrefs
import de.nicgeon.couplesapp.pairing.partnerLabel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.voucher.WebAccountSection
import de.nicgeon.couplesapp.notify.NotifChannel
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.applyNotifPrefs
import de.nicgeon.couplesapp.notify.Notifier
import androidx.compose.ui.platform.LocalContext
import de.nicgeon.couplesapp.notify.ReminderWorker
import de.nicgeon.couplesapp.push.PushManager
import de.nicgeon.couplesapp.push.PushPrefs
import de.nicgeon.couplesapp.push.PushProvider
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

// --- Gemeinsame Bausteine der Unterseiten (siehe Designkonzept, Konto) ---

/** Rahmen einer Unterseite: Zurück-Pfeil, zentrierter Titel, scrollender Inhalt. */
@Composable
internal fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.common_zurueck)) }
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun SettingsCard(modifier: Modifier = Modifier, containerColor: Color = MaterialTheme.colorScheme.surface, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = if (containerColor == MaterialTheme.colorScheme.surface) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
internal fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun PillButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, tonal: Boolean = false, onClick: () -> Unit) {
    val m = modifier.fillMaxWidth().height(52.dp)
    if (tonal) FilledTonalButton(onClick = onClick, enabled = enabled, shape = CircleShape, modifier = m) { Text(label) }
    else Button(onClick = onClick, enabled = enabled, shape = CircleShape, modifier = m) { Text(label) }
}

@Composable
internal fun StatusText(text: String) {
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// --- Profil ---

@Composable
internal fun ProfilePage(viewModel: AppViewModel, onBack: () -> Unit) {
    val token = viewModel.token ?: return
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(viewModel.displayName ?: "") }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        viewModel.apiClient.account(token).onSuccess {
            name = it.displayName ?: ""
            viewModel.updateProfile(it.displayName, it.notificationsEnabled)
        }
    }
    SettingsPage(t(R.string.account_profil), onBack) {
        SettingsCard {
            Text(t(R.string.common_e_mail), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(viewModel.email ?: "–", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(t(R.string.account_anzeigename)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            PillButton(t(R.string.common_speichern)) {
                scope.launch {
                    status = t(R.string.account_speichere)
                    viewModel.apiClient.updateProfile(token, displayName = name)
                        .onSuccess {
                            viewModel.updateProfile(it.displayName, it.notificationsEnabled)
                            status = t(R.string.account_gespeichert)
                        }
                        .onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                }
            }
            StatusText(status)
        }
    }
}

// --- Mitteilungen ---

@Composable
internal fun NotificationsPage(viewModel: AppViewModel, partner: PartnerResponse?, onBack: () -> Unit) {
    val token = viewModel.token ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { NotifStore(context.applicationContext) }
    var prefs by remember { mutableStateOf(NotifPrefs()) }
    var loaded by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var allowed by remember { mutableStateOf(Notifier.canPost(context)) }
    var pushOn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        prefs = store.loadPrefs(); loaded = true
        while (true) {
            pushOn = store.loadPush().provider != de.nicgeon.couplesapp.push.PushProvider.OFF
            kotlinx.coroutines.delay(2_000)
        }
    }

    fun update(next: NotifPrefs) {
        prefs = next
        scope.launch { applyNotifPrefs(context, viewModel, token, store, next) }
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        allowed = Notifier.canPost(context)
        if (granted && allowed) {
            status = ""
            update(prefs.copy(enabled = true))
        } else {
            status = t(R.string.account_ohne_erlaubnis_kann_die_app)
        }
    }

    SettingsPage(t(R.string.account_mitteilungen), onBack) {
        SettingsCard {
            SwitchRow(
                title = t(R.string.account_erinnerungen_und_hinweise),
                subtitle = t(R.string.account_die_app_prueft_im_hintergrund_2),
                checked = prefs.enabled && loaded,
                onCheckedChange = { on ->
                    if (!on) {
                        status = ""
                        update(prefs.copy(enabled = false))
                    } else if (Notifier.canPost(context)) {
                        status = ""
                        update(prefs.copy(enabled = true))
                    } else if (android.os.Build.VERSION.SDK_INT >= 33) {
                        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        status = t(R.string.account_mitteilungen_sind_fuer_diese_app)
                    }
                }
            )
            StatusText(status)
        }
        PushProviderCard(viewModel, partner)
        if ((prefs.enabled && allowed) || pushOn) {
            SettingsCard {
                Text(t(R.string.notif_names_title), style = MaterialTheme.typography.titleMedium)
                Text(t(R.string.notif_names_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SwitchRow(t(R.string.notif_names_lock_title), t(R.string.notif_names_lock_hint), prefs.lockNames) { update(prefs.copy(lockNames = it)) }
            }
            SettingsCard {
                Text(t(R.string.account_was_soll_gemeldet_werden), style = MaterialTheme.typography.titleMedium)
                SwitchRow(t(R.string.account_streak_erinnerung), t(R.string.account_abends_wenn_euer_tag_noch), prefs.streak) { update(prefs.copy(streak = it)) }
                if (prefs.streak) StreakHourRow(prefs.streakHour) { update(prefs.copy(streakHour = it)) }
                SwitchRow(t(R.string.account_stimmung_des_partners), t(R.string.account_wenn_sich_seine_stimmung_aendert), prefs.partnerMood) { update(prefs.copy(partnerMood = it)) }
                SwitchRow(t(R.string.common_quiz), t(R.string.account_wenn_dein_partner_fragen_beantwortet), prefs.partnerQuiz) { update(prefs.copy(partnerQuiz = it)) }
                SwitchRow(t(R.string.common_gutscheine), t(R.string.account_geschenkt_oder_zum_einloesen_angefra), prefs.vouchers) { update(prefs.copy(vouchers = it)) }
                SwitchRow(t(R.string.common_haustier), t(R.string.account_wenn_es_hunger_hat_oder), prefs.pet) { update(prefs.copy(pet = it)) }
                SwitchRow(t(R.string.daily_title), t(R.string.account_daily_switch_hint), prefs.daily) { update(prefs.copy(daily = it)) }
                SwitchRow(t(R.string.touch_sheet_title), t(R.string.account_touch_switch_hint), prefs.touch) { update(prefs.copy(touch = it)) }
                SwitchRow(t(R.string.review_title), t(R.string.account_review_switch_hint), prefs.review) { update(prefs.copy(review = it)) }
                SwitchRow(t(R.string.account_jahrestag), t(R.string.account_am_jahrestag_den_ihr_im), prefs.anniversary) { update(prefs.copy(anniversary = it)) }
                SwitchRow(t(R.string.countdown_title), t(R.string.account_countdown_switch_hint), prefs.countdown) { update(prefs.copy(countdown = it)) }
                SwitchRow(t(R.string.notif_points_title), t(R.string.notif_points_hint), prefs.points) { update(prefs.copy(points = it)) }
                SwitchRow(t(R.string.lists_title), t(R.string.notif_lists_hint), prefs.lists) { update(prefs.copy(lists = it)) }
                SwitchRow(t(R.string.memories_title), t(R.string.notif_memories_hint), prefs.memories) { update(prefs.copy(memories = it)) }
                SwitchRow(t(R.string.games_title), t(R.string.notif_games_hint), prefs.games) { update(prefs.copy(games = it)) }
            }
            PillButton(t(R.string.account_test_mitteilung_senden), tonal = true) {
                Notifier.post(context, NotifChannel.REMINDER, 9000, t(R.string.account_es_funktioniert), t(R.string.account_so_sehen_mitteilungen_von_eurer))
            }
        }
        Text(
            t(R.string.account_die_app_prueft_im_hintergrund) +
                t(R.string.account_zwischen_22_und_8_uhr) +
                t(R.string.account_sofortige_push_meldungen_gibt_es),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Uhrzeit der abendlichen Streak-Erinnerung (16 bis 21 Uhr), mit zwei Knöpfen zum Verstellen. */
@Composable
internal fun StreakHourRow(hour: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(t(R.string.account_uhrzeit), style = MaterialTheme.typography.titleMedium)
            Text(t(R.string.account_ab_00_uhr, hour), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = { onChange((hour - 1).coerceAtLeast(16)) }, enabled = hour > 16) { Text("−") }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { onChange((hour + 1).coerceAtMost(21)) }, enabled = hour < 21) { Text("+") }
    }
}

// Live-Meldungen zu Gutscheinen: jede Person wählt ihren Zustellweg selbst

@Composable
internal fun PushProviderCard(viewModel: AppViewModel, partner: PartnerResponse?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = remember(context) {
        var c = context
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        c as? android.app.Activity
    }
    val scope = rememberCoroutineScope()
    val store = remember { NotifStore(context.applicationContext) }
    var prefs by remember { mutableStateOf(PushPrefs()) }
    var fcmOffered by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var distributor by remember { mutableStateOf<String?>(null) }
    var canPost by remember { mutableStateOf(Notifier.canPost(context)) }

    fun refreshDistributor() {
        distributor = org.unifiedpush.android.connector.UnifiedPush.getSavedDistributor(context)?.let { pkg ->
            runCatching {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }
    // Der Abgleich läuft im Hintergrund: Stand („angemeldet“, Hinweise) solange die Seite offen ist nachziehen
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(2_000)
            prefs = store.loadPush()
            refreshDistributor()
            canPost = Notifier.canPost(context)
        }
    }
    LaunchedEffect(Unit) {
        prefs = store.loadPush()
        refreshDistributor()
        // Google-Weg nur anbieten, wenn Firebase konfiguriert ist, Play-Dienste da sind und das Couples-Backend FCM kann
        // (von dort kommen Stimmung, Quiz, Haustier …; BonBon allein genügt nicht)
        if (PushManager.isFcmUsable(context)) {
            fcmOffered = viewModel.token?.let { viewModel.apiClient.pushFcmAvailable(it) } == true
        }
    }

    var showPicker by remember { mutableStateOf(false) }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { canPost = Notifier.canPost(context) }
    fun askForPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }
    val up = org.unifiedpush.android.connector.UnifiedPush

    fun installedDistributors(): List<Pair<String, String>> =
        up.getDistributors(context).filter { it != context.packageName }.map { pkg ->
            pkg to runCatching {
                context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }

    fun connectUnifiedPush() {
        val list = installedDistributors()
        when {
            list.isEmpty() -> status = t(R.string.account_keine_verteil_app_gefunden_installie)
            up.getSavedDistributor(context) != null -> { up.register(context); status = "" }
            list.size == 1 -> { up.saveDistributor(context, list.single().first); up.register(context); status = ""; refreshDistributor() }
            else -> showPicker = true
        }
    }

    if (showPicker) {
        val list = installedDistributors()
        var selected by remember { mutableStateOf(up.getSavedDistributor(context) ?: list.firstOrNull()?.first) }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(t(R.string.account_verteil_app_waehlen)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (list.isEmpty()) {
                        Text(t(R.string.account_keine_verteil_app_gefunden_installie_2))
                    }
                    list.forEach { (pkg, label) ->
                        PushChoice(label, pkg, selected == pkg) { selected = pkg }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = selected != null && list.isNotEmpty(), onClick = {
                    selected?.let { up.saveDistributor(context, it) }
                    up.register(context)
                    refreshDistributor()
                    showPicker = false
                    status = ""
                }) { Text(t(R.string.common_uebernehmen)) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }

    fun choose(provider: PushProvider) {
        if (provider == prefs.provider) return
        status = ""
        if (provider != PushProvider.OFF && !canPost) askForPermission()
        scope.launch {
            PushManager.setProvider(context, provider)
            prefs = store.loadPush()
            when (provider) {
                PushProvider.UNIFIEDPUSH -> connectUnifiedPush()
                PushProvider.FCM -> {
                    val token = PushManager.fetchFcmToken(context)
                    if (token == null) status = t(R.string.account_das_google_token_konnte_nicht)
                    else PushManager.onFcmToken(context, token)
                }
                PushProvider.OFF -> Unit
            }
            prefs = store.loadPush()
        }
    }

    SettingsCard {
        Text(t(R.string.account_live_meldungen), style = MaterialTheme.typography.titleMedium)
        Text(
            t(R.string.account_wie_sollen_meldungen_deines_partners) +
                t(R.string.account_du_entscheidest_selbst_ohne_auswahl),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PushChoice(t(R.string.account_aus), t(R.string.account_nur_die_pruefung_im_hintergrund), prefs.provider == PushProvider.OFF) { choose(PushProvider.OFF) }
        PushChoice(
            t(R.string.account_unifiedpush),
            t(R.string.account_unabhaengig_von_google_ueber_eine),
            prefs.provider == PushProvider.UNIFIEDPUSH
        ) { choose(PushProvider.UNIFIEDPUSH) }
        if (fcmOffered || prefs.provider == PushProvider.FCM) {
            PushChoice(t(R.string.account_google_fcm), t(R.string.account_ueber_google_dienste_ohne_zusatz), prefs.provider == PushProvider.FCM) { choose(PushProvider.FCM) }
            // Beim Google-Weg sieht Google, was in der Meldung steht: der Name und das Gefühl (freie Texte nie)
            Text(
                t(R.string.notif_google_sees_names),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (prefs.provider == PushProvider.UNIFIEDPUSH) {
            Text(
                distributor?.let { t(R.string.account_verteil_app, it) } ?: t(R.string.account_noch_keine_verteil_app_gewaehlt),
                style = MaterialTheme.typography.bodyMedium
            )
            PillButton(t(R.string.account_verteil_app_waehlen), tonal = true) { showPicker = true }
        }
        if (prefs.provider != PushProvider.OFF) {
            Text(
                when {
                    prefs.registered && prefs.registeredVouchers -> t(R.string.account_angemeldet_server_und_gutscheine)
                    prefs.registered -> t(R.string.account_angemeldet_nur_server)
                    else -> t(R.string.account_noch_nicht_angemeldet_das_passiert)
                },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (prefs.provider != PushProvider.OFF && !canPost) {
            Text(
                t(R.string.account_android_erlaubt_der_app_noch),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PillButton(t(R.string.account_mitteilungen_erlauben), tonal = true) { askForPermission() }
        }
        StatusText(status.ifEmpty { prefs.notice.orEmpty() })
    }
}

@Composable
private fun PushChoice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
    ) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// --- Paar ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CouplePage(viewModel: AppViewModel, partner: PartnerResponse?, onBack: () -> Unit) {
    val token = viewModel.token ?: return
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }
    var showUnpair by remember { mutableStateOf(false) }
    var showNickname by remember { mutableStateOf(false) }
    var nickBusy by remember { mutableStateOf(false) }
    var nickError by remember { mutableStateOf("") }
    var showLanguage by remember { mutableStateOf(false) }
    var languageBusy by remember { mutableStateOf(false) }
    var languageError by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val context = LocalContext.current

    SettingsPage(t(R.string.account_paar), onBack) {
        if (partner == null) {
            SettingsCard { Text(t(R.string.account_du_bist_noch_mit_niemandem)) }
            return@SettingsPage
        }
        SettingsCard {
            Text(t(R.string.account_verbunden_mit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val realName = partnerLabel(null, partner.displayName, partner.email).orEmpty()
            Text(realName, style = MaterialTheme.typography.titleLarge)
            NicknameRow(realName, partner.nickname) { nickError = ""; showNickname = true }
            NicknameHint(realName)
            Text(t(R.string.account_jubilaeum), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(partner.anniversaryDate?.let { formatDate(it) } ?: t(R.string.account_noch_nicht_festgelegt), style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = { showDatePicker = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (partner.anniversaryDate != null) t(R.string.account_jubilaeumsdatum_aendern) else t(R.string.account_jubilaeumsdatum_festlegen))
            }
            StatusText(status)
        }
        // Die Sprache für Spiele mit Wörtern: gilt für beide, jede Person darf sie ändern
        SettingsCard { CoupleLanguageRow(partner.gameLanguage) { languageError = ""; showLanguage = true } }
        SettingsCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
            Text(t(R.string.account_paar_aufloesen), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                t(R.string.account_ihr_werdet_getrennt_und_koennt_2),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            OutlinedButton(
                onClick = { showUnpair = true },
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text(t(R.string.account_paar_aufloesen_2), color = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }

    if (showNickname && partner != null) {
        val realName = partnerLabel(null, partner.displayName, partner.email).orEmpty()
        NicknameSheet(
            partnerName = realName, current = partner.nickname, busy = nickBusy, error = nickError,
            onSave = { value ->
                nickBusy = true; nickError = ""
                scope.launch {
                    viewModel.apiClient.setNickname(token, value)
                        .onSuccess {
                            viewModel.pairingRepository.onPartnerFound(PartnerStatus.Found(it))
                            // Widgets und Meldungen nennen den Partner ab jetzt beim neuen Namen
                            de.nicgeon.couplesapp.widget.WidgetRefresh.request(context.applicationContext)
                            showNickname = false
                        }
                        .onFailure { nickError = t(R.string.nick_error, it.userMessage()) }
                    nickBusy = false
                }
            },
            onDismiss = { showNickname = false }
        )
    }

    if (showLanguage && partner != null) {
        CoupleLanguageSheet(
            current = partner.gameLanguage, busy = languageBusy, error = languageError,
            onSave = { value ->
                languageBusy = true; languageError = ""
                scope.launch {
                    viewModel.apiClient.setGameLanguage(token, value)
                        .onSuccess {
                            viewModel.pairingRepository.onPartnerFound(PartnerStatus.Found(it))
                            showLanguage = false
                        }
                        .onFailure { languageError = t(R.string.couple_lang_error, it.userMessage()) }
                    languageBusy = false
                }
            },
            onDismiss = { showLanguage = false }
        )
    }

    if (showDatePicker && partner != null) {
        val initial = partner.anniversaryDate
            ?.let { runCatching { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull() }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = pickerState.selectedDateMillis
                    showDatePicker = false
                    if (millis != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        status = t(R.string.account_speichere)
                        scope.launch {
                            viewModel.apiClient.updateAnniversary(token, date.toString())
                                .onSuccess {
                                    viewModel.pairingRepository.onPartnerFound(PartnerStatus.Found(it))
                                    status = ""
                                }
                                .onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                        }
                    }
                }) { Text(t(R.string.common_uebernehmen)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(t(R.string.common_abbrechen)) } }
        ) { DatePicker(state = pickerState) }
    }

    if (showUnpair) {
        AlertDialog(
            onDismissRequest = { showUnpair = false },
            title = { Text(t(R.string.account_paar_aufloesen_3)) },
            text = {
                Text(
                    t(R.string.account_ihr_werdet_getrennt_und_koennt) +
                        t(R.string.account_eure_gemeinsamen_paar_daten_verbindu)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showUnpair = false
                    scope.launch {
                        status = t(R.string.account_trenne)
                        viewModel.apiClient.unpair(token)
                            .onSuccess {
                                status = ""
                                // Sonst zeigt der Start-Tab bis zum nächsten eigenen Fetch weiter den alten Partner.
                                viewModel.pairingRepository.onUnpaired()
                                // Gutscheine gehören zum Paar: Sitzung und Cache verwerfen.
                                viewModel.voucherRepository.onUnpaired()
                                // Die Widgets auf dem Startbildschirm zeigen nichts mehr vom alten Paar
                                viewModel.clearWidgetData()
                                viewModel.pointsSummary = null
                                onBack()
                            }
                            .onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                    }
                }) { Text(t(R.string.account_trennen)) }
            },
            dismissButton = { TextButton(onClick = { showUnpair = false }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

private fun formatDate(iso: String): String = runCatching {
    LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG).withLocale(AppLocale.locale()))
}.getOrDefault(iso)

// --- Darstellung ---

@Composable
internal fun AppearancePage(viewModel: AppViewModel, onBack: () -> Unit) {
    SettingsPage(t(R.string.account_darstellung), onBack) {
        LanguageCard()
        AppearanceBody(viewModel.ui) { viewModel.updateUi(it) }
        // Ein Schild verschwindet, sobald man das Möbel benutzt hat; hier holt man alle zurück
        val hidden = de.nicgeon.couplesapp.home.hiddenTagCount(viewModel.seenTags)
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(t(R.string.account_tags_again_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (hidden == 0) t(R.string.account_tags_none) else tPlural(R.plurals.account_tags_hidden, hidden),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(14.dp))
                FilledTonalButton(onClick = { viewModel.showAllTags() }, enabled = hidden > 0, shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(t(R.string.account_tags_again_button))
                }
            }
        }
    }
}

/** Sprache der App (System, Deutsch, Englisch); der Wechsel startet die Activity neu, damit alle Texte greifen. */
@Composable
internal fun LanguageCard() {
    val context = LocalContext.current
    SettingsCard {
        Text(t(R.string.account_language), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(AppLocale.SYSTEM to t(R.string.account_system), "de" to "Deutsch", "en" to "English").forEach { (id, label) ->
                ChoiceCard(
                    label = label,
                    selected = AppLocale.selected() == id,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (AppLocale.selected() != id) {
                            AppLocale.setLanguage(context, id)
                            Notifier.ensureChannels(context.applicationContext)
                            (context as? android.app.Activity)?.recreate()
                        }
                    }
                ) { Text(if (id == AppLocale.SYSTEM) "🌐" else id.uppercase(), style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
}

/** Design, Startseite und die Schalter der Darstellung: gemeinsam für Konto > Darstellung und die Einrichtung beim ersten Start. */
@Composable
internal fun AppearanceBody(ui: UiPrefs, update: ((UiPrefs) -> UiPrefs) -> Unit) {
    SettingsCard {
        Text(t(R.string.account_design), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("system" to t(R.string.account_system), "light" to t(R.string.account_hell), "dark" to t(R.string.account_dunkel)).forEach { (id, label) ->
                ChoiceCard(
                    label = label,
                    selected = ui.themeMode == id,
                    modifier = Modifier.weight(1f),
                    onClick = { update { it.copy(themeMode = id) } }
                ) { ThemePreview(id) }
            }
        }
    }
    SettingsCard {
        Text(t(R.string.account_startseite), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("room" to t(R.string.account_wohnzimmer), "list" to t(R.string.account_liste)).forEach { (id, label) ->
                ChoiceCard(
                    label = label,
                    selected = ui.homeLayout == id,
                    modifier = Modifier.weight(1f),
                    onClick = { update { it.copy(homeLayout = id) } }
                ) { LayoutPreview(id) }
            }
        }
        Text(
            t(R.string.account_die_liste_zeigt_stimmung_haustier),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    SettingsCard {
        SwitchRow(t(R.string.account_lampen_leuchten_auf), t(R.string.account_eine_lampe_pulsiert_wenn_sich), ui.pulseLamps) { on ->
            update { it.copy(pulseLamps = on) }
        }
        SwitchRow(t(R.string.account_tageszeit_im_fenster), t(R.string.account_das_fenster_zeigt_tag_abend), ui.windowTime) { on ->
            update { it.copy(windowTime = on) }
        }
        SwitchRow(t(R.string.account_weniger_bewegung), t(R.string.account_schaltet_animationen_in_der_szene), ui.reduceMotion) { on ->
            update { it.copy(reduceMotion = on) }
        }
        SwitchRow(t(R.string.account_deco_title), t(R.string.account_deco_hint), ui.anniversaryDeco) { on ->
            update { it.copy(anniversaryDeco = on) }
        }
        SwitchRow(t(R.string.account_tags_title), t(R.string.account_tags_hint), ui.roomLabels) { on ->
            update { it.copy(roomLabels = on) }
        }
        SwitchRow(t(R.string.account_today_title), t(R.string.account_today_hint), ui.todayCard) { on ->
            update { it.copy(todayCard = on) }
        }
        SwitchRow(t(R.string.account_game_haptics_title), t(R.string.account_game_haptics_hint), ui.gameHaptics) { on ->
            update { it.copy(gameHaptics = on) }
        }
    }
}

@Composable
internal fun ChoiceCard(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, preview: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .border(if (selected) 2.5.dp else 0.dp, if (selected) scheme.primary else Color.Transparent, MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
    ) {
        preview()
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
internal fun ThemePreview(mode: String) {
    val light = Color(0xFFF7F3FB)
    val dark = Color(0xFF1A1230)
    val bar = if (mode == "dark") Color(0xFFB79CFF) else Color(0xFF7A52D6)
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 84.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                when (mode) {
                    "light" -> androidx.compose.ui.graphics.SolidColor(light)
                    "dark" -> androidx.compose.ui.graphics.SolidColor(dark)
                    else -> androidx.compose.ui.graphics.Brush.linearGradient(
                        0.5f to light, 0.5f to dark,
                        start = androidx.compose.ui.geometry.Offset(0f, 0f),
                        end = androidx.compose.ui.geometry.Offset(170f, 230f)
                    )
                }
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
    ) {
        Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(bar))
    }
}

@Composable
internal fun LayoutPreview(layout: String) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(width = 96.dp, height = 70.dp)
            .clip(MaterialTheme.shapes.small)
            .background(scheme.surfaceVariant)
    ) {
        if (layout == "room") {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(26.dp).background(scheme.outline.copy(alpha = 0.35f)))
            Box(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 8.dp).size(16.dp).clip(CircleShape).background(scheme.secondary))
            Box(Modifier.align(Alignment.TopEnd).padding(end = 14.dp, top = 8.dp).size(16.dp).clip(CircleShape).background(scheme.primary))
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(24.dp).clip(MaterialTheme.shapes.extraSmall).background(scheme.primary))
        } else {
            Column(Modifier.padding(10.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                repeat(3) { Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(scheme.outline.copy(alpha = 0.55f))) }
            }
        }
    }
}

// --- Sicherheit ---

@Composable
internal fun SecurityPage(viewModel: AppViewModel, onBack: () -> Unit) {
    val token = viewModel.token ?: return
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    SettingsPage(t(R.string.account_sicherheit), onBack) {
        SettingsCard {
            Text(t(R.string.account_passwort_aendern), style = MaterialTheme.typography.titleMedium)
            PasswordField(t(R.string.account_aktuelles_passwort), current) { current = it }
            PasswordField(t(R.string.account_neues_passwort_mind_8_zeichen), new) { new = it }
            PasswordField(t(R.string.common_neues_passwort_bestaetigen), repeat) { repeat = it }
            PillButton(t(R.string.account_passwort_aendern)) {
                when {
                    new != repeat -> status = t(R.string.common_die_neuen_passwoerter_stimmen_nicht)
                    new.length < 8 -> status = t(R.string.account_das_neue_passwort_braucht_mindestens)
                    else -> scope.launch {
                        status = t(R.string.account_aendere)
                        viewModel.apiClient.changePassword(token, current, new)
                            .onSuccess {
                                status = t(R.string.account_passwort_geaendert)
                                current = ""; new = ""; repeat = ""
                            }
                            .onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                    }
                }
            }
            StatusText(status)
        }
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(t(R.string.account_angemeldet_als), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(viewModel.email ?: "–", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { viewModel.logout() }, shape = CircleShape) { Text(t(R.string.account_abmelden)) }
            }
        }
        SettingsCard {
            SwitchRow(t(R.string.account_screen_protect), t(R.string.account_screen_protect_hint), viewModel.ui.screenshotProtection) { on ->
                viewModel.updateUi { it.copy(screenshotProtection = on) }
            }
        }
        DevicesCard(viewModel, token)
    }
}

/** Angemeldete Geräte: jedes lässt sich einzeln abmelden, oder alle anderen auf einmal. */
@Composable
private fun DevicesCard(viewModel: AppViewModel, token: String) {
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<de.nicgeon.couplesapp.core.network.SessionDto>?>(null) }
    var reload by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(reload, token) {
        viewModel.apiClient.sessions(token).onSuccess { sessions = it }
    }
    SettingsCard {
        Text(t(R.string.account_devices_title), style = MaterialTheme.typography.titleMedium)
        Text(t(R.string.account_devices_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val list = sessions
        if (list == null) {
            Text(t(R.string.voucher_lade), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            list.forEach { device ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(device.deviceName ?: t(R.string.account_device_unknown), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(
                            if (device.current) t(R.string.account_device_this) else t(R.string.account_device_last_used, lastUsed(device.lastUsedAt)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!device.current) {
                        TextButton(onClick = {
                            scope.launch {
                                viewModel.apiClient.revokeSession(token, device.id).onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                                reload++
                            }
                        }) { Text(t(R.string.account_device_sign_out)) }
                    }
                }
            }
            if (list.size > 1) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            // Alle Sitzungen beenden; diese Anmeldung eingeschlossen, darum danach auf den Anmeldebildschirm
                            viewModel.apiClient.logoutAll(token).onFailure { status = t(R.string.common_fehler, it.userMessage()) }.onSuccess { viewModel.logout() }
                        }
                    },
                    shape = CircleShape, modifier = Modifier.fillMaxWidth()
                ) { Text(t(R.string.account_sign_out_everywhere)) }
            }
        }
        StatusText(status)
    }
}

private fun lastUsed(iso: String): String =
    runCatching {
        java.time.OffsetDateTime.parse(iso).toLocalDate().format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(AppLocale.locale()))
    }.recoverCatching {
        java.time.Instant.parse(iso).atZone(java.time.ZoneId.systemDefault()).toLocalDate().format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(AppLocale.locale()))
    }.getOrDefault(iso)

@Composable
internal fun PasswordField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    )
}

// --- Eigene Quizzes ---

@Composable
internal fun QuizzesPage(viewModel: AppViewModel, onCreate: () -> Unit, onBack: () -> Unit) {
    val token = viewModel.token ?: return
    val scope = rememberCoroutineScope()
    var packs by remember { mutableStateOf<List<QuizPackResponse>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<QuizPackResponse?>(null) }
    LaunchedEffect(reload) {
        viewModel.apiClient.quizPacks(token).onSuccess { all -> packs = all.filter { it.isCustom } }
    }
    SettingsPage(t(R.string.account_eigene_quizzes), onBack) {
        SettingsCard {
            if (packs.isEmpty()) {
                Text(t(R.string.account_noch_keine_eigenen_quizzes), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                packs.forEach { pack ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pack.title, style = MaterialTheme.typography.titleMedium)
                            Text(t(R.string.account_fragen, pack.questionCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { deleteTarget = pack }) {
                            Icon(Icons.Filled.Delete, contentDescription = t(R.string.account_loeschen, pack.title))
                        }
                    }
                }
            }
            PillButton(t(R.string.account_neues_quiz_erstellen), onClick = onCreate)
            StatusText(status)
        }
    }
    deleteTarget?.let { pack ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(t(R.string.account_loeschen_2, pack.title)) },
            text = { Text(t(R.string.account_das_quiz_und_alle_antworten)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        viewModel.apiClient.deleteQuizPack(token, pack.id)
                            .onSuccess { reload++ }
                            .onFailure { status = t(R.string.common_fehler, it.userMessage()) }
                    }
                }) { Text(t(R.string.account_loeschen_3)) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(t(R.string.common_abbrechen)) } }
        )
    }
}

// --- Gutscheine im Web ---

@Composable
internal fun WebVouchersPage(viewModel: AppViewModel, partner: PartnerResponse?, onBack: () -> Unit) {
    SettingsPage(t(R.string.account_gutscheine_im_web), onBack) {
        SettingsCard {
            if (partner == null) Text(t(R.string.account_dafuer_brauchst_du_einen_verbundenen))
            else WebAccountSection(viewModel = viewModel, partner = partner)
        }
    }
}

// --- Daten und Speicher ---

@Composable
internal fun DataPage(viewModel: AppViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf(viewModel.cacheSizeBytes()) }
    var pending by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    var showDelete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { pending = viewModel.pendingChangeCount() }

    // Daten-Export (Entwurf „Daten-Export“): Größe laden, eine fertige Datei aus früherem Start wiederfinden
    val export = viewModel.export
    val context = androidx.compose.ui.platform.LocalContext.current
    val online by viewModel.networkMonitor.isOnline.collectAsState()
    var exportPhotos by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var showContents by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { export.restore() }
    LaunchedEffect(export.state::class, online) { if (online && export.state !is de.nicgeon.couplesapp.export.ExportState.Building) export.loadSummary() }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val done = export.state as? de.nicgeon.couplesapp.export.ExportState.Done
        if (uri != null && done != null) {
            status = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out -> done.file.inputStream().use { it.copyTo(out) } } ?: error("no stream")
                t(R.string.export_saved)
            }.getOrElse { t(R.string.export_save_failed) }
        }
    }
    val freeBytes = remember(export.summary, exportPhotos, export.state) { export.freeBytes() }

    SettingsPage(t(R.string.account_daten_und_speicher), onBack) {
        de.nicgeon.couplesapp.export.ExportCard(
            state = export.state, summary = export.summary, photos = exportPhotos, online = online, freeBytes = freeBytes,
            actions = de.nicgeon.couplesapp.export.ExportCardActions(
                onPhotos = { exportPhotos = it }, onWhatsInside = { showContents = true }, onCreate = { export.failureDismissed(); showPassword = true },
                onCreateWithoutPhotos = { exportPhotos = false; showPassword = true }, onCancel = { export.cancel() },
                onSave = { (export.state as? de.nicgeon.couplesapp.export.ExportState.Done)?.let { saver.launch(it.file.name) } },
                onShare = { (export.state as? de.nicgeon.couplesapp.export.ExportState.Done)?.let { shareExport(context, it.file) } },
                onDiscard = { export.discard(); status = "" }
            )
        )
        SettingsCard {
            Text(t(R.string.account_zwischenspeicher), style = MaterialTheme.typography.titleMedium)
            Text(
                t(R.string.account_die_app_merkt_sich_stimmungen) +
                    t(R.string.account_leeren_loest_ein_neues_laden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(t(R.string.account_belegt), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatSize(size), style = MaterialTheme.typography.titleSmall)
            }
            PillButton(t(R.string.account_zwischenspeicher_leeren), tonal = true) {
                scope.launch {
                    viewModel.clearLocalCache()
                        .onSuccess {
                            size = viewModel.cacheSizeBytes()
                            status = t(R.string.account_zwischenspeicher_geleert)
                        }
                        .onFailure { status = it.message ?: t(R.string.account_das_hat_nicht_geklappt) }
                }
            }
            StatusText(status)
        }
        SettingsCard {
            Text(t(R.string.account_offline_aenderungen), style = MaterialTheme.typography.titleMedium)
            if (pending == 0) {
                Text(t(R.string.account_alles_gesendet_nichts_wartet), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleSmall)
            } else {
                Text(tPlural(R.plurals.account_pending_changes, pending), style = MaterialTheme.typography.titleSmall)
            }
            Text(
                t(R.string.account_antworten_und_stimmungen_die_ohne),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
            Text(t(R.string.account_konto_loeschen), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                t(R.string.account_loescht_dein_konto_mit_antworten) +
                    t(R.string.account_quizzes_gehen_dabei_mit_dein) +
                    t(R.string.account_bestehen_das_laesst_sich_nicht),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(t(R.string.export_delete_tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            OutlinedButton(
                onClick = { showDelete = true },
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text(t(R.string.account_konto_loeschen_2), color = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }

    if (showDelete) DeleteAccountDialog(viewModel = viewModel, onDismiss = { showDelete = false })
    if (showContents) de.nicgeon.couplesapp.export.ExportContentsSheet(onDismiss = { showContents = false })
    if (showPassword) de.nicgeon.couplesapp.export.ExportPasswordSheet(
        onDismiss = { showPassword = false },
        onSubmit = { password -> export.start(password, exportPhotos)?.let { export.errorText(it) } }
    )
}

/** Gibt die fertige ZIP-Datei über das Android-Teilen-Menü weiter. */
private fun shareExport(context: android.content.Context, file: java.io.File) {
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newRawUri("", uri)
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(android.content.Intent.createChooser(send, t(R.string.export_share_chooser)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun DeleteAccountDialog(viewModel: AppViewModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(t(R.string.account_konto_endgueltig_loeschen)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t(R.string.account_zur_bestaetigung_gibst_du_bitte))
                PasswordField(t(R.string.common_passwort), password) { password = it }
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = {
            TextButton(
                enabled = password.isNotEmpty() && !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = {
                    busy = true
                    error = ""
                    scope.launch {
                        viewModel.deleteAccount(password).onFailure {
                            busy = false
                            error = it.message ?: t(R.string.account_das_hat_nicht_geklappt)
                        }
                    }
                }
            ) { Text(if (busy) t(R.string.account_loesche) else t(R.string.account_endgueltig_loeschen)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(t(R.string.common_abbrechen)) } }
    )
}

internal fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(AppLocale.locale(), "%.0f KB", bytes / 1024.0)
    else -> String.format(AppLocale.locale(), "%.1f MB", bytes / (1024.0 * 1024.0))
}

// --- Verbindung ---

@Composable
internal fun ConnectionPage(viewModel: AppViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(viewModel.serverUrl) }
    var status by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    SettingsPage(t(R.string.account_verbindung), onBack) {
        SettingsCard {
            Text(t(R.string.common_server_adresse), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(t(R.string.account_adresse)) },
                isError = !de.nicgeon.couplesapp.core.session.isAllowedServerUrl(url.trim()),
                supportingText = { if (!de.nicgeon.couplesapp.core.session.isAllowedServerUrl(url.trim())) Text(t(R.string.account_url_https_only)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            PillButton(t(R.string.account_adresse_uebernehmen)) {
                viewModel.changeServerUrl(url.trim())
                status = t(R.string.account_gespeichert)
            }
            PillButton(t(R.string.account_verbindung_testen), tonal = true, enabled = !testing) {
                testing = true
                status = t(R.string.account_teste)
                scope.launch {
                    viewModel.changeServerUrl(url.trim())
                    viewModel.apiClient.ping()
                        .onSuccess { status = t(R.string.account_verbunden_antwort_in_ms, it) }
                        .onFailure { status = t(R.string.account_nicht_erreichbar, it.message ?: t(R.string.account_keine_antwort)) }
                    testing = false
                }
            }
            StatusText(status)
        }
        SettingsCard {
            Text(t(R.string.account_netz), style = MaterialTheme.typography.titleMedium)
            Text(
                if (isOnline) t(R.string.account_dein_geraet_ist_online) else t(R.string.account_dein_geraet_ist_offline_die),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
