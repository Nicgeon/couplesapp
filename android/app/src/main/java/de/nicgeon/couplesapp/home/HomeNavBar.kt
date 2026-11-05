package de.nicgeon.couplesapp.home

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.touch.LocalTouchController
import de.nicgeon.couplesapp.touch.TouchFab

/** Höhe der Material-Navigationsleiste (ohne Systemleiste): der Berühren-Knopf sitzt relativ dazu. */
private val NAV_BAR_HEIGHT = 80.dp

/**
 * Eine Beschriftung, die in ihren Platz passt: Fünf Plätze teilen sich die Breite, „Erinnerungen“ ist das längste Wort. Alle Beschriftungen teilen sich eine
 * Größe ([size], in dp-Einheiten, unabhängig von der Systemschrift gerechnet): sie folgt der Systemschrift bis 1,3-fach und schrumpft in kleinen Schritten,
 * sobald eine Beschriftung nicht passt (nie unter 8), damit keine abgeschnitten wird und alle gleich groß bleiben.
 */
@Composable
private fun FitLabel(text: String, size: androidx.compose.runtime.MutableFloatState) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    Text(
        text, fontSize = (size.floatValue / fontScale).sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
        onTextLayout = { if (it.didOverflowWidth && size.floatValue > 8f) size.floatValue -= 0.5f }
    )
}

@Composable
private fun RowScope.NavItem(slot: NavSlot, selected: NavSlot, icon: ImageVector, label: String, size: androidx.compose.runtime.MutableFloatState, onSelect: (NavSlot) -> Unit) {
    NavigationBarItem(
        selected = selected == slot,
        onClick = { onSelect(slot) },
        icon = { Icon(icon, contentDescription = null) },
        label = { FitLabel(label, size) },
        alwaysShowLabel = true
    )
}

/**
 * Die Leiste unten: Zuhause, Ihr zwei, in der Mitte der Berühren-Knopf (der Knopf selbst sitzt in [RaisedTouchFab] darüber, hier steht nur seine Beschriftung),
 * Erinnerungen, Konto. Alle Plätze haben Symbol und Wort. Ohne Partner gibt es keine Berührungen und damit keinen Platz in der Mitte.
 */
@Composable
internal fun HomeNavBar(selected: NavSlot, onSelect: (NavSlot) -> Unit) {
    val touch = LocalTouchController.current
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val size = remember(fontScale) { mutableFloatStateOf(12f * minOf(fontScale, 1.3f)) }
    NavigationBar {
        NavItem(NavSlot.HOME, selected, Icons.Outlined.Home, t(R.string.home_start), size, onSelect)
        NavItem(NavSlot.TOGETHER, selected, Icons.Outlined.People, t(R.string.nav_together), size, onSelect)
        if (touch != null) {
            // Dieselbe Bauart wie die anderen Plätze, damit die Beschriftung auf einer Linie steht; für den Bildschirmleser gibt es nur den Knopf
            NavigationBarItem(
                selected = false,
                onClick = { touch.sheetOpen = true },
                icon = { Spacer(Modifier.size(24.dp)) },
                label = { FitLabel(t(R.string.nav_touch), size) },
                alwaysShowLabel = true,
                modifier = Modifier.clearAndSetSemantics { }
            )
        }
        NavItem(NavSlot.MEMORIES, selected, Icons.Outlined.PhotoLibrary, t(R.string.memories_title), size, onSelect)
        NavItem(NavSlot.ACCOUNT, selected, Icons.Outlined.Person, t(R.string.common_konto), size, onSelect)
    }
}

/**
 * Der Berühren-Knopf: 56 dp, ragt 8 dp über die Leiste hinaus und liegt deshalb nicht in ihr (die Leiste beschneidet ihren Inhalt), sondern als eigene
 * Ebene über dem Bildschirm. Er steht über der Beschriftung „Berühren“ in der Mitte der Leiste.
 */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.RaisedTouchFab() {
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    TouchFab(Modifier.align(Alignment.BottomCenter).padding(bottom = inset + NAV_BAR_HEIGHT - 48.dp))
}
