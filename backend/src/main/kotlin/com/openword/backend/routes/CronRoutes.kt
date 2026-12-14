package com.openword.backend.routes

import com.openword.backend.config.EnvConfig
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.services.StreakReminderJobService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import java.security.MessageDigest

fun Route.cronRoutes(
    envConfig: EnvConfig,
    streakJobService: StreakReminderJobService,
) {
    post("/api/cron/streak-reminders") {
        val secret = envConfig.cronSecret
        if (secret.isBlank()) {
            call.respond(
                HttpStatusCode.ServiceUnavailable,
                ApiErrorResponse("cron_unconfigured", "CRON_SECRET is not configured."),
            )
            return@post
        }

        val authHeader = call.request.headers[HttpHeaders.Authorization].orEmpty()
        val expected = "Bearer $secret"
        val valid = MessageDigest.isEqual(
            authHeader.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8),
        )

        if (!valid) {
            call.respond(
                HttpStatusCode.Unauthorized,
                ApiErrorResponse("unauthorized", "Invalid CRON_SECRET bearer token."),
            )
            return@post
        }

        val summary = streakJobService.runDailySweep()
        call.respond(HttpStatusCode.OK, summary)
    }
}
