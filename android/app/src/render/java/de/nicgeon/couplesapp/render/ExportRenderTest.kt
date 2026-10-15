package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.ExportSummary
import de.nicgeon.couplesapp.export.ExportCard
import de.nicgeon.couplesapp.export.ExportCardActions
import de.nicgeon.couplesapp.export.ExportContents
import de.nicgeon.couplesapp.export.ExportPassword
import de.nicgeon.couplesapp.export.ExportState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Daten-Export (Entwurf „Daten-Export“): die Karte in allen Zuständen sowie „Was ist drin?“ und „Passwort bestätigen“, 390 × 844 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ExportRenderTest : RenderTestBase() {
    private val mb = 1024L * 1024
    private val summary = ExportSummary(photos = 48, photoBytes = 218 * mb, jsonBytes = 60_000, estimateBytes = 218 * mb + 60_000, estimateBytesWithoutPhotos = 60_000)
    private val big = 8L * 1024 * mb

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
        }
    }

    private fun card(name: String, dark: Boolean, state: ExportState, s: ExportSummary? = summary, photos: Boolean = true, online: Boolean = true, free: Long = big, lang: String = "de") =
        render(name, dark, 390, 844, frames = 6, lang = lang) { Page { ExportCard(state, s, photos, online, free, ExportCardActions()) } }

    @Test fun readyLight() = card("export_ready_light", false, ExportState.Idle)
    @Test fun readyDark() = card("export_ready_dark", true, ExportState.Idle)
    @Test fun readyEnglish() = card("export_ready_en", false, ExportState.Idle, lang = "en")
    @Test fun readyWithoutPhotos() = card("export_ready_nophotos_dark", true, ExportState.Idle, photos = false)
    @Test fun noPhotosAtAll() = card("export_ready_nophotosat_light", false, ExportState.Idle, s = summary.copy(photos = 0, photoBytes = 0, estimateBytes = 60_000))
    @Test fun buildingLight() = card("export_building_light", false, ExportState.Building(112 * mb, 218 * mb))
    @Test fun buildingDark() = card("export_building_dark", true, ExportState.Building(112 * mb, 218 * mb))
    @Test fun buildingUnknownTotal() = card("export_building_unknown_light", false, ExportState.Building(12 * mb, 0))
    @Test fun doneLight() = card("export_done_light", false, ExportState.Done(File("couplesapp-export-2026-10-15.zip"), 218 * mb, 1_792_000_000_000L))
    @Test fun doneDark() = card("export_done_dark", true, ExportState.Done(File("couplesapp-export-2026-10-15.zip"), 218 * mb, 1_792_000_000_000L))
    @Test fun failedLight() = card("export_failed_light", false, ExportState.Failed(null))
    @Test fun soonDark() = card("export_soon_dark", true, ExportState.Idle, s = summary.copy(retryAfterSec = 23 * 3600 + 12 * 60))
    @Test fun noSpaceLight() = card("export_nospace_light", false, ExportState.Idle, free = 20 * mb)
    @Test fun offlineLight() = card("export_offline_light", false, ExportState.Idle, online = false)

    @Test fun contentsLight() = render("export_contents_light", false, 390, 844, frames = 6) { Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) { ExportContents() } }
    @Test fun contentsDark() = render("export_contents_dark", true, 390, 844, frames = 6) { Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) { ExportContents() } }
    @Test fun passwordLight() = render("export_password_light", false, 390, 844, frames = 6) { Page { ExportPassword(onDismiss = {}, onSubmit = { null }) } }
    @Test fun passwordEnglishDark() = render("export_password_en_dark", true, 390, 844, frames = 6, lang = "en") { Page { ExportPassword(onDismiss = {}, onSubmit = { null }) } }
}
