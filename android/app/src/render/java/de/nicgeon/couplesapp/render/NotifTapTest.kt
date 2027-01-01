package de.nicgeon.couplesapp.render

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Looper
import androidx.compose.runtime.MutableState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.sun.net.httpserver.HttpServer
import de.nicgeon.couplesapp.MainActivity
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.notify.NotifChannel
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushEventType
import de.nicgeon.couplesapp.push.PushHandler
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/**
 * Eine Mitteilung antippen, während die App im Hintergrund offen ist: echte Activity, echte Mitteilung, und der Intent, den Android beim Tippen
 * zustellt. Dahinter ein kleiner Server, der nur die Verknüpfung und die Offline-Einladung kennt.
 */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], qualifiers = "w390dp-h768dp-xhdpi")
class NotifTapTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)
    @Volatile private var invited = false
    @Volatile private var asked = 0
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = Executors.newCachedThreadPool()
        createContext("/") { x ->
            val body = when (x.requestURI.path) {
                "/pairing/me" -> """{"partnerId":"p","email":"ben@test.invalid","displayName":"Ben","pairedAt":"2026-01-10T10:00:00Z"}"""
                "/offline" -> if (invited.also { asked++ }) """{"invite":{"id":"i","minutes":60,"mine":false,"expiresAt":"${java.time.Instant.now().plusSeconds(3000)}"}}""" else "{}"
                else -> null
            }?.toByteArray()
            x.responseHeaders.add("Content-Type", "application/json")
            x.sendResponseHeaders(if (body == null) 500 else 200, body?.size?.toLong() ?: -1); x.responseBody.use { if (body != null) it.write(body) }
        }
        start()
    }
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before fun start() {
        AppLocale.setLanguage(app, "de")
        // Ohne den Initializer aus dem Manifest, den Robolectric nicht startet
        runCatching { WorkManager.initialize(app, Configuration.Builder().build()) }
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        lateinit var vm: AppViewModel
        scenario.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
        // Erst wenn die gespeicherte (leere) Sitzung geladen ist, sonst überschreibt sie die Anmeldung des Tests
        await { !vm.isRestoringSession }
        scenario.onActivity {
            set(vm, "serverUrl", "http://127.0.0.1:${server.address.port}"); set(vm, "petOnboardingShown", true); set(vm, "navHintSeen", true); set(vm, "token", "t")
        }
        waitFor("Ihr zwei")
        // Der erste Abruf ist durch, ohne Einladung: Was danach kommt, weiß die Startseite nur über einen neuen
        await { asked > 0 }
    }

    @After fun close() { scenario.close(); server.stop(0) }

    @Suppress("UNCHECKED_CAST")
    private fun set(vm: AppViewModel, name: String, value: Any) =
        (AppViewModel::class.java.getDeclaredField("$name\$delegate").apply { isAccessible = true }.get(vm) as MutableState<Any?>).let { it.value = value }

    /** Arbeitet beim Warten auch ab, was Hintergrundarbeiten dem Hauptthread geschickt haben (die Startseite läuft noch nicht oder steht gerade still). */
    private fun await(condition: () -> Boolean) = rule.waitUntil(20_000) { shadowOf(Looper.getMainLooper()).idle(); condition() }

    private fun waitFor(text: String) {
        fun shown() = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        runCatching { await { shown() } }
        assertTrue("„$text“ fehlt, zu sehen ist: " + rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .map { n -> n.config[SemanticsProperties.Text].joinToString() }, shown())
    }

    private fun push(type: PushEventType, action: String? = null, kind: String? = null) =
        runBlocking { PushHandler.handle(app, PushEvent(type, null, null, action, kind, name = "Ben")) }

    /** Android holt die Activity nach vorn und stellt ihr den Intent der Meldung zu. */
    private fun tap(intent: PendingIntent) {
        val saved: Intent = shadowOf(intent).savedIntent
        scenario.onActivity { a -> MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java).apply { isAccessible = true }.invoke(a, saved) }
        scenario.moveToState(Lifecycle.State.RESUMED)
    }

    private fun background() { scenario.moveToState(Lifecycle.State.CREATED) }

    @Test fun `die einzelne Meldung oeffnet die Offline-Seite`() {
        background(); invited = true
        push(PushEventType.OFFLINE, "invite")
        tap(manager.activeNotifications.single().notification.contentIntent)
        waitFor("Zusammen offline")
    }

    @Test fun `auch das Buendel mit einer Beruehrung davor oeffnet die Offline-Seite`() {
        background(); invited = true
        push(PushEventType.TOUCH, kind = "kiss")
        Thread.sleep(20)
        push(PushEventType.OFFLINE, "invite")
        val summary = manager.activeNotifications.single { it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }
        assertEquals(NotifChannel.TOUCH.id, summary.notification.channelId)
        tap(summary.notification.contentIntent)
        waitFor("Zusammen offline")
    }

    @Test fun `ohne Meldung steht die Frage nach dem Zurueckkehren auf der Startseite`() {
        background(); invited = true
        scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("Bin dabei")
    }
}
