package de.nicgeon.couplesapp.games

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Ein Spiel in der Liste und im Detail. [seat]: 0 = ich habe eingeladen. [result] aus meiner Sicht: „win“, „lose“, „draw“ oder „done“. */
@Serializable
data class GameInfo(
    val id: String, val kind: String, val status: String, val seat: Int = 0, val turnMine: Boolean = false, val result: String? = null,
    val createdAt: String = "", val updatedAt: String = "",
    /** Die Sprache der Wörter („de“ oder „en“) bei Spielen, die eine für die ganze Partie haben (Wörter-Duell); sonst null. */
    val lang: String? = null
) {
    val isInvited: Boolean get() = status == "invited"
    val isActive: Boolean get() = status == "active"
    val isFinished: Boolean get() = status == "finished"
    /** Eine Einladung an mich (ich muss annehmen oder ablehnen). */
    val invitesMe: Boolean get() = isInvited && seat == 1
}

@Serializable
data class GameListResponse(val games: List<GameInfo> = emptyList())

/** Das Spiel samt dem Zustand, den mein Platz sehen darf (der Aufbau hängt von der Art des Spiels ab, siehe die Bretter). */
@Serializable
data class GameDetail(val game: GameInfo, val state: JsonObject = JsonObject(emptyMap()))

/** Eine beendete Partie im Verlauf aus Sicht der Person: [result] ist win, lose, draw oder done (gemeinsames Ende). */
@Serializable
data class GameHistoryItem(val id: String, val kind: String, val finishedAt: String, val result: String)

@Serializable
data class GameKindTotal(val kind: String, val played: Int = 0, val won: Int = 0, val lost: Int = 0)

/** Alle bisher gespielten Partien aus Sicht der Person (auch die schon aus der Liste entfernten). */
@Serializable
data class GameTotals(val played: Int = 0, val won: Int = 0, val lost: Int = 0, val draw: Int = 0, val done: Int = 0, val kinds: List<GameKindTotal> = emptyList()) {
    /** Partien ohne Sieger: unentschieden oder gemeinsam beendet. */
    val noWinner: Int get() = draw + done
}

@Serializable
data class GameHistoryResponse(val items: List<GameHistoryItem> = emptyList(), val hasMore: Boolean = false, val totals: GameTotals = GameTotals())

@Serializable
data class CreateGameBody(val kind: String, val options: JsonObject = JsonObject(emptyMap()))

@Serializable
data class GameMoveBody(val move: JsonObject)

// --- Lesen des Spielstands: kleine Helfer, die bei fehlenden oder falschen Feldern leer bleiben statt abzustürzen ---

fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
fun JsonObject.ints(key: String): List<Int> = arr(key)?.mapNotNull { it.asInt() } ?: emptyList()
fun JsonObject.strings(key: String): List<String> = arr(key)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.contentOrNull } ?: emptyList()
fun JsonObject.objs(key: String): List<JsonObject> = arr(key)?.mapNotNull { it as? JsonObject } ?: emptyList()
fun JsonElement.asInt(): Int? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
fun JsonElement?.isNull(): Boolean = this == null || this is JsonNull

/** Ein Zug als JSON, aus Paaren zusammengesetzt: `move("type" to "fire", "x" to 3)`. */
fun move(vararg fields: Pair<String, Any>): JsonObject = JsonObject(
    fields.associate { (k, v) ->
        k to when (v) {
            is Int -> JsonPrimitive(v)
            is Boolean -> JsonPrimitive(v)
            is String -> JsonPrimitive(v)
            is List<*> -> JsonArray(v.map { e -> if (e is Int) JsonPrimitive(e) else if (e is JsonElement) e else JsonPrimitive(e.toString()) })
            is JsonElement -> v
            else -> JsonPrimitive(v.toString())
        }
    }
)
