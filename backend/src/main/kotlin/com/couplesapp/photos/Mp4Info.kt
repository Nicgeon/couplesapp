package com.couplesapp.photos

/**
 * Liest aus einer MP4-Datei nur, was der Server für Video-Stories prüfen muss: ob sie mit einem `ftyp`-Kasten beginnt und wie lang sie ist
 * (`moov` > `mvhd`: Zeitskala und Dauer). Rein und ohne Abhängigkeiten, getestet in `Mp4InfoTest`.
 */
object Mp4Info {
    /** Dauer in Millisekunden; null, wenn die Datei kein MP4 ist oder `moov`/`mvhd` fehlen oder kaputt sind. */
    fun durationMs(data: ByteArray): Long? {
        if (!isMp4(data)) return null
        val moov = findBox(data, 0, data.size, "moov") ?: return null
        val mvhd = findBox(data, moov.first, moov.second, "mvhd") ?: return null
        val p = mvhd.first
        if (p >= mvhd.second) return null
        val version = data[p].toInt() and 0xFF
        val (timescale, duration) = when (version) {
            0 -> if (p + 20 > mvhd.second) return null else u32(data, p + 12) to u32(data, p + 16)
            1 -> if (p + 32 > mvhd.second) return null else u32(data, p + 20) to u64(data, p + 24)
            else -> return null
        }
        if (timescale <= 0 || duration < 0) return null
        return duration * 1000 / timescale
    }

    /** Beginnt die Datei mit einem `ftyp`-Kasten? */
    fun isMp4(data: ByteArray): Boolean = data.size >= 12 && String(data, 4, 4, Charsets.ISO_8859_1) == "ftyp"

    /** Sucht einen Kasten [type] zwischen [from] und [to] (nur diese Ebene); liefert Anfang und Ende seines Inhalts. */
    private fun findBox(data: ByteArray, from: Int, to: Int, type: String): Pair<Int, Int>? {
        var pos = from
        while (pos + 8 <= to) {
            var size = u32(data, pos)
            val name = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            var header = 8
            if (size == 1L) {
                if (pos + 16 > to) return null
                size = u64(data, pos + 8)
                header = 16
            } else if (size == 0L) {
                size = (to - pos).toLong()
            }
            if (size < header || pos + size > to) return null
            if (name == type) return (pos + header) to (pos + size).toInt()
            pos += size.toInt()
        }
        return null
    }

    private fun u32(d: ByteArray, p: Int): Long =
        ((d[p].toLong() and 0xFF) shl 24) or ((d[p + 1].toLong() and 0xFF) shl 16) or ((d[p + 2].toLong() and 0xFF) shl 8) or (d[p + 3].toLong() and 0xFF)

    private fun u64(d: ByteArray, p: Int): Long = (u32(d, p) shl 32) or u32(d, p + 4)
}
