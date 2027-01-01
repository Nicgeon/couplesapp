package de.nicgeon.couplesapp.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.core.ui.rememberResumes
import de.nicgeon.couplesapp.pairing.pairedOn
import de.nicgeon.couplesapp.push.PushBus
import de.nicgeon.couplesapp.push.PushEventType
import java.time.LocalDateTime

/**
 * Ob ein Wochenrückblick bereitliegt, den man noch nicht geöffnet hat. Die Uhrzeit wird beim Zurückkehren in die App und bei der Meldung am Sonntagabend
 * neu gelesen: Bei offener App zeigt Android keine Mitteilung, dann muss die Startseite ihn zeigen.
 */
@Composable
internal fun rememberReviewNew(viewModel: AppViewModel, partner: PartnerResponse?): Boolean {
    val resumes = rememberResumes()
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(resumes) { now = LocalDateTime.now() }
    LaunchedEffect(Unit) { PushBus.events.collect { if (it.type == PushEventType.WEEKLY_REVIEW) now = LocalDateTime.now() } }
    return ReviewTiming.isNew(now, viewModel.ui.reviewSeenWeek, partner?.pairedOn())
}
