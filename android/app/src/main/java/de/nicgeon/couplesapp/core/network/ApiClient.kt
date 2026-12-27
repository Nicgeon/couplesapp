package de.nicgeon.couplesapp.core.network

import de.nicgeon.couplesapp.points.ItemBuyRequest
import de.nicgeon.couplesapp.points.LookRequest
import de.nicgeon.couplesapp.points.FulfillRequest
import de.nicgeon.couplesapp.points.PointsOverview
import de.nicgeon.couplesapp.points.PointsSummary
import de.nicgeon.couplesapp.points.ShopOverview
import de.nicgeon.couplesapp.points.WishRequest
import de.nicgeon.couplesapp.points.WishesOverview
import io.ktor.client.plugins.timeout
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.put
import io.ktor.client.plugins.plugin
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.preparePost
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.client.plugins.retry
import io.ktor.utils.io.readAvailable
import io.ktor.client.plugins.timeout
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

sealed class PartnerStatus {
    object Loading : PartnerStatus()
    object None : PartnerStatus()
    data class Found(val partner: PartnerResponse) : PartnerStatus()
    data class Error(val message: String) : PartnerStatus()
}

sealed class MoodStatus {
    object Loading : MoodStatus()
    object NotSet : MoodStatus()
    data class Found(val mood: MoodResponse) : MoodStatus()
    data class Error(val message: String) : MoodStatus()
}

sealed class BonBonAssertionResult {
    data class Ok(val data: BonBonAssertionResponse) : BonBonAssertionResult()
    object NoPartner : BonBonAssertionResult()      // 400: kein verknüpfter Partner
    object NotConfigured : BonBonAssertionResult()  // 404: auf diesem Server nicht eingerichtet (oder älteres Backend)
    data class Error(val message: String) : BonBonAssertionResult()
}

/**
 * Kapselt alle Aufrufe zum Backend an einem Ort.
 * baseUrl z.B. "https://couples.example.org" (Release-Builds sprechen nur https).
 *
 * @param onUnauthorized wird aufgerufen, wenn der Server einen Request mit
 * 401 beantwortet (Token abgelaufen/ungültig) - unabhängig davon, welcher der
 * Aufrufe unten das ausgelöst hat. So landet man nie in einem Zustand, in dem
 * die App weiter "eingeloggt" aussieht, aber jeder Request fehlschlägt.
 */
/** Der Server hat eine Aktion am Haustier abgelehnt: [code] ist PET_BUSY, PET_COOLDOWN oder PET_AWAY, [retryAt] der Zeitpunkt, ab dem es wieder geht. */
class PetActionException(val status: Int, val code: String?, val retryAt: String?, message: String?) : Exception(message)

/** Der Server hat den Export abgelehnt oder er ist abgebrochen; [kind] sagt, was die Oberfläche zeigen soll, [retryAfterSec] gilt bei [Kind.TOO_SOON]. */
class ExportException(val kind: Kind, val retryAfterSec: Long = 0, message: String? = null) : Exception(message) {
    enum class Kind { WRONG_PASSWORD, TOO_SOON, BUSY, FAILED }
}

/** Ergebnis einer Token-Erneuerung: [Rejected] = der Server kennt die Sitzung nicht mehr (abmelden), [Failed] = nur kein Netz o. Ä. */
sealed interface RefreshResult {
    data class Ok(val auth: AuthResponse) : RefreshResult
    data object Rejected : RefreshResult
    data object Failed : RefreshResult
}

/**
 * [refresher] liefert nach einem 401 ein neues Zugriffs-Token (oder null); dann wird die Anfrage einmal mit dem neuen Token
 * wiederholt. Ohne [refresher] meldet ein 401 über [onUnauthorized] ab.
 */
class ApiClient(
    private val baseUrl: String,
    private val onUnauthorized: () -> Unit = {},
    private val refresher: (suspend (failedToken: String) -> String?)? = null
) {

    private val client = HttpClient(OkHttp) {
        expectSuccess = true
        defaultRequest { header("Accept-Language", de.nicgeon.couplesapp.core.i18n.AppLocale.language()) }

        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }

        install(WebSockets)

        // Ladeoptimierung für schlechte Verbindungen: vorher gab es gar
        // kein Timeout, eine tote Verbindung konnte einen Call unbegrenzt
        // hängen lassen. socketTimeout bewusst großzügig (30s), damit die
        // dauerhaft offene Mood-WebSocket-Verbindung nicht an den Server-
        // seitigen Pings (alle 15s, siehe Application.kt) vorbeigekickt wird.
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 30_000
        }

        install(HttpRequestRetry) {
            maxRetries = 2
            // Nur wiederholen, was sich gefahrlos wiederholen lässt (siehe RetryPolicy): Eine Buchung, ein Kauf oder ein Foto darf nicht doppelt ankommen,
            // nur weil die Antwort verloren ging
            retryIf { request, response -> RetryPolicy.retryStatus(request.method, response.status.value) }
            retryOnExceptionIf { request, cause -> RetryPolicy.retryException(request.method, cause) }
            exponentialDelay()
        }

        HttpResponseValidator {
            validateResponse { response ->
                if (response.status == HttpStatusCode.Unauthorized && refresher == null) {
                    onUnauthorized()
                }
            }
        }
    }.also { http ->
        // Läuft das Zugriffs-Token ab (401), ein neues holen und die Anfrage einmal wiederholen
        if (refresher != null) {
            http.plugin(io.ktor.client.plugins.HttpSend).intercept { request ->
                val first = execute(request)
                val used = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")
                if (first.response.status != HttpStatusCode.Unauthorized || used == null) return@intercept first
                val fresh = refresher.invoke(used) ?: return@intercept first
                request.headers.remove(HttpHeaders.Authorization)
                request.headers.append(HttpHeaders.Authorization, "Bearer $fresh")
                execute(request)
            }
        }
    }

    /** Gibt Verbindungen und Threads frei; nötig für kurzlebige Clients (Hintergrund-Worker, Widget). */
    fun close() = client.close()

    private val moodJson = Json { ignoreUnknownKeys = true }
    private val petJson = Json { ignoreUnknownKeys = true }

    // http(s):// → ws(s):// für die WebSocket-Verbindung.
    private val wsBaseUrl = baseUrl.replaceFirst(Regex("^http"), "ws")

    // --- Auth ---

    suspend fun register(email: String, password: String): Result<AuthResponse> = runCatching {
        client.post("$baseUrl/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(RegisterRequest(email, password, deviceName = deviceName()))
        }.body()
    }

    suspend fun login(email: String, password: String): Result<AuthResponse> = runCatching {
        client.post("$baseUrl/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(email, password, deviceName = deviceName()))
        }.body()
    }

    /** Nach einem abgelehnten WebSocket-Aufbau (abgelaufenes Token): neues Token holen. Das Ergebnis erreicht die Oberfläche über den TokenRefresher. */
    suspend fun refreshToken(failedToken: String): String? = refresher?.invoke(failedToken)

    private fun deviceName(): String = listOfNotNull(android.os.Build.MANUFACTURER, android.os.Build.MODEL).filter { it.isNotBlank() }.joinToString(" ").take(100)

    /** Erneuerung mit dem Refresh-Token. Ohne Result-Wrapper: [RefreshResult.Rejected] nur bei 401/403 vom Server. */
    suspend fun refreshSession(refreshToken: String): RefreshResult = sessionCall {
        client.post("$baseUrl/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(refreshToken))
            expectSuccess = false
        }
    }

    /** Altes Token (ohne Sitzung) auf eine Sitzung mit Refresh-Token umstellen. */
    suspend fun upgradeSession(token: String): RefreshResult = sessionCall {
        client.post("$baseUrl/auth/upgrade") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(DeviceBody(deviceName()))
            expectSuccess = false
        }
    }

    private suspend fun sessionCall(request: suspend () -> io.ktor.client.statement.HttpResponse): RefreshResult = try {
        val response = request()
        when {
            response.status.isSuccess() -> RefreshResult.Ok(response.body())
            response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden -> RefreshResult.Rejected
            else -> RefreshResult.Failed
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        RefreshResult.Failed
    }

    suspend fun logout(token: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/auth/logout") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun logoutAll(token: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/auth/logout-all") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun sessions(token: String): Result<List<SessionDto>> = runCatching {
        client.get("$baseUrl/account/sessions") { header(HttpHeaders.Authorization, "Bearer $token") }.body<SessionsDto>().sessions
    }

    suspend fun revokeSession(token: String, id: String): Result<StatusResponse> = runCatching {
        client.delete("$baseUrl/account/sessions/$id") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun forgotPassword(email: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/auth/forgot-password") {
            contentType(ContentType.Application.Json)
            setBody(ForgotPasswordRequest(email))
        }.body()
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/auth/reset-password") {
            contentType(ContentType.Application.Json)
            setBody(ResetPasswordRequest(email, code, newPassword))
        }.body()
    }

    suspend fun me(token: String): Result<MeResponse> = runCatching {
        client.get("$baseUrl/me") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    // --- Pairing ---

    suspend fun invite(token: String): Result<InviteCodeResponse> = runCatching {
        client.post("$baseUrl/pairing/invite") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun join(token: String, code: String): Result<PartnerResponse> = runCatching {
        client.post("$baseUrl/pairing/join") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(JoinRequest(code))
        }.body()
    }

    suspend fun updateAnniversary(token: String, date: String): Result<PartnerResponse> = runCatching {
        client.patch("$baseUrl/pairing/anniversary") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(UpdateAnniversaryRequest(date))
        }.body()
    }

    suspend fun setNickname(token: String, nickname: String?): Result<PartnerResponse> = runCatching {
        client.put("$baseUrl/pairing/nickname") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(SetNicknameRequest(nickname))
        }.body()
    }

    /** Die Sprache des Paars für Spiele mit Wörtern setzen („de“ oder „en“), null nimmt sie zurück. Beide dürfen das, ohne Freigabe. */
    suspend fun setGameLanguage(token: String, language: String?): Result<PartnerResponse> = runCatching {
        client.put("$baseUrl/pairing/language") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            // Ohne Wert (null, dann fehlt das Feld) nimmt der Server die Vorgabe zurück
            setBody(SetGameLanguageRequest(language))
        }.body()
    }

    suspend fun unpair(token: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/pairing/unpair") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun partnerStatus(token: String): PartnerStatus {
        return try {
            val partner: PartnerResponse = client.get("$baseUrl/pairing/me") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }.body()
            PartnerStatus.Found(partner)
        } catch (e: ClientRequestException) {
            // Nur die JSON-Antwort des Servers heißt „kein Partner“. Ein 404 des Proxys davor (während der Server neu startet) ist ein Fehler, sonst räumte
            // die App dabei den Zwischenspeicher eines bestehenden Paars weg
            if (e.response.status == HttpStatusCode.NotFound && e.response.contentType()?.match(ContentType.Application.Json) == true) {
                PartnerStatus.None
            } else {
                PartnerStatus.Error(e.message ?: t(R.string.core_unbekannter_fehler))
            }
        } catch (e: Exception) {
            PartnerStatus.Error(e.message ?: t(R.string.core_unbekannter_fehler))
        }
    }

    // --- Mood ---

    suspend fun setMood(token: String, mood: String): Result<MoodResponse> = runCatching {
        client.post("$baseUrl/mood") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(SetMoodRequest(mood))
        }.body()
    }

    suspend fun myMood(token: String): MoodStatus {
        return try {
            val mood: MoodResponse = client.get("$baseUrl/mood/me") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }.body()
            MoodStatus.Found(mood)
        } catch (e: ClientRequestException) {
            if (e.response.status == HttpStatusCode.NotFound) {
                MoodStatus.NotSet
            } else {
                MoodStatus.Error(e.message ?: t(R.string.core_unbekannter_fehler))
            }
        } catch (e: Exception) {
            MoodStatus.Error(e.message ?: t(R.string.core_unbekannter_fehler))
        }
    }

    suspend fun partnerMood(token: String): MoodStatus {
        return try {
            val mood: MoodResponse = client.get("$baseUrl/mood/partner") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }.body()
            MoodStatus.Found(mood)
        } catch (e: ClientRequestException) {
            if (e.response.status == HttpStatusCode.NotFound) {
                MoodStatus.NotSet
            } else {
                MoodStatus.Error(e.message ?: t(R.string.core_unbekannter_fehler))
            }
        } catch (e: Exception) {
            MoodStatus.Error(e.message ?: t(R.string.core_unbekannter_fehler))
        }
    }

    suspend fun connectMoodSocket(token: String, onMoodUpdate: (MoodResponse) -> Unit) {
        client.webSocket(
            urlString = "$wsBaseUrl/ws/mood",
            request = {
                header(HttpHeaders.Authorization, "Bearer $token")
                // Die dauerhaft offene Session darf nicht vom globalen
                // Request-Timeout oben erfasst werden - das ist nur für
                // normale REST-Calls gedacht.
                timeout { requestTimeoutMillis = null }
            }
        ) {
            for (frame in incoming) {
                if (frame is Frame.Text) {
                    runCatching { moodJson.decodeFromString<MoodResponse>(frame.readText()) }
                        .onSuccess { onMoodUpdate(it) }
                }
            }
        }
    }

    // --- Account ---

    suspend fun streak(token: String): Result<StreakResponse> = runCatching {
        client.get("$baseUrl/streak") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun account(token: String): Result<AccountResponse> = runCatching {
        client.get("$baseUrl/account") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun updateProfile(
        token: String,
        displayName: String? = null,
        notificationsEnabled: Boolean? = null
    ): Result<AccountResponse> = runCatching {
        client.patch("$baseUrl/account/profile") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(UpdateProfileRequest(displayName, notificationsEnabled))
        }.body()
    }

    suspend fun changePassword(
        token: String,
        currentPassword: String,
        newPassword: String
    ): Result<StatusResponse> = runCatching {
        client.patch("$baseUrl/account/password") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(currentPassword, newPassword))
        }.body()
    }

    /** Konto endgültig löschen; das Passwort bestätigt die Absicht. */
    suspend fun deleteAccount(token: String, password: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/account/delete") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(password))
        }.body()
    }

    /** Größe und Stand des nächsten Exports (für „Etwa 218 MB bei 48 Fotos“ und die Sperre von 24 Stunden). */
    suspend fun exportSummary(token: String): Result<ExportSummary> = runCatching {
        client.get("$baseUrl/account/export/summary") { auth(token) }.body()
    }

    // --- Pinnwand: Träume, Ziele, Jahresgespräch ---

    suspend fun dreams(token: String): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching { client.get("$baseUrl/dreams") { auth(token) }.body() }

    suspend fun addDream(token: String, body: de.nicgeon.couplesapp.dreams.DreamRequest): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching {
        client.post("$baseUrl/dreams") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun editDream(token: String, id: String, body: de.nicgeon.couplesapp.dreams.DreamRequest): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching {
        client.put("$baseUrl/dreams/$id") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun deleteDream(token: String, id: String): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching { client.delete("$baseUrl/dreams/$id") { auth(token) }.body() }

    /** Termin festlegen oder verschieben: der Server legt den Countdown an. */
    suspend fun planDream(token: String, id: String, date: String): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching {
        client.post("$baseUrl/dreams/$id/plan") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.dreams.DreamPlanRequest(date)) }.body()
    }

    suspend fun livedDream(token: String, id: String, date: String, photoId: String?): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching {
        client.post("$baseUrl/dreams/$id/lived") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.dreams.DreamLivedRequest(date, photoId)) }.body()
    }

    suspend fun reopenDream(token: String, id: String): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching { client.post("$baseUrl/dreams/$id/reopen") { auth(token) }.body() }

    suspend fun yearTalkDone(token: String): Result<de.nicgeon.couplesapp.dreams.DreamsOverview> = runCatching { client.post("$baseUrl/dreams/year/done") { auth(token) }.body() }

    // --- Abenteuer-Karten ---

    suspend fun adventures(token: String): Result<de.nicgeon.couplesapp.adventure.AdventuresOverview> = runCatching { client.get("$baseUrl/adventures") { auth(token) }.body() }

    suspend fun addAdventure(token: String, body: de.nicgeon.couplesapp.adventure.AdventureRequest): Result<de.nicgeon.couplesapp.adventure.AdventuresOverview> = runCatching {
        client.post("$baseUrl/adventures") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun editAdventure(token: String, id: String, body: de.nicgeon.couplesapp.adventure.AdventureRequest): Result<de.nicgeon.couplesapp.adventure.AdventuresOverview> = runCatching {
        client.put("$baseUrl/adventures/$id") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    /** Ein Schritt ohne Angaben: `propose`, `accept`, `drop`, `reopen`. */
    suspend fun adventureAction(token: String, id: String, action: String): Result<de.nicgeon.couplesapp.adventure.AdventuresOverview> = runCatching {
        client.post("$baseUrl/adventures/$id/$action") { auth(token) }.body()
    }

    /** Ein Schritt mit Tag: `plan` (Termin, der Server legt den Countdown an) oder `lived` (mit Foto). */
    suspend fun adventureDay(token: String, id: String, action: String, date: String, photoId: String? = null): Result<de.nicgeon.couplesapp.adventure.AdventuresOverview> = runCatching {
        client.post("$baseUrl/adventures/$id/$action") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.adventure.AdventureDateRequest(date, photoId)) }.body()
    }

    // --- Dankbarkeitsglas ---

    suspend fun thanks(token: String): Result<de.nicgeon.couplesapp.thanks.ThanksOverview> = runCatching { client.get("$baseUrl/thanks") { auth(token) }.body() }

    suspend fun writeThanks(token: String, text: String, color: String): Result<de.nicgeon.couplesapp.thanks.ThanksOverview> = runCatching {
        client.post("$baseUrl/thanks") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.thanks.ThanksRequest(text, color)) }.body()
    }

    /** Ein Schritt an einem Zettel an mich: `read` (auffalten, erst dann kommt der Text) oder `heart`. */
    suspend fun thanksAction(token: String, id: String, action: String): Result<de.nicgeon.couplesapp.thanks.ThanksOverview> = runCatching {
        client.post("$baseUrl/thanks/$id/$action") { auth(token) }.body()
    }

    /** Den eigenen Zettel zurücknehmen, solange er noch nicht aufgefaltet ist. */
    suspend fun withdrawThanks(token: String, id: String): Result<de.nicgeon.couplesapp.thanks.ThanksOverview> = runCatching {
        client.delete("$baseUrl/thanks/$id") { auth(token) }.body()
    }

    // --- Gute Nachrichten ---

    suspend fun goodNews(token: String): Result<de.nicgeon.couplesapp.goodnews.GoodNewsOverview> = runCatching { client.get("$baseUrl/goodnews") { auth(token) }.body() }

    /** Eine gute Nachricht teilen; [videoId] aus [uploadGoodNewsVideo], wenn eine Story dabei ist. */
    suspend fun shareGoodNews(token: String, text: String, mood: String?, videoId: String?): Result<de.nicgeon.couplesapp.goodnews.GoodNewsOverview> = runCatching {
        client.post("$baseUrl/goodnews") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.goodnews.GoodNewsRequest(text, mood, videoId)) }.body()
    }

    /** Lädt das verkleinerte Video (MP4) hoch; es wartet 30 Minuten auf die Nachricht. */
    suspend fun uploadGoodNewsVideo(token: String, mp4: ByteArray): Result<de.nicgeon.couplesapp.goodnews.GoodNewsVideoUpload> = runCatching {
        client.post("$baseUrl/goodnews/video") {
            auth(token); contentType(ContentType("video", "mp4")); setBody(mp4)
            timeout { requestTimeoutMillis = 180_000; socketTimeoutMillis = 120_000 }
        }.body()
    }

    suspend fun readGoodNews(token: String, id: String): Result<de.nicgeon.couplesapp.goodnews.GoodNewsOverview> = runCatching {
        client.post("$baseUrl/goodnews/$id/read") { auth(token) }.body()
    }

    suspend fun replyGoodNews(token: String, id: String, text: String): Result<de.nicgeon.couplesapp.goodnews.GoodNewsOverview> = runCatching {
        client.post("$baseUrl/goodnews/$id/reply") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.goodnews.GoodNewsReplyRequest(text)) }.body()
    }

    /** Das Video einer laufenden Story. */
    suspend fun goodNewsVideo(token: String, id: String): Result<ByteArray> = runCatching {
        client.get("$baseUrl/goodnews/$id/video") { auth(token); timeout { requestTimeoutMillis = 180_000; socketTimeoutMillis = 120_000 } }.body<ByteArray>()
    }

    // --- Wenn’s knirscht ---

    suspend fun quarrel(token: String): Result<de.nicgeon.couplesapp.quarrel.QuarrelOverview> = runCatching { client.get("$baseUrl/quarrel") { auth(token) }.body() }

    /** Eine Auszeit nehmen (20, 25 oder 30 Minuten); die andere Person bekommt nur den festen Satz mit den Minuten. */
    suspend fun startQuarrelPause(token: String, minutes: Int): Result<de.nicgeon.couplesapp.quarrel.QuarrelOverview> = runCatching {
        client.post("$baseUrl/quarrel/pause") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.quarrel.QuarrelPauseRequest(minutes)) }.body()
    }

    /** „Ich bin schon so weit“: die eigene Auszeit endet früher. */
    suspend fun endQuarrelPause(token: String): Result<de.nicgeon.couplesapp.quarrel.QuarrelOverview> = runCatching { client.delete("$baseUrl/quarrel/pause") { auth(token) }.body() }

    /** Einen Satz schicken, der die Hand reicht (eigener Text, höchstens 300 Zeichen). */
    suspend fun sendReconcile(token: String, text: String): Result<de.nicgeon.couplesapp.quarrel.QuarrelOverview> = runCatching {
        client.post("$baseUrl/quarrel/reconcile") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.quarrel.ReconcileRequest(text)) }.body()
    }

    suspend fun readReconcile(token: String, id: String): Result<de.nicgeon.couplesapp.quarrel.QuarrelOverview> = runCatching {
        client.post("$baseUrl/quarrel/reconcile/$id/read") { auth(token) }.body()
    }

    /** Auf einen Satz antworten: einer der festen Schlüssel `yes`, `later`, `thanks`. */
    suspend fun replyReconcile(token: String, id: String, reply: String): Result<de.nicgeon.couplesapp.quarrel.QuarrelOverview> = runCatching {
        client.post("$baseUrl/quarrel/reconcile/$id/reply") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.quarrel.ReconcileReplyRequest(reply)) }.body()
    }

    // --- Auf Gesten antworten (Roadmap Punkt 27) ---

    /** Die offene Geste an mich und meine letzte samt Antwort. */
    suspend fun gestures(token: String): Result<de.nicgeon.couplesapp.gesture.GesturesOverview> = runCatching { client.get("$baseUrl/gestures") { auth(token) }.body() }

    /** „Erzähl mir davon“ (`tell`) oder „Brauchst du was?“ (`need`); die andere Person bekommt nur den festen Satz. */
    suspend fun sendGesture(token: String, kind: String): Result<de.nicgeon.couplesapp.gesture.GesturesOverview> = runCatching {
        client.post("$baseUrl/gestures") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.gesture.GestureRequest(kind)) }.body()
    }

    /** Ein Tipp auf eine feste Antwort; bei „Brauchst du was?“ steht eine der vier Hilfen danach auch an der eigenen Lampe. */
    suspend fun answerGesture(token: String, id: String, answer: String): Result<de.nicgeon.couplesapp.gesture.GesturesOverview> = runCatching {
        client.post("$baseUrl/gestures/$id/answer") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.gesture.GestureAnswerRequest(answer)) }.body()
    }

    /** Was gerade hilft (null nimmt es zurück); bewusst ohne Meldung, die andere Person sieht es an der Lampe. */
    suspend fun setMoodHelp(token: String, help: String?): Result<MoodResponse> = runCatching {
        client.put("$baseUrl/mood/help") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.gesture.MoodHelpRequest(help)) }.body()
    }

    /** Reaktion auf die Antwort der anderen Person zur Frage des Tages (null nimmt sie zurück); [day] leer = heute. */
    suspend fun reactDaily(token: String, reaction: String?, day: String? = null): Result<DailyQuestion> = runCatching {
        client.put("$baseUrl/daily/reaction") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.gesture.DailyReactionRequest(reaction, day)) }.body()
    }

    // --- Zusammen offline (Roadmap Punkt 29) ---

    /** Offene Frage, laufende und zuletzt beendete Zeit. */
    suspend fun offline(token: String): Result<de.nicgeon.couplesapp.offline.OfflineOverview> = runCatching { client.get("$baseUrl/offline") { auth(token) }.body() }

    /** Lebendige Möbel: Stände von Pinnwand, Rucksack, Glas und Ideenglas (nur Arten und Mengen). */
    suspend fun homeScene(token: String): Result<de.nicgeon.couplesapp.home.HomeScene> = runCatching { client.get("$baseUrl/home/scene") { auth(token) }.body() }

    /** Die andere Person fragen (30, 60 oder 90 Minuten); eine eigene offene Frage wird ersetzt. */
    suspend fun askOffline(token: String, minutes: Int): Result<de.nicgeon.couplesapp.offline.OfflineOverview> = runCatching {
        client.post("$baseUrl/offline") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.offline.OfflineRequest(minutes)) }.body()
    }

    /** „Bin dabei“: die Zeit beginnt für beide. */
    suspend fun acceptOffline(token: String, id: String): Result<de.nicgeon.couplesapp.offline.OfflineOverview> = runCatching { client.post("$baseUrl/offline/$id/accept") { auth(token) }.body() }

    /** „Nicht jetzt“: die fragende Person erfährt es still. */
    suspend fun declineOffline(token: String, id: String): Result<de.nicgeon.couplesapp.offline.OfflineOverview> = runCatching { client.post("$baseUrl/offline/$id/decline") { auth(token) }.body() }

    /** Eigene Frage zurücknehmen oder die laufende Zeit früher beenden (ohne Folgen). */
    suspend fun endOffline(token: String, id: String): Result<de.nicgeon.couplesapp.offline.OfflineOverview> = runCatching { client.delete("$baseUrl/offline/$id") { auth(token) }.body() }

    // --- Wochengespräch ---

    /** Das Wochengespräch einer Woche; ohne [week] das gerade offene. */
    suspend fun weekTalk(token: String, week: String? = null): Result<de.nicgeon.couplesapp.talk.WeekTalk> = runCatching {
        client.get("$baseUrl/review/talk") { auth(token); if (week != null) parameter("week", week) }.body()
    }

    /** Entwurf speichern oder versiegeln. */
    suspend fun saveWeekTalk(token: String, body: de.nicgeon.couplesapp.talk.WeekTalkRequest): Result<de.nicgeon.couplesapp.talk.WeekTalk> = runCatching {
        client.put("$baseUrl/review/talk") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun goals(token: String): Result<de.nicgeon.couplesapp.dreams.GoalsOverview> = runCatching { client.get("$baseUrl/goals") { auth(token) }.body() }

    suspend fun addGoal(token: String, body: de.nicgeon.couplesapp.dreams.GoalRequest): Result<de.nicgeon.couplesapp.dreams.GoalsOverview> = runCatching {
        client.post("$baseUrl/goals") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun editGoal(token: String, id: String, body: de.nicgeon.couplesapp.dreams.GoalRequest): Result<de.nicgeon.couplesapp.dreams.GoalsOverview> = runCatching {
        client.put("$baseUrl/goals/$id") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun deleteGoal(token: String, id: String): Result<de.nicgeon.couplesapp.dreams.GoalsOverview> = runCatching { client.delete("$baseUrl/goals/$id") { auth(token) }.body() }

    /** [action]: done oder reopen. */
    suspend fun goalAction(token: String, id: String, action: String): Result<de.nicgeon.couplesapp.dreams.GoalsOverview> = runCatching { client.post("$baseUrl/goals/$id/$action") { auth(token) }.body() }

    suspend fun cheerGoal(token: String, id: String, kind: String): Result<de.nicgeon.couplesapp.dreams.GoalsOverview> = runCatching {
        client.post("$baseUrl/goals/$id/cheer") { auth(token); contentType(ContentType.Application.Json); setBody(de.nicgeon.couplesapp.dreams.CheerRequest(kind)) }.body()
    }

    /** Welche App-Version der Server mitbringt (Aktualisierung in der App). */
    suspend fun appUpdate(token: String): Result<de.nicgeon.couplesapp.update.AppUpdateInfo> = runCatching { client.get("$baseUrl/app/update") { auth(token) }.body() }

    /** Lädt die APK des Servers in [target]; [onProgress] mit den bisher geladenen Bytes. Gibt die Größe zurück. */
    suspend fun downloadAppUpdate(token: String, target: java.io.File, onProgress: (Long) -> Unit): Result<Long> = try {
        client.prepareGet("$baseUrl/app/update/apk") {
            auth(token)
            expectSuccess = false
            timeout { requestTimeoutMillis = io.ktor.client.plugins.HttpTimeoutConfig.INFINITE_TIMEOUT_MS; socketTimeoutMillis = 60_000 }
            retry { noRetry() }
        }.execute { response ->
            if (!response.status.isSuccess()) {
                val error = runCatching { response.body<ErrorResponse>() }.getOrNull()
                return@execute Result.failure(IllegalStateException(error?.error ?: "HTTP ${response.status.value}"))
            }
            val channel = response.bodyAsChannel()
            var total = 0L
            target.outputStream().buffered().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = channel.readAvailable(buffer, 0, buffer.size)
                    if (n < 0) break
                    if (n == 0) continue
                    out.write(buffer, 0, n)
                    total += n
                    onProgress(total)
                }
            }
            Result.success(total)
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Lädt den Export (ZIP) in [target]. Das Passwort bestätigt die Absicht. [onStarted] kommt, sobald der Server angenommen hat, [onProgress] mit den
     * bisher geladenen Bytes. Die Datei entsteht erst beim Laden auf dem Server; ohne Wiederholung (ein Versuch zählt für das Tageslimit) und ohne Zeitlimit
     * für die Gesamtdauer. Gibt die Größe zurück; bei Fehlern eine [ExportException].
     */
    suspend fun downloadExport(token: String, password: String, photos: Boolean, target: java.io.File, onStarted: () -> Unit, onProgress: (Long) -> Unit): Result<Long> = try {
        client.preparePost("$baseUrl/account/export") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(ExportRequest(password, photos))
            expectSuccess = false
            timeout { requestTimeoutMillis = io.ktor.client.plugins.HttpTimeoutConfig.INFINITE_TIMEOUT_MS; socketTimeoutMillis = 120_000 }
            retry { noRetry() }
        }.execute { response ->
            when {
                response.status.isSuccess() -> {
                    onStarted()
                    val channel = response.bodyAsChannel()
                    var total = 0L
                    target.outputStream().buffered().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = channel.readAvailable(buffer, 0, buffer.size)
                            if (n < 0) break
                            if (n == 0) continue
                            out.write(buffer, 0, n)
                            total += n
                            onProgress(total)
                        }
                    }
                    Result.success(total)
                }
                else -> {
                    val seconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull() ?: 0L
                    val error = runCatching { response.body<ErrorResponse>() }.getOrNull()
                    val kind = when {
                        response.status == HttpStatusCode.Forbidden -> ExportException.Kind.WRONG_PASSWORD
                        response.status == HttpStatusCode.TooManyRequests -> ExportException.Kind.TOO_SOON
                        response.status == HttpStatusCode.ServiceUnavailable -> ExportException.Kind.BUSY
                        else -> ExportException.Kind.FAILED
                    }
                    Result.failure(ExportException(kind, seconds, error?.error))
                }
            }
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(if (e is ExportException) e else ExportException(ExportException.Kind.FAILED, 0, e.message))
    }

    /**
     * Ob unter dieser Adresse ein CouplesApp-Server antwortet (Frage nach dem Server beim ersten Start): `GET /ping` ohne Anmeldung, kurz und ohne
     * Wiederholung. Keine Antwort (Adresse unbekannt, Verbindung abgelehnt, Zeit abgelaufen, Zertifikat) ist [OFFLINE][ServerAddress.Check.OFFLINE],
     * eine Antwort, die nicht von CouplesApp kommt, [NOT_COUPLES][ServerAddress.Check.NOT_COUPLES].
     */
    suspend fun checkServer(): de.nicgeon.couplesapp.auth.ServerAddress.Check = try {
        val response = client.get("$baseUrl/ping") {
            expectSuccess = false
            timeout { requestTimeoutMillis = 10_000; connectTimeoutMillis = 8_000; socketTimeoutMillis = 8_000 }
            retry { noRetry() }
        }
        val couples = response.status.isSuccess() && de.nicgeon.couplesapp.auth.ServerAddress.isCouplesPing(response.bodyAsText().take(4_000))
        if (couples) de.nicgeon.couplesapp.auth.ServerAddress.Check.OK else de.nicgeon.couplesapp.auth.ServerAddress.Check.NOT_COUPLES
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        de.nicgeon.couplesapp.auth.ServerAddress.Check.OFFLINE
    }

    /** Erreichbarkeit des Servers testen; Ergebnis ist die Antwortzeit in Millisekunden. */
    suspend fun ping(): Result<Long> = runCatching {
        val started = System.nanoTime()
        val response = client.get("$baseUrl/ping")
        if (!response.status.isSuccess()) throw IllegalStateException(t(R.string.core_server_antwortet_mit, response.status.value))
        (System.nanoTime() - started) / 1_000_000
    }

    // --- Live-Meldungen (Zustellwege) ---

    /** Ergebnis eines Push-Aufrufs ohne Ausnahme: [code] -1 = keine Verbindung. */
    data class PushHttpResult(val code: Int, val error: String? = null, val fcm: Boolean? = null) {
        val ok: Boolean get() = code in 200..299
    }

    private suspend fun pushCall(request: suspend () -> io.ktor.client.statement.HttpResponse): PushHttpResult = try {
        val response = request()
        val text = if (response.status.isSuccess()) null else runCatching { response.body<ErrorResponse>().error }.getOrNull()
        PushHttpResult(response.status.value, text)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        PushHttpResult(-1)
    }

    /** Ob dieser Server FCM anbietet (`GET /push/status`); null, wenn nicht erreichbar oder unbekannt. */
    suspend fun pushFcmAvailable(token: String): Boolean? = try {
        val response = client.get("$baseUrl/push/status") {
            expectSuccess = false
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (response.status.isSuccess()) response.body<PushStatusDto>().fcm else null
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    suspend fun registerPush(token: String, body: de.nicgeon.couplesapp.voucher.BonBonPushRegistration): PushHttpResult = pushCall {
        client.post("$baseUrl/push/subscriptions") {
            expectSuccess = false
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    suspend fun deletePush(token: String, deviceId: String): PushHttpResult = pushCall {
        client.delete("$baseUrl/push/subscriptions") {
            expectSuccess = false
            header(HttpHeaders.Authorization, "Bearer $token")
            parameter("deviceId", deviceId)
        }
    }

    // --- Quiz ---

    suspend fun quizPacks(token: String): Result<List<QuizPackResponse>> = runCatching {
        client.get("$baseUrl/quiz/packs") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun quizQuestions(token: String, packId: String): Result<QuizQuestionsResponse> = runCatching {
        client.get("$baseUrl/quiz/packs/$packId/questions") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun submitQuizAnswer(token: String, questionId: String, selectedOptionIndex: Int): Result<QuizAnswerResponse> = runCatching {
        client.post("$baseUrl/quiz/questions/$questionId/answer") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(SubmitQuizAnswerRequest(selectedOptionIndex))
        }.body()
    }

    suspend fun createQuizPack(
        token: String,
        title: String,
        description: String?,
        questions: List<CreateQuizQuestionRequest>
    ): Result<QuizPackResponse> = runCatching {
        client.post("$baseUrl/quiz/packs") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(CreateQuizPackRequest(title, description, questions))
        }.body()
    }

    suspend fun deleteQuizPack(token: String, packId: String): Result<StatusResponse> = runCatching {
        client.delete("$baseUrl/quiz/packs/$packId") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    suspend fun resetQuizPack(token: String, packId: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/quiz/packs/$packId/reset") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    // --- Pet ---

    suspend fun getPet(token: String): Result<PetResponse> = runCatching {
        client.get("$baseUrl/pet") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.body()
    }

    /** Alle Tiere des Paars. Ein Server, der nur eines kennt, antwortet mit 404: dann gibt es genau dieses eine, und ein weiteres lässt sich nicht holen. */
    suspend fun getPets(token: String): Result<PetsResponse> = runCatching {
        client.get("$baseUrl/pets") { header(HttpHeaders.Authorization, "Bearer $token") }.body<PetsResponse>()
    }.recoverCatching { error ->
        if ((error as? ClientRequestException)?.response?.status != HttpStatusCode.NotFound) throw error
        PetsResponse(listOf(getPet(token).getOrThrow()), price = 0, canAdopt = false) // Preis 0: Der Shop zeigt die Rubrik „Tiere“ nicht
    }

    /** Ein weiteres Tier zieht ein (bezahlt aus dem Sparschwein). */
    suspend fun adoptPet(token: String, species: String, name: String): Result<PetsResponse> = petPost("$baseUrl/pets", token, AdoptPetRequest(species, name))

    /** Fell (`coat`) oder Outfit (`outfit`) eines Tiers; ein leeres [item] ist der Standard. */
    suspend fun setPetLook(token: String, petId: String, slot: String, item: String): Result<PetResponse> = runCatching {
        client.put("$baseUrl/pets/$petId/look") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(LookRequest(slot, item))
        }.body()
    }

    /** Der Weg zu einem Tier: ohne Kennung (auch bei Servern, die nur eines kennen) das erste. */
    private fun petUrl(petId: String?) = if (petId.isNullOrEmpty()) "$baseUrl/pet" else "$baseUrl/pets/$petId"

    suspend fun feedPet(token: String, petId: String? = null): Result<PetResponse> = petPost("${petUrl(petId)}/feed", token)

    suspend fun playWithPet(token: String, petId: String? = null): Result<PetResponse> = petPost("${petUrl(petId)}/play", token)

    /** Aktion am Haustier. Lehnt der Server ab (beschäftigt, Wartezeit, weggelaufen), kommt eine [PetActionException] mit Code und Restzeit. */
    private suspend inline fun <reified T> petPost(url: String, token: String, body: AdoptPetRequest? = null): Result<T> = try {
        val response = client.post(url) {
            header(HttpHeaders.Authorization, "Bearer $token")
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            // Wir werten die Ablehnung selbst aus, statt sie als Ausnahme mit Rohtext zu bekommen
            expectSuccess = false
        }
        if (response.status.isSuccess()) {
            Result.success(response.body<T>())
        } else {
            val error = runCatching { response.body<ErrorResponse>() }.getOrNull()
            Result.failure(PetActionException(response.status.value, error?.code, error?.retryAt, error?.error))
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun lurePet(token: String, petId: String? = null): Result<PetResponse> = petPost("${petUrl(petId)}/lure", token)

    suspend fun getPetHistory(token: String, petId: String? = null, limit: Int = 20): Result<PetHistoryResponse> = runCatching {
        client.get("${petUrl(petId)}/history") {
            header(HttpHeaders.Authorization, "Bearer $token")
            parameter("limit", limit)
        }.body()
    }

    suspend fun updatePetName(token: String, name: String, petId: String? = null): Result<PetResponse> = runCatching {
        client.patch("${petUrl(petId)}/name") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(UpdatePetNameRequest(name))
        }.body()
    }

    suspend fun patPet(token: String, petId: String? = null): Result<PetResponse> = petPost("${petUrl(petId)}/pat", token)

    suspend fun updatePetSpecies(token: String, species: String, petId: String? = null): Result<PetResponse> = runCatching {
        client.patch("${petUrl(petId)}/species") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(UpdatePetSpeciesRequest(species))
        }.body()
    }

    // --- Frage des Tages ---

    suspend fun reviewWeek(token: String, week: String? = null): Result<ReviewWeek> = runCatching {
        client.get("$baseUrl/review/week") {
            header(HttpHeaders.Authorization, "Bearer $token")
            if (week != null) parameter("week", week)
        }.body()
    }

    suspend fun dailyQuestion(token: String): Result<DailyQuestion> = runCatching {
        client.get("$baseUrl/daily") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun answerDaily(token: String, text: String): Result<DailyQuestion> = runCatching {
        client.put("$baseUrl/daily/answer") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(DailyAnswerBody(text))
        }.body()
    }

    suspend fun answerPastDaily(token: String, day: String, text: String): Result<DailyQuestion> = runCatching {
        client.put("$baseUrl/daily/answer/$day") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(DailyAnswerBody(text))
        }.body()
    }

    suspend fun dailyHistory(token: String, before: String? = null): Result<DailyHistory> = runCatching {
        client.get("$baseUrl/daily/history") {
            header(HttpHeaders.Authorization, "Bearer $token")
            if (before != null) parameter("before", before)
        }.body()
    }

    suspend fun ownQuestions(token: String): Result<OwnQuestions> = runCatching {
        client.get("$baseUrl/daily/questions") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun addOwnQuestion(token: String, text: String): Result<OwnQuestions> = runCatching {
        client.post("$baseUrl/daily/questions") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(OwnQuestionBody(text))
        }.body()
    }

    suspend fun deleteOwnQuestion(token: String, id: String): Result<OwnQuestions> = runCatching {
        client.delete("$baseUrl/daily/questions/$id") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    // --- Erinnerungen (Fotos) ---

    suspend fun moments(token: String, before: String? = null): Result<MomentsResponse> = runCatching {
        client.get("$baseUrl/moments") {
            header(HttpHeaders.Authorization, "Bearer $token")
            if (before != null) parameter("before", before)
        }.body()
    }

    suspend fun photoSource(token: String): Result<PhotoSourceInfo> = runCatching {
        client.get("$baseUrl/photos/source") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun setPhotoSource(token: String, body: SetPhotoSourceBody): Result<StatusResponse> = runCatching {
        client.put("$baseUrl/photos/source") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }.body()
    }

    // --- Minispiele ---

    suspend fun games(token: String): Result<de.nicgeon.couplesapp.games.GameListResponse> = runCatching {
        client.get("$baseUrl/games") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    /** Der Verlauf der beendeten Partien: eine Seite (neueste zuerst; `before` = Zeitpunkt der letzten gezeigten) und die Summen über alle. */
    suspend fun gameHistory(token: String, before: String? = null): Result<de.nicgeon.couplesapp.games.GameHistoryResponse> = runCatching {
        client.get("$baseUrl/games/history") {
            header(HttpHeaders.Authorization, "Bearer $token")
            if (before != null) parameter("before", before)
        }.body()
    }

    suspend fun game(token: String, id: String): Result<de.nicgeon.couplesapp.games.GameDetail> = runCatching {
        client.get("$baseUrl/games/$id") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    /** Eine Einladung anlegen. [lang] ist bei Spielen mit Wörtern die Sprache der Wörter („de“ oder „en“), sonst null (der Server wählt dann die Vorgabe des Paars). */
    suspend fun createGame(token: String, kind: String, lang: String? = null): Result<de.nicgeon.couplesapp.games.GameDetail> = runCatching {
        client.post("$baseUrl/games") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(de.nicgeon.couplesapp.games.CreateGameBody(kind, de.nicgeon.couplesapp.games.gameOptions(lang)))
        }.body()
    }

    suspend fun acceptGame(token: String, id: String): Result<de.nicgeon.couplesapp.games.GameDetail> = runCatching {
        client.post("$baseUrl/games/$id/accept") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    /** Eine Einladung ablehnen oder die eigene zurückziehen. */
    suspend fun declineGame(token: String, id: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/games/$id/decline") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun moveGame(token: String, id: String, move: kotlinx.serialization.json.JsonObject): Result<de.nicgeon.couplesapp.games.GameDetail> = runCatching {
        client.post("$baseUrl/games/$id/move") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(de.nicgeon.couplesapp.games.GameMoveBody(move))
        }.body()
    }

    /** Ein Spiel beenden oder ein beendetes aus der Liste nehmen. */
    suspend fun deleteGame(token: String, id: String): Result<StatusResponse> = runCatching {
        client.delete("$baseUrl/games/$id") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    /** Live-Meldungen „bei einem Spiel hat sich etwas geändert“ (nur Kennung und Zustand); der Aufrufer holt den Stand selbst. */
    suspend fun connectGamesSocket(token: String, onOpen: () -> Unit = {}, onChange: () -> Unit) {
        client.webSocket(
            urlString = "$wsBaseUrl/ws/games",
            request = { header(HttpHeaders.Authorization, "Bearer $token"); timeout { requestTimeoutMillis = null } }
        ) {
            onOpen()
            for (frame in incoming) if (frame is Frame.Text) onChange()
        }
    }

    suspend fun moodHistory(token: String, days: Int): Result<MoodHistoryResponse> = runCatching {
        client.get("$baseUrl/mood/history") {
            header(HttpHeaders.Authorization, "Bearer $token")
            parameter("days", days)
        }.body()
    }

    suspend fun acceptPhotoSource(token: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/photos/source/accept") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    /** Den Vorschlag des Partners ablehnen oder den eigenen zurückziehen. */
    suspend fun declinePhotoSource(token: String): Result<StatusResponse> = runCatching {
        client.post("$baseUrl/photos/source/decline") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun immichAlbums(token: String, url: String, apiKey: String): Result<List<ImmichAlbumDto>> = runCatching {
        client.post("$baseUrl/photos/immich/albums") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(ImmichAlbumsBody(url, apiKey))
        }.body<ImmichAlbumsDto>().albums
    }

    suspend fun photos(token: String, before: String? = null, limit: Int = 100): Result<PhotoListResponse> = runCatching {
        client.get("$baseUrl/photos") {
            header(HttpHeaders.Authorization, "Bearer $token")
            parameter("limit", limit)
            if (before != null) parameter("before", before)
        }.body()
    }

    /** Ein zufälliges Foto (Bilderrahmen); null, wenn es noch keins gibt. */
    suspend fun randomPhoto(token: String): Result<PhotoItem?> = runCatching {
        val response = client.get("$baseUrl/photos/random") { header(HttpHeaders.Authorization, "Bearer $token") }
        if (response.status == HttpStatusCode.NoContent) null else response.body<PhotoItem>()
    }

    suspend fun photoBytes(token: String, id: String, thumb: Boolean): Result<ByteArray> = runCatching {
        client.get("$baseUrl/photos/$id/${if (thumb) "thumb" else "file"}") { header(HttpHeaders.Authorization, "Bearer $token") }.body<ByteArray>()
    }

    suspend fun uploadPhoto(token: String, jpeg: ByteArray, caption: String?, takenAt: String?): Result<PhotoItem> = runCatching {
        client.submitFormWithBinaryData(
            url = "$baseUrl/photos",
            formData = io.ktor.client.request.forms.formData {
                if (!caption.isNullOrBlank()) append("caption", caption)
                if (takenAt != null) append("takenAt", takenAt)
                append("file", jpeg, io.ktor.http.Headers.build {
                    append(HttpHeaders.ContentType, "image/jpeg")
                    append(HttpHeaders.ContentDisposition, "filename=\"photo.jpg\"")
                })
            }
        ) {
            header(HttpHeaders.Authorization, "Bearer $token")
            // Hochladen darf auf langsamem Mobilfunk länger dauern als die übrigen Aufrufe
            timeout { requestTimeoutMillis = 120_000; socketTimeoutMillis = 120_000 }
        }.body()
    }

    suspend fun deletePhoto(token: String, id: String): Result<StatusResponse> = runCatching {
        client.delete("$baseUrl/photos/$id") { header(HttpHeaders.Authorization, "Bearer $token") }.body()
    }

    suspend fun setPhotoCaption(token: String, id: String, caption: String?): Result<StatusResponse> = runCatching {
        client.patch("$baseUrl/photos/$id") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(PatchPhotoBody(caption))
        }.body()
    }

    // --- BonBon (Gutscheine) ---

    /**
     * Holt die kurzlebige, einmalige Assertion für den Token-Austausch bei BonBon. Bewusst ohne
     * Result-Wrapper und ohne e.message in der Rückgabe (Text kann Teile der Antwort enthalten);
     * ein 401 löst wie bei jedem couplesapp-Aufruf weiter den Logout aus.
     */
    suspend fun bonbonAssertion(token: String): BonBonAssertionResult = try {
        BonBonAssertionResult.Ok(
            client.post("$baseUrl/integrations/bonbon/assertion") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }.body()
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: ClientRequestException) {
        when (e.response.status) {
            HttpStatusCode.BadRequest -> BonBonAssertionResult.NoPartner
            HttpStatusCode.NotFound -> BonBonAssertionResult.NotConfigured
            else -> BonBonAssertionResult.Error(t(R.string.core_gutscheine_sind_gerade_nicht_erreich))
        }
    } catch (e: Exception) {
        BonBonAssertionResult.Error(t(R.string.core_keine_verbindung_zum_server))
    }

    suspend fun connectPetSocket(token: String, onPetEvent: (PetEvent) -> Unit) {
        client.webSocket(
            urlString = "$wsBaseUrl/ws/pet",
            request = {
                header(HttpHeaders.Authorization, "Bearer $token")
                // Siehe connectMoodSocket: dauerhaft offene Session, darf nicht
                // vom globalen REST-Request-Timeout erfasst werden.
                timeout { requestTimeoutMillis = null }
            }
        ) {
            for (frame in incoming) {
                if (frame is Frame.Text) {
                    runCatching { petJson.decodeFromString<PetEvent>(frame.readText()) }
                        .onSuccess { onPetEvent(it) }
                }
            }
        }
    }

    // --- Gemeinsame Listen ---

    private fun io.ktor.client.request.HttpRequestBuilder.auth(token: String) = header(HttpHeaders.Authorization, "Bearer $token")

    suspend fun sharedLists(token: String): Result<SharedListsResponse> = runCatching { client.get("$baseUrl/lists") { auth(token) }.body() }

    suspend fun createList(token: String, kind: String, title: String, withSuggestions: Boolean): Result<SharedListSummary> = runCatching {
        client.post("$baseUrl/lists") { auth(token); contentType(ContentType.Application.Json); setBody(CreateListBody(kind, title, withSuggestions)) }.body()
    }

    suspend fun renameList(token: String, id: String, title: String): Result<Unit> = runCatching {
        client.patch("$baseUrl/lists/$id") { auth(token); contentType(ContentType.Application.Json); setBody(TitleBody(title)) }.body<Map<String, String>>(); Unit
    }

    suspend fun deleteList(token: String, id: String): Result<Unit> = runCatching { client.delete("$baseUrl/lists/$id") { auth(token) }.body<Map<String, String>>(); Unit }

    suspend fun sharedList(token: String, id: String): Result<SharedListDetail> = runCatching { client.get("$baseUrl/lists/$id") { auth(token) }.body() }

    suspend fun randomListItem(token: String, id: String): Result<SharedListItem?> = runCatching {
        val r = client.get("$baseUrl/lists/$id/random") { auth(token) }
        if (r.status == HttpStatusCode.NoContent) null else r.body<SharedListItem>()
    }

    suspend fun addListItem(token: String, listId: String, text: String, note: String? = null): Result<SharedListItem> = runCatching {
        client.post("$baseUrl/lists/$listId/items") { auth(token); contentType(ContentType.Application.Json); setBody(CreateItemBody(text, note)) }.body()
    }

    suspend fun patchListItem(token: String, listId: String, itemId: String, body: PatchItemBody): Result<SharedListItem> = runCatching {
        client.patch("$baseUrl/lists/$listId/items/$itemId") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun deleteListItem(token: String, listId: String, itemId: String): Result<Unit> = runCatching {
        client.delete("$baseUrl/lists/$listId/items/$itemId") { auth(token) }.body<Map<String, String>>(); Unit
    }

    suspend fun reserveListItem(token: String, listId: String, itemId: String, reserved: Boolean): Result<SharedListItem> = runCatching {
        client.put("$baseUrl/lists/$listId/items/$itemId/reserve") { auth(token); contentType(ContentType.Application.Json); setBody(ReserveBody(reserved)) }.body()
    }

    /** Hält eine Live-Verbindung offen; [onChange] kommt bei jeder Änderung der Partnerin oder des Partners (ohne Inhalt). */
    suspend fun connectListsSocket(token: String, onChange: () -> Unit) {
        client.webSocket(
            urlString = "$wsBaseUrl/ws/lists",
            request = { header(HttpHeaders.Authorization, "Bearer $token"); timeout { requestTimeoutMillis = null } }
        ) {
            for (frame in incoming) if (frame is Frame.Text) onChange()
        }
    }

    // --- Countdowns ---

    suspend fun countdowns(token: String): Result<CountdownsResponse> = runCatching { client.get("$baseUrl/countdowns") { auth(token) }.body() }

    suspend fun createCountdown(token: String, body: CountdownBody): Result<CountdownItem> = runCatching {
        client.post("$baseUrl/countdowns") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun patchCountdown(token: String, id: String, body: PatchCountdownBody): Result<CountdownItem> = runCatching {
        client.patch("$baseUrl/countdowns/$id") { auth(token); contentType(ContentType.Application.Json); setBody(body) }.body()
    }

    suspend fun deleteCountdown(token: String, id: String): Result<Unit> = runCatching {
        client.delete("$baseUrl/countdowns/$id") { auth(token) }.body<Map<String, String>>(); Unit
    }

    /** Hält eine Live-Verbindung offen; [onChange] kommt bei jeder Änderung der Partnerin oder des Partners (ohne Inhalt). */
    suspend fun connectCountdownsSocket(token: String, onChange: () -> Unit) {
        client.webSocket(
            urlString = "$wsBaseUrl/ws/countdowns",
            request = { header(HttpHeaders.Authorization, "Bearer $token"); timeout { requestTimeoutMillis = null } }
        ) {
            for (frame in incoming) if (frame is Frame.Text) onChange()
        }
    }

    // --- Punkte und Shop ---

    suspend fun points(token: String): Result<PointsOverview> = runCatching { client.get("$baseUrl/points") { auth(token) }.body() }

    suspend fun pointsSummary(token: String): Result<PointsSummary> = runCatching { client.get("$baseUrl/points/summary") { auth(token) }.body() }

    suspend fun shop(token: String): Result<ShopOverview> = runCatching { client.get("$baseUrl/points/shop") { auth(token) }.body() }

    /** Zubehör oder ein Stück einer Rubrik kaufen (`wall:sage`); mit [gift] als Überraschung für die andere Person, [message] ist der kurze Gruß dazu. */
    suspend fun buyItem(token: String, key: String, gift: Boolean = false, message: String = ""): Result<ShopOverview> = runCatching {
        client.post("$baseUrl/points/shop/items/$key/buy") {
            auth(token)
            if (gift) { contentType(ContentType.Application.Json); setBody(ItemBuyRequest(gift = true, message = message)) }
        }.body()
    }

    /** Wählt den Eintrag einer Rubrik für das Paar; [item] leer = der Standard. Antwort ist der Look je Rubrik. */
    suspend fun setLook(token: String, slot: String, item: String): Result<Map<String, String>> = runCatching {
        client.put("$baseUrl/points/look") { auth(token); contentType(ContentType.Application.Json); setBody(LookRequest(slot, item)) }.body()
    }

    suspend fun wishes(token: String): Result<WishesOverview> = runCatching { client.get("$baseUrl/points/wishes") { auth(token) }.body() }

    suspend fun addWish(token: String, title: String): Result<WishesOverview> = runCatching {
        client.post("$baseUrl/points/wishes") { auth(token); contentType(ContentType.Application.Json); setBody(WishRequest(title)) }.body()
    }

    suspend fun editWish(token: String, id: String, title: String): Result<WishesOverview> = runCatching {
        client.put("$baseUrl/points/wishes/$id") { auth(token); contentType(ContentType.Application.Json); setBody(WishRequest(title)) }.body()
    }

    suspend fun deleteWish(token: String, id: String): Result<WishesOverview> = runCatching { client.delete("$baseUrl/points/wishes/$id") { auth(token) }.body() }

    /** Einen Wunsch der anderen Person erfüllen; [voucher], wenn die App ihn vorher als Gutschein bei BonBon ausgestellt hat. */
    suspend fun fulfillWish(token: String, id: String, voucher: Boolean): Result<WishesOverview> = runCatching {
        client.post("$baseUrl/points/wishes/$id/fulfill") { auth(token); contentType(ContentType.Application.Json); setBody(FulfillRequest(voucher)) }.body()
    }

    /** Eine Überraschung auspacken (nur die beschenkte Person) oder zurücknehmen (nur die schenkende Person); [action]: open oder cancel. */
    suspend fun giftAction(token: String, id: String, action: String): Result<ShopOverview> = runCatching {
        client.post("$baseUrl/points/shop/gifts/$id/$action") { auth(token) }.body()
    }

    suspend fun sendTouch(token: String, kind: String): Result<TouchSendResult> = runCatching {
        client.post("$baseUrl/touch/send") { auth(token); contentType(ContentType.Application.Json); setBody(TouchBody(kind)) }.body()
    }

    /**
     * Live-Verbindung für Berührungen. Eingehende Textframes gehen an [onText]; was in [outbox] liegt
     * („hold“ jede Sekunde, „release“ beim Loslassen), geht an den Server.
     */
    suspend fun connectTouchSocket(token: String, outbox: kotlinx.coroutines.channels.ReceiveChannel<String>, onText: (String) -> Unit) {
        client.webSocket(
            urlString = "$wsBaseUrl/ws/touch",
            request = { header(HttpHeaders.Authorization, "Bearer $token"); timeout { requestTimeoutMillis = null } }
        ) {
            val sender = launch { for (m in outbox) send(Frame.Text(m)) }
            try { for (frame in incoming) if (frame is Frame.Text) onText(frame.readText()) } finally { sender.cancel() }
        }
    }
}

/**
 * Wann der HTTP-Client eine Anfrage von selbst wiederholt. Lesen, Ersetzen und Löschen (GET, HEAD, PUT, DELETE, OPTIONS) lassen sich bei Serverfehlern und
 * Zeitüberschreitungen wiederholen. Alles andere (POST: Buchungen, Käufe, Berührungen, Listenpunkte, Fotos …) nur, wenn die Anfrage den Server nie erreicht hat
 * (Verbindung kam nicht zustande); sonst entstünde bei einer verlorenen Antwort die Aktion zweimal.
 */
internal object RetryPolicy {
    private val repeatable = setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Put, HttpMethod.Delete, HttpMethod.Options)

    fun retryStatus(method: HttpMethod, status: Int): Boolean = method in repeatable && status in 500..599

    fun retryException(method: HttpMethod, cause: Throwable): Boolean {
        // Abgebrochen (Seite verlassen): nie wiederholen. Zeitüberschreitungen sind seit Ktor 3 keine CancellationException mehr und gehen unten weiter.
        if (cause is kotlinx.coroutines.CancellationException) return false
        return method in repeatable || neverSent(cause)
    }

    /** Die Anfrage ist nie beim Server angekommen: Verbindung abgelehnt, Adresse unbekannt, kein Weg oder die Verbindung kam nicht in der Zeit zustande. */
    private fun neverSent(cause: Throwable): Boolean = generateSequence(cause) { it.cause }.take(4).any {
        it is io.ktor.client.network.sockets.ConnectTimeoutException || it is java.net.ConnectException || it is java.net.UnknownHostException || it is java.net.NoRouteToHostException
    }
}
