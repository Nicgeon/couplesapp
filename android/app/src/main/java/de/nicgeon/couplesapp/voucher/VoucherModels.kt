package de.nicgeon.couplesapp.voucher

import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

enum class VoucherStatus {
    OPEN, REQUESTED, REDEEMED, CANCELLED,

    /** Status, den diese App-Version nicht kennt (z. B. von einer neueren BonBon-Version). */
    UNKNOWN;

    companion object {
        fun fromWire(value: String): VoucherStatus = when (value) {
            "open" -> OPEN
            "requested" -> REQUESTED
            "redeemed" -> REDEEMED
            "cancelled" -> CANCELLED
            else -> UNKNOWN
        }
    }
}

/**
 * BonBon kennt sechs Farben, die App nur drei (Flieder, Dämmerblau, Rosé). Gutscheine aus dem
 * Web mit den übrigen Farben werden auf die nächstliegende abgebildet; beim Erstellen gibt es nur diese drei.
 */
enum class VoucherTheme(
    val wire: String,
    @androidx.annotation.StringRes val labelRes: Int,
    private val light: ThemeColors,
    private val dark: ThemeColors
) {
    ULTRA("ultra", R.string.voucher_flieder, ThemeColors(Color(0xFFE9E0FA), Color(0xFF4B2F94), Color(0xFF7A52D6)), ThemeColors(Color(0xFF3A2C6E), Color(0xFFE3D9FF), Color(0xFFB79CFF))),
    LAGOON("lagoon", R.string.voucher_daemmerblau, ThemeColors(Color(0xFFDDE3F5), Color(0xFF34447F), Color(0xFF5B6FB5)), ThemeColors(Color(0xFF2B3358), Color(0xFFD5DDFA), Color(0xFF9DAEEA))),
    BUBBLEGUM("bubblegum", R.string.voucher_rose, ThemeColors(Color(0xFFF8DCE5), Color(0xFF7D1F40), Color(0xFFB8325F)), ThemeColors(Color(0xFF4A2335), Color(0xFFF9CBD9), Color(0xFFF28BA8)));

    val label: String get() = t(labelRes)

    /** Farben des Gutscheins passend zu Hell/Dunkel: Kopfflächen-Ton, Text darauf und Stempelfarbe. */
    fun colors(dark: Boolean): ThemeColors = if (dark) this.dark else light

    companion object {
        fun fromWire(value: String): VoucherTheme = when (value) {
            "ultra" -> ULTRA
            "lagoon", "lime" -> LAGOON
            "bubblegum", "mango", "cherry" -> BUBBLEGUM
            else -> ULTRA
        }
    }
}

/** [soft] = Fläche des Ticket-Kopfs, [onSoft] = Text darauf, [stamp] = Farbe von Stempel und Rahmen. */
class ThemeColors(val soft: Color, val onSoft: Color, val stamp: Color)

enum class VoucherAction(val wire: String) {
    REDEEM("redeem"),
    WITHDRAW("withdraw"),
    CONFIRM("confirm"),
    DECLINE("decline"),
    CANCEL("cancel")
}

/** Was die betrachtende Person mit dem Gutschein tun darf - vom Server berechnet, die App folgt dem 1:1. */
data class VoucherCan(
    val redeem: Boolean,
    val withdraw: Boolean,
    val confirm: Boolean,
    val decline: Boolean,
    val cancel: Boolean
)

data class Voucher(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val theme: VoucherTheme,
    /** YYYY-MM-DD oder null. */
    val validUntil: String?,
    val status: VoucherStatus,
    val createdAt: Long,
    val requestedAt: Long?,
    val redeemedAt: Long?,
    val expired: Boolean,
    val isGiver: Boolean,
    val isRecipient: Boolean,
    val can: VoucherCan
)

/** Eingaben des Erstellen-Formulars. */
data class VoucherDraft(
    val title: String,
    val description: String,
    val emoji: String,
    val theme: VoucherTheme,
    /** YYYY-MM-DD oder null. */
    val validUntil: String?
)

/** Dieselben Ideen und Emojis wie in der BonBon-Web-App (public/app.js). */
val VOUCHER_IDEAS: List<Pair<Int, String>> = listOf(
    R.string.voucher_fruehstueck_ans_bett to "🥐",
    R.string.voucher_eine_massage to "💆",
    R.string.voucher_ich_koche_dein_lieblingsessen to "🍝",
    R.string.voucher_filmabend_du_waehlst to "🎬",
    R.string.voucher_einmal_abwasch_uebernehmen to "🧽",
    R.string.voucher_ausschlafen_ich_mach_den_morgen to "😴",
    R.string.voucher_date_night to "🌙",
    R.string.voucher_bad_putzen to "🛁",
    R.string.voucher_spieleabend to "🎲",
    R.string.voucher_eis_essen_gehen to "🍦"
)

val VOUCHER_EMOJIS: List<String> = listOf(
    "🥐", "💆", "🍝", "🎬", "🧽", "😴", "🌙", "🛁", "🎲", "🍦", "💐", "🚗", "☕", "🍕", "🧺", "🎁"
)

/** Anfrage an mich zuerst, dann übrige Anfragen, dann offene (nicht abgelaufene), dann der Rest - je neueste zuerst. */
fun List<Voucher>.sortedForDisplay(): List<Voucher> = sortedWith(
    compareBy<Voucher> { rank(it) }.thenByDescending { it.createdAt }
)

private fun rank(v: Voucher): Int = when {
    v.status == VoucherStatus.REQUESTED && v.can.confirm -> 0
    v.status == VoucherStatus.REQUESTED -> 1
    v.status == VoucherStatus.OPEN && !v.expired -> 2
    else -> 3
}
