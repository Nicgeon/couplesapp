package com.couplesapp

import com.couplesapp.routes.AppDist
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Welche APK der Server der App anbietet: die höchste Version im Verzeichnis, mit Prüfsumme. */
class AppDistTest {
    @Test fun `Version kommt nur aus dem richtigen Dateinamen`() {
        assertEquals(AppDist.Version(0, 5, 1), AppDist.versionOf("CouplesApp-0.5.1.apk"))
        assertNull(AppDist.versionOf("CouplesApp-0.5.1.apk.sha256"))
        assertNull(AppDist.versionOf("app-release.apk"))
        assertNull(AppDist.versionOf("CouplesApp-0.5.apk"))
        assertNull(AppDist.versionOf("../CouplesApp-0.5.1.apk"))
    }

    @Test fun `die hoechste Version gewinnt, numerisch statt alphabetisch`() {
        assertEquals("CouplesApp-0.5.10.apk", AppDist.newest(listOf("CouplesApp-0.5.9.apk", "CouplesApp-0.5.10.apk", "README.md", "CouplesApp-0.4.99.apk")))
        assertNull(AppDist.newest(listOf("README.md")))
        assertTrue(AppDist.Version(1, 0, 0) > AppDist.Version(0, 99, 99))
        // Semantic Versioning: Vorversionen vor der stabilen derselben Nummer
        assertEquals(AppDist.Version(1, 1, 0, 2), AppDist.versionOf("CouplesApp-1.1.0-beta.2.apk"))
        assertEquals("1.1.0-beta.2", AppDist.Version(1, 1, 0, 2).toString())
        assertTrue(AppDist.Version(1, 1, 0) > AppDist.Version(1, 1, 0, 2))
        assertTrue(AppDist.Version(1, 1, 0, 2) > AppDist.Version(1, 1, 0, 1))
        assertEquals("CouplesApp-1.0.0.apk", AppDist.newest(listOf("CouplesApp-1.0.0-beta.3.apk", "CouplesApp-1.0.0.apk", "CouplesApp-0.5.11.apk")))
        assertNull(AppDist.versionOf("CouplesApp-1.0.0-rc.1.apk"))
    }

    @Test fun `Pruefsumme aus der Datei daneben, sonst selbst gerechnet`() {
        val dir = Files.createTempDirectory("dist").toFile()
        try {
            AppDist.resetCache()
            assertNull(AppDist.current(dir))
            val apk = File(dir, "CouplesApp-0.5.1.apk").apply { writeText("hallo") }
            AppDist.resetCache()
            val found = AppDist.current(dir)!!
            assertEquals("0.5.1", found.version.toString())
            assertEquals(5L, found.size)
            assertEquals("d3751d33f9cd5049c4af2b462735457e4d3baf130bcbb87f389e349fbaeb20b9", found.sha256)
            File(dir, apk.name + ".sha256").writeText("${"a".repeat(64)}  ${apk.name}\n")
            AppDist.resetCache()
            assertEquals("a".repeat(64), AppDist.current(dir)!!.sha256)
            // Eine neuere Datei erscheint erst nach Ablauf des Zwischenspeichers (fünf Minuten), ohne Neustart
            File(dir, "CouplesApp-0.5.2.apk").writeText("neu")
            assertEquals("0.5.1", AppDist.current(dir, now = System.currentTimeMillis())!!.version.toString())
            assertEquals("0.5.2", AppDist.current(dir, now = System.currentTimeMillis() + 6 * 60_000)!!.version.toString())
        } finally {
            dir.deleteRecursively(); AppDist.resetCache()
        }
    }
}
