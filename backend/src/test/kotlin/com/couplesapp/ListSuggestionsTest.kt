package com.couplesapp

import com.couplesapp.routes.ListSuggestions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListSuggestionsTest {
    @Test
    fun `Vorschlaege gibt es nur fuer Date-Ideen und Bucket List, je Sprache gleich viele`() {
        for (kind in listOf("dates", "bucket")) {
            val de = ListSuggestions.forKind(kind, "de"); val en = ListSuggestions.forKind(kind, "en")
            assertTrue(de.size >= 10); assertEquals(de.size, en.size)
            assertTrue(de.all { it.length in 3..200 } && en.all { it.length in 3..200 })
            assertEquals(de.size, de.toSet().size)
        }
        assertTrue(ListSuggestions.forKind("wish", "de").isEmpty())
        assertTrue(ListSuggestions.forKind("free", "de").isEmpty())
    }

    @Test
    fun `unbekannte Sprache faellt auf Englisch zurueck`() {
        assertEquals(ListSuggestions.forKind("dates", "en"), ListSuggestions.forKind("dates", "fr"))
    }
}
