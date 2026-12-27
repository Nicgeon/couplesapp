package com.couplesapp.db

import com.couplesapp.models.AuthSessions
import com.couplesapp.models.CoupleDailyQuestions
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyAnswers
import com.couplesapp.models.DailyQuestionTexts
import com.couplesapp.models.DailyQuestions
import com.couplesapp.models.PhotoSources
import com.couplesapp.models.Photos
import com.couplesapp.models.Events
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.CoupleMembers
import com.couplesapp.models.InviteCodes
import com.couplesapp.models.Moods
import com.couplesapp.models.PasswordResetTokens
import com.couplesapp.models.PushSubscriptions
import com.couplesapp.models.Pets
import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import com.couplesapp.models.Users
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import javax.sql.DataSource

object DatabaseFactory {

    fun init() {
        val dataSource = createHikariDataSource()
        Database.connect(dataSource)

        transaction {
            SchemaUtils.createMissingTablesAndColumns(
                Users, InviteCodes, Couples, CoupleMembers, Moods, PasswordResetTokens,
                QuizPacks, QuizQuestions, QuizAnswers, Pets, DailyActivities, PushSubscriptions, Events, AuthSessions, Photos, PhotoSources, com.couplesapp.models.PhotoSourceProposals, com.couplesapp.models.Games, com.couplesapp.models.GameResults, DailyQuestions, DailyQuestionTexts, CoupleDailyQuestions, com.couplesapp.models.CoupleQuestions, DailyAnswers, com.couplesapp.models.SharedLists, com.couplesapp.models.ListItems, com.couplesapp.models.Countdowns, com.couplesapp.models.PartnerNicknames,
                com.couplesapp.models.PointEntries, com.couplesapp.models.ShopOffers, com.couplesapp.models.ShopPurchases, com.couplesapp.models.CoupleItems, com.couplesapp.models.CoupleLook, com.couplesapp.models.ShopGifts, com.couplesapp.models.Amends, com.couplesapp.models.Wishes,
                com.couplesapp.models.Dreams, com.couplesapp.models.Goals, com.couplesapp.models.GoalCheers, com.couplesapp.models.YearTalks,
                com.couplesapp.models.WeekTalks, com.couplesapp.models.Adventures, com.couplesapp.models.AdventureHands, com.couplesapp.models.ThanksNotes,
                com.couplesapp.models.GoodNews, com.couplesapp.models.ReconcileNotes, com.couplesapp.models.LampGestures, com.couplesapp.models.OfflineTimes
            )
        }
        // Mehrere Haustiere je Paar: der eindeutige Index aus der Zeit mit einem Tier fällt weg
        com.couplesapp.routes.dropSinglePetConstraint()
        // Der frühere Zubehör-Teppich ist jetzt der Teppich „Rosé“ der Rubrik Teppiche (einmalig, ändert danach nichts mehr)
        runCatching { com.couplesapp.routes.migrateRosyRug() }
        runCatching { com.couplesapp.routes.migrateSharedPoints() }
        seedQuizContentIfEmpty()
        seedDailyQuestions()
        // Beendete Partien aus der Zeit vor dem Verlauf bekommen nachträglich ihr Ergebnis
        runCatching { com.couplesapp.routes.backfillGameResults() }
        runCatching { com.couplesapp.routes.backfillPetGrowth() }
        // „Zusammen offline“: laufende Zeiten bekommen nach einem Neustart ihre Uhr und ihre Ruhe zurück
        runCatching { com.couplesapp.routes.resumeOfflineTimers() }
    }

    private fun createHikariDataSource(): DataSource {
        val config = HikariConfig().apply {
            jdbcUrl = System.getenv("DB_URL") ?: "jdbc:postgresql://postgres:5432/couples_app"
            username = System.getenv("DB_USER") ?: "couples"
            password = System.getenv("DB_PASSWORD") ?: "change_me"
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = 10
        }
        return HikariDataSource(config)
    }
}
