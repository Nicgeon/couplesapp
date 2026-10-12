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
        if (!allowPrivate && addresses.any { isForbidden(it) }) return Check.Bad("Diese Adresse ist nicht erlaubt.")
        return Check.Ok
    }

    fun isForbidden(a: InetAddress): Boolean {
        if (a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress) return true
        val b = a.address
        if (b.size == 4) {
            val first = b[0].toInt() and 0xFF
            val second = b[1].toInt() and 0xFF
            if (first == 0) return true // 0.0.0.0/8
            if (first == 100 && second in 64..127) return true // Carrier-NAT 100.64.0.0/10
            if (first == 169 && second == 254) return true // Link-Local inkl. Cloud-Metadaten
            if (first >= 240) return true // reserviert
        } else if (b.size == 16) {
            if ((b[0].toInt() and 0xFE) == 0xFC) return true // Unique Local fc00::/7
            // IPv4-gemappt (::ffff:a.b.c.d): wie die IPv4-Adresse behandeln
            if (b.take(10).all { it == 0.toByte() } && b[10] == 0xFF.toByte() && b[11] == 0xFF.toByte()) {
                return isForbidden(InetAddress.getByAddress(b.copyOfRange(12, 16)))
            }
        }
        return false
    }
}
