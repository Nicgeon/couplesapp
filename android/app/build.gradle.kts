import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("org.jetbrains.kotlin.plugin.serialization") version "1.9.25"
    id("com.google.devtools.ksp") version "2.3.16"
    id("com.google.gms.google-services") version "4.6.0" apply false
}

// FCM ist optional: ohne google-services.json (z. B. in einem Fork) baut die App trotzdem, nur ohne den Google-Weg.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Optionaler Render-Prüfstand (Szenen als PNG, ohne Emulator; Tests in src/render): nur mit `./gradlew -PrenderTest …`, siehe CLAUDE.md.
// Ohne die Eigenschaft ändert sich am Build nichts: keine Zusatz-Abhängigkeit und keine zusätzlichen Quellen.
val renderTest = providers.gradleProperty("renderTest").isPresent

// Version nach Semantic Versioning: `versionName` ist 1.2.3 (stabil) oder 1.2.3-beta.4 (Vorversion); die CI setzt sie aus dem Release (-PversionName=…).
// Der Versionscode muss mit jeder Veröffentlichung steigen, auch von Vorversionen zur stabilen: Haupt * 1.000.000 + Neben * 10.000 + Patch * 100
// + Beta-Nummer (1 bis 98), stabil + 99. So ist 1.1.0-beta.2 (1010002) < 1.1.0 (1010099) < 1.1.1-beta.1 (1010101). Eine selbst gebaute App heißt
// 0.0.0-dev (Code 1) und bekommt in der App nie ein Update angeboten.
val appVersionName = providers.gradleProperty("versionName").getOrElse("0.0.0-dev")
val appVersionCode = providers.gradleProperty("versionCode").map { it.toInt() }.getOrElse(
    Regex("""(\d+)\.(\d+)\.(\d+)(?:-beta\.(\d+))?(-.*)?""").matchEntire(appVersionName)?.destructured?.let { (a, b, c, beta, other) ->
        require(b.toInt() < 100 && c.toInt() < 100 && (beta.isEmpty() || beta.toInt() in 1..98)) { "Version $appVersionName passt nicht in den Versionscode" }
        val step = when { other.isNotEmpty() -> 0; beta.isNotEmpty() -> beta.toInt(); else -> 99 }
        maxOf(1, a.toInt() * 1_000_000 + b.toInt() * 10_000 + c.toInt() * 100 + step)
    } ?: error("Version $appVersionName ist kein Semantic Versioning (1.2.3 oder 1.2.3-beta.4)")
)

// Release-Schlüssel: aus `keystore.properties` (neben dieser Datei, in .gitignore) oder den Umgebungsvariablen KEYSTORE_FILE,
// KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD (CI). Fehlt beides, bleibt der Release-Build unsigniert (Forks, normale Builds): Anleitung in docs/entwicklung/veroeffentlichen.md.
val keystoreProps = Properties().apply { file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
fun signingValue(prop: String, env: String): String? = keystoreProps.getProperty(prop) ?: System.getenv(env)?.takeIf { it.isNotBlank() }
val releaseKeystore = signingValue("storeFile", "KEYSTORE_FILE")

android {
    namespace = "de.nicgeon.couplesapp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "de.nicgeon.couplesapp"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
            // R8: Code verkleinern, verschleiern und optimieren (Regeln in proguard-rules.pro; mapping.txt entschlüsselt Absturzberichte)
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Wie "release", aber mit dem Debug-Schlüssel signiert: lässt sich über eine Debug-Installation drüberspielen und damit
        // auf dem Gerät prüfen, ob R8 etwas Nötiges entfernt hat (./gradlew assembleReleaseTest).
        create("releaseTest") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    if (renderTest) {
        sourceSets.getByName("test").kotlin.srcDir("src/render/java")
        testOptions {
            unitTests {
                isIncludeAndroidResources = true
                all {
                    // Robolectric kann die Klassen von JDK 25 (dem Gradle-Daemon, siehe gradle-daemon-jvm.properties) noch nicht lesen
                    it.javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
                    it.systemProperty("render.out", layout.buildDirectory.dir("render").get().asFile.path)
                    // Robolectric lädt sein Android-Laufzeitpaket aus Maven; hinter einem Proxy oder Spiegel dessen Adresse setzen
                    System.getenv("ROBOLECTRIC_REPO_URL")?.let { url -> it.systemProperty("robolectric.dependency.repo.url", url) }
                }
            }
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    if (renderTest) {
        testImplementation("org.robolectric:robolectric:4.18.1")
        testImplementation(platform(libs.androidx.compose.bom))
        testImplementation(libs.androidx.compose.ui.test.junit4)
    }
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("io.ktor:ktor-client-core:3.6.3")
    implementation("io.ktor:ktor-client-okhttp:3.6.3")
    implementation("io.ktor:ktor-client-websockets:3.6.3")
    implementation("io.ktor:ktor-client-content-negotiation:3.6.3")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.3")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.unifiedpush.android:connector:3.3.6")
    // Video-Stories der guten Nachrichten: verkleinern (Transformer, Effekt für 720p) und abspielen (ExoPlayer)
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-effect:1.11.1")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
    // Nur für den optionalen Google-Weg (FCM); ohne Analytics oder weitere SDKs
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
}