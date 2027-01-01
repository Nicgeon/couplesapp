package de.nicgeon.couplesapp.memories

import de.nicgeon.couplesapp.core.network.PhotoItem
import de.nicgeon.couplesapp.core.network.PhotoListResponse
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoPagesTest {
    private var all = (1..250).map { photo(it) }
    private var fetches = 0
    private var offline = false
    private var old = false
    private fun photo(i: Int) = PhotoItem("p$i", "2026-01-01T00:00:00Z".let { java.time.Instant.parse(it).minusSeconds(i * 60L).toString() })

    private val pages = PhotoPages { before ->
        fetches++
        yield()
        if (offline) Result.failure(java.io.IOException("offline"))
        else {
            val rest = all.filter { before == null || it.takenAt < before }
            Result.success(PhotoListResponse(rest.take(100), rest.size > 100, if (old) null else all.size))
        }
    }

    @Test fun `die Gesamtzahl steht schon nach der ersten Seite da`() = runBlocking {
        pages.reload()
        assertEquals(100, pages.items.size); assertEquals(250, pages.count); assertTrue(pages.hasMore)
    }

    @Test fun `ein aelterer Server nennt keine Zahl, am Ende steht sie trotzdem fest`() = runBlocking {
        old = true; pages.reload()
        assertNull(pages.count)
        pages.loadMore(); pages.loadMore()
        assertEquals(250, pages.count)
    }

    @Test fun `Weiterwischen laedt bis zum aeltesten Foto, ohne Luecke und ohne Doppelte`() = runBlocking {
        pages.reload()
        while (pages.hasMore) pages.loadMore()
        assertEquals(all.map { it.id }, pages.items.map { it.id })
    }

    @Test fun `gleichzeitige Anfragen holen die Seite nur einmal`() = runBlocking {
        pages.reload()
        List(3) { async { pages.loadMore() } }.awaitAll()
        assertEquals(200, pages.items.size); assertEquals(2, fetches)
    }

    @Test fun `ohne Netz bleibt der Stand, danach geht es weiter`() = runBlocking {
        pages.reload()
        offline = true
        assertTrue(pages.loadMore().isFailure); assertTrue(pages.reload().isFailure)
        assertEquals(100, pages.items.size); assertTrue(pages.hasMore)
        offline = false
        assertTrue(pages.loadMore().isSuccess); assertEquals(200, pages.items.size)
    }

    @Test fun `neu laden behaelt, wie weit man schon war`() = runBlocking {
        pages.reload(); pages.loadMore(); pages.loadMore()
        all = listOf(PhotoItem("neu", "2026-02-01T00:00:00Z")) + all
        pages.reload()
        assertEquals(251, pages.items.size); assertEquals("neu", pages.items.first().id); assertFalse(pages.hasMore)
    }
}
