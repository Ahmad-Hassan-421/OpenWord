package com.openword.backend

import com.openword.backend.config.DatabaseFactory
import com.openword.backend.config.EnvConfig
import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.routes.accountLifecycleRoutes
import com.openword.backend.routes.appUpdateRoutes
import com.openword.backend.routes.authRoutes
import com.openword.backend.routes.cronRoutes
import com.openword.backend.routes.curriculumRoutes
import com.openword.backend.routes.enrollmentAndExtensionRoutes
import com.openword.backend.routes.healthRoutes
import com.openword.backend.routes.lessonInteractionRoutes
import com.openword.backend.routes.notificationRoutes
import com.openword.backend.routes.profileAndAdminRoutes
import com.openword.backend.routes.supportRoutes
import com.openword.backend.security.JwtService
import com.openword.backend.security.OpenWordException
import com.openword.backend.security.SlidingWindowRateLimiter
import com.openword.backend.security.UniformErrorResponse
import com.openword.backend.services.AvatarCleanupHook
import com.openword.backend.services.AvatarStorageService
import com.openword.backend.services.BrevoEmailService
import com.openword.backend.services.FirebaseNotificationService
import com.openword.backend.services.GeminiLessonService
import com.openword.backend.services.StreakReminderJobService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.defaultheaders.DefaultHeaders
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.event.Level
import java.sql.SQLException
import java.util.UUID

fun main() {
    val envConfig = EnvConfig.load()
    embeddedServer(
        factory = Netty,
        port = envConfig.port,
        host = "0.0.0.0",
        module = { openWordModule(envConfig) },
    ).start(wait = true)
}

fun Application.openWordModule(envConfig: EnvConfig = EnvConfig.load()) {
    DatabaseFactory.init(envConfig)

    val jwtService = JwtService(envConfig)
    val brevoEmailService = BrevoEmailService(envConfig)
    val firebaseService = FirebaseNotificationService(envConfig).apply { init() }
    val avatarStorageService = AvatarStorageService(envConfig)
    AvatarCleanupHook.deleteObjectByKey = { key -> avatarStorageService.deleteObjectQuietly(key) }
    val geminiLessonService = GeminiLessonService(envConfig)
    val streakJobService = StreakReminderJobService(brevoEmailService, firebaseService)
    val rateLimiter = SlidingWindowRateLimiter()

    val cronJob = if (System.getenv("ENABLE_INTERNAL_CRON")?.equals("true", ignoreCase = true) == true) {
        launch {
            while (isActive) {
                delay(6L * 60L * 60L * 1000L) // Every 6 hours
                runCatching { streakJobService.runDailySweep() }
            }
        }
    } else {
        null
    }

    monitor.subscribe(ApplicationStopped) {
        cronJob?.cancel()
        DatabaseFactory.close()
    }

    install(DefaultHeaders)
    install(CallLogging) {
        level = Level.INFO
    }
    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        anyHost()
    }
    install(ContentNegotiation) {
        json(
            Json {
                prettyPrint = true
                ignoreUnknownKeys = true
                encodeDefaults = true
            },
        )
    }
    install(Authentication) {
        jwt("auth-jwt") {
            realm = "OpenWord API"
            verifier(jwtService.verifier)
            validate { credential ->
                val userIdStr = credential.payload.getClaim("userId").asString()
                val uid = runCatching { UUID.fromString(userIdStr) }.getOrNull() ?: return@validate null
                val active = transaction {
                    UsersTable.selectAll()
                        .where { (UsersTable.id eq uid) and UsersTable.deletedAt.isNull() }
                        .count() > 0
                }
                if (active) JWTPrincipal(credential.payload) else null
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse("unauthorized", "Missing or invalid session token."),
                )
            }
        }
    }
    install(StatusPages) {
        exception<OpenWordException> { call, cause ->
            val status = HttpStatusCode.fromValue(cause.httpStatusCode)
            call.respond(
                status,
                UniformErrorResponse(
                    success = false,
                    code = cause.code,
                    error = cause.code,
                    message = cause.message,
                    retryAfterSeconds = cause.retryAfterSeconds,
                    nextRefillAt = cause.nextRefillAt,
                ),
            )
        }
        exception<SQLException> { call, cause ->
            call.respond(
                HttpStatusCode.InternalServerError,
                UniformErrorResponse(
                    success = false,
                    code = "DATABASE_ERROR",
                    error = "DATABASE_ERROR",
                    message = "Database error occurred. Please retry in a moment.",
                ),
            )
        }
        exception<Throwable> { call, cause ->
            call.respond(
                HttpStatusCode.InternalServerError,
                UniformErrorResponse(
                    success = false,
                    code = "INTERNAL_SERVER_ERROR",
                    error = "INTERNAL_SERVER_ERROR",
                    message = cause.message ?: "Unexpected server error",
                ),
            )
        }
    }

    intercept(ApplicationCallPipeline.Plugins) {
        val path = call.request.path()
        val ip = call.request.headers["X-Forwarded-For"]?.substringBefore(",")?.trim()
            ?: call.request.origin.remoteAddress

        val limitConfig = when {
            path == "/api/auth/login" -> Triple("login", 20, 5 * 60_000L)
            path == "/api/auth/signup" -> Triple("signup", 12, 15 * 60_000L)
            path == "/api/auth/forgot-password/request-otp" -> Triple("otp_req", 6, 15 * 60_000L)
            path == "/api/auth/forgot-password/verify-otp" -> Triple("otp_ver", 12, 15 * 60_000L)
            path.startsWith("/api/lessons/") || path == "/api/ai/explain" || path == "/api/curriculum/extend" ->
                Triple("ai", 60, 60_000L)
            else -> null
        }

        if (limitConfig != null) {
            val (bucket, maxReq, windowMs) = limitConfig
            if (!rateLimiter.allow("$bucket:$ip", maxReq, windowMs)) {
                call.respond(
                    HttpStatusCode.TooManyRequests,
                    ApiErrorResponse("rate_limited", "Too many requests. Please wait a moment and try again."),
                )
                finish()
                return@intercept
            }
        }
    }

    routing {
        healthRoutes(envConfig)
        authRoutes(envConfig, jwtService, brevoEmailService)
        curriculumRoutes(geminiLessonService)
        lessonInteractionRoutes(geminiLessonService)
        enrollmentAndExtensionRoutes(geminiLessonService)
        profileAndAdminRoutes(brevoEmailService, firebaseService, avatarStorageService)
        accountLifecycleRoutes()
        supportRoutes(envConfig, jwtService, brevoEmailService)
        cronRoutes(envConfig, streakJobService)
        appUpdateRoutes()
        notificationRoutes(firebaseService)
    }
}
