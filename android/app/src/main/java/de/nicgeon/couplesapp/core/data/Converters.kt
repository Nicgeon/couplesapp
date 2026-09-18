package de.nicgeon.couplesapp.core.data

import androidx.room.TypeConverter
import java.time.Instant

/** Room kennt java.time.Instant nicht nativ - Speicherung als Epoch-Millis. */
class Converters {
    @TypeConverter
    fun instantToEpochMilli(instant: Instant?): Long? = instant?.toEpochMilli()

    @TypeConverter
    fun epochMilliToInstant(epochMilli: Long?): Instant? = epochMilli?.let { Instant.ofEpochMilli(it) }
}
