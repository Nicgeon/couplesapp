package com.couplesapp.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.util.Date

object JwtConfig {
    // WICHTIG: In Produktion unbedingt per Umgebungsvariable auf einen langen,
    // zufälligen String setzen (siehe JWT_SECRET in docker-compose.yml).
    private val secret = System.getenv("JWT_SECRET") ?: "dev-secret-bitte-in-produktion-aendern"

    const val issuer = "couples-app-backend"
    const val audience = "couples-app-clients"
    const val realm = "couples-app"

    val algorithm: Algorithm = Algorithm.HMAC256(secret)

    /** Zugriffs-Tokens sind kurz gültig; die App erneuert sie mit dem Refresh-Token (siehe SessionService). */
    val ACCESS_TTL: java.time.Duration = java.time.Duration.ofMinutes(30)

    fun generateToken(userId: String, email: String, sessionId: String): String =
        JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withClaim("userId", userId)
            .withClaim("email", email)
            .withClaim("sid", sessionId)
            .withExpiresAt(Date(System.currentTimeMillis() + ACCESS_TTL.toMillis()))
            .sign(algorithm)
}
