package de.nicgeon.couplesapp.pet

import java.time.Duration
import java.time.Instant

/** Die drei Handlungen am Haustier mit der Wartezeit, die das Backend (`PetAction.cooldown`) bis zur nächsten gleichen Handlung verlangt. */
internal enum class PetAct(val cooldown: Duration) {
    FEED(Duration.ofMinutes(30)),
    PLAY(Duration.ofMinutes(30)),
    PAT(Duration.ofMinutes(10))
}

/** Zustand einer Aktionskachel: bereit, in Wartezeit (Ring), Tier beschäftigt (alle drei gedämpft) oder bereit und gerade dran (Füttern bei Hunger). */
internal enum class ActionMode { READY, COOLING, BUSY, HOT }

/** [remaining] nur in der Wartezeit; [elapsed] ist der abgelaufene Teil der Wartezeit (0 bis 1) für den Ring. */
internal data class ActionView(val mode: ActionMode, val remaining: Duration? = null, val elapsed: Float = 1f)

/**
 * Was die Kachel einer Handlung zeigt. Beschäftigt geht vor der Wartezeit (so war es schon bei den Knöpfen);
 * [hungry] hebt nur das Füttern hervor, wenn das Tier hungrig ist (Status HUNGRY, bei SAD hilft jede Zuwendung).
 */
internal fun actionView(act: PetAct, canAgainAt: String?, busyUntil: Instant?, hungry: Boolean, now: Instant): ActionView {
    if (busyUntil != null && busyUntil.isAfter(now)) return ActionView(ActionMode.BUSY)
    val target = canAgainAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
    val remaining = target?.let { Duration.between(now, it) }
    if (remaining != null && !remaining.isNegative && !remaining.isZero) {
        val elapsed = (1f - remaining.toMillis().toFloat() / act.cooldown.toMillis()).coerceIn(0f, 1f)
        return ActionView(ActionMode.COOLING, remaining, elapsed)
    }
    return ActionView(if (act == PetAct.FEED && hungry) ActionMode.HOT else ActionMode.READY)
}

/** Im Napf liegt Futter, solange das Tier es gut hat (Status OK und Sattheit ab der Grenze zu „müde“, siehe [basePose]). */
internal fun bowlHasFood(status: String, fullness: Int): Boolean = status == "OK" && fullness >= 35

/** Wie viele Minuten oder Sekunden die Anzeige „noch …“ nennt: aufgerundet auf Minuten, in der letzten Minute Sekunden. */
internal fun cooldownParts(remaining: Duration): Pair<Long, Boolean> {
    val minutes = remaining.toMinutes()
    return if (minutes > 0) (minutes + 1) to true else remaining.minusMinutes(minutes).seconds to false
}
