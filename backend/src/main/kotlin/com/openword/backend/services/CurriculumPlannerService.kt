package com.openword.backend.services

import com.openword.backend.db.ChaptersTable
import com.openword.backend.db.LessonsTable
import com.openword.backend.models.CACHE_SCHEMA_VERSION
import com.openword.backend.models.TenChapterUnitBlueprintDto
import com.openword.backend.models.UnitChapterPlanDto
import com.openword.backend.models.UnitLessonPlanDto
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.util.UUID

data class ChapterBlueprint(
    val chapterNumber: Int,
    val title: String,
    val description: String,
    val chapterType: String, // "standard" | "grammar"
    val difficultyTier: String,
    val cefrLevel: String,
    val targetWordCountRange: String,
)

data class LessonSlotSpec(
    val lessonNumber: Int,
    val sectionNumber: Int,
    val title: String,
    val microTopic: String,
    val archetype: String,
    val focusArea: String,
    val targetWords: List<String> = emptyList(),
)

object CurriculumPlannerService {

    private val plannerJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    object Archetype {
        const val VOCAB_INTRO = "VOCAB_INTRO"
        const val MIXED_PRACTICE = "MIXED_PRACTICE"
        const val LISTENING_LAB = "LISTENING_LAB"
        const val READING_CORNER = "READING_CORNER"
        const val CONVERSATION_DRILL = "CONVERSATION_DRILL"
        const val GRAMMAR_BUILDER = "GRAMMAR_BUILDER"
        const val STORY_DIALOGUE = "STORY_DIALOGUE"
        const val SPEED_REVIEW = "SPEED_REVIEW"
        const val CHAPTER_CHECKPOINT = "CHAPTER_CHECKPOINT"
    }

    private val standardThemesBeginner = listOf(
        "First Greetings & Polite Hellos",
        "Names, Introductions & Countries",
        "Numbers 1–20 & Counting",
        "Essential Drinks & Cafe Basics",
        "Everyday Foods & Ordering",
        "Family Members & Home Ties",
        "Days of the Week & Daily Time",
        "Simple Questions & Yes/No Replies",
        "Colors, Sizes & Describing Things",
        "Neighborhood Places & Streets",
        "Getting Around & Public Transit",
        "Weather & Today's Forecast",
        "Morning Routines & Habits",
        "Rooms & Common Home Objects",
        "Hobbies, Music & Free Time",
        "Shopping, Prices & Paying",
        "Clothing & Everyday Style",
        "Work, School & Daily Roles",
        "Expressing Likes & Favorites",
        "Making Plans for Tonight",
        "Restaurant Table & Polite Requests",
        "Body Parts & Feeling Well",
        "Pharmacy & Simple Needs",
        "Animals, Nature & Outdoors",
        "Phone Calls & Quick Messages",
        "Hotel Check-In & Room Needs",
        "Airport & Train Departures",
        "Talking About Yesterday",
        "Weekend Plans & Future Intent",
        "Polite Etiquette & Warm Goodbyes",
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
        "City Living, Housing & Neighbors",
        "Finance, Banking & Everyday Decisions",
        "Career Goals & Project Updates",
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
        val ch = chapterNumber.coerceAtLeast(1)
        return when (difficulty.lowercase()) {
            "beginner" -> when {
                ch <= 30 -> "Pre-A1"
                ch <= 100 -> "A1"
                ch <= 200 -> "A2"
                ch <= 320 -> "B1"
                ch <= 430 -> "B2"
                ch <= 500 -> "C1"
                else -> "C1+"
            }
            "intermediate" -> when {
                ch <= 120 -> "B1"
                ch <= 300 -> "B2"
                ch <= 430 -> "C1"
                else -> "C2"
            }
            "advanced" -> when {
                ch <= 200 -> "C1"
                ch <= 400 -> "C2"
                else -> "C2+"
            }
            else -> when {
                ch <= 200 -> "C2"
                else -> "C2+"
            }
        }
    }

    fun wordCountRangeForChapter(difficulty: String, chapterNumber: Int): String {
        val ch = chapterNumber.coerceAtLeast(1)
        return when (difficulty.lowercase()) {
            "beginner" -> when {
                ch <= 30 -> "1-3 words"
                ch <= 100 -> "3-5 words"
                ch <= 200 -> "5-8 words"
                ch <= 320 -> "7-12 words"
                ch <= 430 -> "10-16 words"
                else -> "12-22 words"
            }
            "intermediate" -> when {
                ch <= 120 -> "6-11 words"
                ch <= 300 -> "9-15 words"
                ch <= 430 -> "12-20 words"
                else -> "15-26 words"
            }
            "advanced" -> when {
                ch <= 200 -> "12-20 words"
                ch <= 400 -> "15-26 words"
                else -> "18-32 words"
            }
            else -> when {
                ch <= 200 -> "15-25 words"
                ch <= 350 -> "18-30 words"
                else -> "20-36 words"
            }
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
            val wordRange = wordCountRangeForChapter(normalizedDiff, chNum)
            val unitIndex = ((chNum - 1) / 10) + 1

            if (grammar) {
                val topic = grammarTopics[((chNum / 6) - 1).mod(grammarTopics.size)]
                ChapterBlueprint(
                    chapterNumber = chNum,
                    title = "Grammar Mastery: $topic",
                    description = "Dedicated 6th-level syntax & grammar deep-dive for $languageName ($cefr, $wordRange) consolidating Levels ${chNum - 5}–${chNum - 1}.",
                    chapterType = "grammar",
                    difficultyTier = normalizedDiff,
                    cefrLevel = cefr,
                    targetWordCountRange = wordRange,
                )
            } else {
                val standardIndex = (chNum - 1) - ((chNum - 1) / 6)
                val cycle = standardIndex / themePool.size
                val theme = themePool[standardIndex.mod(themePool.size)]
                val suffix = if (cycle == 0) "" else " • Part ${cycle + 1}"
                ChapterBlueprint(
                    chapterNumber = chNum,
                    title = "$theme$suffix",
                    description = "Unit $unitIndex $languageName communication, listening, reading, and speaking at $cefr ($wordRange).",
                    chapterType = "standard",
                    difficultyTier = normalizedDiff,
                    cefrLevel = cefr,
                    targetWordCountRange = wordRange,
                )
            }
        }
    }

    fun defaultLessonSlotsForChapter(
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        cefrLevel: String,
    ): List<LessonSlotSpec> {
        val isGrammar = chapterType == "grammar" || isGrammarChapter(chapterNumber)
        return if (isGrammar) {
            listOf(
                LessonSlotSpec(1, 1, "Rule Blueprint", "Core grammar pattern introduction ($cefrLevel)", Archetype.GRAMMAR_BUILDER, "Pattern breakdown & examples for $chapterTitle"),
                LessonSlotSpec(2, 1, "Form Recognition", "Distinguishing endings, particles, or word order", Archetype.MIXED_PRACTICE, "Guided recognition of grammatical forms"),
                LessonSlotSpec(3, 1, "Clause Builder", "Assembling short clauses step by step", Archetype.GRAMMAR_BUILDER, "Word-order & conjugation assembly"),
                LessonSlotSpec(4, 1, "Grammar by Ear", "Hearing grammatical markers in spoken phrases", Archetype.LISTENING_LAB, "Audio recognition of structural cues"),
                LessonSlotSpec(5, 1, "Section 1 Sprint", "Fast check on core rule mechanics", Archetype.SPEED_REVIEW, "Timed-style recall of Section 1 rules"),
                LessonSlotSpec(6, 2, "Expanded Rules", "Negation, questions, and modifier placement", Archetype.GRAMMAR_BUILDER, "Secondary grammar structures & agreement"),
                LessonSlotSpec(7, 2, "Grammar in Context", "Reading short realistic notes highlighting the rule", Archetype.READING_CORNER, "Contextual passage & rule comprehension"),
                LessonSlotSpec(8, 2, "Cloze Transformations", "Fill-in-the-blank inflection & syntax drills", Archetype.MIXED_PRACTICE, "Precision cloze & translation practice"),
                LessonSlotSpec(9, 2, "Spoken Syntax Lab", "Dictation & listening with 0.55x Snail clarity", Archetype.LISTENING_LAB, "Spoken syntax comprehension & typing"),
                LessonSlotSpec(10, 2, "Dialogue Practice", "Applying the grammar rule in real exchanges", Archetype.CONVERSATION_DRILL, "Interactive situational replies"),
                LessonSlotSpec(11, 3, "Spot the Mistake", "Detecting & fixing subtle grammar errors", Archetype.GRAMMAR_BUILDER, "Error-spotting & rule correction"),
                LessonSlotSpec(12, 3, "Applied Reading", "Multi-sentence reading with combined structures", Archetype.READING_CORNER, "Connected reading comprehension"),
                LessonSlotSpec(13, 3, "Fluency Grammar Mix", "Rapid bidirectional grammar synthesis", Archetype.SPEED_REVIEW, "Cross-pattern production review"),
                LessonSlotSpec(14, 3, "Story in Action", "Multi-turn dialogue applying chapter syntax", Archetype.STORY_DIALOGUE, "Conversational story comprehension"),
                LessonSlotSpec(15, 3, "Grammar Mastery Check", "Final chapter-wide syntax checkpoint", Archetype.CHAPTER_CHECKPOINT, "Comprehensive assessment for Level $chapterNumber"),
            )
        } else {
            listOf(
                LessonSlotSpec(1, 1, "Key Words Intro", "First foundational vocabulary for $chapterTitle", Archetype.VOCAB_INTRO, "Introduce core words & pronunciation ($cefrLevel)"),
                LessonSlotSpec(2, 1, "Active Phrase Start", "Combining core words into short natural chunks", Archetype.MIXED_PRACTICE, "Word recognition & bidirectional phrases"),
                LessonSlotSpec(3, 1, "Quick Exchange", "Short question-and-answer patterns", Archetype.CONVERSATION_DRILL, "Polite everyday prompts and replies"),
                LessonSlotSpec(4, 1, "Listening Lab I", "Recognizing key theme words in spoken audio", Archetype.LISTENING_LAB, "Normal & 0.55x Snail listening drills"),
                LessonSlotSpec(5, 1, "Section 1 Sprint", "Consolidating Section 1 vocabulary & order", Archetype.SPEED_REVIEW, "Rapid recall across Lessons 1–4"),
                LessonSlotSpec(6, 2, "Word Expansion", "New verbs, descriptors, and connecting phrases", Archetype.VOCAB_INTRO, "Second vocabulary cluster for $chapterTitle"),
                LessonSlotSpec(7, 2, "Reading Corner I", "Signs, chats, or notes with word/phrase glosses", Archetype.READING_CORNER, "Interactive reading passage & meaning check"),
                LessonSlotSpec(8, 2, "Both-Way Translation", "Switching smoothly between English & target", Archetype.MIXED_PRACTICE, "Bidirectional translation & pair matching"),
                LessonSlotSpec(9, 2, "Listening Lab II", "Longer spoken phrases & dictation practice", Archetype.LISTENING_LAB, "Audio comprehension & sentence assembly"),
                LessonSlotSpec(10, 2, "Real-World Scenario", "Using today's language in an everyday situation", Archetype.CONVERSATION_DRILL, "Practical situational dialogue & speaking"),
                LessonSlotSpec(11, 3, "Pattern Spotlight", "How sentences snap together in this topic", Archetype.GRAMMAR_BUILDER, "Contextual syntax & fill-in-the-blank drills"),
                LessonSlotSpec(12, 3, "Reading Corner II", "Deeper short passage integrating full chapter", Archetype.READING_CORNER, "Passage comprehension & vocabulary nuance"),
                LessonSlotSpec(13, 3, "Fluency Mixer", "Fast recall combining all chapter expressions", Archetype.SPEED_REVIEW, "Mixed active production & error spotting"),
                LessonSlotSpec(14, 3, "Mini-Story Dialogue", "4–6 turn animated conversation & questions", Archetype.STORY_DIALOGUE, "Multi-turn character story comprehension"),
                LessonSlotSpec(15, 3, "Level $chapterNumber Checkpoint", "Final synthesis of vocabulary, audio & syntax", Archetype.CHAPTER_CHECKPOINT, "End-of-level mastery checkpoint"),
            )
        }
    }

    fun buildDeterministicTenChapterBlueprint(
        languageName: String,
        difficulty: String,
        blockStart: Int,
        blockEnd: Int,
    ): TenChapterUnitBlueprintDto {
        val chapters = buildChapterBlueprints(languageName, difficulty, blockStart, blockEnd).map { bp ->
            val slots = defaultLessonSlotsForChapter(bp.chapterNumber, bp.title, bp.chapterType, bp.cefrLevel)
            UnitChapterPlanDto(
                chapterNumber = bp.chapterNumber,
                themeTitle = bp.title,
                description = bp.description,
                vocabCluster = emptyList(),
                lessons = slots.map { slot ->
                    UnitLessonPlanDto(
                        lessonNumber = slot.lessonNumber,
                        title = slot.title,
                        microTopic = slot.microTopic,
                        archetype = slot.archetype,
                        targetWords = slot.targetWords,
                    )
                },
            )
        }
        return TenChapterUnitBlueprintDto(
            blockStartChapter = blockStart,
            blockEndChapter = blockEnd,
            chapters = chapters,
        )
    }

    fun applyUnitBlueprintToEnrollment(
        enrollmentId: UUID,
        blueprint: TenChapterUnitBlueprintDto,
    ) {
        if (blueprint.chapters.isEmpty()) return
        transaction {
            blueprint.chapters.forEach { chPlan ->
                val chRow = ChaptersTable.selectAll()
                    .where {
                        (ChaptersTable.enrollmentId eq enrollmentId) and
                            (ChaptersTable.chapterNumber eq chPlan.chapterNumber)
                    }
                    .singleOrNull() ?: return@forEach

                val chId = chRow[ChaptersTable.id].value
                val chType = chRow[ChaptersTable.chapterType]
                val cefr = chRow[ChaptersTable.cefrLevel]
                val chCompleted = chRow[ChaptersTable.isCompleted]
                val cleanTitle = chPlan.themeTitle.trim().take(90).ifBlank { chRow[ChaptersTable.title] }
                val cleanDesc = chPlan.description.trim().take(220).ifBlank { chRow[ChaptersTable.description] }
                val metaElem = plannerJson.encodeToJsonElement(UnitChapterPlanDto.serializer(), chPlan)

                ChaptersTable.update({ ChaptersTable.id eq chId }) {
                    if (!chCompleted) {
                        it[title] = cleanTitle
                        it[description] = cleanDesc
                    }
                    it[syllabusMetadata] = metaElem
                }

                ensureLessonsForChapterInternal(
                    chapterId = chId,
                    chapterNumber = chPlan.chapterNumber,
                    chapterTitle = cleanTitle,
                    chapterType = chType,
                    cefrLevel = cefr,
                    plannedLessons = chPlan.lessons,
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
                this[ChaptersTable.targetWordCountRange] = bp.targetWordCountRange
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
                this[ChaptersTable.targetWordCountRange] = bp.targetWordCountRange
                this[ChaptersTable.isCompleted] = false
                this[ChaptersTable.lessonsCompletedCount] = 0
            }
        }
    }

    fun ensureLessonsForChapter(
        chapterId: UUID,
        chapterTitle: String,
        chapterType: String,
        chapterNumber: Int = 1,
        cefrLevel: String = "Pre-A1",
    ) {
        transaction {
            val chRow = ChaptersTable.selectAll().where { ChaptersTable.id eq chapterId }.singleOrNull()
            val planned = chRow?.get(ChaptersTable.syllabusMetadata)?.let { meta ->
                runCatching { plannerJson.decodeFromJsonElement(UnitChapterPlanDto.serializer(), meta).lessons }.getOrNull()
            }.orEmpty()

            ensureLessonsForChapterInternal(
                chapterId = chapterId,
                chapterNumber = chRow?.get(ChaptersTable.chapterNumber) ?: chapterNumber,
                chapterTitle = chRow?.get(ChaptersTable.title) ?: chapterTitle,
                chapterType = chRow?.get(ChaptersTable.chapterType) ?: chapterType,
                cefrLevel = chRow?.get(ChaptersTable.cefrLevel) ?: cefrLevel,
                plannedLessons = planned,
            )
        }
    }

    private fun ensureLessonsForChapterInternal(
        chapterId: UUID,
        chapterNumber: Int,
        chapterTitle: String,
        chapterType: String,
        cefrLevel: String,
        plannedLessons: List<UnitLessonPlanDto>,
    ) {
        val defaultSlots = defaultLessonSlotsForChapter(chapterNumber, chapterTitle, chapterType, cefrLevel)
        val byNum = plannedLessons.associateBy { it.lessonNumber }
        val existingRows = LessonsTable
            .selectAll()
            .where { LessonsTable.chapterId eq chapterId }
            .orderBy(LessonsTable.lessonNumber, SortOrder.ASC)
            .associateBy { it[LessonsTable.lessonNumber] }

        val missing = defaultSlots.filter { it.lessonNumber !in existingRows }
        if (missing.isNotEmpty()) {
            LessonsTable.batchInsert(missing, shouldReturnGeneratedValues = false) { slot ->
                val plan = byNum[slot.lessonNumber]
                val finalTitle = plan?.title?.trim()?.takeIf { it.isNotBlank() } ?: slot.title
                val finalTopic = plan?.microTopic?.trim()?.takeIf { it.isNotBlank() } ?: slot.microTopic
                val finalArchetype = normalizeArchetype(plan?.archetype, slot.archetype)
                val finalWords = plan?.targetWords?.filter { it.isNotBlank() } ?: slot.targetWords

                this[LessonsTable.chapterId] = chapterId
                this[LessonsTable.sectionNumber] = slot.sectionNumber
                this[LessonsTable.lessonNumber] = slot.lessonNumber
                this[LessonsTable.title] = finalTitle
                this[LessonsTable.focusArea] = finalTopic
                this[LessonsTable.lessonArchetype] = finalArchetype
                this[LessonsTable.microTopic] = finalTopic
                this[LessonsTable.targetVocabJson] = finalWords
                this[LessonsTable.cacheSchemaVersion] = CACHE_SCHEMA_VERSION
                this[LessonsTable.isCompleted] = false
                this[LessonsTable.bestAccuracy] = 0
            }
        }

        // Upgrade any uncompleted legacy v1/v2 lesson shells so their titles/archetypes/microTopics are distinct
        defaultSlots.forEach { slot ->
            val existing = existingRows[slot.lessonNumber] ?: return@forEach
            val isStaleShell = !existing[LessonsTable.isCompleted] &&
                (existing[LessonsTable.cacheSchemaVersion] < CACHE_SCHEMA_VERSION || existing[LessonsTable.microTopic].isBlank())
            if (isStaleShell) {
                val plan = byNum[slot.lessonNumber]
                val finalTitle = plan?.title?.trim()?.takeIf { it.isNotBlank() } ?: slot.title
                val finalTopic = plan?.microTopic?.trim()?.takeIf { it.isNotBlank() } ?: slot.microTopic
                val finalArchetype = normalizeArchetype(plan?.archetype, slot.archetype)
                val finalWords = plan?.targetWords?.filter { it.isNotBlank() } ?: slot.targetWords

                LessonsTable.update({ LessonsTable.id eq existing[LessonsTable.id].value }) {
                    it[sectionNumber] = slot.sectionNumber
                    it[title] = finalTitle
                    it[focusArea] = finalTopic
                    it[lessonArchetype] = finalArchetype
                    it[microTopic] = finalTopic
                    if (finalWords.isNotEmpty()) {
                        it[targetVocabJson] = finalWords
                    }
                    if (existing[LessonsTable.cacheSchemaVersion] < CACHE_SCHEMA_VERSION) {
                        it[exercisesJson] = null
                        it[cacheSchemaVersion] = CACHE_SCHEMA_VERSION
                    }
                }
            }
        }
    }

    private fun normalizeArchetype(candidate: String?, fallback: String): String {
        val valid = setOf(
            Archetype.VOCAB_INTRO,
            Archetype.MIXED_PRACTICE,
            Archetype.LISTENING_LAB,
            Archetype.READING_CORNER,
            Archetype.CONVERSATION_DRILL,
            Archetype.GRAMMAR_BUILDER,
            Archetype.STORY_DIALOGUE,
            Archetype.SPEED_REVIEW,
            Archetype.CHAPTER_CHECKPOINT,
        )
        val upper = candidate?.trim()?.uppercase()
        return if (upper != null && upper in valid) upper else fallback
    }
}
