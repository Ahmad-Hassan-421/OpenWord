package com.openword.backend.services

import com.openword.backend.config.EnvConfig
import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LessonCacheTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.models.ChapterGuidebookDto
import com.openword.backend.models.DialogueTurnDto
import com.openword.backend.models.ExerciseDto
import com.openword.backend.models.GeneratedLessonPayload
import com.openword.backend.models.GuidebookRuleDto
import com.openword.backend.models.MatchPairDto
import com.openword.backend.models.QuestionGuideDto
import com.openword.backend.models.WordGlossDto
import com.openword.backend.security.GeminiRateLimitException
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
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
private data class GeminiGenerationConfig(
    val temperature: Double = 0.65,
    val responseMimeType: String = "application/json",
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
    }

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 45_000
            connectTimeoutMillis = 15_000
        }
    }

    suspend fun getOrGenerateLesson(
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
        // 1. Check lesson row directly
        val existingOnLesson = transaction {
            LessonsTable.selectAll().where { LessonsTable.id eq lessonId }.singleOrNull()
                ?.get(LessonsTable.exercisesJson)
        }
        if (existingOnLesson != null) {
            val parsed = runCatching {
                json.decodeFromJsonElement(GeneratedLessonPayload.serializer(), existingOnLesson)
            }.getOrNull()
            if (parsed != null && parsed.exercises.isNotEmpty()) {
                return parsed
            }
        }

        // 2. Check shared Neon lesson_cache
        val cachedElement = transaction {
            LessonCacheTable.selectAll()
                .where {
                    (LessonCacheTable.languageCode eq languageCode) and
                        (LessonCacheTable.difficultyTier eq difficultyTier) and
                        (LessonCacheTable.chapterNumber eq chapterNumber) and
                        (LessonCacheTable.lessonNumber eq lessonNumber)
                }
                .singleOrNull()
                ?.get(LessonCacheTable.exercisesJson)
        }
        if (cachedElement != null) {
            val parsed = runCatching {
                json.decodeFromJsonElement(GeneratedLessonPayload.serializer(), cachedElement)
            }.getOrNull()
            if (parsed != null && parsed.exercises.isNotEmpty() && parsed.exercises.any { it.questionGuide != null }) {
                saveLessonAndGuidebook(lessonId, chapterId, cachedElement, parsed.guidebook)
                return parsed
            }
        }

        // 3. Generate via Google Gemini API (throws GeminiRateLimitException on 429; falls back if no API key or transient error)
        val generated = callGeminiForLesson(
            languageCode = languageCode,
            languageName = languageName,
            difficultyTier = difficultyTier,
            chapterNumber = chapterNumber,
            chapterTitle = chapterTitle,
            chapterType = chapterType,
            cefrLevel = cefrLevel,
            lessonNumber = lessonNumber,
            focusArea = focusArea,
            introducedVocab = introducedVocab,
        ) ?: buildFallbackLesson(
            languageCode = languageCode,
            languageName = languageName,
            difficultyTier = difficultyTier,
            chapterNumber = chapterNumber,
            chapterTitle = chapterTitle,
            chapterType = chapterType,
            lessonNumber = lessonNumber,
        )

        val element: JsonElement = json.encodeToJsonElement(GeneratedLessonPayload.serializer(), generated)

        transaction {
            LessonCacheTable.insertIgnore {
                it[LessonCacheTable.languageCode] = languageCode
                it[LessonCacheTable.difficultyTier] = difficultyTier
                it[LessonCacheTable.chapterNumber] = chapterNumber
                it[LessonCacheTable.chapterType] = chapterType
                it[LessonCacheTable.lessonNumber] = lessonNumber
                it[LessonCacheTable.exercisesJson] = element
            }
        }
        saveLessonAndGuidebook(lessonId, chapterId, element, generated.guidebook)
        return generated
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
        lessonNumber: Int,
        focusArea: String,
        introducedVocab: List<String> = emptyList(),
    ): GeneratedLessonPayload? {
        if (envConfig.geminiApiKey.isBlank()) return null

        val translitRule = when (languageCode) {
            "ja" -> "ALWAYS include Hiragana/Romaji in promptTransliteration and wordBreakdown[].transliteration for Japanese."
            "zh" -> "ALWAYS include Pinyin with tone marks in promptTransliteration and wordBreakdown[].transliteration for Mandarin."
            "ko" -> "ALWAYS include Revised Romanization in promptTransliteration and wordBreakdown[].transliteration for Korean."
            "ur" -> "ALWAYS include Latin Romanization in promptTransliteration and wordBreakdown[].transliteration for Urdu, and use authentic Urdu Nastaliq/Arabic script in prompt."
            else -> "Set promptTransliteration to null unless helpful."
        }

        val grammarRule = if (chapterType == "grammar") {
            "This is a dedicated 6th-level GRAMMAR MASTERY chapter. At least 4 exercises MUST be fill_in_blank or word_bank focusing on verb conjugation, syntax, particles/cases, or tense accuracy."
        } else {
            "This is a STANDARD chapter focusing on practical vocabulary, conversation, listening, and reading, WITH an inline 'micro_grammar_tip' card right before phrase building."
        }

        val checkpointRule = if (lessonNumber == 15) {
            "This is Lesson 15 (Level Checkpoint): include at least 1 'mini_dialogue' exercise with 3-4 turns in 'dialogue' plus a comprehension question."
        } else {
            ""
        }

        val vocabListSnippet = if (introducedVocab.isEmpty()) {
            "None yet — this learner is starting from zero words!"
        } else {
            introducedVocab.takeLast(80).joinToString(", ")
        }

        val beginnerArcRule = if (difficultyTier == "beginner") {
            """
            MANDATORY ZERO-ASSUMPTION BEGINNER 4-STEP ARC:
            Assume a Level 1 beginner knows ZERO words and ZERO grammar beyond previously taught words: [$vocabListSnippet].
            1) Questions 1-2 MUST use type="new_word_intro": introduce 1 foundational word per card (newWordTarget, newWordTransliteration, newWordMeaning, newWordPartOfSpeech, newWordUsageExample, newWordUsageEnglish, ttsText=newWordTarget, correctAnswer="continue").
            2) Questions 3-4 MUST be single-word recognition (multiple_choice or match_pairs) using ONLY those newly introduced words and previously taught words.
            3) Question 5 MUST be type="micro_grammar_tip": teach how to combine the words just learned (microGrammarTitle, microGrammarBody, microGrammarExample, correctAnswer="continue") before asking for phrases.
            4) Questions 6-8 MUST build gentle 2-4 word phrases strictly from [$vocabListSnippet] + this lesson's new words. NEVER include unseen words!
            """.trimIndent()
        } else {
            """
            Previously introduced vocabulary context: [$vocabListSnippet].
            Optionally open with 1 concise 'new_word_intro' or 'micro_grammar_tip' card if helpful, then mix advanced exercises.
            """.trimIndent()
        }

        val wordBreakdownRule = if (languageCode == "en") {
            "For EVERY exercise, include wordBreakdown with simple learner-friendly definitions/synonyms and partOfSpeech for key words."
        } else {
            "For EVERY exercise displaying a $languageName word/sentence, include wordBreakdown listing every word's meaning in English, transliteration (for ja/zh/ko/ur, else null), and partOfSpeech."
        }

        val prompt = """
            Create an interactive Duolingo-style language lesson in strict JSON for OpenWord.
            Target Language: $languageName (code=$languageCode)
            Difficulty Tier: $difficultyTier (CEFR: $cefrLevel)
            Level/Chapter: $chapterNumber — "$chapterTitle" ($chapterType)
            Lesson $lessonNumber/15 — Focus: $focusArea
            $beginnerArcRule
            $grammarRule
            $checkpointRule
            $translitRule
            $wordBreakdownRule

            CRITICAL NON-SPOILER GUIDE RULE:
            - EVERY exercise MUST carry a unique "questionGuide": {"title": "...", "hint": "...", "patternExample": "...", "keyRule": "..."}.
            - NEVER include the exact target answer ("correctAnswer") or verbatim solution inside questionGuide.hint, title, or patternExample! Give structural/grammatical clues instead.

            Return ONLY valid JSON matching this exact structure:
            {
              "guidebook": {
                "summary": "2-sentence summary of what this level teaches.",
                "rules": [
                  {
                    "title": "Rule or Pattern Name",
                    "explanation": "Concise 1-2 sentence explanation.",
                    "exampleTarget": "Phrase in $languageName",
                    "exampleTransliteration": "Romanization/Pinyin/Romaji or null",
                    "exampleEnglish": "English meaning"
                  }
                ]
              },
              "exercises": [
                {
                  "id": "ex1",
                  "type": "new_word_intro | micro_grammar_tip | multiple_choice | word_bank | match_pairs | fill_in_blank | listening | speaking | free_typing | mini_dialogue",
                  "instruction": "Short user instruction",
                  "prompt": "Question or target sentence",
                  "promptTransliteration": "Optional romanization or null",
                  "ttsText": "Short $languageName phrase for audio playback or null",
                  "options": ["opt1", "opt2", "opt3", "opt4"],
                  "wordBank": ["word1", "word2", "word3", "distractor"],
                  "pairs": [{"id": "p1", "left": "target", "right": "english"}],
                  "dialogue": [{"speaker": "A", "targetLine": "...", "transliteration": null, "englishLine": "..."}],
                  "correctAnswer": "Exact canonical answer string (or 'continue' for intro/tip cards, 'matched' for match_pairs)",
                  "acceptedAnswers": ["canonical", "alternative without punctuation"],
                  "grammarNote": "1-sentence tip shown on feedback",
                  "newWordTarget": "Single target word for new_word_intro else null",
                  "newWordTransliteration": "Transliteration else null",
                  "newWordMeaning": "Clear English meaning else null",
                  "newWordPartOfSpeech": "noun | verb | greeting | adjective | etc. else null",
                  "newWordUsageExample": "Short 2-4 word example else null",
                  "newWordUsageEnglish": "Translation of example else null",
                  "microGrammarTitle": "Short title for micro_grammar_tip else null",
                  "microGrammarBody": "1-2 sentence combination rule else null",
                  "microGrammarExample": "Tiny example showing pattern else null",
                  "wordBreakdown": [{"word": "hola", "transliteration": null, "meaning": "hello", "partOfSpeech": "greeting"}],
                  "questionGuide": {"title": "Unique tip title", "hint": "Non-spoiler clue for THIS question only", "patternExample": "Different example showing the grammar pattern", "keyRule": "Concise rule"},
                  "taughtWords": ["word1", "word2"]
                }
              ]
            }

            Requirements:
            - Generate 8-9 items in exercises.
            - For new_word_intro and micro_grammar_tip, set correctAnswer to "continue".
            - For match_pairs, set correctAnswer to "matched".
            - For word_bank, correctAnswer must be the space-joined words from wordBank in the right order.
            - For multiple_choice and fill_in_blank, options must contain 4 choices including exact correctAnswer.
        """.trimIndent()

        val raw = callGeminiRawJson(prompt) ?: return null
        val parsed = runCatching {
            json.decodeFromString(GeneratedLessonPayload.serializer(), raw)
        }.onFailure { ex ->
            logger.warn("Gemini lesson JSON failed validation: {}", ex.message)
        }.getOrNull() ?: return null

        if (parsed.exercises.isEmpty()) return null
        val sanitizedExercises = parsed.exercises.mapIndexed { idx, ex ->
            val cleanGuide = sanitizeQuestionGuide(ex.questionGuide, ex.correctAnswer, idx, languageName)
            ex.copy(
                id = ex.id.ifBlank { "ex_${idx + 1}" },
                acceptedAnswers = (ex.acceptedAnswers + ex.correctAnswer).distinct().filter { it.isNotBlank() },
                questionGuide = cleanGuide,
            )
        }
        return parsed.copy(exercises = sanitizedExercises)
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

    private suspend fun callGeminiRawJson(prompt: String): String? {
        val model = envConfig.geminiModel.ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${envConfig.geminiApiKey}"

        return try {
            val response = client.post(url) {
                contentType(ContentType.Application.Json)
                setBody(
                    GeminiRequest(
                        contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                    ),
                )
            }
            if (response.status.value == 429) {
                val bodyPreview = runCatching { response.bodyAsText() }.getOrDefault("")
                val retryAfter = response.headers["Retry-After"]?.toLongOrNull()
                    ?: Regex("retry.*?(\\d+)", RegexOption.IGNORE_CASE).find(bodyPreview)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    ?: 60L
                val clamped = retryAfter.coerceIn(15L, 86_400L)
                val refillAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(clamped).toString()
                throw GeminiRateLimitException(
                    retryAfterSeconds = clamped,
                    nextRefillAt = refillAt,
                )
            }
            if (!response.status.isSuccess()) {
                val errBody = runCatching { response.bodyAsText() }.getOrDefault("")
                if (errBody.contains("RESOURCE_EXHAUSTED", ignoreCase = true)) {
                    val refillAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(60L).toString()
                    throw GeminiRateLimitException(retryAfterSeconds = 60L, nextRefillAt = refillAt)
                }
                logger.warn("Gemini API returned HTTP {}: {}", response.status, errBody.take(250))
                return null
            }
            val bodyText = response.bodyAsText()
            val geminiRes = json.decodeFromString(GeminiResponse.serializer(), bodyText)
            val rawText = geminiRes.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
                ?: return null
            rawText
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } catch (rateEx: GeminiRateLimitException) {
            throw rateEx
        } catch (ex: Throwable) {
            logger.warn("Gemini request failed: {}", ex.message)
            null
        }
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
            }
            ChaptersTable.update({ ChaptersTable.id eq chapterId }) {
                it[guidebookJson] = guidebookElement
            }
        }
    }

    private fun buildFallbackLesson(
        languageCode: String,
        languageName: String,
        difficultyTier: String,
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        lessonNumber: Int,
    ): GeneratedLessonPayload {
        data class SamplePhrase(val target: String, val translit: String?, val english: String)

        val samples = when (languageCode) {
            "es" -> listOf(
                SamplePhrase("Buenos días", null, "Good morning"),
                SamplePhrase("agua", null, "water"),
                SamplePhrase("Quiero agua, por favor.", null, "I want water, please."),
                SamplePhrase("Muchas gracias.", null, "Thank you very much."),
            )
            "fr" -> listOf(
                SamplePhrase("Bonjour", null, "Hello"),
                SamplePhrase("eau", null, "water"),
                SamplePhrase("Je voudrais de l'eau.", null, "I would like water."),
                SamplePhrase("Merci beaucoup.", null, "Thank you very much."),
            )
            "ja" -> listOf(
                SamplePhrase("おはようございます", "Ohayō gozaimasu", "Good morning"),
                SamplePhrase("水", "Mizu", "water"),
                SamplePhrase("水をください。", "Mizu o kudasai.", "Water, please."),
                SamplePhrase("ありがとうございます。", "Arigatō gozaimasu.", "Thank you very much."),
            )
            "de" -> listOf(
                SamplePhrase("Guten Morgen", null, "Good morning"),
                SamplePhrase("Wasser", null, "water"),
                SamplePhrase("Ich möchte Wasser, bitte.", null, "I would like water, please."),
                SamplePhrase("Vielen Dank.", null, "Thank you very much."),
            )
            "ko" -> listOf(
                SamplePhrase("안녕하세요", "Annyeonghaseyo", "Hello"),
                SamplePhrase("물", "Mul", "water"),
                SamplePhrase("물 주세요.", "Mul juseyo.", "Water, please."),
                SamplePhrase("감사합니다.", "Gamsahamnida.", "Thank you."),
            )
            "it" -> listOf(
                SamplePhrase("Buongiorno", null, "Good morning"),
                SamplePhrase("acqua", null, "water"),
                SamplePhrase("Vorrei dell'acqua.", null, "I would like some water."),
                SamplePhrase("Grazie mille.", null, "Thank you very much."),
            )
            "zh" -> listOf(
                SamplePhrase("你好", "Nǐ hǎo", "Hello"),
                SamplePhrase("水", "Shuǐ", "water"),
                SamplePhrase("请给我水。", "Qǐng gěi wǒ shuǐ.", "Please give me water."),
                SamplePhrase("非常感谢。", "Fēicháng gǎnxiè.", "Thank you very much."),
            )
            "pt" -> listOf(
                SamplePhrase("Bom dia", null, "Good morning"),
                SamplePhrase("água", null, "water"),
                SamplePhrase("Quero água, por favor.", null, "I want water, please."),
                SamplePhrase("Muito obrigado.", null, "Thank you very much."),
            )
            "ur" -> listOf(
                SamplePhrase("السلام علیکم", "Assalamu Alaikum", "Peace be upon you (Hello)"),
                SamplePhrase("پانی", "Pani", "water"),
                SamplePhrase("مجھے پانی چاہیے۔", "Mujhe pani chahiye.", "I want water."),
                SamplePhrase("بہت شکریہ۔", "Bohat shukriya.", "Thank you very much."),
            )
            else -> listOf(
                SamplePhrase("Greeting", null, "A polite hello when meeting someone"),
                SamplePhrase("Essential", null, "Very important or necessary"),
                SamplePhrase("Water is essential every morning.", null, "Everyday clear statement"),
                SamplePhrase("Thank you kindly.", null, "Warm polite gratitude"),
            )
        }

        val guidebook = ChapterGuidebookDto(
            summary = "Level $chapterNumber ($chapterTitle) builds essential $languageName fluency step-by-step—introducing new words before gentle phrase building.",
            rules = listOf(
                GuidebookRuleDto(
                    title = "Core Pattern — Level $chapterNumber",
                    explanation = "Practice natural rhythm, polite phrasing, and word order in $languageName.",
                    exampleTarget = samples[2].target,
                    exampleTransliteration = samples[2].translit,
                    exampleEnglish = samples[2].english,
                ),
            ),
        )

        val exList = mutableListOf(
            ExerciseDto(
                id = "fb_1",
                type = "new_word_intro",
                instruction = "Meet your first new word",
                prompt = samples[0].target,
                promptTransliteration = samples[0].translit,
                ttsText = samples[0].target,
                correctAnswer = "continue",
                acceptedAnswers = listOf("continue"),
                newWordTarget = samples[0].target,
                newWordTransliteration = samples[0].translit,
                newWordMeaning = samples[0].english,
                newWordPartOfSpeech = "greeting",
                newWordUsageExample = samples[0].target,
                newWordUsageEnglish = samples[0].english,
                wordBreakdown = listOf(WordGlossDto(samples[0].target, samples[0].translit, samples[0].english, "greeting")),
                questionGuide = QuestionGuideDto("New Word", "Tap the speaker or Snail button to hear the rhythm before continuing.", null, "Zero-assumption vocabulary card"),
                taughtWords = listOf(samples[0].target),
            ),
            ExerciseDto(
                id = "fb_2",
                type = "new_word_intro",
                instruction = "Learn one essential noun",
                prompt = samples[1].target,
                promptTransliteration = samples[1].translit,
                ttsText = samples[1].target,
                correctAnswer = "continue",
                acceptedAnswers = listOf("continue"),
                newWordTarget = samples[1].target,
                newWordTransliteration = samples[1].translit,
                newWordMeaning = samples[1].english,
                newWordPartOfSpeech = "noun",
                newWordUsageExample = samples[2].target,
                newWordUsageEnglish = samples[2].english,
                wordBreakdown = listOf(WordGlossDto(samples[1].target, samples[1].translit, samples[1].english, "noun")),
                questionGuide = QuestionGuideDto("Sound & Meaning", "Notice how clearly this noun fits inside polite requests.", null, "Everyday noun"),
                taughtWords = listOf(samples[1].target),
            ),
            ExerciseDto(
                id = "fb_3",
                type = "multiple_choice",
                instruction = "Recognize what you just learned",
                prompt = samples[0].target,
                promptTransliteration = samples[0].translit,
                ttsText = samples[0].target,
                options = listOf(samples[0].english, samples[1].english, samples[2].english, samples[3].english),
                correctAnswer = samples[0].english,
                acceptedAnswers = listOf(samples[0].english),
                grammarNote = "Polite everyday greetings open natural conversation.",
                wordBreakdown = listOf(WordGlossDto(samples[0].target, samples[0].translit, samples[0].english, "greeting")),
                questionGuide = QuestionGuideDto("Greeting Cue", "Think back to the first word card shown at the start of this lesson.", null, "Everyday greeting"),
            ),
            ExerciseDto(
                id = "fb_4",
                type = "micro_grammar_tip",
                instruction = "Quick word-order insight",
                prompt = samples[2].target,
                promptTransliteration = samples[2].translit,
                ttsText = samples[2].target,
                correctAnswer = "continue",
                acceptedAnswers = listOf("continue"),
                microGrammarTitle = "Building Polite Requests in $languageName",
                microGrammarBody = "Combine the noun you just learned (${samples[1].target}) with a polite request marker so you sound natural from day one.",
                microGrammarExample = "${samples[2].target} = ${samples[2].english}",
                wordBreakdown = listOf(
                    WordGlossDto(samples[1].target, samples[1].translit, samples[1].english, "noun"),
                    WordGlossDto(samples[2].target, samples[2].translit, samples[2].english, "phrase"),
                ),
                questionGuide = QuestionGuideDto("Pattern Preview", "Use this combination pattern in the phrase drills coming next.", null, "Polite request framing"),
            ),
            ExerciseDto(
                id = "fb_5",
                type = "match_pairs",
                instruction = "Match each $languageName word or phrase",
                prompt = "Tap pairs to connect",
                pairs = samples.mapIndexed { idx, s -> MatchPairDto("p_${idx + 1}", s.target, s.english) },
                correctAnswer = "matched",
                acceptedAnswers = listOf("matched"),
                grammarNote = "Connecting sound and meaning builds rapid recall.",
                questionGuide = QuestionGuideDto("Pair Matching", "Start with the shortest noun and greeting you unlocked first, then eliminate the rest.", null, "Active recognition"),
            ),
            ExerciseDto(
                id = "fb_6",
                type = "listening",
                instruction = "Listen carefully and select what you hear",
                prompt = "Tap Play or Snail (0.55x) to listen",
                promptTransliteration = samples[2].translit,
                ttsText = samples[2].target,
                options = listOf(samples[2].english, samples[0].english, samples[1].english, samples[3].english),
                correctAnswer = samples[2].english,
                acceptedAnswers = listOf(samples[2].english),
                grammarNote = "Use the Snail button anytime to hear clear syllable boundaries at 0.55x speed.",
                wordBreakdown = listOf(WordGlossDto(samples[1].target, samples[1].translit, samples[1].english, "noun")),
                questionGuide = QuestionGuideDto("Listening Clue", "Listen for the key noun meaning '${samples[1].english}' inside the spoken phrase.", null, "Audio focus"),
            ),
            ExerciseDto(
                id = "fb_7",
                type = "word_bank",
                instruction = "Arrange the words to translate",
                prompt = samples[2].english,
                promptTransliteration = samples[2].translit,
                ttsText = samples[2].target,
                wordBank = (samples[2].target.split(" ") + listOf("hoy")).distinct().shuffled(),
                correctAnswer = samples[2].target,
                acceptedAnswers = listOf(samples[2].target),
                grammarNote = "Notice how the noun sits right inside the polite request pattern.",
                wordBreakdown = listOf(WordGlossDto(samples[2].target, samples[2].translit, samples[2].english, "phrase")),
                questionGuide = QuestionGuideDto("Sentence Order Clue", "Follow the word order from the micro-grammar tip—there is 1 extra distractor word.", null, "Subject/polite frame + noun"),
            ),
            ExerciseDto(
                id = "fb_8",
                type = "speaking",
                instruction = "Speak this polite phrase aloud",
                prompt = samples[3].target,
                promptTransliteration = samples[3].translit,
                ttsText = samples[3].target,
                correctAnswer = samples[3].target,
                acceptedAnswers = listOf(samples[3].target),
                grammarNote = "Tap 'Can't speak now' anytime if you are in a quiet space.",
                wordBreakdown = listOf(WordGlossDto(samples[3].target, samples[3].translit, samples[3].english, "expression")),
                questionGuide = QuestionGuideDto("Pronunciation Tip", "Play the Snail (0.55x) audio once first, then mirror the cadence clearly.", null, "Tone & rhythm"),
            ),
        )

        if (lessonNumber == 15) {
            exList.add(
                ExerciseDto(
                    id = "fb_9",
                    type = "mini_dialogue",
                    instruction = "Read the mini-dialogue and answer the checkpoint",
                    prompt = "What did Speaker B politely request?",
                    dialogue = listOf(
                        DialogueTurnDto("A", samples[0].target, samples[0].translit, samples[0].english),
                        DialogueTurnDto("B", samples[2].target, samples[2].translit, samples[2].english),
                        DialogueTurnDto("A", samples[3].target, samples[3].translit, samples[3].english),
                    ),
                    options = listOf(samples[2].english, samples[0].english, samples[3].english, samples[1].english),
                    correctAnswer = samples[2].english,
                    acceptedAnswers = listOf(samples[2].english),
                    grammarNote = "Dialogue checkpoints confirm comprehension in real conversational context.",
                    questionGuide = QuestionGuideDto("Dialogue Check", "Focus specifically on Speaker B's second line in the conversation card.", null, "Reading comprehension"),
                ),
            )
        }

        return GeneratedLessonPayload(guidebook = guidebook, exercises = exList)
    }
}
