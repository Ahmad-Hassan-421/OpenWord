package com.openword.backend.routes

import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.ApiMessageResponse
import com.openword.backend.services.AvatarCleanupHook
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.mindrot.jbcrypt.BCrypt
import java.time.OffsetDateTime

@Serializable
data class HardDeleteAccountRequest(
    val password: String,
    val confirmationText: String,
)

fun Route.accountLifecycleRoutes() {
    authenticate("auth-jwt") {
        route("/api/account") {
            post("/soft-delete") {
                val userId = call.authenticatedUserId()
                    ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

                val now = OffsetDateTime.now()
                transaction {
                    UsersTable.update({ UsersTable.id eq userId }) {
                        it[deletedAt] = now
                        it[fcmToken] = null
                        it[updatedAt] = now
                    }
                }

                call.respond(
                    HttpStatusCode.OK,
                    ApiMessageResponse(
                        success = true,
                        message = "Your account has been deactivated. Contact support or an admin anytime to restore it.",
                    ),
                )
            }

            post("/hard-delete") {
                val userId = call.authenticatedUserId()
                    ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

                val req = call.receive<HardDeleteAccountRequest>()
                if (req.confirmationText.trim() != "DELETE") {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ApiErrorResponse("confirmation_required", "Please type DELETE exactly to permanently delete your account."),
                    )
                    return@post
                }

                val userRow = transaction {
                    UsersTable.selectAll().where { UsersTable.id eq userId }.singleOrNull()
                } ?: return@post call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Account not found."))

                if (!BCrypt.checkpw(req.password, userRow[UsersTable.passwordHash])) {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        ApiErrorResponse("wrong_password", "Incorrect password. Permanent deletion cancelled."),
                    )
                    return@post
                }

                val avatarObjectKey = userRow[UsersTable.avatarObjectKey]
                if (!avatarObjectKey.isNullOrBlank()) {
                    runCatching { AvatarCleanupHook.deleteObjectByKey?.invoke(avatarObjectKey) }
                }

                transaction {
                    UsersTable.deleteWhere { UsersTable.id eq userId }
                }

                call.respond(
                    HttpStatusCode.OK,
                    ApiMessageResponse(
                        success = true,
                        message = "Your OpenWord account and all associated data have been permanently deleted.",
                    ),
                )
            }
        }
    }
}
