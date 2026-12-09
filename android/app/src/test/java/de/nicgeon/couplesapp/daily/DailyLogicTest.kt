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

    @Test fun `Fragen von damals nennen die Monate seit dem ersten Fragen, gerundet`() {
        assertEquals(9, repeatMonths("2026-03-12", "2026-12-08"))
        assertEquals(8, repeatMonths("2026-03-12", "2026-11-20"))
        assertEquals(6, repeatMonths("2026-06-01", "2026-12-01"))
        assertEquals(1, repeatMonths("2026-12-01", "2026-12-05"))
        assertNull(repeatMonths("kaputt", "2026-12-05"))
    }

    @Test fun `Stufe einer Frage von damals`() {
        assertEquals(RepeatStage.ANSWER, repeatStage(null, null))
        assertEquals(RepeatStage.ANSWER, repeatStage(null, "x"))
        assertEquals(RepeatStage.WAITING, repeatStage("ich", null))
        assertEquals(RepeatStage.BOTH, repeatStage("ich", "du"))
    }
}
