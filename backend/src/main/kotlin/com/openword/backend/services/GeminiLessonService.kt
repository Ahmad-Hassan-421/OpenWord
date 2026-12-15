package com.openword.backend.services

import com.openword.backend.config.EnvConfig
import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LessonCacheTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.db.UnitBlueprintsTable
import com.openword.backend.models.CACHE_SCHEMA_VERSION
import com.openword.backend.models.ChapterGuidebookDto
import com.openword.backend.models.ExerciseDto
import com.openword.backend.models.GeneratedLessonPayload
import com.openword.backend.models.QuestionGuideDto
import com.openword.backend.models.TenChapterUnitBlueprintDto
import com.openword.backend.models.UnitChapterPlanDto
import com.openword.backend.security.GeminiRateLimitException
import com.openword.backend.security.LessonGenerationException
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import java.text.Normalizer
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Serializable
private data class GeminiPart(val text: String)

@Serializable
private data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>,
)

@Serializable
private data class GeminiThinkingConfig(
    val thinkingBudget: Int = 2048,
)

@Serializable
private data class GeminiGenerationConfig(
    val temperature: Double = 0.65,
    val responseMimeType: String = "application/json",
    val thinkingConfig: GeminiThinkingConfig? = null,
)

@Serializable
private data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig(),
)

@Serializable
private data class GeminiCandidate(
    val content: GeminiContent? = null,
)

@Serializable
private data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
)

class GeminiLessonService(
    private val envConfig: EnvConfig,
) {
    private val logger = LoggerFactory.getLogger(GeminiLessonService::class.java)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 75_000
            connectTimeoutMillis = 15_000
        }
    }

    /**
     * Ensures a cohesive 10-chapter unit blueprint exists for the block containing [chapterNumber]
     * (e.g., 1..10, 11..20, 21..30) and applies distinct 15-lesson micro-topics/archetypes to the chapter.
     */
    suspend fun ensureTenChapterBlueprint(
        enrollmentId: UUID,
        languageCode: String,
        languageName: String,
        difficultyTier: String,
        chapterNumber: Int,
    ) {
        val blockStart = ((chapterNumber - 1).coerceAtLeast(0) / 10) * 10 + 1
        val blockEnd = blockStart + 9

        val chapterAlreadyHasMeta = transaction {
            ChaptersTable.selectAll()
                .where {
                    (ChaptersTable.enrollmentId eq enrollmentId) and
                        (ChaptersTable.chapterNumber eq chapterNumber)
                }
                .singleOrNull()
                ?.get(ChaptersTable.syllabusMetadata) != null
        }

        val cachedBlueprintElem = transaction {
            UnitBlueprintsTable.selectAll()
                .where {
                    (UnitBlueprintsTable.cacheSchemaVersion eq CACHE_SCHEMA_VERSION) and
                        (UnitBlueprintsTable.languageCode eq languageCode) and
                        (UnitBlueprintsTable.difficultyTier eq difficultyTier) and
                        (UnitBlueprintsTable.blockStartChapter eq blockStart)
                }
                .singleOrNull()
                ?.get(UnitBlueprintsTable.blueprintJson)
        }

        if (cachedBlueprintElem != null) {
            val cachedBp = runCatching {
                json.decodeFromJsonElement(TenChapterUnitBlueprintDto.serializer(), cachedBlueprintElem)
            }.getOrNull()
            val hasStaleTitlesOrArchetypes = cachedBp?.chapters?.any { ch ->
                ch.lessons.any { l ->
                    l.archetype == CurriculumPlannerService.Archetype.MIXED_PRACTICE ||
                        l.title.startsWith("Foundation ") ||
                        l.title.startsWith("Practice ") ||
                        l.title.startsWith("Mastery ")
                }
            } == true
            if (cachedBp != null && cachedBp.chapters.isNotEmpty() && !hasStaleTitlesOrArchetypes) {
                if (!chapterAlreadyHasMeta) {
                    CurriculumPlannerService.applyUnitBlueprintToEnrollment(enrollmentId, cachedBp)
                }
                return
            }
        }

        val deterministicFallback = CurriculumPlannerService.buildDeterministicTenChapterBlueprint(
            languageName = languageName,
            difficulty = difficultyTier,
            blockStart = blockStart,
            blockEnd = blockEnd,
        )

        if (envConfig.geminiApiKey.isBlank()) {
            CurriculumPlannerService.applyUnitBlueprintToEnrollment(enrollmentId, deterministicFallback)
            return
        }

        val aiBlueprint = runCatching {
            generateDeepThinkingTenChapterBlueprint(
                languageCode = languageCode,
                languageName = languageName,
                difficultyTier = difficultyTier,
                blockStart = blockStart,
                blockEnd = blockEnd,
                baseTemplate = deterministicFallback,
            )
        }.onFailure { ex ->
            logger.warn(
                "10-chapter blueprint AI planning failed for {}/{} block {}-{} ({}); using structured blueprint.",
                languageCode,
                difficultyTier,
                blockStart,
                blockEnd,
                ex.message,
            )
        }.getOrNull()

        if (aiBlueprint != null && aiBlueprint.chapters.size >= 5) {
            val bpElem = json.encodeToJsonElement(TenChapterUnitBlueprintDto.serializer(), aiBlueprint)
            transaction {
                UnitBlueprintsTable.insertIgnore {
                    it[UnitBlueprintsTable.cacheSchemaVersion] = CACHE_SCHEMA_VERSION
                    it[UnitBlueprintsTable.languageCode] = languageCode
                    it[UnitBlueprintsTable.difficultyTier] = difficultyTier
                    it[UnitBlueprintsTable.blockStartChapter] = blockStart
                    it[UnitBlueprintsTable.blockEndChapter] = blockEnd
                    it[UnitBlueprintsTable.blueprintJson] = bpElem
                }
            }
            CurriculumPlannerService.applyUnitBlueprintToEnrollment(enrollmentId, aiBlueprint)
        } else {
            CurriculumPlannerService.applyUnitBlueprintToEnrollment(enrollmentId, deterministicFallback)
        }
    }

    private suspend fun generateDeepThinkingTenChapterBlueprint(
        languageCode: String,
        languageName: String,
        difficultyTier: String,
        blockStart: Int,
        blockEnd: Int,
        baseTemplate: TenChapterUnitBlueprintDto,
    ): TenChapterUnitBlueprintDto? {
        val scheduleDescription = baseTemplate.chapters.joinToString("\n") { ch ->
            val cefr = CurriculumPlannerService.cefrForChapter(difficultyTier, ch.chapterNumber)
            val wordRange = CurriculumPlannerService.wordCountRangeForChapter(difficultyTier, ch.chapterNumber)
            val typeTag = if (CurriculumPlannerService.isGrammarChapter(ch.chapterNumber)) "grammar" else "standard"
            val archetypes = ch.lessons.joinToString(", ") { "${it.lessonNumber}:${it.archetype}" }
            "Chapter ${ch.chapterNumber} [type=$typeTag, cefr=$cefr, length=$wordRange] -> lessons [$archetypes]"
        }

        val prompt = """
            You are designing a cohesive 10-chapter curriculum unit (Chapters $blockStart to $blockEnd) for OpenWord.
            Language: $languageName (code=$languageCode)
            Difficulty Tier: $difficultyTier
            Notice:
            - Chapters % 6 == 0 are dedicated GRAMMAR MASTERY chapters; all others are STANDARD real-world chapters.
            - Every chapter in this 10-chapter unit MUST have a UNIQUE real-world theme and a NON-OVERLAPPING target vocabulary cluster.
            - Inside EACH chapter, pre-assign ALL 15 lessons distinct, non-repeating titles, distinct microTopic descriptions, 3-5 unique targetWords (vocabulary or grammar tokens specific to that lesson), and preserve the exact lesson archetype listed below.
            - ZERO overlap of targetWords or lesson topics across the 15 lessons of a chapter or across neighboring chapters.

            Target Unit Schedule:
            $scheduleDescription

            Return ONLY valid JSON matching:
            {
              "blockStartChapter": $blockStart,
              "blockEndChapter": $blockEnd,
              "chapters": [
                {
                  "chapterNumber": $blockStart,
                  "themeTitle": "Short crisp chapter title",
                  "description": "1-sentence chapter objective",
                  "vocabCluster": ["word1", "word2", "word3", "..."],
                  "lessons": [
                    {
                      "lessonNumber": 1,
                      "title": "Distinct short lesson title",
                      "microTopic": "Specific micro-topic taught ONLY in this lesson",
                      "archetype": "VOCAB_INTRO",
                      "targetWords": ["word1", "word2", "word3"]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val raw = callGeminiRawJson(prompt = prompt, useThinking = true, temperature = 0.5) ?: return null
        val parsed = runCatching {
            json.decodeFromString(TenChapterUnitBlueprintDto.serializer(), raw)
        }.onFailure { ex ->
            logger.warn("Failed to parse 10-chapter blueprint JSON: {}", ex.message)
        }.getOrNull() ?: return null

        val parsedByNum = parsed.chapters.associateBy { it.chapterNumber }
        val mergedChapters = baseTemplate.chapters.map { fallbackCh ->
            val aiCh = parsedByNum[fallbackCh.chapterNumber] ?: return@map fallbackCh
            val aiLessonsByNum = aiCh.lessons.associateBy { it.lessonNumber }
            val mergedLessons = fallbackCh.lessons.map { fallbackLesson ->
                val aiLesson = aiLessonsByNum[fallbackLesson.lessonNumber]
                if (aiLesson != null && aiLesson.title.isNotBlank() && aiLesson.microTopic.isNotBlank()) {
                    val cleanLessonTitle = CurriculumPlannerService.trimWordSafe(aiLesson.title, 44)
                    val isGeneric = cleanLessonTitle.startsWith("Foundation ") ||
                        cleanLessonTitle.startsWith("Practice ") ||
                        cleanLessonTitle.startsWith("Mastery ")
                    fallbackLesson.copy(
                        title = if (isGeneric) fallbackLesson.title else cleanLessonTitle,
                        microTopic = CurriculumPlannerService.trimWordSafe(aiLesson.microTopic, 160),
                        targetWords = aiLesson.targetWords.map { it.trim() }.filter { it.isNotBlank() }.take(6),
                    )
                } else {
                    fallbackLesson
                }
            }
            UnitChapterPlanDto(
                chapterNumber = fallbackCh.chapterNumber,
                themeTitle = CurriculumPlannerService.trimWordSafe(aiCh.themeTitle, 80).ifBlank { fallbackCh.themeTitle },
                description = CurriculumPlannerService.trimWordSafe(aiCh.description, 200).ifBlank { fallbackCh.description },
                vocabCluster = aiCh.vocabCluster.map { it.trim() }.filter { it.isNotBlank() }.take(30),
                lessons = mergedLessons,
            )
        }
        return TenChapterUnitBlueprintDto(
            blockStartChapter = blockStart,
            blockEndChapter = blockEnd,
            chapters = mergedChapters,
        )
    }

    suspend fun getOrGenerateLesson(
        enrollmentId: UUID,
        lessonId: UUID,
        chapterId: UUID,
        languageCode: String,
        languageName: String,
        difficultyTier: String,
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        cefrLevel: String,
        lessonNumber: Int,
        focusArea: String,
        introducedVocab: List<String> = emptyList(),
    ): GeneratedLessonPayload {
        // Ensure cohesive 10-chapter blueprint & distinct 15-lesson metadata exist before generating exercises
        ensureTenChapterBlueprint(
            enrollmentId = enrollmentId,
            languageCode = languageCode,
            languageName = languageName,
            difficultyTier = difficultyTier,
            chapterNumber = chapterNumber,
        )

        val lessonMeta = transaction {
            val lRow = LessonsTable.selectAll().where { LessonsTable.id eq lessonId }.singleOrNull()
            val chRow = ChaptersTable.selectAll().where { ChaptersTable.id eq chapterId }.singleOrNull()
            Triple(lRow, chRow, Unit)
        }
        val lRow = lessonMeta.first
        val chRow = lessonMeta.second
        val resolvedTitle = chRow?.get(ChaptersTable.title) ?: chapterTitle
        val wordCountRange = chRow?.get(ChaptersTable.targetWordCountRange)
            ?: CurriculumPlannerService.wordCountRangeForChapter(difficultyTier, chapterNumber)
        val lessonTitle = lRow?.get(LessonsTable.title)?.takeIf { it.isNotBlank() } ?: "Lesson $lessonNumber"
        val lessonArchetype = lRow?.get(LessonsTable.lessonArchetype)?.takeIf { it.isNotBlank() }
            ?: CurriculumPlannerService.Archetype.MIXED_PRACTICE
        val microTopic = lRow?.get(LessonsTable.microTopic)?.takeIf { it.isNotBlank() } ?: focusArea
        val targetWords = lRow?.get(LessonsTable.targetVocabJson).orEmpty()
        val lessonSchemaVer = lRow?.get(LessonsTable.cacheSchemaVersion) ?: 1

        // 1. Check lesson row directly (strictly requiring v3 schema!)
        val existingOnLesson = lRow?.get(LessonsTable.exercisesJson)
        if (existingOnLesson != null && lessonSchemaVer >= CACHE_SCHEMA_VERSION) {
            val parsed = runCatching {
                json.decodeFromJsonElement(GeneratedLessonPayload.serializer(), existingOnLesson)
            }.getOrNull()
            if (parsed != null && parsed.exercises.isNotEmpty()) {
                return parsed
            }
        }

        // Collect prompts already used in sibling lessons of this same chapter AND previous chapter for cross-chapter dedup
        val siblingPrompts = collectSiblingChapterPrompts(enrollmentId, chapterId, chapterNumber, lessonNumber)

        // 2. Check shared Neon lesson_cache with full 8-part v3 key
        val cachedElement = transaction {
            LessonCacheTable.selectAll()
                .where {
                    (LessonCacheTable.cacheSchemaVersion eq CACHE_SCHEMA_VERSION) and
                        (LessonCacheTable.languageCode eq languageCode) and
                        (LessonCacheTable.difficultyTier eq difficultyTier) and
                        (LessonCacheTable.cefrBand eq cefrLevel) and
                        (LessonCacheTable.chapterNumber eq chapterNumber) and
                        (LessonCacheTable.chapterType eq chapterType) and
                        (LessonCacheTable.lessonNumber eq lessonNumber) and
                        (LessonCacheTable.lessonArchetype eq lessonArchetype)
                }
                .singleOrNull()
                ?.get(LessonCacheTable.exercisesJson)
        }
        if (cachedElement != null) {
            val parsed = runCatching {
                json.decodeFromJsonElement(GeneratedLessonPayload.serializer(), cachedElement)
            }.getOrNull()
            if (
                parsed != null &&
                parsed.schemaVersion >= CACHE_SCHEMA_VERSION &&
                parsed.exercises.isNotEmpty() &&
                parsed.exercises.any { it.questionGuide != null } &&
                computePromptOverlapRatio(extractPromptsForDedup(parsed.exercises), siblingPrompts) <= MAX_SIBLING_OVERLAP
            ) {
                saveLessonAndGuidebook(lessonId, chapterId, cachedElement, parsed.guidebook)
                return parsed
            }
        }

        // 3. Generate via Google Gemini API with deduplication guard + up to 2 corrective retries.
        //    NEVER silently return a single-lesson fallback template across lessons!
        if (envConfig.geminiApiKey.isBlank()) {
            throw LessonGenerationException(
                message = "AI curriculum generator is not configured on the server (missing GEMINI_API_KEY).",
                code = "GEMINI_UNCONFIGURED",
                httpStatusCode = 503,
            )
        }

        val generated = generateUniqueLessonWithRetry(
            languageCode = languageCode,
            languageName = languageName,
            difficultyTier = difficultyTier,
            chapterNumber = chapterNumber,
            chapterTitle = resolvedTitle,
            chapterType = chapterType,
            cefrLevel = cefrLevel,
            wordCountRange = wordCountRange,
            lessonNumber = lessonNumber,
            lessonTitle = lessonTitle,
            lessonArchetype = lessonArchetype,
            microTopic = microTopic,
            targetWords = targetWords,
            introducedVocab = introducedVocab,
            siblingPrompts = siblingPrompts,
        )

        val element: JsonElement = json.encodeToJsonElement(GeneratedLessonPayload.serializer(), generated)

        transaction {
            LessonCacheTable.insertIgnore {
                it[LessonCacheTable.cacheSchemaVersion] = CACHE_SCHEMA_VERSION
                it[LessonCacheTable.languageCode] = languageCode
                it[LessonCacheTable.difficultyTier] = difficultyTier
                it[LessonCacheTable.cefrBand] = cefrLevel
                it[LessonCacheTable.chapterNumber] = chapterNumber
                it[LessonCacheTable.chapterType] = chapterType
                it[LessonCacheTable.lessonNumber] = lessonNumber
                it[LessonCacheTable.lessonArchetype] = lessonArchetype
                it[LessonCacheTable.exercisesJson] = element
            }
        }
        saveLessonAndGuidebook(lessonId, chapterId, element, generated.guidebook)
        return generated
    }

    private fun collectSiblingChapterPrompts(
        enrollmentId: UUID,
        chapterId: UUID,
        chapterNumber: Int,
        currentLessonNumber: Int,
    ): Set<String> {
        val prevChapterId = if (chapterNumber > 1) {
            transaction {
                ChaptersTable.selectAll()
                    .where {
                        (ChaptersTable.enrollmentId eq enrollmentId) and
                            (ChaptersTable.chapterNumber eq (chapterNumber - 1))
                    }
                    .singleOrNull()
                    ?.get(ChaptersTable.id)?.value
            }
        } else null

        val siblingJsonElems = transaction {
            val sameChapter = LessonsTable.selectAll()
                .where {
                    (LessonsTable.chapterId eq chapterId) and
                        (LessonsTable.cacheSchemaVersion eq CACHE_SCHEMA_VERSION)
                }
                .filter { it[LessonsTable.lessonNumber] != currentLessonNumber }
                .mapNotNull { it[LessonsTable.exercisesJson] }

            val prevChapter = if (prevChapterId != null) {
                LessonsTable.selectAll()
                    .where {
                        (LessonsTable.chapterId eq prevChapterId) and
                            (LessonsTable.cacheSchemaVersion eq CACHE_SCHEMA_VERSION)
                    }
                    .mapNotNull { it[LessonsTable.exercisesJson] }
            } else emptyList()

            sameChapter + prevChapter
        }
        val prompts = mutableSetOf<String>()
        siblingJsonElems.forEach { elem ->
            val payload = runCatching {
                json.decodeFromJsonElement(GeneratedLessonPayload.serializer(), elem)
            }.getOrNull() ?: return@forEach
            prompts.addAll(extractPromptsForDedup(payload.exercises))
        }
        return prompts
    }

    private suspend fun generateUniqueLessonWithRetry(
        languageCode: String,
        languageName: String,
        difficultyTier: String,
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        cefrLevel: String,
        wordCountRange: String,
        lessonNumber: Int,
        lessonTitle: String,
        lessonArchetype: String,
        microTopic: String,
        targetWords: List<String>,
        introducedVocab: List<String>,
        siblingPrompts: Set<String>,
    ): GeneratedLessonPayload {
        var correctiveFeedback: String? = null
        var lastFailureReason = "Gemini returned invalid or duplicate lesson content."
        val accumulatedForbidden = siblingPrompts.toMutableSet()

        for (attempt in 1..3) {
            val filteredTargetWords = targetWords.filter { w ->
                val normW = normalizePromptForDedup(w)
                normW.isNotBlank() && normW !in accumulatedForbidden
            }
            val payload = callGeminiForLesson(
                languageCode = languageCode,
                languageName = languageName,
                difficultyTier = difficultyTier,
                chapterNumber = chapterNumber,
                chapterTitle = chapterTitle,
                chapterType = chapterType,
                cefrLevel = cefrLevel,
                wordCountRange = wordCountRange,
                lessonNumber = lessonNumber,
                lessonTitle = lessonTitle,
                lessonArchetype = lessonArchetype,
                microTopic = microTopic,
                targetWords = filteredTargetWords,
                introducedVocab = introducedVocab,
                siblingPrompts = accumulatedForbidden,
                correctiveFeedback = correctiveFeedback,
            )

            if (payload == null || payload.exercises.size < 6) {
                lastFailureReason = "Gemini returned incomplete or malformed JSON on attempt $attempt."
                correctiveFeedback = "Your previous response did not parse cleanly or had fewer than 6 exercises. Return STRICT valid JSON with 6-7 distinct exercises."
                continue
            }

            val practicePrompts = payload.exercises
                .filter { ex ->
                    val canon = ExerciseValidator.canonicalType(ex.type)
                    canon !in setOf("NEW_WORD_INTRO", "MICRO_GRAMMAR_TIP", "MATCH_PAIRS")
                }
                .map { ex ->
                    val canon = ExerciseValidator.canonicalType(ex.type)
                    val normP = normalizePromptForDedup(ex.resolvedPrompt())
                    "$canon|${ex.direction}|$normP"
                }
                .filter { !it.endsWith("|") }
            val internalDupCount = practicePrompts.size - practicePrompts.toSet().size
            val candidatePrompts = extractPromptsForDedup(payload.exercises)
            val overlap = computePromptOverlapRatio(candidatePrompts, siblingPrompts)

            if (internalDupCount > 0) {
                lastFailureReason = "Generated lesson contained $internalDupCount repeated practice prompt(s) inside itself."
                correctiveFeedback = "Your previous response repeated identical practice prompts inside the same lesson. Make every practice exercise prompt unique."
                continue
            }

            if (overlap > MAX_SIBLING_OVERLAP) {
                val colliding = candidatePrompts.filter { it in siblingPrompts }.distinct().take(8)
                accumulatedForbidden.addAll(colliding)
                lastFailureReason = "Generated lesson overlapped ${(overlap * 100).toInt()}% with earlier lessons in Chapter $chapterNumber."
                correctiveFeedback = "CRITICAL: These prompts already appeared in earlier lessons: [${colliding.joinToString(" | ")}]. Replace ALL of them with brand-new sentences focused strictly on \"$microTopic\"."
                logger.warn("Attempt {} rejected by Deduplication Guard ({}% overlap) for L{}/Ch{} (colliding={})", attempt, (overlap * 100).toInt(), lessonNumber, chapterNumber, colliding)
                continue
            }

            val normalizedExercises = payload.exercises.mapIndexed { idx, ex ->
                val norm = ExerciseValidator.normalizeExerciseFields(ex, languageCode)
                val cleanGuide = sanitizeQuestionGuide(norm.questionGuide, norm.resolvedExpectedAnswer(), idx, languageName)
                norm.copy(
                    id = norm.id.ifBlank { "ex_${idx + 1}" },
                    questionGuide = cleanGuide,
                )
            }
            val normalizedPayload = payload.copy(
                schemaVersion = CACHE_SCHEMA_VERSION,
                exercises = normalizedExercises,
            )
            val validation = ExerciseValidator.validateLesson(normalizedPayload, languageCode)
            if (!validation.isValid) {
                lastFailureReason = validation.errors.firstOrNull() ?: "Exercise validation failed."
                correctiveFeedback = "CRITICAL VALIDATION ERRORS TO FIX: ${validation.errors.take(4).joinToString(" | ")}"
                logger.warn("Attempt {} failed ExerciseValidator for L{}/Ch{} ({}): {}", attempt, lessonNumber, chapterNumber, languageCode, lastFailureReason)
                continue
            }

            return normalizedPayload
        }

        throw LessonGenerationException(
            message = "Could not generate a unique lesson ($lastFailureReason). Please tap Retry.",
            code = "LESSON_GENERATION_INVALID",
            httpStatusCode = 502,
        )
    }

    suspend fun explainMistake(
        languageName: String,
        promptText: String,
        userAnswer: String,
        correctAnswer: String,
        grammarNote: String?,
    ): String {
        if (envConfig.geminiApiKey.isBlank()) {
            return grammarNote?.takeIf { it.isNotBlank() }
                ?: "The expected answer is \"$correctAnswer\". Compare word order, verb form, and particles with your response \"$userAnswer\"."
        }

        val prompt = """
            You are an encouraging $languageName language tutor on OpenWord.
            The learner answered a prompt incorrectly:
            - Prompt: $promptText
            - Learner's answer: $userAnswer
            - Correct answer: $correctAnswer
            - Hint: ${grammarNote ?: "None"}

            Return JSON: {"explanation": "2 concise, friendly sentences explaining WHY the correct answer works (grammar rule, word order, or nuance)."}
        """.trimIndent()

        val raw = callGeminiRawJson(prompt)
        if (raw != null) {
            val map = runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
            val text = map?.get("explanation")?.trim()
            if (!text.isNullOrBlank()) return text
        }

        return grammarNote?.takeIf { it.isNotBlank() }
            ?: "Notice how \"$correctAnswer\" fits the $languageName structure here—review the tense/word order vs. \"$userAnswer\"."
    }

    suspend fun generateChapterTitlesForExtension(
        languageName: String,
        difficulty: String,
        startChapter: Int,
        endChapter: Int,
        recentTopics: List<String>,
    ): List<ChapterBlueprint> {
        val base = CurriculumPlannerService.buildChapterBlueprints(languageName, difficulty, startChapter, endChapter)
        if (envConfig.geminiApiKey.isBlank()) return base

        val prompt = """
            Generate 100 advanced escalating chapter themes for a $languageName learner who completed Level ${startChapter - 1} at "$difficulty" tier.
            Recent topics: ${recentTopics.takeLast(8).joinToString("; ")}.
            Every 6th chapter (chapterNumber % 6 == 0) MUST have chapterType="grammar" and focus on advanced syntax/grammar; others have chapterType="standard".
            Return JSON: {"items": [{"chapterNumber": $startChapter, "title": "...", "description": "..."}, ...]} for all chapters $startChapter..$endChapter.
            Keep titles under 55 chars and descriptions under 110 chars.
        """.trimIndent()

        val raw = callGeminiRawJson(prompt) ?: return base
        @Serializable
        data class AiChapterItem(val chapterNumber: Int, val title: String, val description: String)
        @Serializable
        data class AiChapterList(val items: List<AiChapterItem> = emptyList())

        val parsed = runCatching { json.decodeFromString<AiChapterList>(raw) }.getOrNull() ?: return base
        if (parsed.items.isEmpty()) return base

        val byNum = parsed.items.associateBy { it.chapterNumber }
        return base.map { bp ->
            val ai = byNum[bp.chapterNumber]
            if (ai != null && ai.title.isNotBlank()) {
                bp.copy(
                    title = ai.title.take(80),
                    description = ai.description.ifBlank { bp.description }.take(160),
                )
            } else {
                bp
            }
        }
    }

    private suspend fun callGeminiForLesson(
        languageCode: String,
        languageName: String,
        difficultyTier: String,
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        cefrLevel: String,
        wordCountRange: String,
        lessonNumber: Int,
        lessonTitle: String,
        lessonArchetype: String,
        microTopic: String,
        targetWords: List<String>,
        introducedVocab: List<String>,
        siblingPrompts: Set<String>,
        correctiveFeedback: String?,
    ): GeneratedLessonPayload? {
        if (envConfig.geminiApiKey.isBlank()) return null

        val translitRule = when (languageCode) {
            "ja" -> "ALWAYS include Hiragana/Romaji in promptTransliteration, token transliteration, and newWordTransliteration for Japanese."
            "zh" -> "ALWAYS include Pinyin with tone marks in promptTransliteration, token transliteration, and newWordTransliteration for Mandarin."
            "ko" -> "ALWAYS include Revised Romanization in promptTransliteration, token transliteration, and newWordTransliteration for Korean."
            "ur" -> "ALWAYS include Latin Romanization in promptTransliteration, token transliteration, and newWordTransliteration for Urdu, and use authentic Urdu Nastaliq/Arabic script whenever showing Urdu."
            else -> "Set promptTransliteration to null unless helpful."
        }

        val directionRule = when {
            languageCode == "en" -> """
                DIRECTION RULE (English Course):
                - Set direction="TARGET_MONO", promptLanguage="en", answerLanguage="en".
                - Test English synonyms, natural replies, reading/listening comprehension, or idiom/sentence completion so promptText and expectedAnswer are NEVER the same identical string.
            """.trimIndent()
            cefrLevel in setOf("Pre-A1", "A1") -> """
                BIDIRECTIONAL TRANSLATION RULE ($languageName <-> English, Pre-A1/A1):
                - Mix BOTH directions in every lesson (~60% TARGET_TO_ENGLISH + ~40% ENGLISH_TO_TARGET).
                - TARGET_TO_ENGLISH: promptLanguage="$languageCode", answerLanguage="en", promptText is in $languageName, expectedAnswer MUST be strictly in English, promptInstruction="Translate this $languageName phrase into English".
                - ENGLISH_TO_TARGET: promptLanguage="en", answerLanguage="$languageCode", promptText is in English, expectedAnswer MUST be strictly in $languageName, promptInstruction="Translate this English phrase into $languageName".
                - NEVER expect promptText itself as expectedAnswer, and NEVER use standalone identical cognates (like "name"->"Name" or "hotel"->"Hotel"); wrap cognates inside 2+ word phrases (e.g. "My name" -> "Mein Name").
            """.trimIndent()
            else -> """
                BIDIRECTIONAL TRANSLATION RULE ($languageName <-> English, $cefrLevel):
                - Balance 50% TARGET_TO_ENGLISH (promptLanguage="$languageCode", answerLanguage="en") and 50% ENGLISH_TO_TARGET (promptLanguage="en", answerLanguage="$languageCode").
                - Include FREE_TYPE_TRANSLATE in BOTH directions alongside WORD_BANK_TRANSLATE, FILL_IN_THE_BLANK, LISTENING_TYPE, and SPOT_THE_MISTAKE (A2+).
                - expectedAnswer & acceptedAnswers (2-5 natural variants) MUST strictly be in answerLanguage!
            """.trimIndent()
        }

        val grammarRule = if (chapterType == "grammar") {
            "This is a dedicated 6th-level GRAMMAR MASTERY chapter. At least 4 exercises MUST be FILL_IN_THE_BLANK, WORD_BANK_TRANSLATE, or SPOT_THE_MISTAKE (A2+) focusing on verb conjugation, syntax, particles/cases, or tense accuracy, opened by a MICRO_GRAMMAR_TIP."
        } else {
            "This is a STANDARD chapter focusing on practical vocabulary, conversation, reading, and listening, WITH a concise MICRO_GRAMMAR_TIP card right before phrase building."
        }

        val archetypeInstruction = when (lessonArchetype) {
            CurriculumPlannerService.Archetype.VOCAB_INTRO ->
                "Archetype VOCAB_INTRO: Open with 2 NEW_WORD_INTRO cards introducing NEW target words for '$microTopic', followed by a MICRO_GRAMMAR_TIP, MATCH_PAIRS, bidirectional WORD_BANK_TRANSLATE, LISTENING_WORD_BANK, and a short comprehension check."
            CurriculumPlannerService.Archetype.WORD_BUILDER ->
                "Archetype WORD_BUILDER: Open with a concise MICRO_GRAMMAR_TIP, then focus on 3-4 WORD_BANK_TRANSLATE (both TARGET_TO_ENGLISH and ENGLISH_TO_TARGET), MATCH_PAIRS, and 1 MULTIPLE_CHOICE_CONTEXT."
            CurriculumPlannerService.Archetype.MICRO_GRAMMAR,
            CurriculumPlannerService.Archetype.GRAMMAR_RULE_INTRO,
            CurriculumPlannerService.Archetype.EXPANDED_RULES ->
                "Archetype $lessonArchetype: Open with a clear MICRO_GRAMMAR_TIP, then 3 FILL_IN_THE_BLANK drills, 2 WORD_BANK_TRANSLATE drills, and 1 MULTIPLE_CHOICE_CONTEXT testing pattern accuracy."
            CurriculumPlannerService.Archetype.LISTENING_LAB,
            CurriculumPlannerService.Archetype.LISTENING_DRILL,
            CurriculumPlannerService.Archetype.LISTENING_GRAMMAR,
            CurriculumPlannerService.Archetype.SPOKEN_SYNTAX_LAB ->
                "Archetype $lessonArchetype: Audio-first recognition! Include LISTENING_WORD_BANK, LISTENING_TYPE (using ttsText), LISTENING_COMPREHENSION (2-3 sentence spoken ttsText + 4 options), and 1 SPEAKING_PRACTICE."
            CurriculumPlannerService.Archetype.READING_CORNER,
            CurriculumPlannerService.Archetype.READING_GRAMMAR,
            CurriculumPlannerService.Archetype.APPLIED_READING ->
                "Archetype $lessonArchetype: Feature at least 1 dedicated READING_PASSAGE (authentic note, chat, menu, sign, or email scaled to $cefrLevel with passageTitle, passageGenre, passageText, passageGloss, and comprehension options), plus bidirectional translation drills."
            CurriculumPlannerService.Archetype.READING_LISTENING_MIX ->
                "Archetype READING_LISTENING_MIX: Combine 1 READING_PASSAGE + 1 LISTENING_COMPREHENSION + 1 LISTENING_WORD_BANK + 2 bidirectional translation drills around '$microTopic'."
            CurriculumPlannerService.Archetype.CONVERSATION_PRACTICE,
            CurriculumPlannerService.Archetype.CONVERSATION_DRILL,
            CurriculumPlannerService.Archetype.SCENARIO_PRACTICE ->
                "Archetype $lessonArchetype: Focus on realistic situational replies using a 4-turn DIALOGUE_STORY, 1 SPEAKING_PRACTICE, 1 MULTIPLE_CHOICE_CONTEXT, and bidirectional WORD_BANK_TRANSLATE."
            CurriculumPlannerService.Archetype.BIDIRECTIONAL_DRILL ->
                "Archetype BIDIRECTIONAL_DRILL: Strictly alternate TARGET_TO_ENGLISH and ENGLISH_TO_TARGET across WORD_BANK_TRANSLATE, FREE_TYPE_TRANSLATE, FILL_IN_THE_BLANK, and MATCH_PAIRS."
            CurriculumPlannerService.Archetype.SPEAKING_STUDIO ->
                "Archetype SPEAKING_STUDIO: Emphasize pronunciation with 2 SPEAKING_PRACTICE items, 1 LISTENING_WORD_BANK, 1 LISTENING_TYPE, and 2 phrase drills."
            CurriculumPlannerService.Archetype.GRAMMAR_IN_CONTEXT,
            CurriculumPlannerService.Archetype.CONJUGATION_DRILL,
            CurriculumPlannerService.Archetype.CLOZE_BUILDER,
            CurriculumPlannerService.Archetype.SYNTAX_TRANSFORMS,
            CurriculumPlannerService.Archetype.GRAMMAR_BUILDER ->
                "Archetype $lessonArchetype: Open with MICRO_GRAMMAR_TIP, then include 3 FILL_IN_THE_BLANK, ${if (cefrLevel in setOf("Pre-A1", "A1")) "2 WORD_BANK_TRANSLATE" else "1 SPOT_THE_MISTAKE + 1 WORD_BANK_TRANSLATE"}, and 1 FREE_TYPE_TRANSLATE."
            CurriculumPlannerService.Archetype.SPOT_THE_MISTAKE ->
                "Archetype SPOT_THE_MISTAKE: Include at least 2 SPOT_THE_MISTAKE exercises (with mistakeSentenceTokens marking exactly 1 wrong token), 2 FILL_IN_THE_BLANK, and 2 FREE_TYPE_TRANSLATE."
            CurriculumPlannerService.Archetype.DIALOGUE_STORY,
            CurriculumPlannerService.Archetype.STORY_DIALOGUE ->
                "Archetype DIALOGUE_STORY: Center on a 4-6 turn DIALOGUE_STORY (natural character A/B conversation with per-turn promptGloss + comprehension options), plus LISTENING_COMPREHENSION and follow-up drills."
            CurriculumPlannerService.Archetype.SECTION_REVIEW,
            CurriculumPlannerService.Archetype.SPEED_REVIEW ->
                "Archetype $lessonArchetype: Rapid recall mixing MATCH_PAIRS, MULTIPLE_CHOICE_CONTEXT, bidirectional WORD_BANK_TRANSLATE, FILL_IN_THE_BLANK, and FREE_TYPE_TRANSLATE across '$microTopic' with zero intro fluff."
            CurriculumPlannerService.Archetype.CHAPTER_CHECKPOINT ->
                "Archetype CHAPTER_CHECKPOINT (Lesson 15): Capstone mix with READING_PASSAGE or DIALOGUE_STORY, LISTENING_COMPREHENSION, FILL_IN_THE_BLANK, and FREE_TYPE_TRANSLATE (both directions)."
            else ->
                "Archetype $lessonArchetype: Rotate MULTIPLE_CHOICE_CONTEXT, bidirectional WORD_BANK_TRANSLATE, MATCH_PAIRS, LISTENING_WORD_BANK, FILL_IN_THE_BLANK, and SPEAKING_PRACTICE."
        }

        val vocabListSnippet = if (introducedVocab.isEmpty()) {
            "None yet — introduce only the target words assigned to this lesson cleanly."
        } else {
            introducedVocab.takeLast(80).joinToString(", ")
        }

        val assignedWordsSnippet = if (targetWords.isEmpty()) {
            "Choose 3-5 fresh words specifically matching '$microTopic' ($cefrLevel) that do NOT duplicate sibling lessons."
        } else {
            targetWords.joinToString(", ")
        }

        val forbiddenSnippet = if (siblingPrompts.isEmpty()) {
            "None yet."
        } else {
            siblingPrompts.take(120).joinToString(" | ")
        }

        val beginnerArcRule = if (cefrLevel == "Pre-A1" || difficultyTier == "beginner") {
            """
            CEFR SCALING & ZERO-ASSUMPTION SCAFFOLDING ($cefrLevel, target length: $wordCountRange):
            Previously taught words: [$vocabListSnippet].
            1) Introduce ONLY 2-4 words specific to "$microTopic" before asking the learner to build phrases.
            2) Keep sentence complexity strictly within "$wordCountRange" for $cefrLevel!
            3) Insert a concise 'micro_grammar_tip' card before multi-word sentence construction.
            """.trimIndent()
        } else {
            """
            CEFR SCALING ($cefrLevel, target length: $wordCountRange):
            Previously taught context: [$vocabListSnippet]. Keep phrasing natural and calibrated to $cefrLevel ($wordCountRange).
            """.trimIndent()
        }

        val wordBreakdownRule = if (languageCode == "en") {
            """
            INTERACTIVE GLOSS RULE (English Course):
            - Populate "promptGloss": {"sentence": "...", "sentenceLanguage": "en", "glossLanguage": "en", "tokens": [...], "phraseGroups": [...]}.
            - Each token needs {"index": 0, "word": "...", "meaning": "concise 1-3 word learner definition/synonym", "partOfSpeech": "noun|verb|...", "phraseGroupId": null or "p1"}.
            - For 2-3 word idioms/phrasal verbs ("wake up", "give up"), add a phraseGroup with combinedMeaning & optional literalNote.
            """.trimIndent()
        } else {
            """
            BIDIRECTIONAL WORD & PHRASE GLOSS RULE (CRITICAL):
            - Populate "promptGloss" ONLY (do NOT duplicate it into wordBreakdown/phraseGroups):
              - If promptText is in $languageName: EVERY token's meaning and phraseGroup combinedMeaning MUST be in English (+ transliteration for ja/zh/ko/ur).
              - If promptText is in English (ENGLISH_TO_TARGET): EVERY English token's meaning and phraseGroup combinedMeaning MUST be its $languageName translation!
            - ANTI-SENTENCE-DUMP RULE: On sentences with 4+ words, NEVER put the full sentence translation as a single word's "meaning"! Each word token gets ONLY its own word-level meaning. Use "phraseGroups" (2-4 grouped tokenIndices with shared phraseGroupId like "p1") whenever 2-4 words form an idiom or multi-word unit.
            """.trimIndent()
        }

        val retryBanner = if (!correctiveFeedback.isNullOrBlank()) {
            "\nCORRECTION REQUIRED FROM PREVIOUS ATTEMPT:\n$correctiveFeedback\n"
        } else {
            ""
        }

        val prompt = """
            Create an interactive Duolingo-style language lesson in strict JSON for OpenWord.
            Target Language: $languageName (code=$languageCode)
            Difficulty Tier: $difficultyTier | CEFR Band: $cefrLevel | Sentence Length: $wordCountRange
            Level/Chapter: $chapterNumber — "$chapterTitle" ($chapterType)
            Lesson $lessonNumber/15 — Title: "$lessonTitle" | Archetype: $lessonArchetype
            Assigned Micro-Topic: "$microTopic"
            Assigned Target Words for THIS Lesson ONLY: [$assignedWordsSnippet]

            STRICT DEDUPLICATION RULE:
            - ALREADY USED PROMPTS IN EARLIER LESSONS OF THIS CHAPTER (DO NOT REPEAT OR CLOSELY PARAPHRASE ANY OF THESE): [$forbiddenSnippet]
            - Every exercise in this lesson must have a unique prompt and test "$microTopic".
            $retryBanner
            $directionRule
            $archetypeInstruction
            $beginnerArcRule
            $grammarRule
            $translitRule
            $wordBreakdownRule

            CRITICAL NON-SPOILER GUIDE RULE:
            - EVERY exercise MUST carry a unique "questionGuide": {"title": "...", "hint": "...", "patternExample": "...", "keyRule": "..."}.
            - NEVER include the exact target answer ("expectedAnswer") or verbatim solution inside questionGuide.hint, title, or patternExample!

            Return ONLY compact valid JSON matching this structure (OMIT unused fields instead of outputting null):
            {
              "schemaVersion": $CACHE_SCHEMA_VERSION,
              "guidebook": {
                "summary": "2-sentence summary of what this level teaches.",
                "rules": [
                  {
                    "title": "Rule Name",
                    "explanation": "1-sentence explanation.",
                    "exampleTarget": "Phrase in $languageName",
                    "exampleEnglish": "English meaning"
                  }
                ]
              },
              "exercises": [
                {
                  "id": "ex1",
                  "type": "NEW_WORD_INTRO | MICRO_GRAMMAR_TIP | WORD_BANK_TRANSLATE | FREE_TYPE_TRANSLATE | MULTIPLE_CHOICE_CONTEXT | MATCH_PAIRS | FILL_IN_THE_BLANK | LISTENING_WORD_BANK | LISTENING_TYPE | LISTENING_COMPREHENSION | READING_PASSAGE | DIALOGUE_STORY | SPEAKING_PRACTICE | SPOT_THE_MISTAKE",
                  "promptLanguage": "$languageCode or en",
                  "answerLanguage": "en or $languageCode",
                  "direction": "TARGET_TO_ENGLISH | ENGLISH_TO_TARGET | TARGET_MONO",
                  "promptInstruction": "Clear UI instruction matching direction",
                  "promptText": "Exact question or target sentence",
                  "expectedAnswer": "Exact canonical answer strictly in answerLanguage (or 'continue' for intro/tip, 'matched' for MATCH_PAIRS)",
                  "acceptedAnswers": ["canonical", "valid synonym or alternate phrasing"],
                  "ttsText": "Spoken $languageName phrase (required for LISTENING_*, NEW_WORD_INTRO, SPEAKING_PRACTICE)",
                  "options": ["opt1", "opt2", "opt3", "opt4"],
                  "wordBank": ["word1", "word2", "distractor"],
                  "pairs": [{"id": "p1", "left": "target", "right": "english"}],
                  "passageTitle": "Only for READING_PASSAGE",
                  "passageGenre": "note | chat | menu | sign | email",
                  "passageText": "Only for READING_PASSAGE",
                  "passageGloss": {"sentence": "...", "sentenceLanguage": "$languageCode", "glossLanguage": "en", "tokens": [...], "phraseGroups": [...]},
                  "dialogue": [{"speaker": "A", "targetLine": "...", "englishLine": "...", "promptGloss": {"sentence": "...", "sentenceLanguage": "$languageCode", "glossLanguage": "en", "tokens": [...], "phraseGroups": [...]}}],
                  "mistakeSentenceTokens": [{"tokenIndex": 0, "text": "word", "isWrong": false}],
                  "grammarNote": "1-sentence tip shown on feedback",
                  "newWordTarget": "Single target word (only for NEW_WORD_INTRO)",
                  "newWordMeaning": "Clear English meaning (only for NEW_WORD_INTRO)",
                  "newWordPartOfSpeech": "noun | verb | greeting | adjective",
                  "microGrammarTitle": "Only for MICRO_GRAMMAR_TIP",
                  "microGrammarBody": "1-2 sentence rule (only for MICRO_GRAMMAR_TIP)",
                  "microGrammarExample": "Short example (only for MICRO_GRAMMAR_TIP)",
                  "promptGloss": {
                    "sentence": "Exact promptText",
                    "sentenceLanguage": "$languageCode or en",
                    "glossLanguage": "en or $languageCode",
                    "tokens": [
                      {"index": 0, "word": "token1", "meaning": "single-word meaning", "partOfSpeech": "noun", "phraseGroupId": "p1"}
                    ],
                    "phraseGroups": [
                      {"id": "p1", "tokenIndices": [0, 1], "phraseText": "token1 token2", "combinedMeaning": "idiomatic meaning", "literalNote": null}
                    ]
                  },
                  "questionGuide": {"title": "Unique tip title", "hint": "Non-spoiler clue", "patternExample": "Different example showing pattern", "keyRule": "Concise rule"},
                  "taughtWords": ["word1", "word2"]
                }
              ]
            }

            Requirements:
            - Generate 6-7 varied items in exercises (keep JSON concise and valid).
            - Omit fields that don't apply to a given exercise type.
            - For NEW_WORD_INTRO and MICRO_GRAMMAR_TIP, set expectedAnswer="continue".
            - For MATCH_PAIRS, set expectedAnswer="matched" and include 4-5 pairs.
            - For WORD_BANK_TRANSLATE and LISTENING_WORD_BANK, wordBank MUST contain every token needed to form expectedAnswer (plus 1-3 distractors).
            - For MULTIPLE_CHOICE_CONTEXT, LISTENING_COMPREHENSION, READING_PASSAGE, and SPOT_THE_MISTAKE, options MUST contain 3-4 choices including exact expectedAnswer.
        """.trimIndent()

        val raw = callGeminiRawJson(prompt = prompt, useThinking = false, temperature = 0.7) ?: return null
        val parsed = runCatching {
            json.decodeFromString(GeneratedLessonPayload.serializer(), raw)
        }.onFailure { ex ->
            logger.warn("Gemini lesson JSON failed deserialization: {}", ex.message)
        }.getOrNull() ?: return null

        if (parsed.exercises.isEmpty()) return null
        val sanitizedExercises = parsed.exercises.mapIndexed { idx, ex ->
            val norm = ExerciseValidator.normalizeExerciseFields(ex, languageCode)
            val cleanGuide = sanitizeQuestionGuide(norm.questionGuide, norm.resolvedExpectedAnswer(), idx, languageName)
            norm.copy(
                id = norm.id.ifBlank { "ex_${idx + 1}" },
                questionGuide = cleanGuide,
            )
        }
        return parsed.copy(schemaVersion = CACHE_SCHEMA_VERSION, exercises = sanitizedExercises)
    }

    private fun sanitizeQuestionGuide(
        guide: QuestionGuideDto?,
        correctAnswer: String,
        index: Int,
        languageName: String,
    ): QuestionGuideDto {
        val base = guide ?: QuestionGuideDto(
            title = "Clue #${index + 1}",
            hint = "Check word order, verb ending, and how the key vocabulary fits this $languageName context.",
            patternExample = null,
            keyRule = "Match meaning and sentence role step-by-step.",
        )
        val normAnswer = normalizeForSpoilerCheck(correctAnswer)
        if (normAnswer.length < 3 || normAnswer in setOf("matched", "continue")) {
            return base
        }

        val hintSpoiled = normalizeForSpoilerCheck(base.hint).contains(normAnswer)
        val patternSpoiled = base.patternExample?.let { normalizeForSpoilerCheck(it).contains(normAnswer) } == true
        val titleSpoiled = normalizeForSpoilerCheck(base.title).contains(normAnswer)

        return base.copy(
            title = if (titleSpoiled) "Grammar & Meaning Tip" else base.title,
            hint = if (hintSpoiled) {
                "Focus on the word order and core vocabulary pattern introduced in this lesson—avoid literal word-by-word guessing."
            } else {
                base.hint
            },
            patternExample = if (patternSpoiled) null else base.patternExample,
        )
    }

    private fun normalizeForSpoilerCheck(input: String): String {
        val nfd = Normalizer.normalize(input, Normalizer.Form.NFD)
        return nfd.replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private suspend fun callGeminiRawJson(
        prompt: String,
        useThinking: Boolean = false,
        temperature: Double = 0.65,
    ): String? {
        val configured = envConfig.geminiModel.trim()
        val candidateModels = buildList {
            if (configured.isNotBlank() && configured != "gemini-2.5-flash") {
                add(configured)
            }
            add("gemini-3.5-flash-lite")
            add("gemini-3.1-flash-lite")
            add("gemini-3.1-flash-lite-preview")
            add("gemini-flash-lite-latest")
            add("gemini-3.7-flash")
            add("gemini-3.5-flash")
            add("gemini-flash-latest")
            add("gemini-3.6-flash")
            if (configured == "gemini-2.5-flash") {
                add(configured)
            }
        }.distinct()

        var lastRateLimit: GeminiRateLimitException? = null

        for (model in candidateModels) {
            val isLite = model.contains("lite", ignoreCase = true)
            val genConfig = GeminiGenerationConfig(
                temperature = temperature,
                thinkingConfig = when {
                    useThinking && !isLite -> GeminiThinkingConfig(thinkingBudget = 1024)
                    !useThinking && !isLite -> GeminiThinkingConfig(thinkingBudget = 0)
                    else -> null
                },
            )
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            try {
                var response = client.post(url) {
                    header("x-goog-api-key", envConfig.geminiApiKey)
                    contentType(ContentType.Application.Json)
                    setBody(
                        GeminiRequest(
                            contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                            generationConfig = genConfig,
                        ),
                    )
                }
                // Graceful fallback if the configured Gemini model doesn't support thinkingConfig
                if (genConfig.thinkingConfig != null && response.status.value == 400) {
                    val errPreview = runCatching { response.bodyAsText() }.getOrDefault("")
                    logger.info("Model {} returned 400 with thinkingConfig ({}); retrying without thinkingConfig.", model, errPreview.take(120))
                    response = client.post(url) {
                        header("x-goog-api-key", envConfig.geminiApiKey)
                        contentType(ContentType.Application.Json)
                        setBody(
                            GeminiRequest(
                                contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                                generationConfig = genConfig.copy(thinkingConfig = null),
                            ),
                        )
                    }
                }

                if (response.status.value == 404 || response.status.value == 503) {
                    val errPreview = runCatching { response.bodyAsText() }.getOrDefault("")
                    logger.warn("Gemini model {} returned HTTP {}; trying fallback model. Detail: {}", model, response.status.value, errPreview.take(160))
                    if (response.status.value == 503) delay(1200L)
                    continue
                }

                if (response.status.value == 429) {
                    val bodyPreview = runCatching { response.bodyAsText() }.getOrDefault("")
                    val retryAfter = response.headers["Retry-After"]?.toLongOrNull()
                        ?: Regex("retry.*?(\\d+)", RegexOption.IGNORE_CASE).find(bodyPreview)?.groupValues?.getOrNull(1)?.toLongOrNull()
                        ?: 60L
                    val clamped = retryAfter.coerceIn(15L, 86_400L)
                    val refillAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(clamped).toString()
                    logger.warn("Gemini model {} returned HTTP 429; trying next fallback model before enforcing cooldown.", model)
                    lastRateLimit = GeminiRateLimitException(
                        retryAfterSeconds = clamped,
                        nextRefillAt = refillAt,
                    )
                    continue
                }
                if (!response.status.isSuccess()) {
                    val errBody = runCatching { response.bodyAsText() }.getOrDefault("")
                    if (errBody.contains("RESOURCE_EXHAUSTED", ignoreCase = true)) {
                        val refillAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(60L).toString()
                        lastRateLimit = GeminiRateLimitException(retryAfterSeconds = 60L, nextRefillAt = refillAt)
                        continue
                    }
                    logger.warn("Gemini API returned HTTP {} on {}: {}", response.status, model, errBody.take(250))
                    continue
                }
                val bodyText = response.bodyAsText()
                val geminiRes = json.decodeFromString(GeminiResponse.serializer(), bodyText)
                val rawText = geminiRes.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
                    ?: continue
                return rawText
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
            } catch (ex: Throwable) {
                logger.warn("Gemini request failed on {}: {}", model, ex.message)
                continue
            }
        }
        if (lastRateLimit != null) {
            throw lastRateLimit
        }
        return null
    }

    private fun saveLessonAndGuidebook(
        lessonId: UUID,
        chapterId: UUID,
        exercisesElement: JsonElement,
        guidebook: ChapterGuidebookDto,
    ) {
        val guidebookElement = json.encodeToJsonElement(ChapterGuidebookDto.serializer(), guidebook)
        transaction {
            LessonsTable.update({ LessonsTable.id eq lessonId }) {
                it[exercisesJson] = exercisesElement
                it[cacheSchemaVersion] = CACHE_SCHEMA_VERSION
            }
            ChaptersTable.update({ ChaptersTable.id eq chapterId }) {
                it[guidebookJson] = guidebookElement
            }
        }
    }

    companion object {
        const val MAX_SIBLING_OVERLAP = 0.10

        fun normalizePromptForDedup(raw: String): String {
            val nfd = Normalizer.normalize(raw, Normalizer.Form.NFD)
            return nfd.replace(Regex("\\p{M}+"), "")
                .lowercase()
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun extractPromptsForDedup(exercises: List<ExerciseDto>): List<String> {
            return exercises
                .filter { ex ->
                    val canon = ExerciseValidator.canonicalType(ex.type)
                    val p = ex.resolvedPrompt()
                    canon != "MATCH_PAIRS" &&
                        !p.equals("Tap pairs to connect", ignoreCase = true) &&
                        !p.equals("Tap Play or Snail (0.55x) to listen", ignoreCase = true)
                }
                .map { ex ->
                    val canon = ExerciseValidator.canonicalType(ex.type)
                    val primary = when {
                        canon in setOf("LISTENING_WORD_BANK", "LISTENING_TYPE", "LISTENING_COMPREHENSION") && !ex.ttsText.isNullOrBlank() -> ex.ttsText
                        canon == "READING_PASSAGE" && !ex.passageText.isNullOrBlank() -> ex.passageText
                        else -> ex.resolvedPrompt()
                    }
                    normalizePromptForDedup(primary)
                }
                .filter { it.isNotBlank() }
        }

        fun computePromptOverlapRatio(
            candidatePrompts: List<String>,
            siblingPrompts: Set<String>,
        ): Double {
            if (candidatePrompts.isEmpty() || siblingPrompts.isEmpty()) return 0.0
            val overlapCount = candidatePrompts.count { it in siblingPrompts }
            return overlapCount.toDouble() / candidatePrompts.size.toDouble()
        }
    }
}
