package com.couplesapp

import com.couplesapp.push.PushDispatcher
import com.couplesapp.push.PushTarget
import com.couplesapp.routes.NICKNAME_MAX
import com.couplesapp.routes.NicknameInput
import com.couplesapp.routes.sanitizeNickname
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NicknameTest {
    @Test
    fun `Leerraum wird getrimmt und zusammengefasst`() {
        assertEquals(NicknameInput.Ok("Bärchen"), sanitizeNickname("  Bärchen "))
        assertEquals(NicknameInput.Ok("Kleine Maus"), sanitizeNickname("Kleine \t  Maus"))
    }

    @Test
    fun `Steuerzeichen und Zeilenumbrueche fliegen raus`() {
        assertEquals(NicknameInput.Ok("Schatz"), sanitizeNickname("Sch\u0000at\u0007z\n"))
        assertEquals(NicknameInput.Ok("A B"), sanitizeNickname("A\nB"))
    }

    @Test
    fun `leer oder nur Leerraum entfernt den Spitznamen`() {
        assertEquals(NicknameInput.Empty, sanitizeNickname(null))
        assertEquals(NicknameInput.Empty, sanitizeNickname(""))
        assertEquals(NicknameInput.Empty, sanitizeNickname(" \n\t "))
    }

    @Test
    fun `Laenge zaehlt Zeichen, nicht Bytes`() {
        assertEquals(NicknameInput.Ok("ä".repeat(NICKNAME_MAX)), sanitizeNickname("ä".repeat(NICKNAME_MAX)))
        assertEquals(NicknameInput.TooLong, sanitizeNickname("a".repeat(NICKNAME_MAX + 1)))
        // Ein Emoji ist ein Zeichen, auch wenn es zwei UTF-16-Einheiten braucht
        assertEquals(NicknameInput.Ok("💜".repeat(NICKNAME_MAX)), sanitizeNickname("💜".repeat(NICKNAME_MAX)))
        assertEquals(NicknameInput.TooLong, sanitizeNickname("💜".repeat(NICKNAME_MAX + 1)))
    }
}

class PushPersonalTest {
    private val payload = """{"type":"partner_mood"}"""
    private val personal = mapOf("name" to "Bärchen", "mood" to "SAFE")

    @Test
    fun `persoenliche Felder werden angehaengt, der Typ bleibt`() {
        val obj = Json.parseToJsonElement(PushDispatcher.withPersonal(payload, personal)).jsonObject
        assertEquals("partner_mood", obj["type"]?.jsonPrimitive?.content)
        assertEquals("Bärchen", obj["name"]?.jsonPrimitive?.content)
        assertEquals("SAFE", obj["mood"]?.jsonPrimitive?.content)
    }

    @Test
    fun `ohne persoenliche Felder bleibt die Nutzlast unveraendert`() {
        assertEquals(payload, PushDispatcher.withPersonal(payload, emptyMap()))
    }

    @Test
    fun `nur FCM und verschluesseltes UnifiedPush bekommen den Namen`() {
        assertTrue(PushDispatcher.isPrivateTarget(PushTarget("fcm", "token", null, null)))
        assertTrue(PushDispatcher.isPrivateTarget(PushTarget("unifiedpush", "https://ntfy.example/x", "p256dh", "auth")))
        assertFalse(PushDispatcher.isPrivateTarget(PushTarget("unifiedpush", "https://ntfy.example/x", null, null)))
        assertFalse(PushDispatcher.isPrivateTarget(PushTarget("unifiedpush", "https://ntfy.example/x", "p256dh", null)))
    }
}
