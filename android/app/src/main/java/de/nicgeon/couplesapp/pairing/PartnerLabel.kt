package de.nicgeon.couplesapp.pairing

import de.nicgeon.couplesapp.core.network.PartnerResponse

/** So viele Zeichen darf ein Spitzname haben (wie im Backend, NICKNAME_MAX). */
const val NICKNAME_MAX = 24

/**
 * Wie die App den Partner nennt: der Spitzname, den man ihm selbst gegeben hat, sonst sein Anzeigename, sonst der Teil seiner
 * E-Mail-Adresse vor dem @. Immer dieser Helfer statt `displayName ?: email`, damit der Spitzname überall gilt.
 */
fun partnerLabel(nickname: String?, displayName: String?, email: String?): String? =
    nickname?.trim()?.takeIf { it.isNotEmpty() }
        ?: displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: email?.substringBefore('@')?.takeIf { it.isNotEmpty() }

fun PartnerResponse.shownName(): String = partnerLabel(nickname, displayName, email).orEmpty()

/** Eingabe für den Spitznamen wie im Backend (sanitizeNickname): Leerraum zusammengefasst, Steuerzeichen raus, auf [NICKNAME_MAX] Zeichen gekürzt. */
fun cleanNickname(raw: String): String {
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    if (cleaned.codePointCount(0, cleaned.length) <= NICKNAME_MAX) return cleaned
    return cleaned.substring(0, cleaned.offsetByCodePoints(0, NICKNAME_MAX)).trimEnd()
}

/** Der Tag, seit dem ihr verbunden seid, nach der Uhr dieses Geräts; null, wenn der Zeitpunkt unlesbar ist. */
fun PartnerResponse.pairedOn(): java.time.LocalDate? =
    runCatching { java.time.Instant.parse(pairedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }.getOrNull()
