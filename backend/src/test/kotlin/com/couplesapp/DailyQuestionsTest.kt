package com.couplesapp

import com.couplesapp.db.DAILY_QUESTIONS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DailyQuestionsTest {
    @Test
    fun `Schluessel sind eindeutig und Texte in beiden Sprachen vorhanden`() {
        assertEquals(DAILY_QUESTIONS.size, DAILY_QUESTIONS.map { it.key }.toSet().size)
        DAILY_QUESTIONS.forEach { q ->
            listOf("de", "en").forEach { lang ->
                val text = q.texts[lang]
                assertTrue(!text.isNullOrBlank(), "${q.key} fehlt $lang")
                assertTrue(text!!.length <= 400, "${q.key} $lang zu lang")
            }
        }
    }

    @Test
    fun `Es gibt genug Fragen und Kategorien`() {
        assertTrue(DAILY_QUESTIONS.size >= 100)
        assertTrue(DAILY_QUESTIONS.map { it.category }.toSet().size >= 6)
    }

    @Test
    fun `Texte aller Fragen sind unterschiedlich`() {
        assertEquals(DAILY_QUESTIONS.size, DAILY_QUESTIONS.map { it.texts["de"] }.toSet().size)
    }
}
