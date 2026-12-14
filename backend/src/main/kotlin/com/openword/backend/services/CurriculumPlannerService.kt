package com.openword.backend.services

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LessonsTable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import java.util.UUID

data class ChapterBlueprint(
    val chapterNumber: Int,
    val title: String,
    val description: String,
    val chapterType: String, // "standard" | "grammar"
    val difficultyTier: String,
    val cefrLevel: String,
)

object CurriculumPlannerService {

    private val standardThemesBeginner = listOf(
        "Foundational Sounds & Greetings",
        "Numbers, Time & Daily Rhythm",
        "Family, Friends & Introductions",
        "Cafes, Food & Ordering Naturally",
        "Navigating Streets & Transit",
        "Shopping, Prices & Polite Requests",
        "Weather, Seasons & Weekend Plans",
        "Home, Rooms & Everyday Objects",
        "Work, Studies & Daily Routines",
        "Health, Pharmacy & Expressing Needs",
        "Hobbies, Music & Free Time",
        "Travel Booking & Hotel Check-In",
        "Storytelling in Past Events",
        "Future Goals & Making Arrangements",
        "Culture, Etiquette & Idiomatic Replies",
    )

    private val standardThemesIntermediate = listOf(
        "Fluent Small Talk & Follow-Up Questions",
        "Expressing Opinions & Nuanced Agreement",
        "Workplace Collaboration & Scheduling",
        "Telling Vivid Stories & Anecdotes",
        "News, Media & Current Conversations",
        "Negotiating, Comparing & Persuading",
        "Cultural Idioms & Everyday Metaphors",
        "Travel Problem-Solving & Emergencies",
        "Social Invitations & Politeness Registers",
        "Technology, Remote Work & Digital Life",
        "Health, Fitness & Lifestyle Habits",
        "Cinema, Books & Critical Reviews",
    )

    private val standardThemesAdvanced = listOf(
        "Executive Briefings & Formal Rhetoric",
        "Subtle Irony, Humor & Tone Shifts",
        "Academic Debate & Counterarguments",
        "Legal, Civic & Policy Vocabulary",
        "Literature, Essays & Stylistic Precision",
        "Native-Speed Idiomatic Listening",
        "Cross-Cultural Pragmatics & Diplomacy",
        "Scientific & Technical Explanations",
        "Journalism, Editorials & Media Analysis",
        "Spontaneous Storytelling Under Pressure",
    )

    private val standardThemesFluent = listOf(
        "Regional Dialects & Colloquial Nuance",
        "Literary Subtext & Poetic Cadence",
        "High-Stakes Negotiation & Executive Eloquence",
        "Philosophical & Ethical Discourse",
        "Satire, Wit & Cultural References",
        "Precision Editing & Register Mastery",
        "Live Debate & Rhetorical Devices",
        "Historical Idioms & Classical Expressions",
    )

    private val grammarTopics = listOf(
        "Core Word Order & Sentence Architecture",
        "Present Tense Patterns & Agreement",
        "Pronouns, Particles & Case Foundations",
        "Negation, Questions & Modifiers",
        "Past Aspect, Imperfect & Perfect Contrast",
        "Future Tense, Intent & Modality",
        "Prepositions, Connectors & Subordinate Clauses",
        "Conditional Mood & Hypotheticals",
        "Passive Voice & Causative Structures",
        "Honorifics, Politeness & Register Grammar",
        "Relative Clauses & Complex Syntax",
        "Subjunctive Nuance & Discourse Markers",
    )

    fun isGrammarChapter(chapterNumber: Int): Boolean = chapterNumber % 6 == 0

    fun cefrForChapter(difficulty: String, chapterNumber: Int): String {
        val ratio = ((chapterNumber - 1).coerceAtLeast(0) % 500) / 500.0
        return when (difficulty.lowercase()) {
            "beginner" -> when {
                ratio < 0.16 -> "A1"
                ratio < 0.36 -> "A2"
                ratio < 0.60 -> "B1"
                ratio < 0.84 -> "B2"
                else -> "C1"
            }
            "intermediate" -> when {
                ratio < 0.30 -> "B1"
                ratio < 0.65 -> "B2"
                ratio < 0.88 -> "C1"
                else -> "C2"
            }
            "advanced" -> if (ratio < 0.55) "C1" else "C2"
            else -> "C2+"
        }
    }

    fun buildChapterBlueprints(
        languageName: String,
        difficulty: String,
        startChapter: Int,
        endChapter: Int,
    ): List<ChapterBlueprint> {
        val normalizedDiff = difficulty.lowercase()
        val themePool = when (normalizedDiff) {
            "intermediate" -> standardThemesIntermediate
            "advanced" -> standardThemesAdvanced
            "fluent" -> standardThemesFluent
            else -> standardThemesBeginner
        }

        return (startChapter..endChapter).map { chNum ->
            val grammar = isGrammarChapter(chNum)
            val cefr = cefrForChapter(normalizedDiff, chNum)
            val unitIndex = ((chNum - 1) / 6) + 1

            if (grammar) {
                val topic = grammarTopics[((chNum / 6) - 1).mod(grammarTopics.size)]
                ChapterBlueprint(
                    chapterNumber = chNum,
                    title = "Grammar Mastery: $topic",
                    description = "Dedicated 6th-level syntax & grammar deep-dive for $languageName ($cefr) consolidating Levels ${chNum - 5}–${chNum - 1}.",
                    chapterType = "grammar",
                    difficultyTier = normalizedDiff,
                    cefrLevel = cefr,
                )
            } else {
                val theme = themePool[(chNum - 1).mod(themePool.size)]
                ChapterBlueprint(
                    chapterNumber = chNum,
                    title = "$theme (Unit $unitIndex)",
                    description = "Practical $languageName communication, listening, reading, and speaking drills at $cefr ($normalizedDiff tier).",
                    chapterType = "standard",
                    difficultyTier = normalizedDiff,
                    cefrLevel = cefr,
                )
            }
        }
    }

    fun generateChaptersForEnrollment(
        enrollmentId: UUID,
        languageId: UUID,
        languageName: String,
        difficulty: String,
        startChapter: Int = 1,
        endChapter: Int = 500,
    ) {
        val blueprints = buildChapterBlueprints(languageName, difficulty, startChapter, endChapter)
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
        }
    }

    fun regenerateForwardChapters(
        enrollmentId: UUID,
        languageId: UUID,
        languageName: String,
        fromChapter: Int,
        toChapter: Int,
        newDifficulty: String,
    ) {
        if (fromChapter > toChapter) return
        val blueprints = buildChapterBlueprints(languageName, newDifficulty, fromChapter, toChapter)
        transaction {
            ChaptersTable.deleteWhere {
                (ChaptersTable.enrollmentId eq enrollmentId) and (ChaptersTable.chapterNumber greaterEq fromChapter)
            }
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
        }
    }

    fun ensureLessonsForChapter(
        chapterId: UUID,
        chapterTitle: String,
        chapterType: String,
    ) {
        transaction {
            val existingCount = LessonsTable
                .selectAll()
                .where { LessonsTable.chapterId eq chapterId }
                .count()
            if (existingCount >= 15L) return@transaction

            val existingNums = LessonsTable
                .selectAll()
                .where { LessonsTable.chapterId eq chapterId }
                .orderBy(LessonsTable.lessonNumber, SortOrder.ASC)
                .map { it[LessonsTable.lessonNumber] }
                .toSet()

            val isGrammar = chapterType == "grammar"
            val missing = (1..15).filter { it !in existingNums }
            if (missing.isEmpty()) return@transaction

            LessonsTable.batchInsert(missing, shouldReturnGeneratedValues = false) { lessonNum ->
                val section = ((lessonNum - 1) / 5) + 1 // 1..3
                val focus = when {
                    lessonNum == 15 -> if (isGrammar) "Grammar Mastery Dialogue & Final Assessment" else "Story Dialogue & Level Checkpoint"
                    section == 1 -> if (isGrammar) "Rule Breakdown & Pattern Recognition" else "Core Vocabulary & Guided Context"
                    section == 2 -> if (isGrammar) "Cloze Drills & Sentence Transformation" else "Listening, Speaking & Pair Drills"
                    else -> if (isGrammar) "Error Spotting & Production Mastery" else "Mixed Recall & Fluency Challenge"
                }
                val title = when (section) {
                    1 -> "Foundation $lessonNum"
                    2 -> "Practice $lessonNum"
                    else -> if (lessonNum == 15) "Level Checkpoint" else "Mastery $lessonNum"
                }

                this[LessonsTable.chapterId] = chapterId
                this[LessonsTable.sectionNumber] = section
                this[LessonsTable.lessonNumber] = lessonNum
                this[LessonsTable.title] = "$title • ${chapterTitle.take(28)}"
                this[LessonsTable.focusArea] = focus
                this[LessonsTable.isCompleted] = false
                this[LessonsTable.bestAccuracy] = 0
            }
        }
    }
}
