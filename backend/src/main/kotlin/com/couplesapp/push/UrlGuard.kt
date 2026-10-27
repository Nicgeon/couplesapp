package com.couplesapp.push

import java.net.InetAddress
import java.net.URI

/**
 * Schutz vor SSRF: Das Backend ruft Adressen auf, die Nutzer angeben. Erlaubt sind nur https-Adressen ohne Zugangsdaten
 * auf öffentlich erreichbaren Rechnern. `PUSH_ALLOW_HTTP=1` und `PUSH_ALLOW_PRIVATE=1` sind nur für lokale Tests gedacht.
 */
object UrlGuard {
    private val allowHttp get() = System.getenv("PUSH_ALLOW_HTTP") == "1"
    private val allowPrivate get() = System.getenv("PUSH_ALLOW_PRIVATE") == "1"
    const val MAX_URL_LENGTH = 500

    sealed interface Check {
        object Ok : Check
        data class Bad(val message: String) : Check
    }

    /** [allowHttp] und [allowPrivate] überschreiben die Voreinstellung (z. B. für Immich im eigenen Netz, siehe IMMICH_ALLOW_*). */
    fun check(
        url: String,
        allowHttp: Boolean = this.allowHttp,
        allowPrivate: Boolean = this.allowPrivate,
        resolve: (String) -> List<InetAddress> = { host -> InetAddress.getAllByName(host).toList() }
    ): Check {
        if (url.length > MAX_URL_LENGTH) return Check.Bad("Die Adresse ist zu lang.")
        val uri = try { URI(url) } catch (_: Exception) { return Check.Bad("Die Adresse ist ungültig.") }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && !(scheme == "http" && allowHttp)) return Check.Bad("Nur https-Adressen sind erlaubt.")
        if (uri.userInfo != null) return Check.Bad("Zugangsdaten in der Adresse sind nicht erlaubt.")
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return Check.Bad("Die Adresse ist ungültig.")
        val addresses = try { resolve(host) } catch (_: Exception) { return Check.Bad("Die Adresse lässt sich nicht auflösen.") }
        if (addresses.isEmpty()) return Check.Bad("Die Adresse lässt sich nicht auflösen.")
        // Link-Local (dort liegen die Cloud-Metadaten), „alle Adressen“, Multicast und Reserviertes sind nie erlaubt, auch nicht mit allowPrivate:
        // Das Erlauben privater Netze ist für ein Immich im eigenen Netz gedacht, nicht für Dienste, die nur dem Rechner selbst gehören sollen.
        if (addresses.any { isAlwaysForbidden(it) }) return Check.Bad("Diese Adresse ist nicht erlaubt.")
        if (!allowPrivate && addresses.any { isForbidden(it) }) return Check.Bad("Diese Adresse ist nicht erlaubt.")
        return Check.Ok
    }

    /** Adressen, die auch bei erlaubten privaten Netzen verboten bleiben (siehe [check]). */
    fun isAlwaysForbidden(a: InetAddress): Boolean {
        if (a.isAnyLocalAddress || a.isLinkLocalAddress || a.isMulticastAddress) return true
        val b = a.address
        if (b.size == 4) {
            val first = b[0].toInt() and 0xFF
            val second = b[1].toInt() and 0xFF
            if (first == 0) return true // 0.0.0.0/8
            if (first == 169 && second == 254) return true // Link-Local inkl. Cloud-Metadaten
            if (first >= 240) return true // reserviert
        } else if (b.size == 16) {
            embeddedV4(b)?.let { return isAlwaysForbidden(it) }
        }
        return false
    }

    fun isForbidden(a: InetAddress): Boolean {
        if (isAlwaysForbidden(a) || a.isLoopbackAddress || a.isSiteLocalAddress) return true
        val b = a.address
        if (b.size == 4) {
            val first = b[0].toInt() and 0xFF
            val second = b[1].toInt() and 0xFF
            if (first == 100 && second in 64..127) return true // Carrier-NAT 100.64.0.0/10
            if (first == 198 && second in 18..19) return true // Messnetze 198.18.0.0/15
        } else if (b.size == 16) {
            if ((b[0].toInt() and 0xFE) == 0xFC) return true // Unique Local fc00::/7
            embeddedV4(b)?.let { return isForbidden(it) }
        }
        return false
    }

    /**
     * Die IPv4-Adresse, die in einer IPv6-Adresse steckt und über ein Übergangsverfahren erreichbar wäre: IPv4-gemappt (::ffff:a.b.c.d), IPv4-kompatibel
     * (::a.b.c.d), NAT64 (64:ff9b::a.b.c.d) und 6to4 (2002:aabb:ccdd::). Sie wird wie die IPv4-Adresse behandelt; sonst käme man mit einer solchen Adresse an
     * 127.0.0.1 oder 10.0.0.1 vorbei.
     */
    private fun embeddedV4(b: ByteArray): InetAddress? {
        fun zero(range: IntRange) = range.all { b[it] == 0.toByte() }
        val tail = { InetAddress.getByAddress(b.copyOfRange(12, 16)) }
        return when {
            zero(0..9) && b[10] == 0xFF.toByte() && b[11] == 0xFF.toByte() -> tail()
            zero(0..11) && !(zero(12..14) && (b[15] == 0.toByte() || b[15] == 1.toByte())) -> tail() // ::a.b.c.d, ohne :: und ::1
            b[0] == 0.toByte() && b[1] == 0x64.toByte() && b[2] == 0xFF.toByte() && b[3] == 0x9B.toByte() && zero(4..11) -> tail()
            b[0] == 0x20.toByte() && b[1] == 0x02.toByte() -> InetAddress.getByAddress(b.copyOfRange(2, 6))
            else -> null
        }
    }
}
