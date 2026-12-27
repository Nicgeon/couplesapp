package de.nicgeon.couplesapp.onboarding

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.account.PushProviderCard
import de.nicgeon.couplesapp.account.pinWidget
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PhotoSourceInfo
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.userMessage
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.games.GameLang
import de.nicgeon.couplesapp.memories.MemorySourceContent
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import de.nicgeon.couplesapp.notify.applyNotifPrefs
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.push.PushPrefs
import de.nicgeon.couplesapp.push.PushProvider
import de.nicgeon.couplesapp.widget.WidgetInput
import de.nicgeon.couplesapp.widget.WidgetKind
import de.nicgeon.couplesapp.widget.WidgetPreview
import de.nicgeon.couplesapp.widget.WidgetSettings
import de.nicgeon.couplesapp.widget.loadWidgetInput
import de.nicgeon.couplesapp.widget.previewInput
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Einrichtung beim ersten Start (Punkt 18): führt durch Sprache, Mitteilungen, Bildschirmschutz, Darstellung, Widgets, Partner, die Sprache für eure Spiele, Haustier und Fotos.
 * Jeder Schritt schreibt in dieselben Einstellungen wie Konto (SessionStore, NotifStore), es gibt keine zweite Wahrheit; jeder lässt sich
 * überspringen. [petOnly] sind die Schritte nach einer späteren Verknüpfung, Sprache, Haustier und Fotos (siehe [OnboardingPlan.petStepDue]).
 */
@Composable
fun OnboardingScreen(viewModel: AppViewModel, petOnly: Boolean = false) {
    val token = viewModel.token ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode = if (petOnly) OnboardingMode.PET else viewModel.onboardingMode
    // Der einzelne Durchgang nach der Verknüpfung liegt über der Startseite und führt seinen Schritt selbst (Haustier, dann Fotos)
    var petOnlyStep by rememberSaveable { mutableStateOf(OnboardingStep.LANGUAGE) }
    val step = if (petOnly) petOnlyStep else viewModel.onboardingStep
    fun goToStep(next: OnboardingStep) { if (petOnly) petOnlyStep = next else viewModel.goToOnboardingStep(next) }

    // Partner: aus dem Cache und vom Server (derselbe Weg wie die Startseite); solange ein Code wartet, fragt der Rundgang regelmäßig nach
    var refresh by remember { mutableIntStateOf(0) }
    val statusFlow = remember(token, refresh) { viewModel.pairingRepository.observePartnerStatus(token) }
    val statusResource by statusFlow.collectAsState(initial = Resource.Loading(null))
    var partner by remember { mutableStateOf<PartnerResponse?>(null) }
    LaunchedEffect(statusResource) {
        // Beim erneuten Laden ist der Stand kurz leer: den Partner nur bei bestätigtem „keiner“ vergessen
        when (val data = statusResource.data) {
            is PartnerStatus.Found -> partner = data.partner
            is PartnerStatus.None -> partner = null
            else -> Unit
        }
    }
    val paired = partner != null

    fun goTo(next: OnboardingStep?) {
        if (next == null) {
            if (petOnly) viewModel.markPetOnboardingShown() else viewModel.finishOnboarding()
        } else goToStep(next)
    }
    fun next() = goTo(OnboardingPlan.next(mode, paired, step))
    val backStep = OnboardingPlan.back(mode, paired, step)
    BackHandler(enabled = backStep != null) { backStep?.let { goToStep(it) } }

    // Einstellungen der Mitteilungen: gleich gespeichert, die Erlaubnis und das Einplanen gibt es erst beim Weiter
    val notifStore = remember { NotifStore(context.applicationContext) }
    var notif by remember { mutableStateOf(NotifPrefs()) }
    var push by remember { mutableStateOf(PushPrefs()) }
    var notifLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(step) {
        notif = notifStore.loadPrefs(); push = notifStore.loadPush(); notifLoaded = true
    }
    fun changeNotif(n: NotifPrefs) { notif = n; scope.launch { notifStore.savePrefs(n) } }
    fun applyNotif(enabled: Boolean) {
        val next = notif.copy(enabled = enabled && Notifier.canPost(context))
        notif = next
        scope.launch { applyNotifPrefs(context, viewModel, token, notifStore, next) }
    }
    val providerCard: @Composable () -> Unit = { PushProviderCard(viewModel, partner) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        applyNotif(notif.wantsAny())
        next()
    }
    // Kurzfassung: der Schalter „Meldungen“ fragt die Erlaubnis selbst
    var shortOn by remember { mutableStateOf(false) }
    LaunchedEffect(notifLoaded) { if (notifLoaded) shortOn = notif.enabled && Notifier.canPost(context) }
    val shortPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { shortOn = Notifier.canPost(context) }

    when (step) {
        OnboardingStep.WELCOME -> OnboardingShell(
            position = OnboardingPlan.position(mode, step), title = "", subtitle = "",
            primaryLabel = t(R.string.onboarding_lets_go), onPrimary = ::next, onSkip = ::next, onBack = null
        ) { WelcomeBody() }

        OnboardingStep.NOTIFS -> OnboardingShell(
            position = OnboardingPlan.position(mode, step), title = t(R.string.onboarding_notifs_title), subtitle = t(R.string.onboarding_notifs_sub),
            primaryLabel = t(R.string.onboarding_next), primaryEnabled = notifLoaded,
            onPrimary = {
                if (notif.wantsAny() && !Notifier.canPost(context) && android.os.Build.VERSION.SDK_INT >= 33) {
                    permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    applyNotif(notif.wantsAny()); next()
                }
            },
            onSkip = ::next, onBack = backStep?.let { { goToStep(it) } }
        ) { NotifsBody(notif, ::changeNotif, providerCard) }

        OnboardingStep.PRIVACY -> OnboardingShell(
            position = OnboardingPlan.position(mode, step), title = t(R.string.onboarding_privacy_title), subtitle = t(R.string.onboarding_privacy_sub),
            primaryLabel = t(R.string.onboarding_next), onPrimary = ::next, onSkip = ::next, onBack = backStep?.let { { goToStep(it) } }
        ) { PrivacyBody(viewModel.ui.screenshotProtection) { on -> viewModel.updateUi { it.copy(screenshotProtection = on) } } }

        OnboardingStep.LOOK -> OnboardingShell(
            position = OnboardingPlan.position(mode, step), title = t(R.string.onboarding_look_title), subtitle = t(R.string.onboarding_look_sub),
            primaryLabel = t(R.string.onboarding_next), onPrimary = ::next, onSkip = ::next, onBack = backStep?.let { { goToStep(it) } }
        ) { LookBody(viewModel.ui) { viewModel.updateUi(it) } }

        OnboardingStep.WIDGETS -> {
            val input: WidgetInput? by produceState<WidgetInput?>(null) { value = previewInput(loadWidgetInput(context)) }
            val canPin = remember { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }
            OnboardingShell(
                position = OnboardingPlan.position(mode, step), title = t(R.string.onboarding_widgets_title_page), subtitle = t(R.string.onboarding_widgets_sub),
                primaryLabel = t(R.string.onboarding_next), onPrimary = ::next, onSkip = ::next, onBack = backStep?.let { { goToStep(it) } }
            ) {
                WidgetsBody(canPin, onAdd = { scope.launch { WidgetKind.MOOD.let { pinWidget(context, it.receiver, it.widget()) } } }) {
                    // Das Stimmungs-Widget, das der Knopf darunter ablegt
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        input?.let { WidgetPreview(WidgetKind.MOOD, it, WidgetSettings(), scale = (280f / WidgetKind.MOOD.previewWidth).coerceAtMost(1f)) }
                    }
                }
            }
        }

        OnboardingStep.PARTNER -> PartnerStep(viewModel, token, partner, onNext = ::next, onBack = backStep, position = OnboardingPlan.position(mode, step),
            statusMayChange = { refresh++ }, onLinked = { goTo(OnboardingStep.LANGUAGE) })

        OnboardingStep.LANGUAGE -> LanguageStep(viewModel, token, partner, position = OnboardingPlan.position(mode, step), onBack = backStep?.let { { goToStep(it) } }, onDone = ::next)

        OnboardingStep.PET -> PetStep(viewModel, token, partner, mode, position = OnboardingPlan.position(mode, step), onBack = backStep?.let { { goToStep(it) } }, onDone = ::next)

        OnboardingStep.PHOTOS -> OnboardingShell(
            position = OnboardingPlan.position(mode, step), title = t(R.string.onboarding_photos_title), subtitle = t(R.string.onboarding_photos_sub),
            primaryLabel = if (mode == OnboardingMode.PET) t(R.string.onboarding_lets_go) else t(R.string.onboarding_next),
            onPrimary = ::next, onSkip = ::next, skipLabel = t(R.string.pet_spaeter), onBack = backStep?.let { { goToStep(it) } }
        ) { MemorySourceContent(viewModel, token, partner?.shownName() ?: t(R.string.common_partner)) }

        OnboardingStep.DONE -> {
            val pet by remember(token) { viewModel.petRepository.observePet(token) }.collectAsState(initial = Resource.Loading(null))
            val ui = viewModel.ui
            val photos by produceState<PhotoSourceInfo?>(null, token, paired) { value = if (paired) viewModel.apiClient.photoSource(token).getOrNull() else null }
            val rows = doneRows(
                language = AppLocale.selected(), notif = notif, push = push.provider, ui = ui.themeMode to ui.homeLayout,
                partnerName = partner?.shownName(), petSpecies = pet.data?.species, petName = pet.data?.name, photos = photos
            )
            OnboardingShell(
                position = OnboardingPlan.position(mode, step), title = t(R.string.onboarding_done_title), subtitle = t(R.string.onboarding_done_sub),
                primaryLabel = t(R.string.onboarding_lets_go), onPrimary = ::next, onSkip = null, onBack = backStep?.let { { goToStep(it) } }
            ) { DoneBody(rows) }
        }

        OnboardingStep.SHORT -> OnboardingShell(
            position = null, label = t(R.string.onboarding_new_device), title = t(R.string.onboarding_short_title), subtitle = t(R.string.onboarding_short_sub),
            primaryLabel = t(R.string.onboarding_short_done), primaryEnabled = notifLoaded,
            onPrimary = { applyNotif(shortOn); next() }, onSkip = ::next
        ) {
            ShortBody(
                notifOn = shortOn,
                onNotifOn = { on ->
                    when {
                        !on -> shortOn = false
                        Notifier.canPost(context) -> shortOn = true
                        android.os.Build.VERSION.SDK_INT >= 33 -> shortPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else -> Toast.makeText(context, t(R.string.account_mitteilungen_sind_fuer_diese_app), Toast.LENGTH_LONG).show()
                    }
                },
                providerCard = providerCard,
                screenshotProtection = viewModel.ui.screenshotProtection, onScreenshotProtection = { on -> viewModel.updateUi { it.copy(screenshotProtection = on) } },
                themeMode = viewModel.ui.themeMode, onTheme = { id -> viewModel.updateUi { it.copy(themeMode = id) } }
            )
        }
    }
}

/** Schritt 6: Name und Verknüpfung. Er blockiert nichts: „Später verknüpfen“ ist immer möglich, auch mit einem Code, auf den noch niemand wartet. */
@Composable
private fun PartnerStep(
    viewModel: AppViewModel, token: String, partner: PartnerResponse?,
    onNext: () -> Unit, onBack: OnboardingStep?, position: Pair<Int, Int>?, statusMayChange: () -> Unit, onLinked: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiClient = viewModel.apiClient
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()
    var name by rememberSaveable { mutableStateOf(viewModel.displayName ?: "") }
    var code by rememberSaveable { mutableStateOf<String?>(null) }
    var expires by rememberSaveable { mutableStateOf<String?>(null) }
    var joinInput by rememberSaveable { mutableStateOf("") }
    // Ein geöffneter Einladungslink (couplesapp://join/<code>) landet im Feld, auch wenn er schon vor diesem Schritt ankam
    LaunchedEffect(viewModel.pendingJoinCode) { viewModel.consumePendingJoinCode()?.let { joinInput = it.uppercase() } }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // Nur wer hier einen Code erzeugt oder eingegeben hat, springt beim Verbinden gleich zum Haustier (wer schon verbunden war, drückt selbst auf Weiter)
    var linkedHere by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (name.isBlank()) apiClient.account(token).onSuccess { if (name.isBlank()) name = it.displayName.orEmpty() }
    }
    // Wartet ein Code, fragt der Rundgang alle paar Sekunden, ob der Partner ihn eingelöst hat
    LaunchedEffect(code, partner == null) {
        while (code != null && partner == null) {
            delay(5_000)
            statusMayChange()
        }
    }
    LaunchedEffect(partner == null, linkedHere) { if (partner != null && linkedHere) onLinked() }

    suspend fun saveName() {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == viewModel.displayName) return
        apiClient.updateProfile(token, displayName = trimmed).onSuccess { viewModel.updateProfile(it.displayName, it.notificationsEnabled) }
    }

    val state = PartnerStepState(
        name = name, partner = partner?.shownName(), code = code, validUntil = expires?.let(::expiryText),
        joinInput = joinInput, message = message, busy = busy
    )
    val actions = PartnerStepActions(
        onName = { name = it },
        onInvite = {
            if (!isOnline) message = t(R.string.common_keine_verbindung)
            else scope.launch {
                busy = true; message = t(R.string.pairing_erzeuge_code)
                saveName()
                apiClient.invite(token)
                    .onSuccess { code = it.code; expires = it.expiresAt; message = "" }
                    .onFailure { message = t(R.string.common_fehler, it.userMessage()) }
                busy = false
            }
        },
        onJoinInput = { joinInput = it },
        onJoin = {
            if (!isOnline) message = t(R.string.common_keine_verbindung)
            else scope.launch {
                busy = true; message = t(R.string.pairing_verbinde)
                saveName()
                apiClient.join(token, joinInput)
                    .onSuccess {
                        message = ""
                        linkedHere = true
                        viewModel.pairingRepository.onPartnerFound(PartnerStatus.Found(it))
                    }
                    .onFailure { message = t(R.string.common_fehler, it.userMessage()) }
                busy = false
            }
        },
        onShare = {
            code?.let { c ->
                val link = "couplesapp://join/$c"
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, t(R.string.pairing_verbinde_dich_mit_mir_in, link) + t(R.string.pairing_funktioniert_der_link_nicht_weil) + t(R.string.pairing_code_manuell_eingeben, c))
                }
                context.startActivity(Intent.createChooser(send, t(R.string.pairing_einladung_teilen)))
            }
        },
        onCopy = {
            code?.let { c ->
                val clip = ClipData.newPlainText("code", c)
                // Der Code ist eine kurzlebige Einladung: Android 13+ zeigt ihn nicht im Zwischenablage-Vorschaufenster
                clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                Toast.makeText(context, t(R.string.onboarding_copied), Toast.LENGTH_SHORT).show()
            }
        }
    )

    val leave: () -> Unit = { scope.launch { saveName() }; onNext() }
    OnboardingShell(
        position = position, title = t(R.string.onboarding_partner_title), subtitle = t(R.string.onboarding_partner_sub),
        primaryLabel = when {
            partner != null -> t(R.string.onboarding_next)
            code != null -> t(R.string.onboarding_later_continue)
            else -> t(R.string.onboarding_link_later)
        },
        quietPrimary = partner == null, onPrimary = leave, onSkip = leave, onBack = onBack?.let { { viewModel.goToOnboardingStep(it) } }
    ) { PartnerBody(state, actions) }
}

/**
 * Schritt 7: Sprache für euch, die Vorgabe für Spiele mit Wörtern. Jede Person darf sie setzen oder ändern, die andere muss nicht zustimmen. Ist schon eine eingestellt, steht sie
 * da und bleibt, solange man nichts anderes tippt; sonst ist die App-Sprache vorgewählt. „Weiter“ speichert die Wahl, „Später“ lässt alles, wie es ist.
 */
@Composable
private fun LanguageStep(
    viewModel: AppViewModel, token: String, partner: PartnerResponse?,
    position: Pair<Int, Int>?, onBack: (() -> Unit)?, onDone: () -> Unit
) {
    val current = partner?.gameLanguage
    // null: noch nichts getippt (es gilt die Vorgabe des Paars, sonst die App-Sprache); „each“: bei jeder Partie entscheiden
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    val appLang = AppLocale.language()
    val target: String? = when (choice) {
        null -> current ?: appLang
        EACH -> null
        else -> choice
    }
    fun save() {
        if (partner == null || target == current) return
        // Im Hintergrund des ViewModels: der Schritt ist gleich weg und würde einen eigenen Auftrag abbrechen
        viewModel.viewModelScope.launch {
            viewModel.apiClient.setGameLanguage(token, target).onSuccess { viewModel.pairingRepository.onPartnerFound(PartnerStatus.Found(it)) }
        }
    }
    val set = GameLang.fromWire(current)
    val name = partner?.shownName() ?: t(R.string.common_partner)
    OnboardingShell(
        position = position, title = t(R.string.onboarding_lang_title), subtitle = t(R.string.onboarding_lang_sub),
        primaryLabel = t(R.string.onboarding_next),
        onPrimary = { save(); onDone() }, onSkip = onDone, skipLabel = t(R.string.pet_spaeter),
        onBack = onBack
    ) {
        LanguageBody(
            noticeTitle = if (set != null && choice == null) t(R.string.onboarding_lang_set, t(set.endonymRes)) else null,
            noticeSub = if (set != null && choice == null) t(R.string.onboarding_lang_set_sub, name) else null,
            shown = GameLang.fromWire(target),
            onSelect = { choice = it.wire },
            onEach = { choice = EACH }
        )
    }
}

private const val EACH = "each"

/** Schritt 8: Haustier. Eine Wahl von Tierart und Name; wer von beiden zuerst wählt, macht den Vorschlag, der andere sieht ihn und kann ihn ändern. */
@Composable
private fun PetStep(
    viewModel: AppViewModel, token: String, partner: PartnerResponse?, mode: OnboardingMode,
    position: Pair<Int, Int>?, onBack: (() -> Unit)?, onDone: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val petRepository = viewModel.petRepository
    val petResource by remember(token) { petRepository.observePet(token) }.collectAsState(initial = Resource.Loading(null))
    val pet = petResource.data
    var species by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var filled by rememberSaveable { mutableStateOf(false) }
    // Die Felder zeigen, was das Tier schon heißt (hat der Partner gewählt, steht es da); danach gehört der Text dem, der tippt. Erst mit der Antwort des
    // Servers: Im Zwischenspeicher könnte noch ein anderes Tier stehen, dessen Name sonst hier gespeichert würde
    LaunchedEffect(petResource) {
        if (!filled && pet != null && petResource is Resource.Success) { species = pet.species; name = pet.name; filled = true }
    }

    fun save() {
        val current = pet ?: return
        val trimmed = name.trim()
        scope.launch {
            if (species.isNotEmpty() && species != current.species) petRepository.updateSpecies(token, species)
            if (trimmed.isNotEmpty() && trimmed != current.name) petRepository.updateName(token, trimmed)
        }
    }

    // Eben erst verbunden (einzelner Schritt nach der Verknüpfung oder aus dem Rundgang heraus): ein Satz dazu
    val banner = partner?.let { t(R.string.onboarding_connected_with, it.shownName()) }
    OnboardingShell(
        position = position, title = t(R.string.onboarding_pet_title), subtitle = t(R.string.onboarding_pet_sub),
        primaryLabel = t(R.string.onboarding_next),
        primaryEnabled = filled,
        // Im einzelnen Durchgang folgt noch der Schritt „Fotos“: das Merkzeichen setzt erst dessen Ende (sonst verschwindet der Durchgang gleich hier)
        onPrimary = { save(); if (mode != OnboardingMode.PET) viewModel.markPetOnboardingShown(); onDone() },
        onSkip = { if (mode != OnboardingMode.PET) viewModel.markPetOnboardingShown(); onDone() }, skipLabel = t(R.string.pet_spaeter),
        onBack = onBack
    ) { PetBody(banner, species.ifEmpty { "cat" }, { species = it }, name, { name = it }) }
}

/** Die Zeilen der Zusammenfassung: was gewählt wurde, und was noch offen ist (Partner, Haustier). */
internal fun doneRows(
    language: String, notif: NotifPrefs, push: PushProvider, ui: Pair<String, String>,
    partnerName: String?, petSpecies: String?, petName: String?, photos: PhotoSourceInfo? = null
): List<DoneRow> {
    val languageText = when (language) {
        "de" -> "Deutsch"
        "en" -> "English"
        else -> t(R.string.account_system)
    }
    val notifOn = notif.enabled && notif.wantsAny()
    val notifText = when {
        !notifOn -> t(R.string.onboarding_done_notifs_off)
        push == PushProvider.UNIFIEDPUSH -> t(R.string.onboarding_done_notifs_up)
        push == PushProvider.FCM -> t(R.string.onboarding_done_notifs_fcm)
        else -> t(R.string.onboarding_done_notifs_polling)
    }
    val theme = when (ui.first) { "light" -> t(R.string.account_hell); "dark" -> t(R.string.account_dunkel); else -> t(R.string.account_system) }
    val layout = if (ui.second == "list") t(R.string.account_liste) else t(R.string.account_wohnzimmer)
    val species = if (petSpecies == "dog") t(R.string.pet_hund) else t(R.string.pet_katze)
    return listOf(
        DoneRow(R.string.account_language, languageText, true),
        DoneRow(R.string.account_mitteilungen, notifText, notifOn),
        DoneRow(R.string.account_darstellung, "$theme, $layout", true),
        DoneRow(R.string.onboarding_done_partner, partnerName?.let { t(R.string.onboarding_connected_with, it) } ?: t(R.string.onboarding_done_partner_open), partnerName != null),
        DoneRow(
            R.string.common_haustier,
            if (partnerName != null && petName != null) t(R.string.onboarding_done_pet, species, petName) else t(R.string.onboarding_done_pet_open),
            partnerName != null && petName != null
        )
    ) + photosRow(partnerName, photos)
}

/** Die Zeile „Fotos“ der Zusammenfassung: was gilt, oder wer gerade auf wen wartet. Ohne Partner steht sie offen; solange der Stand nicht geladen ist, fehlt sie. */
internal fun photosRow(partnerName: String?, photos: PhotoSourceInfo?): List<DoneRow> {
    if (partnerName == null) return listOf(DoneRow(R.string.onboarding_done_photos, t(R.string.onboarding_done_pet_open), false))
    val info = photos ?: return emptyList()
    val proposal = info.proposal
    return listOf(
        when {
            proposal != null && !proposal.mine -> DoneRow(R.string.onboarding_done_photos, t(R.string.onboarding_done_photos_open, partnerName), false)
            proposal != null -> DoneRow(R.string.onboarding_done_photos, t(R.string.onboarding_done_photos_waiting, partnerName), false)
            info.type == "immich" -> DoneRow(R.string.onboarding_done_photos, t(R.string.onboarding_done_photos_immich, info.immichAlbum ?: "Immich"), true)
            else -> DoneRow(R.string.onboarding_done_photos, t(R.string.onboarding_done_photos_own), true)
        }
    )
}

/** „Gültig bis“ des Einladungscodes in der Ortszeit des Geräts (Uhrzeit; läuft der Code erst morgen ab, mit Datum). Ist die Zeit nicht lesbar, steht sie unverändert da. */
internal fun expiryText(iso: String): String = runCatching {
    val moment = Instant.parse(iso).atZone(ZoneId.systemDefault())
    val sameDay = moment.toLocalDate() == java.time.LocalDate.now()
    val formatter = if (sameDay) DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) else DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
    moment.format(formatter.withLocale(AppLocale.locale()))
}.getOrDefault(iso)
