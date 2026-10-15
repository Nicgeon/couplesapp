package de.nicgeon.couplesapp.mood

import de.nicgeon.couplesapp.core.theme.MoodColors

/** Die zuletzt gewählten Gefühle für die Zeile „Zuletzt“ in der Auswahl: nur auf diesem Gerät, beim Abmelden gelöscht. */
object MoodRecents {
    const val MAX = 4

    /** [id] nach vorn, ohne Doppelte, höchstens [MAX]. */
    fun push(list: List<String>, id: String): List<String> = (listOf(id) + list.filter { it != id }).take(MAX)

    fun encode(list: List<String>): String = list.joinToString(",")

    /** Liest die gespeicherte Liste; Bezeichner, die es nicht (mehr) gibt, fallen heraus. */
    fun decode(raw: String?): List<String> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it in MoodColors }.distinct().take(MAX)
}
