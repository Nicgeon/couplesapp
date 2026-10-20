package de.nicgeon.couplesapp.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import de.nicgeon.couplesapp.core.network.MoodDay
import de.nicgeon.couplesapp.core.network.MoodHistoryResponse
import de.nicgeon.couplesapp.core.network.MoodTop
import de.nicgeon.couplesapp.mood.MoodHistoryContent
import de.nicgeon.couplesapp.mood.MoodRange
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Stimmungsverlauf: Woche, Monat und drei Monate, hell, dunkel, englisch und leer. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1400dp-xhdpi")
class MoodHistoryRenderTest : RenderTestBase() {
    private val mine = listOf("HAPPY", "COZY", "TIRED", "STRESSED", "HAPPY", "IN_LOVE", "CUDDLY", "CONTENT", "SAD", "HAPPY", "HAPPY")
    private val theirs = listOf("CUDDLY", "COZY", "OKAY", "ANXIOUS", "CONTENT", "IN_LOVE", "SILLY", "HAPPY", "LONELY", "EXCITED")

    /** [count] Tage bis zum 20.10.; je nach Muster hat nicht jeder Tag einen Eintrag. */
    private fun history(count: Int, empty: Boolean = false): MoodHistoryResponse {
        val to = LocalDate.of(2026, 10, 20)
        val days = (count - 1 downTo 0).map { back ->
            val i = count - 1 - back
            MoodDay(
                to.minusDays(back.toLong()).toString(),
                if (empty || i % 4 == 3) null else mine[i % mine.size],
                if (empty || i % 5 == 2) null else theirs[(i * 3) % theirs.size]
            )
        }
        return MoodHistoryResponse(
            from = days.first().date, to = days.last().date, days = days,
            mineTop = if (empty) null else MoodTop("HAPPY", 8), partnerTop = if (empty) null else MoodTop("COZY", 6),
            mineDays = days.count { it.mine != null }, partnerDays = days.count { it.partner != null },
            bothDays = days.count { it.mine != null && it.partner != null }, sameDays = 3
        )
    }

    private fun page(name: String, dark: Boolean, range: MoodRange, lang: String = "de", empty: Boolean = false) = render(name, dark, 390, 1400, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            MoodHistoryContent(range, {}, history(range.days.coerceAtMost(92), empty), false, "Ben", {})
        }
    }

    @Test fun weekLight() = page("moodhistory_week_light", false, MoodRange.WEEK)
    @Test fun weekDark() = page("moodhistory_week_dark", true, MoodRange.WEEK)
    @Test fun monthLight() = page("moodhistory_month_light", false, MoodRange.MONTH)
    @Test fun quarterDark() = page("moodhistory_quarter_dark", true, MoodRange.QUARTER)
    @Test fun monthEnglish() = page("moodhistory_month_en", false, MoodRange.MONTH, "en")
    @Test fun emptyLight() = page("moodhistory_empty_light", false, MoodRange.WEEK, empty = true)
}
