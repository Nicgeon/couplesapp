package com.couplesapp

import com.couplesapp.db.SEED_PACKS
import com.couplesapp.db.SEED_PACKS_EN
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Die Sprachfassungen der Quiz-Pakete müssen deckungsgleich sein: Nur dann gilt die Antwort „Frage 3, Antwort 2“ in beiden Sprachen (siehe QuizLinks). */
class QuizSeedTest {
    @Test fun `jedes deutsche Paket hat eine englische Fassung mit gleichem Schluessel`() {
        assertEquals(SEED_PACKS.map { it.key }, SEED_PACKS_EN.map { it.key })
        assertEquals(SEED_PACKS.size, SEED_PACKS.map { it.key }.toSet().size, "Schluessel muessen eindeutig sein")
    }

    @Test fun `Fragen und Antworten stehen in beiden Sprachen an derselben Stelle`() {
        SEED_PACKS.zip(SEED_PACKS_EN).forEach { (de, en) ->
            assertEquals(de.questions.size, en.questions.size, "Anzahl der Fragen in ${de.key}")
            de.questions.zip(en.questions).forEachIndexed { i, (qd, qe) ->
                assertEquals(qd.options.size, qe.options.size, "Anzahl der Antworten in ${de.key} Frage ${i + 1}")
            }
        }
    }

    @Test fun `Sprache der Fassungen stimmt`() {
        assertTrue(SEED_PACKS.all { it.language == "de" })
        assertTrue(SEED_PACKS_EN.all { it.language == "en" })
    }
}
