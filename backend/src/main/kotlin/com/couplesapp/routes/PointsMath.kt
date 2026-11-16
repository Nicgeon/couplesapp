package com.couplesapp.routes

import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Alle Werte des Punktesystems an einer Stelle. Die App bekommt sie mit der Übersicht, damit Anzeige und Server übereinstimmen. */
object PointRules {
    const val STREAK_DAY = 5
    const val DAILY = 3
    const val QUIZ = 5
    const val PET = 1
    const val PET_PER_DAY = 3
    const val HUG = 2

    /** Aus Aktivitäten kommen höchstens so viele Punkte am Tag, damit niemand sie „farmt“. */
    const val ACTIVITY_CAP_PER_DAY = 20

    /** Höchstbetrag einer einzelnen Buchung (Geschenk oder Abzug) und Summe aller manuellen Buchungen einer Person je Tag. */
    const val GIFT_MAX = 100
    const val MANUAL_DAILY_MAX = 500

    const val PRICE_MIN = 5
    const val PRICE_MAX = 500
    const val OFFERS_MAX = 12
    const val OPEN_AMENDS_MAX = 5
    const val REASON_MAX = 60
    const val TITLE_MAX = 40

    /** So lange kann die andere Person eigene Buchungen zurücknehmen. */
    const val RESET_HOURS = 24L

    /** Katalog der Wiedergutmachungen (Bezeichner; die App zeigt den Namen in ihrer Sprache). `custom` hat einen eigenen Titel. */
    val AMENDS_KINDS = setOf("date", "breakfast", "dishes", "flowers", "movie", "custom")

    /**
     * Zubehör fürs Wohnzimmer, das einfach dazukommt: Bezeichner und Preis. Neue Dinge hier ergänzen und in der App zeichnen. Alles, wovon immer nur
     * eines aktiv ist (Wand, Boden, Sessel, Fell …), steht in [ShopCatalog]. Der frühere Zubehör-Teppich `rug` ist dort der Teppich `rosy`.
     */
    val ITEMS: Map<String, Int> = linkedMapOf(
        "monstera" to 60, "lights" to 40, "candles" to 25,
        "frames" to 35, "cushion" to 30, "ball" to 15, "cactus" to 20
    )

    /** Höchstens so viele ungeöffnete Überraschungen liegen zugleich im Zimmer. */
    const val GIFTS_OPEN_MAX = 3
}

/** Wie viel von [points] noch gutgeschrieben wird, wenn heute schon [alreadyToday] Aktivitätspunkte gebucht sind. */
fun cappedActivity(points: Int, alreadyToday: Int, cap: Int = PointRules.ACTIVITY_CAP_PER_DAY): Int =
    minOf(points, maxOf(0, cap - alreadyToday))

/** Eine Buchung, wie sie für das Zurücksetzen gebraucht wird. */
data class ResetEntry(val id: UUID, val kind: String, val amount: Int, val actorId: UUID?, val createdAt: Instant, val reverted: Boolean)

/** Diese Arten Buchungen kann die andere Person zurücknehmen: alles, was sie selbst gebucht hat. */
val RESETTABLE_KINDS = setOf("gift", "deduct", "amends")

/**
 * Welche Buchungen ein Zurücksetzen durch [resetter] zurücknimmt: seine eigenen Geschenke, Abzüge und bestätigten Wiedergutmachungen der
 * letzten [PointRules.RESET_HOURS] Stunden, die noch nicht zurückgenommen sind. Aktivitäten und Käufe bleiben.
 */
fun resetCandidates(entries: List<ResetEntry>, resetter: UUID, now: Instant): List<ResetEntry> {
    val from = now.minus(Duration.ofHours(PointRules.RESET_HOURS))
    return entries.filter { it.actorId == resetter && it.kind in RESETTABLE_KINDS && !it.reverted && !it.createdAt.isBefore(from) }
}

/** Eingabe für einen kurzen Text (Grund, Titel): Leerraum zusammengefasst, Steuerzeichen raus, leer = null. Zu lang = [TextInput.TooLong]. */
sealed interface TextInput {
    data class Ok(val value: String) : TextInput
    object Empty : TextInput
    object TooLong : TextInput
}

fun sanitizeText(raw: String?, max: Int): TextInput {
    if (raw == null) return TextInput.Empty
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    if (cleaned.isEmpty()) return TextInput.Empty
    if (cleaned.codePointCount(0, cleaned.length) > max) return TextInput.TooLong
    return TextInput.Ok(cleaned)
}
