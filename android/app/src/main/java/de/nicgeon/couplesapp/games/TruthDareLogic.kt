package de.nicgeon.couplesapp.games

import kotlinx.serialization.json.JsonObject

/** Die zuletzt gespielte Karte: [seat] hat sie erledigt oder ([skipped]) übersprungen. Der [text] fehlt, wenn die Karte übersprungen wurde und die andere Person sie nie sehen soll. */
internal data class TdLast(val type: String, val text: String?, val seat: Int, val skipped: Boolean)

/** Der Stand von Wahrheit oder Pflicht, so wie ihn das Brett braucht. */
internal data class TdView(
    val phase: String, val round: Int, val cardType: String?, val cardText: String?, val done: List<Int>, val skips: List<Int>, val maxSkips: Int, val last: TdLast?,
    // Wer die Karte gezogen hat (die aktive Person); null in Wähl- und Endphase oder in alten Partien
    val actor: Int? = null
) {
    val truthCard: Boolean get() = cardType == "truth"
    /** Die Karte ist gezogen, ihren Text sieht aber nur die andere Person: [cardText] fehlt dann. */
    val cardHidden: Boolean get() = cardType != null && cardText == null
    /** Bin ich (an [seat]) die aktive Person, die die Karte erfüllt? Alte Partien ohne actor behandeln den, der dran ist, als aktiv. */
    fun iAmActor(seat: Int): Boolean = actor == seat || actor == null
}

internal fun tdView(state: JsonObject): TdView {
    val card = state.obj("card")
    val last = state.obj("last")?.let { l ->
        val type = l.str("type") ?: return@let null
        TdLast(type, l.str("text"), l.int("seat") ?: 0, l.bool("skipped") == true)
    }
    return TdView(
        phase = state.str("phase") ?: "choose", round = state.int("round") ?: 0,
        cardType = card?.str("type")?.takeIf { it == "truth" || it == "dare" }, cardText = card?.str("text"),
        done = state.ints("done").takeIf { it.size == 2 } ?: listOf(0, 0), skips = state.ints("skips").takeIf { it.size == 2 } ?: listOf(0, 0),
        maxSkips = state.int("maxSkips") ?: 3, last = last, actor = state.int("actor")
    )
}

/** Was zwischen zwei Ständen passiert ist und animiert werden soll. */
internal sealed interface TdEvent {
    /** Es wurde eine Karte der Art [type] gezogen: die Karte dreht sich um. */
    data class Drawn(val type: String) : TdEvent
    /** Die Karte [type] mit dem Text [text] (null, wenn ich ihn nicht sehe) ist erledigt oder übersprungen: sie fliegt weg. */
    data class Finished(val seat: Int, val skipped: Boolean, val type: String, val text: String?) : TdEvent
}

/**
 * Das Ereignis zwischen [prev] und [now]. Beim ersten Stand (kein [prev]) und bei Sprüngen über mehrere Züge (etwa nach dem Zurückkehren in die App) gibt
 * es keins: dann zeigt das Brett einfach den neuen Stand, ohne zu fliegen.
 */
internal fun tdEvent(prev: TdView?, now: TdView): TdEvent? {
    if (prev == null) return null
    if (prev.phase == "choose" && now.phase == "do" && now.cardType != null && now.round == prev.round) return TdEvent.Drawn(now.cardType)
    if (prev.phase == "do" && now.phase == "choose" && now.round == prev.round + 1) {
        val last = now.last ?: return null
        return TdEvent.Finished(last.seat, last.skipped, prev.cardType ?: last.type, prev.cardText)
    }
    return null
}

/** Die Zahl der Überspringen, die [seat] noch hat. */
internal fun skipsLeft(view: TdView, seat: Int): Int = (view.maxSkips - view.skips.getOrElse(seat) { 0 }).coerceAtLeast(0)
