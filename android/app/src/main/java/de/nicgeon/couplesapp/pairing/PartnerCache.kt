package de.nicgeon.couplesapp.pairing

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import de.nicgeon.couplesapp.core.network.PartnerResponse
import kotlinx.coroutines.flow.Flow

/** Es gibt höchstens einen Partner - feste id=0 statt einer echten Fremdreferenz. */
@Entity(tableName = "partner_cache")
data class PartnerCacheEntity(
    @PrimaryKey val id: Int = 0,
    val partnerId: String,
    val email: String,
    val displayName: String?,
    val pairedAt: String,
    val anniversaryDate: String?,
    val nickname: String? = null,
    val gameLanguage: String? = null
)

@Dao
interface PartnerDao {
    @Upsert
    suspend fun upsert(entity: PartnerCacheEntity)

    @Query("SELECT * FROM partner_cache WHERE id = 0")
    fun observe(): Flow<PartnerCacheEntity?>

    @Query("DELETE FROM partner_cache")
    suspend fun clear()
}

internal fun PartnerCacheEntity.toResponse() = PartnerResponse(
    partnerId = partnerId,
    email = email,
    displayName = displayName,
    pairedAt = pairedAt,
    anniversaryDate = anniversaryDate,
    nickname = nickname,
    gameLanguage = gameLanguage
)

internal fun PartnerResponse.toEntity() = PartnerCacheEntity(
    partnerId = partnerId,
    email = email,
    displayName = displayName,
    pairedAt = pairedAt,
    anniversaryDate = anniversaryDate,
    nickname = nickname,
    gameLanguage = gameLanguage
)
