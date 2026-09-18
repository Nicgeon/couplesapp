package de.nicgeon.couplesapp.core.data

/**
 * Wrapper um Daten aus [networkBoundResource]: Loading/Error tragen die
 * zuletzt gecachten Daten mit sich, damit die UI fast nie einen leeren
 * Zustand zeigen muss, nur weil ein Refresh läuft oder fehlgeschlagen ist.
 */
sealed class Resource<T> {
    abstract val data: T?

    data class Loading<T>(override val data: T?) : Resource<T>()
    data class Success<T>(override val data: T) : Resource<T>()
    data class Error<T>(val message: String, override val data: T?) : Resource<T>()
}
