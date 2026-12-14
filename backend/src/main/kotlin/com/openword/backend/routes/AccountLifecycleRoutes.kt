package com.openword.backend.routes

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.db.UserMistakesTable
import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.ApiMessageResponse
import com.openword.backend.models.EnrollmentDto
import com.openword.backend.models.UserDto
import com.openword.backend.services.AvatarCleanupHook
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.mindrot.jbcrypt.BCrypt
import java.time.OffsetDateTime
import java.util.UUID

@Serializable
data class HardDeleteAccountRequest(
    val password: String,
    val confirmationText: String,
)

@Serializable
data class UserMistakeDto(
    val id: String,
    val languageCode: String,
    val languageName: String,
    val promptText: String,
    val correctAnswer: String,
    val grammarNote: String?,
    val mastered: Boolean,
    val createdAt: String,
)

@Serializable
data class PagedMistakesResponse(
    val items: List<UserMistakeDto>,
    val page: Int,
    val pageSize: Int,
    val hasMore: Boolean,
)

@Serializable
data class ExportEnrollmentSummary(
    val enrollment: EnrollmentDto,
    val completedChaptersCount: Int,
    val totalLessonsCompleted: Int,
)

@Serializable
data class UserExportDataResponse(
    val exportedAt: String,
    val profile: UserDto,
    val enrollments: List<ExportEnrollmentSummary>,
    val mistakesCount: Int,
)

fun Route.accountLifecycleRoutes() {
    authenticate("auth-jwt") {
        get("/api/profile/export-data") {
            val userId = call.authenticatedUserId()
                ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val snapshot = fetchUserSnapshot(userId)
                ?: return@get call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "User not found"))

            val exportPayload = transaction {
                val enrollmentSummaries = snapshot.second.map { enr ->
                    val eid = UUID.fromString(enr.id)
                    val chRows = ChaptersTable.selectAll()
                        .where { ChaptersTable.enrollmentId eq eid }
                        .toList()
                    val completedChapters = chRows.count { it[ChaptersTable.isCompleted] }
                    val totalLessons = chRows.sumOf { it[ChaptersTable.lessonsCompletedCount] }
                    ExportEnrollmentSummary(
                        enrollment = enr,
                        completedChaptersCount = completedChapters,
                        totalLessonsCompleted = totalLessons,
                    )
                }
                val mistakesCount = UserMistakesTable.selectAll()
                    .where { (UserMistakesTable.userId eq userId) and UserMistakesTable.deletedAt.isNull() }
                    .count()
                    .toInt()

                UserExportDataResponse(
                    exportedAt = OffsetDateTime.now().toString(),
                    profile = snapshot.first,
                    enrollments = enrollmentSummaries,
                    mistakesCount = mistakesCount,
                )
            }
            call.respond(HttpStatusCode.OK, exportPayload)
        }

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

        route("/api/mistakes") {
            get {
                val userId = call.authenticatedUserId()
                    ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

                val page = (call.request.queryParameters["page"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
                val pageSize = (call.request.queryParameters["pageSize"]?.toIntOrNull() ?: 25).coerceIn(1, 100)
                val offset = ((page - 1) * pageSize).toLong()

                val paged = transaction {
                    val rows = (UserMistakesTable innerJoin LanguagesTable)
                        .selectAll()
                        .where {
                            (UserMistakesTable.userId eq userId) and UserMistakesTable.deletedAt.isNull()
                        }
                        .orderBy(UserMistakesTable.createdAt, SortOrder.DESC)
                        .limit(pageSize + 1, offset)
                        .map { row ->
                            UserMistakeDto(
                                id = row[UserMistakesTable.id].value.toString(),
                                languageCode = row[LanguagesTable.code],
                                languageName = row[LanguagesTable.name],
                                promptText = row[UserMistakesTable.promptText],
                                correctAnswer = row[UserMistakesTable.correctAnswer],
                                grammarNote = row[UserMistakesTable.grammarNote],
                                mastered = row[UserMistakesTable.mastered],
                                createdAt = row[UserMistakesTable.createdAt].toString(),
                            )
                        }

                    val hasMore = rows.size > pageSize
                    PagedMistakesResponse(
                        items = rows.take(pageSize),
                        page = page,
                        pageSize = pageSize,
                        hasMore = hasMore,
                    )
                }
                call.respond(HttpStatusCode.OK, paged)
            }

            post("/{id}/soft-delete") {
                val userId = call.authenticatedUserId()
                    ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))
                val mistakeId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid mistake ID"))

                val updated = transaction {
                    UserMistakesTable.update({
                        (UserMistakesTable.id eq mistakeId) and (UserMistakesTable.userId eq userId)
                    }) {
                        it[deletedAt] = OffsetDateTime.now()
                    }
                }
                if (updated == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Mistake not found"))
                    return@post
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Mistake archived."))
            }

            post("/{id}/restore") {
                val userId = call.authenticatedUserId()
                    ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))
                val mistakeId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid mistake ID"))

                val updated = transaction {
                    UserMistakesTable.update({
                        (UserMistakesTable.id eq mistakeId) and (UserMistakesTable.userId eq userId)
                    }) {
                        it[deletedAt] = null
                    }
                }
                if (updated == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Mistake not found"))
                    return@post
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Mistake restored."))
            }
        }
    }
}
