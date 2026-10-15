package com.couplesapp.push

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.slf4j.LoggerFactory
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.util.Base64
import java.util.Date

/** Ergebnis eines Zustellversuchs. */
sealed interface SendResult {
    object Delivered : SendResult
    /** Das Ziel gibt es nicht mehr (404/410, FCM "UNREGISTERED"): Zustellweg löschen */
    object Gone : SendResult
    /** Vorübergehend (Netz, 5xx, 429): später erneut versuchen */
    object Retry : SendResult
    /** Dauerhaft abgelehnt, aber das Ziel ist nicht „weg“ (z. B. Adresse verboten): nicht wiederholen */
    object Failed : SendResult
}

/** Ein Ziel, an das eine Meldung gesendet werden kann. */
data class PushTarget(val type: String, val target: String, val p256dh: String?, val auth: String?)

interface PushTransport {
    fun send(target: PushTarget, payload: String): SendResult
}

private val http: HttpClient = HttpClient.newBuilder()
    .followRedirects(HttpClient.Redirect.NEVER)
    .connectTimeout(Duration.ofSeconds(5))
    .build()

private fun statusToResult(status: Int): SendResult = when {
    status in 200..299 -> SendResult.Delivered
    status == 404 || status == 410 -> SendResult.Gone
    status == 429 || status >= 500 -> SendResult.Retry
    else -> SendResult.Failed
}

/** UnifiedPush: HTTP POST an die Endpoint-URL; mit Schlüsselsatz verschlüsselt (RFC 8291), sonst Klartext-JSON. */
class UnifiedPushTransport(private val check: (String) -> UrlGuard.Check = { UrlGuard.check(it) }) : PushTransport {
    private val log = LoggerFactory.getLogger(UnifiedPushTransport::class.java)

    override fun send(target: PushTarget, payload: String): SendResult {
        // Erneut prüfen: DNS kann sich seit der Registrierung geändert haben
        if (check(target.target) is UrlGuard.Check.Bad) return SendResult.Failed
        val builder = HttpRequest.newBuilder(URI(target.target)).timeout(Duration.ofSeconds(8)).header("TTL", "86400")
        val request = try {
            val p256dh = target.p256dh?.let { WebPushCrypto.decodeB64(it) }
            val auth = target.auth?.let { WebPushCrypto.decodeB64(it) }
            if (p256dh != null && auth != null) {
                val body = WebPushCrypto.encrypt(payload.toByteArray(), p256dh, auth)
                builder.header("Content-Encoding", "aes128gcm").header("Content-Type", "application/octet-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build()
            } else {
                builder.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(payload)).build()
            }
        } catch (e: Exception) {
            return SendResult.Failed
        }
        return try {
            // Antwortinhalt wird nie gelesen oder geloggt
            statusToResult(http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode())
        } catch (e: Exception) {
            log.debug("UnifiedPush-Zustellung fehlgeschlagen: {}", e.javaClass.simpleName)
            SendResult.Retry
        }
    }
}

/** FCM HTTP v1 mit Dienstkonto (OAuth2 per signiertem JWT). Nur aktiv, wenn FCM_SERVICE_ACCOUNT_FILE gesetzt und lesbar ist. */
class FcmTransport(private val projectId: String, private val clientEmail: String, private val privateKey: RSAPrivateKey, private val tokenUri: String) : PushTransport {
    private val log = LoggerFactory.getLogger(FcmTransport::class.java)
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var accessToken: String? = null
    @Volatile private var accessTokenExpiresAt = 0L

    private fun token(): String? {
        val now = System.currentTimeMillis()
        accessToken?.let { if (now < accessTokenExpiresAt - 60_000) return it }
        val assertion = JWT.create()
            .withIssuer(clientEmail).withClaim("scope", "https://www.googleapis.com/auth/firebase.messaging")
            .withAudience(tokenUri).withIssuedAt(Date(now)).withExpiresAt(Date(now + 3_600_000))
            .sign(Algorithm.RSA256(null, privateKey))
        val form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", "UTF-8") + "&assertion=" + URLEncoder.encode(assertion, "UTF-8")
        val response = http.send(
            HttpRequest.newBuilder(URI(tokenUri)).timeout(Duration.ofSeconds(8)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(),
            HttpResponse.BodyHandlers.ofString()
        )
        if (response.statusCode() != 200) {
            log.warn("FCM: Zugriffstoken nicht erhalten (HTTP {}). Dienstkonto-Datei und Systemzeit prüfen.", response.statusCode())
            return null
        }
        val obj = json.parseToJsonElement(response.body()).jsonObject
        accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull
        accessTokenExpiresAt = now + (obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3000L) * 1000
        return accessToken
    }

    override fun send(target: PushTarget, payload: String): SendResult {
        return try {
            val bearer = token() ?: return SendResult.Retry
            val data: JsonObject = json.parseToJsonElement(payload).jsonObject
            // FCM-Daten müssen Strings sein; reine Datennachricht, keine "notification"
            val message = buildJsonObject {
                put("message", buildJsonObject {
                    put("token", target.target)
                    put("data", JsonObject(data.mapValues { JsonPrimitive(it.value.jsonPrimitive.content) }))
                    put("android", buildJsonObject { put("priority", "high") })
                })
            }
            val response = http.send(
                HttpRequest.newBuilder(URI("https://fcm.googleapis.com/v1/projects/$projectId/messages:send"))
                    .timeout(Duration.ofSeconds(8)).header("Authorization", "Bearer $bearer").header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(message.toString())).build(),
                HttpResponse.BodyHandlers.ofString()
            )
            val status = response.statusCode()
            if (status == 401) accessToken = null // abgelaufen: beim nächsten Mal neu holen
            when {
                status in 200..299 -> SendResult.Delivered
                status == 404 || (status == 400 && response.body().contains("UNREGISTERED")) -> SendResult.Gone
                status == 401 || status == 429 || status >= 500 -> SendResult.Retry.also { log.warn("FCM: Zustellung vorläufig abgelehnt (HTTP {})", status) }
                else -> SendResult.Failed.also { log.warn("FCM: Zustellung abgelehnt (HTTP {}). Berechtigung des Dienstkontos (Firebase Cloud Messaging API) prüfen.", status) }
            }
        } catch (e: Exception) {
            log.warn("FCM-Zustellung fehlgeschlagen: {}", e.javaClass.simpleName)
            SendResult.Retry
        }
    }

    companion object {
        /** Liest das Dienstkonto aus [path]; null (mit Hinweis im Log), wenn nicht eingerichtet oder unlesbar. Nie den Schlüssel loggen. */
        fun fromFile(path: String?): FcmTransport? {
            val log = LoggerFactory.getLogger(FcmTransport::class.java)
            if (path.isNullOrBlank()) {
                log.info("FCM_SERVICE_ACCOUNT_FILE ist leer, FCM bleibt aus (nur UnifiedPush).")
                return null
            }
            return try {
                val obj = Json.parseToJsonElement(File(path).readText()).jsonObject
                val pem = obj.getValue("private_key").jsonPrimitive.content
                    .replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "").replace("\\s".toRegex(), "")
                val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem))) as RSAPrivateKey
                FcmTransport(
                    obj.getValue("project_id").jsonPrimitive.content,
                    obj.getValue("client_email").jsonPrimitive.content, key,
                    obj["token_uri"]?.jsonPrimitive?.contentOrNull ?: "https://oauth2.googleapis.com/token"
                ).also { log.info("FCM ist eingerichtet (Projekt {}).", it.projectId) }
            } catch (e: Exception) {
                // Häufigste Ursache: Datei gehört dem Host-Benutzer mit Modus 600, der Container (cap_drop: ALL) kann sie nicht lesen
                log.warn("FCM_SERVICE_ACCOUNT_FILE konnte nicht gelesen werden ({}). FCM bleibt aus. Existiert die Datei im Container und ist sie für ihn lesbar (chmod 644)?", e.javaClass.simpleName)
                null
            }
        }
    }
}
