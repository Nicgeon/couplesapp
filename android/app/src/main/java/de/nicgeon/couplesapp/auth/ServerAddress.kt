package de.nicgeon.couplesapp.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.net.URI

/**
 * Die Adresse des Servers beim ersten Start (Entwurf „Server beim ersten Start“): Eingabe aufbereiten, Ergebnis der Prüfung, Anzeige.
 * Rein und getestet (`ServerAddressTest`); die Prüfung selbst macht `ApiClient.checkServer`.
 */
object ServerAddress {
    /** Ergebnis der Prüfung: erreichbar und ein CouplesApp-Server, keine Verbindung, etwas anderes antwortet, nur https erlaubt, keine Adresse. */
    enum class Check { OK, OFFLINE, NOT_COUPLES, HTTPS_ONLY, INVALID }

    /** Wo die Anleitung zum Einrichten eines Servers steht. */
    const val HOSTING_GUIDE = "https://github.com/Nicgeon/couplesapp#tutorial-f%C3%BCr-hostende"

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Aus der Eingabe eine Adresse machen: Leerraum und Schrägstriche am Ende fallen weg, ohne Schema kommt `https://` davor. Null, wenn daraus keine
     * Adresse mit Host wird (Leerzeichen mittendrin, anderes Schema, nur „https://“). Ob http erlaubt ist, entscheidet [check].
     */
    fun normalize(input: String): String? {
        val raw = input.trim()
        // nur ein Schema („https://“) ist noch keine Adresse
        if (raw.endsWith("://") || raw.endsWith(":")) return null
        val s = raw.trimEnd('/')
        if (s.isEmpty() || s.any { it.isWhitespace() }) return null
        val withScheme = if ("://" in s) s else "https://$s"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("https", "http") || uri.host.isNullOrBlank()) return null
        if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) return null
        return withScheme
    }

    /** Ob die App `https://` selbst ergänzen wird (Hinweis unter dem Feld, solange getippt wird). */
    fun addsScheme(input: String): Boolean = input.isNotBlank() && "://" !in input

    /** Der Host für „Verbunden mit …“ (mit Port, wenn einer angegeben ist), sonst die Adresse selbst. */
    fun hostOf(url: String): String = runCatching {
        val uri = URI(url)
        val host = uri.host ?: return url
        if (uri.port > 0) "$host:${uri.port}" else host
    }.getOrDefault(url)

    /** Vorab-Prüfung ohne Netz: [INVALID][Check.INVALID] ohne Adresse, [HTTPS_ONLY][Check.HTTPS_ONLY] für http außerhalb des Debug-Builds; sonst null. */
    fun precheck(normalized: String?, httpAllowed: Boolean): Check? = when {
        normalized == null -> Check.INVALID
        normalized.startsWith("http://", ignoreCase = true) && !httpAllowed -> Check.HTTPS_ONLY
        else -> null
    }

    /**
     * Ob die Antwort auf `GET /ping` von einem CouplesApp-Server stammt: seit v1.0.0 mit `"service":"couplesapp"`, ältere Server erkennt man an
     * ihrem Satz. Alles andere (eine Webseite, ein anderer Dienst) ist es nicht.
     */
    fun isCouplesPing(body: String): Boolean {
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return false
        fun field(name: String) = (obj[name] as? JsonPrimitive)?.contentOrNull
        if (field("status") != "ok") return false
        return field("service") == "couplesapp" || field("message")?.contains("Couples-App") == true
    }
}
