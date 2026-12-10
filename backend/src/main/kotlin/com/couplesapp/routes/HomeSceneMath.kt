package com.couplesapp.routes

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// Lebendige Möbel: was Pinnwand, Rucksack, Dankbarkeitsglas und Ideenglas im Zuhause der App zeigen. Nur Arten, Stände und gedeckelte Mengen,
// nie Titel oder Texte; die App zeichnet daraus, wie voll etwas ist und was gerade wartet.

/**
 * Die Pinnwand. [dreams]: Arten der offenen Träume (die neuesten, höchstens sechs, ältester zuerst), [planned]: Stelle des ersten mit Termin
 * (sonst -1), [lived]: erlebte Träume (höchstens zwei, als Polaroids), [goal]: es gibt ein offenes Ziel, [cheered]: heute wurde eines angefeuert,
 * [yearTalk]: das Jahresgespräch ist dran.
 */
@Serializable data class SceneBoard(
    val dreams: List<String> = emptyList(), val planned: Int = -1, val lived: Int = 0, val goal: Boolean = false, val cheered: Boolean = false,
    val yearTalk: Boolean = false
)

/**
 * Der Rucksack. [waiting]: ein Vorschlag der anderen Person wartet auf mich, [accepted]: ein Abenteuer ist angenommen, [days]: Tage bis zum
 * nächsten Termin eines angenommenen (null ohne Termin), [patches]: Arten der erlebten Abenteuer (je Art einmal, in der Reihenfolge des Erlebens).
 */
@Serializable data class ScenePack(val waiting: Boolean = false, val accepted: Boolean = false, val days: Int? = null, val patches: List<String> = emptyList())

/** Das Dankbarkeitsglas: [notes] Zettel darin (gedeckelt bei [HomeSceneMath.NOTES_FULL]), [unread] gefaltete Zettel an mich. */
@Serializable data class SceneThanks(val notes: Int = 0, val unread: Int = 0)

/** Alles für das Zuhause; [ideas]: offene Einträge in euren Listen (gedeckelt bei [HomeSceneMath.IDEAS_MAX]). */
@Serializable data class HomeSceneDto(val board: SceneBoard, val pack: ScenePack, val thanks: SceneThanks, val ideas: Int)

object HomeSceneMath {
    const val BOARD_NOTES = 6
    const val LIVED_SHOWN = 2
    const val PATCHES = 6
    const val NOTES_FULL = 40
    const val IDEAS_MAX = 10

    /** Ein Traum mit seiner Art und dem Stand, wie ihn die Pinnwand zeigt (`dream`, `plan` nur mit Termin, `lived`), in der Reihenfolge des Anlegens. */
    data class DreamFact(val category: String, val status: String)

    fun board(dreams: List<DreamFact>, goalOpen: Boolean, cheeredToday: Boolean, yearTalk: Boolean): SceneBoard {
        val open = dreams.filter { it.status != "lived" }.takeLast(BOARD_NOTES)
        return SceneBoard(
            dreams = open.map { it.category },
            planned = open.indexOfFirst { it.status == "plan" },
            lived = dreams.count { it.status == "lived" }.coerceAtMost(LIVED_SHOWN),
            goal = goalOpen,
            cheered = goalOpen && cheeredToday,
            yearTalk = yearTalk
        )
    }

    /** Ein Abenteuer, wie es der Rucksack sieht; [proposedByMe] nur bei `proposed`. */
    data class AdventureFact(val status: String, val proposedByMe: Boolean, val category: String, val planDate: LocalDate?, val livedOn: LocalDate?)

    fun pack(adventures: List<AdventureFact>, today: LocalDate): ScenePack {
        val accepted = adventures.filter { it.status == "accepted" }
        val next = accepted.mapNotNull { it.planDate }.filter { !it.isBefore(today) }.minOrNull()
        val patches = adventures.filter { it.status == "lived" }.sortedBy { it.livedOn ?: LocalDate.MIN }.map { it.category }.distinct().take(PATCHES)
        return ScenePack(
            waiting = adventures.any { it.status == "proposed" && !it.proposedByMe },
            accepted = accepted.isNotEmpty(),
            days = next?.let { ChronoUnit.DAYS.between(today, it).toInt() },
            patches = patches
        )
    }

    fun thanks(notes: Long, unread: Long) = SceneThanks(notes.coerceIn(0, NOTES_FULL.toLong()).toInt(), unread.coerceIn(0, 99).toInt())

    fun ideas(open: Long) = open.coerceIn(0, IDEAS_MAX.toLong()).toInt()
}
