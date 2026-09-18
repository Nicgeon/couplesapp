package de.nicgeon.couplesapp.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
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
import de.nicgeon.couplesapp.mood.MoodOption

class MoodWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val session = SessionStore(context).load()
        val token = session.token

        var myMoodId: String? = null
        var partnerMoodId: String? = null
        var partnerLabel: String? = null

        if (token != null) {
            val apiClient = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL)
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

private fun labelFor(id: String?): String = MOOD_OPTIONS.firstOrNull { it.id == id }?.label ?: "–"

@Composable
private fun WidgetContent(loggedIn: Boolean, myMoodId: String?, partnerLabel: String?, partnerMoodId: String?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(CouplesBackground)
            .padding(12.dp)
    ) {
        Text(
            "Eure Stimmung",
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        )
        Spacer(GlanceModifier.height(8.dp))

        if (!loggedIn) {
            Text(
                "Bitte in der App einloggen",
                style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 12.sp)
            )
            return@Column
        }

        // Du/Partner-Kacheln wie im Start-Tab der App: Icon + Name, per
        // Mood-Farbe eingefärbt statt nur Text.
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            MoodTile(label = "Du", moodId = myMoodId, modifier = GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(8.dp))
            MoodTile(label = partnerLabel ?: "Partner", moodId = partnerMoodId, modifier = GlanceModifier.defaultWeight())
        }

        Spacer(GlanceModifier.height(12.dp))
        Text(
            "Stimmung ändern",
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        )
        Spacer(GlanceModifier.height(6.dp))

        MOOD_OPTIONS.chunked(3).forEach { rowOptions ->
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                rowOptions.forEachIndexed { index, option ->
                    MoodOptionCell(
                        option = option,
                        selected = option.id == myMoodId,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (index != rowOptions.lastIndex) {
                        Spacer(GlanceModifier.width(4.dp))
                    }
                }
            }
            Spacer(GlanceModifier.height(4.dp))
        }
    }
}

/** Zeigt Name + eingefärbtes Lightbulb-Icon + Mood-Label - wie die Kacheln im Start-Tab der App. */
@Composable
private fun MoodTile(label: String, moodId: String?, modifier: GlanceModifier = GlanceModifier) {
    val moodColor = moodId?.let { MoodColors[it] } ?: Color.Gray
    Column(
        modifier = modifier
            .background(ColorProvider(moodColor.copy(alpha = 0.22f)))
            .cornerRadius(16.dp)
            .padding(10.dp),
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
        Spacer(GlanceModifier.height(4.dp))
        Image(
            provider = ImageProvider(R.drawable.ic_lightbulb),
            contentDescription = labelFor(moodId),
            colorFilter = ColorFilter.tint(ColorProvider(moodColor)),
            modifier = GlanceModifier.width(28.dp).height(28.dp)
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            labelFor(moodId),
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 11.sp, textAlign = TextAlign.Center)
        )
    }
}

@Composable
private fun MoodOptionCell(option: MoodOption, selected: Boolean, modifier: GlanceModifier) {
    val moodColor = MoodColors[option.id] ?: Color.Gray
    Column(
        modifier = modifier
            .background(ColorProvider(moodColor.copy(alpha = if (selected) 0.55f else 0.18f)))
            .cornerRadius(12.dp)
            .padding(6.dp)
            .clickable(actionRunCallback<SetMoodAction>(actionParametersOf(MOOD_ID_KEY to option.id))),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_lightbulb),
            contentDescription = option.label,
            colorFilter = ColorFilter.tint(ColorProvider(moodColor)),
            modifier = GlanceModifier.width(20.dp).height(20.dp)
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            option.label,
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 10.sp, textAlign = TextAlign.Center)
        )
    }
}
