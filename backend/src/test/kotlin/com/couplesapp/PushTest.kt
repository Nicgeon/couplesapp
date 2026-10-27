package com.couplesapp

import com.couplesapp.push.UrlGuard
import com.couplesapp.push.WebPushCrypto
import java.math.BigInteger
import java.net.InetAddress
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPrivateKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebPushCryptoTest {
    private val params: ECParameterSpec = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
    private fun b64(s: String) = WebPushCrypto.decodeB64(s)!!

    @Test
    fun `Testvektor aus RFC 8291 Anhang A`() {
        val asPrivate = KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(1, b64("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")), params))
        val asPublicBytes = b64("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8")
        val uaPublic = b64("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4")
        val ephemeral = KeyPair(publicKeyFrom(asPublicBytes), asPrivate)
        val body = WebPushCrypto.encrypt(
            "When I grow up, I want to be a watermelon".toByteArray(), uaPublic, b64("BTBZMqHH6r4Tts7J_aSIgg"),
            salt = b64("DGv6ra1nlYgDCS1FRnbzlw"), ephemeral = ephemeral
        )
        val expected = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN"
        assertEquals(expected, WebPushCrypto.b64url(body))
    }

    private fun publicKeyFrom(bytes: ByteArray) = KeyFactory.getInstance("EC").generatePublic(
        java.security.spec.ECPublicKeySpec(java.security.spec.ECPoint(BigInteger(1, bytes.copyOfRange(1, 33)), BigInteger(1, bytes.copyOfRange(33, 65))), params)
    )

    @Test
    fun `Verschluesseln und Entschluesseln ergibt den Klartext`() {
        val ua = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val pub = WebPushCrypto.publicBytes(ua.public)
        val auth = ByteArray(16) { it.toByte() }
        val payload = """{"type":"partner_mood"}"""
        val body = WebPushCrypto.encrypt(payload.toByteArray(), pub, auth)
        assertEquals(payload, String(WebPushCrypto.decrypt(body, pub, auth, ua.private)))
        // Zwei Verschlüsselungen derselben Nutzlast unterscheiden sich (zufälliges Salz und Schlüssel)
        assertFalse(body.contentEquals(WebPushCrypto.encrypt(payload.toByteArray(), pub, auth)))
    }

    @Test
    fun `Schluesselpruefung`() {
        val ua = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        assertTrue(WebPushCrypto.isValidP256dh(WebPushCrypto.publicBytes(ua.public)))
        assertFalse(WebPushCrypto.isValidP256dh(ByteArray(65))) // kein Punkt auf der Kurve
        assertFalse(WebPushCrypto.isValidP256dh(ByteArray(10)))
        assertTrue(WebPushCrypto.isValidAuth(ByteArray(16)))
        assertFalse(WebPushCrypto.isValidAuth(ByteArray(15)))
        assertNull(WebPushCrypto.decodeB64("***"))
        assertNotNull(WebPushCrypto.decodeB64("QUJD")) // base64 und base64url werden angenommen
    }
}

class UrlGuardTest {
    private fun ok(url: String, ip: String = "93.184.216.34") = UrlGuard.check(url) { listOf(InetAddress.getByName(ip)) }
    private fun bad(url: String, ip: String = "93.184.216.34") = ok(url, ip) is UrlGuard.Check.Bad

    @Test
    fun `oeffentliche https-Adresse ist erlaubt`() {
        assertEquals(UrlGuard.Check.Ok, ok("https://ntfy.example.org/upABC123"))
        assertEquals(UrlGuard.Check.Ok, ok("https://up.example.org:8443/endpoint?x=1"))
    }

    @Test
    fun `http, Zugangsdaten, zu lange und kaputte Adressen werden abgelehnt`() {
        assertTrue(bad("http://ntfy.example.org/up"))
        assertTrue(bad("ftp://ntfy.example.org/up"))
        assertTrue(bad("https://user:pass@ntfy.example.org/up"))
        assertTrue(bad("https://ntfy.example.org/" + "a".repeat(600)))
        assertTrue(bad("kein url"))
        assertTrue(bad("https:///nur-pfad"))
    }

    @Test
    fun `private, lokale und Metadaten-Adressen werden abgelehnt`() {
        listOf("127.0.0.1", "10.0.0.5", "172.16.3.1", "192.168.1.10", "169.254.169.254", "0.0.0.0", "100.64.1.1", "224.0.0.1", "::1", "fd00::1", "fe80::1", "::ffff:10.0.0.1")
            .forEach { assertTrue(bad("https://x.example.org/e", it), it) }
        assertFalse(bad("https://x.example.org/e", "2606:4700:4700::1111")) // öffentliche IPv6
    }

    @Test
    fun `IPv4 in IPv6-Uebergangsadressen wird wie die IPv4-Adresse behandelt`() {
        // NAT64, 6to4 und IPv4-kompatibel mit Loopback, privatem Netz und Metadaten
        listOf("64:ff9b::7f00:1", "64:ff9b::a00:1", "64:ff9b::a9fe:a9fe", "2002:7f00:1::", "2002:a9fe:a9fe::", "::7f00:1", "::a00:1")
            .forEach { assertTrue(bad("https://x.example.org/e", it), it) }
        // dieselben Übergangsadressen mit einer öffentlichen IPv4-Adresse (93.184.216.34) bleiben erlaubt
        listOf("64:ff9b::5db8:d822", "2002:5db8:d822::").forEach { assertFalse(bad("https://x.example.org/e", it), it) }
    }

    @Test
    fun `private Netze lassen sich erlauben, Link-Local und Metadaten nie`() {
        fun lan(ip: String) = UrlGuard.check("https://immich.example.org/", allowHttp = false, allowPrivate = true) { listOf(InetAddress.getByName(ip)) }
        // Immich im eigenen Netz (und auf dem Rechner selbst, wie in den lokalen Tests)
        listOf("10.0.0.5", "192.168.1.10", "172.16.3.1", "127.0.0.1", "fd00::1", "100.64.1.1").forEach { assertEquals(UrlGuard.Check.Ok, lan(it), it) }
        // aber nie die Cloud-Metadaten, „alle Adressen“, Multicast, Link-Local und Reserviertes, auch nicht über IPv6-Übergangsadressen
        listOf("169.254.169.254", "0.0.0.0", "224.0.0.1", "240.0.0.1", "fe80::1", "::", "64:ff9b::a9fe:a9fe", "2002:a9fe:a9fe::", "::ffff:169.254.169.254")
            .forEach { assertTrue(lan(it) is UrlGuard.Check.Bad, it) }
    }

    @Test
    fun `ein einziger verbotener Treffer bei mehreren Adressen genuegt`() {
        val r = UrlGuard.check("https://x.example.org/e") { listOf(InetAddress.getByName("93.184.216.34"), InetAddress.getByName("10.0.0.1")) }
        assertTrue(r is UrlGuard.Check.Bad)
    }

    @Test
    fun `nicht aufloesbar wird abgelehnt`() {
        assertTrue(UrlGuard.check("https://gibt-es-nicht.example.org/e") { throw java.net.UnknownHostException() } is UrlGuard.Check.Bad)
        assertTrue(UrlGuard.check("https://leer.example.org/e") { emptyList() } is UrlGuard.Check.Bad)
    }
}
