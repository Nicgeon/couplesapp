# --- Build-Stage: baut das Projekt mit Gradle ---
FROM gradle:8.8-jdk17 AS build
WORKDIR /app
COPY . .
RUN gradle build --no-daemon -x test

# --- Run-Stage: nur das fertige JAR, kein Gradle/JDK-Ballast ---
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /app/build/libs/*-all.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
