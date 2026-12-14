package com.openword.backend.routes

import com.openword.backend.db.DifficultyChangeRequestsTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.ApiMessageResponse
import com.openword.backend.models.AuthResponse
import com.openword.backend.security.PasswordValidator
import com.openword.backend.services.AvatarCleanupHook
import com.openword.backend.services.AvatarStorageService
import com.openword.backend.services.BrevoEmailService
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.FirebaseNotificationService
import com.openword.backend.services.StreakService
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.utils.io.toByteArray
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.mindrot.jbcrypt.BCrypt
import java.time.OffsetDateTime
import java.util.UUID

@Serializable
data class UpdateProfileRequest(
    val displayName: String,
    val avatarUrl: String? = null,
    val resetAvatarToDefault: Boolean = false,
    val timezone: String? = null,
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
)

@Serializable
data class CreateDifficultyRequestBody(
    val enrollmentId: String,
    val requestedDifficulty: String,
    val reason: String? = null,
)

@Serializable
data class DifficultyChangeRequestDto(
    val id: String,
    val userId: String,
    val userDisplayName: String,
    val userUsername: String,
    val userEmail: String,
    val userAvatarUrl: String? = null,
    val enrollmentId: String,
    val languageName: String,
    val currentDifficulty: String,
    val requestedDifficulty: String,
    val currentChapterAtRequest: Int,
    val reason: String?,
    val status: String,
    val adminNote: String?,
    val reviewedAt: String?,
    val createdAt: String,
)

@Serializable
data class AdminDecisionRequest(
    val adminNote: String? = null,
)

@Serializable
data class ArchivedUserDto(
    val id: String,
    val email: String,
    val displayName: String,
    val username: String,
    val totalXp: Int,
    val currentStreak: Int,
    val deletedAt: String,
)

@Serializable
data class PagedDifficultyRequestsResponse(
    val items: List<DifficultyChangeRequestDto>,
    val page: Int,
    val pageSize: Int,
    val hasMore: Boolean,
)

@Serializable
data class AvatarUploadResponse(
    val avatarUrl: String,
    val user: com.openword.backend.models.UserDto,
    val enrollments: List<com.openword.backend.models.EnrollmentDto>,
    val activeEnrollment: com.openword.backend.models.EnrollmentDto? = null,
)

private val notifyScope = CoroutineScope(Dispatchers.IO)

fun Route.profileAndAdminRoutes(
    brevoEmailService: BrevoEmailService,
    firebaseService: FirebaseNotificationService,
    avatarStorageService: AvatarStorageService,
) {
    authenticate("auth-jwt") {
        post("/api/profile/avatar") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val multipart = call.receiveMultipart(formFieldLimit = 3 * 1024 * 1024)
            var fileBytes: ByteArray? = null
            var fileContentType: String? = null

            multipart.forEachPart { part ->
                if (part is PartData.FileItem && (part.name == "avatar" || part.name == "file" || fileBytes == null)) {
                    fileContentType = part.contentType?.toString()
                    fileBytes = part.provider().toByteArray()
                }
                part.dispose()
            }

            val bytes = fileBytes ?: return@post call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse("missing_file", "Please attach an avatar image file."),
            )

            val uploaded = avatarStorageService.uploadAvatar(userId, bytes, fileContentType)
            val previousKey = transaction {
                val oldKey = UsersTable.selectAll()
                    .where { UsersTable.id eq userId }
                    .singleOrNull()
                    ?.get(UsersTable.avatarObjectKey)

                UsersTable.update({ UsersTable.id eq userId }) {
                    it[avatarUrl] = uploaded.publicUrl
                    it[avatarObjectKey] = uploaded.objectKey
                    it[updatedAt] = OffsetDateTime.now()
                }
                oldKey
            }

            if (!previousKey.isNullOrBlank() && previousKey != uploaded.objectKey) {
                avatarStorageService.deleteObjectQuietly(previousKey)
            }

            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.OK,
                AvatarUploadResponse(
                    avatarUrl = uploaded.publicUrl,
                    user = snapshot.first,
                    enrollments = snapshot.second,
                    activeEnrollment = snapshot.third,
                ),
            )
        }

        delete("/api/profile/avatar") {
            val userId = call.authenticatedUserId()
                ?: return@delete call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val oldKey = transaction {
                val existing = UsersTable.selectAll()
                    .where { UsersTable.id eq userId }
                    .singleOrNull()
                    ?.get(UsersTable.avatarObjectKey)

                UsersTable.update({ UsersTable.id eq userId }) {
                    it[avatarUrl] = null
                    it[avatarObjectKey] = null
                    it[updatedAt] = OffsetDateTime.now()
                }
                existing
            }

            avatarStorageService.deleteObjectQuietly(oldKey)
            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.OK,
                AuthResponse(
                    token = "",
                    user = snapshot.first,
                    enrollments = snapshot.second,
                    activeEnrollment = snapshot.third,
                ),
            )
        }

        put("/api/profile") {
            val userId = call.authenticatedUserId()
                ?: return@put call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<UpdateProfileRequest>()
            val displayName = req.displayName.trim()
            if (displayName.length < 2 || displayName.length > 40) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_name", "Display name must be 2–40 characters."))
                return@put
            }

            val avatarUrl = req.avatarUrl?.trim()?.takeIf { it.isNotBlank() }
            if (avatarUrl != null && avatarUrl.length > 600_000) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("avatar_too_large", "Image is too large."))
                return@put
            }

            val oldKeyToDelete = transaction {
                val oldKey = UsersTable.selectAll()
                    .where { UsersTable.id eq userId }
                    .singleOrNull()
                    ?.get(UsersTable.avatarObjectKey)
                UsersTable.update({ UsersTable.id eq userId }) {
                    it[UsersTable.displayName] = displayName
                    if (req.resetAvatarToDefault) {
                        it[UsersTable.avatarUrl] = null
                        it[UsersTable.avatarObjectKey] = null
                    } else if (avatarUrl != null) {
                        it[UsersTable.avatarUrl] = avatarUrl
                    }
                    if (!req.timezone.isNullOrBlank()) {
                        it[UsersTable.timezone] = StreakService.resolveZone(req.timezone).id
                    }
                    it[updatedAt] = OffsetDateTime.now()
                }
                if (req.resetAvatarToDefault) oldKey else null
            }
            avatarStorageService.deleteObjectQuietly(oldKeyToDelete)

            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.OK,
                AuthResponse(
                    token = "",
                    user = snapshot.first,
                    enrollments = snapshot.second,
                    activeEnrollment = snapshot.third,
                ),
            )
        }

        post("/api/profile/change-password") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<ChangePasswordRequest>()
            val pwErr = PasswordValidator.validatePassword(req.newPassword)
            if (pwErr != null) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("weak_password", pwErr))
                return@post
            }

            val userRow = transaction {
                UsersTable.selectAll().where { UsersTable.id eq userId }.singleOrNull()
            } ?: return@post call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "User not found"))

            if (!BCrypt.checkpw(req.currentPassword, userRow[UsersTable.passwordHash])) {
                call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("wrong_password", "Current password is incorrect."))
                return@post
            }

            val newHash = BCrypt.hashpw(req.newPassword, BCrypt.gensalt(12))
            transaction {
                UsersTable.update({ UsersTable.id eq userId }) {
                    it[passwordHash] = newHash
                    it[updatedAt] = OffsetDateTime.now()
                }
            }

            call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Password updated successfully."))
        }

        route("/api/difficulty-requests") {
            get {
                val userId = call.authenticatedUserId()
                    ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

                val items = transaction {
                    (DifficultyChangeRequestsTable innerJoin UsersTable innerJoin LanguagesTable)
                        .selectAll()
                        .where { DifficultyChangeRequestsTable.userId eq userId }
                        .orderBy(DifficultyChangeRequestsTable.createdAt, SortOrder.DESC)
                        .map { row ->
                            DifficultyChangeRequestDto(
                                id = row[DifficultyChangeRequestsTable.id].value.toString(),
                                userId = userId.toString(),
                                userDisplayName = row[UsersTable.displayName],
                                userUsername = row[UsersTable.username],
                                userEmail = row[UsersTable.email],
                                userAvatarUrl = row[UsersTable.avatarUrl],
                                enrollmentId = row[DifficultyChangeRequestsTable.enrollmentId].value.toString(),
                                languageName = row[LanguagesTable.name],
                                currentDifficulty = row[DifficultyChangeRequestsTable.currentDifficulty],
                                requestedDifficulty = row[DifficultyChangeRequestsTable.requestedDifficulty],
                                currentChapterAtRequest = row[DifficultyChangeRequestsTable.currentChapterAtRequest],
                                reason = row[DifficultyChangeRequestsTable.reason],
                                status = row[DifficultyChangeRequestsTable.status],
                                adminNote = row[DifficultyChangeRequestsTable.adminNote],
                                reviewedAt = row[DifficultyChangeRequestsTable.reviewedAt]?.toString(),
                                createdAt = row[DifficultyChangeRequestsTable.createdAt].toString(),
                            )
                        }
                }
                call.respond(HttpStatusCode.OK, items)
            }

            post {
                val userId = call.authenticatedUserId()
                    ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

                val req = call.receive<CreateDifficultyRequestBody>()
                val enrollmentId = runCatching { UUID.fromString(req.enrollmentId) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))
                val requested = req.requestedDifficulty.trim().lowercase()
                if (requested !in setOf("beginner", "intermediate", "advanced", "fluent")) {
                    call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_difficulty", "Invalid requested difficulty."))
                    return@post
                }

                val created = transaction {
                    val enrollmentRow = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                        .selectAll()
                        .where {
                            (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                                (UserLanguageEnrollmentsTable.userId eq userId)
                        }
                        .singleOrNull() ?: return@transaction "not_found"

                    val currentDiff = enrollmentRow[UserLanguageEnrollmentsTable.difficulty]
                    if (currentDiff == requested) return@transaction "same_difficulty"

                    val pendingExists = DifficultyChangeRequestsTable
                        .selectAll()
                        .where {
                            (DifficultyChangeRequestsTable.enrollmentId eq enrollmentId) and
                                (DifficultyChangeRequestsTable.status eq "pending")
                        }
                        .count() > 0
                    if (pendingExists) return@transaction "already_pending"

                    DifficultyChangeRequestsTable.insertAndGetId {
                        it[DifficultyChangeRequestsTable.userId] = userId
                        it[DifficultyChangeRequestsTable.enrollmentId] = enrollmentId
                        it[languageId] = enrollmentRow[LanguagesTable.id].value
                        it[currentDifficulty] = currentDiff
                        it[requestedDifficulty] = requested
                        it[currentChapterAtRequest] = enrollmentRow[UserLanguageEnrollmentsTable.currentChapterNumber]
                        it[reason] = req.reason?.trim()?.takeIf { r -> r.isNotBlank() }?.take(500)
                        it[status] = "pending"
                    }
                    "ok"
                }

                when (created) {
                    "not_found" -> call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Enrollment not found."))
                    "same_difficulty" -> call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("same_difficulty", "Your language is already at $requested tier."))
                    "already_pending" -> call.respond(HttpStatusCode.Conflict, ApiErrorResponse("already_pending", "You already have a pending difficulty change request for this language."))
                    else -> call.respond(
                        HttpStatusCode.Created,
                        ApiMessageResponse(
                            success = true,
                            message = "Your request has been submitted for admin review. Once approved, your roadmap will be updated from your current level forward.",
                        ),
                    )
                }
            }
        }

        // Strict Admin-Only Endpoints
        route("/api/admin/difficulty-requests") {
            get {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@get
                }

                val statusFilter = call.request.queryParameters["status"]?.lowercase() ?: "pending"
                val page = (call.request.queryParameters["page"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
                val pageSize = (call.request.queryParameters["pageSize"]?.toIntOrNull() ?: 25).coerceIn(1, 100)
                val offset = ((page - 1) * pageSize).toLong()

                val paged = transaction {
                    val base = (DifficultyChangeRequestsTable innerJoin UsersTable innerJoin LanguagesTable)
                    val query = when (statusFilter) {
                        "archived" -> base.selectAll().where { DifficultyChangeRequestsTable.deletedAt.isNotNull() }
                        "all" -> base.selectAll().where { DifficultyChangeRequestsTable.deletedAt.isNull() }
                        else -> base.selectAll().where {
                            (DifficultyChangeRequestsTable.status eq statusFilter) and
                                DifficultyChangeRequestsTable.deletedAt.isNull()
                        }
                    }
                    val rows = query.orderBy(DifficultyChangeRequestsTable.createdAt, SortOrder.DESC)
                        .limit(pageSize + 1, offset)
                        .map { row ->
                            DifficultyChangeRequestDto(
                                id = row[DifficultyChangeRequestsTable.id].value.toString(),
                                userId = row[UsersTable.id].value.toString(),
                                userDisplayName = row[UsersTable.displayName],
                                userUsername = row[UsersTable.username],
                                userEmail = row[UsersTable.email],
                                userAvatarUrl = row[UsersTable.avatarUrl],
                                enrollmentId = row[DifficultyChangeRequestsTable.enrollmentId].value.toString(),
                                languageName = row[LanguagesTable.name],
                                currentDifficulty = row[DifficultyChangeRequestsTable.currentDifficulty],
                                requestedDifficulty = row[DifficultyChangeRequestsTable.requestedDifficulty],
                                currentChapterAtRequest = row[DifficultyChangeRequestsTable.currentChapterAtRequest],
                                reason = row[DifficultyChangeRequestsTable.reason],
                                status = row[DifficultyChangeRequestsTable.status],
                                adminNote = row[DifficultyChangeRequestsTable.adminNote],
                                reviewedAt = row[DifficultyChangeRequestsTable.reviewedAt]?.toString(),
                                createdAt = row[DifficultyChangeRequestsTable.createdAt].toString(),
                            )
                        }
                    PagedDifficultyRequestsResponse(
                        items = rows.take(pageSize),
                        page = page,
                        pageSize = pageSize,
                        hasMore = rows.size > pageSize,
                    )
                }
                call.respond(HttpStatusCode.OK, paged)
            }

            post("/{id}/approve") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@post
                }

                val adminId = call.authenticatedUserId()!!
                val reqId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid request ID"))
                val body = runCatching { call.receive<AdminDecisionRequest>() }.getOrDefault(AdminDecisionRequest())

                data class ApprovalPlan(
                    val targetUserId: UUID,
                    val userEmail: String,
                    val displayName: String,
                    val enrollmentId: UUID,
                    val languageId: UUID,
                    val languageName: String,
                    val requestedDifficulty: String,
                    val fromChapter: Int,
                    val toChapter: Int,
                )

                val plan = transaction {
                    val row = (DifficultyChangeRequestsTable innerJoin UsersTable innerJoin LanguagesTable innerJoin UserLanguageEnrollmentsTable)
                        .selectAll()
                        .where { DifficultyChangeRequestsTable.id eq reqId }
                        .singleOrNull() ?: return@transaction null

                    if (row[DifficultyChangeRequestsTable.status] != "pending") {
                        return@transaction null
                    }

                    val now = OffsetDateTime.now()
                    val enrollmentId = row[UserLanguageEnrollmentsTable.id].value
                    val requested = row[DifficultyChangeRequestsTable.requestedDifficulty]
                    val currentCh = row[UserLanguageEnrollmentsTable.currentChapterNumber]
                    val totalUnlocked = row[UserLanguageEnrollmentsTable.totalChaptersUnlocked]

                    DifficultyChangeRequestsTable.update({ DifficultyChangeRequestsTable.id eq reqId }) {
                        it[status] = "approved"
                        it[adminNote] = body.adminNote?.trim()?.takeIf { n -> n.isNotBlank() }
                        it[reviewedBy] = adminId
                        it[reviewedAt] = now
                    }

                    UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.id eq enrollmentId }) {
                        it[difficulty] = requested
                    }

                    ApprovalPlan(
                        targetUserId = row[UsersTable.id].value,
                        userEmail = row[UsersTable.email],
                        displayName = row[UsersTable.displayName],
                        enrollmentId = enrollmentId,
                        languageId = row[LanguagesTable.id].value,
                        languageName = row[LanguagesTable.name],
                        requestedDifficulty = requested,
                        fromChapter = currentCh,
                        toChapter = totalUnlocked,
                    )
                } ?: return@post call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Pending request not found."))

                // Forward-only plan regeneration preserving 1..(currentChapter - 1) untouched
                CurriculumPlannerService.regenerateForwardChapters(
                    enrollmentId = plan.enrollmentId,
                    languageId = plan.languageId,
                    languageName = plan.languageName,
                    fromChapter = plan.fromChapter,
                    toChapter = plan.toChapter,
                    newDifficulty = plan.requestedDifficulty,
                )

                notifyScope.launch {
                    brevoEmailService.sendDifficultyApprovedEmail(
                        userId = plan.targetUserId,
                        toEmail = plan.userEmail,
                        displayName = plan.displayName,
                        languageName = plan.languageName,
                        newDifficulty = plan.requestedDifficulty,
                        fromChapter = plan.fromChapter,
                    )
                    firebaseService.sendPushToUser(
                        userId = plan.targetUserId,
                        title = "OpenWord Difficulty Updated",
                        body = "Your ${plan.languageName} roadmap is now ${plan.requestedDifficulty} from Level ${plan.fromChapter} onward!",
                    )
                }

                call.respond(
                    HttpStatusCode.OK,
                    ApiMessageResponse(
                        success = true,
                        message = "Approved! ${plan.languageName} updated to ${plan.requestedDifficulty} from Level ${plan.fromChapter} forward.",
                    ),
                )
            }

            post("/{id}/reject") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@post
                }

                val adminId = call.authenticatedUserId()!!
                val reqId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid request ID"))
                val body = runCatching { call.receive<AdminDecisionRequest>() }.getOrDefault(AdminDecisionRequest())

                val updated = transaction {
                    val row = DifficultyChangeRequestsTable
                        .selectAll()
                        .where { DifficultyChangeRequestsTable.id eq reqId }
                        .singleOrNull() ?: return@transaction false

                    if (row[DifficultyChangeRequestsTable.status] != "pending") return@transaction false

                    DifficultyChangeRequestsTable.update({ DifficultyChangeRequestsTable.id eq reqId }) {
                        it[status] = "rejected"
                        it[adminNote] = body.adminNote?.trim()?.takeIf { n -> n.isNotBlank() }
                        it[reviewedBy] = adminId
                        it[reviewedAt] = OffsetDateTime.now()
                    }
                    true
                }

                if (!updated) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Pending request not found."))
                    return@post
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Request rejected."))
            }

            post("/{id}/soft-delete") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@post
                }
                val reqId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid request ID"))

                val updated = transaction {
                    DifficultyChangeRequestsTable.update({ DifficultyChangeRequestsTable.id eq reqId }) {
                        it[deletedAt] = OffsetDateTime.now()
                    }
                }
                if (updated == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Request not found."))
                    return@post
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Request archived."))
            }

            post("/{id}/restore") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@post
                }
                val reqId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid request ID"))

                val updated = transaction {
                    DifficultyChangeRequestsTable.update({ DifficultyChangeRequestsTable.id eq reqId }) {
                        it[deletedAt] = null
                    }
                }
                if (updated == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Request not found."))
                    return@post
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Request restored."))
            }

            delete("/{id}/purge") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@delete
                }
                val reqId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid request ID"))

                val deleted = transaction {
                    DifficultyChangeRequestsTable.deleteWhere { DifficultyChangeRequestsTable.id eq reqId }
                }
                if (deleted == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Request not found."))
                    return@delete
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "Request permanently purged."))
            }
        }

        route("/api/admin/users") {
            get("/archived") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@get
                }
                val archivedUsers = transaction {
                    UsersTable.selectAll()
                        .where { UsersTable.deletedAt.isNotNull() }
                        .orderBy(UsersTable.deletedAt, SortOrder.DESC)
                        .map { row ->
                            ArchivedUserDto(
                                id = row[UsersTable.id].value.toString(),
                                email = row[UsersTable.email],
                                displayName = row[UsersTable.displayName],
                                username = row[UsersTable.username],
                                totalXp = row[UsersTable.totalXp],
                                currentStreak = row[UsersTable.currentStreak],
                                deletedAt = row[UsersTable.deletedAt].toString(),
                            )
                        }
                }
                call.respond(HttpStatusCode.OK, archivedUsers)
            }

            post("/{id}/restore") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@post
                }
                val targetId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid user ID"))

                val updated = transaction {
                    UsersTable.update({ UsersTable.id eq targetId }) {
                        it[deletedAt] = null
                        it[updatedAt] = OffsetDateTime.now()
                    }
                }
                if (updated == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "User not found."))
                    return@post
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "User account restored."))
            }

            delete("/{id}/purge") {
                if (!call.isAdminPrincipal()) {
                    call.respond(HttpStatusCode.Forbidden, ApiErrorResponse("forbidden", "Admin access required."))
                    return@delete
                }
                val targetId = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid user ID"))

                val objectKey = transaction {
                    UsersTable.selectAll().where { UsersTable.id eq targetId }.singleOrNull()
                        ?.get(UsersTable.avatarObjectKey)
                }
                if (!objectKey.isNullOrBlank()) {
                    runCatching { AvatarCleanupHook.deleteObjectByKey?.invoke(objectKey) }
                }

                val deleted = transaction {
                    UsersTable.deleteWhere { UsersTable.id eq targetId }
                }
                if (deleted == 0) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "User not found."))
                    return@delete
                }
                call.respond(HttpStatusCode.OK, ApiMessageResponse(success = true, message = "User permanently purged."))
            }
        }
    }
}
