package de.nicgeon.couplesapp.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Grundlage aller Widget-Empfänger: hält den Datenstand frisch, solange es Widgets gibt, und räumt den Hintergrundjob weg, wenn das letzte verschwindet. */
abstract class CouplesWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefresh.ensureScheduled(context)
        WidgetRefresh.request(context, delaySeconds = 0)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefresh.ensureScheduled(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetRefresh.ensureScheduled(context)
    }
}

class MoodWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MoodWidget() }
class StreakWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = StreakWidget() }
class PetWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = PetWidget() }
class CountdownWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CountdownWidget() }
class QuestionWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = QuestionWidget() }
class TouchWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TouchWidget() }
class PointsWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = PointsWidget() }
class RoomWidgetReceiver : CouplesWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = RoomWidget() }
