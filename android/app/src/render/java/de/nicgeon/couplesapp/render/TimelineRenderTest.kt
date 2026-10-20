package de.nicgeon.couplesapp.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.network.MomentItem
import de.nicgeon.couplesapp.memories.MomentCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Karten der Zeitleiste: Frage des Tages (zu und aufgeklappt, mit eigener Frage), Meilensteine, Haustier. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h900dp-xhdpi")
class TimelineRenderTest : RenderTestBase() {
    private val moments = listOf(
        MomentItem("daily", "2026-10-14", text = "Wofür bist du heute dankbar?", myAnswer = "Für dich, für warmen Tee und für den ruhigen Sonntag, den wir uns genommen haben, ohne etwas zu müssen.", partnerAnswer = "Für unseren Spaziergang gestern Abend."),
        MomentItem("daily", "2026-10-12", text = "Welchen Ort würdest du gern mit mir noch entdecken?", myAnswer = "Lissabon", partnerAnswer = "Die Dolomiten", askedBy = "partner"),
        MomentItem("milestone", "2026-10-10", code = "streak", n = 30),
        MomentItem("milestone", "2026-10-05", code = "anniversary", n = 2),
        MomentItem("game", "2026-10-13", code = "wordle", result = "win"),
        MomentItem("game", "2026-10-13", code = "tictactoe", result = "lose"),
        MomentItem("game", "2026-10-11", code = "knowme", result = "draw"),
        MomentItem("pet", "2026-10-03", code = "away", petName = "Mimi"),
        MomentItem("pet", "2026-10-04", code = "returned", petName = "Mimi"),
        MomentItem("milestone", "2026-09-01", code = "joined")
    )

    private fun cards(name: String, dark: Boolean, lang: String = "de", expanded: Boolean = false) = render(name, dark, 390, 900, lang = lang) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                moments.forEachIndexed { i, m -> MomentCard(m, "Ben", expanded = expanded && i == 0, onToggle = {}) }
            }
        }
    }

    @Test fun lightCollapsed() = cards("timeline_cards_light", false)
    @Test fun darkExpanded() = cards("timeline_cards_dark_expanded", true, expanded = true)
    @Test fun english() = cards("timeline_cards_en", false, "en")
}
