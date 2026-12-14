package com.openword.backend.routes

import com.openword.backend.config.EnvConfig
import com.openword.backend.db.SupportMessagesTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.ApiMessageResponse
import com.openword.backend.security.JwtService
import com.openword.backend.security.PasswordValidator
import com.openword.backend.services.BrevoEmailService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

@Serializable
data class ContactSupportRequest(
    val name: String,
    val email: String,
    val subject: String,
    val message: String,
)

@Serializable
data class SupportInfoResponse(
    val supportEmail: String,
    val appName: String,
)

private val supportScope = CoroutineScope(Dispatchers.IO)

fun Route.supportRoutes(
    envConfig: EnvConfig,
    jwtService: JwtService,
    brevoEmailService: BrevoEmailService,
) {
    get("/api/support/info") {
        val email = envConfig.adminEmail.ifBlank { envConfig.brevoSenderEmail }
        call.respond(
            HttpStatusCode.OK,
            SupportInfoResponse(supportEmail = email, appName = envConfig.appName),
        )
    }

    post("/api/support/contact") {
        val req = call.receive<ContactSupportRequest>()
        val name = req.name.trim()
        val email = req.email.trim()
        val subject = req.subject.trim()
        val message = req.message.trim()

        if (name.length < 2 || name.length > 80) {
            call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_name", "Please enter your name (2–80 chars)."))
            return@post
        }
        if (!PasswordValidator.isValidEmail(email)) {
            call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_email", "Please enter a valid email address."))
            return@post
        }
        if (subject.length < 3 || subject.length > 140) {
            call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_subject", "Please enter a short subject (3–140 chars)."))
            return@post
        }
        if (message.length < 10 || message.length > 3000) {
            call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_message", "Message must be 10–3000 characters."))
            return@post
        }

        // Attach userId if caller included a valid Bearer JWT
        val bearer = call.request.headers[HttpHeaders.Authorization]
            ?.removePrefix("Bearer ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        val userId = bearer?.let { token ->
            runCatching {
                val decoded = jwtService.verifier.verify(token)
                UUID.fromString(decoded.getClaim("userId").asString())
            }.getOrNull()
        }

        transaction {
            SupportMessagesTable.insert {
                it[SupportMessagesTable.userId] = userId
                it[SupportMessagesTable.name] = name
                it[SupportMessagesTable.email] = email
                it[SupportMessagesTable.subject] = subject
                it[SupportMessagesTable.message] = message
            }
        }

        supportScope.launch {
            brevoEmailService.sendSupportMessageToAdmin(
                senderName = name,
                senderEmail = email,
                subject = subject,
                messageBody = message,
                userId = userId,
            )
        }

        call.respond(
            HttpStatusCode.Created,
            ApiMessageResponse(
                success = true,
                message = "Your message has been sent to our support team. We'll reply via email soon.",
            ),
        )
    }
}
