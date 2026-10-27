package com.couplesapp.security

import com.couplesapp.models.AuthSessions
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** Zugriffs-Token + Refresh-Token für einen Client. */
data class IssuedTokens(val accessToken: String, val refreshToken: String, val sessionId: UUID, val expiresInSeconds: Long, val userId: UUID, val email: String)

sealed interface RefreshOutcome {
    data class Ok(val tokens: IssuedTokens) : RefreshOutcome
    /** Token unbekannt, abgelaufen, widerrufen oder wiederverwendet: der Client muss sich neu anmelden. */
    data object Rejected : RefreshOutcome
}

object SessionService {
    /** Refresh-Token gelten so lange, wie sie benutzt werden: jede Erneuerung verlängert um diese Zeit. */
    val REFRESH_TTL: Duration = Duration.ofDays(90)
    /** So lange darf das vorherige Refresh-Token nach einer Erneuerung noch einmal benutzt werden (verlorene Antwort). */
    val GRACE: Duration = Duration.ofSeconds(60)
    const val MAX_SESSIONS_PER_USER = 20

    private val random = SecureRandom()

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun newSecret(): String {
        val bytes = ByteArray(32).also { random.nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun constantEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun format(sessionId: UUID, secret: String) = "$sessionId.$secret"

    private fun parse(refreshToken: String): Pair<UUID, String>? {
        val dot = refreshToken.indexOf('.')
        if (dot <= 0 || refreshToken.length > 200) return null
        val id = runCatching { UUID.fromString(refreshToken.substring(0, dot)) }.getOrNull() ?: return null
        return id to refreshToken.substring(dot + 1)
    }

    /** Legt eine neue Sitzung an (Anmeldung, Registrierung oder Umstieg eines alten Tokens). */
    fun start(userId: UUID, email: String, deviceName: String?): IssuedTokens {
        val secret = newSecret()
        val now = Instant.now()
        val id = transaction {
            // Sehr alte Sitzungen räumen, damit niemand unbegrenzt Zeilen anlegen kann
            val ids = AuthSessions.select { AuthSessions.userId eq userId }.orderBy(AuthSessions.lastUsedAt).map { it[AuthSessions.id].value }
            if (ids.size >= MAX_SESSIONS_PER_USER) {
                val drop = ids.take(ids.size - MAX_SESSIONS_PER_USER + 1)
                AuthSessions.deleteWhere { it.run { AuthSessions.id inList drop } }
            }
            AuthSessions.insert {
                it[AuthSessions.userId] = userId
                it[refreshHash] = sha256(secret)
                it[AuthSessions.deviceName] = deviceName?.trim()?.take(100)?.takeIf { n -> n.isNotEmpty() }
                it[expiresAt] = now.plus(REFRESH_TTL)
            } get AuthSessions.id
        }.value
        return IssuedTokens(JwtConfig.generateToken(userId.toString(), email, id.toString()), format(id, secret), id, JwtConfig.ACCESS_TTL.seconds, userId, email)
    }

    /** Tauscht ein Refresh-Token gegen ein neues Paar. Wiederverwendung eines alten Tokens widerruft die Sitzung. */
    fun refresh(refreshToken: String, emailOf: (UUID) -> String?): RefreshOutcome {
        val (sessionId, secret) = parse(refreshToken) ?: return RefreshOutcome.Rejected
        val hash = sha256(secret)
        val now = Instant.now()
        return transaction {
            val row = AuthSessions.select { AuthSessions.id eq sessionId }.forUpdate().singleOrNull() ?: return@transaction RefreshOutcome.Rejected
            if (row[AuthSessions.revokedAt] != null || row[AuthSessions.expiresAt].isBefore(now)) return@transaction RefreshOutcome.Rejected
            val userId = row[AuthSessions.userId].value
            val current = constantEquals(hash, row[AuthSessions.refreshHash])
            val previous = row[AuthSessions.prevRefreshHash]?.let { constantEquals(hash, it) } == true
            val withinGrace = Duration.between(row[AuthSessions.rotatedAt], now) <= GRACE
            if (!current && !(previous && withinGrace)) {
                // Ein bereits ausgetauschtes Token taucht wieder auf: möglicher Diebstahl, die ganze Sitzung wird beendet
                if (previous) AuthSessions.update({ AuthSessions.id eq sessionId }) { it[revokedAt] = now }
                return@transaction RefreshOutcome.Rejected
            }
            val email = emailOf(userId) ?: return@transaction RefreshOutcome.Rejected
            val newSecret = newSecret()
            AuthSessions.update({ AuthSessions.id eq sessionId }) {
                it[prevRefreshHash] = row[AuthSessions.refreshHash]
                it[refreshHash] = sha256(newSecret)
                it[rotatedAt] = now
                it[lastUsedAt] = now
                it[expiresAt] = now.plus(REFRESH_TTL)
            }
            RefreshOutcome.Ok(IssuedTokens(JwtConfig.generateToken(userId.toString(), email, sessionId.toString()), format(sessionId, newSecret), sessionId, JwtConfig.ACCESS_TTL.seconds, userId, email))
        }
    }

    /** Ist die Sitzung hinter einem Zugriffs-Token noch gültig? */
    fun isActive(sessionId: UUID): Boolean = transaction {
        AuthSessions.select { AuthSessions.id eq sessionId }.singleOrNull()
            ?.let { it[AuthSessions.revokedAt] == null && it[AuthSessions.expiresAt].isAfter(Instant.now()) } ?: false
    }

    /** Beendet die Sitzung samt ihren offenen Live-Verbindungen (ein widerrufenes Gerät bekäme sonst weiter Meldungen). */
    fun revoke(userId: UUID, sessionId: UUID): Boolean {
        val revoked = transaction {
            AuthSessions.update({ (AuthSessions.id eq sessionId) and (AuthSessions.userId eq userId) and (AuthSessions.revokedAt.isNull()) }) {
                it[revokedAt] = Instant.now()
            } > 0
        }
        if (revoked) com.couplesapp.ws.SocketRegistry.closeSessions(userId, sessionId = sessionId)
        return revoked
    }

    /** Beendet alle Sitzungen der Person, außer [except] (z. B. nach einer Passwortänderung die aktuelle), und schließt deren Live-Verbindungen. */
    fun revokeAll(userId: UUID, except: UUID? = null) {
        transaction {
            AuthSessions.update({
                (AuthSessions.userId eq userId) and (AuthSessions.revokedAt.isNull()) and
                    (if (except != null) AuthSessions.id neq except else org.jetbrains.exposed.sql.Op.TRUE)
            }) { it[revokedAt] = Instant.now() }
        }
        com.couplesapp.ws.SocketRegistry.closeSessions(userId, except = except)
    }

    data class SessionInfo(val id: UUID, val deviceName: String?, val createdAt: Instant, val lastUsedAt: Instant)

    fun list(userId: UUID): List<SessionInfo> = transaction {
        AuthSessions.select { (AuthSessions.userId eq userId) and AuthSessions.revokedAt.isNull() and (AuthSessions.expiresAt greater Instant.now()) }
            .orderBy(AuthSessions.lastUsedAt, org.jetbrains.exposed.sql.SortOrder.DESC)
            .map { SessionInfo(it[AuthSessions.id].value, it[AuthSessions.deviceName], it[AuthSessions.createdAt], it[AuthSessions.lastUsedAt]) }
    }

    /** Räumt abgelaufene und lange widerrufene Sitzungen auf. */
    fun cleanup() {
        val now = Instant.now()
        transaction {
            AuthSessions.deleteWhere { it.run { (AuthSessions.expiresAt less now) or (AuthSessions.revokedAt less now.minus(Duration.ofDays(7))) } }
        }
    }
}
