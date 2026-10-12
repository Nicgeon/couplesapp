package de.nicgeon.couplesapp.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import de.nicgeon.couplesapp.MainActivity
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.core.theme.CouplesBackground
import de.nicgeon.couplesapp.core.theme.CouplesOnBackground
import de.nicgeon.couplesapp.core.theme.MoodColors
import de.nicgeon.couplesapp.mood.MOOD_OPTIONS
import de.nicgeon.couplesapp.core.i18n.t

class MoodWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val session = SessionStore(context).load()
        val token = session.token

        var myMoodId: String? = null
        var partnerMoodId: String? = null
        var partnerLabel: String? = null

        if (token != null) {
            val apiClient = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL, refresher = { failed -> de.nicgeon.couplesapp.core.session.TokenRefresher.refresh(context, failed) })
            (apiClient.myMood(token) as? MoodStatus.Found)?.let { myMoodId = it.mood.mood }
            (apiClient.partnerMood(token) as? MoodStatus.Found)?.let { partnerMoodId = it.mood.mood }
            (apiClient.partnerStatus(token) as? PartnerStatus.Found)?.let {
                partnerLabel = it.partner.displayName ?: it.partner.email
            }
        }

        provideContent {
            WidgetContent(
                loggedIn = token != null,
                myMoodId = myMoodId,
                partnerLabel = partnerLabel,
                partnerMoodId = partnerMoodId
            )
        }
    }
}

/** Von Repositories nach jeder Mood-Änderung aufgerufen - Glance rendert das Widget sonst nur alle 30 Min. neu. */
suspend fun updateMoodWidget(context: Context) {
    MoodWidget().updateAll(context)
}

private fun labelFor(id: String?): String = MOOD_OPTIONS.firstOrNull { it.id == id }?.label ?: "–"

@Composable
private fun WidgetContent(loggedIn: Boolean, myMoodId: String?, partnerLabel: String?, partnerMoodId: String?) {
    val context = LocalContext.current

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(CouplesBackground)
            .padding(4.dp)
    ) {
        if (!loggedIn) {
            Text(
                t(R.string.widget_bitte_in_der_app_einloggen),
                style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 12.sp)
            )
            return@Column
        }

        // "Du"-Kachel öffnet die App direkt in der Mood-Auswahl statt die
        // Stimmung hier im Widget zu ändern - eine Zeile Widget-UI statt
        // eines zweiten, im Widget nachgebauten Auswahl-Grids.
        Row(modifier = GlanceModifier.fillMaxSize()) {
            MoodTile(
                label = t(R.string.common_du),
                moodId = myMoodId,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(
                        actionStartActivity(
                            Intent(context, MainActivity::class.java).apply {
                                action = MainActivity.ACTION_OPEN_MOOD_PICKER
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        )
                    )
            )
            Spacer(GlanceModifier.width(8.dp))
            MoodTile(label = partnerLabel ?: t(R.string.common_partner), moodId = partnerMoodId, modifier = GlanceModifier.defaultWeight())
        }
    }
}

/** Zeigt Name + eingefärbtes Lightbulb-Icon + Mood-Label - wie die Kacheln im Start-Tab der App. */
@Composable
private fun MoodTile(label: String, moodId: String?, modifier: GlanceModifier = GlanceModifier) {
    val moodColor = moodId?.let { MoodColors[it] } ?: Color.Gray
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(ColorProvider(moodColor.copy(alpha = 0.22f)))
            .cornerRadius(16.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            style = TextStyle(
                color = ColorProvider(CouplesOnBackground),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        )
        Spacer(GlanceModifier.height(2.dp))
        Image(
            provider = ImageProvider(R.drawable.ic_lightbulb),
            contentDescription = labelFor(moodId),
            colorFilter = ColorFilter.tint(ColorProvider(moodColor)),
            modifier = GlanceModifier.width(22.dp).height(22.dp)
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            labelFor(moodId),
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 11.sp, textAlign = TextAlign.Center)
        )
    }
}
