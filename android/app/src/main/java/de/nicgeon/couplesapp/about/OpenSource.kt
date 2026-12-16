package de.nicgeon.couplesapp.about

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import de.nicgeon.couplesapp.R

/**
 * Die Lizenzen der Bestandteile; der Text liegt als Rohdatei in der App (`res/raw`), damit er ohne Netz zu lesen ist. [short] steht in der Zeile,
 * [title] über dem Blatt, [note] sagt, wofür sie gilt.
 */
enum class OssLicense(val short: String, @StringRes val title: Int, @StringRes val note: Int, @RawRes val raw: Int) {
    APACHE_2("Apache 2.0", R.string.about_license_apache, R.string.about_license_note_libs, R.raw.license_apache_2_0),
    OFL("OFL 1.1", R.string.about_license_ofl, R.string.about_license_note_fonts, R.raw.license_ofl_1_1),
    MIT("MIT", R.string.about_license_mit, R.string.about_license_note_app, R.raw.license_mit)
}

/**
 * Eine Bibliothek, die in der App steckt. [groups] sind die Maven-Gruppen, die sie abdeckt: `OpenSourceTest` prüft, dass jede Abhängigkeit
 * aus `app/build.gradle.kts` hier steht (eine neue Bibliothek braucht also eine Zeile).
 */
data class OssLibrary(@StringRes val name: Int, val by: String, val license: OssLicense, val url: String, val groups: List<String>)

/** Eine Schrift: Rolle in der App, Urheberzeile (wie in `THIRD_PARTY_NOTICES.md`), Seite der Schrift. */
data class OssFont(val name: String, @StringRes val role: Int, val copyright: String, val url: String)

object OpenSource {
    val fonts = listOf(
        OssFont("Bricolage Grotesque", R.string.about_schrift_titel, "© 2022 The Bricolage Grotesque Project Authors", "https://fonts.google.com/specimen/Bricolage+Grotesque"),
        OssFont("Figtree", R.string.about_schrift_text, "© 2022 The Figtree Project Authors", "https://fonts.google.com/specimen/Figtree"),
        OssFont("Caveat", R.string.about_schrift_zettel, "© 2014 The Caveat Project Authors", "https://fonts.google.com/specimen/Caveat")
    )

    val libraries = listOf(
        OssLibrary(R.string.about_lib_compose, "Google", OssLicense.APACHE_2, "https://developer.android.com/compose", listOf("androidx.compose")),
        OssLibrary(
            R.string.about_lib_androidx, "Google", OssLicense.APACHE_2, "https://developer.android.com/jetpack/androidx",
            listOf("androidx.activity", "androidx.core", "androidx.lifecycle", "androidx.navigation", "androidx.datastore", "androidx.room", "androidx.work", "androidx.glance")
        ),
        OssLibrary(R.string.about_lib_media3, "Google", OssLicense.APACHE_2, "https://developer.android.com/media/media3", listOf("androidx.media3")),
        OssLibrary(R.string.about_lib_icons, "Google", OssLicense.APACHE_2, "https://fonts.google.com/icons", emptyList()),
        OssLibrary(R.string.about_lib_kotlin, "JetBrains", OssLicense.APACHE_2, "https://kotlinlang.org", listOf("org.jetbrains.kotlin", "org.jetbrains.kotlinx")),
        OssLibrary(R.string.about_lib_ktor, "JetBrains", OssLicense.APACHE_2, "https://ktor.io", listOf("io.ktor")),
        OssLibrary(R.string.about_lib_okhttp, "Square", OssLicense.APACHE_2, "https://square.github.io/okhttp/", listOf("com.squareup.okhttp3", "com.squareup.okio")),
        OssLibrary(R.string.about_lib_unifiedpush, "UnifiedPush", OssLicense.APACHE_2, "https://unifiedpush.org", listOf("org.unifiedpush")),
        OssLibrary(R.string.about_lib_firebase, "Google", OssLicense.APACHE_2, "https://firebase.google.com/docs/cloud-messaging", listOf("com.google.firebase"))
    )

    /** Ob die Maven-Gruppe [group] von einer Zeile der Liste abgedeckt ist (gleich oder darunter, `androidx.compose.ui` gehört zu `androidx.compose`). */
    fun covers(group: String): Boolean = libraries.any { lib -> lib.groups.any { group == it || group.startsWith("$it.") } }
}
