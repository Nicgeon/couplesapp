package de.nicgeon.couplesapp.home

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Die Namensschilder in den Räumen: jede Kennung gibt es einmal, jedes Schild hat Text und liegt im Entwurfsraum. */
class RoomTagsTest {
    @Before fun strings() = TestStrings.install()

    @Test fun `sechzehn Schilder, zehn im Wohnzimmer und sechs in der Küche, jede Kennung einmal`() {
        assertEquals(16, ROOM_TAGS.size)
        assertEquals(16, ROOM_TAG_IDS.size)
        assertEquals(10, ROOM_TAGS.count { it.room == 0 })
        assertEquals(6, ROOM_TAGS.count { it.room == 1 })
    }

    @Test fun `jedes Schild hat einen Text und seine Mitte liegt in der Szene`() {
        ROOM_TAGS.forEach { spec ->
            assertTrue(spec.id, roomTagText(spec.id, "Ben").isNotBlank())
            assertTrue("${spec.id} x", spec.cx in 0f..DESIGN_W)
            assertTrue("${spec.id} y", spec.cy in 0f..DESIGN_H)
        }
    }

    @Test fun `die Schilder sind roher Text, und der Partner steht gekürzt bei der Lampe`() {
        assertEquals(t(R.string.tag_mood_partner, "Ben"), roomTagText("lamp_partner", "Ben"))
        assertEquals(t(R.string.tag_mood_partner, "Schatzimausi"), roomTagText("lamp_partner", "Schatzimausi Liebling mit langem Namen"))
        assertEquals(t(R.string.tag_mood_partner, "Ben"), roomTagText("lamp_partner", "  Ben  "))
        assertEquals("", roomTagText("unbekannt", "Ben"))
    }

    @Test fun `zu sehen sind alle Schilder ohne die benutzten, ausgeschaltet keins`() {
        assertEquals(ROOM_TAG_IDS, visibleTags(true, emptySet()))
        assertEquals(ROOM_TAG_IDS - "shelf" - "fridge", visibleTags(true, setOf("shelf", "fridge")))
        assertTrue(visibleTags(false, emptySet()).isEmpty())
        // unbekannte Kennungen stören nicht
        assertEquals(ROOM_TAG_IDS, visibleTags(true, setOf("gibt_es_nicht")))
    }

    @Test fun `gezählt werden nur echte Kennungen`() {
        assertEquals(0, hiddenTagCount(emptySet()))
        assertEquals(2, hiddenTagCount(setOf("plant", "chair", "alt")))
        assertEquals(16, hiddenTagCount(ROOM_TAG_IDS + "alt"))
    }
}
