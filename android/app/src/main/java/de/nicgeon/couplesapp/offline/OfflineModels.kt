package de.nicgeon.couplesapp.offline

import kotlinx.serialization.Serializable

/** Eine offene Frage „Zusammen offline“; [mine] heißt, ich habe gefragt. Zeiten als ISO-Zeit. */
@Serializable
data class OfflineInvite(val id: String, val mine: Boolean = false, val minutes: Int = 0, val createdAt: String = "", val expiresAt: String = "")

/** Die laufende Zeit; [mine] heißt, ich hatte gefragt. */
@Serializable
data class OfflineRun(val id: String, val mine: Boolean = false, val minutes: Int = 0, val startedAt: String = "", val endsAt: String = "")

/** Die zuletzt beendete Zeit: [minutes] waren es wirklich, [early] früher beendet ([endedByMe] von mir), [counts] zählt für Streak und Zeitleiste. */
@Serializable
data class OfflineDone(
    val id: String, val minutes: Int = 0, val planned: Int = 0, val endedAt: String = "", val early: Boolean = false, val endedByMe: Boolean = false, val counts: Boolean = false
)

/** Der Stand: höchstens eines von [invite] und [running]; [declined]: meine letzte Frage bekam vor Kurzem „Nicht jetzt“. */
@Serializable
data class OfflineOverview(
    val invite: OfflineInvite? = null,
    val running: OfflineRun? = null,
    val last: OfflineDone? = null,
    val declined: Boolean = false,
    val minutes: List<Int> = listOf(30, 60, 90),
    val countsFrom: Int = 15
)

@Serializable
internal data class OfflineRequest(val minutes: Int)
