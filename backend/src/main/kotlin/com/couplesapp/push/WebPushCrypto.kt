package com.couplesapp.push

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Verschlüsselung für Web-Push/UnifiedPush nach RFC 8291 (aes128gcm, RFC 8188), ohne Zusatzbibliothek. */
object WebPushCrypto {
    private val random = SecureRandom()
    private const val RECORD_SIZE = 4096

    private val p256: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
    }

    fun b64url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    /** Akzeptiert base64url und base64, mit und ohne Auffüllung. Null bei ungültiger Eingabe. */
    fun decodeB64(text: String): ByteArray? = try {
        Base64.getUrlDecoder().decode(text.replace('+', '-').replace('/', '_').trimEnd('='))
    } catch (_: IllegalArgumentException) {
        null
    }

    /** Ein öffentlicher P-256-Schlüssel im unkomprimierten Format (65 Byte, beginnt mit 0x04). */
    fun isValidP256dh(bytes: ByteArray): Boolean = bytes.size == 65 && bytes[0] == 0x04.toByte() && runCatching { publicKeyOf(bytes) }.isSuccess

    fun isValidAuth(bytes: ByteArray): Boolean = bytes.size == 16

    private fun publicKeyOf(bytes: ByteArray): ECPublicKey {
        val x = BigInteger(1, bytes.copyOfRange(1, 33))
        val y = BigInteger(1, bytes.copyOfRange(33, 65))
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), p256)) as ECPublicKey
    }

    private fun uncompressed(key: ECPublicKey): ByteArray {
        fun fixed(v: BigInteger): ByteArray {
            val raw = v.toByteArray().let { if (it.size > 32 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
            return ByteArray(32 - raw.size) + raw
        }
        return byteArrayOf(0x04) + fixed(key.w.affineX) + fixed(key.w.affineY)
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

    /** HKDF mit SHA-256: Extract und Expand (höchstens 32 Byte Ausgabe, genügt hier). */
    private fun hkdf(salt: ByteArray, ikm: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = hmac(salt, ikm)
        return hmac(prk, info + byteArrayOf(1)).copyOf(length)
    }

    /**
     * Verschlüsselt [plaintext] für den Empfänger mit [p256dh] (65 Byte) und [auth] (16 Byte).
     * [ephemeral] und [salt] sind nur für Tests mit festen Werten austauschbar.
     */
    fun encrypt(
        plaintext: ByteArray, p256dh: ByteArray, auth: ByteArray,
        salt: ByteArray = ByteArray(16).also { random.nextBytes(it) },
        ephemeral: java.security.KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), random) }.generateKeyPair()
    ): ByteArray {
        require(plaintext.size <= RECORD_SIZE - 17 - 1) { "Nutzlast zu groß" }
        val asPublic = uncompressed(ephemeral.public as ECPublicKey)
        val secret = KeyAgreement.getInstance("ECDH").apply {
            init(ephemeral.private)
            doPhase(publicKeyOf(p256dh), true)
        }.generateSecret()

        val keyInfo = "WebPush: info".toByteArray() + byteArrayOf(0) + p256dh + asPublic
        val ikm = hkdf(auth, secret, keyInfo, 32)
        val cek = hkdf(salt, ikm, "Content-Encoding: aes128gcm".toByteArray() + byteArrayOf(0), 16)
        val nonce = hkdf(salt, ikm, "Content-Encoding: nonce".toByteArray() + byteArrayOf(0), 12)

        // Letzter (einziger) Datensatz: Klartext plus Trennbyte 0x02
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(cek, "AES"), GCMParameterSpec(128, nonce))
        }
        val encrypted = cipher.doFinal(plaintext + byteArrayOf(2))

        val header = salt + java.nio.ByteBuffer.allocate(4).putInt(RECORD_SIZE).array() + byteArrayOf(asPublic.size.toByte()) + asPublic
        return header + encrypted
    }

    /** Gegenstück zu [encrypt] (nur für Tests). */
    fun decrypt(body: ByteArray, p256dh: ByteArray, auth: ByteArray, uaPrivate: java.security.PrivateKey): ByteArray {
        val salt = body.copyOfRange(0, 16)
        val idLen = body[20].toInt() and 0xFF
        val asPublic = body.copyOfRange(21, 21 + idLen)
        val ciphertext = body.copyOfRange(21 + idLen, body.size)
        val secret = KeyAgreement.getInstance("ECDH").apply {
            init(uaPrivate)
            doPhase(publicKeyOf(asPublic), true)
        }.generateSecret()
        val ikm = hkdf(auth, secret, "WebPush: info".toByteArray() + byteArrayOf(0) + p256dh + asPublic, 32)
        val cek = hkdf(salt, ikm, "Content-Encoding: aes128gcm".toByteArray() + byteArrayOf(0), 16)
        val nonce = hkdf(salt, ikm, "Content-Encoding: nonce".toByteArray() + byteArrayOf(0), 12)
        val plain = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(cek, "AES"), GCMParameterSpec(128, nonce))
        }.doFinal(ciphertext)
        return plain.copyOf(plain.indexOfLast { it != 0.toByte() }) // Auffüllung und Trennbyte abschneiden
    }

    fun publicBytes(key: java.security.PublicKey): ByteArray = uncompressed(key as ECPublicKey)
}
