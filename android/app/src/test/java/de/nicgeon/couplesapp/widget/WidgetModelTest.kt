package de.nicgeon.couplesapp.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.countdown.CountdownCalendar
import de.nicgeon.couplesapp.pet.PetPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

class WidgetModelTest {
    @Before fun setUp() = TestStrings.install()

    private val today = LocalDate.of(2026, 10, 14)
    private val now = LocalDateTime.of(2026, 10, 14, 10, 30)

    // ---------------------------------------------------------------- Einstellungen

    @Test fun `Tasten ohne Angabe oder mit Unbrauchbarem sind die Voreinstellung`() {
        assertEquals(WIDGET_TOUCH_DEFAULT, parseTouchKeys(null))
        assertEquals(WIDGET_TOUCH_DEFAULT, parseTouchKeys(""))
        assertEquals(WIDGET_TOUCH_DEFAULT, parseTouchKeys("foo,bar"))
    }

    @Test fun `Tasten ohne Doppelte, nur bekannte, hoechstens drei, in der gewaehlten Reihenfolge`() {
        assertEquals(listOf("hug", "kiss"), parseTouchKeys(" hug , kiss,hug,xyz"))
        assertEquals(listOf("hug", "think", "nudge"), parseTouchKeys("hug,think,nudge,kiss"))
        assertEquals(listOf("nudge"), parseTouchKeys("nudge"))
    }

    @Test fun `Einstellungen aus dem Zustand eines Widgets, Unbrauchbares wird zur Voreinstellung`() {
        assertEquals(WidgetSettings(), mutablePreferencesOf().toSettings())
        val prefs = mutablePreferencesOf(
            WidgetKeys.THEME to WIDGET_THEME_DARK, WidgetKeys.TOUCH_KEYS to "think,kiss", WidgetKeys.COUNTDOWN to "abc-123", WidgetKeys.SHOW_QUESTION to false
        )
        assertEquals(WidgetSettings(WIDGET_THEME_DARK, listOf("think", "kiss"), "abc-123", false), prefs.toSettings())
        val broken = mutablePreferencesOf(WidgetKeys.THEME to "neon", WidgetKeys.COUNTDOWN to "x".repeat(200))
        assertEquals(WIDGET_THEME_AUTO, broken.toSettings().theme)
        assertEquals(WIDGET_COUNTDOWN_NEXT, broken.toSettings().countdown)
    }

    @Test fun `Hell und Dunkel, automatisch folgt dem System`() {
        assertTrue(resolveDark(WIDGET_THEME_DARK, systemNight = false))
        assertFalse(resolveDark(WIDGET_THEME_LIGHT, systemNight = true))
        assertTrue(resolveDark(WIDGET_THEME_AUTO, systemNight = true))
        assertFalse(resolveDark(null, systemNight = false))
    }

    @Test fun `Rueckmeldung der Taste gilt nur kurz`() {
        val prefs = mutablePreferencesOf(WidgetKeys.SENT_KIND to "kiss", WidgetKeys.SENT_OK to true, WidgetKeys.SENT_AT to 10_000L)
        assertEquals("kiss" to true, touchFeedback(prefs, 10_000L))
        assertEquals("kiss" to true, touchFeedback(prefs, 10_000L + WIDGET_FEEDBACK_MS - 1))
        assertNull(touchFeedback(prefs, 10_000L + WIDGET_FEEDBACK_MS))
        assertNull(touchFeedback(prefs, 9_000L)) // Uhr zurückgestellt
        assertNull(touchFeedback(mutablePreferencesOf(), 10_000L))
        val failed = mutablePreferencesOf(WidgetKeys.SENT_KIND to "nudge", WidgetKeys.SENT_OK to false, WidgetKeys.SENT_AT to 10_000L)
        assertEquals("nudge" to false, touchFeedback(failed, 11_000L))
    }

    @Test fun `Tippziele sind eine feste Liste`() {
        assertTrue(WidgetTarget.isValid(WidgetTarget.STREAK))
        assertTrue(WidgetTarget.isValid("kitchen"))
        assertFalse(WidgetTarget.isValid(null))
        assertFalse(WidgetTarget.isValid("account"))
        assertFalse(WidgetTarget.isValid("../etc"))
    }

    // ---------------------------------------------------------------- Frage des Tages

    private val question = "Was hat dich diese Woche zum Lächeln gebracht?"

    @Test fun `Frage des Tages - die vier Zustaende`() {
        fun ui(mine: Boolean, partner: Boolean, show: Boolean = true) = dailyUi(WidgetDaily(today.toString(), question, mine, partner), today, show)
        assertEquals(DailyState.OPEN, ui(false, false).state)
        assertEquals(DailyState.WAITING, ui(true, false).state)
        assertEquals(DailyState.PARTNER, ui(false, true).state)
        assertEquals(DailyState.BOTH, ui(true, true).state)
        assertEquals(question, ui(false, false).text)
    }

    @Test fun `Frage des Tages - verborgen oder von gestern zeigt keinen Text`() {
        assertNull(dailyUi(WidgetDaily(today.toString(), question, false, false), today, showText = false).text)
        val stale = dailyUi(WidgetDaily(today.minusDays(1).toString(), question, mine = true, partner = true), today, true)
        assertEquals(DailyState.OPEN, stale.state)
        assertNull(stale.text)
        val none = dailyUi(null, today, true)
        assertEquals(DailyState.OPEN, none.state)
        assertNull(none.text)
    }

    // ---------------------------------------------------------------- Countdown

    private fun cd(id: String, date: LocalDate, title: String = id, kind: String = "custom", yearly: Boolean = false, icon: String = "plane") =
        CountdownItem(id = id, kind = kind, title = title, date = date.toString(), yearly = yearly, icon = icon, createdAt = "2026-10-01T08:00:00Z")

    private val items = listOf(
        cd("trip", today.plusDays(17), "Urlaub"),
        cd("concert", today.plusDays(52), "Konzert", icon = "ticket"),
        cd("anniv", today.plusDays(59).minusYears(3), "", kind = "anniversary", yearly = true, icon = "ring"),
        cd("past", today.minusDays(9), "Wochenende am See")
    )

    @Test fun `Countdown - der naechste, die uebrigen dahinter, Vergangenes zaehlt nicht`() {
        val pick = pickCountdown(items, WIDGET_COUNTDOWN_NEXT, today, "Jahrestag")
        assertEquals("trip", pick.shown?.id)
        assertEquals(CountdownCalendar.Next("Urlaub", "plane", 17, false, 0), pick.face)
        assertEquals(listOf("concert", "anniv"), pick.others.map { it.id })
    }

    @Test fun `Countdown - ein bestimmter Termin, der Jahrestag bekommt seinen Namen`() {
        val pick = pickCountdown(items, "anniv", today, "Jahrestag")
        assertEquals("anniv", pick.shown?.id)
        assertEquals(CountdownCalendar.Next("Jahrestag", "ring", 59, true, 3), pick.face)
        assertEquals(listOf("trip", "concert"), pick.others.map { it.id })
    }

    @Test fun `Countdown - verschwundener oder vergangener Termin faellt auf den naechsten zurueck`() {
        assertEquals("trip", pickCountdown(items, "gone", today, "Jahrestag").shown?.id)
        assertEquals("trip", pickCountdown(items, "past", today, "Jahrestag").shown?.id)
    }

    @Test fun `Countdown - ohne Daten das leere Blatt, ohne Termine ebenfalls`() {
        assertEquals(CountdownCalendar.Empty, pickCountdown(null, WIDGET_COUNTDOWN_NEXT, today, "Jahrestag").face)
        val empty = pickCountdown(emptyList(), WIDGET_COUNTDOWN_NEXT, today, "Jahrestag")
        assertEquals(CountdownCalendar.Empty, empty.face)
        assertTrue(empty.others.isEmpty())
    }

    @Test fun `Countdown - am Tag selbst zeigt das Blatt heute`() {
        val face = pickCountdown(listOf(cd("today", today, "Treffen")), WIDGET_COUNTDOWN_NEXT, today, "Jahrestag").face as CountdownCalendar.Next
        assertEquals(0, face.days)
    }

    // ---------------------------------------------------------------- Haustier

    private fun pet(status: String = "OK", hunger: Int = 80, happiness: Int = 90) =
        PetResponse("Mimi", "cat", hunger, happiness, null, null, null, status = status)

    @Test fun `Haustier - Hunger und Weggehen gehen vor der Pose`() {
        assertEquals("ist unterwegs", petMoodText(pet("AWAY"), PetPose.AWAY))
        assertEquals("hat Hunger", petMoodText(pet("HUNGRY"), PetPose.SLEEPY))
        assertEquals("ist traurig", petMoodText(pet("SAD"), PetPose.SLEEPY))
        assertEquals("Glücklich", petMoodText(pet(), PetPose.HAPPY))
    }

    @Test fun `Haustier - ein ruhiger Punkt nur bei Hunger oder Traurigkeit`() {
        assertTrue(petNeedsAttention(pet("HUNGRY")))
        assertTrue(petNeedsAttention(pet("SAD")))
        assertFalse(petNeedsAttention(pet("OK")))
        assertFalse(petNeedsAttention(pet("AWAY")))
    }

    // ---------------------------------------------------------------- Stand

    @Test fun `Stand - nur wenn der Versuch gescheitert ist und es einen gibt`() {
        val at = LocalDateTime.of(2026, 10, 14, 14, 2).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertNull(staleTime(WidgetSnapshot(updatedAt = at, offline = false), ZoneOffset.UTC))
        assertNull(staleTime(WidgetSnapshot(updatedAt = 0, offline = true), ZoneOffset.UTC))
        assertEquals(LocalTime.of(14, 2), staleTime(WidgetSnapshot(updatedAt = at, offline = true), ZoneOffset.UTC))
    }

    @Test fun `Mitternacht - Wartezeit bis zum naechsten Tag`() {
        assertEquals(Duration.ofHours(13).plusMinutes(30), WidgetRefresh.delayUntilNextMidnight(LocalDateTime.of(2026, 10, 14, 10, 30)))
        assertEquals(Duration.ofMinutes(1), WidgetRefresh.delayUntilNextMidnight(LocalDateTime.of(2026, 12, 31, 23, 59)))
        assertEquals(Duration.ofHours(24), WidgetRefresh.delayUntilNextMidnight(LocalDateTime.of(2026, 10, 14, 0, 0)))
    }

    // ---------------------------------------------------------------- Wohnzimmer

    @Test fun `Wohnzimmer - Zustand aus dem Stand, Dekoration nur wenn gewollt`() {
        val annivToday = cd("anniv", today.minusYears(3), "", kind = "anniversary", yearly = true, icon = "ring")
        val snap = sampleSnapshot(now, "Ben").copy(countdowns = listOf(annivToday))
        val on = roomStateFor(WidgetInput(snap, "Anna", now, systemNight = false, windowTime = true, decoOn = true), dark = false)
        assertEquals(3, on.deco.stage)
        assertEquals(3, on.deco.years)
        assertEquals("IN_LOVE", on.myMoodId)
        assertEquals("Ben", on.partnerName)
        assertEquals("cat", on.petSpecies)
        assertEquals(12, on.streakDays)
        val off = roomStateFor(WidgetInput(snap, "Anna", now, systemNight = false, windowTime = true, decoOn = false), dark = false)
        assertEquals(0, off.deco.stage)
    }

    @Test fun `Wohnzimmer - Valentinstag mit eigenem Schalter, der Jahrestag geht vor`() {
        val valentine = LocalDateTime.of(2027, 2, 14, 10, 0)
        fun state(season: Boolean, deco: Boolean, anniversary: Boolean) = roomStateFor(
            WidgetInput(
                sampleSnapshot(valentine, "Ben").copy(countdowns = if (anniversary) listOf(cd("anniv", LocalDate.of(2024, 2, 16), "", kind = "anniversary", yearly = true, icon = "ring")) else emptyList()),
                "Anna", valentine, systemNight = false, decoOn = deco, seasonOn = season
            ), dark = false
        ).season.active
        assertEquals(true, state(season = true, deco = true, anniversary = false))
        assertEquals("nur die eigenen Feiertage aus", true, state(season = true, deco = false, anniversary = true))
        assertEquals("Jahrestag geht vor", false, state(season = true, deco = true, anniversary = true))
        assertEquals("nur die Saison aus", false, state(season = false, deco = true, anniversary = false))
    }

    @Test fun `Wohnzimmer - ohne Tageszeit im Fenster ist es hell Tag und dunkel Nacht`() {
        fun tod(dark: Boolean, windowTime: Boolean) =
            roomStateFor(WidgetInput(sampleSnapshot(now, "Ben"), "Anna", LocalDateTime.of(2026, 10, 14, 2, 0), dark, windowTime), dark).timeOfDay
        assertEquals(de.nicgeon.couplesapp.home.TimeOfDay.NIGHT, tod(dark = false, windowTime = true))
        assertEquals(de.nicgeon.couplesapp.home.TimeOfDay.DAY, tod(dark = false, windowTime = false))
        assertEquals(de.nicgeon.couplesapp.home.TimeOfDay.NIGHT, tod(dark = true, windowTime = false))
    }

    @Test fun `Wohnzimmer - noch nicht geladene Countdowns haengen noch keinen Kalender auf`() {
        val snap = sampleSnapshot(now, "Ben").copy(countdowns = null)
        assertEquals(CountdownCalendar.Hidden, roomStateFor(WidgetInput(snap, "Anna", now, false), dark = false).countdown)
    }

    @Test fun `Beispielstand fuer Vorschauen ist vollstaendig`() {
        val s = sampleSnapshot(now)
        assertTrue(s.loggedIn && s.hasPartner)
        assertNotNull(s.streak); assertNotNull(s.pet); assertNotNull(s.daily)
        assertEquals(3, s.countdowns?.size)
        assertTrue(s.updatedAt > 0)
    }
}
