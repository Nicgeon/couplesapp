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
import de.nicgeon.couplesapp.pet.PetCacheEntity
import de.nicgeon.couplesapp.pet.PetDao
import de.nicgeon.couplesapp.quiz.QuizDao
import de.nicgeon.couplesapp.quiz.QuizPackCacheEntity
import de.nicgeon.couplesapp.quiz.QuizQuestionCacheEntity
import de.nicgeon.couplesapp.voucher.VoucherCacheEntity
import de.nicgeon.couplesapp.voucher.VoucherDao

@Database(
    entities = [
        MoodCacheEntity::class, PartnerCacheEntity::class, PendingActionEntity::class,
        QuizPackCacheEntity::class, QuizQuestionCacheEntity::class, PetCacheEntity::class,
        VoucherCacheEntity::class
    ],
    // Bei jeder Entity-Änderung erhöhen (siehe fallbackToDestructiveMigration
    // unten): Room prüft bei gleicher Versionsnummer den Schema-Hash und
    // stürzt sonst hart ab ("forgot to update the version number"), statt
    // die Migration/den Fallback überhaupt erst zu greifen.
    version = 10,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun moodDao(): MoodDao
    abstract fun partnerDao(): PartnerDao
    abstract fun pendingActionDao(): PendingActionDao
    abstract fun quizDao(): QuizDao
    abstract fun petDao(): PetDao
    abstract fun voucherDao(): VoucherDao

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
