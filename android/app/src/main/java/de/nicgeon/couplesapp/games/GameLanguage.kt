package de.nicgeon.couplesapp.games

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Die Sprachen, in denen ein Spiel mit Wörtern laufen kann (heute das Wörter-Duell). [endonym] ist der Name in der eigenen Sprache (so steht er in jeder App-Sprache
 * zur Wahl), [name] der Name in der App-Sprache für Sätze („Wörter auf Englisch“).
 */
enum class GameLang(val wire: String, val code: String, @StringRes val endonymRes: Int, @StringRes val nameRes: Int, @StringRes val keyboardRes: Int) {
    DE("de", "DE", R.string.games_lang_endonym_de, R.string.games_lang_name_de, R.string.games_lang_kbd_de),
    EN("en", "EN", R.string.games_lang_endonym_en, R.string.games_lang_name_en, R.string.games_lang_kbd_en);

    companion object {
        fun fromWire(value: String?): GameLang? = entries.firstOrNull { it.wire == value }
    }
}

/** Die Optionen einer Einladung: bei Spielen mit Wörtern die gewählte Sprache, sonst nichts (dann gilt, was der Server vorgibt). */
internal fun gameOptions(lang: String?): JsonObject = if (lang == null) JsonObject(emptyMap()) else JsonObject(mapOf("lang" to JsonPrimitive(lang)))

/**
 * Welche Sprache beim Einladen vorgewählt ist: die Vorgabe des Paars (Konto > Paar), sonst die App-Sprache der einladenden Person, und ist die keine der
 * beiden, Englisch.
 */
internal fun defaultGameLang(couple: String?, appLanguage: String): GameLang = GameLang.fromWire(couple) ?: GameLang.fromWire(appLanguage) ?: GameLang.EN
