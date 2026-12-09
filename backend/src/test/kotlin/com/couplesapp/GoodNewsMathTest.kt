package com.couplesapp

import com.couplesapp.photos.Mp4Info
import com.couplesapp.routes.GoodNewsMath
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GoodNewsMathTest {
    private fun box(type: String, body: ByteArray, large: Boolean = false): ByteArray {
        val out = ByteArrayOutputStream()
        val d = DataOutputStream(out)
        if (large) { d.writeInt(1); d.writeBytes(type); d.writeLong(16L + body.size) } else { d.writeInt(8 + body.size); d.writeBytes(type) }
        d.write(body)
        return out.toByteArray()
    }

    private fun mvhd(version: Int, timescale: Long, duration: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val d = DataOutputStream(out)
        d.writeInt(version shl 24)
        if (version == 1) { d.writeLong(0); d.writeLong(0); d.writeInt(timescale.toInt()); d.writeLong(duration) }
        else { d.writeInt(0); d.writeInt(0); d.writeInt(timescale.toInt()); d.writeInt(duration.toInt()) }
        d.write(ByteArray(80))
        return box("mvhd", out.toByteArray())
    }

    private fun mp4(moov: ByteArray, mdatFirst: Boolean = false): ByteArray {
        val ftyp = box("ftyp", "isom\u0000\u0000\u0002\u0000isomiso2mp41".toByteArray(Charsets.ISO_8859_1))
        val mdat = box("mdat", ByteArray(1000) { it.toByte() })
        return if (mdatFirst) ftyp + mdat + moov else ftyp + moov + mdat
    }

    @Test fun `Dauer aus mvhd, Version 0 und 1, moov vor oder hinter den Daten`() {
        assertEquals(12_000, Mp4Info.durationMs(mp4(box("moov", mvhd(0, 1000, 12_000)))))
        assertEquals(19_500, Mp4Info.durationMs(mp4(box("moov", mvhd(0, 90_000, 1_755_000)), mdatFirst = true)))
        assertEquals(20_000, Mp4Info.durationMs(mp4(box("moov", box("udta", ByteArray(5)) + mvhd(1, 600, 12_000)))))
        assertEquals(3_000, Mp4Info.durationMs(mp4(box("moov", mvhd(0, 1000, 3000), large = true))))
    }

    @Test fun `Kein MP4 oder kaputte Kästen geben null`() {
        assertNull(Mp4Info.durationMs(ByteArray(0)))
        assertNull(Mp4Info.durationMs("GIF89a......".toByteArray()))
        assertNull(Mp4Info.durationMs(mp4(box("free", ByteArray(10)))))
        val broken = mp4(box("moov", mvhd(0, 1000, 5000)))
        broken[broken.size - 1000 - 8 - 3] = 0x7F // Größe des mdat-Kastens zerstört
        assertNotNull(Mp4Info.durationMs(broken)) // moov steht davor und bleibt lesbar
        val cut = mp4(box("moov", mvhd(0, 1000, 5000))).copyOf(40)
        assertNull(Mp4Info.durationMs(cut))
        assertNull(Mp4Info.durationMs(mp4(box("moov", mvhd(0, 0, 5000)))))
        assertNull(Mp4Info.durationMs(mp4(box("moov", mvhd(2, 1000, 5000)))))
    }

    @Test fun `Video-Prüfung nennt Größe, Format und Länge`() {
        assertNull(GoodNewsMath.videoProblem(mp4(box("moov", mvhd(0, 1000, 20_400)))))
        assertEquals("Das Video ist zu lang (höchstens 20 Sekunden)", GoodNewsMath.videoProblem(mp4(box("moov", mvhd(0, 1000, 21_000)))))
        assertEquals("Das ist kein lesbares MP4-Video", GoodNewsMath.videoProblem("nicht mal ein Video".toByteArray()))
        assertEquals("Das Video ist zu groß (höchstens 12 MB)", GoodNewsMath.videoProblem(ByteArray(GoodNewsMath.VIDEO_MAX_BYTES + 1)))
    }

    @Test fun `Antworten nur auf Nachrichten an mich und nur einmal`() {
        assertTrue(GoodNewsMath.canReply(mine = false, replied = false))
        assertFalse(GoodNewsMath.canReply(mine = true, replied = false))
        assertFalse(GoodNewsMath.canReply(mine = false, replied = true))
    }

    @Test fun `Die Story läuft bis zu ihrem Ablauf`() {
        val now = Instant.parse("2026-12-09T12:00:00Z")
        assertTrue(GoodNewsMath.storyActive(now.plusSeconds(1), now))
        assertFalse(GoodNewsMath.storyActive(now, now))
        assertFalse(GoodNewsMath.storyActive(null, now))
        assertEquals(24, GoodNewsMath.STORY_TTL.toHours())
    }
}
