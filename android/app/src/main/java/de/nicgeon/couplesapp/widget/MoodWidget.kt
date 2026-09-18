package de.nicgeon.couplesapp.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.action.clickable
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.core.theme.CouplesBackground
import de.nicgeon.couplesapp.core.theme.CouplesOnBackground
import de.nicgeon.couplesapp.core.theme.CouplesSurface
import de.nicgeon.couplesapp.core.theme.MoodColors
import de.nicgeon.couplesapp.mood.MOOD_OPTIONS
import de.nicgeon.couplesapp.mood.MoodOption

class MoodWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val session = SessionStore(context).load()
        val token = session.token

        var myMoodId: String? = null
        var partnerMoodId: String? = null
        if (token != null) {
            val apiClient = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL)
            (apiClient.myMood(token) as? MoodStatus.Found)?.let { myMoodId = it.mood.mood }
            (apiClient.partnerMood(token) as? MoodStatus.Found)?.let { partnerMoodId = it.mood.mood }
        }

        provideContent {
            WidgetContent(loggedIn = token != null, myMoodId = myMoodId, partnerMoodId = partnerMoodId)
        }
    }
}

private fun labelFor(id: String?): String = MOOD_OPTIONS.firstOrNull { it.id == id }?.label ?: "–"

@Composable
private fun WidgetContent(loggedIn: Boolean, myMoodId: String?, partnerMoodId: String?) {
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

        Text(
            "Du: ${labelFor(myMoodId)} · Partner: ${labelFor(partnerMoodId)}",
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 12.sp)
        )
        Spacer(GlanceModifier.height(8.dp))

        MOOD_OPTIONS.chunked(3).forEach { rowOptions ->
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                rowOptions.forEachIndexed { index, option ->
                    MoodChip(option = option, selected = option.id == myMoodId)
                    if (index != rowOptions.lastIndex) {
                        Spacer(GlanceModifier.width(4.dp))
                    }
                }
            }
            Spacer(GlanceModifier.height(4.dp))
        }
    }
}

@Composable
private fun MoodChip(option: MoodOption, selected: Boolean) {
    val moodColor = MoodColors[option.id] ?: Color.Gray
    Box(
        modifier = GlanceModifier
            .background(if (selected) moodColor else CouplesSurface)
            .padding(6.dp)
            .clickable(actionRunCallback<SetMoodAction>(actionParametersOf(MOOD_ID_KEY to option.id))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            option.label,
            style = TextStyle(color = ColorProvider(CouplesOnBackground), fontSize = 11.sp)
        )
    }
}
