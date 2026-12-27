package de.nicgeon.couplesapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import android.view.WindowManager
import de.nicgeon.couplesapp.pairing.JoinLink
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.nicgeon.couplesapp.auth.AuthScreen
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.CouplesUi
import de.nicgeon.couplesapp.home.HomeScreen
import de.nicgeon.couplesapp.notify.AppForeground
import de.nicgeon.couplesapp.push.PushHandler
import de.nicgeon.couplesapp.push.PushManager
import de.nicgeon.couplesapp.push.PushProvider
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import de.nicgeon.couplesapp.notify.ReminderWorker
import de.nicgeon.couplesapp.onboarding.OnboardingMode
import de.nicgeon.couplesapp.onboarding.OnboardingScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    companion object {
        /** Von der "Du"-Kachel im Homescreen-Widget: App öffnen und direkt die Mood-Auswahl zeigen. */
        const val ACTION_OPEN_MOOD_PICKER = "de.nicgeon.couplesapp.action.OPEN_MOOD_PICKER"

        /** Von den Widgets: App öffnen und zu dem Ziel in [EXTRA_TARGET] gehen (siehe widget/WidgetTarget). */
        const val ACTION_OPEN_TARGET = "de.nicgeon.couplesapp.action.OPEN_TARGET"
        const val EXTRA_TARGET = "target"
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(de.nicgeon.couplesapp.core.i18n.AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Nur beim echten Start: Wird die Activity neu gebaut (Drehen, Sprach- oder Themenwechsel, Wiederherstellung aus der Übersicht), liefert
        // `intent` noch das Tippen von damals, und die App spränge erneut auf die Seite der Mitteilung, obwohl man längst woanders ist.
        if (savedInstanceState == null) handleIntent(intent)
        // Erinnerungen laufen über WorkManager weiter; hier nur sicherstellen, dass sie eingeplant sind
        lifecycleScope.launch {
            Notifier.ensureChannels(applicationContext)
            if (NotifStore(applicationContext).loadPrefs().enabled) ReminderWorker.schedule(applicationContext)
            // Der regelmäßige Durchgang der Widgets läuft, solange es welche gibt (auch nach einem App-Update)
            de.nicgeon.couplesapp.widget.WidgetRefresh.ensureScheduled(applicationContext)
            // Zustellweg bei BonBon bei jedem Start abgleichen (idempotent), solange man angemeldet ist
            if (NotifStore(applicationContext).loadPush().provider != PushProvider.OFF) PushManager.ensureActive(applicationContext)
        }
        setContent {
            val ui = viewModel.ui
            // Bildschirmschutz (Einstellung unter Konto > Sicherheit): keine Screenshots, keine Vorschau in der Übersicht der Apps
            LaunchedEffect(ui.screenshotProtection) {
                if (ui.screenshotProtection) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val darkTheme = when (ui.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            CouplesTheme(
                darkTheme = darkTheme,
                ui = CouplesUi(pulseLamps = ui.pulseLamps, windowTime = ui.windowTime, reduceMotion = ui.reduceMotion)
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavHost(viewModel = viewModel)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppForeground.visible = true
        // Eine Umarmungs-Meldung in der Leiste ist überholt, sobald die App wieder offen ist (die Einladung steht dann in der App)
        PushHandler.cancelHug(applicationContext)
        // Angetippte Meldungen sind weg: ein Bündel mit nur noch einer Meldung braucht keine Zusammenfassung mehr
        de.nicgeon.couplesapp.notify.Notifier.refreshSummaries(applicationContext)
    }

    override fun onStop() {
        AppForeground.visible = false
        // Was in der App geändert wurde (Frage beantwortet, Haustier gefüttert, Termin angelegt), steht gleich auch in den Widgets
        de.nicgeon.couplesapp.widget.WidgetRefresh.request(applicationContext)
        super.onStop()
    }

    // launchMode="singleTask" (siehe Manifest) sorgt dafür, dass ein erneut
    // geöffneter Einladungslink oder Widget-Tap hier landet statt eine
    // zweite Activity-Instanz (und damit ein zweites, leeres ViewModel) zu
    // erzeugen.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        // Einladungslinks werden nur geprüft ins Eingabefeld übernommen (nie automatisch eingelöst)
        JoinLink.codeFrom(intent.data?.scheme, intent.data?.host, intent.data?.pathSegments)?.let { viewModel.onJoinLinkOpened(it) }

        if (intent.action == ACTION_OPEN_MOOD_PICKER) {
            viewModel.requestMoodPickerOpen()
        }
        if (intent.action == ACTION_OPEN_TARGET) {
            intent.getStringExtra(EXTRA_TARGET)?.takeIf { de.nicgeon.couplesapp.widget.WidgetTarget.isValid(it) }?.let { viewModel.requestTarget(it) }
        }
        if (intent.action == PushHandler.ACTION_OPEN_VOUCHERS) {
            viewModel.requestVouchersOpen()
        }
        if (intent.action == PushHandler.ACTION_OPEN_COUNTDOWN) {
            viewModel.requestCountdownOpen()
        }
        if (intent.action == PushHandler.ACTION_OPEN_LISTS) {
            viewModel.requestListsOpen()
        }
        if (intent.action == PushHandler.ACTION_OPEN_GAMES) {
            viewModel.requestGamesOpen()
        }
        if (intent.action == PushHandler.ACTION_OPEN_PHOTO_SOURCE) {
            // Die Fotoquelle wohnt bei den Erinnerungen (Zahnrad): die Seite öffnen und gleich die Quelle zeigen
            viewModel.requestMemorySettings()
            viewModel.requestTarget(de.nicgeon.couplesapp.widget.WidgetTarget.MEMORIES)
        }
        if (intent.action == PushHandler.ACTION_OPEN_POINTS) {
            viewModel.requestPointsOpen()
        }
        if (intent.action == PushHandler.ACTION_OPEN_WISHES) {
            viewModel.requestWishesOpen()
        }
        if (intent.action == PushHandler.ACTION_OPEN_HUG) {
            viewModel.requestHugOpen()
        }
    }
}

private const val ROUTE_AUTH = "auth"
private const val ROUTE_HOME = "home"

@Composable
fun AppNavHost(viewModel: AppViewModel) {
    val navController = rememberNavController()

    // Solange die persistierte Session noch geladen wird, nichts anzeigen,
    // das gleich wieder wechselt (sonst blitzt bei vorhandenem Login kurz der
    // Auth-Screen auf, bevor auf Home umgeschaltet wird).
    if (viewModel.isRestoringSession) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Einzige Quelle der Wahrheit für die Navigation zwischen Auth und Home:
    // reagiert sowohl auf Login/Logout per Button als auch auf ein
    // Auto-Logout (z.B. wenn der ApiClient ein 401 sieht), ohne dass jeder
    // Aufrufer selbst an die Navigation denken muss.
    LaunchedEffect(viewModel.isLoggedIn) {
        val target = if (viewModel.isLoggedIn) ROUTE_HOME else ROUTE_AUTH
        if (navController.currentDestination?.route != target) {
            navController.navigate(target) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(navController = navController, startDestination = ROUTE_AUTH) {
        composable(ROUTE_AUTH) {
            AuthScreen(viewModel = viewModel)
        }
        composable(ROUTE_HOME) {
            // Nach der Registrierung (oder einer Anmeldung auf einem neuen Gerät) führt erst die Einrichtung durch die Einstellungen
            if (viewModel.onboardingMode != OnboardingMode.DONE) OnboardingScreen(viewModel = viewModel)
            // Eine neue Beziehung (oder keine mehr): Die Startseite beginnt von vorn und lädt alles neu
            else androidx.compose.runtime.key(viewModel.coupleVersion) { HomeScreen(viewModel = viewModel) }
        }
    }
}
