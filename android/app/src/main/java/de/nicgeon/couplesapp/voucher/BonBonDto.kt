package de.nicgeon.couplesapp.voucher

import kotlinx.serialization.Serializable

/**
 * DTOs für die BonBon-API (Gutscheine). Namen (fromName, toName, ...) werden bewusst nicht
 * übernommen: BonBon aktualisiert sie nur beim Token-Austausch, die App zeigt stattdessen
 * "Von dir" / den Anzeigenamen des Partners aus der couplesapp. Unbekannte Felder werden ignoriert.
 */

@Serializable
data class BonBonCan(
    val redeem: Boolean = false,
    val withdraw: Boolean = false,
    val confirm: Boolean = false,
    val decline: Boolean = false,
    val cancel: Boolean = false
)

@Serializable
data class BonBonVoucher(
    val id: String,
    val groupId: String,
    val title: String,
    val description: String? = null,
    val emoji: String,
    val theme: String,
    val validUntil: String? = null,
    val status: String,
    val createdAt: Long,
    val requestedAt: Long? = null,
    val redeemedAt: Long? = null,
    val expired: Boolean = false,
    val isGiver: Boolean = false,
    val isRecipient: Boolean = false,
    val can: BonBonCan = BonBonCan()
)

@Serializable
data class BonBonVouchersResponse(val vouchers: List<BonBonVoucher> = emptyList())

@Serializable
data class BonBonVoucherResponse(val voucher: BonBonVoucher)

@Serializable
data class BonBonCreated(val id: String)

@Serializable
data class BonBonCreateVoucherRequest(
    val title: String,
    val description: String? = null,
    val emoji: String,
    val theme: String,
    val validUntil: String? = null,
    val toUserId: String
)

@Serializable
data class BonBonSsoRequest(val assertion: String)

@Serializable
data class BonBonUser(val id: String, val displayName: String = "")

@Serializable
data class BonBonSsoResponse(
    val token: String,
    val expiresAt: Long,
    val user: BonBonUser,
    val groupId: String,
    val partnerUserId: String
)

@Serializable
data class BonBonPushStatus(val fcm: Boolean = false, val unifiedpush: Boolean = true)

@Serializable
data class BonBonPushKeys(val p256dh: String, val auth: String)

@Serializable
data class BonBonPushRegistration(
    val type: String,
    val target: String,
    val deviceId: String,
    val keys: BonBonPushKeys? = null
)

@Serializable
data class BonBonPushRegistered(val id: String = "")

@Serializable
data class BonBonOk(val ok: Boolean = true)

@Serializable
data class BonBonMeUser(val id: String, val email: String? = null, val displayName: String? = null)

/** BonBon antwortet auch bei ungültigem Token mit 200 und `user: null`. */
@Serializable
data class BonBonMeResponse(val user: BonBonMeUser? = null)

@Serializable
data class BonBonClaimRequest(val email: String, val password: String)

@Serializable
data class BonBonClaimResponse(val ok: Boolean = false, val email: String? = null)

@Serializable
data class BonBonError(val error: String? = null)
