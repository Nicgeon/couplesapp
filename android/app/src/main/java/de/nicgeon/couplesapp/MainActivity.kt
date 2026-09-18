package de.nicgeon.couplesapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.nicgeon.couplesapp.auth.AuthScreen
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.theme.CouplesDarkColorScheme
import de.nicgeon.couplesapp.core.theme.CouplesShapes
import de.nicgeon.couplesapp.home.HomeScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleJoinLinkIntent(intent)
        setContent {
            MaterialTheme(colorScheme = CouplesDarkColorScheme, shapes = CouplesShapes) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(viewModel = viewModel)
                }
            }
        }
    }

    // launchMode="singleTask" (siehe Manifest) sorgt dafür, dass ein erneut
    // geöffneter Einladungslink hier landet statt eine zweite Activity-Instanz
    // (und damit ein zweites, leeres ViewModel) zu erzeugen.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleJoinLinkIntent(intent)
    }

    private fun handleJoinLinkIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "couplesapp" && data.host == "join") {
            data.lastPathSegment?.takeIf { it.isNotBlank() }?.let { viewModel.onJoinLinkOpened(it) }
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
            HomeScreen(viewModel = viewModel)
        }
    }
}
