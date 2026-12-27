package com.couplesapp.routes


/** Alle Werte des Punktesystems an einer Stelle. Die App bekommt sie mit der Übersicht, damit Anzeige und Server übereinstimmen. */
object PointRules {
    // Das Sparschwein gehört dem Paar (Roadmap Punkt 20): es füllt sich nur durch gemeinsames Tun, je Person gebucht, der Stand ist die Summe beider.
    // Zuneigung (Berührung, Umarmung, Streicheln) bringt bewusst keine Punkte, und zwischen den beiden wird nichts verschoben (Leitlinie 10).
    const val STREAK_DAY = 5
    const val DAILY = 3
    const val QUIZ = 5
    const val GAME = 3

    /**
     * Ein erlebtes Abenteuer (Roadmap Punkt 23, Entscheidung vom 07.12.2026): beide bekommen so viel, einmal je Abenteuer. Es zählt nicht zur Grenze der
     * täglichen Aktivitäten, dafür gibt es höchstens [ADVENTURES_PER_DAY] davon am Tag je Person.
     */
    const val ADVENTURE = 10
    const val ADVENTURES_PER_DAY = 2
    const val ADVENTURE_REASON = "adventure"

    /** Aus Aktivitäten kommen je Person höchstens so viele Punkte am Tag (für das Paar also das Doppelte), damit niemand sie „farmt“. */
    const val ACTIVITY_CAP_PER_DAY = 20

    /** Grenzen für Texte (Gruß einer Überraschung, Wunsch) und Wünsche. */
    const val REASON_MAX = 60
    const val TITLE_MAX = 40
    const val WISHES_OPEN_MAX = 20
    const val WISHES_FULFILLED_LISTED = 30

    /**
     * Zubehör fürs Wohnzimmer, das einfach dazukommt: Bezeichner und Preis. Neue Dinge hier ergänzen und in der App zeichnen. Alles, wovon immer nur
     * eines aktiv ist (Wand, Boden, Sessel, Fell …), steht in [ShopCatalog]. Der frühere Zubehör-Teppich `rug` ist dort der Teppich `rosy`.
     */
    val ITEMS: Map<String, Int> = linkedMapOf(
        "monstera" to 60, "lights" to 40, "candles" to 25,
        "frames" to 35, "cushion" to 30, "ball" to 15, "cactus" to 20
    )

    /**
     * Ein weiteres Haustier zieht ein (Entscheidung des Nutzers vom 27.12.2026): bezahlt aus dem gemeinsamen Sparschwein. Ein Limit gibt es nicht, nur eine
     * großzügige Sicherheitsgrenze, damit die stündlichen Arbeiten sparsam bleiben.
     */
    const val PET = 150
    const val PETS_MAX = 30

    /** Höchstens so viele ungeöffnete Überraschungen liegen zugleich im Zimmer. */
    const val GIFTS_OPEN_MAX = 3
}

/** Wie viel von [points] noch gutgeschrieben wird, wenn heute schon [alreadyToday] Aktivitätspunkte gebucht sind. */
fun cappedActivity(points: Int, alreadyToday: Int, cap: Int = PointRules.ACTIVITY_CAP_PER_DAY): Int =
    minOf(points, maxOf(0, cap - alreadyToday))

/**
 * Der Verlauf des Sparschweins: Aktivitäten derselben Ursache ([PointEntryDto.ref], z. B. der gemeinsame Tag, der beiden gutgeschrieben wird) erscheinen als
 * eine Zeile mit der Summe; die Reihenfolge bleibt (die neueste Buchung einer Ursache zählt). Alles andere bleibt einzeln.
 */
fun mergeHistory(entries: List<PointEntryDto>): List<PointEntryDto> {
    val out = mutableListOf<PointEntryDto>()
    val index = HashMap<String, Int>()
    for (e in entries) {
        val ref = e.ref
        if (e.kind == "activity" && ref != null) {
            val at = index[ref]
            if (at != null) { out[at] = out[at].copy(amount = out[at].amount + e.amount, byPartner = false); continue }
            index[ref] = out.size
            out += e.copy(byPartner = false)
        } else out += e
    }
    return out
}

/** Was in einer Woche ins Sparschwein kam: Summe der Aktivitäten und wie viele gemeinsame Tage, Antworten, Quizze und Partien dahinterstehen. */
@kotlinx.serialization.Serializable
data class PointsWeekDto(val points: Int = 0, val days: Int = 0, val daily: Int = 0, val quiz: Int = 0, val games: Int = 0, val adventures: Int = 0)

/** Aus den Aktivitäten einer Woche (Ursache, Punkte): gemeinsame Tage und Partien zählen einmal je Ursache, Antworten und Quizze je Buchung. */
fun weekOf(activities: List<Pair<String?, Int>>): PointsWeekDto {
    fun refs(prefix: String) = activities.mapNotNull { it.first }.filter { it.startsWith(prefix) }
    return PointsWeekDto(
        points = activities.sumOf { it.second },
        days = refs("streak:").distinct().size,
        daily = refs("daily:").size,
        quiz = refs("quiz:").size,
        games = refs("game:").distinct().size,
        adventures = refs("adventure:").distinct().size
    )
}

/** Eingabe für einen kurzen Text (Grund, Titel): Leerraum zusammengefasst, Steuerzeichen raus, leer = null. Zu lang = [TextInput.TooLong]. */
sealed interface TextInput {
    data class Ok(val value: String) : TextInput
    object Empty : TextInput
    object TooLong : TextInput
}

fun sanitizeText(raw: String?, max: Int): TextInput {
    if (raw == null) return TextInput.Empty
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    if (cleaned.isEmpty()) return TextInput.Empty
    if (cleaned.codePointCount(0, cleaned.length) > max) return TextInput.TooLong
    return TextInput.Ok(cleaned)
}
