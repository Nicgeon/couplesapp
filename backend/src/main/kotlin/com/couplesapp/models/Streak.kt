package com.couplesapp.models

import org.jetbrains.exposed.dao.id.UUIDTable
import org.jetbrains.exposed.sql.javatime.date

/** Ein Eintrag pro Person und Tag, an dem sie etwas getan hat (Stimmung, Quiz durchgespielt, Haustier gestreichelt, Frage des Tages, Spielzug, Berührung). */
object DailyActivities : UUIDTable("daily_activities") {
    val userId = reference("user_id", Users)
    val day = date("day")

    init {
        uniqueIndex(userId, day)
    }
}
