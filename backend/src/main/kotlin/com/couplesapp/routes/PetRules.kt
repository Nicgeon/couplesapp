package com.couplesapp.routes

import java.time.Duration
import java.time.Instant

/** Aktionen am Haustier. Dauer = wie lange das Tier beschäftigt ist, Cooldown = Wartezeit bis dieselbe Aktion wieder geht. */
enum class PetAction(val wire: String, val duration: Duration, val cooldown: Duration, val amountHunger: Int, val amountHappiness: Int, val eventKind: String) {
    FEED("FEED", Duration.ofSeconds(30), Duration.ofMinutes(30), 30, 0, "pet_feed"),
    PLAY("PLAY", Duration.ofSeconds(30), Duration.ofMinutes(30), 0, 30, "pet_play"),
    PAT("PAT", Duration.ofSeconds(5), Duration.ofMinutes(10), 0, 10, "pet_pat");

    companion object {
        fun of(wire: String?): PetAction? = entries.firstOrNull { it.wire == wire }
    }
}

/** Nach jeder Aktion sind auch die anderen noch kurz gesperrt, das Tier soll sich beruhigen. */
val PET_SETTLE: Duration = Duration.ofSeconds(10)

val PET_HUNGRY_AFTER: Duration = Duration.ofHours(24)
val PET_SAD_AFTER: Duration = Duration.ofHours(48)
val PET_AWAY_AFTER: Duration = Duration.ofHours(72)

/** Wie es dem Tier gerade geht, abgeleitet aus der Zeit seit der letzten Zuwendung. */
enum class PetStatus(val level: Int) { OK(0), HUNGRY(1), SAD(2), AWAY(3) }

fun petStatus(lastCareAt: Instant, awaySince: Instant?, now: Instant): PetStatus {
    if (awaySince != null) return PetStatus.AWAY
    val idle = Duration.between(lastCareAt, now)
    return when {
        idle >= PET_AWAY_AFTER -> PetStatus.AWAY
        idle >= PET_SAD_AFTER -> PetStatus.SAD
        idle >= PET_HUNGRY_AFTER -> PetStatus.HUNGRY
        else -> PetStatus.OK
    }
}

sealed interface PetDenial {
    data object Away : PetDenial
    data class Busy(val until: Instant) : PetDenial
    data class Cooldown(val until: Instant) : PetDenial
}

/** Darf die Aktion jetzt ausgeführt werden? null = ja. Der Server entscheidet, die App zeigt nur den Zustand. */
fun denialFor(action: PetAction, status: PetStatus, busyUntil: Instant?, lastAt: Instant?, now: Instant): PetDenial? {
    if (status == PetStatus.AWAY) return PetDenial.Away
    if (busyUntil != null && busyUntil.isAfter(now)) return PetDenial.Busy(busyUntil)
    val cooldownEnd = lastAt?.plus(action.cooldown)
    if (cooldownEnd != null && cooldownEnd.isAfter(now)) return PetDenial.Cooldown(cooldownEnd)
    return null
}
