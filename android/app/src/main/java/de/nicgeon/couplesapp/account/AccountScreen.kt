package de.nicgeon.couplesapp.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.about.AboutScreen
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.home.HubGroup
import de.nicgeon.couplesapp.home.HubGroupCard
import de.nicgeon.couplesapp.home.HubPage
import de.nicgeon.couplesapp.home.HubRow
import de.nicgeon.couplesapp.home.HubTarget
import de.nicgeon.couplesapp.pairing.shownName

/**
 * Die Unterseiten des Kontos. Was zu einem Feature gehört, wohnt bei dem Feature: eigene Quizze auf der Quiz-Seite, das Web-Konto für Gutscheine auf der
 * Gutschein-Seite, die Fotoquelle bei den Erinnerungen (Zahnrad). Hier bleibt, was die Person, das Paar und die App betrifft.
 */
internal enum class AccountPage(
    @androidx.annotation.StringRes val labelRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int,
    val target: HubTarget
) {
    PROFILE(R.string.account_profil, R.string.account_name_und_e_mail, HubTarget.ACCOUNT_PROFILE),
    COUPLE(R.string.account_paar, R.string.account_jahrestag_verknuepfung, HubTarget.ACCOUNT_COUPLE),
    APPEARANCE(R.string.account_darstellung, R.string.account_theme_und_startseite, HubTarget.ACCOUNT_APPEARANCE),
    NOTIFICATIONS(R.string.account_mitteilungen, R.string.account_benachrichtigungen, HubTarget.ACCOUNT_NOTIFICATIONS),
    WIDGETS(R.string.account_widgets, R.string.account_widgets_sub, HubTarget.ACCOUNT_WIDGETS),
    SECURITY(R.string.account_sicherheit, R.string.account_passwort_abmelden, HubTarget.ACCOUNT_SECURITY),
    DATA(R.string.account_daten_speicher, R.string.account_cache_konto_loeschen, HubTarget.ACCOUNT_DATA),
    CONNECTION(R.string.account_verbindung, R.string.account_server_testen, HubTarget.ACCOUNT_CONNECTION),
    ABOUT(R.string.common_ueber, R.string.account_version_lizenzen, HubTarget.ACCOUNT_ABOUT)
}

internal val AccountPage.label: String get() = t(labelRes)
internal val AccountPage.subtitle: String get() = t(subtitleRes)

/** Die drei Gruppen der Übersicht und ihre Seiten, in der Reihenfolge, in der sie stehen. */
internal class AccountGroup(@androidx.annotation.StringRes val labelRes: Int, val pages: List<AccountPage>)

internal val ACCOUNT_GROUPS = listOf(
    AccountGroup(R.string.account_group_we, listOf(AccountPage.PROFILE, AccountPage.COUPLE)),
    AccountGroup(R.string.account_group_app, listOf(AccountPage.APPEARANCE, AccountPage.NOTIFICATIONS, AccountPage.WIDGETS)),
    AccountGroup(R.string.account_group_data, listOf(AccountPage.SECURITY, AccountPage.DATA, AccountPage.CONNECTION, AccountPage.ABOUT))
)

/** Die Gruppen als Zeilen (dieselbe Darstellung wie die Verteiler „Ihr zwei“ und „Erinnerungen“). */
internal fun accountGroups(): List<HubGroup> = ACCOUNT_GROUPS.map { g -> HubGroup(t(g.labelRes), g.pages.map { HubRow(it.target, it.label, it.subtitle) }) }

/** Name der Unterseite „Paar“ (Jahrestag, Verknüpfung), damit andere Seiten sie direkt öffnen können (siehe AppViewModel.requestAccountPage). */
const val ACCOUNT_PAGE_COUPLE = "COUPLE"

/** Konto: Übersicht in drei Gruppen (Wir, App, Konto und Daten), jede Zeile öffnet eine eigene Unterseite. */
@Composable
fun AccountScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return
    // Eine Anfrage anderer Seiten („Jahrestag festlegen“) lesen wir hier nur und räumen sie danach ab
    var pageName by rememberSaveable { mutableStateOf(viewModel.pendingAccountPage ?: "") }
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.consumeAccountPageRequest() }
    val page = AccountPage.entries.firstOrNull { it.name == pageName }

    val partnerFlow = remember(token) { viewModel.pairingRepository.observePartnerStatus(token) }
    val partnerResource by partnerFlow.collectAsState(initial = Resource.Loading(null))
    val partner: PartnerResponse? = (partnerResource.data as? PartnerStatus.Found)?.partner

    BackHandler(enabled = page != null) { pageName = "" }

    val back = { pageName = "" }
    when (page) {
        null -> Overview(viewModel, partner) { pageName = it.name }
        AccountPage.PROFILE -> ProfilePage(viewModel, back)
        AccountPage.COUPLE -> CouplePage(viewModel, partner, back)
        AccountPage.APPEARANCE -> AppearancePage(viewModel, back)
        AccountPage.WIDGETS -> WidgetsPage(back)
        AccountPage.NOTIFICATIONS -> NotificationsPage(viewModel, partner, back)
        AccountPage.SECURITY -> SecurityPage(viewModel, back)
        AccountPage.DATA -> DataPage(viewModel, back)
        AccountPage.CONNECTION -> ConnectionPage(viewModel, back)
        AccountPage.ABOUT -> AboutScreen(onBack = back, onRestartTour = { viewModel.startOnboarding(de.nicgeon.couplesapp.onboarding.OnboardingMode.FULL) }, update = viewModel.update)
    }
}

@Composable
private fun Overview(viewModel: AppViewModel, partner: PartnerResponse?, onOpen: (AccountPage) -> Unit) {
    val me = viewModel.displayName ?: viewModel.email?.substringBefore('@') ?: ""
    AccountOverviewContent(me, partner?.shownName(), viewModel.email ?: "", onOpen, onLogout = { viewModel.logout() })
}

/** Die Übersicht: das Paar oben, darunter die drei Gruppen und „Abmelden“ (rein, mit Render-Test). */
@Composable
internal fun AccountOverviewContent(me: String, partnerName: String?, email: String, onOpen: (AccountPage) -> Unit, onLogout: () -> Unit) {
    val rowToPage = AccountPage.entries.associateBy { it.target }
    HubPage(t(R.string.common_konto), t(R.string.account_overview_sub)) {
        SettingsCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Initial(me.firstOrNull(), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                Initial(partnerName?.firstOrNull(), CouplesThemeHoney(), androidx.compose.ui.graphics.Color(0xFF251B3A), Modifier)
                Spacer(Modifier.width(14.dp))
                androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                    Text(if (partnerName != null) "$me & $partnerName" else me, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        accountGroups().forEach { group -> HubGroupCard(group, onOpen = { target -> rowToPage[target]?.let(onOpen) }) }
        OutlinedButton(onClick = onLogout, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(t(R.string.account_abmelden)) }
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
