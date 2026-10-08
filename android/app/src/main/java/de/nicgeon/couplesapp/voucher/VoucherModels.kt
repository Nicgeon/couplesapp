package de.nicgeon.couplesapp.voucher

import androidx.compose.ui.graphics.Color
import de.nicgeon.couplesapp.core.theme.CouplesPrimary
import de.nicgeon.couplesapp.core.theme.CouplesSecondary
import de.nicgeon.couplesapp.core.theme.VoucherBubblegumBase
import de.nicgeon.couplesapp.core.theme.VoucherLagoonAccent
import de.nicgeon.couplesapp.core.theme.VoucherLagoonBase
import de.nicgeon.couplesapp.core.theme.VoucherUltraBase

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
 * BonBon kennt sechs Farben, die App nur drei gedämpfte (Lila/Blau-Linie der App). Gutscheine aus dem
 * Web mit den übrigen Farben werden auf die nächstliegende abgebildet; beim Erstellen gibt es nur diese drei.
 */
enum class VoucherTheme(val wire: String, val label: String, val base: Color, val accent: Color) {
    ULTRA("ultra", "Violett", VoucherUltraBase, CouplesPrimary),
    LAGOON("lagoon", "Lagune", VoucherLagoonBase, VoucherLagoonAccent),
    BUBBLEGUM("bubblegum", "Rosa", VoucherBubblegumBase, CouplesSecondary);

    companion object {
        fun fromWire(value: String): VoucherTheme = when (value) {
            "ultra" -> ULTRA
            "lagoon", "lime" -> LAGOON
            "bubblegum", "mango", "cherry" -> BUBBLEGUM
            else -> ULTRA
        }
    }
}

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
val VOUCHER_IDEAS: List<Pair<String, String>> = listOf(
    "Frühstück ans Bett" to "🥐",
    "Eine Massage" to "💆",
    "Ich koche dein Lieblingsessen" to "🍝",
    "Filmabend – du wählst" to "🎬",
    "Einmal Abwasch übernehmen" to "🧽",
    "Ausschlafen, ich mach den Morgen" to "😴",
    "Date-Night" to "🌙",
    "Bad putzen" to "🛁",
    "Spieleabend" to "🎲",
    "Eis essen gehen" to "🍦"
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
