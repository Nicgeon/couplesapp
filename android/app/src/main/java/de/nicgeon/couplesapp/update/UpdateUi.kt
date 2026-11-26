package de.nicgeon.couplesapp.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.theme.CouplesTheme

/** Fragt beim Start und beim Zurückkehren in die App (höchstens alle sechs Stunden) beim Server nach einer neueren Version. */
@Composable
fun UpdateChecks(update: UpdateController, token: String?) {
    LaunchedEffect(token) { if (token != null) update.refresh() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                update.refresh()
                // Zurück aus der Einstellung „Unbekannte Apps installieren“: wieder bereit für den nächsten Tipp
                if (update.phase is UpdatePhase.NeedsPermission) update.reset()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

/** Die Karte auf der Startseite, solange eine neuere Version da ist und diese nicht weggeklickt wurde. */
@Composable
fun UpdateCardHost(update: UpdateController, modifier: Modifier = Modifier) {
    val info = update.available ?: return
    val version = info.version ?: return
    if (!AppVersions.showCard(info, update.dismissed) && update.phase is UpdatePhase.Idle) return
    val context = LocalContext.current
    UpdateCard(version, update.phase, onUpdate = { update.start(context) }, onLater = update::dismiss, modifier = modifier)
}

/**
 * Ruhige Karte wie die Hinweiskarte der Startseite: Version, ein Satz, „Später“ und „Aktualisieren“; beim Laden ein Balken ohne Blinken, danach
 * „Installieren“ (Android fragt selbst noch einmal). Rein, mit Render-Test.
 */
@Composable
fun UpdateCard(version: String, phase: UpdatePhase, onUpdate: () -> Unit, onLater: (() -> Unit)?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp), color = scheme.surface, border = BorderStroke(1.5.dp, scheme.primary), shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 2.dp)) {
            UpdateBody(version, phase)
            UpdateButtons(phase, onUpdate, onLater, Modifier.align(Alignment.End))
        }
    }
}

/** Derselbe Inhalt ohne Rahmen, für die Seite „Über“. */
@Composable
fun UpdateSection(version: String, phase: UpdatePhase, onUpdate: () -> Unit) {
    Column {
        UpdateBody(version, phase)
        UpdateButtons(phase, onUpdate, null, Modifier.align(Alignment.End))
    }
}

@Composable
private fun UpdateBody(version: String, phase: UpdatePhase) {
    val scheme = MaterialTheme.colorScheme
    val e = CouplesTheme.extras
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top, modifier = Modifier.padding(end = 8.dp)) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(e.violet), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = e.onViolet, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(t(R.string.update_title, version), fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp)
            val text = when (phase) {
                is UpdatePhase.Idle -> t(R.string.update_text)
                is UpdatePhase.Loading -> AppVersions.progress(phase.received, phase.total)?.let { t(R.string.update_loading, (it * 100).toInt()) } ?: t(R.string.update_loading_plain)
                is UpdatePhase.Ready -> t(R.string.update_ready)
                is UpdatePhase.NeedsPermission -> t(R.string.update_permission)
                is UpdatePhase.Failed -> t(R.string.update_failed, phase.message)
            }
            Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = if (phase is UpdatePhase.Failed) scheme.error else scheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            if (phase is UpdatePhase.Loading) {
                val p = AppVersions.progress(phase.received, phase.total)
                val percent = ((p ?: 0f) * 100).toInt()
                if (p != null) LinearProgressIndicator(
                    progress = { p }, trackColor = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).semantics { contentDescription = t(R.string.update_progress_cd, percent) }
                ) else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp), trackColor = MaterialTheme.colorScheme.primaryContainer)
                Box(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun UpdateButtons(phase: UpdatePhase, onUpdate: () -> Unit, onLater: (() -> Unit)?, modifier: Modifier) {
    if (phase is UpdatePhase.Loading) return
    val scheme = MaterialTheme.colorScheme
    val main = when (phase) {
        is UpdatePhase.Ready -> t(R.string.update_install)
        is UpdatePhase.NeedsPermission -> t(R.string.update_continue)
        is UpdatePhase.Failed -> t(R.string.update_retry)
        else -> t(R.string.update_now)
    }
    Row(modifier) {
        if (onLater != null && phase is UpdatePhase.Idle) TextAction(t(R.string.update_later), scheme.onSurfaceVariant, onLater)
        TextAction(main, scheme.primary, onUpdate)
    }
}

@Composable
private fun TextAction(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = color)
    }
}
