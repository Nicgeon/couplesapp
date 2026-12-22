package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.account.SettingsCard
import de.nicgeon.couplesapp.core.network.PhotoSourceInfo
import de.nicgeon.couplesapp.core.network.PhotoSourceProposal
import de.nicgeon.couplesapp.core.session.UiPrefs
import de.nicgeon.couplesapp.memories.ProposalSection
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.onboarding.DoneBody
import de.nicgeon.couplesapp.onboarding.DoneRow
import de.nicgeon.couplesapp.games.GameLang
import de.nicgeon.couplesapp.onboarding.LanguageBody
import de.nicgeon.couplesapp.onboarding.LookBody
import de.nicgeon.couplesapp.onboarding.NotifsBody
import de.nicgeon.couplesapp.onboarding.OnboardingShell
import de.nicgeon.couplesapp.onboarding.PartnerBody
import de.nicgeon.couplesapp.onboarding.PartnerStepActions
import de.nicgeon.couplesapp.onboarding.PartnerStepState
import de.nicgeon.couplesapp.onboarding.PetBody
import de.nicgeon.couplesapp.onboarding.PrivacyBody
import de.nicgeon.couplesapp.onboarding.ShortBody
import de.nicgeon.couplesapp.onboarding.WelcomeBody
import de.nicgeon.couplesapp.onboarding.WidgetsBody
import de.nicgeon.couplesapp.onboarding.doneRows
import de.nicgeon.couplesapp.push.PushProvider
import de.nicgeon.couplesapp.widget.WidgetInput
import de.nicgeon.couplesapp.widget.WidgetKind
import de.nicgeon.couplesapp.widget.WidgetPreview
import de.nicgeon.couplesapp.widget.WidgetSettings
import de.nicgeon.couplesapp.widget.sampleSnapshot
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime

/** Einrichtung beim ersten Start (Punkt 18): jeder Schritt in hell und dunkel, dazu die Kurzfassung und die englische Fassung der längsten Seiten. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class OnboardingRenderTest : RenderTestBase() {
    private val now = LocalDateTime.of(2026, 10, 14, 10, 30)
    private val noPartner = PartnerStepActions({}, {}, {}, {}, {}, {})

    private fun page(name: String, dark: Boolean, lang: String = "de", height: Int = 844, content: @Composable () -> Unit) =
        render(name, dark, 390, height, frames = 8, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    private val providerStub: @Composable () -> Unit = {
        SettingsCard {
            Text(t(R.string.account_live_meldungen), style = MaterialTheme.typography.titleMedium)
            Text("UnifiedPush ✓ · Google (FCM)", style = MaterialTheme.typography.bodyMedium)
        }
    }

    // 1
    private fun welcome(n: String, dark: Boolean, lang: String = "de") = page(n, dark, lang) {
        OnboardingShell(1 to 10, "", "", t(R.string.onboarding_lets_go), {}, {}) { WelcomeBody() }
    }
    @Test fun welcomeLight() = welcome("onb1_welcome_light", false)
    @Test fun welcomeDark() = welcome("onb1_welcome_dark", true)
    @Test fun welcomeEnglish() = welcome("onb1_welcome_en", false, "en")

    // 2
    private fun notifs(n: String, dark: Boolean, lang: String = "de") = page(n, dark, lang, 1100) {
        OnboardingShell(2 to 10, t(R.string.onboarding_notifs_title), t(R.string.onboarding_notifs_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) {
            NotifsBody(NotifPrefs(), {}, providerStub)
        }
    }
    @Test fun notifsLight() = notifs("onb2_notifs_light", false)
    @Test fun notifsDark() = notifs("onb2_notifs_dark", true)
    @Test fun notifsEnglish() = notifs("onb2_notifs_en", false, "en")

    // 3
    private fun privacy(n: String, dark: Boolean) = page(n, dark) {
        OnboardingShell(3 to 10, t(R.string.onboarding_privacy_title), t(R.string.onboarding_privacy_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) { PrivacyBody(false) {} }
    }
    @Test fun privacyLight() = privacy("onb3_privacy_light", false)
    @Test fun privacyDark() = privacy("onb3_privacy_dark", true)

    // 4
    private fun look(n: String, dark: Boolean, lang: String = "de") = page(n, dark, lang, 1240) {
        OnboardingShell(4 to 10, t(R.string.onboarding_look_title), t(R.string.onboarding_look_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) {
            LookBody(UiPrefs(themeMode = if (dark) "dark" else "light")) {}
        }
    }
    @Test fun lookLight() = look("onb4_look_light", false)
    @Test fun lookDark() = look("onb4_look_dark", true)
    @Test fun lookEnglish() = look("onb4_look_en", false, "en")

    // 5
    private fun widgets(n: String, dark: Boolean, canPin: Boolean = true) = page(n, dark) {
        OnboardingShell(5 to 10, t(R.string.onboarding_widgets_title_page), t(R.string.onboarding_widgets_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) {
            WidgetsBody(canPin, {}) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    WidgetPreview(WidgetKind.MOOD, WidgetInput(sampleSnapshot(now, "Ben"), "Anna", now, dark), WidgetSettings(), scale = (280f / WidgetKind.MOOD.previewWidth).coerceAtMost(1f))
                }
            }
        }
    }
    @Test fun widgetsLight() = widgets("onb5_widgets_light", false)
    @Test fun widgetsDark() = widgets("onb5_widgets_dark", true)
    @Test fun widgetsUnsupported() = widgets("onb5_widgets_unsupported", false, canPin = false)

    // 6
    private fun partner(n: String, dark: Boolean, state: PartnerStepState, primary: String, lang: String = "de") = page(n, dark, lang, 1010) {
        OnboardingShell(6 to 10, t(R.string.onboarding_partner_title), t(R.string.onboarding_partner_sub), primary, {}, {}, onBack = {}, quietPrimary = state.partner == null) { PartnerBody(state, noPartner) }
    }
    @Test fun partnerChooseLight() = partner("onb6_partner_light", false, PartnerStepState("Anna"), "Später verknüpfen")
    @Test fun partnerChooseDark() = partner("onb6_partner_dark", true, PartnerStepState("Anna"), "Später verknüpfen")
    @Test fun partnerTypedLight() = partner("onb6_partner_typed_light", false, PartnerStepState("Anna", joinInput = "K7M2QX"), "Später verknüpfen")
    @Test fun partnerTypedDark() = partner("onb6_partner_typed_dark", true, PartnerStepState("Anna", joinInput = "K7M2QX"), "Später verknüpfen")
    @Test fun partnerChooseEnglish() = partner("onb6_partner_en", false, PartnerStepState("Anna"), "Link later", "en")
    @Test fun partnerCodeLight() = partner("onb6_code_light", false, PartnerStepState("Anna", code = "K7M2QX", validUntil = "19:32"), "Später weiter")
    @Test fun partnerCodeDark() = partner("onb6_code_dark", true, PartnerStepState("Anna", code = "K7M2QX", validUntil = "19:32"), "Später weiter")
    @Test fun partnerConnectedLight() = partner("onb6_connected_light", false, PartnerStepState("Anna", partner = "Ben"), "Weiter")

    // 7: Sprache für euch (Vorgabe für Spiele mit Wörtern); „set“: für das Paar ist schon eine eingestellt
    private fun language(n: String, dark: Boolean, shown: GameLang?, set: GameLang?, lang: String = "de") = page(n, dark, lang, 1000) {
        OnboardingShell(7 to 10, t(R.string.onboarding_lang_title), t(R.string.onboarding_lang_sub), t(R.string.onboarding_next), {}, {}, skipLabel = t(R.string.pet_spaeter), onBack = {}) {
            LanguageBody(
                noticeTitle = set?.let { t(R.string.onboarding_lang_set, t(it.endonymRes)) }, noticeSub = set?.let { t(R.string.onboarding_lang_set_sub, "Ben") },
                shown = shown, onSelect = {}, onEach = {}
            )
        }
    }
    @Test fun languageLight() = language("onb7_language_light", false, GameLang.DE, null)
    @Test fun languageDark() = language("onb7_language_dark", true, GameLang.DE, null)
    @Test fun languageEnglish() = language("onb7_language_en", false, GameLang.EN, null, "en")
    @Test fun languageSetLight() = language("onb7_language_set_light", false, GameLang.DE, GameLang.DE)
    @Test fun languageSetDark() = language("onb7_language_set_dark", true, GameLang.DE, GameLang.DE)
    @Test fun languageEachLight() = language("onb7_language_each_light", false, null, null)

    // 8
    private fun pet(n: String, dark: Boolean, banner: String?, lang: String = "de") = page(n, dark, lang, 900) {
        OnboardingShell(if (banner == null) 8 to 10 else null, t(R.string.onboarding_pet_title), t(R.string.onboarding_pet_sub), t(R.string.onboarding_next), {}, {}, skipLabel = t(R.string.pet_spaeter)) {
            PetBody(banner, "cat", {}, "Mimi", {})
        }
    }
    @Test fun petLight() = pet("onb7_pet_light", false, null)
    @Test fun petDark() = pet("onb7_pet_dark", true, null)
    @Test fun petLaterLight() = pet("onb7_pet_later_light", false, "Mit Ben verbunden")
    @Test fun petLaterDark() = pet("onb7_pet_later_dark", true, "Mit Ben verbunden")
    @Test fun petEnglish() = pet("onb7_pet_en", false, "Connected with Ben", "en")

    // 8: Fotos (hier mit dem Vorschlag des Partners; die Auswahl darunter braucht das Netz und ist die der Konto-Seite)
    private fun photos(n: String, dark: Boolean, lang: String = "de") = page(n, dark, lang, 900) {
        OnboardingShell(9 to 10, t(R.string.onboarding_photos_title), t(R.string.onboarding_photos_sub), t(R.string.onboarding_next), {}, {}, skipLabel = t(R.string.pet_spaeter), onBack = {}) {
            ProposalSection(
                PhotoSourceProposal(mine = false, type = "immich", immichHost = "fotos.example.org", immichAlbum = "Unsere Fotos"), "Ben",
                changing = false, busy = false, onAccept = {}, onChange = {}, onDecline = {}
            )
        }
    }
    @Test fun photosLight() = photos("onb8_photos_light", false)
    @Test fun photosDark() = photos("onb8_photos_dark", true)
    @Test fun photosEnglish() = photos("onb8_photos_en", false, "en")

    // 9
    // Die Zeilen entstehen erst im Fenster, damit sie die Sprache des Tests tragen
    private fun done(n: String, dark: Boolean, lang: String = "de", rows: () -> List<DoneRow>) = page(n, dark, lang, 900) {
        OnboardingShell(10 to 10, t(R.string.onboarding_done_title), t(R.string.onboarding_done_sub), t(R.string.onboarding_lets_go), {}, null, onBack = {}) { DoneBody(rows()) }
    }
    private fun allDone(lang: String = "de") = doneRows(lang, NotifPrefs(enabled = true), PushProvider.UNIFIEDPUSH, "dark" to "room", "Ben", "cat", "Mimi", PhotoSourceInfo(type = "immich", immichAlbum = "Unsere Fotos"))
    private fun openDone() = doneRows("de", NotifPrefs(enabled = false), PushProvider.OFF, "light" to "list", null, null, null)
    @Test fun doneLight() = done("onb8_done_light", false) { allDone() }
    @Test fun doneDark() = done("onb8_done_dark", true) { allDone() }
    @Test fun doneOpenLight() = done("onb8_done_open_light", false) { openDone() }
    @Test fun doneEnglish() = done("onb8_done_en", false, "en") { doneRows("en", NotifPrefs(enabled = true), PushProvider.FCM, "system" to "room", "Ben", "dog", "Rex") }

    // Kurzfassung
    private fun short(n: String, dark: Boolean, on: Boolean, lang: String = "de") = page(n, dark, lang, 860) {
        OnboardingShell(null, t(R.string.onboarding_short_title), t(R.string.onboarding_short_sub), t(R.string.onboarding_short_done), {}, {}, label = t(R.string.onboarding_new_device)) {
            ShortBody(on, {}, providerStub, false, {}, if (dark) "dark" else "light", {})
        }
    }
    @Test fun shortLight() = short("onb_short_light", false, false)
    @Test fun shortDark() = short("onb_short_dark", true, true)
    @Test fun shortEnglish() = short("onb_short_en", false, true, "en")
}

/** Die langen Schritte in voller Höhe (auf dem Gerät scrollen sie, hier sieht man den ganzen Inhalt). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1300dp-xhdpi")
class OnboardingTallRenderTest : RenderTestBase() {
    private val now = LocalDateTime.of(2026, 10, 14, 10, 30)
    private val noPartner = PartnerStepActions({}, {}, {}, {}, {}, {})
    private fun page(name: String, dark: Boolean, lang: String = "de", content: @Composable () -> Unit) =
        render(name, dark, 390, 1300, frames = 8, lang = lang) { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }
    private val providerStub: @Composable () -> Unit = {
        SettingsCard {
            Text(t(R.string.account_live_meldungen), style = MaterialTheme.typography.titleMedium)
            Text("UnifiedPush ✓ · Google (FCM)", style = MaterialTheme.typography.bodyMedium)
        }
    }

    private fun notifs(n: String, dark: Boolean, lang: String = "de", prefs: NotifPrefs = NotifPrefs()) = page(n, dark, lang) {
        OnboardingShell(2 to 10, t(R.string.onboarding_notifs_title), t(R.string.onboarding_notifs_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) {
            NotifsBody(prefs, {}, providerStub)
        }
    }
    @Test fun notifsLight() = notifs("onb2_notifs_tall_light", false)
    @Test fun notifsDark() = notifs("onb2_notifs_tall_dark", true, prefs = NotifPrefs(lockNames = true))
    @Test fun notifsEnglish() = notifs("onb2_notifs_tall_en", false, "en")

    private fun look(n: String, dark: Boolean, lang: String = "de") = page(n, dark, lang) {
        OnboardingShell(4 to 10, t(R.string.onboarding_look_title), t(R.string.onboarding_look_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) {
            LookBody(UiPrefs(themeMode = if (dark) "dark" else "light")) {}
        }
    }
    @Test fun lookLight() = look("onb4_look_tall_light", false)
    @Test fun lookDark() = look("onb4_look_tall_dark", true)
    @Test fun lookEnglish() = look("onb4_look_tall_en", false, "en")

    private fun partner(n: String, dark: Boolean, state: PartnerStepState, primary: String, lang: String = "de") = page(n, dark, lang) {
        OnboardingShell(6 to 10, t(R.string.onboarding_partner_title), t(R.string.onboarding_partner_sub), primary, {}, {}, onBack = {}, quietPrimary = state.partner == null) { PartnerBody(state, noPartner) }
    }
    @Test fun partnerChooseLight() = partner("onb6_partner_tall_light", false, PartnerStepState("Anna"), "Später verknüpfen")
    @Test fun partnerChooseDark() = partner("onb6_partner_tall_dark", true, PartnerStepState("Anna", message = "Fehler: Code ungültig"), "Später verknüpfen")
    @Test fun partnerCodeLight() = partner("onb6_code_tall_light", false, PartnerStepState("Anna", code = "K7M2QX", validUntil = "19:32"), "Später weiter")
    @Test fun partnerCodeDark() = partner("onb6_code_tall_dark", true, PartnerStepState("Anna", code = "K7M2QX", validUntil = "19:32"), "Später weiter", "en")
}

/** Schmales Gerät: längere deutsche Texte dürfen umbrechen, nichts darf abgeschnitten werden. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class OnboardingNarrowRenderTest : RenderTestBase() {
    private fun page(name: String, content: @Composable () -> Unit) =
        render(name, false, 320, 640, frames = 8, lang = "de") { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } }

    @Test fun notifsNarrow() = page("onb2_notifs_narrow") {
        OnboardingShell(2 to 10, t(R.string.onboarding_notifs_title), t(R.string.onboarding_notifs_sub), t(R.string.onboarding_next), {}, {}, onBack = {}) {
            NotifsBody(NotifPrefs(), {}, {})
        }
    }
    @Test fun partnerNarrow() = page("onb6_partner_narrow") {
        OnboardingShell(6 to 10, t(R.string.onboarding_partner_title), t(R.string.onboarding_partner_sub), "Später verknüpfen", {}, {}, onBack = {}, quietPrimary = true) {
            PartnerBody(PartnerStepState("Anna"), PartnerStepActions({}, {}, {}, {}, {}, {}))
        }
    }
}
