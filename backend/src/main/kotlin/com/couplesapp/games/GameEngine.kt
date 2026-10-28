package com.couplesapp.games

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.random.Random

/** Ein neues Spiel: Anfangszustand und wer beginnt ([turn] null: beide spielen gleichzeitig). */
data class Created(val state: JsonObject, val turn: Int?)

/** Das Ende eines Spiels: [winner] ist der Platz des Siegers; null heißt unentschieden (oder, bei gemeinsamen Spielen, „fertig“ ohne Sieger). */
data class GameResult(val winner: Int?, val cooperative: Boolean = false)

sealed interface Outcome {
    /** Der Zug ist nicht erlaubt; [message] ist der deutsche Text für den Nutzer (die Route übersetzt ihn). */
    data class Rejected(val message: String) : Outcome
    /** Der Zug gilt. [turn] ist der Platz, der als Nächster zieht (null: beide oder niemand), [result] gesetzt, wenn das Spiel damit endet. */
    data class Applied(val state: JsonObject, val turn: Int?, val result: GameResult? = null) : Outcome
}

/**
 * Die Regeln eines Spiels. Rein: Zustand rein, Zustand raus, ohne Datenbank und ohne Nutzer (nur Plätze 0 und 1), damit sich jedes Spiel einzeln
 * testen lässt. Der Server ist die einzige Wahrheit; die App schickt nur Züge und zeigt, was [view] herausgibt.
 */
interface GameEngine {
    val kind: String
    /** [options] kommen von der App oder der Route (zum Beispiel die Fotos beim Memory), [language] ist „de“ oder „en“ (Wortlisten, Karten). */
    fun create(options: JsonObject, language: String, rng: Random): Created
    fun move(state: JsonObject, seat: Int, move: JsonObject, rng: Random): Outcome
    /** Der Zustand, wie ihn der Platz sehen darf (ohne Geheimnisse des anderen). */
    fun view(state: JsonObject, seat: Int): JsonObject
    /**
     * Wie [view], für die App-Sprache der betrachtenden Person ([language] „de“ oder „en“): Spiele mit Texten (Zeichnen, Wahrheit oder Pflicht, Wer kennt
     * wen besser?) halten nur Nummern im Zustand und setzen den Text hier in der Sprache des Betrachters ein, sodass jede Person das Spiel in ihrer Sprache sieht.
     */
    fun view(state: JsonObject, seat: Int, language: String): JsonObject = view(state, seat)
    /** Wählt das Spiel eine Sprache für die ganze Partie (Wörter-Duell: die Wörter sind in einer Sprache), die beim Einladen gewählt wird? */
    val choosesLanguage: Boolean get() = false
}

/** „de“ oder „en“: alles andere gilt als Deutsch (wie ohne `Accept-Language`). */
internal fun gameLanguage(code: String?): String = if (code == "en") "en" else "de"

/** Die Fassung des Zustands, die Texte nur als Nummern hält (die Texte setzt [GameEngine.view] in der Sprache des Betrachters ein). Ältere Partien tragen ihre Texte selbst. */
internal const val INDEXED_STATE = 2

internal fun reject(message: String): Outcome = Outcome.Rejected(message)

internal fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
internal fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
internal fun JsonElement.asInt(): Int? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
internal fun JsonObject.ints(key: String): List<Int>? = arr(key)?.map { it.asInt() ?: return null }

internal fun intArray(values: List<Int>) = JsonArray(values.map { JsonPrimitive(it) })
internal fun other(seat: Int) = 1 - seat

/** Alle Spiele, nach ihrer Art. Ein neues Spiel trägt sich hier ein und in `GameKinds` der App. */
object GameRegistry {
    private val engines: Map<String, GameEngine> = listOf<GameEngine>(TicTacToe, ConnectFour, Battleship, Memory, DrawGuess, WordleDuel, TruthOrDare, KnowMe).associateBy { it.kind }
    val kinds: Set<String> get() = engines.keys
    fun engine(kind: String): GameEngine? = engines[kind]
}
