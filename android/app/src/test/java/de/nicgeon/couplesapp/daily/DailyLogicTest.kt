package de.nicgeon.couplesapp.daily

import de.nicgeon.couplesapp.TestStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class DailyLogicTest {
    @Before fun setUp() = TestStrings.install()

    @Test fun `Wer die eigene Frage geschrieben hat, steht über der Frage`() {
        assertNull(ownQuestionLabel(false, null, "Ben"))
        assertNull(ownQuestionLabel(false, "me", "Ben"))
        assertEquals("Deine Frage", ownQuestionLabel(true, "me", "Ben"))
        assertEquals("Frage von Ben", ownQuestionLabel(true, "partner", "Ben"))
    }

    @Test fun `Eingabe wird bereinigt wie auf dem Server`() {
        assertEquals("Was war dein schönster Moment?", cleanOwnQuestion("  Was\n\nwar  dein\tschönster Moment?  "))
        assertEquals("", cleanOwnQuestion("   \n\t "))
        assertEquals("AB", cleanOwnQuestion("A\u0000B"))
    }

    @Test fun `Die Länge zählt Zeichen, nicht Bytes, und schneidet nie ein Emoji durch`() {
        assertEquals(200, cleanOwnQuestion("x".repeat(250)).length)
        val emojis = "💜".repeat(210)
        val cut = cleanOwnQuestion(emojis)
        assertEquals(200, cut.codePointCount(0, cut.length))
        assertEquals("abc", cleanOwnQuestion("abcdef", 3))
    }

    @Test fun `Wie viele Fragen noch Platz haben`() {
        assertEquals(5, ownQuestionsLeft(0, 5))
        assertEquals(1, ownQuestionsLeft(4, 5))
        assertEquals(0, ownQuestionsLeft(5, 5))
        assertEquals(0, ownQuestionsLeft(9, 5))
    }
}
