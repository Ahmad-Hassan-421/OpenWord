package com.openword.backend.routes

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.AuthResponse
import com.openword.backend.models.EnrollmentDto
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.GeminiLessonService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.util.UUID

@Serializable
data class ExtendCurriculumRequest(
    val enrollmentId: String,
)

@Serializable
data class ExtendCurriculumResponse(
    val newTotalChaptersUnlocked: Int,
    val addedFrom: Int,
    val addedTo: Int,
    val activeEnrollment: EnrollmentDto?,
)

@Serializable
data class AddEnrollmentRequest(
    val languageCode: String,
    val difficulty: String,
)

fun Route.enrollmentAndExtensionRoutes(geminiLessonService: GeminiLessonService) {
    authenticate("auth-jwt") {
        post("/api/curriculum/extend") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<ExtendCurriculumRequest>()
            val enrollmentId = runCatching { UUID.fromString(req.enrollmentId) }.getOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))

            val info = transaction {
                val row = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                    .selectAll()
                    .where {
                        (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                            (UserLanguageEnrollmentsTable.userId eq userId)
                    }
                    .singleOrNull() ?: return@transaction null

                val totalUnlocked = row[UserLanguageEnrollmentsTable.totalChaptersUnlocked]
                val recentTitles = ChaptersTable
                    .selectAll()
                    .where { ChaptersTable.enrollmentId eq enrollmentId }
                    .orderBy(ChaptersTable.chapterNumber, SortOrder.DESC)
                    .limit(10)
                    .map { it[ChaptersTable.title] }

                Triple(row, totalUnlocked, recentTitles)
            } ?: return@post call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Enrollment not found"))

            val (enrollmentRow, totalUnlocked, recentTitles) = info
            val languageId = enrollmentRow[LanguagesTable.id].value
            val languageName = enrollmentRow[LanguagesTable.name]
            val difficulty = enrollmentRow[UserLanguageEnrollmentsTable.difficulty]
            val startChapter = totalUnlocked + 1
            val endChapter = totalUnlocked + 100

            val blueprints = geminiLessonService.generateChapterTitlesForExtension(
                languageName = languageName,
                difficulty = difficulty,
                startChapter = startChapter,
                endChapter = endChapter,
                recentTopics = recentTitles,
            )

            transaction {
                ChaptersTable.batchInsert(blueprints, shouldReturnGeneratedValues = false) { bp ->
                    this[ChaptersTable.enrollmentId] = enrollmentId
                    this[ChaptersTable.languageId] = languageId
                    this[ChaptersTable.chapterNumber] = bp.chapterNumber
                    this[ChaptersTable.title] = bp.title
                    this[ChaptersTable.description] = bp.description
                    this[ChaptersTable.chapterType] = bp.chapterType
                    this[ChaptersTable.difficultyTier] = bp.difficultyTier
                    this[ChaptersTable.cefrLevel] = bp.cefrLevel
                    this[ChaptersTable.isCompleted] = false
                    this[ChaptersTable.lessonsCompletedCount] = 0
                }

                UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.id eq enrollmentId }) {
                    it[totalChaptersUnlocked] = endChapter
                    it[currentChapterNumber] = startChapter
                    it[currentLessonNumber] = 1
                }
            }

            val snapshot = fetchUserSnapshot(userId)!!
            call.respond(
                HttpStatusCode.OK,
                ExtendCurriculumResponse(
                    newTotalChaptersUnlocked = endChapter,
                    addedFrom = startChapter,
                    addedTo = endChapter,
                    activeEnrollment = snapshot.third,
                ),
            )
        }

        post("/api/enrollments") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<AddEnrollmentRequest>()
            val diff = req.difficulty.trim().lowercase()
            if (diff !in setOf("beginner", "intermediate", "advanced", "fluent")) {
                call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_difficulty", "Invalid difficulty level"))
                return@post
            }

            val langRow = transaction {
                LanguagesTable.selectAll().where { LanguagesTable.code eq req.languageCode.trim().lowercase() }.singleOrNull()
            } ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_language", "Language not supported"))

            val langId = langRow[LanguagesTable.id].value
            val langName = langRow[LanguagesTable.name]

            val createdOrExisting = transaction {
                UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.userId eq userId }) {
                    it[isActive] = false
                }

                val existing = UserLanguageEnrollmentsTable
                    .selectAll()
                    .where {
                        (UserLanguageEnrollmentsTable.userId eq userId) and
                            (UserLanguageEnrollmentsTable.languageId eq langId)
                    }
                    .singleOrNull()

                if (existing != null) {
                    val eid = existing[UserLanguageEnrollmentsTable.id].value
                    UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.id eq eid }) {
                        it[isActive] = true
                    }
                    eid to false
                } else {
                    val eid = UserLanguageEnrollmentsTable.insertAndGetId {
                        it[UserLanguageEnrollmentsTable.userId] = userId
                        it[UserLanguageEnrollmentsTable.languageId] = langId
                        it[difficulty] = diff
                        it[currentChapterNumber] = 1
                        it[currentLessonNumber] = 1
                        it[totalChaptersUnlocked] = 500
                        it[languageXp] = 0
                        it[isActive] = true
                    }.value
                    eid to true
                }
            }

            if (createdOrExisting.second) {
                CurriculumPlannerService.generateChaptersForEnrollment(
                    enrollmentId = createdOrExisting.first,
                    languageId = langId,
                    languageName = langName,
                    difficulty = diff,
                    startChapter = 1,
                    endChapter = 500,
                )
            }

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

        post("/api/enrollments/{enrollmentId}/activate") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))
            val enrollmentId = runCatching { UUID.fromString(call.parameters["enrollmentId"]) }.getOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))

            val found = transaction {
                val target = UserLanguageEnrollmentsTable
                    .selectAll()
                    .where {
                        (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                            (UserLanguageEnrollmentsTable.userId eq userId)
                    }
                    .singleOrNull() ?: return@transaction false

                UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.userId eq userId }) {
                    it[isActive] = false
                }
                UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.id eq target[UserLanguageEnrollmentsTable.id].value }) {
                    it[isActive] = true
                }
                true
            }

            if (!found) {
                call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Enrollment not found"))
                return@post
            }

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
    }
}
