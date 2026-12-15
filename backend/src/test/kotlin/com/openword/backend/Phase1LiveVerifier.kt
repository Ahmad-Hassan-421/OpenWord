package com.openword.backend

import com.openword.backend.config.DatabaseFactory
import com.openword.backend.config.EnvConfig
import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.db.SchemaMigrationsTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.models.CACHE_SCHEMA_VERSION
import com.openword.backend.services.CurriculumPlannerService
import com.openword.backend.services.GeminiLessonService
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

fun main() = runBlocking {
    val env = EnvConfig.load()
    DatabaseFactory.init(env)
    val health = DatabaseFactory.checkHealth()
    require(health.connected) { "DB health failed: ${health.status} - ${health.message}" }
    println("DB Health: ${health.status} (${health.message}), languages=${health.languageCount}")

    val migrations: List<String> = transaction {
        SchemaMigrationsTable.selectAll().map { row -> row[SchemaMigrationsTable.id] }
    }
    println("Applied migrations: $migrations")
    require("v4_curriculum_schema_004" in migrations) { "v4_curriculum_schema_004 was not applied!" }

    val enrollmentInfo = transaction {
        val deLangId = LanguagesTable.selectAll()
            .where { LanguagesTable.code eq "de" }
            .single()[LanguagesTable.id].value
        val row = UserLanguageEnrollmentsTable.selectAll()
            .where {
                (UserLanguageEnrollmentsTable.languageId eq deLangId) and
                    (UserLanguageEnrollmentsTable.difficulty eq "beginner")
            }
            .first()
        Triple(
            row[UserLanguageEnrollmentsTable.id].value,
            row[UserLanguageEnrollmentsTable.currentChapterNumber],
            row[UserLanguageEnrollmentsTable.currentLessonNumber],
        )
    }
    val (enrollmentId, curCh, curLesson) = enrollmentInfo
    println("Verified German Beginner enrollment=$enrollmentId (preserved progress: ch=$curCh, lesson=$curLesson)")

    val gemini = GeminiLessonService(env)
    gemini.ensureTenChapterBlueprint(enrollmentId, "de", "German", "beginner", 1)

    val ch1Row = transaction {
        ChaptersTable.selectAll()
            .where { (ChaptersTable.enrollmentId eq enrollmentId) and (ChaptersTable.chapterNumber eq 1) }
            .single()
    }
    val ch2Row = transaction {
        ChaptersTable.selectAll()
            .where { (ChaptersTable.enrollmentId eq enrollmentId) and (ChaptersTable.chapterNumber eq 2) }
            .single()
    }
    CurriculumPlannerService.ensureLessonsForChapter(
        ch1Row[ChaptersTable.id].value,
        ch1Row[ChaptersTable.title],
        ch1Row[ChaptersTable.chapterType],
        1,
        ch1Row[ChaptersTable.cefrLevel],
    )
    CurriculumPlannerService.ensureLessonsForChapter(
        ch2Row[ChaptersTable.id].value,
        ch2Row[ChaptersTable.title],
        ch2Row[ChaptersTable.chapterType],
        2,
        ch2Row[ChaptersTable.cefrLevel],
    )

    val ch1Lessons = transaction {
        LessonsTable.selectAll()
            .where { LessonsTable.chapterId eq ch1Row[ChaptersTable.id].value }
            .orderBy(LessonsTable.lessonNumber, SortOrder.ASC)
            .toList()
    }
    val ch2Lessons = transaction {
        LessonsTable.selectAll()
            .where { LessonsTable.chapterId eq ch2Row[ChaptersTable.id].value }
            .orderBy(LessonsTable.lessonNumber, SortOrder.ASC)
            .toList()
    }

    println("\n=== CHAPTER 1 (${ch1Row[ChaptersTable.title]}, ${ch1Row[ChaptersTable.cefrLevel]}) LESSONS 1..10 ===")
    ch1Lessons.take(10).forEach { l ->
        println("  L${l[LessonsTable.lessonNumber]} | ${l[LessonsTable.lessonArchetype]} | ${l[LessonsTable.title]} | completed=${l[LessonsTable.isCompleted]}")
    }

    println("\n=== CHAPTER 2 (${ch2Row[ChaptersTable.title]}, ${ch2Row[ChaptersTable.cefrLevel]}) LESSONS 1..5 ===")
    ch2Lessons.take(5).forEach { l ->
        println("  L${l[LessonsTable.lessonNumber]} | ${l[LessonsTable.lessonArchetype]} | ${l[LessonsTable.title]}")
    }

    // Programmatic title & archetype assertions
    val ch1Titles = ch1Lessons.map { it[LessonsTable.title] }
    val ch2Titles = ch2Lessons.map { it[LessonsTable.title] }
    require(ch1Titles.distinct().size == 15) { "Duplicate lesson titles in Ch1: $ch1Titles" }
    require(ch2Titles.distinct().size == 15) { "Duplicate lesson titles in Ch2: $ch2Titles" }
    require((ch1Titles intersect ch2Titles.toSet()).isEmpty()) { "Ch1 and Ch2 share identical titles!" }
    require(ch1Lessons.none { it[LessonsTable.lessonArchetype] == "MIXED_PRACTICE" }) { "Found MIXED_PRACTICE in Ch1!" }
    require(ch1Lessons.take(10).map { it[LessonsTable.lessonArchetype] }.distinct().size >= 8) {
        "Expected >= 8 distinct archetypes in Ch1 L1..10"
    }

    // Generate & inspect Chapter 1 Lessons 1, 2, 6, 7 + Chapter 2 Lesson 1
    val targetSlots = listOf(
        1 to ch1Lessons.first { it[LessonsTable.lessonNumber] == 1 },
        1 to ch1Lessons.first { it[LessonsTable.lessonNumber] == 2 },
        1 to ch1Lessons.first { it[LessonsTable.lessonNumber] == 6 },
        1 to ch1Lessons.first { it[LessonsTable.lessonNumber] == 7 },
        2 to ch2Lessons.first { it[LessonsTable.lessonNumber] == 1 },
    )

    val seenPromptSets = mutableMapOf<String, Set<String>>()
    println("\n=== GENERATED EXERCISES SAMPLE (CH1 L1, L2, L6, L7 & CH2 L1) ===")
    targetSlots.forEach { (chNum, lRow) ->
        delay(2500L)
        val lNum = lRow[LessonsTable.lessonNumber]
        val chRow = if (chNum == 1) ch1Row else ch2Row
        val payload = gemini.getOrGenerateLesson(
            enrollmentId = enrollmentId,
            lessonId = lRow[LessonsTable.id].value,
            chapterId = chRow[ChaptersTable.id].value,
            languageCode = "de",
            languageName = "German",
            difficultyTier = "beginner",
            chapterNumber = chNum,
            chapterTitle = chRow[ChaptersTable.title],
            chapterType = chRow[ChaptersTable.chapterType],
            cefrLevel = chRow[ChaptersTable.cefrLevel],
            lessonNumber = lNum,
            focusArea = lRow[LessonsTable.focusArea],
            introducedVocab = emptyList(),
        )
        require(payload.schemaVersion == CACHE_SCHEMA_VERSION) { "Expected schemaVersion=$CACHE_SCHEMA_VERSION" }
        require(payload.exercises.size >= 6) { "Expected >= 6 exercises for Ch$chNum L$lNum" }

        val label = "Ch$chNum-L$lNum"
        println("\n[$label] ${lRow[LessonsTable.lessonArchetype]} — ${lRow[LessonsTable.title]} (${payload.exercises.size} exercises)")
        payload.exercises.take(2).forEachIndexed { idx, ex ->
            println("   Ex${idx + 1} [${ex.type} | ${ex.direction}]: prompt='${ex.resolvedPrompt()}' -> answer='${ex.resolvedExpectedAnswer()}'")
        }

        val normPrompts = GeminiLessonService.extractPromptsForDedup(payload.exercises).toSet()
        seenPromptSets.forEach { (prevLabel, prevPrompts) ->
            val overlap = normPrompts intersect prevPrompts
            require(overlap.isEmpty()) {
                "Duplicate prompts found between $prevLabel and $label: $overlap"
            }
        }
        seenPromptSets[label] = normPrompts
    }

    println("\nPHASE 1 LIVE VERIFICATION PASSED: ZERO duplicate titles, distinct archetypes, ZERO duplicate prompts across lessons & chapters!")
    DatabaseFactory.close()
}
