package de.nicgeon.couplesapp.core.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordFitTextTest {
    @Test fun `Umbruch mitten im Wort wird erkannt`() {
        assertTrue(breaksInsideWord("Himmelblau", 8))
        assertTrue(breaksInsideWord("Wiedergutmachung", 10))
    }

    @Test fun `Umbruch an Leerzeichen oder Bindestrich ist in Ordnung`() {
        assertFalse(breaksInsideWord("Bouclé armchair", 7))
        assertFalse(breaksInsideWord("Bilderrahmen-Set", 13))
        assertFalse(breaksInsideWord("Text", 0))
        assertFalse(breaksInsideWord("Text", 4))
    }
}
