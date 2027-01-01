package de.nicgeon.couplesapp.memories

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.core.network.PhotoListResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Die geladenen Fotos der Erinnerungen, seitenweise vom neuesten zum ältesten. Zeitleiste und Vollbild-Ansicht teilen sich diesen Stand: Wer in der
 * Ansicht in die Vergangenheit wischt, lädt damit auch die Zeitleiste nach. Es läuft immer nur ein Abruf, und kein Foto steht doppelt darin.
 */
class PhotoPages(private val fetch: suspend (before: String?) -> Result<PhotoListResponse>) {
    val items = mutableStateListOf<PhotoItem>()
    var hasMore by mutableStateOf(false)
        private set
    private var total by mutableStateOf<Int?>(null)
    private val lock = Mutex()

    /** Wie viele Fotos es insgesamt gibt; null, wenn der Server es nicht sagt (älterer Stand) und noch nicht alle geladen sind. */
    val count: Int? get() = total?.coerceAtLeast(items.size) ?: items.size.takeIf { !hasMore }

    /** Von vorn laden, mindestens so weit, wie schon geladen war: sonst verlöre die offene Ansicht ihr Foto. Der alte Stand bleibt, bis der neue da ist. */
    suspend fun reload(): Result<Unit> = lock.withLock {
        val target = items.size
        val fresh = LinkedHashMap<String, PhotoItem>()
        var page = fetch(null).getOrElse { return@withLock failed(it) }
        while (true) {
            page.items.forEach { fresh.putIfAbsent(it.id, it) }
            if (!page.hasMore || page.items.isEmpty() || fresh.size >= target) break
            page = fetch(page.items.last().takenAt).getOrElse { return@withLock failed(it) }
        }
        items.clear()
        items.addAll(fresh.values)
        hasMore = page.hasMore && page.items.isNotEmpty()
        total = page.total
        Result.success(Unit)
    }

    /** Die nächste Seite anhängen. Wartet schon ein Abruf, zählt dessen Ergebnis: [loaded] ist die Anzahl, die der Aufrufer gesehen hat. */
    suspend fun loadMore(loaded: Int = items.size): Result<Unit> = lock.withLock {
        if (!hasMore || items.size > loaded) return@withLock Result.success(Unit)
        val page = fetch(items.lastOrNull()?.takenAt).getOrElse { return@withLock failed(it) }
        val known = items.mapTo(HashSet()) { it.id }
        items.addAll(page.items.filter { known.add(it.id) })
        hasMore = page.hasMore && page.items.isNotEmpty()
        page.total?.let { total = it }
        Result.success(Unit)
    }

    private fun failed(e: Throwable): Result<Unit> = if (e is CancellationException) throw e else Result.failure(e)

    companion object {
        /** So viele Fotos vor dem letzten geladenen holt die Ansicht beim Wischen schon die nächste Seite. */
        const val AHEAD = 12
    }
}
