package de.nicgeon.couplesapp.touch

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.HugState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Eine Berührung, die gerade bei mir ankommt. [id] zählt hoch, damit zwei gleiche hintereinander beide auslösen. */
data class IncomingTouch(val kind: String, val id: Long)

/**
 * Hält die Live-Verbindung für Berührungen offen, solange man angemeldet und verknüpft ist, und merkt sich, was gerade
 * auf dem Bildschirm sein soll (Kuss, Hinweis, Umarmung). Es werden nur Art und Zustand übertragen, nie Text.
 */
class TouchController(private val api: ApiClient, private val token: String) {
    var sheetOpen by mutableStateOf(false)
    var kiss by mutableStateOf<IncomingTouch?>(null)
    var banner by mutableStateOf<IncomingTouch?>(null)
    var hug by mutableStateOf(HugState())
    var hugOpen by mutableStateOf(false)
    var sentNote by mutableStateOf<String?>(null)
    /** Die erste Umarmungs-Meldung nach dem Verbinden ist da: erst dann weiß die App, ob eine Einladung offen ist. */
    var synced by mutableStateOf(false)
        private set
    /** Zählt hoch, wenn der Partner gerade eingeladen hat oder zu halten beginnt: die Oberfläche macht dann auf sich aufmerksam. */
    var attention by mutableStateOf(0L)
        private set
    /** Wird kurz vor dem Anzeigen einer Berührung gesetzt, damit die Oberfläche dazu vibrieren kann. */
    var lastKind by mutableStateOf<String?>(null)

    private val outbox = Channel<String>(Channel.CONFLATED)
    private var counter = 0L
    private var gotFirst = false
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun run() {
        var backoff = 1000L
        while (true) {
            try { api.connectTouchSocket(token, outbox) { handle(it) }; backoff = 1000L } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (e.message?.contains("401") == true) api.refreshToken(token)
            }
            gotFirst = false
            synced = false
            delay(backoff); backoff = (backoff * 2).coerceAtMost(8000L)
        }
    }

    fun sendHold(on: Boolean) { outbox.trySend(if (on) "hold" else "release") }

    /** Meldet dem Server, dass der Umarmungs-Bildschirm offen ist (auch ohne zu halten), damit der Partner sieht, dass man da ist. */
    fun sendHere() { outbox.trySend("here") }

    fun applyHug(h: HugState) { onHug(h) }

    private fun onHug(h: HugState) {
        val old = hug.state
        val oldPartnerHolding = hug.partnerHolding
        hug = h
        // Eine neue Einladung, die live ankommt, öffnet die Umarmung gleich; beim Verbinden bleibt es beim Hinweis am Knopf
        if (h.state == "invited" && old == "none" && gotFirst) { hugOpen = true; attention++ }
        // Der Partner fängt an zu halten und wartet: auch dann gleich öffnen (und aufmerksam machen), nicht nur beim ersten Einladen
        else if (h.state == "invited" && h.partnerHolding && !oldPartnerHolding && gotFirst) { hugOpen = true; attention++ }
        if (h.state == "done") hugOpen = true
        if (h.state == "none" && old != "done") hugOpen = false
    }

    private fun handle(text: String) {
        val o = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        when (o["type"]?.jsonPrimitive?.contentOrNull) {
            "touch" -> {
                val kind = o["kind"]?.jsonPrimitive?.contentOrNull ?: return
                val ev = IncomingTouch(kind, ++counter)
                lastKind = kind
                if (kind == "kiss") kiss = ev else banner = ev
            }
            "hug" -> {
                val h = HugState(
                    state = o["state"]?.jsonPrimitive?.contentOrNull ?: "none",
                    meHolding = o["meHolding"]?.jsonPrimitive?.boolean ?: false,
                    partnerHolding = o["partnerHolding"]?.jsonPrimitive?.boolean ?: false,
                    bothMs = o["bothMs"]?.jsonPrimitive?.long ?: 0L,
                    expiresInSec = o["expiresInSec"]?.jsonPrimitive?.long ?: 0L,
                    partnerHere = o["partnerHere"]?.jsonPrimitive?.boolean ?: false
                )
                onHug(h)
                gotFirst = true
                synced = true
            }
        }
    }
}

val LocalTouchController = staticCompositionLocalOf<TouchController?> { null }

/** Kurze Vibrationsmuster; ohne Vibrationsmotor oder Berechtigung passiert einfach nichts. */
object Haptics {
    @Suppress("DEPRECATION")
    private fun vibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        else context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    fun pattern(context: Context, timings: LongArray, repeat: Int = -1) {
        runCatching { vibrator(context)?.vibrate(VibrationEffect.createWaveform(timings, repeat)) }
    }

    fun cancel(context: Context) { runCatching { vibrator(context)?.cancel() } }

    fun kiss(context: Context) = pattern(context, longArrayOf(0, 40, 80, 40))
    fun nudge(context: Context) = pattern(context, longArrayOf(0, 70, 90, 70))
    fun think(context: Context) = pattern(context, longArrayOf(0, 25))
    fun heartbeat(context: Context) = pattern(context, longArrayOf(0, 60, 140, 60, 700), 0)
    fun done(context: Context) = pattern(context, longArrayOf(0, 120, 100, 200))
    /** Zwei Herzschläge, die deutlich spürbar sind: der Partner wartet auf dich (ohne Blinken, nur Vibration). */
    fun call(context: Context) = pattern(context, longArrayOf(0, 90, 130, 90, 600, 90, 130, 90))
}
