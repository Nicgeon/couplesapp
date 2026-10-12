package com.couplesapp.photos

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Verschlüsselt Geheimnisse, die das Backend für das Paar aufbewahrt (z. B. den Immich-API-Schlüssel), bevor sie in die Datenbank
 * kommen. Der Schlüssel stammt aus SECRETS_KEY, ersatzweise aus JWT_SECRET. Wer nur die Datenbank (z. B. ein Backup) hat, kann
 * sie so nicht lesen.
 */
object PhotoCrypto {
    private val random = SecureRandom()

    private fun key(): SecretKeySpec {
        val secret = System.getenv("SECRETS_KEY")?.takeIf { it.isNotBlank() } ?: System.getenv("JWT_SECRET") ?: "dev-secret-bitte-in-produktion-aendern"
        return SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(("couples-photos-v1|$secret").toByteArray()), "AES")
    }

    fun seal(plain: String): String {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
        return "v1:" + Base64.getEncoder().encodeToString(iv + cipher.doFinal(plain.toByteArray()))
    }

    fun open(sealed: String): String? = runCatching {
        require(sealed.startsWith("v1:"))
        val raw = Base64.getDecoder().decode(sealed.removePrefix("v1:"))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw.copyOfRange(0, 12))) }
        String(cipher.doFinal(raw.copyOfRange(12, raw.size)))
    }.getOrNull()
}
