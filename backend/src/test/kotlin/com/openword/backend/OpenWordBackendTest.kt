package com.openword.backend

import com.openword.backend.config.EnvConfig
import com.openword.backend.models.CACHE_SCHEMA_VERSION
import com.openword.backend.models.ChapterGuidebookDto
import com.openword.backend.models.ExerciseDto
import com.openword.backend.models.GeneratedLessonPayload
import com.openword.backend.models.PhraseGroupDto
import com.openword.backend.models.SentenceGlossDto
import com.openword.backend.models.WordGlossDto
import com.openword.backend.security.PasswordValidator
import com.openword.backend.services.AnswerGrader
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.ExerciseValidator
import com.openword.backend.services.GeminiLessonService
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenWordBackendTest {

    @Test
    fun `curriculum planner enforces 5+1 grammar loop across 1 to 600 levels`() {
        val initial500 = CurriculumPlannerService.buildChapterBlueprints("Spanish", "beginner", 1, 500)
        assertEquals(500, initial500.size)

        val extended100 = CurriculumPlannerService.buildChapterBlueprints("Spanish", "beginner", 501, 600)
        assertEquals(100, extended100.size)

        val all600 = initial500 + extended100
        all600.forEach { ch ->
            if (ch.chapterNumber % 6 == 0) {
                assertEquals("grammar", ch.chapterType, "Level ${ch.chapterNumber} must be grammar")
            } else {
                assertEquals("standard", ch.chapterType, "Level ${ch.chapterNumber} must be standard")
            }
        }
    }

    @Test
    fun `beginner 500-chapter progression ramps smoothly from Pre-A1 to C1 and preserves 5+1 grammar`() {
        assertEquals(4, CACHE_SCHEMA_VERSION)
        assertEquals("Pre-A1", CurriculumPlannerService.cefrForChapter("beginner", 1))
        assertEquals("Pre-A1", CurriculumPlannerService.cefrForChapter("beginner", 30))
        assertEquals("A1", CurriculumPlannerService.cefrForChapter("beginner", 31))
        assertEquals("A1", CurriculumPlannerService.cefrForChapter("beginner", 100))
        assertEquals("A2", CurriculumPlannerService.cefrForChapter("beginner", 101))
        assertEquals("A2", CurriculumPlannerService.cefrForChapter("beginner", 200))
        assertEquals("B1", CurriculumPlannerService.cefrForChapter("beginner", 201))
        assertEquals("B1", CurriculumPlannerService.cefrForChapter("beginner", 320))
        assertEquals("B2", CurriculumPlannerService.cefrForChapter("beginner", 321))
        assertEquals("B2", CurriculumPlannerService.cefrForChapter("beginner", 430))
        assertEquals("C1", CurriculumPlannerService.cefrForChapter("beginner", 431))
        assertEquals("C1", CurriculumPlannerService.cefrForChapter("beginner", 500))

        assertEquals("B1", CurriculumPlannerService.cefrForChapter("intermediate", 1))
        assertEquals("C2", CurriculumPlannerService.cefrForChapter("intermediate", 500))
        assertEquals("C1", CurriculumPlannerService.cefrForChapter("advanced", 1))
        assertEquals("C2+", CurriculumPlannerService.cefrForChapter("advanced", 450))
        assertEquals("C2", CurriculumPlannerService.cefrForChapter("fluent", 1))
        assertEquals("C2+", CurriculumPlannerService.cefrForChapter("fluent", 351))
    }

    @Test
    fun `deterministic 10-chapter blueprint assigns distinct 15 lesson archetypes and deduplication guard flags overlap`() {
        val bp = CurriculumPlannerService.buildDeterministicTenChapterBlueprint("German", "beginner", 1, 10)
        assertEquals(10, bp.chapters.size)
        val ch1Lessons = bp.chapters.first().lessons
        val ch2Lessons = bp.chapters[1].lessons
        assertEquals(15, ch1Lessons.size)
        assertEquals(15, ch2Lessons.size)
        assertEquals(15, ch1Lessons.map { it.title }.distinct().size)
        assertEquals(15, ch2Lessons.map { it.title }.distinct().size)
        assertTrue((ch1Lessons.map { it.title } intersect ch2Lessons.map { it.title }.toSet()).isEmpty(), "Ch1 and Ch2 lesson titles must be distinct")
        assertTrue(ch1Lessons.none { it.archetype == CurriculumPlannerService.Archetype.MIXED_PRACTICE })
        assertTrue(ch1Lessons.none { it.title.startsWith("Foundation ") || it.title.startsWith("Practice ") })
        assertEquals(15, ch1Lessons.map { it.microTopic }.distinct().size)
        assertTrue(ch1Lessons.any { it.archetype == CurriculumPlannerService.Archetype.LISTENING_LAB })
        assertTrue(ch1Lessons.any { it.archetype == CurriculumPlannerService.Archetype.READING_CORNER })
        assertTrue(ch1Lessons.any { it.archetype == CurriculumPlannerService.Archetype.DIALOGUE_STORY })

        val siblingPrompts = setOf(
            GeminiLessonService.normalizePromptForDedup("Guten Morgen!"),
            GeminiLessonService.normalizePromptForDedup("Ich trinke Wasser."),
        )
        val overlappingExercises = listOf(
            ExerciseDto(id = "1", type = "MULTIPLE_CHOICE_CONTEXT", instruction = "T", prompt = "Guten Morgen!", correctAnswer = "Good morning"),
            ExerciseDto(id = "2", type = "WORD_BANK_TRANSLATE", instruction = "T", prompt = "Ich trinke Wasser.", correctAnswer = "I drink water"),
        )
        val overlap = GeminiLessonService.computePromptOverlapRatio(
            GeminiLessonService.extractPromptsForDedup(overlappingExercises),
            siblingPrompts,
        )
        assertTrue(overlap > GeminiLessonService.MAX_SIBLING_OVERLAP, "Overlap $overlap must exceed 10% threshold")
    }

    @Test
    fun `password validator enforces strong password rules`() {
        assertNotNull(PasswordValidator.validatePassword("short"))
        assertNotNull(PasswordValidator.validatePassword("alllowercase1!"))
        assertNotNull(PasswordValidator.validatePassword("ALLUPPERCASE1!"))
        assertNotNull(PasswordValidator.validatePassword("NoDigitsHere!"))
        assertNotNull(PasswordValidator.validatePassword("NoSpecial123"))
        assertNull(PasswordValidator.validatePassword("OpenWord2026!"))
    }

    @Test
    fun `username validator checks format boundaries`() {
        assertNull(PasswordValidator.validateUsername("alex_learns"))
        assertNotNull(PasswordValidator.validateUsername("ab"))
        assertNotNull(PasswordValidator.validateUsername("bad-handle!"))
        assertTrue(PasswordValidator.isValidEmail("learner@gmail.com"))
        assertFalse(PasswordValidator.isValidEmail("not-an-email"))
    }

    @Test
    fun `root endpoint responds running`() = testApplication {
        val testEnv = EnvConfig(
            appName = "OpenWord",
            port = 8080,
            appEnv = "test",
            databaseUrl = "",
            databaseUser = "",
            databasePassword = "",
            geminiApiKey = "",
            geminiModel = "gemini-2.5-flash",
            brevoApiKey = "",
            brevoSenderEmail = "",
            brevoSenderName = "OpenWord",
            jwtSecret = "test-jwt-secret",
            cronSecret = "test-cron-secret",
            adminEmail = "admin@openword.test",
            firebaseServiceAccountBase64 = "",
            missingKeys = listOf("DATABASE_URL"),
        )
        application {
            openWordModule(testEnv)
        }
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("OpenWord"))

        val headRoot = client.head("/")
        assertEquals(HttpStatusCode.OK, headRoot.status)

        val headHealth = client.head("/health")
        assertEquals(HttpStatusCode.ServiceUnavailable, headHealth.status)

        // Mistakes Log and Export Data endpoints are completely removed
        assertEquals(HttpStatusCode.NotFound, client.get("/api/mistakes").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/api/profile/export-data").status)
    }

    @Test
    fun `exercise validator rejects same-text collision, wrong answer script, and sentence dump glosses`() {
        val guidebook = ChapterGuidebookDto(summary = "Test guide")

        // 1. German prompt expecting German answer ("Wasser" -> "Wasser") MUST fail
        val sameTextCollision = ExerciseDto(
            id = "ex1",
            type = "FREE_TYPE_TRANSLATE",
            instruction = "Translate into English",
            prompt = "Wasser",
            promptLanguage = "de",
            answerLanguage = "en",
            direction = "TARGET_TO_ENGLISH",
            expectedAnswer = "Wasser",
            correctAnswer = "Wasser",
        )
        val collisionOutcome = ExerciseValidator.validateExercise(sameTextCollision, "de")
        assertFalse(collisionOutcome.isValid, "Same-text collision Wasser->Wasser must be rejected")
        assertTrue(collisionOutcome.errors.any { it.contains("Same-Text Collision") })

        // 2. Urdu ENGLISH_TO_TARGET missing Arabic script MUST fail
        val missingUrduScript = ExerciseDto(
            id = "ex2",
            type = "FREE_TYPE_TRANSLATE",
            instruction = "Translate into Urdu",
            prompt = "water",
            promptLanguage = "en",
            answerLanguage = "ur",
            direction = "ENGLISH_TO_TARGET",
            expectedAnswer = "paani",
            correctAnswer = "paani",
        )
        val urduScriptOutcome = ExerciseValidator.validateExercise(missingUrduScript, "ur")
        assertFalse(urduScriptOutcome.isValid, "Urdu ENGLISH_TO_TARGET without Nastaliq script must fail")
        assertTrue(urduScriptOutcome.errors.any { it.contains("missing ur script") })

        // 3. Anti-Sentence-Dump: 4-word sentence where single token repeats full sentence translation MUST fail
        val dumpedGloss = SentenceGlossDto(
            sentence = "Es geht mir gut",
            sentenceLanguage = "de",
            glossLanguage = "en",
            tokens = listOf(
                WordGlossDto(index = 0, word = "Es", meaning = "I am doing well"),
                WordGlossDto(index = 1, word = "geht", meaning = "I am doing well"),
                WordGlossDto(index = 2, word = "mir", meaning = "to me"),
                WordGlossDto(index = 3, word = "gut", meaning = "well"),
            ),
        )
        val dumpExercise = ExerciseDto(
            id = "ex3",
            type = "WORD_BANK_TRANSLATE",
            instruction = "Translate into English",
            prompt = "Es geht mir gut",
            promptLanguage = "de",
            answerLanguage = "en",
            direction = "TARGET_TO_ENGLISH",
            wordBank = listOf("I", "am", "doing", "well", "water"),
            expectedAnswer = "I am doing well",
            correctAnswer = "I am doing well",
            promptGloss = dumpedGloss,
        )
        val dumpOutcome = ExerciseValidator.validateExercise(dumpExercise, "de")
        assertFalse(dumpOutcome.isValid, "Sentence-dump single token gloss must be rejected")
        assertTrue(dumpOutcome.errors.any { it.contains("Anti-Sentence-Dump") })
    }

    @Test
    fun `exercise validator accepts valid bidirectional phrase groups and unspaced japanese word bank`() {
        val guidebook = ChapterGuidebookDto(summary = "Valid bilingual exercises")

        val germanToEnglish = ExerciseDto(
            id = "de1",
            type = "WORD_BANK_TRANSLATE",
            instruction = "Translate into English",
            prompt = "Es geht mir gut",
            promptLanguage = "de",
            answerLanguage = "en",
            direction = "TARGET_TO_ENGLISH",
            wordBank = listOf("I", "am", "doing", "well", "thanks"),
            expectedAnswer = "I am doing well",
            correctAnswer = "I am doing well",
            promptGloss = SentenceGlossDto(
                sentence = "Es geht mir gut",
                sentenceLanguage = "de",
                glossLanguage = "en",
                tokens = listOf(
                    WordGlossDto(index = 0, word = "Es", meaning = "it", phraseGroupId = "p1"),
                    WordGlossDto(index = 1, word = "geht", meaning = "goes", phraseGroupId = "p1"),
                    WordGlossDto(index = 2, word = "mir", meaning = "to me", phraseGroupId = "p1"),
                    WordGlossDto(index = 3, word = "gut", meaning = "good", phraseGroupId = "p1"),
                ),
                phraseGroups = listOf(
                    PhraseGroupDto(
                        id = "p1",
                        tokenIndices = listOf(0, 1, 2, 3),
                        phraseText = "Es geht mir gut",
                        combinedMeaning = "I am doing well",
                        literalNote = "Literally: It goes well to me",
                    ),
                ),
            ),
        )
        val englishToGerman = ExerciseDto(
            id = "de2",
            type = "WORD_BANK_TRANSLATE",
            instruction = "Translate into German",
            prompt = "How are you today",
            promptLanguage = "en",
            answerLanguage = "de",
            direction = "ENGLISH_TO_TARGET",
            wordBank = listOf("Wie", "geht", "es", "dir", "heute", "danke"),
            expectedAnswer = "Wie geht es dir heute",
            correctAnswer = "Wie geht es dir heute",
            promptGloss = SentenceGlossDto(
                sentence = "How are you today",
                sentenceLanguage = "en",
                glossLanguage = "de",
                tokens = listOf(
                    WordGlossDto(index = 0, word = "How", meaning = "wie", phraseGroupId = "p1"),
                    WordGlossDto(index = 1, word = "are", meaning = "geht", phraseGroupId = "p1"),
                    WordGlossDto(index = 2, word = "you", meaning = "es dir", phraseGroupId = "p1"),
                    WordGlossDto(index = 3, word = "today", meaning = "heute"),
                ),
                phraseGroups = listOf(
                    PhraseGroupDto(
                        id = "p1",
                        tokenIndices = listOf(0, 1, 2),
                        phraseText = "How are you",
                        combinedMeaning = "Wie geht es dir",
                    ),
                ),
            ),
        )
        assertTrue(ExerciseValidator.validateExercise(germanToEnglish, "de").isValid)
        assertTrue(ExerciseValidator.validateExercise(englishToGerman, "de").isValid)

        val japaneseUnspaced = ExerciseDto(
            id = "ja1",
            type = "LISTENING_WORD_BANK",
            instruction = "Tap what you hear",
            prompt = "Listen and arrange the Japanese phrase",
            promptLanguage = "en",
            answerLanguage = "ja",
            direction = "ENGLISH_TO_TARGET",
            ttsText = "水をください",
            wordBank = listOf("水", "を", "ください", "茶"),
            expectedAnswer = "水をください",
            correctAnswer = "水をください",
        )
        val jaOutcome = ExerciseValidator.validateExercise(japaneseUnspaced, "ja")
        assertTrue(jaOutcome.isValid, "Expected valid unspaced Japanese wordBank, errors=${jaOutcome.errors}")

        // Also test full 6-exercise lesson passing validateLesson
        val sixExercises = listOf(
            germanToEnglish,
            englishToGerman,
            ExerciseDto(id = "de3", type = "NEW_WORD_INTRO", instruction = "New word", prompt = "Brot", correctAnswer = "continue", newWordTarget = "Brot", newWordMeaning = "bread"),
            ExerciseDto(id = "de4", type = "MICRO_GRAMMAR_TIP", instruction = "Tip", prompt = "V2 rule", correctAnswer = "continue", microGrammarTitle = "Verb Second", microGrammarBody = "Verb goes 2nd."),
            ExerciseDto(id = "de5", type = "MULTIPLE_CHOICE_CONTEXT", instruction = "Choose", prompt = "Guten Abend", promptLanguage = "de", answerLanguage = "en", direction = "TARGET_TO_ENGLISH", options = listOf("Good evening", "Good morning", "Goodbye", "Please"), expectedAnswer = "Good evening", correctAnswer = "Good evening"),
            ExerciseDto(id = "de6", type = "SPEAKING_PRACTICE", instruction = "Say this", prompt = "Danke schön", ttsText = "Danke schön", expectedAnswer = "Danke schön", correctAnswer = "Danke schön"),
        )
        val fullLessonOutcome = ExerciseValidator.validateLesson(
            GeneratedLessonPayload(guidebook = guidebook, exercises = sixExercises),
            "de",
        )
        assertTrue(fullLessonOutcome.isValid, "Full 6-exercise German lesson failed: ${fullLessonOutcome.errors}")
    }

    @Test
    fun `answer grader tolerates missing umlauts with accent tip and accepts alternates`() {
        val exact = AnswerGrader.gradeTextAnswer("Ich trinke Wasser.", "Ich trinke Wasser", listOf("Ich trinke Wasser"))
        assertTrue(exact.isCorrect)
        assertTrue(exact.exactMatch)
        assertNull(exact.accentTip)

        val foldedAccent = AnswerGrader.gradeTextAnswer("früh", "früh").let {
            assertTrue(it.isCorrect)
            AnswerGrader.gradeTextAnswer("fruh", "früh")
        }
        assertTrue(foldedAccent.isCorrect)
        assertFalse(foldedAccent.exactMatch)
        assertNotNull(foldedAccent.accentTip)

        val alternate = AnswerGrader.gradeTextAnswer("Hi", "Hello", listOf("Hello", "Hi"))
        assertTrue(alternate.isCorrect)
    }
}
