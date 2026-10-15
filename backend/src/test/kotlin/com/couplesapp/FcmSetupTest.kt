package com.couplesapp

import com.couplesapp.push.FcmTransport
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNull

class FcmSetupTest {
    @Test
    fun `ohne oder mit unlesbarer Datei bleibt FCM aus, ohne dass der Start abbricht`() {
        assertNull(FcmTransport.fromFile(null))
        assertNull(FcmTransport.fromFile(""))
        assertNull(FcmTransport.fromFile("   "))
        assertNull(FcmTransport.fromFile("/gibt/es/nicht.json"))
        val kaputt = File.createTempFile("fcm", ".json").apply { writeText("{}"); deleteOnExit() }
        assertNull(FcmTransport.fromFile(kaputt.path))
    }
}
