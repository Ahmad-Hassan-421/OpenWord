package com.openword.backend.routes

import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.ApiMessageResponse
import com.openword.backend.models.RegisterFcmTokenRequest
import com.openword.backend.services.FirebaseNotificationService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.OffsetDateTime

@Serializable
data class FirebaseStatusResponse(
    val firebaseAdminReady: Boolean,
)

fun Route.notificationRoutes(firebaseService: FirebaseNotificationService) {
    route("/api/notifications") {
        get("/status") {
            call.respond(
                HttpStatusCode.OK,
                FirebaseStatusResponse(firebaseAdminReady = firebaseService.isReady()),
            )
        }

        authenticate("auth-jwt") {
            post("/fcm-token") {
                val userId = call.authenticatedUserId()
                    ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

                val req = call.receive<RegisterFcmTokenRequest>()
                val token = req.fcmToken.trim()
                if (token.isBlank()) {
                    call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_token", "FCM token is blank"))
                    return@post
                }

                transaction {
                    UsersTable.update({ UsersTable.id eq userId }) {
                        it[fcmToken] = token
                        it[updatedAt] = OffsetDateTime.now()
                    }
                }

                call.respond(
                    HttpStatusCode.OK,
                    ApiMessageResponse(success = true, message = "FCM device token registered."),
                )
            }
        }
    }
}
