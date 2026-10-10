package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.core.network.BonBonAssertionResponse
import de.nicgeon.couplesapp.core.network.BonBonAssertionResult
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.session.BonBonSession
import de.nicgeon.couplesapp.core.session.BonBonSessionStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

val TEST_PARTNER = PartnerResponse(
    partnerId = "couples-partner-1",
    email = "partner@example.de",
    displayName = "Ben",
    pairedAt = "2026-01-01T00:00:00Z"
)

const val START_CLOCK_MS = 1_800_000_000_000L
const val THIRTY_DAYS_MS = 30L * 24 * 60 * 60 * 1000

class FakeStorage : BonBonSessionStorage {
    var stored: BonBonSession? = null
    var saves = 0
    var clears = 0

    override suspend fun loadBonBonSession(): BonBonSession? = stored
    override suspend fun saveBonBonSession(session: BonBonSession) {
        stored = session
        saves++
    }

    override suspend fun clearBonBonSession() {
        stored = null
        clears++
    }
}

class FakeDao : VoucherDao() {
    val table = MutableStateFlow<List<VoucherCacheEntity>>(emptyList())

    override fun observe(viewerId: String, groupId: String): Flow<List<VoucherCacheEntity>> =
        table.map { all -> all.filter { it.viewerId == viewerId && it.groupId == groupId }.sortedByDescending { it.createdAt } }

    override suspend fun upsert(entity: VoucherCacheEntity) {
        table.value = table.value.filter { it.id != entity.id } + entity
    }

    override suspend fun insertAll(rows: List<VoucherCacheEntity>) {
        val ids = rows.map { it.id }.toSet()
        table.value = table.value.filter { it.id !in ids } + rows
    }

    override suspend fun clear() {
        table.value = emptyList()
    }
}

fun bbVoucher(
    id: String,
    status: String = "open",
    groupId: String = "g1",
    createdAt: Long = START_CLOCK_MS,
    isGiver: Boolean = false,
    isRecipient: Boolean = true,
    can: BonBonCan = BonBonCan(redeem = status == "open" && isRecipient)
) = BonBonVoucher(
    id = id, groupId = groupId, title = "Titel $id", description = "Beschreibung", emoji = "🥐", theme = "ultra",
    status = status, createdAt = createdAt, isGiver = isGiver, isRecipient = isRecipient, can = can
)

fun bbSso(token: String, expiresAt: Long = START_CLOCK_MS + THIRTY_DAYS_MS, groupId: String = "g1") = BonBonSsoResponse(
    token = token, expiresAt = expiresAt, user = BonBonUser("u1", "Anna"), groupId = groupId, partnerUserId = "u2"
)

/** Skriptbare BonBon-API: jedes Verhalten lässt sich pro Test überschreiben, alle Aufrufe werden gezählt. */
class FakeBonBonApi : BonBonApi {
    var exchangeCalls = 0
    var exchangeHandler: suspend (call: Int) -> BonBonResult<BonBonSsoResponse> = { n -> BonBonResult.Ok(bbSso("t$n")) }

    val voucherTokens = mutableListOf<String>()
    val etagsSent = mutableListOf<String?>()
    var vouchersHandler: suspend (token: String, etag: String?) -> BonBonResult<BonBonVouchersResponse> =
        { _, _ -> BonBonResult.Ok(BonBonVouchersResponse(listOf(bbVoucher("v1"))), etag = "W/\"e1\"") }

    var actionCalls = 0
    var actionHandler: suspend (voucherId: String, action: String) -> BonBonResult<BonBonVoucherResponse> =
        { id, _ -> BonBonResult.Ok(BonBonVoucherResponse(bbVoucher(id, status = "requested"))) }

    var createCalls = 0
    var createHandler: suspend (BonBonCreateVoucherRequest) -> BonBonResult<BonBonCreated> =
        { BonBonResult.Ok(BonBonCreated("new")) }
    val created = mutableListOf<BonBonCreateVoucherRequest>()

    val logouts = mutableListOf<String>()

    override suspend fun exchange(assertion: String): BonBonResult<BonBonSsoResponse> = exchangeHandler(++exchangeCalls)

    override suspend fun vouchers(token: String, groupId: String, etag: String?): BonBonResult<BonBonVouchersResponse> {
        voucherTokens += token
        etagsSent += etag
        return vouchersHandler(token, etag)
    }

    override suspend fun createVoucher(token: String, groupId: String, body: BonBonCreateVoucherRequest): BonBonResult<BonBonCreated> {
        createCalls++
        created += body
        return createHandler(body)
    }

    override suspend fun voucherAction(token: String, voucherId: String, action: String): BonBonResult<BonBonVoucherResponse> {
        actionCalls++
        return actionHandler(voucherId, action)
    }

    val claimTokens = mutableListOf<String>()
    var meHandler: suspend (token: String) -> BonBonResult<BonBonMeUser> = { BonBonResult.Ok(BonBonMeUser("u1")) }
    var claimHandler: suspend (token: String, email: String, password: String) -> BonBonResult<BonBonClaimResponse> =
        { _, email, _ -> BonBonResult.Ok(BonBonClaimResponse(ok = true, email = email)) }

    override suspend fun me(token: String): BonBonResult<BonBonMeUser> = meHandler(token)
    override suspend fun claim(token: String, email: String, password: String): BonBonResult<BonBonClaimResponse> {
        claimTokens += token
        return claimHandler(token, email, password)
    }

    override suspend fun logout(token: String) {
        logouts += token
    }

    // Push-Zustellwege
    var pushStatusResult: BonBonResult<BonBonPushStatus> = BonBonResult.Ok(BonBonPushStatus(fcm = false))
    var pushRegisterResult: suspend (BonBonPushRegistration) -> BonBonResult<BonBonPushRegistered> = { BonBonResult.Ok(BonBonPushRegistered("sub1")) }
    val pushRegistrations = mutableListOf<Pair<String, BonBonPushRegistration>>()
    val pushDeletes = mutableListOf<Pair<String, String>>()

    override suspend fun pushStatus(token: String): BonBonResult<BonBonPushStatus> = pushStatusResult

    override suspend fun registerPush(token: String, body: BonBonPushRegistration): BonBonResult<BonBonPushRegistered> {
        pushRegistrations += token to body
        return pushRegisterResult(body)
    }

    override suspend fun deletePush(token: String, deviceId: String): BonBonResult<BonBonOk> {
        pushDeletes += token to deviceId
        return BonBonResult.Ok(BonBonOk())
    }
}

/** Repository mit allen Fakes, steuerbarer Uhr und Online-Schalter. */
class RepoFixture {
    val api = FakeBonBonApi()
    val storage = FakeStorage()
    val dao = FakeDao()
    var clock = START_CLOCK_MS
    var online = true
    var assertionCalls = 0
    var partner: PartnerResponse = TEST_PARTNER

    val repo = VoucherRepository(
        assertions = {
            assertionCalls++
            BonBonAssertionResult.Ok(BonBonAssertionResponse("assertion-$assertionCalls", "https://bonbon.test", partner.partnerId, partner.pairedAt))
        },
        storage = storage,
        dao = dao,
        isOnline = { online },
        apiFor = { api },
        now = { clock }
    )
}
