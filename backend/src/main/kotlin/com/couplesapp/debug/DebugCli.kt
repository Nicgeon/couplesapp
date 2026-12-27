package com.couplesapp.debug

import com.couplesapp.db.CleanupScheduler
import com.couplesapp.db.DatabaseFactory
import com.couplesapp.models.Couples
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.Pets
import com.couplesapp.models.PointEntries
import com.couplesapp.models.Users
import com.couplesapp.push.PushDispatcher
import com.couplesapp.routes.PET_AWAY_AFTER
import com.couplesapp.routes.PET_HUNGRY_AFTER
import com.couplesapp.routes.PET_SAD_AFTER
import com.couplesapp.routes.PetStatus
import com.couplesapp.routes.PointsEngine
import com.couplesapp.routes.WILT_DAYS
import com.couplesapp.routes.computeStreak
import com.couplesapp.routes.effectiveStreak
import com.couplesapp.routes.findPartner
import com.couplesapp.routes.petStatus
import com.couplesapp.routes.streakToday
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * Das Debug-Werkzeug auf der Kommandozeile: setzt Haustier und Streak eines Paares in bestimmte Zustände und führt die stündlichen Arbeiten sofort aus,
 * damit sich Zustände, Meldungen und Anzeigen in der App ohne Warten prüfen lassen. Aufruf im Container: `debug <befehl> …`
 * (`java -jar app.jar debug …`). Läuft nur mit `DEBUG_TOOLS=true`; ohne die Variable bricht es ab, ehe es die Datenbank anfasst.
 * Es gibt bewusst keinen HTTP-Weg dafür: Wer es benutzen will, braucht Zugang zum Server.
 */
object DebugCli {
    private val HELP = """
        Debug-Werkzeug (nur mit DEBUG_TOOLS=true). Das Paar wird über die E-Mail einer der beiden Personen gewählt.

          debug status --couple <mail>
              Zeigt Haustier (Werte, Zustand, Abklingzeiten) und Streak (Länge, Welken, Zerfall).

          debug pet --couple <mail> [--pet <Nummer>] [--status ok|hungry|sad|away] [--hunger 0-100] [--happiness 0-100] [--ready]
                    [--phase baby|young|adult|old] [--grow-into young|adult|old] [--age <tage>]
              --status   setzt die letzte Zuwendung so weit zurück, dass das Tier diesen Zustand hat (away: weggelaufen);
                         die Meldung dazu kommt mit dem nächsten Tick (debug tick --only pets)
              --ready    hebt alle Abklingzeiten und laufenden Aktionen auf
              --phase    setzt das Wachstum auf den Anfang dieser Phase (Baby, Jungtier, Erwachsen, Alt)
              --grow-into  setzt das Wachstum knapp unter diese Phase; der nächste Tick (debug tick --only pets)
                         rechnet einen Tag ein, das Tier wächst hinein und beide bekommen die Meldung
              --age      setzt die Adoption so viele Tage zurück (Alter auf der Haustier-Seite)
          debug streak --couple <mail> --days <n> [--state ok|open|wilt1|wilt2|crumbled] [--today <mail>]
              Schreibt die Aktivitätstage BEIDER neu (die bisherigen gehen verloren): <n> gemeinsame Tage in Folge.
              ok: heute schon erfüllt, open: bis gestern (heute fehlt noch), wilt1/wilt2: ein oder zwei Tage fehlen,
              crumbled: zerfallen. --today <mail>: nur diese Person hat heute schon etwas getan.
              --days 0 löscht alle Tage.
          debug points --couple <mail> [--add <n>]
              Zeigt den Stand des gemeinsamen Sparschweins; --add bucht n Punkte dazu (negativ: ab), etwa um den Shop zu prüfen.
              Die Buchung steht im Verlauf als „Debug“.
          debug since --couple <mail> --weeks <n>
              Verlegt die Verbindung des Paars n Wochen zurück (1 bis 104), etwa um Rückblick und Wochengespräch früherer Wochen zu prüfen.
          debug offline --couple <mail> --back <min>
              Verlegt die laufende Zeit „Zusammen offline“ des Paars n Minuten zurück (1 bis 180), etwa um das Ende zu prüfen,
              ohne zu warten; liegt das Ende dann in der Vergangenheit, schließt der Server sie beim nächsten Abruf oder Tick ab.
          debug tick [--only pets,daily,review,countdowns,decay,…] [--skip decay]
              Führt die stündlichen Arbeiten jetzt aus (Haustier- und Streak-Meldungen, Frage des Tages, Rückblick, Countdowns …).
              Schlüssel: ${CleanupScheduler.JOBS.joinToString(", ") { it.key }}
    """.trimIndent()

    /** Einstieg aus `main`: gibt den Exit-Code zurück. */
    /** Ausgabe immer in UTF-8: in einer Konsole ohne Spracheinstellung würden Umlaute sonst zu „?“. */
    private val utf8Out by lazy { java.io.PrintStream(java.io.FileOutputStream(java.io.FileDescriptor.out), true, Charsets.UTF_8) }

    fun run(args: List<String>, env: (String) -> String? = System::getenv, out: (String) -> Unit = { utf8Out.println(it) }): Int {
        val command = args.firstOrNull()
        if (command == null || command == "help" || command == "--help") { out(HELP); return 0 }
        if (!enabled(env("DEBUG_TOOLS"))) {
            out("Das Debug-Werkzeug ist aus. Zum Einschalten DEBUG_TOOLS=true in .env setzen und den Container neu starten (docker compose up -d).")
            return 2
        }
        val opts = try { parseOptions(args.drop(1)) } catch (e: IllegalArgumentException) { out(e.message ?: "Ungültige Angabe"); return 1 }
        // Nur Warnungen und Fehler: die Start-Meldungen von Datenbank und Pool würden die Ausgabe verdecken
        runCatching { (org.slf4j.LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as ch.qos.logback.classic.Logger).level = ch.qos.logback.classic.Level.WARN }
        DatabaseFactory.init()
        return try {
            when (command) {
                "status" -> status(coupleOf(opts), out)
                "pet" -> pet(coupleOf(opts), opts, out)
                "streak" -> streak(coupleOf(opts), opts, out)
                "points" -> points(coupleOf(opts), opts, out)
                "since" -> since(coupleOf(opts), opts, out)
                "offline" -> offline(coupleOf(opts), opts, out)
                "tick" -> tick(opts, out)
                else -> { out("Unbekannter Befehl „$command“.\n\n$HELP"); 1 }
            }.also { PushDispatcher.awaitPending() }
        } catch (e: DebugError) {
            out(e.message ?: "Fehler"); 1
        }
    }

    internal fun enabled(value: String?) = value?.trim()?.lowercase() in setOf("true", "1", "yes", "ja")

    private class DebugError(message: String) : Exception(message)

    /** `--name wert` und `--flag` zu einer Tabelle; `--flag` ohne Wert wird zu "true". */
    internal fun parseOptions(args: List<String>): Map<String, String> {
        val out = mutableMapOf<String, String>()
        var i = 0
        while (i < args.size) {
            val a = args[i]
            require(a.startsWith("--")) { "Unerwartete Angabe „$a“ (Optionen beginnen mit --)" }
            val name = a.removePrefix("--")
            val value = args.getOrNull(i + 1)?.takeIf { !it.startsWith("--") }
            out[name] = value ?: "true"
            i += if (value != null) 2 else 1
        }
        return out
    }

    private class Couple(val id: UUID, val members: List<Pair<UUID, String>>)

    private fun userByEmail(mail: String): Pair<UUID, String>? = transaction {
        Users.select { Users.email eq mail.trim().lowercase() }.singleOrNull()?.let { it[Users.id].value to it[Users.email] }
    }

    private fun coupleOf(opts: Map<String, String>): Couple {
        val mail = opts["couple"] ?: throw DebugError("--couple <mail> fehlt")
        val (userId, _) = userByEmail(mail) ?: throw DebugError("Kein Konto mit dieser E-Mail.")
        val info = findPartner(userId) ?: throw DebugError("Dieses Konto ist mit niemandem verbunden.")
        val members = transaction {
            val row = Couples.select { Couples.id eq info.coupleId }.single()
            listOf(row[Couples.userAId].value, row[Couples.userBId].value).map { id ->
                id to Users.select { Users.id eq id }.single()[Users.email]
            }
        }
        return Couple(info.coupleId, members)
    }

    // ------------------------------------------------------------------------------------------ status

    private fun status(c: Couple, out: (String) -> Unit): Int {
        val now = Instant.now()
        transaction {
            val pets = Pets.select { Pets.coupleId eq c.id }.orderBy(Pets.ord to SortOrder.ASC).toList()
            if (pets.isEmpty()) out("Haustier: noch keins")
            pets.forEachIndexed { i, pet ->
                val care = pet[Pets.lastCareAt]
                val st = care?.let { petStatus(it, pet[Pets.awaySince], now) }
                out("Haustier${if (pets.size > 1) " ${i + 1}" else ""}: ${pet[Pets.species]}, Sattheit ${pet[Pets.hunger]}, Laune ${pet[Pets.happiness]}, Zustand ${st ?: "neu"}")
                out("  letzte Zuwendung: ${care?.let { ago(it, now) } ?: "nie"}, weg seit: ${pet[Pets.awaySince]?.let { ago(it, now) } ?: "–"}, gemeldete Stufe: ${pet[Pets.warnedStage]}")
                out("  beschäftigt bis: ${pet[Pets.busyUntil]?.takeIf { it.isAfter(now) }?.let { "in " + Duration.between(now, it).seconds + " s" } ?: "–"}")
                val phases = listOf("Baby", "Jungtier", "Erwachsen", "Alt")
                val (phase, ageDays) = com.couplesapp.routes.growthOf(pet[Pets.growth], pet[Pets.adoptedAt], streakToday())
                out("  Wachstum: ${pet[Pets.growth] / 100.0} (${phases[phase]}), Grundtempo ${pet[Pets.growthBase] / 100.0}, eingerechnet bis ${pet[Pets.growthDay] ?: "–"}, Pflegen heute ${if (pet[Pets.careDay] == streakToday()) pet[Pets.careCount] else 0}, Alter $ageDays Tage")
            }
        }
        val today = streakToday()
        val days = c.members.map { (id, _) -> daysOf(id) }
        val joint = com.couplesapp.routes.jointDaysOf(c.id)
        val raw = computeStreak(joint, today)
        val spent = transaction { Pets.select { (Pets.coupleId eq c.id) and (Pets.ord eq 0) }.singleOrNull()?.let { it[Pets.streakSpent] to it[Pets.streakSpentDay] } }
        val eff = effectiveStreak(raw, spent?.first ?: 0, spent?.second)
        out("Streak: ${eff.current} Tage (Bestwert ${eff.best}), welkt: ${eff.wilt}, zerfallen: ${eff.crumbled}, letzter gemeinsamer Tag: ${eff.lastJointDay ?: "–"}")
        c.members.forEachIndexed { i, (_, mail) -> out("  $mail: heute ${if (today in days[i]) "erledigt" else "offen"}") }
        return 0
    }

    private fun ago(t: Instant, now: Instant): String {
        val d = Duration.between(t, now)
        return "vor ${d.toHours()} h ${d.toMinutesPart()} min"
    }

    // ------------------------------------------------------------------------------------------ pet

    /** Wann die letzte Zuwendung war, damit das Tier [status] hat (eine Minute über der Schwelle). Rein, für den Test. */
    internal fun careFor(status: PetStatus, now: Instant): Instant = when (status) {
        PetStatus.OK -> now
        PetStatus.HUNGRY -> now.minus(PET_HUNGRY_AFTER).minusSeconds(60)
        PetStatus.SAD -> now.minus(PET_SAD_AFTER).minusSeconds(60)
        PetStatus.AWAY -> now.minus(PET_AWAY_AFTER).minusSeconds(60)
    }

    internal fun parseStatus(s: String): PetStatus = when (s.lowercase()) {
        "ok" -> PetStatus.OK
        "hungry" -> PetStatus.HUNGRY
        "sad" -> PetStatus.SAD
        "away" -> PetStatus.AWAY
        else -> throw IllegalArgumentException("Unbekannter Zustand „$s“ (ok, hungry, sad, away)")
    }

    private fun percent(opts: Map<String, String>, name: String): Int? = opts[name]?.let {
        it.toIntOrNull()?.takeIf { v -> v in 0..100 } ?: throw DebugError("--$name braucht eine Zahl von 0 bis 100")
    }

    /** Phase aus dem Namen (baby, young, adult, old) als Index in PetGrowthMath.PHASE_STARTS. */
    internal fun parsePhase(s: String): Int = when (s.lowercase()) {
        "baby" -> 0
        "young" -> 1
        "adult" -> 2
        "old" -> 3
        else -> throw IllegalArgumentException("Unbekannte Phase „$s“ (baby, young, adult, old)")
    }

    private fun pet(c: Couple, opts: Map<String, String>, out: (String) -> Unit): Int {
        val phase = opts["phase"]?.let { runCatching { parsePhase(it) }.getOrElse { e -> throw DebugError(e.message ?: "") } }
        val growInto = opts["grow-into"]?.let { runCatching { parsePhase(it) }.getOrElse { e -> throw DebugError(e.message ?: "") } }
            ?.also { if (it == 0) throw DebugError("--grow-into braucht young, adult oder old") }
        val age = opts["age"]?.let { it.toIntOrNull()?.takeIf { v -> v in 0..5000 } ?: throw DebugError("--age braucht eine Zahl von 0 bis 5000") }
        val status = opts["status"]?.let { runCatching { parseStatus(it) }.getOrElse { e -> throw DebugError(e.message ?: "") } }
        val hunger = percent(opts, "hunger")
        val happiness = percent(opts, "happiness")
        val ready = opts["ready"] == "true"
        val number = opts["pet"]?.let { it.toIntOrNull()?.takeIf { n -> n >= 1 } ?: throw DebugError("--pet braucht eine Nummer ab 1") } ?: 1
        if (status == null && hunger == null && happiness == null && !ready && phase == null && growInto == null && age == null)
            throw DebugError("Nichts zu tun: --status, --hunger, --happiness, --ready, --phase, --grow-into oder --age angeben")
        val now = Instant.now()
        val changed = transaction {
            val petId = Pets.select { Pets.coupleId eq c.id }.orderBy(Pets.ord to SortOrder.ASC).toList().let { rows ->
                if (rows.isEmpty()) return@transaction false
                rows.getOrNull(number - 1)?.get(Pets.id) ?: throw DebugError("Dieses Paar hat nur ${rows.size} Haustier(e)")
            }
            Pets.update({ Pets.id eq petId }) {
                if (status != null) {
                    it[lastCareAt] = careFor(status, now)
                    // Der nächste Tick meldet den Zustand neu; beim Zurücksetzen auf ok kommt das Tier auch zurück
                    it[warnedStage] = 0
                    it[awaySince] = null
                }
                if (phase != null) it[growth] = com.couplesapp.routes.PetGrowthMath.PHASE_STARTS[phase]
                if (growInto != null) {
                    it[growth] = com.couplesapp.routes.PetGrowthMath.PHASE_STARTS[growInto] - 1
                    it[growthDay] = com.couplesapp.routes.streakToday().minusDays(2)
                }
                if (age != null) it[adoptedAt] = now.minus(java.time.Duration.ofDays(age.toLong()))
                if (hunger != null) it[Pets.hunger] = hunger
                if (happiness != null) it[Pets.happiness] = happiness
                if (ready || status == PetStatus.AWAY) {
                    it[lastFedAt] = null
                    it[lastPlayedAt] = null
                    it[lastPetAt] = null
                    it[activity] = null
                    it[activityBy] = null
                    it[activityEndsAt] = null
                    it[busyUntil] = null
                }
            }
            true
        }
        if (!changed) throw DebugError("Das Paar hat noch kein Haustier.")
        out("Haustier gesetzt.")
        if (status != null && status != PetStatus.OK) out("Die Meldung („${status.name.lowercase()}“) kommt mit: debug tick --only pets")
        if (growInto != null) out("Das Tier wächst mit dem nächsten Tick hinein: debug tick --only pets")
        status(c, out)
        return 0
    }

    // ------------------------------------------------------------------------------------------ streak

    /** Zustand der Streak-Pflanze, den [streakDays] herstellt. */
    internal enum class StreakState(val gapToToday: Long) {
        OK(0), OPEN(1), WILT1(2), WILT2(3), CRUMBLED(WILT_DAYS + 2L)
    }

    internal fun parseStreakState(s: String): StreakState =
        StreakState.entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: throw IllegalArgumentException("Unbekannter Zustand „$s“ (ok, open, wilt1, wilt2, crumbled)")

    /** Die gemeinsamen Tage: [days] in Folge, der letzte [state.gapToToday] Tage vor [today]. Rein, für den Test. */
    internal fun streakDays(days: Int, state: StreakState, today: LocalDate): List<LocalDate> {
        val last = today.minusDays(state.gapToToday)
        return (days - 1 downTo 0).map { last.minusDays(it.toLong()) }
    }

    private fun daysOf(userId: UUID): Set<LocalDate> = transaction {
        DailyActivities.select { DailyActivities.userId eq userId }.map { it[DailyActivities.day] }.toSet()
    }

    private fun streak(c: Couple, opts: Map<String, String>, out: (String) -> Unit): Int {
        val days = opts["days"]?.toIntOrNull()?.takeIf { it in 0..2000 } ?: throw DebugError("--days <0 bis 2000> fehlt")
        val state = runCatching { parseStreakState(opts["state"] ?: "ok") }.getOrElse { throw DebugError(it.message ?: "") }
        val todayFor = opts["today"]?.let { mail ->
            c.members.firstOrNull { it.second == mail.trim().lowercase() }?.first ?: throw DebugError("--today: diese E-Mail gehört nicht zum Paar")
        }
        val today = streakToday()
        val joint = streakDays(days, state, today)
        val ids = c.members.map { it.first }
        transaction {
            val memberIds = ids
            DailyActivities.deleteWhere { it.run { DailyActivities.userId inList memberIds } }
            for (uid in memberIds) for (d in joint) DailyActivities.insertIgnore { it[DailyActivities.userId] = uid; it[DailyActivities.day] = d }
            // Gemeinsame Tage zählen erst ab dem Tag der Verbindung: für eine längere Serie rückt er mit zurück
            joint.minOrNull()?.let { first ->
                val start = first.atStartOfDay(com.couplesapp.routes.STREAK_ZONE).toInstant()
                Couples.update({ (Couples.id eq c.id) and (Couples.createdAt greater start) }) { it[Couples.createdAt] = start }
            }
            if (todayFor != null && today !in joint) DailyActivities.insertIgnore { it[DailyActivities.userId] = todayFor; it[DailyActivities.day] = today }
            // Abzüge durch das Locken und schon gemeldete Welk-Stufen gelten für die neue Serie nicht mehr
            Pets.update({ (Pets.coupleId eq c.id) and (Pets.ord eq 0) }) {
                it[streakSpent] = 0
                it[streakSpentDay] = null
                it[streakNotice] = null
            }
        }
        out("Streak neu geschrieben: $days gemeinsame Tage, Zustand ${state.name.lowercase()}.")
        if (state == StreakState.WILT1 || state == StreakState.WILT2 || state == StreakState.CRUMBLED) out("Die Welk-Meldung kommt mit: debug tick --only pets")
        status(c, out)
        return 0
    }

    // ------------------------------------------------------------------------------------------ points

    private fun points(c: Couple, opts: Map<String, String>, out: (String) -> Unit): Int {
        val add = opts["add"]?.let { it.toIntOrNull()?.takeIf { n -> n != 0 && n in -100_000..100_000 } ?: throw DebugError("--add <n> braucht eine Zahl von -100000 bis 100000 (nicht 0)") }
        if (add != null) {
            transaction {
                PointEntries.insert {
                    it[coupleId] = c.id
                    it[userId] = c.members.first().first
                    it[kind] = "debug"
                    it[amount] = add
                }
            }
            out("Gebucht: ${if (add > 0) "+" else ""}$add Punkte.")
        }
        out("Sparschwein: ${PointsEngine.balance(c.id)} Punkte.")
        return 0
    }

    // ------------------------------------------------------------------------------------------ since

    private fun since(c: Couple, opts: Map<String, String>, out: (String) -> Unit): Int {
        val weeks = opts["weeks"]?.toLongOrNull()?.takeIf { it in 1..104 } ?: throw DebugError("--weeks <n> braucht eine Zahl von 1 bis 104")
        val at = java.time.Instant.now().minus(java.time.Duration.ofDays(7 * weeks))
        transaction { Couples.update({ Couples.id eq c.id }) { it[Couples.createdAt] = at } }
        out("Verbunden seit: $at")
        return 0
    }

    // ------------------------------------------------------------------------------------------ offline

    private fun offline(c: Couple, opts: Map<String, String>, out: (String) -> Unit): Int {
        val back = opts["back"]?.toLongOrNull()?.takeIf { it in 1..180 } ?: throw DebugError("--back <min> braucht eine Zahl von 1 bis 180")
        val o = com.couplesapp.models.OfflineTimes
        val row = transaction { o.select { (o.coupleId eq c.id) and (o.state eq "running") }.singleOrNull() }
            ?: throw DebugError("Bei diesem Paar läuft gerade keine Zeit „Zusammen offline“.")
        val shift = java.time.Duration.ofMinutes(back)
        val started = row[o.startedAt]!!.minus(shift); val ends = row[o.endsAt]!!.minus(shift)
        val rid = row[o.id].value
        transaction { o.update({ o.id eq rid }) { it[o.startedAt] = started; it[o.endsAt] = ends } }
        out("Offline seit: $started, Ende: $ends")
        return 0
    }

    // ------------------------------------------------------------------------------------------ tick

    private fun tick(opts: Map<String, String>, out: (String) -> Unit): Int {
        val known = CleanupScheduler.JOBS.map { it.key }.toSet()
        fun keys(name: String) = opts[name]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()?.also { k ->
            val unknown = k - known
            if (unknown.isNotEmpty()) throw DebugError("Unbekannte Arbeit: ${unknown.joinToString()} (bekannt: ${known.joinToString()})")
        }
        val only = keys("only")
        val skip = keys("skip") ?: emptySet()
        val selected = (only ?: known) - skip
        val done = CleanupScheduler.runOnce(selected)
        out("Ausgeführt: ${done.joinToString(", ")}")
        return 0
    }
}
