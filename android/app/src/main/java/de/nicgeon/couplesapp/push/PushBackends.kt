package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.voucher.BonBonPushRegistration
import de.nicgeon.couplesapp.voucher.BonBonResult
import de.nicgeon.couplesapp.voucher.VoucherRepository
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

/** Spricht das Couples-Backend an (Stimmung, Quiz, Haustier, Streak): gleicher Vertrag wie bei BonBon. */
class CouplesPushBackend(
    private val api: de.nicgeon.couplesapp.core.network.ApiClient,
    private val token: String
) : PushBackend {
    override val primary = true
    override suspend fun register(body: BonBonPushRegistration): PushCall = map(api.registerPush(token, body))
    override suspend fun unregister(deviceId: String): PushCall = map(api.deletePush(token, deviceId))

    private fun map(r: de.nicgeon.couplesapp.core.network.ApiClient.PushHttpResult): PushCall = when {
        r.ok -> PushCall.Ok
        r.code == -1 -> PushCall.Transient(t(R.string.common_keine_verbindung))
        r.code == 401 || r.code == 429 || r.code >= 500 -> PushCall.Transient(t(R.string.push_server_nicht_erreichbar))
        // Ein Server ohne Live-Meldungen kennt die Route nicht (404 ohne Text)
        r.code == 404 && r.error == null -> PushCall.Rejected(t(R.string.push_der_server_kennt_live_meldungen))
        else -> PushCall.Rejected(r.error ?: t(R.string.push_der_server_hat_die_anfrage))
    }
}

/** Spricht BonBon über dieselbe Sitzung an wie die Gutschein-Liste (Token-Austausch und 401-Erneuerung inklusive). */
class VoucherPushBackend(private val repo: VoucherRepository, private val partner: PartnerResponse) : PushBackend {
    override suspend fun register(body: BonBonPushRegistration): PushCall = map(repo.registerPush(partner, body))
    override suspend fun unregister(deviceId: String): PushCall = map(repo.unregisterPush(partner, deviceId))

    private fun <T> map(result: BonBonResult<T>?): PushCall = when (result) {
        null -> PushCall.NoSession
        is BonBonResult.Ok -> PushCall.Ok
        is BonBonResult.Rejected -> PushCall.Rejected(result.message)
        // 401 nach der einen automatischen Erneuerung, 429, Netz, 5xx: später erneut
        BonBonResult.Unauthorized -> PushCall.Transient(t(R.string.common_bonbon_hat_die_sitzung_abgelehnt))
        is BonBonResult.RateLimited -> PushCall.Transient(t(R.string.push_zu_viele_anfragen))
        is BonBonResult.Failure -> PushCall.Transient(result.message)
        BonBonResult.NotModified -> PushCall.Transient(t(R.string.push_unerwartete_antwort))
    }
}
