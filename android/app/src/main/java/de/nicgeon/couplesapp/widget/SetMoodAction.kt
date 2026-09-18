package de.nicgeon.couplesapp.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore

val MOOD_ID_KEY = ActionParameters.Key<String>("mood_id")

/** Setzt die Stimmung direkt vom Widget aus, ohne die App zu öffnen. */
class SetMoodAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val moodId = parameters[MOOD_ID_KEY] ?: return
        val session = SessionStore(context).load()
        val token = session.token ?: return
        val apiClient = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL)
        apiClient.setMood(token, moodId)
        MoodWidget().updateAll(context)
    }
}
