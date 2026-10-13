# --- Build-Stage: baut nur das fertige JAR ---
FROM gradle:8.8-jdk17 AS build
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
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /app/app.jar app.jar
RUN mkdir -p /data/photos
VOLUME /data/photos
EXPOSE 8080
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "app.jar"]
