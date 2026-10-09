package de.nicgeon.couplesapp.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.account.AccountScreen
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.pairing.PairingScreen
import de.nicgeon.couplesapp.quiz.QuizScreen
import de.nicgeon.couplesapp.voucher.VoucherScreen

@Composable
fun HomeScreen(viewModel: AppViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isOnline by viewModel.networkMonitor.isOnline.collectAsState()

    // Widget-Tap auf die eigene Mood-Kachel soll auf den Start-Tab
    // wechseln, falls man gerade auf Account ist - PairingScreen/MoodSection
    // übernimmt (konsumiert) die eigentliche Anfrage, um die Auswahl zu öffnen.
    LaunchedEffect(viewModel.pendingMoodPickerOpen) {
        if (viewModel.pendingMoodPickerOpen) selectedTab = 0
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("❤️") },
                    label = { Text("Start") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("🧠") },
                    label = { Text("Quiz") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("🎟️") },
                    label = { Text("Gutscheine") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Text("⚙️") },
                    label = { Text("Account") }
                )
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
                0 -> PairingScreen(viewModel = viewModel)
                1 -> QuizScreen(viewModel = viewModel)
                2 -> VoucherScreen(viewModel = viewModel)
                3 -> AccountScreen(viewModel = viewModel)
            }
        }
    }
}
