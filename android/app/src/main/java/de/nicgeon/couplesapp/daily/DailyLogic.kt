package de.nicgeon.couplesapp.daily

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.i18n.t

/** Wer eine eigene Frage geschrieben hat, als Text über der Frage: „Deine Frage“ oder „Frage von Ben“; null bei Fragen aus dem Pool. */
fun ownQuestionLabel(own: Boolean, askedBy: String?, partnerName: String): String? = when {
    !own -> null
    askedBy == "me" -> t(R.string.daily_own_label_me)
    else -> t(R.string.daily_own_label_partner, partnerName)
}

/** Die Frage vor dem Abschicken: Leerraum zusammengezogen, ohne Steuerzeichen, auf [max] Zeichen (Codepunkte) begrenzt wie auf dem Server. */
fun cleanOwnQuestion(raw: String, max: Int = 200): String {
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    return if (cleaned.codePointCount(0, cleaned.length) > max) cleaned.substring(0, cleaned.offsetByCodePoints(0, max)).trimEnd() else cleaned
}

/** Wie viele Fragen noch Platz haben, bevor die Grenze der wartenden erreicht ist. */
fun ownQuestionsLeft(waiting: Int, max: Int): Int = (max - waiting).coerceAtLeast(0)

/** Wie viele Monate zwischen dem ersten Fragen ([origin]) und heute ([day]) liegen, auf ganze gerundet (ab 15 Tagen aufgerundet), mindestens einer; null bei unlesbaren Daten. */
fun repeatMonths(origin: String, day: String): Int? = runCatching {
    val from = java.time.LocalDate.parse(origin)
    val to = java.time.LocalDate.parse(day)
    val whole = java.time.temporal.ChronoUnit.MONTHS.between(from, to)
    val rest = java.time.temporal.ChronoUnit.DAYS.between(from.plusMonths(whole), to)
    (whole + if (rest >= 15) 1 else 0).toInt().coerceAtLeast(1)
}.getOrNull()

/** Wie weit eine Frage von damals ist: noch nicht beantwortet, beantwortet und die andere Person fehlt noch, oder beide haben geantwortet. */
enum class RepeatStage { ANSWER, WAITING, BOTH }

fun repeatStage(myAnswer: String?, partnerAnswer: String?): RepeatStage = when {
    myAnswer == null -> RepeatStage.ANSWER
    partnerAnswer == null -> RepeatStage.WAITING
    else -> RepeatStage.BOTH
}
