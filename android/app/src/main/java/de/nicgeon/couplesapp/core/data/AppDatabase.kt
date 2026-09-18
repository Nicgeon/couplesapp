package de.nicgeon.couplesapp.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import de.nicgeon.couplesapp.mood.MoodCacheEntity
import de.nicgeon.couplesapp.mood.MoodDao
import de.nicgeon.couplesapp.pairing.PartnerCacheEntity
import de.nicgeon.couplesapp.pairing.PartnerDao

@Database(
    entities = [MoodCacheEntity::class, PartnerCacheEntity::class, PendingActionEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun moodDao(): MoodDao
    abstract fun partnerDao(): PartnerDao
    abstract fun pendingActionDao(): PendingActionDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "couples.db")
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
