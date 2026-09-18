package de.nicgeon.couplesapp.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * Cache-first-Muster: liest zuerst [query] (Room), stößt dann einmal [fetch]
 * (Server) an und schreibt einen Erfolg über [saveFetchResult] zurück in die
 * lokale Quelle - von der [query] automatisch neu emittiert. Schlägt [fetch]
 * fehl, bleiben die zuletzt gecachten Daten als [Resource.Error]-Payload
 * erhalten statt durch einen leeren Fehlerzustand ersetzt zu werden.
 */
fun <T> networkBoundResource(
    query: () -> Flow<T?>,
    fetch: suspend () -> Result<T>,
    saveFetchResult: suspend (T) -> Unit
): Flow<Resource<T>> = flow {
    val cached = query().first()
    emit(Resource.Loading(cached))

    val fetchResult = fetch()
    fetchResult.onSuccess { saveFetchResult(it) }
    val error = fetchResult.exceptionOrNull()?.message

    emitAll(
        query().map { latest ->
            when {
                latest != null -> Resource.Success(latest)
                error != null -> Resource.Error(error, null)
                else -> Resource.Loading(null)
            }
        }
    )
}
