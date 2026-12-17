package com.couplesapp

import kotlin.test.Test
import kotlin.test.assertTrue

class PingTest {
    @Test
    fun `Ping nennt den Dienst, damit die App einen CouplesApp-Server erkennt`() {
        val body = kotlinx.serialization.json.Json.encodeToString(
            com.couplesapp.models.PingResponse.serializer(), com.couplesapp.models.PingResponse(status = "ok", message = "Couples-App-Backend läuft!", service = "couplesapp")
        )
        assertTrue(body.contains("\"service\":\"couplesapp\""), body)
    }
}
