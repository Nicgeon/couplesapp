package com.couplesapp.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.time.Instant
import java.util.UUID

/**
 * Signiert die kurzlebige Assertion, mit der die App sich bei BonBon (Gutscheine,
 * `POST /api/auth/sso`) anmeldet. Das Geheimnis wird wie bei [JwtConfig] als
 * UTF-8-String verwendet und muss mit BonBons `SSO_SHARED_SECRET` übereinstimmen.
 */
object BonBonSso {
    private const val MIN_SECRET_BYTES = 32

    private val secret = System.getenv("BONBON_SSO_SECRET").orEmpty()
    val baseUrl: String = System.getenv("BONBON_BASE_URL").orEmpty().trim().trimEnd('/')
    private val issuer = System.getenv("BONBON_ISSUER")?.ifBlank { null } ?: "couples-app-backend"
    private val audience = System.getenv("BONBON_AUDIENCE")?.ifBlank { null } ?: "bonbon"

    /** Aus, wenn das Geheimnis zu kurz ist, dem JWT_SECRET gleicht oder die Base-URL fehlt. */
    val enabled: Boolean = secret.toByteArray(Charsets.UTF_8).size >= MIN_SECRET_BYTES &&
        secret != System.getenv("JWT_SECRET") &&
        baseUrl.startsWith("http")

    fun createAssertion(userId: UUID, name: String, coupleId: UUID, partnerId: UUID, partnerName: String): String {
        check(enabled) { "BonBon-SSO ist nicht konfiguriert" }
        return signAssertion(secret, issuer, audience, Instant.now(), userId, name, coupleId, partnerId, partnerName)
    }
}

/** Rein und ohne Umgebungsvariablen, damit sich die Assertion isoliert prüfen lässt. */
internal fun signAssertion(
    secret: String,
    issuer: String,
    audience: String,
    now: Instant,
    userId: UUID,
    name: String,
    coupleId: UUID,
    partnerId: UUID,
    partnerName: String
): String = JWT.create()
    .withIssuer(issuer)
    .withAudience(audience)
    .withSubject(userId.toString())
    .withIssuedAt(now)
    .withExpiresAt(now.plusSeconds(120)) // BonBon erlaubt höchstens 300 s Lebensdauer
    .withJWTId(UUID.randomUUID().toString()) // einmalig: BonBon lehnt eine zweite Verwendung ab
    .withClaim("name", name)
    .withClaim("coupleId", coupleId.toString())
    .withClaim("partner", mapOf("sub" to partnerId.toString(), "name" to partnerName))
    .sign(Algorithm.HMAC256(secret))
