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

    private const val EXPIRATION_MILLIS = 30L * 24 * 60 * 60 * 1000 // 30 Tage

    fun generateToken(userId: String, email: String): String =
        JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withClaim("userId", userId)
            .withClaim("email", email)
            .withExpiresAt(Date(System.currentTimeMillis() + EXPIRATION_MILLIS))
            .sign(algorithm)
}
