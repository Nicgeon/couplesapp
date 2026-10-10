package de.nicgeon.couplesapp.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.account.AccountScreen
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.pairing.PairingScreen
import de.nicgeon.couplesapp.pet.PetDetailScreen
import de.nicgeon.couplesapp.quiz.QuizScreen
import de.nicgeon.couplesapp.voucher.VoucherScreen

private const val TAB_START = 0
private const val TAB_QUIZ = 1
private const val TAB_PET = 2
private const val TAB_VOUCHERS = 3
private const val TAB_ACCOUNT = 4

private data class HomeTab(val label: String, val icon: ImageVector)

private val HOME_TABS = listOf(
    HomeTab("Start", Icons.Outlined.Home),
    HomeTab("Quiz", Icons.AutoMirrored.Outlined.HelpOutline),
    HomeTab("Haustier", Icons.Outlined.Pets),
    HomeTab("Gutscheine", Icons.Outlined.ConfirmationNumber),
    HomeTab("Konto", Icons.Outlined.Person)
)

@Composable
fun HomeScreen(viewModel: AppViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    // Widget-Tap auf die eigene Mood-Kachel soll auf den Start-Tab
    // wechseln, falls man gerade auf Konto ist - LivingRoomScreen
    // übernimmt (konsumiert) die eigentliche Anfrage, um die Auswahl zu öffnen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.pendingMoodPickerOpen) selectedTab = TAB_START
    }

    // Tippen auf eine Gutschein-Meldung öffnet den Gutschein-Tab
    LaunchedEffect(viewModel.pendingVouchersOpen) {
        if (viewModel.consumeVouchersOpenRequest()) selectedTab = TAB_VOUCHERS
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                HOME_TABS.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            // Sichtbar über beiden Tabs: die Screens selbst blockieren nicht,
            // zeigen aber zuletzt bekannte Daten - dieser Hinweis erklärt, warum.
            if (!isOnline) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Offline - zeige zuletzt bekannten Stand",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            when (selectedTab) {
                TAB_START -> PairingScreen(
                    viewModel = viewModel,
                    onOpenQuiz = { selectedTab = TAB_QUIZ },
                    onOpenPet = { selectedTab = TAB_PET },
                    onOpenVouchers = { selectedTab = TAB_VOUCHERS },
                    onOpenAccount = { selectedTab = TAB_ACCOUNT }
                )
                TAB_QUIZ -> QuizScreen(viewModel = viewModel)
                TAB_PET -> viewModel.token?.let { token ->
                    PetDetailScreen(viewModel = viewModel, token = token, onBack = { selectedTab = TAB_START })
                }
                TAB_VOUCHERS -> VoucherScreen(viewModel = viewModel)
                TAB_ACCOUNT -> AccountScreen(viewModel = viewModel)
            }
        }
    }
}
