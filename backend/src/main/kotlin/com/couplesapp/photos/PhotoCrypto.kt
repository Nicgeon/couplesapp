package com.couplesapp.photos

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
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

/**
 * Verschlüsselung der Foto-Dateien auf der Platte (AES-256-GCM). Der Schlüssel ergibt sich je Paar aus PHOTO_KEY, ersatzweise
 * SECRETS_KEY, ersatzweise JWT_SECRET; als zusätzliche Daten dient der Dateiname, eine vertauschte Datei lässt sich also nicht entschlüsseln.
 * Dateiformat: `CPE1` + 12 Byte IV + Chiffrat. Ältere Dateien ohne Kennung (JPEG) werden gelesen und beim Start verschlüsselt.
 *
 * Wichtig: Ändert sich der Schlüssel, sind die Fotos ohne den alten unlesbar. Deshalb prüft [PhotoFiles.startup] beim Start eine Probedatei
 * und bricht mit einer klaren Meldung ab, statt Fotos mit zwei Schlüsseln zu mischen.
 */
object PhotoFileCrypto {
    private val MAGIC = byteArrayOf('C'.code.toByte(), 'P'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())
    private val random = SecureRandom()

    fun secret(): String = System.getenv("PHOTO_KEY")?.takeIf { it.isNotBlank() }
        ?: System.getenv("SECRETS_KEY")?.takeIf { it.isNotBlank() }
        ?: System.getenv("JWT_SECRET") ?: "dev-secret-bitte-in-produktion-aendern"

    private fun key(coupleId: UUID, secret: String) =
        SecretKeySpec(MessageDigest.getInstance("SHA-256").digest("couples-photofile-v1|$secret|$coupleId".toByteArray()), "AES")

    fun isEncrypted(data: ByteArray) = data.size > MAGIC.size + 12 && MAGIC.indices.all { data[it] == MAGIC[it] }

    fun encrypt(coupleId: UUID, name: String, plain: ByteArray, secret: String = secret()): ByteArray {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(coupleId, secret), GCMParameterSpec(128, iv)); updateAAD(name.toByteArray())
        }
        return MAGIC + iv + cipher.doFinal(plain)
    }

    /** Entschlüsselt; Dateien ohne Kennung (ältere, unverschlüsselte) kommen unverändert zurück. Null bei falschem Schlüssel oder Manipulation. */
    fun decrypt(coupleId: UUID, name: String, data: ByteArray, secret: String = secret()): ByteArray? {
        if (!isEncrypted(data)) return data
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key(coupleId, secret), GCMParameterSpec(128, data.copyOfRange(MAGIC.size, MAGIC.size + 12))); updateAAD(name.toByteArray())
            }
            cipher.doFinal(data, MAGIC.size + 12, data.size - MAGIC.size - 12)
        }.getOrNull()
    }
}
