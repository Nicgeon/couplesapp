package com.couplesapp.export

import com.couplesapp.models.Amends
import com.couplesapp.models.CoupleDailyQuestions
import com.couplesapp.models.CoupleItems
import com.couplesapp.models.CoupleLook
import com.couplesapp.models.PointEntries
import com.couplesapp.models.ShopGifts
import com.couplesapp.models.Wishes
import com.couplesapp.models.ShopOffers
import com.couplesapp.models.ShopPurchases
import com.couplesapp.routes.PointsEngine
import com.couplesapp.models.DailyActivities
import com.couplesapp.models.DailyAnswers
import com.couplesapp.models.CoupleQuestions
import com.couplesapp.models.DailyQuestionTexts
import com.couplesapp.models.DailyQuestions
import com.couplesapp.models.Couples
import com.couplesapp.models.Countdowns
import com.couplesapp.models.Events
import com.couplesapp.models.ListItems
import com.couplesapp.models.Moods
import com.couplesapp.models.Pets
import com.couplesapp.games.GameRegistry
import com.couplesapp.models.Games
import com.couplesapp.models.PhotoSourceProposals
import com.couplesapp.models.PhotoSources
import com.couplesapp.models.Photos
import com.couplesapp.models.QuizAnswers
import com.couplesapp.models.QuizPacks
import com.couplesapp.models.QuizQuestions
import com.couplesapp.models.SharedLists
import com.couplesapp.models.Users
import com.couplesapp.routes.countdownDto
import com.couplesapp.routes.findPartner
import com.couplesapp.routes.listItemDto
import com.couplesapp.routes.nicknameFor
import com.couplesapp.routes.streakToday
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** Ein Foto, das in die ZIP-Datei kommt. [path] ist der Pfad in der ZIP, [bytes] die Größe laut Datenbank. */
class ExportPhoto(val id: UUID, val path: String, val bytes: Long)

/** Alles, was in den Export kommt: die JSON-Dateien (Name → Text), die Fotos und die Paar-ID (null ohne Partner). */
class ExportBundle(val files: List<Pair<String, String>>, val photos: List<ExportPhoto>, val coupleId: UUID?) {
    val jsonBytes: Long get() = files.sumOf { it.second.toByteArray().size.toLong() }
    val photoBytes: Long get() = photos.sumOf { it.bytes }
}

/**
 * Stellt den Export eines Nutzers zusammen. Grundsatz: nur das, was die Person auch in der App sieht. Antworten des Partners (Frage des Tages, Quiz)
 * kommen erst dazu, wenn sie selbst geantwortet hat, und die Reservierung eigener Wünsche bleibt verborgen (gleiche Regeln wie in den Routen).
 * Gutscheine liegen bei BonBon, Immich-Fotos bei Immich; beides ist nicht dabei.
 */
object ExportBuilder {
    private val json = Json { prettyPrint = true; prettyPrintIndent = "  " }

    fun pretty(element: JsonElement): String = json.encodeToString(JsonElement.serializer(), element)

    private fun who(id: UUID?, me: UUID): JsonElement = when (id) {
        null -> JsonPrimitive("system")
        me -> JsonPrimitive("me")
        else -> JsonPrimitive("partner")
    }

    private fun str(value: String?): JsonElement = value?.let { JsonPrimitive(it) } ?: JsonNull

    /** Pfad eines Fotos in der ZIP: nach Monat geordnet, mit Datum im Namen. */
    fun photoPath(takenAt: Instant, id: UUID): String {
        val d = takenAt.atZone(ZoneOffset.UTC).toLocalDate()
        return "photos/%04d-%02d/%s_%s.jpg".format(d.year, d.monthValue, d, id.toString().take(8))
    }

    fun collect(userId: UUID, language: String, now: Instant = Instant.now()): ExportBundle {
        val files = ArrayList<Pair<String, String>>()
        val photos = ArrayList<ExportPhoto>()
        val partner = findPartner(userId)

        val user = transaction { Users.select { Users.id eq userId }.single() }
        files += "account.json" to pretty(buildJsonObject {
            put("exportedAt", now.toString())
            put("email", user[Users.email])
            put("displayName", str(user[Users.displayName]))
            put("notificationsEnabled", user[Users.notificationsEnabled])
            put("createdAt", user[Users.createdAt].toString())
        })

        if (partner == null) {
            files += "couple.json" to pretty(buildJsonObject { put("paired", false) })
            files += "README.txt" to readme(language, paired = false)
            return ExportBundle(files, photos, null)
        }
        val coupleId = partner.coupleId
        val partnerId = partner.partnerId
        val partnerRow = transaction { Users.select { Users.id eq partnerId }.single() }
        files += "couple.json" to pretty(buildJsonObject {
            put("paired", true)
            put("pairedSince", partner.pairedAt.toString())
            put("anniversaryDate", str(partner.anniversaryDate?.toString()))
            put("gameLanguage", str(partner.gameLanguage))
            put("partner", buildJsonObject {
                put("displayName", str(partnerRow[Users.displayName]))
                put("email", partnerRow[Users.email])
                // Nur der Spitzname, den du vergeben hast; wie dich dein Partner nennt, steht nie hier
                put("nickname", str(nicknameFor(userId, partnerId)))
            })
        })

        val events = transaction {
            Events.select { Events.coupleId eq coupleId }.orderBy(Events.createdAt, SortOrder.ASC).toList()
        }
        files += "moods.json" to pretty(moods(userId, partnerId, events, language))
        files += "daily-questions.json" to pretty(dailyQuestions(coupleId, userId, partnerId, language))
        files += "own-questions.json" to pretty(ownQuestions(coupleId, userId))
        files += "games.json" to pretty(games(coupleId, userId))
        files += "game-history.json" to pretty(gameHistory(coupleId, userId))
        files += "quiz.json" to pretty(quiz(coupleId, userId, partnerId, partner.pairedAt))
        files += "lists.json" to pretty(lists(coupleId, userId))
        files += "countdowns.json" to pretty(countdowns(coupleId, userId))
        files += "points.json" to pretty(points(coupleId, userId, partnerId))
        files += "dreams.json" to pretty(dreams(coupleId, userId))
        files += "week-talks.json" to pretty(weekTalks(coupleId, userId))
        files += "adventures.json" to pretty(adventures(coupleId, userId, language))
        files += "thanks.json" to pretty(thanks(coupleId, userId))
        files += "good-news.json" to pretty(goodNews(coupleId, userId))
        files += "reconcile.json" to pretty(reconcile(coupleId, userId, language))
        files += "gestures.json" to pretty(gestures(coupleId, userId, language))
        files += "offline.json" to pretty(offline(coupleId, userId, language))
        files += "pet.json" to pretty(pet(coupleId))
        files += "streak.json" to pretty(activeDays(userId, partnerId, partner.pairedAt))
        files += "activity.json" to pretty(activity(events, userId))

        val (photoIndex, photoRefs) = photos(coupleId, userId)
        photos += photoRefs
        files += "photos/index.json" to pretty(photoIndex)
        files += "README.txt" to readme(language, paired = true)
        return ExportBundle(files, photos, coupleId)
    }

    private fun moods(me: UUID, partnerId: UUID, events: List<ResultRow>, language: String): JsonElement {
        val current = transaction { Moods.select { Moods.userId inList listOf(me, partnerId) }.associateBy { it[Moods.userId].value } }
        fun cur(id: UUID): JsonElement = current[id]?.let {
            buildJsonObject { put("mood", it[Moods.mood]); put("updatedAt", it[Moods.updatedAt].toString()); put("helps", str(com.couplesapp.routes.GestureMath.text(it[Moods.help], language))) }
        } ?: JsonNull
        return buildJsonObject {
            put("current", buildJsonObject { put("me", cur(me)); put("partner", cur(partnerId)) })
            putJsonArray("history") {
                events.filter { it[Events.kind] == "mood_set" }.forEach { e ->
                    val mood = e[Events.dataJson]?.let { runCatching { Json.parseToJsonElement(it) as JsonObject }.getOrNull() }?.get("mood")
                    add(buildJsonObject { put("at", e[Events.createdAt].toString()); put("by", who(e[Events.userId], me)); put("mood", mood ?: JsonNull) })
                }
            }
        }
    }

    private fun dailyQuestions(coupleId: UUID, me: UUID, partnerId: UUID, language: String): JsonElement {
        val days = transaction { CoupleDailyQuestions.select { CoupleDailyQuestions.coupleId eq coupleId }.orderBy(CoupleDailyQuestions.day, SortOrder.DESC).toList() }
        val dayIds = days.map { it[CoupleDailyQuestions.id].value }
        val answers = if (dayIds.isEmpty()) emptyMap() else transaction {
            DailyAnswers.select { DailyAnswers.coupleDayId inList dayIds }.groupBy { it[DailyAnswers.coupleDayId] }
        }
        val texts: Map<String, List<Pair<String, String>>> = transaction { DailyQuestionTexts.selectAll().map { it[DailyQuestionTexts.questionKey] to (it[DailyQuestionTexts.language] to it[DailyQuestionTexts.text]) } }.groupBy({ it.first }, { it.second })
        val categories = transaction { DailyQuestions.selectAll().associate { it[DailyQuestions.key] to it[DailyQuestions.category] } }
        return buildJsonArray {
            days.forEach { d ->
                val byUser = answers[d[CoupleDailyQuestions.id].value].orEmpty().associateBy { it[DailyAnswers.userId] }
                val mine = byUser[me]
                val theirs = byUser[partnerId]
                if (mine == null && theirs == null) return@forEach
                val key = d[CoupleDailyQuestions.questionKey]
                val forKey = texts[key].orEmpty().toMap()
                val ownId = d[CoupleDailyQuestions.ownQuestionId]
                val text = com.couplesapp.routes.ownQuestionText(ownId) ?: forKey[language] ?: forKey["de"] ?: forKey.values.firstOrNull() ?: key
                add(buildJsonObject {
                    put("day", d[CoupleDailyQuestions.day].toString())
                    put("category", if (ownId != null) "own" else categories[key] ?: "daily")
                    put("question", text)
                    // Bei einer eigenen Frage: wer sie geschrieben hat
                    if (ownId != null) put("askedBy", who(com.couplesapp.routes.ownQuestionAuthor(ownId) ?: me, me))
                    // Eine Frage von damals: der Tag, an dem sie zuerst gestellt wurde
                    com.couplesapp.routes.repeatOriginDay(d[CoupleDailyQuestions.repeatOf])?.let { put("repeatOf", it) }
                    put("myAnswer", str(mine?.get(DailyAnswers.text)))
                    put("myAnsweredAt", str(mine?.get(DailyAnswers.updatedAt)?.toString()))
                    put("partnerAnswered", theirs != null)
                    // Die Antwort des Partners erst, wenn man selbst geantwortet hat (wie in der App)
                    put("partnerAnswer", str(if (mine != null) theirs?.get(DailyAnswers.text) else null))
                    put("partnerAnsweredAt", str(if (mine != null) theirs?.get(DailyAnswers.updatedAt)?.toString() else null))
                    // Reaktionen (feste Sätze): meine auf die Antwort der anderen Person, ihre auf meine
                    put("myReaction", str(if (mine != null) com.couplesapp.routes.GestureMath.text(theirs?.get(DailyAnswers.reaction), language) else null))
                    put("partnerReaction", str(com.couplesapp.routes.GestureMath.text(mine?.get(DailyAnswers.reaction), language)))
                })
            }
        }
    }

    /** Eigene Fragen für die Frage des Tages: nur die, die du selbst geschrieben hast (wartende und gestellte). Die des Partners bleiben seine Überraschung. */
    private fun ownQuestions(coupleId: UUID, me: UUID): JsonElement {
        val rows = transaction { CoupleQuestions.select { (CoupleQuestions.coupleId eq coupleId) and (CoupleQuestions.authorId eq me) }.orderBy(CoupleQuestions.createdAt, SortOrder.ASC).toList() }
        return buildJsonArray {
            rows.forEach { r ->
                add(buildJsonObject {
                    put("text", r[CoupleQuestions.text]); put("createdAt", r[CoupleQuestions.createdAt].toString())
                    put("askedOn", str(r[CoupleQuestions.usedDay]?.toString()))
                })
            }
        }
    }

    /** Der Verlauf der Partien (auch der schon aus der Liste entfernten): Art, Zeitpunkt und Ausgang aus Sicht der Person, sonst nichts. */
    private fun gameHistory(coupleId: UUID, me: UUID): JsonElement = buildJsonArray {
        com.couplesapp.routes.gameResultsOf(coupleId).reversed().forEach { r ->
            add(buildJsonObject {
                put("kind", r[com.couplesapp.models.GameResults.kind])
                put("finishedAt", r[com.couplesapp.models.GameResults.finishedAt].toString())
                put("result", com.couplesapp.routes.GameHistoryMath.viewerResult(r[com.couplesapp.models.GameResults.result], r[com.couplesapp.models.GameResults.winnerId], me))
            })
        }
    }

    /** Die Minispiele des Paars so, wie die Person sie in der App sieht (der Stand läuft durch `GameEngine.view`: keine Geheimnisse des Partners). */
    private fun games(coupleId: UUID, me: UUID): JsonElement = buildJsonArray {
        transaction { Games.select { Games.coupleId eq coupleId }.orderBy(Games.createdAt, SortOrder.ASC).toList() }.forEach { g ->
            val seat = if (g[Games.creatorId] == me) 0 else 1
            val engine = GameRegistry.engine(g[Games.kind])
            val state = runCatching { Json.parseToJsonElement(g[Games.stateJson]) as? JsonObject }.getOrNull()
            add(buildJsonObject {
                put("kind", g[Games.kind])
                put("status", g[Games.status])
                put("createdAt", g[Games.createdAt].toString())
                put("finishedAt", str(g[Games.finishedAt]?.toString()))
                put("youInvited", seat == 0)
                put("result", str(when (g[Games.result]) { "win" -> if (g[Games.winnerSeat] == seat) "win" else "lose"; else -> g[Games.result] }))
                put("state", if (g[Games.status] == "invited" || engine == null || state == null) JsonNull else engine.view(state, seat))
            })
        }
    }

    private fun quiz(coupleId: UUID, me: UUID, partnerId: UUID, pairedAt: java.time.Instant): JsonElement {
        val packs = transaction { QuizPacks.select { QuizPacks.coupleId.isNull() or (QuizPacks.coupleId eq coupleId) }.orderBy(QuizPacks.position).toList() }
        val packIds = packs.map { it[QuizPacks.id].value }
        val questions = if (packIds.isEmpty()) emptyList() else transaction { QuizQuestions.select { QuizQuestions.packId inList packIds }.orderBy(QuizQuestions.position).toList() }
        val qIds = questions.map { it[QuizQuestions.id].value }
        val answers = if (qIds.isEmpty()) emptyList() else transaction { QuizAnswers.select { (QuizAnswers.questionId inList qIds) and (QuizAnswers.userId inList listOf(me, partnerId)) }.toList() }
        val byQuestion = answers.groupBy { it[QuizAnswers.questionId].value }
        // Die andere Person kann dasselbe Quiz in der anderen Sprache beantwortet haben: Fragen derselben Stelle der Sprachfassungen gelten zusammen
        val keyOf = packs.associate { it[QuizPacks.id].value to it[QuizPacks.variantKey] }
        fun slot(q: ResultRow): String {
            val key = keyOf[q[QuizQuestions.packId].value]
            return if (key != null) "$key#${q[QuizQuestions.position]}" else q[QuizQuestions.id].value.toString()
        }
        val answersBySlot = questions.groupBy { slot(it) }.mapValues { (_, qs) -> qs.flatMap { byQuestion[it[QuizQuestions.id].value].orEmpty() } }
        return buildJsonArray {
            packs.forEach { p ->
                val custom = p[QuizPacks.coupleId] != null
                val own = questions.filter { it[QuizQuestions.packId].value == p[QuizPacks.id].value }.filter { q ->
                    // Eigene Quizzes komplett, die allgemeinen nur mit den Fragen, die man selbst beantwortet hat
                    custom || byQuestion[q[QuizQuestions.id].value].orEmpty().any { it[QuizAnswers.userId].value == me }
                }
                if (own.isEmpty()) return@forEach
                add(buildJsonObject {
                    put("title", p[QuizPacks.title])
                    put("description", str(p[QuizPacks.description]))
                    put("custom", custom)
                    putJsonArray("questions") {
                        own.forEach { q ->
                            val options = q[QuizQuestions.optionsJson]?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() } as? JsonArray
                            val mine = byQuestion[q[QuizQuestions.id].value].orEmpty().firstOrNull { it[QuizAnswers.userId].value == me }
                            val theirs = answersBySlot[slot(q)].orEmpty().firstOrNull { it[QuizAnswers.userId].value == partnerId && it[QuizAnswers.answeredAt] >= pairedAt }
                            fun answer(a: ResultRow?): JsonElement = a?.let {
                                buildJsonObject {
                                    put("optionIndex", it[QuizAnswers.selectedOptionIndex]?.let { i -> JsonPrimitive(i) } ?: JsonNull)
                                    put("option", it[QuizAnswers.selectedOptionIndex]?.let { i -> options?.getOrNull(i) } ?: JsonNull)
                                    put("freeText", str(it[QuizAnswers.freeText]))
                                    put("answeredAt", it[QuizAnswers.answeredAt].toString())
                                }
                            } ?: JsonNull
                            add(buildJsonObject {
                                put("prompt", q[QuizQuestions.prompt])
                                put("type", q[QuizQuestions.type])
                                put("options", options ?: JsonNull)
                                put("myAnswer", answer(mine))
                                // Wie in der App: erst selbst antworten, und nur, was in dieser Beziehung beantwortet wurde
                                put("partnerAnswer", if (mine != null && mine[QuizAnswers.answeredAt] >= pairedAt) answer(theirs) else JsonNull)
                            })
                        }
                    }
                })
            }
        }
    }

    private fun lists(coupleId: UUID, me: UUID): JsonElement {
        val lists = transaction { SharedLists.select { SharedLists.coupleId eq coupleId }.orderBy(SharedLists.createdAt).toList() }
        return buildJsonArray {
            lists.forEach { l ->
                val kind = l[SharedLists.kind]
                val items = transaction { ListItems.select { ListItems.listId eq l[SharedLists.id].value }.orderBy(ListItems.createdAt).map { listItemDto(it, kind, me) } }
                add(buildJsonObject {
                    put("kind", kind)
                    put("title", l[SharedLists.title])
                    put("createdBy", who(l[SharedLists.createdBy], me))
                    put("createdAt", l[SharedLists.createdAt].toString())
                    putJsonArray("items") {
                        items.forEach { i ->
                            add(buildJsonObject {
                                put("text", i.text)
                                put("note", str(i.note))
                                // Bei Wunschlisten: wessen Wunsch es ist; die Reservierung nur bei Wünschen des Partners (wie in der App)
                                if (kind == "wish") put("owner", if (i.mine) "me" else "partner")
                                put("addedBy", i.by)
                                put("done", i.done)
                                put("doneAt", str(i.doneAt))
                                put("doneBy", str(i.doneBy))
                                put("photoId", str(i.photoId))
                                if (kind == "wish" && !i.mine) put("reservedBy", str(i.reserved))
                                put("createdAt", i.createdAt)
                            })
                        }
                    }
                })
            }
        }
    }

    private fun countdowns(coupleId: UUID, me: UUID): JsonElement {
        val today = streakToday()
        val rows = transaction { Countdowns.select { Countdowns.coupleId eq coupleId }.map { countdownDto(it, me, today) } }
        return buildJsonArray {
            rows.sortedBy { it.date }.forEach { c ->
                add(buildJsonObject {
                    put("kind", c.kind)
                    put("title", c.title)
                    put("date", c.date)
                    put("yearly", c.yearly)
                    put("icon", c.icon)
                    put("remindDaysBefore", buildJsonArray { c.remind.forEach { add(JsonPrimitive(it)) } })
                    put("createdBy", str(c.by))
                    put("createdAt", c.createdAt)
                })
            }
        }
    }

    /** Pinnwand: eure Träume (gehören beiden), die Ziele beider mit den Anfeuerungen und die geführten Jahresgespräche. */
    /** Danke-Zettel: eigene mit Text, an mich nur aufgefaltete mit Text (wie in der App), je mit Farbe, Tag, aufgefaltet und Herz. */
    private fun thanks(coupleId: UUID, me: UUID): JsonElement {
        val rows = transaction { com.couplesapp.models.ThanksNotes.select { com.couplesapp.models.ThanksNotes.coupleId eq coupleId }.orderBy(com.couplesapp.models.ThanksNotes.createdAt, SortOrder.ASC).toList() }
        return buildJsonArray {
            rows.forEach { r ->
                val mine = r[com.couplesapp.models.ThanksNotes.fromId] == me
                val read = r[com.couplesapp.models.ThanksNotes.readAt] != null
                add(buildJsonObject {
                    put("by", who(r[com.couplesapp.models.ThanksNotes.fromId], me))
                    put("text", if (mine || read) JsonPrimitive(r[com.couplesapp.models.ThanksNotes.text]) else JsonNull)
                    put("color", r[com.couplesapp.models.ThanksNotes.color]); put("writtenAt", r[com.couplesapp.models.ThanksNotes.createdAt].toString())
                    put("unfoldedAt", str(r[com.couplesapp.models.ThanksNotes.readAt]?.toString())); put("heartAt", str(r[com.couplesapp.models.ThanksNotes.heartAt]?.toString()))
                })
            }
        }
    }

    /** Gute Nachrichten beider mit Gefühl, Zeiten und der Antwort; Videos der Stories nur als Hinweis (sie verschwinden nach 24 Stunden). */
    private fun goodNews(coupleId: UUID, me: UUID): JsonElement {
        val g = com.couplesapp.models.GoodNews
        val rows = transaction { g.select { g.coupleId eq coupleId }.orderBy(g.createdAt, SortOrder.ASC).toList() }
        return buildJsonArray {
            rows.forEach { r ->
                add(buildJsonObject {
                    put("by", who(r[g.fromId], me)); put("text", r[g.text]); put("mood", str(r[g.mood])); put("sharedAt", r[g.createdAt].toString())
                    put("openedAt", str(r[g.readAt]?.toString())); put("reply", str(r[g.reply])); put("repliedAt", str(r[g.replyAt]?.toString()))
                    put("videoUntil", str(r[g.videoExpiresAt]?.toString()))
                })
            }
        }
    }

    /** Zusammen offline (Roadmap Punkt 29): wer gefragt hat, wie lange, wann es lief, wie viele Minuten es waren und wer früher aufgehört hat. */
    private fun offline(coupleId: UUID, me: UUID, language: String): JsonElement {
        val o = com.couplesapp.models.OfflineTimes
        val rows = transaction { o.select { o.coupleId eq coupleId }.orderBy(o.createdAt, SortOrder.ASC).toList() }
        return buildJsonArray {
            rows.forEach { r ->
                val started = r[o.startedAt]; val ended = r[o.endedAt]
                add(buildJsonObject {
                    put("askedBy", who(r[o.fromId], me)); put("askedAt", r[o.createdAt].toString()); put("plannedMinutes", r[o.minutes])
                    put("state", com.couplesapp.routes.OfflineMath.stateText(r[o.state], language))
                    put("startedAt", str(started?.toString())); put("endedAt", str(ended?.toString()))
                    if (started != null && ended != null) put("minutesTogether", com.couplesapp.routes.OfflineMath.minutesTogether(started, ended, r[o.minutes]))
                    put("endedEarlyBy", r[o.endedBy]?.let { who(it, me) } ?: JsonNull)
                })
            }
        }
    }

    /** Gesten an der Lampe (Roadmap Punkt 27): wer gefragt hat und die Antwort, beides als fester Satz. */
    private fun gestures(coupleId: UUID, me: UUID, language: String): JsonElement {
        val g = com.couplesapp.models.LampGestures
        val rows = transaction { g.select { g.coupleId eq coupleId }.orderBy(g.createdAt, SortOrder.ASC).toList() }
        return buildJsonArray {
            rows.forEach { r ->
                add(buildJsonObject {
                    put("by", who(r[g.fromId], me)); put("gesture", str(com.couplesapp.routes.GestureMath.text(r[g.kind], language))); put("sentAt", r[g.createdAt].toString())
                    put("answer", str(com.couplesapp.routes.GestureMath.text(r[g.answer], language))); put("answeredAt", str(r[g.answeredAt]?.toString()))
                })
            }
        }
    }

    /** „Wenn’s knirscht“: die Sätze, die die Hand reichen, mit der festen Antwort (in der Sprache der Person). Auszeiten liegen nie auf dem Server. */
    private fun reconcile(coupleId: UUID, me: UUID, language: String): JsonElement {
        val n = com.couplesapp.models.ReconcileNotes
        val rows = transaction { n.select { n.coupleId eq coupleId }.orderBy(n.createdAt, SortOrder.ASC).toList() }
        return buildJsonArray {
            rows.forEach { r ->
                add(buildJsonObject {
                    put("by", who(r[n.fromId], me)); put("text", r[n.text]); put("sentAt", r[n.createdAt].toString()); put("seenAt", str(r[n.readAt]?.toString()))
                    put("reply", str(com.couplesapp.routes.QuarrelMath.replyText(r[n.reply], language))); put("repliedAt", str(r[n.replyAt]?.toString()))
                })
            }
        }
    }

    /** Abenteuer: alle Karten des Paars mit Stand (Katalog-Karten in der Sprache der Person) und welche Karten je Zeitraum gezogen wurden. */
    private fun adventures(coupleId: UUID, me: UUID, language: String): JsonElement {
        val rows = transaction { com.couplesapp.models.Adventures.select { com.couplesapp.models.Adventures.coupleId eq coupleId }.orderBy(com.couplesapp.models.Adventures.createdAt, SortOrder.ASC).toList() }
        val hands = transaction { com.couplesapp.models.AdventureHands.select { com.couplesapp.models.AdventureHands.coupleId eq coupleId }.orderBy(com.couplesapp.models.AdventureHands.cycleStart, SortOrder.ASC).toList() }
        return buildJsonObject {
            putJsonArray("adventures") {
                rows.forEach { r ->
                    add(buildJsonObject {
                        put("title", com.couplesapp.routes.adventureTitle(r, language)); put("card", str(r[com.couplesapp.models.Adventures.cardKey]))
                        put("own", r[com.couplesapp.models.Adventures.cardKey] == null); put("category", r[com.couplesapp.models.Adventures.category])
                        put("duration", r[com.couplesapp.models.Adventures.duration]); put("cost", r[com.couplesapp.models.Adventures.cost]); put("status", r[com.couplesapp.models.Adventures.status])
                        put("addedBy", who(r[com.couplesapp.models.Adventures.createdBy], me)); put("addedAt", r[com.couplesapp.models.Adventures.createdAt].toString())
                        put("proposedBy", r[com.couplesapp.models.Adventures.proposedBy]?.let { who(it, me) } ?: JsonNull)
                        put("acceptedAt", str(r[com.couplesapp.models.Adventures.acceptedAt]?.toString())); put("livedOn", str(r[com.couplesapp.models.Adventures.livedOn]?.toString()))
                        put("photoId", str(r[com.couplesapp.models.Adventures.photoId]))
                    })
                }
            }
            putJsonArray("cardsDrawn") {
                hands.forEach { h ->
                    add(buildJsonObject {
                        put("from", h[com.couplesapp.models.AdventureHands.cycleStart].toString())
                        putJsonArray("cards") { h[com.couplesapp.models.AdventureHands.cards].split(',').filter { it.isNotBlank() }.forEach { add(JsonPrimitive(it)) } }
                    })
                }
            }
        }
    }

    /** Wochengespräche: der eigene Brief immer (auch als Entwurf), der Brief der anderen Person nur, wenn beide versiegelt haben (wie in der App). */
    private fun weekTalks(coupleId: UUID, me: UUID): JsonElement {
        val rows = transaction { com.couplesapp.models.WeekTalks.select { com.couplesapp.models.WeekTalks.coupleId eq coupleId }.orderBy(com.couplesapp.models.WeekTalks.weekStart, SortOrder.ASC).toList() }
        fun letter(r: org.jetbrains.exposed.sql.ResultRow) = buildJsonObject {
            putJsonArray("appreciated") {
                listOf(r[com.couplesapp.models.WeekTalks.thanks1], r[com.couplesapp.models.WeekTalks.thanks2], r[com.couplesapp.models.WeekTalks.thanks3]).filter { it.isNotEmpty() }.forEach { add(JsonPrimitive(it)) }
            }
            put("wentWell", r[com.couplesapp.models.WeekTalks.wentWell]); put("wish", r[com.couplesapp.models.WeekTalks.wish]); put("date", r[com.couplesapp.models.WeekTalks.datePlan])
            put("sealedAt", str(r[com.couplesapp.models.WeekTalks.sealedAt]?.toString()))
        }
        return buildJsonArray {
            rows.groupBy { it[com.couplesapp.models.WeekTalks.weekStart] }.forEach { (week, list) ->
                val mine = list.firstOrNull { it[com.couplesapp.models.WeekTalks.userId] == me }
                val theirs = list.firstOrNull { it[com.couplesapp.models.WeekTalks.userId] != me }
                val both = mine?.get(com.couplesapp.models.WeekTalks.sealedAt) != null && theirs?.get(com.couplesapp.models.WeekTalks.sealedAt) != null
                if (mine == null && !both) return@forEach
                add(buildJsonObject {
                    put("week", week.toString())
                    put("mine", mine?.let { letter(it) } ?: JsonNull)
                    put("partner", if (both) letter(theirs!!) else JsonNull)
                })
            }
        }
    }

    private fun dreams(coupleId: UUID, me: UUID): JsonElement {
        val dreams = transaction { com.couplesapp.models.Dreams.select { com.couplesapp.models.Dreams.coupleId eq coupleId }.orderBy(com.couplesapp.models.Dreams.createdAt, SortOrder.ASC).toList() }
        val goals = transaction { com.couplesapp.models.Goals.select { com.couplesapp.models.Goals.coupleId eq coupleId }.orderBy(com.couplesapp.models.Goals.createdAt, SortOrder.ASC).toList() }
        val cheers = transaction { com.couplesapp.models.GoalCheers.select { com.couplesapp.models.GoalCheers.coupleId eq coupleId }.orderBy(com.couplesapp.models.GoalCheers.createdAt, SortOrder.ASC).toList() }
            .groupBy { it[com.couplesapp.models.GoalCheers.goalId] }
        val talks = transaction { com.couplesapp.models.YearTalks.select { com.couplesapp.models.YearTalks.coupleId eq coupleId }.orderBy(com.couplesapp.models.YearTalks.createdAt, SortOrder.ASC).toList() }
        return buildJsonObject {
            putJsonArray("dreams") {
                dreams.forEach { d ->
                    add(buildJsonObject {
                        put("title", d[com.couplesapp.models.Dreams.title]); put("category", d[com.couplesapp.models.Dreams.category])
                        put("horizon", d[com.couplesapp.models.Dreams.horizon]); put("status", d[com.couplesapp.models.Dreams.status])
                        put("pinnedBy", who(d[com.couplesapp.models.Dreams.createdBy], me)); put("pinnedAt", d[com.couplesapp.models.Dreams.createdAt].toString())
                        put("livedOn", str(d[com.couplesapp.models.Dreams.livedOn]?.toString())); put("photoId", str(d[com.couplesapp.models.Dreams.photoId]))
                    })
                }
            }
            putJsonArray("goals") {
                goals.forEach { g ->
                    add(buildJsonObject {
                        put("by", who(g[com.couplesapp.models.Goals.ownerId], me)); put("title", g[com.couplesapp.models.Goals.title]); put("nextStep", g[com.couplesapp.models.Goals.step])
                        put("status", g[com.couplesapp.models.Goals.status]); put("createdAt", g[com.couplesapp.models.Goals.createdAt].toString())
                        put("doneAt", str(g[com.couplesapp.models.Goals.doneAt]?.toString()))
                        putJsonArray("cheers") {
                            cheers[g[com.couplesapp.models.Goals.id].value].orEmpty().forEach { c ->
                                add(buildJsonObject { put("by", who(c[com.couplesapp.models.GoalCheers.fromId], me)); put("kind", c[com.couplesapp.models.GoalCheers.kind]); put("at", c[com.couplesapp.models.GoalCheers.createdAt].toString()) })
                            }
                        }
                    })
                }
            }
            putJsonArray("yearTalks") {
                talks.forEach { t -> add(buildJsonObject { put("anniversary", t[com.couplesapp.models.YearTalks.occurrence].toString()); put("years", t[com.couplesapp.models.YearTalks.years]); put("at", t[com.couplesapp.models.YearTalks.createdAt].toString()) }) }
            }
        }
    }

    /** Punkte: dein Stand mit allen Buchungen auf deinem Stand, der Stand des Partners (nur die Zahl), Angebote, Käufe, Wiedergutmachungen und Zubehör. */
    private fun points(coupleId: UUID, me: UUID, partnerId: UUID): JsonElement {
        val entries = transaction {
            PointEntries.select { PointEntries.coupleId eq coupleId }.orderBy(PointEntries.createdAt, SortOrder.ASC).toList()
        }
        val offers = transaction { ShopOffers.select { ShopOffers.coupleId eq coupleId }.orderBy(ShopOffers.createdAt, SortOrder.ASC).toList() }
        val purchases = transaction {
            ShopPurchases.select { ShopPurchases.coupleId eq coupleId }.orderBy(ShopPurchases.createdAt, SortOrder.ASC).toList()
        }
        val amends = transaction { Amends.select { Amends.coupleId eq coupleId }.orderBy(Amends.createdAt, SortOrder.ASC).toList() }
        val items = transaction { CoupleItems.select { CoupleItems.coupleId eq coupleId }.orderBy(CoupleItems.createdAt, SortOrder.ASC).toList() }
        val look = transaction { CoupleLook.select { CoupleLook.coupleId eq coupleId }.orderBy(CoupleLook.slot, SortOrder.ASC).toList() }
        val gifts = transaction { ShopGifts.select { ShopGifts.coupleId eq coupleId }.orderBy(ShopGifts.createdAt, SortOrder.ASC).toList() }
        val wishes = transaction { Wishes.select { Wishes.coupleId eq coupleId }.orderBy(Wishes.createdAt, SortOrder.ASC).toList() }
        return buildJsonObject {
            // Das Sparschwein gehört euch beiden: ein Stand, der Verlauf beider (byMe: von mir gebucht oder gekauft) und der Wunschzettel
            put("balance", PointsEngine.balance(coupleId))
            putJsonArray("history") {
                entries.forEach { e ->
                    add(buildJsonObject {
                        put("at", e[PointEntries.createdAt].toString()); put("kind", e[PointEntries.kind]); put("amount", e[PointEntries.amount])
                        put("reason", e[PointEntries.reason]); put("joke", e[PointEntries.joke]); put("by", who(e[PointEntries.actorId], me))
                        put("reverted", e[PointEntries.reverted]); put("ref", str(e[PointEntries.ref])); put("person", who(e[PointEntries.userId], me))
                    })
                }
            }
            putJsonArray("offers") {
                offers.forEach { o -> add(buildJsonObject { put("by", who(o[ShopOffers.ownerId], me)); put("title", o[ShopOffers.title]); put("price", o[ShopOffers.price]); put("voucher", o[ShopOffers.voucher]) }) }
            }
            putJsonArray("purchases") {
                purchases.forEach { p ->
                    add(buildJsonObject {
                        put("at", p[ShopPurchases.createdAt].toString()); put("boughtBy", who(p[ShopPurchases.buyerId], me)); put("title", p[ShopPurchases.title])
                        put("price", p[ShopPurchases.price]); put("status", p[ShopPurchases.status]); put("voucher", p[ShopPurchases.voucher])
                    })
                }
            }
            putJsonArray("amends") {
                amends.forEach { a ->
                    add(buildJsonObject {
                        put("at", a[Amends.createdAt].toString()); put("proposedBy", who(a[Amends.proposerId], me)); put("kind", a[Amends.kind]); put("title", a[Amends.title])
                        put("points", a[Amends.points]); put("status", a[Amends.status])
                    })
                }
            }
            putJsonArray("wishes") {
                wishes.forEach { w ->
                    add(buildJsonObject {
                        put("at", w[Wishes.createdAt].toString()); put("by", who(w[Wishes.ownerId], me)); put("title", w[Wishes.title]); put("status", w[Wishes.status])
                        put("voucher", w[Wishes.voucher]); put("fulfilledAt", str(w[Wishes.fulfilledAt]?.toString()))
                    })
                }
            }
            putJsonArray("items") {
                items.forEach { i -> add(buildJsonObject { put("item", i[CoupleItems.itemKey]); put("boughtBy", who(i[CoupleItems.buyerId], me)); put("price", i[CoupleItems.price]); put("at", i[CoupleItems.createdAt].toString()) }) }
            }
            // Der Look von Zimmer und Tier (nur Rubriken mit einer Wahl, sonst gilt der Standard) und die Überraschungen
            put("look", buildJsonObject { look.forEach { l -> put(l[CoupleLook.slot], l[CoupleLook.pick]) } })
            putJsonArray("gifts") {
                gifts.forEach { g ->
                    // Wer ein Paket noch nicht aufgemacht hat, sieht nur den Gruß, nicht das Stück (wie in der App)
                    val hidden = g[ShopGifts.status] == "open" && g[ShopGifts.receiverId] == me
                    add(buildJsonObject {
                        put("at", g[ShopGifts.createdAt].toString()); put("from", who(g[ShopGifts.giverId], me)); put("price", g[ShopGifts.price])
                        put("message", g[ShopGifts.message]); put("status", g[ShopGifts.status])
                        if (!hidden) put("item", g[ShopGifts.itemKey])
                    })
                }
            }
        }
    }

    /** Die Haustiere: das erste steht (wie früher) direkt im Dokument, unter `pets` stehen alle samt Kennung, auf die sich Einträge in activity.json beziehen. */
    private fun pet(coupleId: UUID): JsonElement {
        val rows = transaction { Pets.select { Pets.coupleId eq coupleId }.orderBy(Pets.ord to SortOrder.ASC).toList() }
        if (rows.isEmpty()) return buildJsonObject { put("pet", false) }
        val look = transaction { com.couplesapp.routes.lookIn(coupleId) }
        return buildJsonObject {
            put("pet", true)
            onePet(rows.first(), look).forEach { (k, v) -> put(k, v) }
            putJsonArray("pets") { rows.forEach { add(onePet(it, look)) } }
        }
    }

    private fun onePet(row: ResultRow, look: Map<String, String>): JsonObject {
        fun at(c: org.jetbrains.exposed.sql.Column<Instant?>) = str(row[c]?.toString())
        val first = row[Pets.ord] == 0
        return buildJsonObject {
            put("id", row[Pets.id].value.toString())
            put("name", row[Pets.name]); put("species", row[Pets.species])
            put("coat", str(if (first) look["coat"] else row[Pets.coat])); put("outfit", str(if (first) look["outfit"] else row[Pets.outfit]))
            put("hunger", row[Pets.hunger]); put("happiness", row[Pets.happiness])
            put("lastFedAt", at(Pets.lastFedAt)); put("lastPlayedAt", at(Pets.lastPlayedAt)); put("lastPetAt", at(Pets.lastPetAt))
            put("lastCareAt", at(Pets.lastCareAt)); put("awaySince", at(Pets.awaySince))
            // Wachstum: Phase (0 Baby, 1 Jungtier, 2 Erwachsen, 3 Alt), Stand und Grundtempo in Hundertsteln, Tag der Adoption
            put("phase", com.couplesapp.routes.PetGrowthMath.phaseOf(row[Pets.growth]))
            put("growth", row[Pets.growth]); put("growthBase", row[Pets.growthBase]); put("adoptedAt", at(Pets.adoptedAt))
        }
    }

    /** Die eigenen Tage vollständig, die der anderen Person erst ab dem Tag der Verbindung. */
    private fun activeDays(me: UUID, partnerId: UUID, pairedAt: java.time.Instant): JsonElement {
        val start = com.couplesapp.routes.coupleStart(pairedAt)
        val rows = transaction { DailyActivities.select { DailyActivities.userId inList listOf(me, partnerId) }.toList() }
            .filter { it[DailyActivities.userId].value == me || it[DailyActivities.day] >= start }
        val byDay = rows.groupBy({ it[DailyActivities.day] }, { it[DailyActivities.userId].value })
        return buildJsonObject {
            putJsonArray("days") {
                byDay.keys.sorted().forEach { d ->
                    val users = byDay.getValue(d)
                    add(buildJsonObject { put("day", d.toString()); put("me", me in users); put("partner", partnerId in users) })
                }
            }
        }
    }

    private fun activity(events: List<ResultRow>, me: UUID): JsonElement = buildJsonArray {
        events.forEach { e ->
            add(buildJsonObject {
                put("at", e[Events.createdAt].toString())
                put("by", who(e[Events.userId], me))
                put("kind", e[Events.kind])
                put("data", e[Events.dataJson]?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() } ?: JsonNull)
            })
        }
    }

    private fun photos(coupleId: UUID, me: UUID): Pair<JsonElement, List<ExportPhoto>> {
        val rows = transaction { Photos.select { Photos.coupleId eq coupleId }.orderBy(Photos.createdAt, SortOrder.ASC).toList() }
        val source = transaction { PhotoSources.select { PhotoSources.coupleId eq coupleId }.singleOrNull()?.get(PhotoSources.type) } ?: "own"
        val refs = ArrayList<ExportPhoto>()
        val index = buildJsonObject {
            put("source", source)
            // Ein offener Vorschlag für eine andere Quelle (ohne Schlüssel)
            transaction { PhotoSourceProposals.select { PhotoSourceProposals.coupleId eq coupleId }.singleOrNull() }?.let { pr ->
                put("proposal", buildJsonObject {
                    put("by", who(pr[PhotoSourceProposals.proposedBy], me))
                    put("source", pr[PhotoSourceProposals.type])
                    put("immichHost", str(pr[PhotoSourceProposals.immichUrl]?.let { runCatching { java.net.URI(it).host }.getOrNull() }))
                    put("immichAlbum", str(pr[PhotoSourceProposals.immichAlbumName]))
                    put("at", pr[PhotoSourceProposals.createdAt].toString())
                })
            }
            if (source == "immich") put("note", "Ein Immich-Album ist verbunden. Diese Fotos liegen bei Immich und sind hier nicht enthalten; unten stehen nur Fotos aus dem eigenen Speicher der App.")
            putJsonArray("photos") {
                rows.forEach { r ->
                    val takenAt = r[Photos.takenAt] ?: r[Photos.createdAt]
                    val path = photoPath(takenAt, r[Photos.id].value)
                    refs += ExportPhoto(r[Photos.id].value, path, r[Photos.bytes])
                    add(buildJsonObject {
                        put("file", path)
                        put("takenAt", takenAt.toString())
                        put("uploadedAt", r[Photos.createdAt].toString())
                        put("by", who(r[Photos.uploadedBy], me))
                        put("caption", str(r[Photos.caption]))
                        put("width", r[Photos.width]); put("height", r[Photos.height]); put("bytes", r[Photos.bytes])
                    })
                }
            }
        }
        return index to refs
    }

    fun readme(language: String, paired: Boolean): String = if (language == "en") README_EN(paired) else README_DE(paired)

    private fun README_DE(paired: Boolean) = buildString {
        appendLine("Dein Export aus der Paar-App")
        appendLine("============================")
        appendLine()
        appendLine("Diese ZIP-Datei enthält deine Daten und, was du mit deinem Partner teilst, soweit du es auch in der App siehst.")
        appendLine("Alle Zeiten sind UTC (ISO 8601). \"me\" ist deine Person, \"partner\" dein Partner, \"system\" die App selbst.")
        appendLine()
        appendLine("account.json         Dein Konto (E-Mail, Name, seit wann)")
        if (paired) {
            appendLine("couple.json          Dein Partner (mit dem Spitznamen, den du ihm gegeben hast), seit wann ihr verknüpft seid und die Sprache, die ihr für Spiele mit Wörtern vorgebt")
            appendLine("moods.json           Aktuelle Stimmung beider (samt dem, was gerade hilft) und der Verlauf")
            appendLine("daily-questions.json Fragen des Tages mit den Antworten und Reaktionen (die des Partners erst, nachdem du geantwortet hast)")
            appendLine("own-questions.json   Eigene Fragen, die du für die Frage des Tages geschrieben hast (wartende und gestellte)")
            appendLine("games.json           Eure Minispiele: Art, Ausgang und der Stand, den du in der App sehen kannst (ohne Geheimnisse deines Partners)")
            appendLine("game-history.json   Euer Verlauf: jede zu Ende gespielte Partie mit Art, Zeitpunkt und Ausgang aus deiner Sicht")
            appendLine("quiz.json            Quizfragen, die du beantwortet hast, und eure eigenen Quizzes")
            appendLine("lists.json           Eure Listen mit allen Punkten (ohne Reservierungen eigener Wünsche)")
            appendLine("countdowns.json      Eure Countdowns")
            appendLine("points.json          Euer gemeinsames Sparschwein mit allen Buchungen, der Wunschzettel, Zubehör und Überraschungen")
            appendLine("dreams.json          Eure Pinnwand: gemeinsame Träume, die Ziele von euch beiden mit den Anfeuerungen und eure Jahresgespräche")
            appendLine("week-talks.json      Eure Wochengespräche: dein Brief jeder Woche und der der anderen Person, sobald ihr beide versiegelt hattet")
            appendLine("adventures.json      Eure Abenteuer: gemerkte, vorgeschlagene, geplante und erlebte Karten und welche Karten ihr wann bekommen habt")
            appendLine("thanks.json          Eure Danke-Zettel aus dem Dankbarkeitsglas (Zettel an dich, die du noch nicht aufgefaltet hast, ohne Text)")
            appendLine("good-news.json       Eure guten Nachrichten mit Antworten (Videos verschwinden nach 24 Stunden und sind nicht enthalten)")
            appendLine("reconcile.json       Die Sätze aus „Wenn’s knirscht“, die einander die Hand reichen, mit Antwort (Auszeiten werden nicht gespeichert)")
            appendLine("gestures.json        Gesten an der Lampe („Erzähl mir davon“, „Brauchst du was?“) mit Antwort, als feste Sätze")
            appendLine("offline.json         Zusammen offline: wer gefragt hat, wie lange, wann es lief und wie viele Minuten es waren")
            appendLine("pet.json             Euer Haustier")
            appendLine("streak.json          Tage, an denen jemand von euch etwas getan hat")
            appendLine("activity.json        Alles, was in der App passiert ist (wer, was, wann), ohne Inhalte von Nachrichten; ältere Einträge als etwa 13 Monate fallen aus dem Protokoll")
            appendLine("photos/              Eure Fotos aus dem eigenen Speicher der App, nach Monat geordnet, mit photos/index.json")
            appendLine()
            appendLine("Nicht enthalten: Gutscheine (liegen bei BonBon) und Fotos aus Immich (liegen bei Immich).")
        }
        appendLine()
        appendLine("Die Datei enthält persönliche Daten. Bewahre sie sicher auf und gib sie nicht unverschlüsselt weiter.")
    }

    private fun README_EN(paired: Boolean) = buildString {
        appendLine("Your export from the couples app")
        appendLine("================================")
        appendLine()
        appendLine("This ZIP file contains your data and what you share with your partner, as far as you can see it in the app.")
        appendLine("All times are UTC (ISO 8601). \"me\" is you, \"partner\" is your partner, \"system\" is the app itself.")
        appendLine()
        appendLine("account.json         Your account (email, name, since when)")
        if (paired) {
            appendLine("couple.json          Your partner (with the nickname you gave them), since when you are connected and the language you chose for word games")
            appendLine("moods.json           Both current moods (with what helps right now) and the history")
            appendLine("daily-questions.json Questions of the day with the answers and reactions (your partner's only after you answered)")
            appendLine("own-questions.json   Your own questions for the question of the day (waiting and asked)")
            appendLine("games.json           Your mini games: kind, outcome and the state you can see in the app (without your partner's secrets)")
            appendLine("game-history.json   Your history: every finished game with kind, time and outcome from your side")
            appendLine("quiz.json            Quiz questions you answered, and your own quizzes")
            appendLine("lists.json           Your lists with all items (without reservations of your own wishes)")
            appendLine("countdowns.json      Your countdowns")
            appendLine("points.json          Your shared piggy bank with all bookings, the wish list, accessories and surprises")
            appendLine("dreams.json          Your pinboard: shared dreams, both of your goals with the cheers, and your yearly talks")
            appendLine("week-talks.json      Your weekly talks: your letter for each week, and the other person's once you had both sealed yours")
            appendLine("adventures.json      Your adventures: saved, suggested, planned and lived cards, and which cards you were dealt when")
            appendLine("thanks.json          Your thank-you notes from the gratitude jar (notes to you that you have not unfolded yet, without text)")
            appendLine("good-news.json       Your good news with replies (videos disappear after 24 hours and are not included)")
            appendLine("reconcile.json       The messages from “When things get rough” that reach out to each other, with replies (time-outs are not stored)")
            appendLine("gestures.json        Gestures at the lamp (“Tell me about it”, “Do you need anything?”) with answers, as fixed phrases")
            appendLine("offline.json         Offline together: who asked, for how long, when it ran and how many minutes it was")
            appendLine("pet.json             Your pet")
            appendLine("streak.json          Days on which one of you did something")
            appendLine("activity.json        Everything that happened in the app (who, what, when), without message contents; entries older than about 13 months drop out of the log")
            appendLine("photos/              Your photos from the app's own storage, sorted by month, with photos/index.json")
            appendLine()
            appendLine("Not included: vouchers (kept by BonBon) and photos from Immich (kept by Immich).")
        }
        appendLine()
        appendLine("The file contains personal data. Keep it safe and do not pass it on unencrypted.")
    }
}
