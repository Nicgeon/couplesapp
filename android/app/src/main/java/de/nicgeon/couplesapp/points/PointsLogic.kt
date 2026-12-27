package de.nicgeon.couplesapp.points

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.AppLocale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Woher eine Buchung kommt; bestimmt Text und Symbol im Verlauf. Schenken, Abziehen, Kauf beim Partner, Wiedergutmachung, Zurücksetzen und Punkte fürs
 * Haustier oder die Umarmung gibt es seit dem gemeinsamen Sparschwein nicht mehr; ältere Buchungen davon bleiben im Verlauf lesbar.
 */
enum class EntrySource { STREAK, DAILY, QUIZ, GAME, ADVENTURE, PET, HUG, GIFT, DEDUCT, BOUGHT, ITEM, NEW_PET, SURPRISE, REFUND, SURPRISE_BACK, AMENDS, RESET, DEBUG, OTHER }

fun PointEntry.source(): EntrySource {
    val prefix = ref?.substringBefore(':')
    return when (kind) {
        "activity" -> when (prefix) {
            "streak" -> EntrySource.STREAK
            "daily" -> EntrySource.DAILY
            "quiz" -> EntrySource.QUIZ
            "game" -> EntrySource.GAME
            "adventure" -> EntrySource.ADVENTURE
            "pet" -> EntrySource.PET
            "hug" -> EntrySource.HUG
            else -> EntrySource.OTHER
        }
        "gift" -> EntrySource.GIFT
        "deduct" -> EntrySource.DEDUCT
        "purchase" -> when (prefix) { "item" -> EntrySource.ITEM; "adopt" -> EntrySource.NEW_PET; "gift" -> EntrySource.SURPRISE; else -> EntrySource.BOUGHT }
        "refund" -> if (prefix == "giftrefund") EntrySource.SURPRISE_BACK else EntrySource.REFUND
        "amends" -> EntrySource.AMENDS
        "reset" -> EntrySource.RESET
        "debug" -> EntrySource.DEBUG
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
    EntrySource.GAME -> de.nicgeon.couplesapp.games.GameKind.fromWire(reason)?.let { t(R.string.points_h_game, t(it.title)) } ?: t(R.string.points_h_game_any)
    EntrySource.ADVENTURE -> t(R.string.points_h_adventure)
    EntrySource.PET -> t(R.string.points_h_pet)
    EntrySource.HUG -> t(R.string.points_h_hug)
    EntrySource.GIFT -> reason.ifBlank { t(R.string.points_h_gift) }
    EntrySource.DEDUCT -> reason.ifBlank { t(R.string.points_h_deduct) }
    EntrySource.BOUGHT -> t(R.string.points_h_bought, reason)
    EntrySource.ITEM -> t(R.string.points_h_item, itemName(itemKey().orEmpty()))
    EntrySource.NEW_PET -> t(R.string.points_h_new_pet)
    EntrySource.SURPRISE -> t(R.string.points_h_surprise)
    EntrySource.SURPRISE_BACK -> t(R.string.points_h_surprise_back)
    EntrySource.REFUND -> t(R.string.points_h_refund, reason)
    EntrySource.AMENDS -> t(R.string.points_h_amends, amendsLabel(amendsKind().orEmpty(), reason))
    EntrySource.RESET -> t(R.string.points_h_reset)
    EntrySource.DEBUG -> t(R.string.points_h_debug)
    EntrySource.OTHER -> t(R.string.points_h_other)
}

/** Zweite Zeile einer Buchung: wann, und bei Käufen des Partners, dass er es ausgesucht hat. Gemeinsame Aktivitäten nennen niemanden. */
fun PointEntry.subtitle(partnerName: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val whenText = pointsWhen(createdAt, now, zone)
    return if (byPartner && kind != "activity") t(R.string.points_h_from, partnerName, whenText) else whenText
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

/**
 * Der Gutschein, mit dem jemand einen Wunsch der anderen Person in BonBon erfüllt: der Text des Wunsches (BonBon will mindestens zwei Zeichen), ein
 * Geschenk als Zeichen, kein Ablaufdatum.
 */
fun voucherDraftFor(title: String): de.nicgeon.couplesapp.voucher.VoucherDraft {
    val clean = title.trim().let { if (it.codePointCount(0, it.length) < 2) "$it 🎁".trim() else it }
    return de.nicgeon.couplesapp.voucher.VoucherDraft(
        title = clean, description = "", emoji = "🎁", theme = de.nicgeon.couplesapp.voucher.VoucherTheme.ULTRA, validUntil = null
    )
}

/**
 * „Diese Woche +48 aus 5 gemeinsamen Tagen, 3 Antworten und 2 Spielen“: nur die Teile, zu denen es etwas gibt. Ohne Punkte ein Hinweis, was der
 * gemeinsame Tag bringt ([dayPoints] für das Paar).
 */
fun weekLine(week: PointsWeek, dayPoints: Int): String {
    if (week.points <= 0) return t(R.string.points_week_empty, dayPoints)
    val parts = buildList {
        if (week.days > 0) add(tPlural(R.plurals.points_week_days, week.days))
        if (week.daily > 0) add(tPlural(R.plurals.points_week_answers, week.daily))
        if (week.quiz > 0) add(tPlural(R.plurals.points_week_quizzes, week.quiz))
        if (week.games > 0) add(tPlural(R.plurals.points_week_games, week.games))
        if (week.adventures > 0) add(tPlural(R.plurals.points_week_adventures, week.adventures))
    }
    if (parts.isEmpty()) return t(R.string.points_week_plain, week.points)
    val joined = if (parts.size == 1) parts[0] else t(R.string.points_join_last, parts.dropLast(1).joinToString(", "), parts.last())
    return t(R.string.points_week, week.points, joined)
}

/** Der Name in der besitzanzeigenden Form für „Bens Wünsche“ / „Ben’s wishes“; nach s, ß, x und z nur ein Apostroph (Jonas’, James’). */
fun possessive(name: String, language: String = AppLocale.locale().language): String {
    val n = name.trim()
    val sibilant = n.lowercase().let { it.endsWith("s") || it.endsWith("ß") || it.endsWith("x") || it.endsWith("z") || it.endsWith("ce") }
    return when {
        language == "de" -> if (sibilant) "$n’" else "${n}s"
        else -> if (n.lowercase().endsWith("s")) "$n’" else "$n’s"
    }
}

/** „seit heute“, „seit gestern“, „seit 3 Tagen“, „seit einer Woche“, „seit 2 Wochen“, „seit 3 Monaten“: wie lange ein Wunsch schon auf dem Zettel steht. */
fun wishSince(iso: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val at = runCatching { Instant.parse(iso).atZone(zone).toLocalDate() }.getOrNull() ?: return ""
    val days = java.time.temporal.ChronoUnit.DAYS.between(at, now.atZone(zone).toLocalDate()).toInt().coerceAtLeast(0)
    return when {
        days == 0 -> t(R.string.wishes_since_today)
        days == 1 -> t(R.string.wishes_since_yesterday)
        days < 7 -> tPlural(R.plurals.wishes_since_days, days)
        days < 60 -> tPlural(R.plurals.wishes_since_weeks, days / 7)
        else -> tPlural(R.plurals.wishes_since_months, days / 30)
    }
}

/** „heute“, „gestern“, der Wochentag (bis sechs Tage zurück) oder das Datum: wann ein Wunsch erfüllt wurde. */
fun wishDay(iso: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(), locale: java.util.Locale = AppLocale.locale()): String {
    val at = iso?.let { runCatching { Instant.parse(it).atZone(zone).toLocalDate() }.getOrNull() } ?: return ""
    val today = now.atZone(zone).toLocalDate()
    val days = java.time.temporal.ChronoUnit.DAYS.between(at, today)
    return when {
        days <= 0L -> t(R.string.wishes_day_today)
        days == 1L -> t(R.string.wishes_day_yesterday)
        days < 7L -> at.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale)
        else -> at.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }
}

/** Zweite Zeile eines erfüllten Wunsches: von wem (ich oder der Partner), ob als Gutschein, und wann. */
fun Wish.fulfilledLine(partnerName: String, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault(), locale: java.util.Locale = AppLocale.locale()): String {
    val day = wishDay(fulfilledAt, now, zone, locale)
    return when {
        fulfilledByMe && voucher -> t(R.string.wishes_by_me_voucher, day)
        fulfilledByMe -> t(R.string.wishes_by_me, day)
        voucher -> t(R.string.wishes_by_partner_voucher, partnerName, day)
        else -> t(R.string.wishes_by_partner, partnerName, day)
    }
}

/** Ideen für den ersten Wunsch; ein Tipp füllt das Feld. */
val WISH_IDEAS: List<Int> = listOf(
    R.string.wishes_idea_breakfast, R.string.wishes_idea_massage, R.string.wishes_idea_date, R.string.wishes_idea_dishes, R.string.wishes_idea_flowers,
    R.string.wishes_idea_picnic
)
