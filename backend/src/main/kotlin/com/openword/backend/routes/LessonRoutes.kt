package com.openword.backend.routes

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.db.UserMistakesTable
import com.openword.backend.db.UsersTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.GeneratedLessonPayload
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
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.math.roundToInt

private val lessonJsonFormat = Json { ignoreUnknownKeys = true }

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
    val maxAnswerStreakInLesson: Int = 0,
    val firstTryCorrectCount: Int = 0,
    val totalQuestionsCount: Int = 0,
    val isPerfectLesson: Boolean = false,
)

@Serializable
data class CompleteLessonResponse(
    val xpEarned: Int,
    val baseXp: Int = 15,
    val streakBonusXp: Int = 0,
    val perfectBonusXp: Int = 0,
    val currentStreak: Int,
    val longestStreak: Int,
    val totalXp: Int,
    val chapterCompleted: Boolean,
    val reachedChapterMilestone: Int? = null,
    val nextChapterNumber: Int,
    val nextLessonNumber: Int,
    val isPerfectLesson: Boolean = false,
    val maxAnswerStreakInLesson: Int = 0,
    val currentPerfectStreak: Int = 0,
    val bestPerfectStreak: Int = 0,
    val bestAnswerStreak: Int = 0,
    val chapterEfficiencyPercent: Int = 100,
    val lessonsCompletedInChapter: Int = 1,
    val accuracyPercent: Int = 100,
    val performanceTier: String = "SOLID",
    val commentaryMessage: String = "Keep rolling!",
)

private val perfectComments = listOf(
    "Flawless! Every single answer in a row—are you sure you're not secretly fluent?",
    "Zero mistakes, maximum swagger. Even Gemini is taking notes right now.",
    "100% locked in! That wasn't a lesson, that was a victory lap.",
    "Pure linguistic precision. Not a single stumble from start to finish!",
    "Perfection unlocked! Your keyboard didn't even break a sweat.",
)

private val sharpComments = listOf(
    "Sharp run! Your brain is officially cooking.",
    "So close to spotless—one tiny blink away from perfection!",
    "Smooth, confident, and clean. Keep that momentum blazing!",
    "High accuracy, crisp recall. Level mastery looks good on you.",
    "Nearly untouchable! A quick polish and you'll ace every round.",
)

private val solidComments = listOf(
    "Solid progress! A few bumps, zero panic—keep rolling.",
    "Steady hands win marathons. Mistakes turned into muscle memory!",
    "Good hustle! Every reviewed card just wired a new neural pathway.",
    "Respectable run! You took a couple hits and kept swinging.",
    "Progress over perfection—those tricky prompts won't catch you twice.",
)

private val sidewaysComments = listOf(
    "You crossed the finish line... sideways. Good thing OpenWord doesn't have a health bar!",
    "We survived! Slightly bruised grammar, completely intact pride.",
    "Half brilliance, half plot twist. At least unlimited tries have your back!",
    "A scenic detour through the Mistakes Log, but hey—you still made it!",
    "Not your cleanest lap, but your persistence deserves a trophy of its own.",
)

private val warmupComments = listOf(
    "Bold strategy guessing half of those—let's call that a warm-up and pretend nobody saw it.",
    "Well... every fluent speaker started by baffling themselves first. Round two will be legendary!",
    "Chaos mode activated! No hearts lost, just pure character development.",
    "Okay, that was definitely a reconnaissance mission. Now you know every trap!",
    "Zero panic! You cleared the fog—replay once and watch that accuracy skyrocket.",
)

private fun pickCommentary(accuracy: Int, isPerfect: Boolean): Pair<String, String> {
    return when {
        isPerfect || accuracy == 100 -> "PERFECT" to perfectComments.random()
        accuracy >= 85 -> "SHARP" to sharpComments.random()
        accuracy >= 65 -> "SOLID" to solidComments.random()
        accuracy >= 40 -> "SIDEWAYS" to sidewaysComments.random()
        else -> "WARMUP" to warmupComments.random()
    }
}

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
                chapterNumber = req.chapterNumber,
                cefrLevel = chapterRow[ChaptersTable.cefrLevel],
            )

            val baseXp = 15 + if (chapterType == "grammar") 5 else 0
            val answerStreak = req.maxAnswerStreakInLesson.coerceAtLeast(0)
            val streakBonusXp = answerStreak.coerceAtMost(12)
            val isPerfect = req.isPerfectLesson || (accuracy == 100 && req.mistakes.isEmpty())
            val perfectBonusXp = if (isPerfect) 15 else (accuracy / 12)
            val xpEarned = baseXp + streakBonusXp + perfectBonusXp

            val totalQInLesson = req.totalQuestionsCount.coerceAtLeast(1)
            val firstTryCorrectInLesson = if (req.totalQuestionsCount > 0) {
                req.firstTryCorrectCount.coerceIn(0, totalQInLesson)
            } else {
                ((accuracy / 100.0) * totalQInLesson).roundToInt().coerceIn(0, totalQInLesson)
            }
            val now = OffsetDateTime.now()

            data class CompletionTxSummary(
                val chCompleted: Boolean,
                val nextCh: Int,
                val nextLesson: Int,
                val completedLessonsCount: Int,
                val chapterEfficiencyPercent: Int,
            )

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
                val prevAnswered = chapterRow[ChaptersTable.totalQuestionsAnswered]
                val prevFirstTry = chapterRow[ChaptersTable.totalCorrectFirstTry]
                val newAnswered = prevAnswered + totalQInLesson
                val newFirstTry = prevFirstTry + firstTryCorrectInLesson
                val chapterEfficiency = ((newFirstTry * 100.0) / newAnswered.coerceAtLeast(1)).roundToInt().coerceIn(0, 100)

                ChaptersTable.update({ ChaptersTable.id eq chapterId }) {
                    it[lessonsCompletedCount] = completedCount
                    it[isCompleted] = chCompleted
                    it[totalQuestionsAnswered] = newAnswered
                    it[totalCorrectFirstTry] = newFirstTry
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
                    val lessonJson = lessonRow[LessonsTable.exercisesJson]
                    if (lessonJson != null) {
                        val payload = runCatching {
                            lessonJsonFormat.decodeFromJsonElement(GeneratedLessonPayload.serializer(), lessonJson)
                        }.getOrNull()
                        if (payload != null) {
                            val existingVocab = enrollmentRow[UserLanguageEnrollmentsTable.introducedVocabJson].orEmpty()
                            val newWords = payload.exercises.flatMap { ex ->
                                buildList {
                                    ex.newWordTarget?.takeIf { w -> w.isNotBlank() }?.let { w -> add(w) }
                                    addAll(ex.taughtWords.filter { w -> w.isNotBlank() })
                                    addAll(ex.wordBreakdown.mapNotNull { wb -> wb.word.takeIf { w -> w.isNotBlank() } })
                                }
                            }
                            val merged = (existingVocab + newWords).distinct().takeLast(600)
                            it[introducedVocabJson] = merged
                        }
                    }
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

                CompletionTxSummary(
                    chCompleted = chCompleted,
                    nextCh = nextCh,
                    nextLesson = nextLesson,
                    completedLessonsCount = completedCount,
                    chapterEfficiencyPercent = chapterEfficiency,
                )
            }

            val streakResult = StreakService.recordLessonCompletion(userId, xpEarned)
            val perfStats = transaction {
                val u = UsersTable.selectAll().where { UsersTable.id eq userId }.single()
                val nextPerfectStreak = if (isPerfect) u[UsersTable.currentPerfectStreak] + 1 else 0
                val nextBestPerfect = maxOf(u[UsersTable.bestPerfectStreak], nextPerfectStreak)
                val nextBestAnswer = maxOf(u[UsersTable.bestAnswerStreak], answerStreak)

                UsersTable.update({ UsersTable.id eq userId }) {
                    it[currentPerfectStreak] = nextPerfectStreak
                    it[bestPerfectStreak] = nextBestPerfect
                    it[bestAnswerStreak] = nextBestAnswer
                }

                Triple(
                    u[UsersTable.totalXp],
                    Triple(nextPerfectStreak, nextBestPerfect, nextBestAnswer),
                    pickCommentary(accuracy, isPerfect),
                )
            }

            val milestone = if (updateSummary.chCompleted && req.chapterNumber >= totalUnlocked) {
                req.chapterNumber
            } else {
                null
            }

            call.respond(
                HttpStatusCode.OK,
                CompleteLessonResponse(
                    xpEarned = xpEarned,
                    baseXp = baseXp,
                    streakBonusXp = streakBonusXp,
                    perfectBonusXp = perfectBonusXp,
                    currentStreak = streakResult.currentStreak,
                    longestStreak = streakResult.longestStreak,
                    totalXp = perfStats.first,
                    chapterCompleted = updateSummary.chCompleted,
                    reachedChapterMilestone = milestone,
                    nextChapterNumber = updateSummary.nextCh,
                    nextLessonNumber = updateSummary.nextLesson,
                    isPerfectLesson = isPerfect,
                    maxAnswerStreakInLesson = answerStreak,
                    currentPerfectStreak = perfStats.second.first,
                    bestPerfectStreak = perfStats.second.second,
                    bestAnswerStreak = perfStats.second.third,
                    chapterEfficiencyPercent = updateSummary.chapterEfficiencyPercent,
                    lessonsCompletedInChapter = updateSummary.completedLessonsCount,
                    accuracyPercent = accuracy,
                    performanceTier = perfStats.third.first,
                    commentaryMessage = perfStats.third.second,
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
