package de.nicgeon.couplesapp.push

import de.nicgeon.couplesapp.core.i18n.t
import android.content.Context
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.notify.AppForeground
import de.nicgeon.couplesapp.notify.NotifArea
import de.nicgeon.couplesapp.notify.NotifArt
import de.nicgeon.couplesapp.notify.NotifArtInput
import de.nicgeon.couplesapp.notify.NotifCopy
import de.nicgeon.couplesapp.notify.NotifLook
import de.nicgeon.couplesapp.notify.NotifOpen
import de.nicgeon.couplesapp.widget.WidgetTarget
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.notify.Notifier
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import de.nicgeon.couplesapp.pairing.shownName
import de.nicgeon.couplesapp.pairing.toResponse
import kotlinx.coroutines.flow.asSharedFlow

/** Gibt eingehende Meldungen an die offene App weiter, damit die Gutschein-Liste sofort nachlädt. */
object PushBus {
    private val flow = MutableSharedFlow<PushEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PushEvent> = flow.asSharedFlow()
    fun emit(event: PushEvent) {
        flow.tryEmit(event)
    }
}

object PushHandler {
    /** Tippen auf die Meldung öffnet die Gutscheine. */
    const val ACTION_OPEN_VOUCHERS = "de.nicgeon.couplesapp.action.OPEN_VOUCHERS"

    /** Tippen auf eine Countdown-Meldung öffnet die Countdown-Seite. */
    const val ACTION_OPEN_COUNTDOWN = "de.nicgeon.couplesapp.action.OPEN_COUNTDOWN"

    /** Nimmt eine offene Umarmungs-Meldung weg (der Bildschirm ist offen oder die Umarmung ist vorbei). */
    fun cancelHug(context: Context) {
        runCatching { androidx.core.app.NotificationManagerCompat.from(context).cancel(ID_HUG) }
    }

    /** Wie die App den Partner nennt (Spitzname, sonst Anzeigename), aus dem Zwischenspeicher; null ohne Partner oder bei einem Fehler. */
    private suspend fun localPartnerName(context: Context): String? = runCatching {
        de.nicgeon.couplesapp.core.data.AppDatabase.getInstance(context.applicationContext).partnerDao().observe().first()
            ?.let { it.toResponse().shownName() }?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    /** Tippen auf eine Meldung zu den Minispielen öffnet die Spiele. */
    const val ACTION_OPEN_GAMES = "de.nicgeon.couplesapp.action.OPEN_GAMES"

    /** Tippen auf eine Meldung zur Fotoquelle öffnet Konto > Erinnerungen. */
    const val ACTION_OPEN_PHOTO_SOURCE = "de.nicgeon.couplesapp.action.OPEN_PHOTO_SOURCE"

    /** Tippen auf eine Listen-Meldung öffnet die Listen. */
    const val ACTION_OPEN_LISTS = "de.nicgeon.couplesapp.action.OPEN_LISTS"

    /** Tippen auf eine Punkte-Meldung öffnet die Punkte. */
    const val ACTION_OPEN_POINTS = "de.nicgeon.couplesapp.action.OPEN_POINTS"
    const val ACTION_OPEN_WISHES = "de.nicgeon.couplesapp.action.OPEN_WISHES"

    /** Punkte-Meldungen ohne Mitteilung: die App lädt nur nach. */
    val SILENT_POINTS: Set<String> = setOf("look", "wishes")

    /** Tippen auf die Umarmungs-Meldung öffnet den Umarmungs-Bildschirm. */
    const val ACTION_OPEN_HUG = "de.nicgeon.couplesapp.action.OPEN_HUG"
    private const val ID_PUSH = 3001
    private const val ID_HUG = ID_PUSH + 500
    /** So lange bleibt eine Einladung offen (siehe HugStore im Backend): danach verschwindet die Meldung von selbst. */
    private const val HUG_TIMEOUT_MS = 30 * 60_000L

    /**
     * Wohin Tippen auf die Meldung führt: auf die Seite, um die es geht (Stimmung und Verknüpfung auf die Startseite, Quiz, Haustier, Frage des Tages,
     * Streak, Wochenrückblick, Berührung, Gutscheine, Listen, Spiele, Punkte, Countdowns, Fotoquelle, Umarmung).
     * Eine unbekannte Art von BonBon führt wie bisher zu den Gutscheinen.
     */
    fun openFor(event: PushEvent): NotifOpen = when {
        event.type?.isVoucher != false -> NotifOpen.action(ACTION_OPEN_VOUCHERS)
        event.isCountdown -> NotifOpen.action(ACTION_OPEN_COUNTDOWN)
        event.isHug -> NotifOpen.action(ACTION_OPEN_HUG)
        else -> when (event.type) {
            // Eine Überraschung liegt im Wohnzimmer, auch die ausgepackte zeigt sich dort; ein erfüllter Wunsch öffnet den Wunschzettel, alles andere die Punkte
            PushEventType.POINTS -> when (event.action) {
                "surprise", "surprise_opened" -> NotifOpen.target(WidgetTarget.HOME)
                "wish_fulfilled" -> NotifOpen.action(ACTION_OPEN_WISHES)
                else -> NotifOpen.action(ACTION_OPEN_POINTS)
            }
            PushEventType.PARTNER_LIST -> NotifOpen.action(ACTION_OPEN_LISTS)
            PushEventType.DREAMS -> NotifOpen.target(WidgetTarget.DREAMS)
            PushEventType.WEEK_TALK -> NotifOpen.target(WidgetTarget.WEEK_TALK)
            PushEventType.ADVENTURE -> NotifOpen.target(WidgetTarget.ADVENTURES)
            PushEventType.THANKS -> NotifOpen.target(WidgetTarget.THANKS)
            PushEventType.GOOD_NEWS -> NotifOpen.target(WidgetTarget.GOOD_NEWS)
            PushEventType.QUARREL -> NotifOpen.target(WidgetTarget.QUARREL)
            PushEventType.OFFLINE -> NotifOpen.target(WidgetTarget.OFFLINE)
            // Eine Geste wartet oben auf der Startseite auf die Antwort; die Antwort steht im Blatt an der Lampe
            PushEventType.GESTURE -> NotifOpen.target(WidgetTarget.HOME)
            PushEventType.PHOTO_SOURCE -> NotifOpen.action(ACTION_OPEN_PHOTO_SOURCE)
            PushEventType.PHOTO -> NotifOpen.target(WidgetTarget.MEMORIES)
            PushEventType.GAME -> NotifOpen.action(ACTION_OPEN_GAMES)
            PushEventType.PARTNER_QUIZ -> NotifOpen.target(WidgetTarget.QUIZ)
            PushEventType.PARTNER_PET, PushEventType.PET_STATE -> NotifOpen.target(WidgetTarget.PET)
            PushEventType.DAILY_NEW, PushEventType.PARTNER_DAILY -> NotifOpen.target(WidgetTarget.DAILY)
            PushEventType.STREAK_COMPLETE, PushEventType.STREAK_STATE -> NotifOpen.target(WidgetTarget.STREAK)
            PushEventType.WEEKLY_REVIEW -> NotifOpen.target(WidgetTarget.REVIEW)
            PushEventType.TOUCH -> NotifOpen.target(WidgetTarget.TOUCH) // Kuss, Anstupsen, „Ich denk an dich“: die Auswahl, um zu antworten
            else -> NotifOpen.target(WidgetTarget.HOME) // Stimmung des Partners und neue Verknüpfung: das Wohnzimmer
        }
    }

    /**
     * Eine Meldung, die nicht von BonBon stammt (z. B. die „Test-Benachrichtigung“ der ntfy-App): Sie beweist, dass der
     * Zustellweg steht, deshalb immer eine kurze feste Meldung, auch bei offener App. Der Inhalt wird nicht angezeigt.
     */
    fun handleUnrecognized(context: Context) {
        Notifier.post(context, NotifArea.APP, ID_PUSH + 1, t(R.string.app_name), t(R.string.push_test_received))
    }

    /**
     * Verarbeitet eine Live-Meldung (egal ob UnifiedPush oder FCM, egal ob von BonBon oder dem Couples-Backend). Ist die
     * App offen, lädt sie nach und zeigt nichts; sonst erscheint eine Mitteilung, deren Text nur aus dem Typ entsteht.
     * Die Nutzlast selbst wird nie geloggt.
     */
    suspend fun handle(context: Context, event: PushEvent) {
        PushBus.emit(event)
        // Neue Stimmung, Frage, Haustier, Countdown …: die Widgets laden gleich nach, unabhängig davon, ob die Mitteilung gezeigt wird
        if (event.type?.isVoucher != true) de.nicgeon.couplesapp.widget.WidgetRefresh.request(context)
        // Eine Auszeit der anderen Person: die sanfte Erinnerung an ihrem Ende stellt dieses Handy selbst (auch bei offener App); „wieder bereit“ nimmt sie zurück
        if (event.type == PushEventType.QUARREL) when (event.action) {
            "pause" -> if (event.minutes > 0) de.nicgeon.couplesapp.quarrel.QuarrelReminder.schedule(context, false, java.time.Instant.now().plusSeconds(event.minutes * 60L))
            "back" -> de.nicgeon.couplesapp.quarrel.QuarrelReminder.cancel(context, false)
        }
        // Zusammen offline: „ist dabei“ schaltet die Ruhe auf diesem Handy an und stellt die Mitteilung am Ende; früher beendet schaltet sie ab
        if (event.type == PushEventType.OFFLINE) when (event.action) {
            "start" -> if (event.ends > 0) {
                de.nicgeon.couplesapp.offline.OfflineQuiet.start(context, java.time.Instant.ofEpochSecond(event.ends), event.minutes)
                de.nicgeon.couplesapp.offline.OfflineQuiet.showRunning(context)
            }
            "ended" -> de.nicgeon.couplesapp.offline.OfflineQuiet.stop(context)
        }
        // Während der Zeit ruhen alle anderen Mitteilungen (der Server schickt ohnehin nichts; das hier fängt ab, was schon unterwegs war)
        if (event.type != PushEventType.OFFLINE && de.nicgeon.couplesapp.offline.OfflineQuiet.holds(context)) return
        val store = NotifStore(context.applicationContext)
        // Der Zustellweg ist eine eigene, ausdrückliche Wahl: Er hängt nicht am Schalter der lokalen Erinnerungen.
        // Welche Arten gemeldet werden, bestimmen die Schalter; die Android-Erlaubnis prüft Notifier.post.
        val prefs = store.loadPrefs()
        val wanted = when (event.type) {
            PushEventType.PARTNER_MOOD -> prefs.partnerMood
            PushEventType.PARTNER_QUIZ -> prefs.partnerQuiz
            PushEventType.PARTNER_PET, PushEventType.PET_STATE -> prefs.pet
            PushEventType.DAILY_NEW, PushEventType.PARTNER_DAILY -> prefs.daily
            // Das Wochengespräch gehört zum Rückblick am Sonntag und hat dessen Schalter
            PushEventType.WEEKLY_REVIEW, PushEventType.WEEK_TALK -> prefs.review
            PushEventType.TOUCH -> prefs.touch
            // Gesten an der Lampe sind Berührungen in Worten: derselbe Schalter
            PushEventType.GESTURE -> prefs.touch
            // „look“ (die andere Person hat im Zimmer etwas umgestellt) und „wishes“ (der Wunschzettel hat sich geändert) sind still: die App lädt nach,
            // eine Mitteilung gibt es nicht
            PushEventType.POINTS -> prefs.points && event.action !in SILENT_POINTS
            PushEventType.PARTNER_LIST -> prefs.lists
            PushEventType.PHOTO_SOURCE, PushEventType.PHOTO -> prefs.memories
            PushEventType.GAME -> prefs.games
            // „changed“ ist still: die Pinnwand lädt nach, eine Mitteilung gibt es nicht
            PushEventType.DREAMS -> prefs.dreams && event.action != "changed"
            // auch hier ist „changed“ still (gemerkt, Termin, lieber ein anderes)
            PushEventType.ADVENTURE -> prefs.adventures && event.action != "changed"
            // aufgefaltet und zurückgenommen sind still (changed): das Glas lädt nur nach
            PushEventType.THANKS -> prefs.thanks && event.action != "changed"
            // gelesen (changed) ist still: die Seite lädt nur nach
            PushEventType.GOOD_NEWS -> prefs.goodNews && event.action != "changed"
            // gelesen (changed) ist still: die Seite lädt nur nach
            PushEventType.QUARREL -> prefs.quarrel && event.action != "changed"
            // „Nicht jetzt“ und zurückgenommen (changed) sind still
            PushEventType.OFFLINE -> prefs.offline && event.action != "changed"
            // Der Jahrestag hat seinen eigenen Schalter (er gilt auch für die Tage davor), eigene Termine den Schalter „Countdowns“
            PushEventType.COUNTDOWN -> if (event.isAnniversary) prefs.anniversary else prefs.countdown
            PushEventType.STREAK_COMPLETE, PushEventType.STREAK_STATE -> prefs.streak
            else -> true // Gutscheine (inkl. unbekannter Typen) und Verknüpfung
        }
        if (!wanted || AppForeground.visible) return
        event.key?.let { if (!store.markPushSeen(it)) return }
        val isVoucher = event.type?.isVoucher != false
        // Eine eigene ID je Art: eine neue Stimmung ersetzt die alte Meldung, statt sie zu stapeln
        // (Jahrestag und eigene Termine bekommen je eine eigene Meldung, damit sie sich nicht gegenseitig ersetzen.)
        // (Eine Umarmung hat eine feste ID: die Erinnerung ersetzt die Einladung und meldet sich dabei erneut.)
        val id = if (event.isHug) ID_HUG else ID_PUSH + 10 + (event.type?.ordinal ?: 99) + if (event.isAnniversary) 100 else 0
        // Ohne Namen in der Nutzlast (unverschlüsseltes UnifiedPush) nimmt die Meldung den Namen aus dem lokalen Zwischenspeicher
        val named = if (event.name == null && !isVoucher) event.withLocalName(localPartnerName(context)) else event
        val look = present(context, named)
        Notifier.post(
            context, look.area, id, look.title, look.copy.text, bigText = look.copy.bigText,
            // Gesperrt nur die neutrale Kurzfassung der Art, außer man hat „Namen auf dem Sperrbildschirm“ eingeschaltet
            publicText = if (prefs.lockNames) null else t(NotifLook.publicTextOf(event)),
            publicTitle = t(R.string.app_name),
            open = openFor(event),
            showOnLockScreen = prefs.lockNames,
            timeoutMs = if (event.isHug) HUG_TIMEOUT_MS else 0,
            actions = NotifLook.actionsOf(event),
            // Zusammen offline: „ist dabei“ kommt trotz der gerade begonnenen Ruhe an, das frühere Ende meldet sich still
            silent = event.type == PushEventType.OFFLINE && event.action == "ended",
            duringOffline = event.type == PushEventType.OFFLINE,
            largeIcon = look.largeIcon,
            bigPicture = look.bigPicture
        )
    }

    /** Wie die Meldung aussieht: Bereich, Titel (Name fett), Text und Bilder. */
    private class Presented(val area: NotifArea, val title: CharSequence, val copy: NotifCopy, val largeIcon: android.graphics.Bitmap?, val bigPicture: android.graphics.Bitmap?)

    /**
     * Baut Titel, Text und Bilder aus der Meldung und dem, was die App schon weiß (eigene Stimmung, Haustier, Look des Paars), alles aus dem
     * Zwischenspeicher ohne Netz. Scheitert etwas davon, bleibt die Meldung lesbar, nur ohne Bild.
     */
    private suspend fun present(context: Context, event: PushEvent): Presented {
        val app = context.applicationContext
        val area = NotifLook.areaOf(event)
        val db = runCatching { de.nicgeon.couplesapp.core.data.AppDatabase.getInstance(app) }.getOrNull()
        val pet = if (area == NotifArea.PET) runCatching { if (event.petId == null) db?.petDao()?.get() else db?.petDao()?.byId(event.petId) }.getOrNull() else null
        val myMood = if (area == NotifArea.MOOD) runCatching { db?.moodDao()?.observe(de.nicgeon.couplesapp.mood.MOOD_OWNER_SELF)?.first()?.moodId }.getOrNull() else null
        val partnerMood = event.mood ?: if (area == NotifArea.GESTURE) runCatching { db?.moodDao()?.observe(de.nicgeon.couplesapp.mood.MOOD_OWNER_PARTNER)?.first()?.moodId }.getOrNull() else null
        val sentence = NotifLook.sentenceOf(event, pet?.name)
        val copy = if (event.isCountdown) NotifCopy(event.title(), sentence)
        else NotifLook.layout(sentence, NotifLook.detailOf(event, de.nicgeon.couplesapp.mood.knownMoodLabel(myMood), pet?.hunger), event.name, t(NotifLook.publicTextOf(event)))
        val look = if (pet != null) runCatching { de.nicgeon.couplesapp.points.ShopLook(de.nicgeon.couplesapp.widget.WidgetStore(app).load().look).forPet(pet.first, pet.coat, pet.outfit) }.getOrNull() else null
        val art = NotifArtInput(
            area = area, action = event.action, gameKind = event.kind?.takeIf { area == NotifArea.GAME }, partnerMood = partnerMood, myMood = myMood,
            petSpecies = pet?.species, petLook = look ?: de.nicgeon.couplesapp.points.ShopLook.Default, petPhase = pet?.phase ?: de.nicgeon.couplesapp.pet.PetPhase.ADULT,
            days = NotifLook.countdownDays(event), badge = NotifLook.badgeOf(event, sentence), partnerName = event.name
        )
        val large = NotifArt.largeIcon(app, art)
        val big = if (NotifLook.hasBigPicture(event)) NotifArt.bigPicture(app, art) else null
        return Presented(area, boldName(copy.title, event.name), copy, large, big)
    }

    /** Der Name im Titel fett („**Ben** fühlt sich verliebt“). */
    private fun boldName(title: String, name: String?): CharSequence {
        val range = NotifLook.nameRange(title, name) ?: return title
        return android.text.SpannableString(title).apply {
            setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), range.first, range.last + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
