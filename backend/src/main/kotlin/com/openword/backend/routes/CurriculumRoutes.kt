package com.openword.backend.routes

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.models.ApiErrorResponse
import com.openword.backend.models.CACHE_SCHEMA_VERSION
import com.openword.backend.models.ChapterDetailResponse
import com.openword.backend.models.ChapterGuidebookDto
import com.openword.backend.models.ChapterSummaryDto
import com.openword.backend.models.ChaptersPageResponse
import com.openword.backend.models.LessonDetailResponse
import com.openword.backend.models.LessonItemDto
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.GeminiLessonService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

private val prefetchScope = CoroutineScope(Dispatchers.IO)
private val curriculumJson = Json { ignoreUnknownKeys = true }

fun Route.curriculumRoutes(geminiLessonService: GeminiLessonService) {
    authenticate("auth-jwt") {
        route("/api/curriculum/{enrollmentId}") {
            get("/chapters") {
                val userId = call.authenticatedUserId()
                    ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))
                val enrollmentId = runCatching { UUID.fromString(call.parameters["enrollmentId"]) }.getOrNull()
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))

                val pageParam = call.request.queryParameters["page"]?.toIntOrNull()?.coerceAtLeast(1)
                val pageSizeParam = call.request.queryParameters["pageSize"]?.toIntOrNull()?.coerceIn(1, 150)
                val limit = pageSizeParam ?: (call.request.queryParameters["limit"]?.toIntOrNull() ?: 10).coerceIn(1, 150)
                val offset = if (pageParam != null) {
                    (pageParam - 1) * limit
                } else {
                    (call.request.queryParameters["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                }

                val page = transaction {
                    val enrollmentRow = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                        .selectAll()
                        .where {
                            (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                                (UserLanguageEnrollmentsTable.userId eq userId)
                        }
                        .singleOrNull() ?: return@transaction null

                    val currentChapter = enrollmentRow[UserLanguageEnrollmentsTable.currentChapterNumber]
                    val totalUnlocked = enrollmentRow[UserLanguageEnrollmentsTable.totalChaptersUnlocked]
                    val chapters = ChaptersTable
                        .selectAll()
                        .where { ChaptersTable.enrollmentId eq enrollmentId }
                        .orderBy(ChaptersTable.chapterNumber, SortOrder.ASC)
                        .limit(limit, offset.toLong())
                        .map { ch ->
                            val chNum = ch[ChaptersTable.chapterNumber]
                            ChapterSummaryDto(
                                id = ch[ChaptersTable.id].value.toString(),
                                chapterNumber = chNum,
                                title = ch[ChaptersTable.title],
                                description = ch[ChaptersTable.description],
                                chapterType = ch[ChaptersTable.chapterType],
                                difficultyTier = ch[ChaptersTable.difficultyTier],
                                cefrLevel = ch[ChaptersTable.cefrLevel],
                                targetWordCountRange = ch[ChaptersTable.targetWordCountRange],
                                isCompleted = ch[ChaptersTable.isCompleted],
                                lessonsCompletedCount = ch[ChaptersTable.lessonsCompletedCount],
                                totalQuestionsAnswered = ch[ChaptersTable.totalQuestionsAnswered],
                                totalCorrectFirstTry = ch[ChaptersTable.totalCorrectFirstTry],
                                isUnlocked = chNum <= currentChapter || ch[ChaptersTable.isCompleted],
                            )
                        }

                    ChaptersPageResponse(
                        enrollmentId = enrollmentId.toString(),
                        languageCode = enrollmentRow[LanguagesTable.code],
                        languageName = enrollmentRow[LanguagesTable.name],
                        nativeName = enrollmentRow[LanguagesTable.nativeName],
                        isRtl = enrollmentRow[LanguagesTable.isRtl],
                        difficulty = enrollmentRow[UserLanguageEnrollmentsTable.difficulty],
                        currentChapterNumber = currentChapter,
                        currentLessonNumber = enrollmentRow[UserLanguageEnrollmentsTable.currentLessonNumber],
                        totalChaptersUnlocked = totalUnlocked,
                        offset = offset,
                        limit = limit,
                        page = (offset / limit.coerceAtLeast(1)) + 1,
                        pageSize = limit,
                        hasMore = (offset + chapters.size) < totalUnlocked,
                        chapters = chapters,
                    )
                }

                if (page == null) {
                    call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Enrollment not found"))
                    return@get
                }
                call.respond(HttpStatusCode.OK, page)
            }

            get("/chapters/{chapterNumber}") {
                val userId = call.authenticatedUserId()
                    ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))
                val enrollmentId = runCatching { UUID.fromString(call.parameters["enrollmentId"]) }.getOrNull()
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))
                val chapterNum = call.parameters["chapterNumber"]?.toIntOrNull()
                    ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_chapter", "Invalid chapterNumber"))

                val info = transaction {
                    val enrollmentRow = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                        .selectAll()
                        .where {
                            (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                                (UserLanguageEnrollmentsTable.userId eq userId)
                        }
                        .singleOrNull() ?: return@transaction null

                    val chRow = ChaptersTable
                        .selectAll()
                        .where {
                            (ChaptersTable.enrollmentId eq enrollmentId) and
                                (ChaptersTable.chapterNumber eq chapterNum)
                        }
                        .singleOrNull() ?: return@transaction null

                    Triple(enrollmentRow, chRow, enrollmentRow[UserLanguageEnrollmentsTable.currentChapterNumber])
                } ?: return@get call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Chapter not found"))

                val (enrollmentRow, chRow, currentChapter) = info
                val currentLesson = enrollmentRow[UserLanguageEnrollmentsTable.currentLessonNumber]
                val langCode = enrollmentRow[LanguagesTable.code]
                val langName = enrollmentRow[LanguagesTable.name]
                val difficulty = enrollmentRow[UserLanguageEnrollmentsTable.difficulty]
                val chId = chRow[ChaptersTable.id].value
                val chTitle = chRow[ChaptersTable.title]
                val chType = chRow[ChaptersTable.chapterType]
                val cefr = chRow[ChaptersTable.cefrLevel]

                geminiLessonService.ensureTenChapterBlueprint(
                    enrollmentId = enrollmentId,
                    languageCode = langCode,
                    languageName = langName,
                    difficultyTier = difficulty,
                    chapterNumber = chapterNum,
                )
                CurriculumPlannerService.ensureLessonsForChapter(chId, chTitle, chType, chapterNum, cefr)

                val detail = transaction {
                    val refreshedChRow = ChaptersTable.selectAll().where { ChaptersTable.id eq chId }.single()
                    val lessons = LessonsTable
                        .selectAll()
                        .where { LessonsTable.chapterId eq chId }
                        .orderBy(LessonsTable.lessonNumber, SortOrder.ASC)
                        .map { l ->
                            val lNum = l[LessonsTable.lessonNumber]
                            val unlocked = when {
                                chapterNum < currentChapter -> true
                                chapterNum == currentChapter -> lNum <= currentLesson || l[LessonsTable.isCompleted]
                                else -> false
                            }
                            LessonItemDto(
                                id = l[LessonsTable.id].value.toString(),
                                sectionNumber = l[LessonsTable.sectionNumber],
                                lessonNumber = lNum,
                                title = l[LessonsTable.title],
                                focusArea = l[LessonsTable.focusArea],
                                lessonArchetype = l[LessonsTable.lessonArchetype],
                                microTopic = l[LessonsTable.microTopic],
                                isCompleted = l[LessonsTable.isCompleted],
                                bestAccuracy = l[LessonsTable.bestAccuracy],
                                isUnlocked = unlocked,
                            )
                        }

                    val guidebook = refreshedChRow[ChaptersTable.guidebookJson]?.let { elem ->
                        runCatching { curriculumJson.decodeFromJsonElement(ChapterGuidebookDto.serializer(), elem) }.getOrNull()
                    } ?: ChapterGuidebookDto(
                        summary = "${refreshedChRow[ChaptersTable.description]} Complete all 3 sections (15 lessons) to master Level $chapterNum.",
                    )

                    ChapterDetailResponse(
                        chapter = ChapterSummaryDto(
                            id = chId.toString(),
                            chapterNumber = chapterNum,
                            title = refreshedChRow[ChaptersTable.title],
                            description = refreshedChRow[ChaptersTable.description],
                            chapterType = chType,
                            difficultyTier = refreshedChRow[ChaptersTable.difficultyTier],
                            cefrLevel = refreshedChRow[ChaptersTable.cefrLevel],
                            targetWordCountRange = refreshedChRow[ChaptersTable.targetWordCountRange],
                            isCompleted = refreshedChRow[ChaptersTable.isCompleted],
                            lessonsCompletedCount = refreshedChRow[ChaptersTable.lessonsCompletedCount],
                            totalQuestionsAnswered = refreshedChRow[ChaptersTable.totalQuestionsAnswered],
                            totalCorrectFirstTry = refreshedChRow[ChaptersTable.totalCorrectFirstTry],
                            isUnlocked = chapterNum <= currentChapter || refreshedChRow[ChaptersTable.isCompleted],
                        ),
                        lessons = lessons,
                        guidebook = guidebook,
                    )
                }

                call.respond(HttpStatusCode.OK, detail)
            }
        }

        get("/api/lessons/{enrollmentId}/{chapterNumber}/{lessonNumber}") {
            val userId = call.authenticatedUserId()
                ?: return@get call.respond(HttpStatusCode.Unauthorized, ApiErrorResponse("unauthorized", "Unauthorized"))
            val enrollmentId = runCatching { UUID.fromString(call.parameters["enrollmentId"]) }.getOrNull()
                ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_id", "Invalid enrollmentId"))
            val chapterNum = call.parameters["chapterNumber"]?.toIntOrNull()
                ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_chapter", "Invalid chapterNumber"))
            val lessonNum = call.parameters["lessonNumber"]?.toIntOrNull()?.takeIf { it in 1..15 }
                ?: return@get call.respond(HttpStatusCode.BadRequest, ApiErrorResponse("invalid_lesson", "Lesson number must be 1..15"))

            val lookup = transaction {
                val enrollmentRow = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                    .selectAll()
                    .where {
                        (UserLanguageEnrollmentsTable.id eq enrollmentId) and
                            (UserLanguageEnrollmentsTable.userId eq userId)
                    }
                    .singleOrNull() ?: return@transaction null

                val chRow = ChaptersTable
                    .selectAll()
                    .where {
                        (ChaptersTable.enrollmentId eq enrollmentId) and
                            (ChaptersTable.chapterNumber eq chapterNum)
                    }
                    .singleOrNull() ?: return@transaction null

                Pair(enrollmentRow, chRow)
            } ?: return@get call.respond(HttpStatusCode.NotFound, ApiErrorResponse("not_found", "Chapter or enrollment not found"))

            val (enrollmentRow, chRow) = lookup
            val chapterId = chRow[ChaptersTable.id].value
            val chapterTitle = chRow[ChaptersTable.title]
            val chapterType = chRow[ChaptersTable.chapterType]
            val cefr = chRow[ChaptersTable.cefrLevel]
            val diff = enrollmentRow[UserLanguageEnrollmentsTable.difficulty]
            val langCode = enrollmentRow[LanguagesTable.code]
            val langName = enrollmentRow[LanguagesTable.name]

            CurriculumPlannerService.ensureLessonsForChapter(chapterId, chapterTitle, chapterType, chapterNum, cefr)

            val lessonRow = transaction {
                LessonsTable.selectAll()
                    .where { (LessonsTable.chapterId eq chapterId) and (LessonsTable.lessonNumber eq lessonNum) }
                    .single()
            }

            if (call.request.queryParameters["mockQuota"]?.equals("true", ignoreCase = true) == true) {
                throw com.openword.backend.security.GeminiRateLimitException(
                    retryAfterSeconds = 45L,
                    nextRefillAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(45L).toString(),
                )
            }

            val lessonId = lessonRow[LessonsTable.id].value
            val focusArea = lessonRow[LessonsTable.focusArea]
            val introducedVocab = enrollmentRow[UserLanguageEnrollmentsTable.introducedVocabJson].orEmpty()

            val payload = geminiLessonService.getOrGenerateLesson(
                enrollmentId = enrollmentId,
                lessonId = lessonId,
                chapterId = chapterId,
                languageCode = langCode,
                languageName = langName,
                difficultyTier = diff,
                chapterNumber = chapterNum,
                chapterTitle = chapterTitle,
                chapterType = chapterType,
                cefrLevel = cefr,
                lessonNumber = lessonNum,
                focusArea = focusArea,
                introducedVocab = introducedVocab,
            )

            val refreshedMeta = transaction {
                val rCh = ChaptersTable.selectAll().where { ChaptersTable.id eq chapterId }.single()
                val rL = LessonsTable.selectAll().where { LessonsTable.id eq lessonId }.single()
                Pair(rCh[ChaptersTable.title], rL)
            }
            val finalChapterTitle = refreshedMeta.first
            val finalLessonRow = refreshedMeta.second

            // Pre-fetch next lesson asynchronously in background with full v3 & vocab context
            if (lessonNum < 15) {
                prefetchScope.launch {
                    runCatching {
                        val nextRow = transaction {
                            LessonsTable.selectAll()
                                .where {
                                    (LessonsTable.chapterId eq chapterId) and
                                        (LessonsTable.lessonNumber eq (lessonNum + 1))
                                }
                                .singleOrNull()
                        }
                        val needsFetch = nextRow != null && (
                            nextRow[LessonsTable.exercisesJson] == null ||
                                nextRow[LessonsTable.cacheSchemaVersion] < CACHE_SCHEMA_VERSION
                            )
                        if (needsFetch) {
                            val targetNext = nextRow!!
                            geminiLessonService.getOrGenerateLesson(
                                enrollmentId = enrollmentId,
                                lessonId = targetNext[LessonsTable.id].value,
                                chapterId = chapterId,
                                languageCode = langCode,
                                languageName = langName,
                                difficultyTier = diff,
                                chapterNumber = chapterNum,
                                chapterTitle = finalChapterTitle,
                                chapterType = chapterType,
                                cefrLevel = cefr,
                                lessonNumber = lessonNum + 1,
                                focusArea = targetNext[LessonsTable.focusArea],
                                introducedVocab = introducedVocab,
                            )
                        }
                    }
                }
            }

            call.respond(
                HttpStatusCode.OK,
                LessonDetailResponse(
                    enrollmentId = enrollmentId.toString(),
                    languageCode = langCode,
                    languageName = langName,
                    nativeName = enrollmentRow[LanguagesTable.nativeName],
                    isRtl = enrollmentRow[LanguagesTable.isRtl],
                    ttsLocale = enrollmentRow[LanguagesTable.ttsLocale],
                    difficulty = diff,
                    chapterNumber = chapterNum,
                    chapterTitle = finalChapterTitle,
                    chapterType = chapterType,
                    cefrLevel = cefr,
                    lessonNumber = lessonNum,
                    sectionNumber = finalLessonRow[LessonsTable.sectionNumber],
                    lessonTitle = finalLessonRow[LessonsTable.title],
                    focusArea = finalLessonRow[LessonsTable.focusArea],
                    lessonArchetype = finalLessonRow[LessonsTable.lessonArchetype],
                    microTopic = finalLessonRow[LessonsTable.microTopic],
                    guidebook = payload.guidebook,
                    exercises = payload.exercises,
                ),
            )
        }
    }
}
