package de.nicgeon.couplesapp.pairing

import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.core.network.PartnerStatus
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Cache-first für den Partner-Status - dieselbe Besonderheit wie bei Mood:
 * PartnerStatus.None ist ein bestätigter Zustand, kein "noch nichts geladen".
 *
 * Hier merkt die App auch, dass eine Beziehung zu Ende ist oder eine neue begonnen hat (auch wenn die andere Person getrennt hat): Dann leert [clearCouple] den
 * Zwischenspeicher, und [onCoupleEnded] räumt danach auf, was sonst noch zum Paar gehört.
 */
class PairingRepository(
    private val apiClient: ApiClient,
    private val partnerDao: PartnerDao,
    private val clearCouple: suspend (ended: Boolean) -> Unit = {},
    private val onCoupleEnded: () -> Unit = {}
) {
    // Mehrere Seiten beobachten den Partner zugleich: Vergleichen und Merken gehören zusammen, sonst räumte eine zweite nach der ersten noch einmal auf
    private val lock = Mutex()

    /** Läuft zu Ende, auch wenn die Seite inzwischen verlassen wird: Sonst wäre der neue Partner gemerkt, aber das Aufräumen verloren. */
    private suspend fun remember(partner: PartnerResponse?) = withContext(NonCancellable) {
        val ended = lock.withLock {
            val ended = coupleEnded(partnerDao.observe().first(), partner)
            // Ohne Partner immer: Ältere Fassungen haben nach dem Trennen Reste liegen gelassen
            if (ended || partner == null) clearCouple(ended)
            if (partner == null) partnerDao.clear() else partnerDao.upsert(partner.toEntity())
            ended
        }
        if (ended) onCoupleEnded()
    }

    fun observePartnerStatus(token: String): Flow<Resource<PartnerStatus>> = flow {
        val cached = partnerDao.observe().first()?.let { PartnerStatus.Found(it.toResponse()) }
        emit(Resource.Loading(cached))

        val fresh = apiClient.partnerStatus(token)
        when (fresh) {
            is PartnerStatus.Found -> remember(fresh.partner)
            is PartnerStatus.None -> remember(null)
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
        remember(status.partner)
    }

    suspend fun onUnpaired() {
        remember(null)
    }
}
