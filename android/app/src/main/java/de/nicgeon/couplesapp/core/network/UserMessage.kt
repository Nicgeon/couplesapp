package de.nicgeon.couplesapp.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Text für die Oberfläche: Hat der Server eine Fehlermeldung geschickt (`{"error": "..."}`, in der Sprache der App), kommt
 * sie, sonst die Meldung der Ausnahme. Ktor legt den Antworttext in die Nachricht der Ausnahme.
 */
fun Throwable.userMessage(): String {
    val text = message ?: return ""
    val start = text.indexOf("Text: \"")
    if (start >= 0) {
        val body = text.substring(start + "Text: \"".length).removeSuffix("\"")
        runCatching { Json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content }.getOrNull()?.let { return it }
    }
    return text
}
