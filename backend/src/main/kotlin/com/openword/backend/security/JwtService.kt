package com.openword.backend.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.DecodedJWT
import com.openword.backend.config.EnvConfig
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.UUID

class JwtService(envConfig: EnvConfig) {
    private val secret: String = envConfig.jwtSecret.ifBlank {
        "openword-dev-fallback-secret-change-in-env"
    }
    private val algorithm: Algorithm = Algorithm.HMAC256(secret)
    private val issuer = "openword-api"

    val verifier: JWTVerifier = JWT
        .require(algorithm)
        .withIssuer(issuer)
        .withClaim("purpose", "session")
        .build()

    private val resetVerifier: JWTVerifier = JWT
        .require(algorithm)
        .withIssuer(issuer)
        .withClaim("purpose", "password_reset")
        .build()

    fun generateSessionToken(userId: UUID, email: String, role: String): String {
        val now = Instant.now()
        return JWT.create()
            .withIssuer(issuer)
            .withSubject(userId.toString())
            .withClaim("userId", userId.toString())
            .withClaim("email", email)
            .withClaim("role", role)
            .withClaim("purpose", "session")
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(now.plus(30, ChronoUnit.DAYS)))
            .sign(algorithm)
    }

    fun generateResetToken(userId: UUID, otpId: UUID, email: String): String {
        val now = Instant.now()
        return JWT.create()
            .withIssuer(issuer)
            .withSubject(userId.toString())
            .withClaim("userId", userId.toString())
            .withClaim("otpId", otpId.toString())
            .withClaim("email", email)
            .withClaim("purpose", "password_reset")
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(now.plus(15, ChronoUnit.MINUTES)))
            .sign(algorithm)
    }

    fun verifyResetToken(token: String): DecodedJWT? {
        return runCatching { resetVerifier.verify(token) }.getOrNull()
    }
}
