package de.nicgeon.couplesapp.offline

import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.i18n.tPlural
import java.time.Duration
import java.time.Instant

/** In welchem Stand die Seite ist. */
enum class OfflineStage {
    /** Nichts offen: Dauer wählen und fragen */
    IDLE,
    /** Ich habe gefragt, die andere Person hat noch nicht geantwortet */
    ASKED,
    /** Die andere Person fragt mich */
    INVITED,
    /** Die Zeit läuft */
    RUNNING
}

/**
 * Reine Regeln von „Zusammen offline“ (Roadmap Punkt 29), getestet in `OfflineLogicTest`. Bewusst ohne Punkte; die Zeit zählt ab 15 Minuten
 * für Streak und Zeitleiste, ein früheres Ende hat keine Folgen.
 */
object OfflineLogic {
    /** Ideen für die Zeit ohne Handy (nur Anregungen, nichts zum Antippen). */
    val IDEAS: List<Int> = listOf(R.string.offline_idea_walk, R.string.offline_idea_cook, R.string.offline_idea_board, R.string.offline_idea_talk)

    private fun instant(s: String?): Instant? = s?.let { runCatching { Instant.parse(it) }.getOrNull() }

    fun stage(o: OfflineOverview?, now: Instant = Instant.now()): OfflineStage = when {
        o == null -> OfflineStage.IDLE
        o.running != null && endOf(o.running)?.isAfter(now) == true -> OfflineStage.RUNNING
        o.invite != null && instant(o.invite.expiresAt)?.isAfter(now) != false -> if (o.invite.mine) OfflineStage.ASKED else OfflineStage.INVITED
        else -> OfflineStage.IDLE
    }

    /** Das Ende der laufenden Zeit. */
    fun endOf(r: OfflineRun?): Instant? = instant(r?.endsAt)

    /** Die Frage an mich, solange sie offen ist (für die Karte oben auf der Startseite). */
    fun inviteToMe(o: OfflineOverview?, now: Instant = Instant.now()): OfflineInvite? =
        if (stage(o, now) == OfflineStage.INVITED) o?.invite else null

    /** Die laufende Zeit, solange sie läuft. */
    fun runningNow(o: OfflineOverview?, now: Instant = Instant.now()): OfflineRun? = if (stage(o, now) == OfflineStage.RUNNING) o?.running else null

    /** Verbleibende Minuten, aufgerundet (bei 41:10 noch 42), nie unter 1, solange die Zeit läuft. */
    fun minutesLeft(r: OfflineRun?, now: Instant = Instant.now()): Int {
        val end = endOf(r) ?: return 0
        val ms = Duration.between(now, end).toMillis()
        if (ms <= 0) return 0
        return ((ms + 59_999) / 60_000).toInt().coerceAtLeast(1)
    }

    /** Anteil, der schon vorbei ist (0 bis 1), für den Ring. */
    fun progress(r: OfflineRun?, now: Instant = Instant.now()): Float {
        val start = instant(r?.startedAt) ?: return 0f
        val end = endOf(r) ?: return 0f
        val total = Duration.between(start, end).toMillis().coerceAtLeast(1)
        return (Duration.between(start, now).toMillis().toFloat() / total).coerceIn(0f, 1f)
    }

    /** Die beendete Zeit zeigt die Seite einmal als „Danach“, bis man „Fertig“ tippt ([seenId] merkt das Gerät). */
    fun doneToShow(o: OfflineOverview?, seenId: String?, now: Instant = Instant.now()): OfflineDone? {
        val last = o?.last ?: return null
        if (stage(o, now) == OfflineStage.RUNNING || last.id == seenId) return null
        return last
    }

    /** Titel der Karte „Danach“: planmäßig „60 Minuten zusammen offline“, früher beendet „Ihr wart 25 Minuten offline“. */
    fun doneTitle(d: OfflineDone): String =
        if (d.early) tPlural(R.plurals.offline_done_early_title, d.minutes) else tPlural(R.plurals.offline_done_title, d.minutes)

    /** Der Satz darunter: zählt es, steht der Streak dabei; sonst nur ein freundliches Wort, nie ein Vorwurf. */
    @StringRes
    fun doneSub(d: OfflineDone): Int = when {
        d.counts && !d.early -> R.string.offline_done_sub
        d.counts -> R.string.offline_done_sub_early
        else -> R.string.offline_done_sub_short
    }

    /** Ab wann die Zeit vorzeitig vorbei ist, gemessen am Plan; die Ruhe der Meldungen gilt bis zum Ende. */
    fun quietUntil(o: OfflineOverview?, now: Instant = Instant.now()): Instant? = runningNow(o, now)?.let { endOf(it) }

    /** Die Zeile im Verteiler und in der Liste. */
    fun hubLine(o: OfflineOverview?, partnerName: String, now: Instant = Instant.now()): String = when (stage(o, now)) {
        OfflineStage.RUNNING -> t(R.string.offline_hub_running, minutesLeft(o?.running, now))
        OfflineStage.INVITED -> t(R.string.offline_invite_title, partnerName)
        OfflineStage.ASKED -> t(R.string.offline_hub_asked, partnerName)
        OfflineStage.IDLE -> t(R.string.offline_list_subtitle)
    }
}
