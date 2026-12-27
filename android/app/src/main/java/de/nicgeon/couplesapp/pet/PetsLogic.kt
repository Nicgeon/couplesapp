package de.nicgeon.couplesapp.pet

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.PetResponse

// Mehrere Haustiere: kleine Rechenregeln ohne Oberfläche (rein, damit sie sich testen lassen).

/** Wie dringend ein Tier euch braucht: nichts, Hunger, traurig, weggelaufen. */
internal fun needLevel(status: String): Int = when (status) {
    "HUNGRY" -> 1
    "SAD" -> 2
    "AWAY" -> 3
    else -> 0
}

/** Das Tier, um das es in einer Zeile geht (Heute-Karte, Verteiler): das dringendste, sonst das erste. */
internal fun neediest(pets: List<PetResponse>): PetResponse? = pets.maxByOrNull { needLevel(it.status) }

/** Welches Tier die Haustier-Seite zeigt: das gewünschte, solange es da ist; sonst eines, das euch braucht; sonst das erste. */
internal fun shownPet(pets: List<PetResponse>, wanted: String?): PetResponse? = pets.firstOrNull { it.id == wanted } ?: neediest(pets)

/** „Mimi“, „Mimi und Bello“, „Mimi, Bello und Luna“, ab vier „Mimi, Bello und 2 weitere“. */
internal fun petNamesText(names: List<String>): String = when {
    names.isEmpty() -> t(R.string.common_haustier)
    names.size == 1 -> names[0]
    names.size <= 3 -> t(R.string.pets_names_and, names.dropLast(1).joinToString(", "), names.last())
    else -> t(R.string.pets_names_and, names.take(2).joinToString(", "), tPlural(R.plurals.pets_more, names.size - 2))
}
