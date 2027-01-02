package de.nicgeon.couplesapp.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import de.nicgeon.couplesapp.core.session.AppViewModel
import de.nicgeon.couplesapp.countdown.AnniversaryDeco
import de.nicgeon.couplesapp.countdown.rememberToday
import java.time.LocalDate
import java.time.MonthDay

/** Die Anlässe der saisonalen Dekoration (Roadmap Punkt 37); ein neues Fest braucht hier einen Wert, seine Tage in [SeasonDeco.on] und eine Zeichnung. */
enum class Season { VALENTINE }

/**
 * Saisonale Dekoration des Zuhauses: [season] null = keine, [full] = der Tag selbst (davor hängt nur ein Teil). Unabhängig vom Jahrestag abschaltbar
 * (Konto > Darstellung), eure eigenen Feiertage gehen aber vor: Ist das Zuhause schon für den Jahrestag geschmückt, bleibt es dabei.
 */
data class SeasonDeco(val season: Season? = null, val full: Boolean = false) {
    val active: Boolean get() = season != null

    /** Gilt gerade [s] (auch schon an den Tagen davor)? */
    fun has(s: Season) = season == s

    /** Ist heute der Tag von [s]? */
    fun isDay(s: Season) = season == s && full

    companion object {
        private val VALENTINE_DAY: MonthDay = MonthDay.of(2, 14)

        /** Was an diesem Tag gilt, nur nach dem Kalender. Valentinstag: am 12. und 13. Februar Girlande und Papierherzen, am 14. alles. */
        fun on(date: LocalDate): SeasonDeco {
            val valentine = VALENTINE_DAY.atYear(date.year)
            return when {
                date == valentine -> SeasonDeco(Season.VALENTINE, full = true)
                date in valentine.minusDays(2)..valentine -> SeasonDeco(Season.VALENTINE)
                else -> SeasonDeco()
            }
        }

        /** Was im Zuhause hängt: nichts bei abgeschalteter Saison-Deko ([enabled]) und nichts, solange der Jahrestag schmückt. */
        fun of(date: LocalDate, enabled: Boolean, anniversary: AnniversaryDeco): SeasonDeco =
            if (!enabled || anniversary.active) SeasonDeco() else on(date)
    }
}

/** Was Haustier und Vogel zu einem Anlass auf dem Kopf tragen. */
enum class HeadDeco {
    NONE, PARTY_HAT, HEART_BAND;

    /** Der Haarreif sitzt, wo auch Mütze, Krone, Blütenkranz und Schleife sitzen: Trägt das Tier so etwas aus dem Shop, bleibt es bei seinem Stück. Der Partyhut kommt wie bisher obendrauf. */
    fun withOutfit(outfit: String): HeadDeco = if (this == HEART_BAND && outfit in ON_HEAD) NONE else this

    companion object {
        private val ON_HEAD = setOf("beanie", "crown", "wreath", "bow")

        fun of(anniversary: AnniversaryDeco, season: SeasonDeco): HeadDeco = when {
            anniversary.stage >= 3 -> PARTY_HAT
            season.isDay(Season.VALENTINE) -> HEART_BAND
            else -> NONE
        }
    }
}

/** Was das Haustier auf den Seiten unter der Startseite trägt (Detail-Seite, Quiz-Warteseite); HomeScreen stellt es bereit, ohne Anbieter nichts. */
val LocalHeadDeco = compositionLocalOf { HeadDeco.NONE }

/** Die saisonale Dekoration nach der Uhr des Geräts und dem Schalter unter Konto > Darstellung; [anniversary] geht vor. */
@Composable
fun rememberSeasonDeco(viewModel: AppViewModel, anniversary: AnniversaryDeco): SeasonDeco {
    val today = rememberToday()
    val on = viewModel.ui.seasonDeco
    return remember(today, on, anniversary) { SeasonDeco.of(today, on, anniversary) }
}
