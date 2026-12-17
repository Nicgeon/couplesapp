package com.couplesapp

import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.select
import com.auth0.jwt.JWT
import com.couplesapp.db.CleanupScheduler
import com.couplesapp.db.DatabaseFactory
import com.couplesapp.models.ErrorResponse
import com.couplesapp.models.MeResponse
import com.couplesapp.models.PingResponse
import com.couplesapp.routes.accountRoutes
import com.couplesapp.routes.appUpdateRoutes
import com.couplesapp.routes.dreamsRoutes
import com.couplesapp.routes.authRoutes
import com.couplesapp.routes.bonbonRoutes
import com.couplesapp.routes.exportRoutes
import com.couplesapp.routes.gameRoutes
import com.couplesapp.routes.gameSocketRoutes
import com.couplesapp.routes.momentsRoutes
import com.couplesapp.routes.moodHistoryRoutes
import com.couplesapp.routes.streakRoutes
import com.couplesapp.routes.pushRoutes
import com.couplesapp.routes.moodRoutes
import com.couplesapp.routes.moodSocketRoutes
import com.couplesapp.routes.dailyRoutes
import com.couplesapp.routes.reviewRoutes
import com.couplesapp.routes.weekTalkRoutes
import com.couplesapp.routes.adventureRoutes
import com.couplesapp.routes.thanksRoutes
import com.couplesapp.routes.goodNewsRoutes
import com.couplesapp.routes.quarrelRoutes
import com.couplesapp.routes.listRoutes
import com.couplesapp.routes.touchRoutes
import com.couplesapp.routes.countdownRoutes
import com.couplesapp.routes.pointsRoutes
import com.couplesapp.routes.pairingRoutes
import com.couplesapp.routes.photoRoutes
import com.couplesapp.routes.sessionRoutes
import com.couplesapp.routes.petRoutes
import com.couplesapp.routes.petSocketRoutes
import com.couplesapp.routes.quizRoutes
import com.couplesapp.routes.gestureRoutes
import com.couplesapp.routes.offlineRoutes
import com.couplesapp.routes.homeSceneRoutes
import com.couplesapp.security.BonBonSso
import com.couplesapp.security.JwtConfig
import com.couplesapp.security.StartupChecks
import com.couplesapp.security.installHardening
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import java.time.Duration
import kotlin.time.Duration.Companion.seconds

fun main(args: Array<String>) {
    // `java -jar app.jar debug …`: das Debug-Werkzeug statt des Servers (nur mit DEBUG_TOOLS=true, siehe debug/DebugCli.kt)
    if (args.firstOrNull() == "debug") kotlin.system.exitProcess(com.couplesapp.debug.DebugCli.run(args.drop(1)))
    // 0.0.0.0 ist wichtig, damit der Server im Docker-Container von
    // außerhalb des Containers erreichbar ist (nicht nur "localhost" intern)
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    StartupChecks.run().forEach { environment.log.warn(it) }
    install(CallLogging)
    installHardening()

    // Muss vor ContentNegotiation installiert werden, damit die Texte übersetzt sind, bevor sie zu JSON werden.
    install(com.couplesapp.i18n.ErrorLocalization)

    // HSTS, wenn der Reverse-Proxy https gemeldet hat
    intercept(io.ktor.server.application.ApplicationCallPipeline.Plugins) {
        if (call.request.headers["X-Forwarded-Proto"]?.equals("https", ignoreCase = true) == true) {
            call.response.headers.append("Strict-Transport-Security", "max-age=31536000")
        }
    }

    install(ContentNegotiation) {
        json()
    }

    install(WebSockets) {
        pingPeriod = 15.seconds
        timeout = 30.seconds
        // Der Client sendet nichts Sinnvolles; kleine Frames verhindern, dass einer den Speicher füllt
        maxFrameSize = 4096
    }

    // Fängt unerwartete Exceptions ab, damit der Client immer eine saubere
    // JSON-Antwort bekommt statt einer leeren/kaputten Response oder eines
    // rohen Stacktraces.
    install(StatusPages) {
        // Kaputtes oder unpassendes JSON ist ein Fehler des Aufrufers (400), kein Serverfehler; die Meldung nennt keine Interna
        exception<io.ktor.server.plugins.BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Anfrage"))
        }
        exception<io.ktor.server.plugins.CannotTransformContentToTypeException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Ungültige Anfrage"))
        }
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unbehandelter Fehler", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Interner Serverfehler"))
        }
    }

    DatabaseFactory.init()
    // Prüft den Foto-Schlüssel und verschlüsselt ältere, unverschlüsselte Fotos
    com.couplesapp.photos.PhotoFiles.startup().takeIf { it > 0 }?.let { environment.log.info("$it Foto-Dateien verschlüsselt.") }

    environment.log.info(
        if (BonBonSso.enabled) "BonBon-Anbindung aktiv (${BonBonSso.baseUrl})"
        else "BonBon-Anbindung aus (BONBON_SSO_SECRET/BONBON_BASE_URL fehlen oder Geheimnis zu kurz)"
    )

    if (!com.couplesapp.routes.registrationOpen()) environment.log.info("Registrierung geschlossen (REGISTRATION_OPEN=false): Neue Konten sind nicht möglich, Anmelden geht weiter.")

    CleanupScheduler.start()
    monitor.subscribe(ApplicationStopped) { CleanupScheduler.stop() }

    install(Authentication) {
        jwt("auth-jwt") {
            realm = JwtConfig.realm
            verifier(
                JWT.require(JwtConfig.algorithm)
                    .withIssuer(JwtConfig.issuer)
                    .withAudience(JwtConfig.audience)
                    .build()
            )
            validate { credential ->
                val hasRequiredClaims = credential.payload.getClaim("userId").asString() != null &&
                    credential.payload.getClaim("email").asString() != null
                // Ein gelöschtes Konto darf mit einem noch gültigen Token nichts mehr tun
                val userExists = hasRequiredClaims && runCatching {
                    val id = java.util.UUID.fromString(credential.payload.getClaim("userId").asString())
                    transaction { com.couplesapp.models.Users.select { com.couplesapp.models.Users.id eq id }.any() }
                }.getOrDefault(false)
                // Zugriffs-Tokens mit Sitzung (sid) gelten nur, solange die Sitzung nicht widerrufen ist. Alte Tokens ohne sid
                // (vor den Refresh-Tokens ausgestellt) laufen von selbst ab und lassen sich über /auth/upgrade umstellen.
                val sid = credential.payload.getClaim("sid").asString()
                val sessionOk = sid == null || runCatching { com.couplesapp.security.SessionService.isActive(java.util.UUID.fromString(sid)) }.getOrDefault(false)
                if (userExists && sessionOk) JWTPrincipal(credential.payload) else null
            }
        }
    }

    routing {
        // Health-Check: wenn das hier antwortet, läuft der Server und ist erreichbar.
        get("/ping") {
            call.respond(PingResponse(status = "ok", message = "Couples-App-Backend läuft!", service = "couplesapp"))
        }

        authRoutes()

        // Geschützter Test-Endpunkt: nur mit gültigem JWT im
        // "Authorization: Bearer <token>"-Header erreichbar.
        authenticate("auth-jwt") {
            get("/me") {
                val principal = call.principal<JWTPrincipal>()!!
                val userId = principal.payload.getClaim("userId").asString()
                val email = principal.payload.getClaim("email").asString()
                call.respond(MeResponse(userId = userId, email = email))
            }

            sessionRoutes()
            photoRoutes()
            dailyRoutes()
            momentsRoutes()
            moodHistoryRoutes()
            gameRoutes()
            gameSocketRoutes()
            reviewRoutes()
            weekTalkRoutes()
            listRoutes()
            touchRoutes()
            countdownRoutes()
            pointsRoutes()
            pairingRoutes()
            moodRoutes()
            accountRoutes()
            exportRoutes()
            moodSocketRoutes()
            quizRoutes()
            petRoutes()
            streakRoutes()
            pushRoutes()
            petSocketRoutes()
            bonbonRoutes()
            appUpdateRoutes()
            dreamsRoutes()
            adventureRoutes()
            thanksRoutes()
            goodNewsRoutes()
            quarrelRoutes()
            gestureRoutes()
            offlineRoutes()
            homeSceneRoutes()
        }
    }
}
