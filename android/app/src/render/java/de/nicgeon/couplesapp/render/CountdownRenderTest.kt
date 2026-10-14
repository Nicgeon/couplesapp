package de.nicgeon.couplesapp.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.countdown.AnniversaryForm
import de.nicgeon.couplesapp.countdown.CountdownEditForm
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.countdown.CountdownPage
import de.nicgeon.couplesapp.countdown.CountdownTodayBanner
import de.nicgeon.couplesapp.countdown.CountdownView
import de.nicgeon.couplesapp.countdown.toViews
import de.nicgeon.couplesapp.home.LivingRoomScene
import de.nicgeon.couplesapp.touch.LocalTouchController
import de.nicgeon.couplesapp.touch.TouchController
import de.nicgeon.couplesapp.touch.TouchFab
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Die Countdown-Seite (Liste, leer, Fehler) und die Blätter (neu, bearbeiten, Jahrestag), hell und dunkel, Fenster 390 × 844 dp mit Navigationsleiste. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class CountdownRenderTest : RenderTestBase() {
    private val today = LocalDate.of(2026, 10, 14)

    private fun item(id: String, title: String, date: String, icon: String, kind: String = "custom", yearly: Boolean = false, by: String? = "me", remind: List<Int> = listOf(7), created: String = "2026-08-20T10:00:00Z") =
        CountdownItem(id = id, kind = kind, title = title, date = date, icon = icon, yearly = yearly, by = by, remind = remind, createdAt = created)

    private val sample = listOf(
        item("1", "Urlaub in Italien", "2026-10-31", "plane", by = "partner", remind = listOf(1, 7, 30)),
        item("2", "Konzert", "2026-12-05", "ticket"),
        item("3", "", "2023-12-12", "ring", kind = "anniversary", yearly = true, by = null, remind = listOf(7, 30)),
        item("4", "Bens Geburtstag", "2024-01-16", "cake", yearly = true),
        item("5", "Wochenende am See", "2026-10-05", "home")
    )

    @Composable
    private fun Framed(content: @Composable () -> Unit) {
        Surface(Modifier.size(390.dp, 844.dp), color = MaterialTheme.colorScheme.background) { Column {
            Box(Modifier.weight(1f)) { content() }
            NavigationBar {
                NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Outlined.Home, null) }, label = { Text("Start") })
                Box(Modifier.weight(1f).height(64.dp), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalTouchController provides TouchController(ApiClient("http://localhost"), "token")) { TouchFab() }
                }
                NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Outlined.Person, null) }, label = { Text("Konto") })
            }
        } }
    }

    private fun page(name: String, dark: Boolean, views: List<CountdownView>?, error: String = "", lang: String = "de") = render(name, dark, 390, 844, frames = 6, lang = lang) {
        Framed { CountdownPage(views, today, error, "Ben", "Anna", onBack = {}, onAdd = {}, onOpen = {}, onSetAnniversary = {}, onRetry = {}) }
    }

    @Test fun listLight() = page("cd_list_light", false, sample.toViews(today))
    @Test fun listDark() = page("cd_list_dark", true, sample.toViews(today))
    @Test fun listLightEnglish() = page("cd_list_light_en", false, sample.toViews(today), lang = "en")
    @Test fun listWithoutAnniversary() = page("cd_list_noanniv_light", false, sample.filter { it.kind != "anniversary" }.toViews(today))
    @Test fun listToday() = page("cd_list_today_light", false, listOf(item("1", "Urlaub in Italien", "2026-10-14", "plane", by = "partner")).plus(sample.drop(1)).toViews(today))
    @Test fun emptyLight() = page("cd_empty_light", false, emptyList())
    @Test fun emptyDark() = page("cd_empty_dark", true, emptyList())
    @Test fun errorLight() = page("cd_error_light", false, null, error = "Keine Verbindung zum Server.")
    @Test fun loadingDark() = page("cd_loading_dark", true, null)

    /** Das Blatt unten über einem abgedunkelten Hintergrund, so wie es auf dem Gerät aufgeht. */
    @Composable
    private fun SheetOver(content: @Composable () -> Unit) {
        Box(Modifier.size(390.dp, 844.dp).background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.align(Alignment.BottomCenter)
            ) { Column { Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 12.dp).size(32.dp, 4.dp).background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))); content() } }
        }
    }

    private fun sheet(name: String, dark: Boolean, lang: String = "de", content: @Composable () -> Unit) = render(name, dark, 390, 844, frames = 6, lang = lang) { SheetOver(content) }

    private val views = sample.toViews(today)
    private val urlaub get() = views.first { it.id == "1" }
    private val jahrestag get() = views.first { it.isAnniversary }

    @Test fun sheetNewLight() = sheet("cd_sheet_new_light", false) { CountdownEditForm(null, today, "Ben", onSave = { null }) }
    @Test fun sheetNewDark() = sheet("cd_sheet_new_dark", true) { CountdownEditForm(null, today, "Ben", onSave = { null }) }
    @Test fun sheetEditLight() = sheet("cd_sheet_edit_light", false) { CountdownEditForm(urlaub, today, "Ben", onSave = { null }, onDelete = { null }) }
    @Test fun sheetEditDark() = sheet("cd_sheet_edit_dark", true) { CountdownEditForm(urlaub, today, "Ben", onSave = { null }, onDelete = { null }) }
    @Test fun sheetAnniversaryLight() = sheet("cd_sheet_anniv_light", false) { AnniversaryForm(jahrestag, "Ben", decoOn = true, onChangeDate = {}, onSave = { null }) }
    @Test fun sheetAnniversaryDark() = sheet("cd_sheet_anniv_dark", true) { AnniversaryForm(jahrestag, "Ben", decoOn = true, onChangeDate = {}, onSave = { null }) }
    @Test fun sheetAnniversaryDecoOff() = sheet("cd_sheet_anniv_decooff_light", false) { AnniversaryForm(jahrestag, "Ben", decoOn = false, onChangeDate = {}, onSave = { null }) }
    @Test fun sheetAnniversaryEnglish() = sheet("cd_sheet_anniv_light_en", false, "en") { AnniversaryForm(jahrestag, "Ben", decoOn = true, onChangeDate = {}, onSave = { null }) }
    @Test fun sheetNewEnglish() = sheet("cd_sheet_new_light_en", false, "en") { CountdownEditForm(null, today, "Ben", onSave = { null }) }

    /** „Heute ist es so weit!“ über der Szene (Wohnzimmer, 390 × 768 dp), mit Konfetti im Zimmer. */
    private fun banner(name: String, dark: Boolean, c: CountdownCalendar.Next, lang: String = "de") = render(name, dark, 390, 768, lang = lang) {
        Box(Modifier.size(390.dp, 768.dp)) {
            LivingRoomScene(state = sampleState(dark, countdown = c), onMyLamp = {}, onPartnerLamp = {}, onShelf = {}, onChair = {})
            CountdownTodayBanner(c, onOpen = {}, onDismiss = {}, modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 14.dp).padding(top = 8.dp))
        }
    }

    @Test fun bannerLight() = banner("cd_banner_light", false, CountdownCalendar.Next("Urlaub in Italien", "plane", 0, false))
    @Test fun bannerDark() = banner("cd_banner_dark", true, CountdownCalendar.Next("Urlaub in Italien", "plane", 0, false))
    @Test fun bannerAnniversary() = banner("cd_banner_anniv_light", false, CountdownCalendar.Next("Jahrestag", "ring", 0, true, 3))
    @Test fun bannerEnglish() = banner("cd_banner_light_en", false, CountdownCalendar.Next("Trip to Italy", "plane", 0, false), "en")
}
