package de.nicgeon.couplesapp.pairing

import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PartnerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * Cache-first für den Partner-Status - dieselbe Besonderheit wie bei Mood:
 * PartnerStatus.None ist ein bestätigter Zustand, kein "noch nichts geladen".
 */
class PairingRepository(private val apiClient: ApiClient, private val partnerDao: PartnerDao) {

    fun observePartnerStatus(token: String): Flow<Resource<PartnerStatus>> = flow {
        val cached = partnerDao.observe().first()?.let { PartnerStatus.Found(it.toResponse()) }
        emit(Resource.Loading(cached))

        val fresh = apiClient.partnerStatus(token)
        when (fresh) {
            is PartnerStatus.Found -> partnerDao.upsert(fresh.partner.toEntity())
            is PartnerStatus.None -> partnerDao.clear()
            else -> Unit
        }

        emitAll(
            partnerDao.observe().map { entity ->
                val current = entity?.let { PartnerStatus.Found(it.toResponse()) }
                when {
                    current != null -> Resource.Success(current)
                    fresh is PartnerStatus.None -> Resource.Success(PartnerStatus.None)
                    fresh is PartnerStatus.Error -> Resource.Error(fresh.message, null)
                    else -> Resource.Loading(null)
                }
            }
        )
    }

    /** Nach einer erfolgreichen Join/Unpair-Aktion den Cache sofort passend nachziehen, statt auf den nächsten Fetch zu warten. */
    suspend fun onPartnerFound(status: PartnerStatus.Found) {
        partnerDao.upsert(status.partner.toEntity())
    }

    suspend fun onUnpaired() {
        partnerDao.clear()
    }
}
