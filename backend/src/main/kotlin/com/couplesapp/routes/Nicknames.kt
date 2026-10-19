package com.couplesapp.routes

import com.couplesapp.models.PartnerNicknames
import com.couplesapp.models.Users
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant
import java.util.UUID

/** So viele Zeichen (Unicode-Zeichen, nicht Bytes) darf ein Spitzname haben. */
const val NICKNAME_MAX = 24

/** Name in Meldungen: auch ein langer Anzeigename wird gekürzt, die Nutzlast soll klein bleiben. */
private const val PUSH_NAME_MAX = 40

/**
 * Macht aus der Eingabe einen Spitznamen: Zeilenumbrüche und Tabs werden zu Leerzeichen, übrige Steuerzeichen fallen weg, Leerraum wird zusammengefasst und getrimmt.
 * Null = leer (der Spitzname wird dann entfernt), [TooLong] = länger als [NICKNAME_MAX].
 */
sealed interface NicknameInput {
    data class Ok(val value: String) : NicknameInput
    object Empty : NicknameInput
    object TooLong : NicknameInput
}

fun sanitizeNickname(raw: String?): NicknameInput {
    if (raw == null) return NicknameInput.Empty
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    if (cleaned.isEmpty()) return NicknameInput.Empty
    if (cleaned.codePointCount(0, cleaned.length) > NICKNAME_MAX) return NicknameInput.TooLong
    return NicknameInput.Ok(cleaned)
}

/** Der Spitzname, den [giver] für [target] vergeben hat, oder null. */
fun nicknameFor(giver: UUID, target: UUID): String? = transaction {
    PartnerNicknames.select { (PartnerNicknames.giverId eq giver) and (PartnerNicknames.targetId eq target) }
        .singleOrNull()?.get(PartnerNicknames.nickname)
}

fun setNickname(giver: UUID, target: UUID, nickname: String) {
    transaction {
        val updated = PartnerNicknames.update({ (PartnerNicknames.giverId eq giver) and (PartnerNicknames.targetId eq target) }) {
            it[PartnerNicknames.nickname] = nickname
            it[updatedAt] = Instant.now()
        }
        if (updated == 0) {
            PartnerNicknames.insert {
                it[giverId] = giver
                it[targetId] = target
                it[PartnerNicknames.nickname] = nickname
            }
        }
    }
}

fun clearNickname(giver: UUID, target: UUID) {
    transaction {
        PartnerNicknames.deleteWhere { it.run { (giverId eq giver) and (targetId eq target) } }
    }
}

/** Beim Trennen: die Spitznamen beider Richtungen zwischen den beiden weg. */
fun deleteNicknamesBetween(a: UUID, b: UUID) {
    transaction {
        PartnerNicknames.deleteWhere {
            it.run { ((giverId eq a) and (targetId eq b)) or ((giverId eq b) and (targetId eq a)) }
        }
    }
}

/** Bei der Kontolöschung: alles, was die Person vergeben hat oder was für sie vergeben wurde. */
fun deleteNicknamesOf(user: UUID) {
    transaction {
        PartnerNicknames.deleteWhere { it.run { (giverId eq user) or (targetId eq user) } }
    }
}

/** Name für Meldungen: der Spitzname, den [recipient] für [sender] vergeben hat, sonst dessen Anzeigename; null, wenn es keinen gibt. */
fun pushNameFor(recipient: UUID, sender: UUID): String? =
    nicknameFor(recipient, sender)
        ?: transaction { Users.select { Users.id eq sender }.singleOrNull()?.get(Users.displayName) }
            ?.let { it.filterNot { c -> c.isISOControl() }.trim() }
            ?.takeIf { it.isNotEmpty() }
            ?.let { it.substring(0, it.offsetByCodePoints(0, minOf(PUSH_NAME_MAX, it.codePointCount(0, it.length)))) }
