# --- Build-Stage: baut nur das fertige JAR ---
# Läuft immer auf der Plattform des bauenden Rechners: das JAR ist plattformunabhängig, so entstehen Images für amd64 und arm64 ohne Emulation
FROM --platform=$BUILDPLATFORM gradle:9.9-jdk17 AS build
WORKDIR /app
# Gradle-Cache (Bibliotheken, Plugins) liegt in einem BuildKit-Cache und bleibt zwischen Builds erhalten
ENV GRADLE_USER_HOME=/gradle-cache
# Erst die Build-Dateien: Änderungen am Code lassen diese Schicht unberührt
COPY build.gradle.kts settings.gradle.kts ./
COPY src ./src
RUN --mount=type=cache,target=/gradle-cache \
    gradle shadowJar --no-daemon -x test -Dorg.gradle.jvmargs="-Xmx1g" \
    && cp build/libs/*-all.jar /app/app.jar

# --- Run-Stage: nur das fertige JAR, kein Gradle/JDK-Ballast ---
# Ohne RUN, damit die Stage für andere Plattformen keine Emulation braucht (WORKDIR legt das Foto-Verzeichnis an)
FROM eclipse-temurin:25-jre-jammy
LABEL org.opencontainers.image.source="https://github.com/Nicgeon/couplesapp" \
      org.opencontainers.image.description="Couples-App Backend" \
      org.opencontainers.image.licenses="MIT"
WORKDIR /data/photos
WORKDIR /app
COPY --from=build /app/app.jar app.jar
# Die APK des Releases für die Aktualisierung in der App (legt der Release-Job vor dem Build in app-dist; im Git liegt dort nur die README)
COPY app-dist/ /app/app-dist/
# Debug-Werkzeug als Befehl `debug` (wirkt nur mit DEBUG_TOOLS=true)
COPY --chmod=755 debug.sh /usr/local/bin/debug
VOLUME /data/photos
EXPOSE 8080
# Java 25: Netty (Ktor 2) nutzt noch sun.misc.Unsafe und native Aufrufe; die beiden Schalter erlauben das ohne Warnungen im Log
ENTRYPOINT ["java", "--sun-misc-unsafe-memory-access=allow", "--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true", "-jar", "app.jar"]
