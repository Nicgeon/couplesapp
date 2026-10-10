package de.nicgeon.couplesapp.account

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
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.voucher.WebAccountSection
import de.nicgeon.couplesapp.notify.NotifChannel
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import de.nicgeon.couplesapp.notify.ReminderWorker
import de.nicgeon.couplesapp.push.PushManager
import de.nicgeon.couplesapp.push.PushPrefs
import de.nicgeon.couplesapp.push.PushProvider
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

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
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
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
    SettingsPage("Profil", onBack) {
        SettingsCard {
            Text("E-Mail", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(viewModel.email ?: "–", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Anzeigename") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            PillButton("Speichern") {
                scope.launch {
                    status = "Speichere …"
                    viewModel.apiClient.updateProfile(token, displayName = name)
                        .onSuccess {
                            viewModel.updateProfile(it.displayName, it.notificationsEnabled)
                            status = "Gespeichert"
                        }
                        .onFailure { status = "Fehler: ${it.message}" }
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
        scope.launch {
            store.savePrefs(next)
            if (next.enabled) ReminderWorker.schedule(context.applicationContext) else ReminderWorker.cancel(context.applicationContext)
            // Das Profil-Flag am Server bleibt gleich zum Schalter (für spätere Push-Mitteilungen)
            viewModel.updateProfile(null, next.enabled)
            viewModel.apiClient.updateProfile(token, notificationsEnabled = next.enabled)
        }
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        allowed = Notifier.canPost(context)
        if (granted && allowed) {
            status = ""
            update(prefs.copy(enabled = true))
        } else {
            status = "Ohne Erlaubnis kann die App nichts melden. Du kannst sie in den Android-Einstellungen der App erteilen."
        }
    }

    SettingsPage("Mitteilungen", onBack) {
        SettingsCard {
            SwitchRow(
                title = "Erinnerungen und Hinweise",
                subtitle = "Die App prüft im Hintergrund und erinnert dich. Unabhängig von den Live-Meldungen unten.",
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
                        status = "Mitteilungen sind für diese App in den Android-Einstellungen ausgeschaltet."
                    }
                }
            )
            StatusText(status)
        }
        PushProviderCard(viewModel, partner)
        if ((prefs.enabled && allowed) || pushOn) {
            SettingsCard {
                Text("Was soll gemeldet werden?", style = MaterialTheme.typography.titleMedium)
                SwitchRow("Streak-Erinnerung", "Abends, wenn euer Tag noch nicht erfüllt ist.", prefs.streak) { update(prefs.copy(streak = it)) }
                if (prefs.streak) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Uhrzeit", style = MaterialTheme.typography.titleMedium)
                            Text("ab ${prefs.streakHour}:00 Uhr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { update(prefs.copy(streakHour = (prefs.streakHour - 1).coerceAtLeast(16))) }, enabled = prefs.streakHour > 16) { Text("−") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { update(prefs.copy(streakHour = (prefs.streakHour + 1).coerceAtMost(21))) }, enabled = prefs.streakHour < 21) { Text("+") }
                    }
                }
                SwitchRow("Stimmung des Partners", "Wenn sich seine Stimmung ändert.", prefs.partnerMood) { update(prefs.copy(partnerMood = it)) }
                SwitchRow("Quiz", "Wenn dein Partner Fragen beantwortet hat.", prefs.partnerQuiz) { update(prefs.copy(partnerQuiz = it)) }
                SwitchRow("Gutscheine", "Geschenkt oder zum Einlösen angefragt.", prefs.vouchers) { update(prefs.copy(vouchers = it)) }
                SwitchRow("Haustier", "Wenn es Hunger hat oder Aufmerksamkeit möchte.", prefs.pet) { update(prefs.copy(pet = it)) }
                SwitchRow("Jahrestag", "Am Jahrestag, den ihr im Paar-Bereich eingestellt habt.", prefs.anniversary) { update(prefs.copy(anniversary = it)) }
            }
            PillButton("Test-Mitteilung senden", tonal = true) {
                Notifier.post(context, NotifChannel.REMINDER, 9000, "Es funktioniert 💜", "So sehen Mitteilungen von eurer App aus.")
            }
        }
        Text(
            "Die App prüft im Hintergrund etwa alle 15 bis 30 Minuten. Meldungen können sich deshalb etwas verspäten. " +
                "Zwischen 22 und 8 Uhr ist Ruhe, Änderungen kommen dann am Morgen. Ist die App offen, meldet sie nichts doppelt. " +
                "Sofortige Push-Meldungen gibt es noch nicht.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Live-Meldungen zu Gutscheinen: jede Person wählt ihren Zustellweg selbst

@Composable
private fun PushProviderCard(viewModel: AppViewModel, partner: PartnerResponse?) {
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
        // Google-Weg nur anbieten, wenn Firebase konfiguriert ist, Play-Dienste da sind und der Server FCM kann
        // (BonBon und das Couples-Backend melden es getrennt; ein Dienst genügt)
        if (PushManager.isFcmUsable(context)) {
            val own = viewModel.token?.let { viewModel.apiClient.pushFcmAvailable(it) } == true
            val bonbon = partner?.let { (viewModel.voucherRepository.pushStatus(it) as? de.nicgeon.couplesapp.voucher.BonBonResult.Ok)?.value?.fcm } == true
            fcmOffered = own || bonbon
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
            list.isEmpty() -> status = "Keine Verteil-App gefunden. Installiere zum Beispiel ntfy und versuche es erneut."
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
            title = { Text("Verteil-App wählen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (list.isEmpty()) {
                        Text("Keine Verteil-App gefunden. Installiere zum Beispiel ntfy und öffne diese Auswahl erneut.")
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
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Abbrechen") } }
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
                    if (token == null) status = "Das Google-Token konnte nicht geholt werden. Prüfe die Verbindung."
                    else PushManager.onFcmToken(context, token)
                }
                PushProvider.OFF -> Unit
            }
            prefs = store.loadPush()
        }
    }

    SettingsCard {
        Text("Live-Meldungen", style = MaterialTheme.typography.titleMedium)
        Text(
            "Wie sollen Meldungen deines Partners (Stimmung, Quiz, Haustier, Gutscheine …) sofort bei dir ankommen, auch wenn die App zu ist? " +
                "Du entscheidest selbst. Ohne Auswahl prüft die App nur im Hintergrund, das kann etwas dauern.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PushChoice("Aus", "Nur die Prüfung im Hintergrund.", prefs.provider == PushProvider.OFF) { choose(PushProvider.OFF) }
        PushChoice(
            "UnifiedPush",
            "Unabhängig von Google über eine Verteil-App deiner Wahl (zum Beispiel ntfy); den Server wählst du dort.",
            prefs.provider == PushProvider.UNIFIEDPUSH
        ) { choose(PushProvider.UNIFIEDPUSH) }
        if (fcmOffered || prefs.provider == PushProvider.FCM) {
            PushChoice("Google (FCM)", "Über Google-Dienste, ohne Zusatz-App.", prefs.provider == PushProvider.FCM) { choose(PushProvider.FCM) }
        }
        if (prefs.provider == PushProvider.UNIFIEDPUSH) {
            Text(
                distributor?.let { "Verteil-App: $it" } ?: "Noch keine Verteil-App gewählt.",
                style = MaterialTheme.typography.bodyMedium
            )
            PillButton("Verteil-App wählen", tonal = true) { showPicker = true }
        }
        if (prefs.provider != PushProvider.OFF) {
            Text(
                if (prefs.registered) "Angemeldet ✓ (Server und Gutscheine)" else "Noch nicht angemeldet. Das passiert, sobald eine Verbindung besteht.",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (prefs.provider != PushProvider.OFF && !canPost) {
            Text(
                "Android erlaubt der App noch keine Mitteilungen. Ohne Erlaubnis kann sie Live-Meldungen nicht anzeigen.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PillButton("Mitteilungen erlauben", tonal = true) { askForPermission() }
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
    var status by remember { mutableStateOf("") }

    SettingsPage("Paar", onBack) {
        if (partner == null) {
            SettingsCard { Text("Du bist noch mit niemandem verbunden. Verbinde dich auf der Startseite mit deinem Partner.") }
            return@SettingsPage
        }
        SettingsCard {
            Text("Verbunden mit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(partner.displayName ?: partner.email, style = MaterialTheme.typography.titleLarge)
            Text("Jubiläum", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(partner.anniversaryDate?.let { formatDate(it) } ?: "Noch nicht festgelegt", style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = { showDatePicker = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (partner.anniversaryDate != null) "Jubiläumsdatum ändern" else "Jubiläumsdatum festlegen")
            }
            StatusText(status)
        }
        SettingsCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
            Text("Paar auflösen", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                "Ihr werdet getrennt und könnt euch danach jeweils neu verbinden. Die gemeinsamen Daten werden nach 30 Tagen endgültig gelöscht.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            OutlinedButton(
                onClick = { showUnpair = true },
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Paar auflösen …", color = MaterialTheme.colorScheme.onErrorContainer) }
        }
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
                        status = "Speichere …"
                        scope.launch {
                            viewModel.apiClient.updateAnniversary(token, date.toString())
                                .onSuccess {
                                    viewModel.pairingRepository.onPartnerFound(PartnerStatus.Found(it))
                                    status = ""
                                }
                                .onFailure { status = "Fehler: ${it.message}" }
                        }
                    }
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Abbrechen") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showUnpair) {
        AlertDialog(
            onDismissRequest = { showUnpair = false },
            title = { Text("Paar auflösen?") },
            text = {
                Text(
                    "Ihr werdet getrennt und könnt euch danach jeweils neu mit jemandem verbinden. " +
                        "Eure gemeinsamen Paar-Daten (Verbindungsdatum, Jubiläumsdatum) werden nach 30 Tagen endgültig gelöscht."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showUnpair = false
                    scope.launch {
                        status = "Trenne …"
                        viewModel.apiClient.unpair(token)
                            .onSuccess {
                                status = ""
                                // Sonst zeigt der Start-Tab bis zum nächsten eigenen Fetch weiter den alten Partner.
                                viewModel.pairingRepository.onUnpaired()
                                // Gutscheine gehören zum Paar: Sitzung und Cache verwerfen.
                                viewModel.voucherRepository.onUnpaired()
                                onBack()
                            }
                            .onFailure { status = "Fehler: ${it.message}" }
                    }
                }) { Text("Trennen") }
            },
            dismissButton = { TextButton(onClick = { showUnpair = false }) { Text("Abbrechen") } }
        )
    }
}

private fun formatDate(iso: String): String = runCatching {
    LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN))
}.getOrDefault(iso)

// --- Darstellung ---

@Composable
internal fun AppearancePage(viewModel: AppViewModel, onBack: () -> Unit) {
    val ui = viewModel.ui
    SettingsPage("Darstellung", onBack) {
        SettingsCard {
            Text("Design", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("system" to "System", "light" to "Hell", "dark" to "Dunkel").forEach { (id, label) ->
                    ChoiceCard(
                        label = label,
                        selected = ui.themeMode == id,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.updateUi { it.copy(themeMode = id) } }
                    ) { ThemePreview(id) }
                }
            }
        }
        SettingsCard {
            Text("Startseite", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("room" to "Wohnzimmer", "list" to "Liste").forEach { (id, label) ->
                    ChoiceCard(
                        label = label,
                        selected = ui.homeLayout == id,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.updateUi { it.copy(homeLayout = id) } }
                    ) { LayoutPreview(id) }
                }
            }
            Text(
                "Die Liste zeigt Stimmung, Haustier, Quiz und Gutscheine als ruhige Zeilen ohne Szene. Praktisch für Bildschirmleser und kleine Geräte.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsCard {
            SwitchRow("Lampen leuchten auf", "Eine Lampe pulsiert, wenn sich die Stimmung ändert.", ui.pulseLamps) { on ->
                viewModel.updateUi { it.copy(pulseLamps = on) }
            }
            SwitchRow("Tageszeit im Fenster", "Das Fenster zeigt Tag, Abend oder Nacht.", ui.windowTime) { on ->
                viewModel.updateUi { it.copy(windowTime = on) }
            }
            SwitchRow("Weniger Bewegung", "Schaltet Animationen in der Szene aus.", ui.reduceMotion) { on ->
                viewModel.updateUi { it.copy(reduceMotion = on) }
            }
        }
    }
}

@Composable
private fun ChoiceCard(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, preview: @Composable () -> Unit) {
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
private fun ThemePreview(mode: String) {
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
private fun LayoutPreview(layout: String) {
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

    SettingsPage("Sicherheit", onBack) {
        SettingsCard {
            Text("Passwort ändern", style = MaterialTheme.typography.titleMedium)
            PasswordField("Aktuelles Passwort", current) { current = it }
            PasswordField("Neues Passwort (mind. 8 Zeichen)", new) { new = it }
            PasswordField("Neues Passwort bestätigen", repeat) { repeat = it }
            PillButton("Passwort ändern") {
                when {
                    new != repeat -> status = "Die neuen Passwörter stimmen nicht überein"
                    new.length < 8 -> status = "Das neue Passwort braucht mindestens 8 Zeichen"
                    else -> scope.launch {
                        status = "Ändere …"
                        viewModel.apiClient.changePassword(token, current, new)
                            .onSuccess {
                                status = "Passwort geändert"
                                current = ""; new = ""; repeat = ""
                            }
                            .onFailure { status = "Fehler: ${it.message}" }
                    }
                }
            }
            StatusText(status)
        }
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Angemeldet als", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(viewModel.email ?: "–", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { viewModel.logout() }, shape = CircleShape) { Text("Abmelden") }
            }
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit) {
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
    SettingsPage("Eigene Quizzes", onBack) {
        SettingsCard {
            if (packs.isEmpty()) {
                Text("Noch keine eigenen Quizzes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                packs.forEach { pack ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pack.title, style = MaterialTheme.typography.titleMedium)
                            Text("${pack.questionCount} Fragen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { deleteTarget = pack }) {
                            Icon(Icons.Filled.Delete, contentDescription = "\"${pack.title}\" löschen")
                        }
                    }
                }
            }
            PillButton("Neues Quiz erstellen", onClick = onCreate)
            StatusText(status)
        }
    }
    deleteTarget?.let { pack ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("\"${pack.title}\" löschen?") },
            text = { Text("Das Quiz und alle Antworten von euch beiden werden gelöscht.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        viewModel.apiClient.deleteQuizPack(token, pack.id)
                            .onSuccess { reload++ }
                            .onFailure { status = "Fehler: ${it.message}" }
                    }
                }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Abbrechen") } }
        )
    }
}

// --- Gutscheine im Web ---

@Composable
internal fun WebVouchersPage(viewModel: AppViewModel, partner: PartnerResponse?, onBack: () -> Unit) {
    SettingsPage("Gutscheine im Web", onBack) {
        SettingsCard {
            if (partner == null) Text("Dafür brauchst du einen verbundenen Partner.")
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

    SettingsPage("Daten und Speicher", onBack) {
        SettingsCard {
            Text("Zwischenspeicher", style = MaterialTheme.typography.titleMedium)
            Text(
                "Die App merkt sich Stimmungen, Quiz und Gutscheine, damit sie auch offline funktioniert. " +
                    "Leeren löst ein neues Laden aus, deine Daten auf dem Server bleiben.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Belegt", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatSize(size), style = MaterialTheme.typography.titleSmall)
            }
            PillButton("Zwischenspeicher leeren", tonal = true) {
                scope.launch {
                    viewModel.clearLocalCache()
                        .onSuccess {
                            size = viewModel.cacheSizeBytes()
                            status = "Zwischenspeicher geleert"
                        }
                        .onFailure { status = it.message ?: "Das hat nicht geklappt" }
                }
            }
            StatusText(status)
        }
        SettingsCard {
            Text("Offline-Änderungen", style = MaterialTheme.typography.titleMedium)
            if (pending == 0) {
                Text("Alles gesendet. Nichts wartet.", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleSmall)
            } else {
                Text("$pending Änderungen warten auf das Senden.", style = MaterialTheme.typography.titleSmall)
            }
            Text(
                "Antworten und Stimmungen, die ohne Verbindung entstehen, werden automatisch nachgesendet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SettingsCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
            Text("Konto löschen", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                "Löscht dein Konto mit Antworten, Stimmung und eigenen Quizzes und trennt das Paar. Euer Haustier und die gemeinsamen " +
                    "Quizzes gehen dabei mit. Dein Partner behält sein Konto. Gutscheine, die schon bei BonBon liegen, bleiben dort " +
                    "bestehen. Das lässt sich nicht rückgängig machen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            OutlinedButton(
                onClick = { showDelete = true },
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Konto löschen …", color = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }

    if (showDelete) DeleteAccountDialog(viewModel = viewModel, onDismiss = { showDelete = false })
}

@Composable
private fun DeleteAccountDialog(viewModel: AppViewModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Konto endgültig löschen?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Zur Bestätigung gibst du bitte dein Passwort ein. Danach wirst du abgemeldet.")
                PasswordField("Passwort", password) { password = it }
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
                            error = it.message ?: "Das hat nicht geklappt"
                        }
                    }
                }
            ) { Text(if (busy) "Lösche …" else "Endgültig löschen") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Abbrechen") } }
    )
}

internal fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.GERMAN, "%.0f KB", bytes / 1024.0)
    else -> String.format(Locale.GERMAN, "%.1f MB", bytes / (1024.0 * 1024.0))
}

// --- Verbindung ---

@Composable
internal fun ConnectionPage(viewModel: AppViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(viewModel.serverUrl) }
    var status by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    SettingsPage("Verbindung", onBack) {
        SettingsCard {
            Text("Server-Adresse", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Adresse") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            PillButton("Adresse übernehmen") {
                viewModel.changeServerUrl(url.trim())
                status = "Gespeichert"
            }
            PillButton("Verbindung testen", tonal = true, enabled = !testing) {
                testing = true
                status = "Teste …"
                scope.launch {
                    viewModel.changeServerUrl(url.trim())
                    viewModel.apiClient.ping()
                        .onSuccess { status = "Verbunden, Antwort in $it ms" }
                        .onFailure { status = "Nicht erreichbar: ${it.message ?: "keine Antwort"}" }
                    testing = false
                }
            }
            StatusText(status)
        }
        SettingsCard {
            Text("Netz", style = MaterialTheme.typography.titleMedium)
            Text(
                if (isOnline) "Dein Gerät ist online." else "Dein Gerät ist offline. Die App zeigt den zuletzt bekannten Stand.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
