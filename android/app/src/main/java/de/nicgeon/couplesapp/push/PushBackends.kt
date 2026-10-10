package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.voucher.BonBonPushRegistration
import de.nicgeon.couplesapp.voucher.BonBonResult
import de.nicgeon.couplesapp.voucher.VoucherRepository

/** Spricht BonBon über dieselbe Sitzung an wie die Gutschein-Liste (Token-Austausch und 401-Erneuerung inklusive). */
class VoucherPushBackend(private val repo: VoucherRepository, private val partner: PartnerResponse) : PushBackend {
    override suspend fun register(body: BonBonPushRegistration): PushCall = map(repo.registerPush(partner, body))
    override suspend fun unregister(deviceId: String): PushCall = map(repo.unregisterPush(partner, deviceId))

    private fun <T> map(result: BonBonResult<T>?): PushCall = when (result) {
        null -> PushCall.NoSession
        is BonBonResult.Ok -> PushCall.Ok
        is BonBonResult.Rejected -> PushCall.Rejected(result.message)
        // 401 nach der einen automatischen Erneuerung, 429, Netz, 5xx: später erneut
        BonBonResult.Unauthorized -> PushCall.Transient("BonBon hat die Sitzung abgelehnt")
        is BonBonResult.RateLimited -> PushCall.Transient("Zu viele Anfragen")
        is BonBonResult.Failure -> PushCall.Transient(result.message)
        BonBonResult.NotModified -> PushCall.Transient("Unerwartete Antwort")
    }
}
