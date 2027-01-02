package de.nicgeon.couplesapp.render

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.notify.NotifArea
import de.nicgeon.couplesapp.notify.NotifPrefs
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import de.nicgeon.couplesapp.offline.OfflineQuiet
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushEventType
import de.nicgeon.couplesapp.push.PushHandler
import de.nicgeon.couplesapp.widget.WidgetTarget
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant

/** Die laufende Mitteilung von „Zusammen offline“ an der echten Mitteilungsleiste: da, solange die Zeit läuft, sonst nie. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineNotifTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val end = Instant.ofEpochSecond(Instant.now().epochSecond + 3_600)

    @Before fun start() {
        AppLocale.setLanguage(app, "de")
        runCatching { WorkManager.initialize(app, Configuration.Builder().build()) }
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        runBlocking { NotifStore(app).savePrefs(NotifPrefs()) }
    }

    @After fun clean() { OfflineQuiet.clear(app); manager.cancelAll() }

    private fun running(): Notification? = manager.activeNotifications.firstOrNull { it.notification.flags and Notification.FLAG_ONGOING_EVENT != 0 }?.notification

    private fun push(action: String) = runBlocking {
        PushHandler.handle(app, PushEvent(PushEventType.OFFLINE, null, null, action, null, name = "Ben", minutes = 60, ends = end.epochSecond))
    }

    @Test fun `die Zusage zeigt Kerze und Restzeit, ohne Ton und ohne Buendel`() {
        push("start")
        val n = running()!!
        assertEquals("Ihr seid offline", n.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(R.drawable.ic_stat_candle, n.smallIcon.resId)
        assertEquals(end.toEpochMilli(), n.`when`)
        assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertTrue("räumt sich selbst weg", n.timeoutAfter in 3_500_000L..3_600_000L)
        assertEquals("ein Tipp lässt sie stehen", 0, n.flags and Notification.FLAG_AUTO_CANCEL)
        assertEquals("still", Notification.GROUP_ALERT_SUMMARY, n.groupAlertBehavior)
        assertEquals(WidgetTarget.OFFLINE, shadowOf(n.contentIntent).savedIntent.extras!!.let { b -> b.keySet().firstNotNullOfOrNull { k -> b.getString(k)?.takeIf { it == WidgetTarget.OFFLINE } } })
        // „Ben ist dabei“ steht daneben, ohne dass daraus ein Bündel wird; gesperrt verrät sie nichts
        assertEquals(2, manager.activeNotifications.size)
        assertEquals("Zeit zusammen offline", n.publicVersion.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test fun `am Ende, beim frueheren Ende und beim Abmelden ist sie weg`() {
        push("start"); push("ended")
        assertNull(running())
        push("start"); assertNotNull(running())
        OfflineQuiet.clear(app); assertNull(running())
        push("start"); assertNotNull(running())
        // Was der Arbeiter am planmäßigen Ende tut
        OfflineQuiet.finish(app); OfflineQuiet.postEnd(app, 60, early = false)
        assertNull(running())
        assertTrue("die Mitteilung am Ende bleibt", manager.activeNotifications.any { it.notification.extras.getString(Notification.EXTRA_TITLE) == "60 Minuten zusammen offline" })
    }

    @Test fun `weggewischt kommt sie mit dem naechsten Stand wieder, nach der Zeit nicht`() {
        OfflineQuiet.start(app, end, 60); runBlocking { OfflineQuiet.showRunning(app) }
        manager.cancelAll()
        OfflineQuiet.start(app, end, 60); runBlocking { OfflineQuiet.showRunning(app) }
        assertNotNull(running())
        runBlocking { OfflineQuiet.showRunning(app, end.plusSeconds(1)) }
        assertNull(running())
    }

    @Test fun `mit ausgeschaltetem Schalter gibt es sie nicht, die Ruhe gilt trotzdem`() {
        runBlocking { NotifStore(app).savePrefs(NotifPrefs(offline = false)) }
        push("start")
        assertNull(running()); assertTrue(OfflineQuiet.holds(app))
        Notifier.post(app, NotifArea.TOUCH, 1, "Kuss", "")
        assertFalse(manager.activeNotifications.any { it.id == 1 })
    }
}
