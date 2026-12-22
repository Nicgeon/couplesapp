plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("io.ktor.plugin") version "3.6.3"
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
    implementation("io.ktor:ktor-server-core-jvm:3.6.3")
    implementation("io.ktor:ktor-server-netty-jvm:3.6.3")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:3.6.3")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:3.6.3")
    implementation("io.ktor:ktor-server-call-logging-jvm:3.6.3")
    implementation("io.ktor:ktor-server-status-pages-jvm:3.6.3")
    implementation("io.ktor:ktor-server-websockets-jvm:3.6.3")
    implementation("ch.qos.logback:logback-classic:1.6.10")

    // Auth / JWT
    implementation("io.ktor:ktor-server-auth-jvm:3.6.3")
    implementation("io.ktor:ktor-server-auth-jwt-jvm:3.6.3")

    // Passwort-Hashing
    implementation("org.mindrot:jbcrypt:0.4")

    // Datenbank: Exposed (Kotlin SQL-Framework) + Postgres-Treiber + Connection-Pool
    implementation("org.jetbrains.exposed:exposed-core:0.61.0")
    implementation("org.jetbrains.exposed:exposed-dao:0.61.0")
    implementation("org.jetbrains.exposed:exposed-jdbc:0.61.0")
    implementation("org.jetbrains.exposed:exposed-java-time:0.61.0")
    implementation("org.postgresql:postgresql:42.7.15")
    implementation("com.zaxxer:HikariCP:7.1.0")

    // E-Mail-Versand (Passwort-Reset)
    implementation("com.sun.mail:jakarta.mail:2.0.2")

    testImplementation("io.ktor:ktor-server-test-host-jvm:3.6.3")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.2.21")
}
