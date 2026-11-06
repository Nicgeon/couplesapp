package de.nicgeon.couplesapp.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/**
 * Die einmalige Hinweiskarte beim ersten Öffnen der Startseite: eine Zeile, wie sie funktioniert, und wo der Rest wohnt. Ohne Bewegung, schließt mit „Verstanden“
 * (oder sobald man ein Möbel benutzt) und kommt nie wieder. Sie liegt über der Szene, über der Leiste.
 */
@Composable
internal fun NavHintCard(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    Surface(
        shape = RoundedCornerShape(24.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.primary), shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top, modifier = Modifier.padding(end = 8.dp)) {
                TodayTile(TodayLook(Icons.Outlined.Info, e.violet, e.onViolet), 44.dp, 16.dp, 24.dp)
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.nav_hint_title), fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp)
                    Text(t(R.string.nav_hint_text), fontSize = 13.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Box(Modifier.align(Alignment.End)) {
                Box(
                    Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onDismiss).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) { Text(t(R.string.nav_hint_ok), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = scheme.primary) }
            }
        }
    }
}
