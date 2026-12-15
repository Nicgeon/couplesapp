package de.nicgeon.couplesapp.home

// Die Seiten des Startbildschirms. Es gibt keine NavHost-Routen: HomeScreen hält die gewählte Seite als Zahl und zeigt genau eine.
// Die Leiste unten kennt vier Plätze (Zuhause, Ihr zwei, Erinnerungen, Konto) und in der Mitte den Berühren-Knopf; jede Seite gehört zu einem Platz
// und leuchtet ihn an (so lernt man, wo etwas wohnt, auch wenn man es über ein Möbel oder eine Meldung geöffnet hat).

internal const val TAB_START = 0
internal const val TAB_QUIZ = 1
internal const val TAB_PET = 2
internal const val TAB_VOUCHERS = 3
internal const val TAB_ACCOUNT = 4
internal const val TAB_MEMORIES = 5
internal const val TAB_DAILY = 6
internal const val TAB_REVIEW = 7
internal const val TAB_RECAP = 8
internal const val TAB_LISTS = 9
internal const val TAB_COUNTDOWN = 10
internal const val TAB_POINTS = 11
internal const val TAB_MOOD_HISTORY = 12
internal const val TAB_GAMES = 13

/** Verteiler „Ihr zwei“: alles, was man gemeinsam tut (Täglich, Spielen, Planen, Belohnen). */
internal const val TAB_TOGETHER = 14

/** Verteiler „Erinnerungen“: Fotos und Zeitleiste groß, darunter die Rückblicke. */
internal const val TAB_MEMORY_HUB = 15

/** Die Pinnwand in der Küche: Träume, Ziele und das Jahresgespräch. */
internal const val TAB_DREAMS = 16
internal const val TAB_WEEK_TALK = 17
internal const val TAB_ADVENTURES = 18
internal const val TAB_THANKS = 19

/** Gute Nachrichten: Freu dich mit mir! (Roadmap Punkt 25). */
internal const val TAB_GOOD_NEWS = 20

/** „Wenn’s knirscht“: Auszeit, versöhnen, sanft anfangen (Roadmap Punkt 26). */
internal const val TAB_QUARREL = 21

/** „Zusammen offline“: Handys weg, Zeit für euch (Roadmap Punkt 29). */
internal const val TAB_OFFLINE = 22

/** Alle Seiten, damit ein Test prüft, dass keine ohne Platz in der Leiste bleibt. */
internal val ALL_TABS = listOf(
    TAB_START, TAB_QUIZ, TAB_PET, TAB_VOUCHERS, TAB_ACCOUNT, TAB_MEMORIES, TAB_DAILY, TAB_REVIEW, TAB_RECAP, TAB_LISTS, TAB_COUNTDOWN,
    TAB_POINTS, TAB_MOOD_HISTORY, TAB_GAMES, TAB_TOGETHER, TAB_MEMORY_HUB, TAB_DREAMS, TAB_WEEK_TALK, TAB_ADVENTURES, TAB_THANKS, TAB_GOOD_NEWS, TAB_QUARREL, TAB_OFFLINE
)

/** Die vier Plätze der Leiste (der Berühren-Knopf in der Mitte ist keine Seite). */
internal enum class NavSlot { HOME, TOGETHER, MEMORIES, ACCOUNT }

/** Zu welchem Platz der Leiste eine Seite gehört: nach ihrem Inhalt, nicht danach, woher man kam. */
internal fun navSlotOf(tab: Int): NavSlot = when (tab) {
    TAB_START -> NavSlot.HOME
    TAB_TOGETHER, TAB_DAILY, TAB_PET, TAB_QUIZ, TAB_GAMES, TAB_LISTS, TAB_COUNTDOWN, TAB_POINTS, TAB_VOUCHERS, TAB_DREAMS, TAB_ADVENTURES, TAB_THANKS, TAB_GOOD_NEWS, TAB_QUARREL, TAB_OFFLINE -> NavSlot.TOGETHER
    TAB_MEMORY_HUB, TAB_MEMORIES, TAB_REVIEW, TAB_RECAP, TAB_MOOD_HISTORY, TAB_WEEK_TALK -> NavSlot.MEMORIES
    TAB_ACCOUNT -> NavSlot.ACCOUNT
    else -> NavSlot.HOME
}

/**
 * Welcher Platz der Leiste leuchtet: Hat man die Seite über einen Verteiler geöffnet ([returnTo]), leuchtet dessen Platz (so bleibt „Erinnerungen“ an, wenn
 * „Spielverlauf“ die Minispiele öffnet); sonst der Platz, zu dem der Inhalt der Seite gehört.
 */
internal fun effectiveNavSlot(tab: Int, returnTo: Int): NavSlot =
    if (tab != TAB_START && !isHub(tab) && isHub(returnTo)) navSlotOf(returnTo) else navSlotOf(tab)

/** Die Seite, auf die ein Platz der Leiste führt. */
internal fun tabOf(slot: NavSlot): Int = when (slot) {
    NavSlot.HOME -> TAB_START
    NavSlot.TOGETHER -> TAB_TOGETHER
    NavSlot.MEMORIES -> TAB_MEMORY_HUB
    NavSlot.ACCOUNT -> TAB_ACCOUNT
}

/** Ein Verteiler: Seiten, die nur auf andere Seiten führen. */
internal fun isHub(tab: Int): Boolean = tab == TAB_TOGETHER || tab == TAB_MEMORY_HUB

/**
 * Wohin „Zurück“ führt: Von einem Verteiler, vom Konto und von einer Seite, die man von der Startseite oder einer Meldung aus geöffnet hat, zur
 * Startseite; von einer Seite, die man über einen Verteiler geöffnet hat ([returnTo]), zurück zu diesem Verteiler.
 */
internal fun backTarget(tab: Int, returnTo: Int): Int = when {
    tab == TAB_START || isHub(tab) || tab == TAB_ACCOUNT -> TAB_START
    isHub(returnTo) -> returnTo
    else -> TAB_START
}

/** Wohin „Zurück“ von einer Seite führt, wenn man sie von [from] aus öffnet: nur ein Verteiler wird gemerkt, sonst die Startseite. */
internal fun returnToFor(from: Int): Int = if (isHub(from)) from else TAB_START

/** Die Seite, die eine Zeile der Verteiler öffnet (null für die Zeilen des Kontos, die das Konto selbst öffnet). Die Streak-Karte liegt auf der Startseite. */
internal fun hubTab(target: HubTarget): Int? = when (target) {
    HubTarget.DAILY -> TAB_DAILY
    HubTarget.WEEK_TALK -> TAB_WEEK_TALK
    HubTarget.STREAK -> TAB_START
    HubTarget.PET -> TAB_PET
    HubTarget.QUIZ -> TAB_QUIZ
    HubTarget.GAMES, HubTarget.GAMES_HISTORY -> TAB_GAMES
    HubTarget.LISTS -> TAB_LISTS
    HubTarget.DREAMS -> TAB_DREAMS
    HubTarget.ADVENTURES -> TAB_ADVENTURES
    HubTarget.THANKS -> TAB_THANKS
    HubTarget.GOOD_NEWS -> TAB_GOOD_NEWS
    HubTarget.QUARREL -> TAB_QUARREL
    HubTarget.OFFLINE -> TAB_OFFLINE
    HubTarget.COUNTDOWN -> TAB_COUNTDOWN
    HubTarget.POINTS -> TAB_POINTS
    HubTarget.VOUCHERS -> TAB_VOUCHERS
    HubTarget.MEMORIES, HubTarget.MEMORY_SETTINGS -> TAB_MEMORIES
    HubTarget.REVIEW -> TAB_REVIEW
    HubTarget.MOOD_HISTORY -> TAB_MOOD_HISTORY
    else -> null
}
