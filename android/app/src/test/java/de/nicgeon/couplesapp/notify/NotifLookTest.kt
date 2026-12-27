package de.nicgeon.couplesapp.notify

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.push.PushEvent
import de.nicgeon.couplesapp.push.PushEventType
import de.nicgeon.couplesapp.push.PushPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Mitteilungen (Roadmap Punkt 30): Bereiche, Kanäle, Sperrbildschirm, Schaltflächen, Titel und Text. */
class NotifLookTest {
    @Before fun strings() = TestStrings.install()

    private fun ev(json: String): PushEvent = PushPayload.parse(json)!!
    private fun ev(type: PushEventType, action: String? = null, name: String? = null, kind: String? = null) =
        PushEvent(type, null, null, action = action, name = name, kind = kind)

    @Test fun `jede Art hat einen Bereich, und nur Unbekanntes ist ein Hinweis der App`() {
        PushEventType.entries.forEach { type ->
            val area = NotifLook.areaOf(ev(type))
            assertNotEquals("$type", NotifArea.APP, area)
        }
        assertEquals(NotifArea.VOUCHER, NotifLook.areaOf(ev("""{"type":"voucher_neu_in_zukunft"}""")))
        assertEquals(NotifArea.VOUCHER, NotifLook.areaOf(ev(PushEventType.RECEIVED)))
    }

    @Test fun `Bereiche je Art`() {
        assertEquals(NotifArea.MOOD, NotifLook.areaOf(ev(PushEventType.PARTNER_MOOD)))
        assertEquals(NotifArea.TOUCH, NotifLook.areaOf(ev(PushEventType.TOUCH, "kiss")))
        assertEquals(NotifArea.HUG, NotifLook.areaOf(ev(PushEventType.TOUCH, "hug")))
        assertEquals(NotifArea.HUG, NotifLook.areaOf(ev(PushEventType.TOUCH, "hug_wait")))
        assertEquals(NotifArea.GAME, NotifLook.areaOf(ev(PushEventType.GAME, "turn")))
        assertEquals(NotifArea.QUIZ, NotifLook.areaOf(ev(PushEventType.PARTNER_QUIZ)))
        assertEquals(NotifArea.PET, NotifLook.areaOf(ev(PushEventType.PET_STATE, "hungry")))
        assertEquals(NotifArea.PET, NotifLook.areaOf(ev(PushEventType.PARTNER_PET, "feed")))
        assertEquals(NotifArea.COUNTDOWN, NotifLook.areaOf(ev("""{"type":"countdown","action":"d7"}""")))
        assertEquals(NotifArea.ANNIVERSARY, NotifLook.areaOf(ev("""{"type":"countdown","action":"d7","kind":"anniversary"}""")))
        assertEquals(NotifArea.STREAK, NotifLook.areaOf(ev(PushEventType.STREAK_STATE, "wilt1")))
        assertEquals(NotifArea.OFFLINE, NotifLook.areaOf(ev(PushEventType.OFFLINE, "invite")))
        assertEquals(NotifArea.PHOTO, NotifLook.areaOf(ev(PushEventType.PHOTO, "added")))
        assertEquals(NotifArea.PHOTO, NotifLook.areaOf(ev(PushEventType.PHOTO_SOURCE, "proposed")))
    }

    @Test fun `Kanaele wie im Entwurf - zwoelf, feste Kennungen, der alte Sammelkanal ist weg`() {
        assertEquals(12, NotifChannel.entries.size)
        assertEquals(NotifChannel.entries.size, NotifChannel.entries.map { it.id }.toSet().size)
        assertTrue("partner" in NotifChannel.RETIRED)
        assertTrue(NotifChannel.entries.none { it.id in NotifChannel.RETIRED })
        // Diese Kennungen gab es schon: Android merkt sich daran Ton und Vibration der Person
        assertEquals("hug", NotifChannel.HUG.id)
        assertEquals("vouchers", NotifChannel.VOUCHERS.id)
        assertEquals("reminders", NotifChannel.REMINDER.id)
        // Jeder Kanal hat einen Bereich (sonst hätte das Bündel kein Symbol) und Texte
        NotifChannel.entries.forEach { c ->
            assertTrue("$c", NotifArea.entries.any { it.channel == c })
            assertEquals(c, NotifLook.summaryArea(c).channel)
            assertTrue(c.label.isNotBlank()); assertTrue(c.description.isNotBlank())
        }
    }

    @Test fun `Kanaele je Bereich`() {
        assertEquals(NotifChannel.MOOD, NotifArea.QUARREL.channel)
        assertEquals(NotifChannel.TOUCH, NotifArea.GESTURE.channel)
        assertEquals(NotifChannel.TOUCH, NotifArea.OFFLINE.channel)
        assertEquals(NotifChannel.GAMES, NotifArea.QUIZ.channel)
        assertEquals(NotifChannel.THANKS, NotifArea.GOOD_NEWS.channel)
        assertEquals(NotifChannel.PLAN, NotifArea.COUNTDOWN.channel)
        assertEquals(NotifChannel.PLAN, NotifArea.LISTS.channel)
        assertEquals(NotifChannel.REMINDER, NotifArea.ANNIVERSARY.channel)
        assertEquals(NotifChannel.TALK, NotifArea.REVIEW.channel)
        assertEquals(NotifChannel.REMINDER, NotifArea.STREAK.channel)
    }

    @Test fun `Sperrbildschirm neutral, bei Spielen je Aktion`() {
        assertEquals("Neue Stimmung", de.nicgeon.couplesapp.core.i18n.t(NotifLook.publicTextOf(ev(PushEventType.PARTNER_MOOD, name = "Ben"))))
        assertEquals("Eine Berührung", de.nicgeon.couplesapp.core.i18n.t(NotifLook.publicTextOf(ev(PushEventType.TOUCH, "kiss", "Ben"))))
        assertEquals("Du bist dran", de.nicgeon.couplesapp.core.i18n.t(NotifLook.publicTextOf(ev(PushEventType.GAME, "turn", "Ben", "connect4"))))
        assertEquals("Ein Termin rückt näher", de.nicgeon.couplesapp.core.i18n.t(NotifLook.publicTextOf(ev("""{"type":"countdown","action":"d7"}"""))))
        // Nie ein Name oder ein Gefühl
        PushEventType.entries.forEach { type ->
            listOf(null, "invite", "turn", "kiss", "hungry").forEach { action ->
                val text = de.nicgeon.couplesapp.core.i18n.t(NotifLook.publicTextOf(PushEvent(type, null, null, action = action, name = "Ben", mood = "IN_LOVE")))
                assertFalse("$type $action: $text", text.contains("Ben"))
                assertFalse("$type $action: $text", text.contains("verliebt", ignoreCase = true))
            }
        }
    }

    @Test fun `Schaltflaechen nur, wo sie ohne Text gehen`() {
        val kiss = NotifLook.actionsOf(ev(PushEventType.TOUCH, "kiss", "Ben"))
        assertEquals(NotifAction(NotifActionKind.SEND_TOUCH, R.string.notif_action_kiss_back, "kiss"), kiss.first())
        assertEquals(NotifActionKind.OPEN, kiss.last().kind)
        assertEquals("nudge", NotifLook.actionsOf(ev(PushEventType.TOUCH, "nudge")).first().touch)
        assertEquals("think", NotifLook.actionsOf(ev(PushEventType.TOUCH, "think")).first().touch)
        assertEquals("think", NotifLook.actionsOf(ev(PushEventType.PARTNER_MOOD, name = "Ben")).first().touch)
        // Umarmen braucht beide gleichzeitig: nur „Mitmachen“, das die App öffnet
        assertEquals(listOf(NotifAction(NotifActionKind.OPEN, R.string.hug_join)), NotifLook.actionsOf(ev(PushEventType.TOUCH, "hug")))
        assertEquals(listOf(NotifActionKind.OPEN, NotifActionKind.LATER), NotifLook.actionsOf(ev(PushEventType.GAME, "invite", "Ben", "connect4")).map { it.kind })
        assertEquals(listOf(R.string.notif_action_play), NotifLook.actionsOf(ev(PushEventType.GAME, "turn", "Ben", "connect4")).map { it.label })
        assertTrue(NotifLook.actionsOf(ev(PushEventType.GAME, "finished", "Ben", "connect4")).isEmpty())
        assertEquals(listOf(NotifActionKind.FEED), NotifLook.actionsOf(ev(PushEventType.PET_STATE, "hungry")).map { it.kind })
        assertTrue(NotifLook.actionsOf(ev(PushEventType.PET_STATE, "left")).isEmpty())
        assertEquals(listOf(R.string.notif_action_answer), NotifLook.actionsOf(ev(PushEventType.DAILY_NEW)).map { it.label })
        assertEquals(listOf(R.string.notif_action_answer), NotifLook.actionsOf(ev(PushEventType.PARTNER_DAILY, name = "Ben")).map { it.label })
        assertTrue(NotifLook.actionsOf(ev(PushEventType.PARTNER_DAILY, "reaction", "Ben")).isEmpty())
        assertEquals(listOf(R.string.notif_action_join), NotifLook.actionsOf(ev(PushEventType.OFFLINE, "invite", "Ben")).map { it.label })
        assertTrue(NotifLook.actionsOf(ev(PushEventType.OFFLINE, "start", "Ben")).isEmpty())
        assertTrue(NotifLook.actionsOf(ev(PushEventType.RECEIVED)).isEmpty())
        // Direkt gesendet wird nur, was der Server als Berührung kennt
        PushEventType.entries.forEach { type ->
            listOf(null, "kiss", "nudge", "think", "hug", "invite", "hungry").forEach { action ->
                NotifLook.actionsOf(PushEvent(type, null, null, action = action)).filter { it.kind == NotifActionKind.SEND_TOUCH }.forEach {
                    assertTrue("$type $action", it.touch in NotifLook.TOUCH_BACK)
                }
            }
        }
    }

    @Test fun `kurzer Satz wird der Titel, die Zeile darunter der Text`() {
        val c = NotifLook.layout("Ben fühlt sich verliebt.", "Deine Lampe: glücklich", "Ben", "Neue Stimmung")
        assertEquals("Ben fühlt sich verliebt", c.title)
        assertEquals("Deine Lampe: glücklich", c.text)
        val bare = NotifLook.layout("Ben denkt an dich", null, "Ben", "Eine Berührung")
        assertEquals("Ben denkt an dich", bare.title)
        assertEquals("", bare.text)
    }

    @Test fun `zwei Saetze werden geteilt, ein langer kommt wie eine Nachricht`() {
        val pet = NotifLook.layout("Euer Haustier hat Hunger. Kümmert euch bald!", "Sattheit 20", null, "Neues vom Haustier")
        assertEquals("Euer Haustier hat Hunger", pet.title)
        assertEquals("Kümmert euch bald! · Sattheit 20", pet.text)
        assertEquals("Kümmert euch bald!\nSattheit 20", pet.bigText)
        val gesture = NotifLook.layout("Ben fragt: Brauchst du was?", null, "Ben", "Eine Geste")
        assertEquals("Ben fragt", gesture.title)
        assertEquals("Brauchst du was?", gesture.text)
        val game = NotifLook.layout("Ben lädt dich zu „Schiffe versenken“ ein", "Eine neue Partie", "Ben", "Eine Einladung zum Spielen")
        assertEquals("Ben", game.title)
        assertEquals("lädt dich zu „Schiffe versenken“ ein · Eine neue Partie", game.text)
        val long = NotifLook.layout("Ben hat einen eurer Träume als erlebt eingetragen ✨", null, "Ben", "Neues an der Pinnwand")
        assertEquals("Ben", long.title)
        assertEquals("hat einen eurer Träume als erlebt eingetragen ✨", long.text)
        // Ohne Namen vorn: die neutrale Kurzfassung oben, der ganze Satz darunter (nie zweimal der Bereich)
        val plant = NotifLook.layout("Eure Pflanze lässt die Blätter hängen. Ein gemeinsamer Tag hilft ihr wieder auf.", null, null, "Eure Pflanze")
        assertEquals("Eure Pflanze", plant.title)
        assertEquals("Eure Pflanze lässt die Blätter hängen. Ein gemeinsamer Tag hilft ihr wieder auf.", plant.text)
        val other = NotifLook.layout("Dein Schatz möchte einen Gutschein einlösen. Bestätigen?", null, "Ben", "Neues bei euren Gutscheinen")
        assertEquals("Neues bei euren Gutscheinen", other.title)
        listOf(pet, gesture, game, long, plant, other).forEach { assertTrue(it.title, it.title.length <= NotifLook.TITLE_MAX) }
    }

    @Test fun `alle Saetze der Meldungen ergeben einen kurzen Titel`() {
        val names = listOf("Ben", "Maximiliane")
        PushEventType.entries.forEach { type ->
            listOf(null, "invite", "turn", "finished", "kiss", "hug_wait", "hungry", "sad", "left", "lived", "proposed", "sealed", "pause", "wish_fulfilled", "d7").forEach { action ->
                names.forEach { n ->
                    val e = PushEvent(type, null, null, action = action, name = n, kind = "battleship", minutes = 45)
                    val c = NotifLook.layout(NotifLook.sentenceOf(e, "Mimi"), NotifLook.detailOf(e, "glücklich", 20), n, de.nicgeon.couplesapp.core.i18n.t(NotifLook.publicTextOf(e)))
                    assertTrue("$type $action: ${c.title}", c.title.length <= NotifLook.TITLE_MAX)
                    assertTrue("$type $action", c.title.isNotBlank())
                }
            }
        }
    }

    @Test fun `Haustier mit Namen, Zeile darunter mit Stand, nie Inhalte`() {
        assertEquals("Mimi hat Hunger. Kümmert euch bald!", NotifLook.sentenceOf(ev(PushEventType.PET_STATE, "hungry"), "Mimi"))
        assertEquals("Euer Haustier hat Hunger. Kümmert euch bald!", NotifLook.sentenceOf(ev(PushEventType.PET_STATE, "hungry"), null))
        assertEquals("Euer Haustier hat Hunger. Kümmert euch bald!", NotifLook.sentenceOf(ev(PushEventType.PET_STATE, "hungry"), "  "))
        assertEquals("Sattheit 20", NotifLook.detailOf(ev(PushEventType.PET_STATE, "hungry"), null, 20))
        assertNull(NotifLook.detailOf(ev(PushEventType.PET_STATE, "sad"), null, 20))
        assertEquals("Deine Lampe: glücklich", NotifLook.detailOf(ev(PushEventType.PARTNER_MOOD, name = "Ben"), "Glücklich", null))
        assertNull(NotifLook.detailOf(ev(PushEventType.PARTNER_MOOD, name = "Ben"), null, null))
        assertEquals("Tippe auf „Kuss zurück“", NotifLook.detailOf(ev(PushEventType.TOUCH, "kiss", "Ben"), null, null))
        assertNull(NotifLook.detailOf(ev(PushEventType.TOUCH, "hug", "Ben"), null, null))
        assertEquals("Eine neue Partie", NotifLook.detailOf(ev(PushEventType.GAME, "invite", "Ben", "battleship"), null, null))
        assertNull(NotifLook.detailOf(ev(PushEventType.GAME, "turn", "Ben", "battleship"), null, null))
        assertEquals("Tippe, um es anzusehen", NotifLook.detailOf(ev("""{"type":"photo","action":"added","count":"1"}"""), null, null))
        assertEquals("Tippe, um sie anzusehen", NotifLook.detailOf(ev("""{"type":"photo","action":"added","count":"3"}"""), null, null))
        // Ein langer Satz mit dem Namen vorn: der Name oben, der Rest darunter
        val e = ev("""{"type":"photo","action":"added","count":"3","name":"Ben"}""")
        val c = NotifLook.layout(NotifLook.sentenceOf(e, null), NotifLook.detailOf(e, null, null), "Ben", "Neues zu euren Fotos")
        assertEquals("Ben", c.title)
        assertEquals("hat 3 Fotos in eure Erinnerungen gelegt · Tippe, um sie anzusehen", c.text)
    }

    @Test fun `Name fett, Initiale nur, wenn es um die andere Person geht`() {
        assertEquals(0 until 3, NotifLook.nameRange("Ben denkt an dich", "Ben"))
        assertNull(NotifLook.nameRange("Euer Haustier hat Hunger", "Ben"))
        assertNull(NotifLook.nameRange("Ben denkt an dich", null))
        assertEquals("B", NotifLook.initialOf("ben"))
        assertEquals("Ö", NotifLook.initialOf(" özge"))
        assertNull(NotifLook.initialOf("💜 Schatz"))
        assertNull(NotifLook.initialOf(""))
        val touch = ev(PushEventType.TOUCH, "kiss", "Ben")
        assertEquals("B", NotifLook.badgeOf(touch, touch.body()))
        val pet = ev(PushEventType.PET_STATE, "hungry", "Ben")
        assertNull(NotifLook.badgeOf(pet, NotifLook.sentenceOf(pet, "Mimi")))
    }

    @Test fun `grosses Bild bei Stimmung, Beruehrung und Countdown`() {
        assertTrue(NotifLook.hasBigPicture(PushEvent(PushEventType.PARTNER_MOOD, null, null, name = "Ben", mood = "IN_LOVE")))
        assertFalse(NotifLook.hasBigPicture(ev(PushEventType.PARTNER_MOOD)))
        assertTrue(NotifLook.hasBigPicture(ev(PushEventType.TOUCH, "kiss")))
        assertFalse(NotifLook.hasBigPicture(ev(PushEventType.TOUCH, "hug")))
        assertTrue(NotifLook.hasBigPicture(ev("""{"type":"countdown","action":"d1"}""")))
        assertFalse(NotifLook.hasBigPicture(ev("""{"type":"countdown","action":"spaeter"}""")))
        assertFalse(NotifLook.hasBigPicture(ev(PushEventType.GAME, "turn", "Ben", "battleship")))
        assertEquals(7, NotifLook.countdownDays(ev("""{"type":"countdown","action":"d7"}""")))
        assertEquals(0, NotifLook.countdownDays(ev("""{"type":"countdown","action":"d0"}""")))
        assertNull(NotifLook.countdownDays(ev(PushEventType.GAME, "turn")))
    }

    @Test fun `jeder Bereich hat Text in der Kopfzeile und eine Kurzfassung`() {
        NotifArea.entries.forEach { a ->
            if (a != NotifArea.APP) assertTrue("$a", de.nicgeon.couplesapp.core.i18n.t(a.label).isNotBlank())
            val public = de.nicgeon.couplesapp.core.i18n.t(a.publicText)
            assertTrue("$a", public.isNotBlank())
            // Die Kurzfassung ist auch der Titel, wenn ein langer Satz keinen Namen vorn hat
            assertTrue("$a: $public", public.length <= NotifLook.TITLE_MAX)
            assertEquals("$a", 0xFF, (a.color ushr 24).toInt())
        }
        assertEquals(0, NotifArea.APP.label)
    }

    @Test fun `mehrere Haustiere - Zahl statt Name, Fuettern nur bei einem, mit seiner Kennung`() {
        val one = ev("""{"type":"pet_state","action":"hungry","pet":"abc-1"}""")
        assertEquals("abc-1", one.petId)
        assertEquals("abc-1", NotifLook.actionsOf(one).single().petId)
        assertEquals("Bello hat Hunger. Kümmert euch bald!", NotifLook.sentenceOf(one, "Bello"))
        val three = ev("""{"type":"pet_state","action":"hungry","count":"3"}""")
        assertEquals("3 eurer Tiere haben Hunger", NotifLook.sentenceOf(three, "Mimi"))
        assertTrue(NotifLook.actionsOf(three).isEmpty())
        assertNull(NotifLook.detailOf(three, null, 20))
        listOf("sad", "left", "returned").forEach { a -> assertTrue("2" in NotifLook.sentenceOf(ev("""{"type":"pet_state","action":"$a","count":"2"}"""), "Mimi")) }
        assertNull(ev("""{"type":"pet_state","action":"hungry","pet":"${"x".repeat(80)}"}""").petId)
    }

    @Test fun `ein neues Tier nennt, wer es aufgenommen hat`() {
        val e = ev("""{"type":"pet_state","action":"adopted","pet":"abc-2","name":"Ben"}""")
        assertEquals("Ben hat ein neues Tier aufgenommen. Schau mal vorbei!", NotifLook.sentenceOf(e, "Mimi"))
        assertEquals(NotifArea.PET, NotifLook.areaOf(e))
    }
}
