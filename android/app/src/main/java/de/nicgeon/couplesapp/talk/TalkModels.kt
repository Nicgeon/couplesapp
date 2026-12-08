package de.nicgeon.couplesapp.talk

import kotlinx.serialization.Serializable

/** Ein Brief zum Wochengespräch: bis zu drei Dinge, die ich an dir geschätzt habe, was gut lief, ein Wunsch, ein Plan für ein Date. */
@Serializable
data class TalkAnswers(val thanks: List<String> = emptyList(), val wentWell: String = "", val wish: String = "", val date: String = "")

/**
 * Das Wochengespräch einer Woche ([week] = Montag). [open]: man kann noch schreiben (Sonntag 18 Uhr bis eine Woche später, solange nicht beide
 * versiegelt haben). [partner] kommt erst, wenn beide versiegelt haben. [ideas]: offene Date-Ideen als Vorschläge, nur solange man schreiben kann.
 */
@Serializable
data class WeekTalk(
    val week: String,
    val opensAt: String = "",
    val closesAt: String = "",
    val open: Boolean = false,
    val mine: TalkAnswers? = null,
    val mineSealed: Boolean = false,
    val partnerSealed: Boolean = false,
    val partner: TalkAnswers? = null,
    val ideas: List<String> = emptyList(),
    val textMax: Int = 200,
    /** Die Danke-Zettel der Woche: stehen bei offenen Briefen mit im Gespräch */
    val thanks: List<de.nicgeon.couplesapp.thanks.WeekThanks> = emptyList()
)

/** Speichern (Entwurf) oder versiegeln; ein versiegelter Brief bleibt versiegelt, auch wenn man ihn bis zum Öffnen noch ändert. */
@Serializable
data class WeekTalkRequest(val week: String, val thanks: List<String>, val wentWell: String, val wish: String, val date: String, val seal: Boolean)
