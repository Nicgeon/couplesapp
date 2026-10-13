package de.nicgeon.couplesapp.pairing

/** Einladungslink `couplesapp://join/<code>`: liefert den Code nur, wenn der Link genau so aussieht (kein fremder Inhalt im Eingabefeld). */
object JoinLink {
    private val CODE = Regex("^[A-Za-z0-9]{4,12}$")

    fun codeFrom(scheme: String?, host: String?, pathSegments: List<String>?): String? {
        if (scheme != "couplesapp" || host != "join") return null
        val segments = pathSegments ?: return null
        if (segments.size != 1) return null
        return segments[0].takeIf { CODE.matches(it) }?.uppercase()
    }
}
