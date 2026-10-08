package de.nicgeon.couplesapp.voucher

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Lokale Kopie der BonBon-Gutscheine. Die Flags (isGiver, can*) gelten für die betrachtende Person,
 * deshalb gehört jede Zeile zu (viewerId, groupId) - nach einem Konto- oder Paarwechsel werden
 * fremde Zeilen nie angezeigt, auch wenn sie noch nicht aufgeräumt sind. Namen werden bewusst nicht
 * gespeichert (siehe BonBonDto.kt).
 */
@Entity(tableName = "voucher_cache")
data class VoucherCacheEntity(
    @PrimaryKey val id: String,
    val viewerId: String,
    val groupId: String,
    val title: String,
    val description: String,
    val emoji: String,
    val theme: String,
    val validUntil: String?,
    val status: String,
    val createdAt: Long,
    val requestedAt: Long?,
    val redeemedAt: Long?,
    val expired: Boolean,
    val isGiver: Boolean,
    val isRecipient: Boolean,
    val canRedeem: Boolean,
    val canWithdraw: Boolean,
    val canConfirm: Boolean,
    val canDecline: Boolean,
    val canCancel: Boolean
)

@Dao
abstract class VoucherDao {
    @Query("SELECT * FROM voucher_cache WHERE viewerId = :viewerId AND groupId = :groupId ORDER BY createdAt DESC")
    abstract fun observe(viewerId: String, groupId: String): Flow<List<VoucherCacheEntity>>

    @Upsert
    abstract suspend fun upsert(entity: VoucherCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(rows: List<VoucherCacheEntity>)

    @Query("DELETE FROM voucher_cache")
    abstract suspend fun clear()

    /** Eine Transaktion: Beobachter sehen nie die leere Zwischenliste. */
    @Transaction
    open suspend fun replaceAll(rows: List<VoucherCacheEntity>) {
        clear()
        insertAll(rows)
    }
}

internal fun BonBonVoucher.toEntity(viewerId: String) = VoucherCacheEntity(
    id = id,
    viewerId = viewerId,
    groupId = groupId,
    title = title,
    description = description.orEmpty(),
    emoji = emoji,
    theme = theme,
    validUntil = validUntil,
    status = status,
    createdAt = createdAt,
    requestedAt = requestedAt,
    redeemedAt = redeemedAt,
    expired = expired,
    isGiver = isGiver,
    isRecipient = isRecipient,
    canRedeem = can.redeem,
    canWithdraw = can.withdraw,
    canConfirm = can.confirm,
    canDecline = can.decline,
    canCancel = can.cancel
)

internal fun VoucherCacheEntity.toVoucher() = Voucher(
    id = id,
    title = title,
    description = description,
    emoji = emoji,
    theme = VoucherTheme.fromWire(theme),
    validUntil = validUntil,
    status = VoucherStatus.fromWire(status),
    createdAt = createdAt,
    requestedAt = requestedAt,
    redeemedAt = redeemedAt,
    expired = expired,
    isGiver = isGiver,
    isRecipient = isRecipient,
    can = VoucherCan(canRedeem, canWithdraw, canConfirm, canDecline, canCancel)
)
