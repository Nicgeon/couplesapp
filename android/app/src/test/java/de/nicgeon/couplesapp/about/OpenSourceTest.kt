package de.nicgeon.couplesapp.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Jede Bibliothek, die in die App kommt, steht auf der Seite „Über“ (eine neue Abhängigkeit ohne Zeile lässt diesen Test scheitern). */
class OpenSourceTest {
    /** Die Arbeitsmappe der Unit-Tests ist das Modul `app`. */
    private val build = File("build.gradle.kts").readText()
    private val catalog = File("../gradle/libs.versions.toml").readText()

    /** Maven-Gruppe eines Eintrags im Versionskatalog (`libs.androidx.core.ktx` → `androidx-core-ktx`). */
    private fun catalogGroup(alias: String): String? {
        val key = alias.replace('.', '-')
        val line = catalog.lines().firstOrNull { it.trim().startsWith("$key ") || it.trim().startsWith("$key=") } ?: return null
        Regex("""module\s*=\s*"([^:"]+):""").find(line)?.let { return it.groupValues[1] }
        return Regex("""group\s*=\s*"([^"]+)"""").find(line)?.groupValues?.get(1)
    }

    /** Die Gruppen aller Abhängigkeiten, die in die App kommen (`implementation`, auch Plattformen); Test-, Debug- und Compiler-Abhängigkeiten zählen nicht. */
    private fun runtimeGroups(): Set<String> {
        val groups = mutableSetOf<String>()
        Regex("""(?m)^\s*implementation\((.+)\)\s*$""").findAll(build).forEach { m ->
            val arg = m.groupValues[1]
            val literal = Regex(""""([^":]+):""").find(arg)
            when {
                literal != null -> groups += literal.groupValues[1]
                else -> Regex("""libs\.([\w.]+)""").find(arg)?.let { a -> catalogGroup(a.groupValues[1])?.let { groups += it } }
            }
        }
        return groups
    }

    @Test fun `jede Abhaengigkeit der App steht in der Liste`() {
        val groups = runtimeGroups()
        assertTrue("zu wenige Abhängigkeiten gefunden: $groups", groups.size >= 10)
        val missing = groups.filterNot { OpenSource.covers(it) }
        assertEquals("ohne Zeile auf der Seite „Über“: $missing", emptyList<String>(), missing)
    }

    @Test fun `Abdeckung gilt fuer Untergruppen, nicht fuer Namensvettern`() {
        assertTrue(OpenSource.covers("androidx.compose.ui"))
        assertTrue(OpenSource.covers("io.ktor"))
        assertFalse(OpenSource.covers("androidx.composer"))
        assertFalse(OpenSource.covers("com.example"))
    }

    @Test fun `Lizenztexte liegen in der App`() {
        listOf("license_apache_2_0", "license_ofl_1_1", "license_mit").forEach { name ->
            val f = File("src/main/res/raw/$name.txt")
            assertTrue("$name fehlt", f.isFile && f.length() > 500)
        }
        assertTrue(File("src/main/res/raw/license_apache_2_0.txt").readText().contains("TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION"))
    }
}
