package de.nicgeon.couplesapp.voucher

import io.ktor.client.plugins.defaultRequest
import de.nicgeon.couplesapp.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.io.IOException
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/** Ergebnis eines BonBon-Aufrufs - alle Fälle, auf die die App unterschiedlich reagieren muss, sind eigene Typen. */
sealed interface BonBonResult<out T> {
    data class Ok<T>(val value: T, val etag: String? = null) : BonBonResult<T>
    data object NotModified : BonBonResult<Nothing>
    data object Unauthorized : BonBonResult<Nothing>
    data class RateLimited(val retryAfterSeconds: Int) : BonBonResult<Nothing>

    /** 400/403/404/409 u. ä. mit BonBons eigenem Fehlertext (deutsch, ohne Interna). */
    data class Rejected(val status: Int, val message: String) : BonBonResult<Nothing>

    /** Netz, Timeout, 5xx, unlesbare Antwort - immer ein fester Text, nie e.message (kann JSON/JWT enthalten). */
    data class Failure(val message: String) : BonBonResult<Nothing>
}

interface BonBonApi {
    suspend fun exchange(assertion: String): BonBonResult<BonBonSsoResponse>
    suspend fun vouchers(token: String, groupId: String, etag: String?): BonBonResult<BonBonVouchersResponse>
    suspend fun createVoucher(token: String, groupId: String, body: BonBonCreateVoucherRequest): BonBonResult<BonBonCreated>
    suspend fun voucherAction(token: String, voucherId: String, action: String): BonBonResult<BonBonVoucherResponse>

    /** Ein Nutzer von `null` (BonBon antwortet dann mit 200) wird zu [BonBonResult.Unauthorized]. */
    suspend fun me(token: String): BonBonResult<BonBonMeUser>
    suspend fun claim(token: String, email: String, password: String): BonBonResult<BonBonClaimResponse>

    /** Best Effort, wirft nie. */
    suspend fun logout(token: String)

    // Push-Zustellwege (BonBon 1.3.0): wohin BonBon Meldungen für dieses Gerät schickt
    suspend fun pushStatus(token: String): BonBonResult<BonBonPushStatus>
    suspend fun registerPush(token: String, body: BonBonPushRegistration): BonBonResult<BonBonPushRegistered>
    suspend fun deletePush(token: String, deviceId: String): BonBonResult<BonBonOk>
}

/** https immer, http nur im Debug-Build (Emulator gegen den Entwicklungsrechner). */
fun isAllowedBonBonUrl(url: String): Boolean =
    url.startsWith("https://") || (BuildConfig.DEBUG && url.startsWith("http://"))

/**
 * Eigener HTTP-Client, nicht [de.nicgeon.couplesapp.core.network.ApiClient]: Der würde ein BonBon-401 als
 * couplesapp-Logout werten und POSTs nach einem Timeout wiederholen (doppelte Gutscheine, verbrauchte
 * Assertions). Hier: kein Retry, keine Redirects, kein Logging (Tokens), Status wird von Hand ausgewertet
 * (`expectSuccess = false`, sonst wirft Ktor bei 304 eine RedirectResponseException).
 */
class BonBonApiClient(baseUrl: String) : BonBonApi {
    private val base = baseUrl.trimEnd('/')

    private val client = HttpClient(OkHttp) {
        expectSuccess = false
        defaultRequest { header("Accept-Language", de.nicgeon.couplesapp.core.i18n.AppLocale.language()) }
        followRedirects = false
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; explicitNulls = false })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 20_000
        }
    }

    override suspend fun exchange(assertion: String): BonBonResult<BonBonSsoResponse> = call {
        client.post("$base/api/auth/sso") {
            contentType(ContentType.Application.Json)
            setBody(BonBonSsoRequest(assertion))
        }
    }

    override suspend fun vouchers(token: String, groupId: String, etag: String?): BonBonResult<BonBonVouchersResponse> = call {
        client.get("$base/api/groups/${groupId.encodeURLPathPart()}/vouchers") {
            header(HttpHeaders.Authorization, "Bearer $token")
            if (etag != null) header(HttpHeaders.IfNoneMatch, etag)
        }
    }

    override suspend fun createVoucher(token: String, groupId: String, body: BonBonCreateVoucherRequest): BonBonResult<BonBonCreated> = call {
        client.post("$base/api/groups/${groupId.encodeURLPathPart()}/vouchers") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    override suspend fun voucherAction(token: String, voucherId: String, action: String): BonBonResult<BonBonVoucherResponse> = call {
        client.post("$base/api/vouchers/${voucherId.encodeURLPathPart()}/${action.encodeURLPathPart()}") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(EMPTY_JSON) // BonBon verlangt bei POST immer einen JSON-Body, sonst 415
        }
    }

    override suspend fun me(token: String): BonBonResult<BonBonMeUser> =
        when (val r = call<BonBonMeResponse> {
            client.get("$base/api/auth/me") { header(HttpHeaders.Authorization, "Bearer $token") }
        }) {
            is BonBonResult.Ok -> r.value.user?.let { BonBonResult.Ok(it) } ?: BonBonResult.Unauthorized
            BonBonResult.NotModified -> BonBonResult.NotModified
            BonBonResult.Unauthorized -> BonBonResult.Unauthorized
            is BonBonResult.RateLimited -> r
            is BonBonResult.Rejected -> r
            is BonBonResult.Failure -> r
        }

    override suspend fun claim(token: String, email: String, password: String): BonBonResult<BonBonClaimResponse> = call {
        client.post("$base/api/auth/claim") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(BonBonClaimRequest(email, password))
        }
    }

    override suspend fun logout(token: String) {
        try {
            client.post("$base/api/auth/logout") {
                header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(EMPTY_JSON)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best Effort: das Token läuft ohnehin ab
        }
    }

    override suspend fun pushStatus(token: String): BonBonResult<BonBonPushStatus> = call {
        client.get("$base/api/push/status") { header(HttpHeaders.Authorization, "Bearer $token") }
    }

    override suspend fun registerPush(token: String, body: BonBonPushRegistration): BonBonResult<BonBonPushRegistered> = call {
        client.post("$base/api/push/subscriptions") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    override suspend fun deletePush(token: String, deviceId: String): BonBonResult<BonBonOk> = call {
        client.delete("$base/api/push/subscriptions") {
            header(HttpHeaders.Authorization, "Bearer $token")
            parameter("deviceId", deviceId)
        }
    }

    private suspend inline fun <reified T> call(request: suspend () -> HttpResponse): BonBonResult<T> = try {
        val response = request()
        when (response.status.value) {
            200, 201 -> BonBonResult.Ok(response.body<T>(), response.headers[HttpHeaders.ETag])
            304 -> BonBonResult.NotModified
            401 -> BonBonResult.Unauthorized
            429 -> BonBonResult.RateLimited(
                response.headers[HttpHeaders.RetryAfter]?.toIntOrNull()?.coerceIn(1, 900) ?: DEFAULT_RETRY_AFTER_SECONDS
            )
            in 400..499 -> BonBonResult.Rejected(response.status.value, errorText(response))
            else -> BonBonResult.Failure(t(R.string.voucher_bonbon_ist_gerade_nicht_erreichbar))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        BonBonResult.Failure(t(R.string.voucher_keine_verbindung_zu_bonbon))
    } catch (e: Exception) {
        BonBonResult.Failure(t(R.string.voucher_unerwartete_antwort_von_bonbon))
    }

    private suspend fun errorText(response: HttpResponse): String {
        val text = try {
            response.body<BonBonError>().error
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return text?.takeIf { it.isNotBlank() } ?: t(R.string.voucher_bonbon_hat_die_anfrage_abgelehnt)
    }

    private companion object {
        const val EMPTY_JSON = "{}"
        const val DEFAULT_RETRY_AFTER_SECONDS = 30
    }
}
