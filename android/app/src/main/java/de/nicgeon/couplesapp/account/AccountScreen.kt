package de.nicgeon.couplesapp.account

import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.memories.MemorySourceContent
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Sd
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.about.AboutScreen
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.quiz.QuizBuilderScreen
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

internal enum class AccountPage(@androidx.annotation.StringRes val labelRes: Int, @androidx.annotation.StringRes val subtitleRes: Int, val icon: ImageVector) {
    PROFILE(R.string.account_profil, R.string.account_name_und_e_mail, Icons.Outlined.Person),
    COUPLE(R.string.account_paar, R.string.account_jahrestag_verknuepfung, Icons.Outlined.Favorite),
    APPEARANCE(R.string.account_darstellung, R.string.account_theme_und_startseite, Icons.Outlined.Brush),
    WIDGETS(R.string.account_widgets, R.string.account_widgets_sub, Icons.Outlined.Widgets),
    NOTIFICATIONS(R.string.account_mitteilungen, R.string.account_benachrichtigungen, Icons.Outlined.Notifications),
    SECURITY(R.string.account_sicherheit, R.string.account_passwort_abmelden, Icons.Outlined.Lock),
    QUIZZES(R.string.account_eigene_quizzes, R.string.account_erstellen_und_loeschen, Icons.Outlined.Quiz),
    VOUCHERS(R.string.account_gutscheine_im_web, R.string.account_konto_bei_bonbon, Icons.Outlined.ConfirmationNumber),
    MEMORIES(R.string.memories_title, R.string.memories_settings_subtitle, Icons.Outlined.PhotoLibrary),
    DATA(R.string.account_daten_speicher, R.string.account_cache_konto_loeschen, Icons.Outlined.Sd),
    CONNECTION(R.string.account_verbindung, R.string.account_server_testen, Icons.Outlined.Wifi),
    ABOUT(R.string.common_ueber, R.string.account_version_lizenzen, Icons.Outlined.Info)
}

internal val AccountPage.label: String get() = t(labelRes)
internal val AccountPage.subtitle: String get() = t(subtitleRes)

/** Name der Unterseite „Paar“ (Jahrestag, Verknüpfung), damit andere Seiten sie direkt öffnen können (siehe AppViewModel.requestAccountPage). */
const val ACCOUNT_PAGE_COUPLE = "COUPLE"
const val ACCOUNT_PAGE_MEMORIES = "MEMORIES"

/** Konto: Übersicht mit Kacheln, jede öffnet eine eigene Unterseite. */
@Composable
fun AccountScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return
    // Eine Anfrage anderer Seiten („Jahrestag festlegen“) lesen wir hier nur und räumen sie danach ab
    var pageName by rememberSaveable { mutableStateOf(viewModel.pendingAccountPage ?: "") }
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.consumeAccountPageRequest() }
    var building by rememberSaveable { mutableStateOf(false) }
    val page = AccountPage.entries.firstOrNull { it.name == pageName }

    val partnerFlow = remember(token) { viewModel.pairingRepository.observePartnerStatus(token) }
    val partnerResource by partnerFlow.collectAsState(initial = Resource.Loading(null))
    val partner: PartnerResponse? = (partnerResource.data as? PartnerStatus.Found)?.partner

    BackHandler(enabled = page != null || building) {
        if (building) building = false else pageName = ""
    }

    if (building) {
        QuizBuilderScreen(viewModel = viewModel, onDone = { building = false })
        return
    }
    val back = { pageName = "" }
    when (page) {
        null -> Overview(viewModel, partner) { pageName = it.name }
        AccountPage.PROFILE -> ProfilePage(viewModel, back)
        AccountPage.COUPLE -> CouplePage(viewModel, partner, back)
        AccountPage.APPEARANCE -> AppearancePage(viewModel, back)
        AccountPage.WIDGETS -> WidgetsPage(back)
        AccountPage.NOTIFICATIONS -> NotificationsPage(viewModel, partner, back)
        AccountPage.SECURITY -> SecurityPage(viewModel, back)
        AccountPage.QUIZZES -> QuizzesPage(viewModel, onCreate = { building = true }, onBack = back)
        AccountPage.VOUCHERS -> WebVouchersPage(viewModel, partner, back)
        AccountPage.MEMORIES -> SettingsPage(t(R.string.memories_title), back) {
            MemorySourceContent(viewModel, token, partner?.shownName() ?: t(R.string.common_partner))
        }
        AccountPage.DATA -> DataPage(viewModel, back)
        AccountPage.CONNECTION -> ConnectionPage(viewModel, back)
        AccountPage.ABOUT -> AboutScreen(onBack = back, onRestartTour = { viewModel.startOnboarding(de.nicgeon.couplesapp.onboarding.OnboardingMode.FULL) })
    }
}

@Composable
private fun Overview(viewModel: AppViewModel, partner: PartnerResponse?, onOpen: (AccountPage) -> Unit) {
    val me = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: ""
    val partnerName = partner?.shownName()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(t(R.string.common_konto), style = MaterialTheme.typography.headlineMedium)
        SettingsCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Initial(me.firstOrNull(), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                Initial(partnerName?.firstOrNull(), CouplesThemeHoney(), androidx.compose.ui.graphics.Color(0xFF251B3A), Modifier.padding(start = 0.dp))
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (partnerName != null) "$me & $partnerName" else me, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(viewModel.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        AccountTiles(onOpen)
        OutlinedButton(onClick = { viewModel.logout() }, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(t(R.string.account_abmelden)) }
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Die Kacheln der Übersicht: zwei Spalten, **alle** gleich hoch. Eine eigene Anordnung misst jede Kachel in der Spaltenbreite und gibt
 * dann allen die Höhe der höchsten (längere Texte, größere Schrift oder schmale Geräte machen so keine Kachel größer als die anderen).
 */
@Composable
internal fun AccountTiles(onOpen: (AccountPage) -> Unit) {
    val gap = 12.dp
    Layout(
        content = { AccountPage.entries.forEach { p -> Tile(p, Modifier) { onOpen(p) } } },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val columnWidth = ((constraints.maxWidth - gapPx) / 2).coerceAtLeast(0)
        // Jede Kachel darf nur einmal gemessen werden: die natürliche Höhe kommt aus der Intrinsic-Messung
        val rowHeight = maxOf(measurables.maxOfOrNull { it.minIntrinsicHeight(columnWidth) } ?: 0, 128.dp.roundToPx())
        val placeables = measurables.map { it.measure(Constraints.fixed(columnWidth, rowHeight)) }
        val rows = (placeables.size + 1) / 2
        layout(constraints.maxWidth, rows * rowHeight + (rows - 1).coerceAtLeast(0) * gapPx) {
            placeables.forEachIndexed { i, pl -> pl.place((i % 2) * (columnWidth + gapPx), (i / 2) * (rowHeight + gapPx)) }
        }
    }
}

@Composable
private fun CouplesThemeHoney() = de.nicgeon.couplesapp.core.theme.CouplesTheme.extras.honey

@Composable
private fun Initial(c: Char?, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Box(modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(c?.uppercaseChar()?.toString() ?: "", color = fg, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Tile(page: AccountPage, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(page.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f, fill = false).height(4.dp))
            Text(page.label, style = MaterialTheme.typography.titleMedium)
            Text(page.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
