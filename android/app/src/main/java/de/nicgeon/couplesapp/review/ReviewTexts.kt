package de.nicgeon.couplesapp.review

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.games.GameKind
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.core.network.ReviewCountdown
import de.nicgeon.couplesapp.core.network.ReviewListHighlight
import de.nicgeon.couplesapp.core.network.ReviewWeek
import de.nicgeon.couplesapp.countdown.anniversaryNumber
import de.nicgeon.couplesapp.countdown.relativeDays

/** Die Sätze zu Berührungen, Listen und Countdowns: Brief, PDF und Story nehmen dieselben, damit sie überall gleich lauten. */
object ReviewTexts {
    /** „Ihr habt euch 32 Zeichen geschickt (Anna 17, Ben 15).“ plus gemeinsam gehaltene Umarmungen; null ohne Zeichen. */
    fun touchStory(w: ReviewWeek, myName: String, partnerName: String): String? {
        val total = RecapPlan.touchTotal(w)
        if (total == 0) return null
        return buildString {
            append(tPlural(R.plurals.review_touch_total, total, myName, w.touches.sentMe, partnerName, w.touches.sentPartner))
            if (w.touches.hugsTogether > 0) { append(' '); append(tPlural(R.plurals.review_touch_hugs_together, w.touches.hugsTogether)) }
        }
    }

    /**
     * „Eure gemeinsamen Tage haben dir 23 Punkte gebracht. Du hast Ben 20 geschenkt, Ben dir 7. 2 Käufe im Shop.“ – nur die Teile, zu denen es
     * etwas gibt; null ohne Punkte. Nie ein Grund und nie der Name eines Angebots.
     */
    fun pointsStory(w: ReviewWeek, partnerName: String): String? {
        if (!RecapPlan.hasPoints(w)) return null
        val p = w.points
        return buildList {
            if (p.earned > 0) add(tPlural(R.plurals.review_points_earned, p.earned))
            when {
                p.gave > 0 && p.received > 0 -> add(t(R.string.review_points_both, partnerName, p.gave, p.received))
                p.gave > 0 -> add(t(R.string.review_points_gave, partnerName, p.gave))
                p.received > 0 -> add(t(R.string.review_points_received, partnerName, p.received))
            }
            if (p.purchases > 0) add(tPlural(R.plurals.review_points_purchases, p.purchases))
        }.joinToString(" ")
    }

    /**
     * „Ihr habt 4 Partien zu Ende gespielt: Tic-Tac-Toe 2×, Memory 1×, Wörter-Duell 1×. Du hast 2 gewonnen, Ben 1, 1 ging ohne Sieger aus.“ – nur die Teile,
     * zu denen es etwas gibt; null ohne Partien. Nie ein Inhalt aus einem Spiel.
     */
    fun gamesStory(w: ReviewWeek, partnerName: String): String? {
        if (!RecapPlan.hasGames(w)) return null
        val g = w.games
        val kinds = g.kinds.mapNotNull { k -> GameKind.fromWire(k.kind)?.let { "${t(it.title)} ${k.count}×" } }.take(MAX_GAME_KINDS).joinToString(", ")
        val score = buildList {
            if (g.won + g.lost > 0) add(t(R.string.review_games_score, g.won, partnerName, g.lost))
            if (g.draw + g.together > 0) add(tPlural(R.plurals.review_games_none, g.draw + g.together))
        }.joinToString(" ")
        return listOf(tPlural(R.plurals.review_games_played, g.played) + if (kinds.isNotEmpty()) ": $kinds." else ".", score).filter { it.isNotBlank() }.joinToString(" ")
    }

    private const val MAX_GAME_KINDS = 4

    /** Anzahl je Listenart: „3× Date-Ideen · 1× Wunschliste“; leer, wenn nichts erledigt ist. */
    fun listKinds(w: ReviewWeek): String = listOf(
        w.lists.dates to R.string.lists_kind_dates, w.lists.wish to R.string.lists_kind_wish,
        w.lists.bucket to R.string.lists_kind_bucket, w.lists.free to R.string.lists_kind_free
    ).filter { it.first > 0 }.joinToString(" · ") { "${it.first}× ${t(it.second)}" }

    /** Zusatz zu einem hervorgehobenen Punkt: Foto in den Erinnerungen und/oder wie lange er auf der Liste stand; null, wenn nichts zu sagen ist. */
    fun highlightNote(h: ReviewListHighlight): String? {
        val parts = buildList {
            if (h.hasPhoto) add(t(R.string.review_lists_photo))
            waited(h.waitedDays)?.let { add(it) }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    /** „stand seit 3 Wochen auf der Liste“ ab einer Woche, ab 60 Tagen in Monaten; null davor. */
    fun waited(days: Int): String? = when {
        days >= 60 -> tPlural(R.plurals.review_lists_waited_months, days / 30)
        days >= 7 -> tPlural(R.plurals.review_lists_waited_weeks, days / 7)
        else -> null
    }

    /** Name eines Countdowns in der Oberfläche (der Jahrestag hat im Backend keinen). */
    fun countdownTitle(c: ReviewCountdown): String = c.title.ifBlank { t(R.string.countdown_anniversary) }

    /** Satz zu einem in der Woche erreichten Termin; beim Jahrestag mit der Zahl der Jahre. */
    fun reachedLine(c: ReviewCountdown): String =
        if (c.kind == "anniversary" && c.years >= 1) t(R.string.review_countdown_reached_anniv, anniversaryNumber(c.years) ?: countdownTitle(c), tPlural(R.plurals.review_countdown_years_together, c.years))
        else t(R.string.review_countdown_reached, countdownTitle(c))

    /** „Als Nächstes: Urlaub, in 17 Tagen.“ */
    fun nextLine(c: ReviewCountdown): String = t(R.string.review_countdown_next, countdownTitle(c), relativeDays(c.daysLeft))
}
