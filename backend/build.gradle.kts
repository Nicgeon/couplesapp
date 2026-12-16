plugins {
    kotlin("jvm") version "2.2.10"
    kotlin("plugin.serialization") version "2.2.10"
    id("io.ktor.plugin") version "3.6.1"
}

group = "com.couplesapp"
version = "0.1.0"

application {
    mainClass.set("com.couplesapp.ApplicationKt")
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.ktor:ktor-server-core-jvm:3.6.1")
    implementation("io.ktor:ktor-server-netty-jvm:3.6.1")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:3.6.1")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:3.6.1")
    implementation("io.ktor:ktor-server-call-logging-jvm:3.6.1")
    implementation("io.ktor:ktor-server-status-pages-jvm:3.6.1")
    implementation("io.ktor:ktor-server-websockets-jvm:3.6.1")
    implementation("ch.qos.logback:logback-classic:1.5.6")

    // Auth / JWT
    implementation("io.ktor:ktor-server-auth-jvm:3.6.1")
    implementation("io.ktor:ktor-server-auth-jwt-jvm:3.6.1")

    // Passwort-Hashing
    implementation("org.mindrot:jbcrypt:0.4")

    // Datenbank: Exposed (Kotlin SQL-Framework) + Postgres-Treiber + Connection-Pool
    implementation("org.jetbrains.exposed:exposed-core:0.49.0")
    implementation("org.jetbrains.exposed:exposed-dao:0.49.0")
    implementation("org.jetbrains.exposed:exposed-jdbc:0.49.0")
    implementation("org.jetbrains.exposed:exposed-java-time:0.49.0")
    implementation("org.postgresql:postgresql:42.7.3")
    implementation("com.zaxxer:HikariCP:7.1.0")

    // E-Mail-Versand (Passwort-Reset)
    implementation("com.sun.mail:jakarta.mail:2.0.1")

    testImplementation("io.ktor:ktor-server-test-host-jvm:3.6.1")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.2.10")
}
