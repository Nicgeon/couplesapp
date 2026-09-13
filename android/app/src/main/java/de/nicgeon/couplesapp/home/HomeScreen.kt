package de.nicgeon.couplesapp.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.nicgeon.couplesapp.account.AccountScreen
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.pairing.PairingScreen

@Composable
fun HomeScreen(viewModel: AppViewModel, onLoggedOut: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    // Emoji statt Icons.Default.*, um eine zusätzliche
                    // Gradle-Dependency (material-icons-core) zu sparen.
                    icon = { Text("❤️") },
                    label = { Text("Start") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("⚙️") },
                    label = { Text("Account") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> Box(modifier = Modifier.padding(innerPadding)) {
                PairingScreen(viewModel = viewModel)
            }
            1 -> Box(modifier = Modifier.padding(innerPadding)) {
                AccountScreen(viewModel = viewModel, onLoggedOut = onLoggedOut)
            }
        }
    }
}
