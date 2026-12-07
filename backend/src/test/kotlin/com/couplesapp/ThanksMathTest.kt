package com.couplesapp

import com.couplesapp.routes.ThanksMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThanksMathTest {
    @Test fun `den Text sieht man erst nach dem Auffalten`() {
        assertEquals("Danke!", ThanksMath.visibleText(mine = true, read = false, text = "Danke!"))
        assertEquals("", ThanksMath.visibleText(mine = false, read = false, text = "Danke!"))
        assertEquals("Danke!", ThanksMath.visibleText(mine = false, read = true, text = "Danke!"))
    }

    @Test fun `zuruecknehmen nur den eigenen, noch gefalteten Zettel`() {
        assertTrue(ThanksMath.canWithdraw(mine = true, read = false))
        assertFalse(ThanksMath.canWithdraw(mine = true, read = true))
        assertFalse(ThanksMath.canWithdraw(mine = false, read = false))
    }

    @Test fun `auffalten und Herz nur bei Zetteln an mich`() {
        assertTrue(ThanksMath.canAnswer(mine = false))
        assertFalse(ThanksMath.canAnswer(mine = true))
    }

    @Test fun `Grenzen und Farben`() {
        assertEquals(140, ThanksMath.TEXT_MAX)
        assertEquals(10, ThanksMath.PER_DAY)
        assertEquals(listOf("honey", "rose", "sage", "sky", "lilac"), ThanksMath.COLORS)
        // Die Farbe passt in die Spalte (varchar 8)
        assertTrue(ThanksMath.COLORS.all { it.length <= 8 })
    }
}
