package de.nicgeon.couplesapp.push

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Wie diese Installation Live-Meldungen von BonBon bekommt. */
enum class PushProvider(val wire: String) {
    OFF("off"),
    UNIFIEDPUSH("unifiedpush"),
    FCM("fcm");

    companion object {
        fun fromWire(value: String?): PushProvider = entries.firstOrNull { it.wire == value } ?: OFF
    }
}

/** Ereignisse, die BonBon an die ANDERE Seite meldet (Vertrag: BonBon-README, „Push-Meldungen“). */
enum class PushEventType(val wire: String, @StringRes val text: Int) {
    RECEIVED("voucher_received", R.string.push_voucher_received),
    REDEEM_REQUESTED("voucher_redeem_requested", R.string.push_voucher_redeem_requested),
    CONFIRMED("voucher_confirmed", R.string.push_voucher_confirmed),
    DECLINED("voucher_declined", R.string.push_voucher_declined),
    WITHDRAWN("voucher_withdrawn", R.string.push_voucher_withdrawn),
    CANCELLED("voucher_cancelled", R.string.push_voucher_cancelled);

    companion object {
        fun fromWire(value: String?): PushEventType? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Eine eingegangene Meldung. [type] ist null bei einem unbekannten Ereignis (neuere BonBon-Version): Dann zeigt die
 * App eine allgemeine Meldung, statt abzustürzen oder zu schweigen. Der sichtbare Text entsteht nur aus dem Typ.
 */
data class PushEvent(val type: PushEventType?, val voucherId: String?, val groupId: String?) {
    /** Zum Entdoppeln: dieselbe Meldung (z. B. über zwei Wege) nicht zweimal zeigen. */
    val key: String get() = "${type?.wire ?: "unknown"}:${voucherId ?: ""}"
}

object PushPayload {
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }

    /** UnifiedPush-Nutzlast (Klartext oder von der Bibliothek entschlüsselt). Null bei unbrauchbaren Daten. */
    fun parse(bytes: ByteArray): PushEvent? = parse(runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull())

    fun parse(text: String?): PushEvent? {
        if (text.isNullOrBlank() || text.length > MAX_PAYLOAD_CHARS) return null
        val obj: JsonObject = try {
            json.parseToJsonElement(text).jsonObject
        } catch (_: Exception) {
            return null
        }
        return fromFields { key -> (obj[key] as? JsonPrimitive)?.contentOrNull }
    }

    /** FCM-Datennachricht: dieselben drei Felder als String-Werte. */
    fun parse(data: Map<String, String>): PushEvent? = fromFields { data[it] }

    private fun fromFields(get: (String) -> String?): PushEvent? {
        val type = get("type") ?: return null // ohne Typ ist es keine Meldung von BonBon
        return PushEvent(PushEventType.fromWire(type), get("voucherId")?.takeIf { it.length <= 200 }, get("groupId")?.takeIf { it.length <= 200 })
    }

    private const val MAX_PAYLOAD_CHARS = 2_000
}

/** Eine zufällige, stabile ID der Installation. Bewusst keine Hardware-Kennung. */
fun newDeviceId(): String = "app-" + java.util.UUID.randomUUID().toString()

private val DEVICE_ID_REGEX = Regex("^[A-Za-z0-9_.:@-]{1,100}$")
fun isValidDeviceId(id: String): Boolean = DEVICE_ID_REGEX.matches(id)
