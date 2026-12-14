package com.openword.backend.routes

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.db.UserMistakesTable
import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.GeminiLessonService
import com.openword.backend.services.StreakService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.OffsetDateTime
import java.util.UUID

@Serializable
data class MistakeReportItem(
    val promptText: String,
    val correctAnswer: String,
    val grammarNote: String? = null,
)

@Serializable
data class CompleteLessonRequest(
    val enrollmentId: String,
    val chapterNumber: Int,
    val lessonNumber: Int,
    val accuracy: Int,
    val mistakes: List<MistakeReportItem> = emptyList(),
)

@Serializable
data class CompleteLessonResponse(
    val xpEarned: Int,
    val currentStreak: Int,
    val longestStreak: Int,
    val totalXp: Int,
    val hearts: Int,
    val chapterCompleted: Boolean,
    val reachedChapterMilestone: Int? = null,
    val nextChapterNumber: Int,
    val nextLessonNumber: Int,
)

@Serializable
data class ExplainMistakeRequest(
    val languageName: String,
    val promptText: String,
    val userAnswer: String,
    val correctAnswer: String,
    val grammarNote: String? = null,
)

@Serializable
data class ExplainMistakeResponse(
    val explanation: String,
)

fun Route.lessonInteractionRoutes(geminiLessonService: GeminiLessonService) {
    authenticate("auth-jwt") {
        post("/api/lessons/complete") {
            val userId = call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<CompleteLessonRequest>()
            val enrollmentId = runCatching { UUID.fromString(req.enrollmentId) }.getOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))
            val accuracy = req.accuracy.coerceIn(0, 100)

            val chapterInfo = transaction {
                val enrollmentRow = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                    .selectAll()
                    .where {
                        (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                            (UserLanguageEnrollmentsTable.userId eq userId)
                    }
                    .singleOrNull() ?: return@transaction null

                val chapterRow = ChaptersTable
                    .selectAll()
                    .where {
                        (ChaptersTable.enrollmentId eq enrollmentId) and
                            (ChaptersTable.chapterNumber eq req.chapterNumber)
                    }
                    .singleOrNull() ?: return@transaction null

                Triple(enrollmentRow, chapterRow, enrollmentRow[LanguagesTable.id].value)
            } ?: return@post call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Enrollment or chapter not found"))

            val (enrollmentRow, chapterRow, languageId) = chapterInfo
            val chapterId = chapterRow[ChaptersTable.id].value
            val chapterType = chapterRow[ChaptersTable.chapterType]
            val totalUnlocked = enrollmentRow[UserLanguageEnrollmentsTable.totalChaptersUnlocked]

            CurriculumPlannerService.ensureLessonsForChapter(
                chapterId = chapterId,
                chapterTitle = chapterRow[ChaptersTable.title],
                chapterType = chapterType,
            )

            val xpEarned = 15 + (accuracy / 10) + if (chapterType == "grammar") 5 else 0
            val now = OffsetDateTime.now()

            val updateSummary = transaction {
                val lessonRow = LessonsTable
                    .selectAll()
                    .where {
                        (LessonsTable.chapterId eq chapterId) and
                            (LessonsTable.lessonNumber eq req.lessonNumber)
                    }
                    .single()

                val prevBest = lessonRow[LessonsTable.bestAccuracy]
                LessonsTable.update({ LessonsTable.id eq lessonRow[LessonsTable.id].value }) {
                    it[isCompleted] = true
                    it[bestAccuracy] = maxOf(prevBest, accuracy)
                    it[completedAt] = now
                }

                val completedCount = LessonsTable
                    .selectAll()
                    .where { (LessonsTable.chapterId eq chapterId) and (LessonsTable.isCompleted eq true) }
                    .count()
                    .toInt()
                    .coerceAtMost(15)

                val chCompleted = completedCount >= 15
                ChaptersTable.update({ ChaptersTable.id eq chapterId }) {
                    it[lessonsCompletedCount] = completedCount
                    it[isCompleted] = chCompleted
                }

                val currCh = enrollmentRow[UserLanguageEnrollmentsTable.currentChapterNumber]
                val currLesson = enrollmentRow[UserLanguageEnrollmentsTable.currentLessonNumber]

                var nextCh = currCh
                var nextLesson = currLesson
                if (req.chapterNumber == currCh && req.lessonNumber >= currLesson) {
                    if (req.lessonNumber < 15) {
                        nextLesson = req.lessonNumber + 1
                    } else if (req.chapterNumber < totalUnlocked) {
                        nextCh = req.chapterNumber + 1
                        nextLesson = 1
                    } else {
                        nextLesson = 15
                    }
                }

                UserLanguageEnrollmentsTable.update({ UserLanguageEnrollmentsTable.id eq enrollmentId }) {
                    it[currentChapterNumber] = nextCh
                    it[currentLessonNumber] = nextLesson
                    it[languageXp] = enrollmentRow[UserLanguageEnrollmentsTable.languageXp] + xpEarned
                }

                req.mistakes.forEach { m ->
                    UserMistakesTable.insert {
                        it[UserMistakesTable.userId] = userId
                        it[UserMistakesTable.languageId] = languageId
                        it[promptText] = m.promptText
                        it[correctAnswer] = m.correctAnswer
                        it[grammarNote] = m.grammarNote
                        it[mastered] = false
                    }
                }

                Triple(chCompleted, nextCh, nextLesson)
            }

            val streakResult = StreakService.recordLessonCompletion(userId, xpEarned)
            val userTotals = transaction {
                val u = UsersTable.selectAll().where { UsersTable.id eq userId }.single()
                u[UsersTable.totalXp] to u[UsersTable.hearts]
            }

            val milestone = if (updateSummary.first && req.chapterNumber >= totalUnlocked) {
                req.chapterNumber
            } else {
                null
            }

            call.respond(
                HttpStatusCode.OK,
                CompleteLessonResponse(
                    xpEarned = xpEarned,
                    currentStreak = streakResult.currentStreak,
                    longestStreak = streakResult.longestStreak,
                    totalXp = userTotals.first,
                    hearts = userTotals.second,
                    chapterCompleted = updateSummary.first,
                    reachedChapterMilestone = milestone,
                    nextChapterNumber = updateSummary.second,
                    nextLessonNumber = updateSummary.third,
                ),
            )
        }

        post("/api/ai/explain") {
            call.authenticatedUserId()
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))

            val req = call.receive<ExplainMistakeRequest>()
            val explanation = geminiLessonService.explainMistake(
                languageName = req.languageName,
                promptText = req.promptText,
                userAnswer = req.userAnswer,
                correctAnswer = req.correctAnswer,
                grammarNote = req.grammarNote,
            )
            call.respond(HttpStatusCode.OK, ExplainMistakeResponse(explanation = explanation))
        }
    }
}
