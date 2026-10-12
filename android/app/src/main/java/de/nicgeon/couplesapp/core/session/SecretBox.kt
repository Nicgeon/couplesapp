package de.nicgeon.couplesapp.core.session

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Verschlüsselt kleine Geheimnisse (Sitzungs-Tokens), bevor sie auf die Platte kommen. */
interface SecretBox {
    fun seal(plain: String): String
    /** Klartext, oder null, wenn der Wert nicht entschlüsselt werden kann (z. B. Schlüssel nach Gerätewechsel weg). */
    fun open(sealed: String): String?
}

/**
 * AES-256-GCM mit einem Schlüssel im Android Keystore: Er verlässt das Gerät nicht, und die Datei mit den Tokens ist ohne ihn
 * wertlos (auch in einem Backup oder auf einem ausgelesenen Speicher). Format: `v1:<iv>:<daten>`; Werte ohne dieses Präfix
 * stammen aus älteren App-Versionen im Klartext und werden beim nächsten Speichern verschlüsselt.
 */
object KeystoreSecretBox : SecretBox {
    private const val ALIAS = "couples_session_key"
    private const val PREFIX = "v1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    override fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
    }

    override fun open(sealed: String): String? {
        if (!sealed.startsWith(PREFIX)) return sealed // älterer Klartext
        return try {
            val parts = sealed.removePrefix(PREFIX).split(':')
            if (parts.size != 2) return null
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
            }
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }
}

/** Für Unit-Tests ohne Keystore: tut nichts. */
object PlainSecretBox : SecretBox {
    override fun seal(plain: String) = plain
    override fun open(sealed: String): String? = sealed
}
