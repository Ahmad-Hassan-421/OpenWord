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
            if (parsed != null && parsed.exercises.isNotEmpty()) {
                saveLessonAndGuidebook(lessonId, chapterId, cachedElement, parsed.guidebook)
                return parsed
            }
        }

        // 3. Generate via Google Gemini API (with resilient fallback if API unavailable)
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
        ) ?: buildFallbackLesson(
            languageCode = languageCode,
            languageName = languageName,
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
    ): GeneratedLessonPayload? {
        if (envConfig.geminiApiKey.isBlank()) return null

        val translitRule = when (languageCode) {
            "ja" -> "ALWAYS include Hiragana/Romaji in promptTransliteration for Japanese prompts."
            "zh" -> "ALWAYS include Pinyin with tone marks in promptTransliteration for Mandarin prompts."
            "ko" -> "ALWAYS include Revised Romanization in promptTransliteration for Korean prompts."
            "ur" -> "ALWAYS include Latin Romanization in promptTransliteration for Urdu prompts, and use authentic Urdu Nastaliq/Arabic script in prompt."
            else -> "Set promptTransliteration to null."
        }

        val grammarRule = if (chapterType == "grammar") {
            "This is a dedicated 6th-level GRAMMAR MASTERY chapter. At least 4 exercises MUST be fill_in_blank or word_bank focusing on verb conjugation, syntax, particles/cases, or tense accuracy."
        } else {
            "This is a STANDARD chapter focusing on practical vocabulary, conversation, listening, and reading."
        }

        val checkpointRule = if (lessonNumber == 15) {
            "This is Lesson 15 (Level Checkpoint): include at least 1 'mini_dialogue' exercise with 3-4 turns in 'dialogue' plus a comprehension question."
        } else {
            ""
        }

        val prompt = """
            Create an interactive Duolingo-style language lesson in strict JSON for OpenWord.
            Target Language: $languageName (code=$languageCode)
            Difficulty Tier: $difficultyTier (CEFR: $cefrLevel)
            Level/Chapter: $chapterNumber — "$chapterTitle" ($chapterType)
            Lesson $lessonNumber/15 — Focus: $focusArea
            $grammarRule
            $checkpointRule
            $translitRule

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
                  "type": "multiple_choice | word_bank | match_pairs | fill_in_blank | listening | speaking | free_typing | mini_dialogue",
                  "instruction": "Short user instruction",
                  "prompt": "Question or target sentence",
                  "promptTransliteration": "Optional romanization or null",
                  "ttsText": "Short $languageName phrase for audio playback or null",
                  "options": ["opt1", "opt2", "opt3", "opt4"],
                  "wordBank": ["word1", "word2", "word3", "distractor"],
                  "pairs": [{"id": "p1", "left": "target", "right": "english"}],
                  "dialogue": [{"speaker": "A", "targetLine": "...", "transliteration": null, "englishLine": "..."}],
                  "correctAnswer": "Exact canonical answer string",
                  "acceptedAnswers": ["canonical", "alternative without punctuation"],
                  "grammarNote": "1-sentence tip shown on feedback"
                }
              ]
            }

            Requirements:
            - Generate 8 varied exercises mixing multiple_choice, word_bank, match_pairs (4 pairs), fill_in_blank, listening, speaking, and free_typing.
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
            ex.copy(
                id = ex.id.ifBlank { "ex_${idx + 1}" },
                acceptedAnswers = (ex.acceptedAnswers + ex.correctAnswer).distinct().filter { it.isNotBlank() },
            )
        }
        return parsed.copy(exercises = sanitizedExercises)
    }

    private suspend fun callGeminiRawJson(prompt: String): String? {
        val model = envConfig.geminiModel.ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${envConfig.geminiApiKey}"

        return runCatching {
            val response = client.post(url) {
                contentType(ContentType.Application.Json)
                setBody(
                    GeminiRequest(
                        contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                    ),
                )
            }
            if (!response.status.isSuccess()) {
                logger.warn("Gemini API returned HTTP {}: {}", response.status, response.bodyAsText().take(250))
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
        }.getOrElse { ex ->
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
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        lessonNumber: Int,
    ): GeneratedLessonPayload {
        data class SamplePhrase(val target: String, val translit: String?, val english: String)

        val samples = when (languageCode) {
            "es" -> listOf(
                SamplePhrase("Buenos días, ¿cómo estás?", null, "Good morning, how are you?"),
                SamplePhrase("Quiero un café, por favor.", null, "I want a coffee, please."),
                SamplePhrase("Estoy aprendiendo español hoy.", null, "I am learning Spanish today."),
                SamplePhrase("Muchas gracias por tu ayuda.", null, "Thank you very much for your help."),
            )
            "fr" -> listOf(
                SamplePhrase("Bonjour, comment allez-vous ?", null, "Hello, how are you?"),
                SamplePhrase("Je voudrais un café, s'il vous plaît.", null, "I would like a coffee, please."),
                SamplePhrase("J'apprends le français tous les jours.", null, "I learn French every day."),
                SamplePhrase("Merci beaucoup pour votre aide.", null, "Thank you very much for your help."),
            )
            "ja" -> listOf(
                SamplePhrase("おはようございます。", "Ohayō gozaimasu.", "Good morning."),
                SamplePhrase("水をください。", "Mizu o kudasai.", "Water, please."),
                SamplePhrase("日本語を勉強しています。", "Nihongo o benkyō shite imasu.", "I am studying Japanese."),
                SamplePhrase("ありがとうございます。", "Arigatō gozaimasu.", "Thank you very much."),
            )
            "de" -> listOf(
                SamplePhrase("Guten Morgen, wie geht es Ihnen?", null, "Good morning, how are you?"),
                SamplePhrase("Ich möchte einen Kaffee, bitte.", null, "I would like a coffee, please."),
                SamplePhrase("Ich lerne jeden Tag Deutsch.", null, "I learn German every day."),
                SamplePhrase("Vielen Dank für Ihre Hilfe.", null, "Thank you very much for your help."),
            )
            "ko" -> listOf(
                SamplePhrase("안녕하세요, 잘 지내세요?", "Annyeonghaseyo, jal jinaeseyo?", "Hello, how are you?"),
                SamplePhrase("커피 한 잔 주세요.", "Keopi han jan juseyo.", "One cup of coffee, please."),
                SamplePhrase("저는 한국어를 배우고 있어요.", "Jeoneun hangugeoreul baeugo isseoyo.", "I am learning Korean."),
                SamplePhrase("도와주셔서 감사합니다.", "Dowajusyeoseo gamsahamnida.", "Thank you for helping me."),
            )
            "it" -> listOf(
                SamplePhrase("Buongiorno, come sta?", null, "Good morning, how are you?"),
                SamplePhrase("Vorrei un caffè, per favore.", null, "I would like a coffee, please."),
                SamplePhrase("Sto imparando l'italiano ogni giorno.", null, "I am learning Italian every day."),
                SamplePhrase("Grazie mille per il tuo aiuto.", null, "Thank you so much for your help."),
            )
            "zh" -> listOf(
                SamplePhrase("你好，你今天怎么样？", "Nǐ hǎo, nǐ jīntiān zěnmeyàng?", "Hello, how are you today?"),
                SamplePhrase("请给我一杯咖啡。", "Qǐng gěi wǒ yī bēi kāfēi.", "Please give me a cup of coffee."),
                SamplePhrase("我每天学习中文。", "Wǒ měitiān xuéxí Zhōngwén.", "I study Mandarin Chinese every day."),
                SamplePhrase("非常感谢你的帮助。", "Fēicháng gǎnxiè nǐ de bāngzhù.", "Thank you very much for your help."),
            )
            "pt" -> listOf(
                SamplePhrase("Bom dia, tudo bem com você?", null, "Good morning, how are you?"),
                SamplePhrase("Eu gostaria de um café, por favor.", null, "I would like a coffee, please."),
                SamplePhrase("Estou aprendendo português hoje.", null, "I am learning Portuguese today."),
                SamplePhrase("Muito obrigado pela sua ajuda.", null, "Thank you very much for your help."),
            )
            "ur" -> listOf(
                SamplePhrase("السلام علیکم، آپ کیسے ہیں؟", "Assalamu Alaikum, aap kaise hain?", "Peace be upon you, how are you?"),
                SamplePhrase("مجھے ایک کپ چائے چاہیے۔", "Mujhe aik cup chai chahiye.", "I would like a cup of tea."),
                SamplePhrase("میں روزانہ اردو سیکھ رہا ہوں۔", "Main rozana Urdu seekh raha hoon.", "I am learning Urdu every day."),
                SamplePhrase("آپ کی مدد کا بہت شکریہ۔", "Aap ki madad ka bohat shukriya.", "Thank you very much for your help."),
            )
            else -> listOf(
                SamplePhrase("Good morning, how are things going?", null, "Friendly greeting"),
                SamplePhrase("Could I have a coffee, please?", null, "Polite request"),
                SamplePhrase("I practice English every single day.", null, "Daily habit statement"),
                SamplePhrase("Thank you so much for your help.", null, "Grateful response"),
            )
        }

        val guidebook = ChapterGuidebookDto(
            summary = "Level $chapterNumber ($chapterTitle) builds essential $languageName fluency through guided listening, matching, speaking, and ${if (chapterType == "grammar") "core grammar" else "conversational"} recall.",
            rules = listOf(
                GuidebookRuleDto(
                    title = "Core Pattern — Level $chapterNumber",
                    explanation = "Practice natural rhythm, polite phrasing, and word order in $languageName.",
                    exampleTarget = samples[0].target,
                    exampleTransliteration = samples[0].translit,
                    exampleEnglish = samples[0].english,
                ),
            ),
        )

        val exList = mutableListOf(
            ExerciseDto(
                id = "fb_1",
                type = "multiple_choice",
                instruction = "Choose the best meaning",
                prompt = samples[0].target,
                promptTransliteration = samples[0].translit,
                ttsText = samples[0].target,
                options = listOf(samples[0].english, samples[1].english, samples[2].english, samples[3].english),
                correctAnswer = samples[0].english,
                acceptedAnswers = listOf(samples[0].english),
                grammarNote = "Polite everyday greetings set the tone for natural conversation.",
            ),
            ExerciseDto(
                id = "fb_2",
                type = "listening",
                instruction = "Listen carefully and select what you hear",
                prompt = "Tap Play to listen in $languageName",
                promptTransliteration = samples[1].translit,
                ttsText = samples[1].target,
                options = listOf(samples[1].english, samples[0].english, samples[2].english, samples[3].english),
                correctAnswer = samples[1].english,
                acceptedAnswers = listOf(samples[1].english),
                grammarNote = "Use the 0.65x slow audio toggle anytime to hear syllable boundaries.",
            ),
            ExerciseDto(
                id = "fb_3",
                type = "match_pairs",
                instruction = "Match each $languageName phrase to its meaning",
                prompt = "Tap pairs to connect",
                pairs = samples.mapIndexed { idx, s -> MatchPairDto("p_${idx + 1}", s.target, s.english) },
                correctAnswer = "matched",
                acceptedAnswers = listOf("matched"),
                grammarNote = "Connecting sound and meaning builds rapid recall.",
            ),
            ExerciseDto(
                id = "fb_4",
                type = "word_bank",
                instruction = "Arrange the words to translate",
                prompt = samples[2].english,
                promptTransliteration = samples[2].translit,
                ttsText = samples[2].target,
                wordBank = (samples[2].target.split(" ") + listOf("extra")).shuffled(),
                correctAnswer = samples[2].target,
                acceptedAnswers = listOf(samples[2].target),
                grammarNote = "Notice how the verb and time expression sit cleanly in sentence order.",
            ),
            ExerciseDto(
                id = "fb_5",
                type = "speaking",
                instruction = "Speak this phrase aloud",
                prompt = samples[3].target,
                promptTransliteration = samples[3].translit,
                ttsText = samples[3].target,
                correctAnswer = samples[3].target,
                acceptedAnswers = listOf(samples[3].target),
                grammarNote = "Tap 'Can't speak now' if you are in a quiet space.",
            ),
            ExerciseDto(
                id = "fb_6",
                type = "free_typing",
                instruction = "Type the English translation",
                prompt = samples[1].target,
                promptTransliteration = samples[1].translit,
                ttsText = samples[1].target,
                correctAnswer = samples[1].english,
                acceptedAnswers = listOf(samples[1].english, samples[1].english.removeSuffix(".")),
                grammarNote = "Polite request phrasing works across cafes, transit, and shops.",
            ),
        )

        if (lessonNumber == 15) {
            exList.add(
                ExerciseDto(
                    id = "fb_7",
                    type = "mini_dialogue",
                    instruction = "Read the mini-dialogue and answer the checkpoint",
                    prompt = "What did the speaker politely ask for?",
                    dialogue = listOf(
                        DialogueTurnDto("A", samples[0].target, samples[0].translit, samples[0].english),
                        DialogueTurnDto("B", samples[1].target, samples[1].translit, samples[1].english),
                        DialogueTurnDto("A", samples[3].target, samples[3].translit, samples[3].english),
                    ),
                    options = listOf(samples[1].english, samples[2].english, samples[0].english, samples[3].english),
                    correctAnswer = samples[1].english,
                    acceptedAnswers = listOf(samples[1].english),
                    grammarNote = "Dialogue checkpoints confirm comprehension in real conversational context.",
                ),
            )
        }

        return GeneratedLessonPayload(guidebook = guidebook, exercises = exList)
    }
}
