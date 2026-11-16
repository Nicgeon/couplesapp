package de.nicgeon.couplesapp.points

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Woher eine Buchung kommt; bestimmt Text und Symbol im Verlauf. */
enum class EntrySource { STREAK, DAILY, QUIZ, PET, HUG, GIFT, DEDUCT, BOUGHT, ITEM, SURPRISE, REFUND, SURPRISE_BACK, AMENDS, RESET, OTHER }

fun PointEntry.source(): EntrySource {
    val prefix = ref?.substringBefore(':')
    return when (kind) {
        "activity" -> when (prefix) {
            "streak" -> EntrySource.STREAK
            "daily" -> EntrySource.DAILY
            "quiz" -> EntrySource.QUIZ
            "pet" -> EntrySource.PET
            "hug" -> EntrySource.HUG
            else -> EntrySource.OTHER
        }
        "gift" -> EntrySource.GIFT
        "deduct" -> EntrySource.DEDUCT
        "purchase" -> when (prefix) { "item" -> EntrySource.ITEM; "gift" -> EntrySource.SURPRISE; else -> EntrySource.BOUGHT }
        "refund" -> if (prefix == "giftrefund") EntrySource.SURPRISE_BACK else EntrySource.REFUND
        "amends" -> EntrySource.AMENDS
        "reset" -> EntrySource.RESET
        else -> EntrySource.OTHER
    }
}

/** Das Zubehör hinter einer Buchung `item:<schlüssel>`. */
fun PointEntry.itemKey(): String? = ref?.takeIf { it.startsWith("item:") }?.substringAfter(':')

/** Die Art einer Wiedergutmachung hinter einer Buchung `amends:<id>:<art>`. */
fun PointEntry.amendsKind(): String? = ref?.takeIf { it.startsWith("amends:") }?.substringAfterLast(':')

@StringRes
fun amendsLabelRes(kind: String): Int = when (kind) {
    "date" -> R.string.points_am_date
    "breakfast" -> R.string.points_am_breakfast
    "dishes" -> R.string.points_am_dishes
    "flowers" -> R.string.points_am_flowers
    "movie" -> R.string.points_am_movie
    else -> R.string.points_am_custom
}

/** Name einer Wiedergutmachung: Katalog in der Sprache der App, eigene Titel wie eingegeben. */
fun amendsLabel(kind: String, title: String): String = if (kind == "custom" && title.isNotBlank()) title else t(amendsLabelRes(kind))

/** Vorschläge beim Abziehen: Art und Punkte, die zurückkommen. */
val AMENDS_SUGGESTIONS: List<Pair<String, Int>> = listOf("date" to 20, "breakfast" to 15, "dishes" to 10, "flowers" to 10, "movie" to 5)

@StringRes
fun itemNameRes(key: String): Int = when (key) {
    "monstera" -> R.string.points_item_monstera
    "lights" -> R.string.points_item_lights
    "candles" -> R.string.points_item_candles
    // der frühere Zubehör-Teppich: kommt nur noch in alten Buchungen des Verlaufs vor
    "rug" -> R.string.points_item_rug
    "frames" -> R.string.points_item_frames
    "cushion" -> R.string.points_item_cushion
    "ball" -> R.string.points_item_ball
    "cactus" -> R.string.points_item_cactus
    // Einträge der Rubriken (`wall:sage`)
    else -> key.substringBefore(':', "").let { slot -> if (slot.isEmpty()) 0 else slotItemNameRes(slot, key.substringAfter(':')) }
}

/** Name eines Zubehörs; ein unbekannter Schlüssel (neuere Server-Version) zeigt sich selbst. */
fun itemName(key: String): String = itemNameRes(key).let { if (it == 0) key else t(it) }

/** Überschrift einer Buchung im Verlauf. */
fun PointEntry.title(): String = when (source()) {
    EntrySource.STREAK -> t(R.string.points_h_streak)
    EntrySource.DAILY -> t(R.string.points_h_daily)
    EntrySource.QUIZ -> t(R.string.points_h_quiz)
    EntrySource.PET -> t(R.string.points_h_pet)
    EntrySource.HUG -> t(R.string.points_h_hug)
    EntrySource.GIFT -> reason.ifBlank { t(R.string.points_h_gift) }
    EntrySource.DEDUCT -> reason.ifBlank { t(R.string.points_h_deduct) }
    EntrySource.BOUGHT -> t(R.string.points_h_bought, reason)
    EntrySource.ITEM -> t(R.string.points_h_item, itemName(itemKey().orEmpty()))
    EntrySource.SURPRISE -> t(R.string.points_h_surprise)
    EntrySource.SURPRISE_BACK -> t(R.string.points_h_surprise_back)
    EntrySource.REFUND -> t(R.string.points_h_refund, reason)
    EntrySource.AMENDS -> t(R.string.points_h_amends, amendsLabel(amendsKind().orEmpty(), reason))
    EntrySource.RESET -> t(R.string.points_h_reset)
    EntrySource.OTHER -> t(R.string.points_h_other)
}

/** Zweite Zeile einer Buchung: wer, wann. Buchungen des Partners nennen seinen Namen. */
fun PointEntry.subtitle(partnerName: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val whenText = pointsWhen(createdAt, now, zone)
    return when {
        source() == EntrySource.RESET && byPartner -> t(R.string.points_h_reset_sub, partnerName, whenText)
        byPartner -> t(R.string.points_h_from, partnerName, whenText)
        else -> whenText
    }
}

/** „Heute, 18:12“, „Gestern, 21:05“ oder Datum und Uhrzeit; leer bei kaputtem Zeitstempel. */
fun pointsWhen(iso: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val at = runCatching { Instant.parse(iso).atZone(zone) }.getOrNull() ?: return ""
    val clock = at.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(AppLocale.locale()))
    val today = now.atZone(zone).toLocalDate()
    return when (at.toLocalDate()) {
        today -> t(R.string.points_when_today, clock)
        today.minusDays(1) -> t(R.string.points_when_yesterday, clock)
        else -> t(R.string.points_when_date, at.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppLocale.locale())), clock)
    }
}

/** „+20“ oder „−10“ (mit echtem Minuszeichen). */
fun pointsSigned(amount: Int): String = if (amount >= 0) t(R.string.points_plus, amount) else t(R.string.points_minus, -amount)

/** Für Bildschirmleser: „20 Punkte“ oder „minus 10 Punkte“. */
fun pointsSpoken(amount: Int): String = if (amount >= 0) t(R.string.points_amount_cd, amount) else t(R.string.points_minus_cd, -amount)

/** Wie viele Punkte jemandem zum Kauf fehlen; 0, wenn es reicht. */
fun missingPoints(balance: Int, price: Int): Int = (price - balance).coerceAtLeast(0)

/** Stand nach einer Buchung (Vorschau im Blatt). */
fun balanceAfter(balance: Int, amount: Int, deduct: Boolean): Int = if (deduct) balance - amount else balance + amount

/** Wiedergutmachungen, auf die ich warte oder die ich bestätigen soll, vorne. */
fun List<Amends>.sortedForDisplay(): List<Amends> = sortedWith(compareByDescending<Amends> { it.status == "reported" }.thenByDescending { it.createdAt })

/** Die Anzahl der Wiedergutmachungen, bei denen ich etwas tun soll (melden oder bestätigen). */
fun List<Amends>.actionCount(): Int = count { (it.mine && it.status == "open") || (!it.mine && it.status == "reported") }

/**
 * Der Gutschein, den der Anbietende bei einem gekauften Gutschein-Angebot in BonBon ausstellt: der Titel des Angebots (BonBon will mindestens zwei
 * Zeichen), ein Geschenk als Zeichen, kein Ablaufdatum (die Punkte sind schon bezahlt).
 */
fun voucherDraftFor(title: String): de.nicgeon.couplesapp.voucher.VoucherDraft {
    val clean = title.trim().let { if (it.codePointCount(0, it.length) < 2) "$it 🎁".trim() else it }
    return de.nicgeon.couplesapp.voucher.VoucherDraft(
        title = clean, description = "", emoji = "🎁", theme = de.nicgeon.couplesapp.voucher.VoucherTheme.ULTRA, validUntil = null
    )
}

/** Die Gutschein-Angebote des Partners und die übrigen, getrennt für die Reiter des Shops. */
fun List<Offer>.promises(): List<Offer> = filter { !it.voucher }
fun List<Offer>.voucherOffers(): List<Offer> = filter { it.voucher }
