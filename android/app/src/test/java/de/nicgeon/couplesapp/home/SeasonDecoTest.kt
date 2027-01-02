package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Saisonale Dekoration: wann was hängt, der eigene Schalter, der Vorrang des Jahrestags und der Kopfschmuck. */
class SeasonDecoTest {
    private fun d(m: Int, day: Int, y: Int = 2027) = LocalDate.of(y, m, day)
    private val before = SeasonDeco(Season.VALENTINE)
    private val day = SeasonDeco(Season.VALENTINE, full = true)

    @Test fun `Valentinstag - zwei Tage vorher ein Teil, am Tag alles, danach nichts`() {
        assertEquals(SeasonDeco(), SeasonDeco.on(d(2, 11)))
        assertEquals(before, SeasonDeco.on(d(2, 12)))
        assertEquals(before, SeasonDeco.on(d(2, 13)))
        assertEquals(day, SeasonDeco.on(d(2, 14)))
        assertEquals(SeasonDeco(), SeasonDeco.on(d(2, 15)))
        assertEquals(day, SeasonDeco.on(d(2, 14, 2028)))
        assertTrue(before.has(Season.VALENTINE)); assertFalse(before.isDay(Season.VALENTINE)); assertTrue(day.isDay(Season.VALENTINE))
    }

    @Test fun `im uebrigen Jahr haengt nichts`() {
        var date = d(1, 1)
        val days = mutableListOf<LocalDate>()
        while (date.year == 2027) { if (SeasonDeco.on(date).active) days += date; date = date.plusDays(1) }
        assertEquals(listOf(d(2, 12), d(2, 13), d(2, 14)), days)
    }

    @Test fun `eigener Schalter, und der Jahrestag geht vor`() {
        assertEquals(day, SeasonDeco.of(d(2, 14), enabled = true, AnniversaryDeco()))
        assertEquals(SeasonDeco(), SeasonDeco.of(d(2, 14), enabled = false, AnniversaryDeco()))
        for (stage in 1..3) assertEquals(SeasonDeco(), SeasonDeco.of(d(2, 14), enabled = true, AnniversaryDeco(stage, 2)))
    }

    @Test fun `Kopfschmuck - Hut am Jahrestag, Haarreif am Valentinstag, sonst nichts`() {
        assertEquals(HeadDeco.PARTY_HAT, HeadDeco.of(AnniversaryDeco(3, 1), SeasonDeco()))
        assertEquals(HeadDeco.NONE, HeadDeco.of(AnniversaryDeco(2, 1), SeasonDeco()))
        assertEquals(HeadDeco.HEART_BAND, HeadDeco.of(AnniversaryDeco(), day))
        assertEquals(HeadDeco.NONE, HeadDeco.of(AnniversaryDeco(), before))
    }

    @Test fun `der Haarreif verdeckt kein gekauftes Stueck auf dem Kopf`() {
        for (o in listOf("crown", "beanie", "wreath", "bow")) assertEquals(o, HeadDeco.NONE, HeadDeco.HEART_BAND.withOutfit(o))
        for (o in listOf("none", "scarf", "collar", "shades", "glasses")) assertEquals(o, HeadDeco.HEART_BAND, HeadDeco.HEART_BAND.withOutfit(o))
        assertEquals(HeadDeco.PARTY_HAT, HeadDeco.PARTY_HAT.withOutfit("crown"))
    }
}
