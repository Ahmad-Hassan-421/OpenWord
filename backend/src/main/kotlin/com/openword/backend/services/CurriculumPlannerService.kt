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
        // Section 1 Standard
        const val VOCAB_INTRO = "VOCAB_INTRO"
        const val WORD_BUILDER = "WORD_BUILDER"
        const val MICRO_GRAMMAR = "MICRO_GRAMMAR"
        const val LISTENING_LAB = "LISTENING_LAB"
        const val SECTION_REVIEW = "SECTION_REVIEW"

        // Section 2 Standard
        const val READING_CORNER = "READING_CORNER"
        const val LISTENING_DRILL = "LISTENING_DRILL"
        const val CONVERSATION_PRACTICE = "CONVERSATION_PRACTICE"
        const val READING_LISTENING_MIX = "READING_LISTENING_MIX"
        const val BIDIRECTIONAL_DRILL = "BIDIRECTIONAL_DRILL"

        // Section 3 Standard
        const val SCENARIO_PRACTICE = "SCENARIO_PRACTICE"
        const val SPEAKING_STUDIO = "SPEAKING_STUDIO"
        const val GRAMMAR_IN_CONTEXT = "GRAMMAR_IN_CONTEXT"
        const val DIALOGUE_STORY = "DIALOGUE_STORY"
        const val CHAPTER_CHECKPOINT = "CHAPTER_CHECKPOINT"

        // Dedicated Grammar Chapter
        const val GRAMMAR_RULE_INTRO = "GRAMMAR_RULE_INTRO"
        const val CONJUGATION_DRILL = "CONJUGATION_DRILL"
        const val CLOZE_BUILDER = "CLOZE_BUILDER"
        const val LISTENING_GRAMMAR = "LISTENING_GRAMMAR"
        const val EXPANDED_RULES = "EXPANDED_RULES"
        const val READING_GRAMMAR = "READING_GRAMMAR"
        const val SYNTAX_TRANSFORMS = "SYNTAX_TRANSFORMS"
        const val SPOKEN_SYNTAX_LAB = "SPOKEN_SYNTAX_LAB"
        const val SPOT_THE_MISTAKE = "SPOT_THE_MISTAKE"
        const val APPLIED_READING = "APPLIED_READING"

        // Legacy compatibility aliases
        const val MIXED_PRACTICE = "MIXED_PRACTICE"
        const val CONVERSATION_DRILL = "CONVERSATION_DRILL"
        const val GRAMMAR_BUILDER = "GRAMMAR_BUILDER"
        const val STORY_DIALOGUE = "STORY_DIALOGUE"
        const val SPEED_REVIEW = "SPEED_REVIEW"
    }

    fun trimWordSafe(raw: String, maxChars: Int): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        if (cleaned.length <= maxChars) return cleaned
        val cut = cleaned.substring(0, maxChars)
        val lastSpace = cut.lastIndexOf(' ')
        return if (lastSpace >= maxChars / 2) cut.substring(0, lastSpace).trimEnd(',', '&', '•', '-', ':') else cut
    }

    private fun extractShortThemeTag(chapterTitle: String): String {
        val cleaned = chapterTitle
            .removePrefix("Grammar Mastery:")
            .replace(Regex("\\(Unit \\d+\\)"), "")
            .replace(Regex("• Part \\d+"), "")
            .trim()
        val firstClause = cleaned.split("&", ",", "•", ":").firstOrNull()?.trim().orEmpty()
        val words = firstClause.split(" ").filter { it.isNotBlank() }.take(2)
        return words.joinToString(" ").ifBlank { "Core Topic" }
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
        val tag = extractShortThemeTag(chapterTitle)

        if (isGrammar) {
            return listOf(
                LessonSlotSpec(1, 1, "$tag Rules", "Introducing $tag rule foundations ($cefrLevel)", Archetype.GRAMMAR_RULE_INTRO, "Core pattern breakdown for $tag"),
                LessonSlotSpec(2, 1, "$tag Forms", "Recognizing endings, particles & word order", Archetype.CONJUGATION_DRILL, "Guided form recognition drills"),
                LessonSlotSpec(3, 1, "Clause Building", "Step-by-step clause construction for $tag", Archetype.CLOZE_BUILDER, "Sentence slot assembly & agreement"),
                LessonSlotSpec(4, 1, "Grammar by Ear", "Hearing $tag markers in spoken audio", Archetype.LISTENING_GRAMMAR, "Audio recognition of grammatical cues"),
                LessonSlotSpec(5, 1, "Rule Sprint I", "Fast recall across Section 1 grammar patterns", Archetype.SECTION_REVIEW, "Quick check on core mechanics"),
                LessonSlotSpec(6, 2, "Expanded $tag", "Negation, questions & modifier placement", Archetype.EXPANDED_RULES, "Secondary structure rules & contrasts"),
                LessonSlotSpec(7, 2, "Reading Grammar Note", "Short realistic note highlighting $tag", Archetype.READING_GRAMMAR, "Contextual passage & rule check"),
                LessonSlotSpec(8, 2, "Syntax Transforms", "Transforming statements & cloze accuracy", Archetype.SYNTAX_TRANSFORMS, "Precision inflection & rewrite drills"),
                LessonSlotSpec(9, 2, "Spoken Syntax Lab", "Slow 0.55x dictation & grammar listening", Archetype.SPOKEN_SYNTAX_LAB, "Spoken syntax comprehension"),
                LessonSlotSpec(10, 2, "Live Grammar Chat", "Applying $tag naturally in dialogue", Archetype.CONVERSATION_PRACTICE, "Situational replies using today's grammar"),
                LessonSlotSpec(11, 3, "Spot the Mistake", "Detecting & fixing subtle errors in $tag", Archetype.SPOT_THE_MISTAKE, "Error spotting & correction"),
                LessonSlotSpec(12, 3, "Applied Reading", "Multi-sentence reading with combined forms", Archetype.APPLIED_READING, "Connected reading comprehension"),
                LessonSlotSpec(13, 3, "Both-Way Grammar", "Bidirectional production of $tag patterns", Archetype.BIDIRECTIONAL_DRILL, "Target <-> English syntax mastery"),
                LessonSlotSpec(14, 3, "Grammar Story", "4-turn interactive story showcasing $tag", Archetype.DIALOGUE_STORY, "Conversational story comprehension"),
                LessonSlotSpec(15, 3, "Level $chapterNumber Checkpoint", "Final synthesis of $tag mastery", Archetype.CHAPTER_CHECKPOINT, "Comprehensive checkpoint for Level $chapterNumber"),
            )
        }

        // Crisp custom 3-5 word titles for opening chapters, clean theme-specific titles for all others
        val titles: List<String> = when (chapterNumber) {
            1 -> listOf(
                "Hello & Goodbye",
                "Please & Thank You",
                "Greeting Word Order",
                "Audio Greeting Check",
                "Greetings Sprint",
                "Reading a Welcome Note",
                "Slow Audio Hellos",
                "Casual & Formal Hello",
                "Note & Voice Mix",
                "Both-Way Greetings",
                "First Cafe Hello",
                "Pronouncing Hellos",
                "Polite Address Cues",
                "Morning Greet Story",
                "Level 1 Checkpoint",
            )
            2 -> listOf(
                "Names & Origins",
                "My Name Is...",
                "Verb 'To Be' Intro",
                "Hearing Country Names",
                "Introductions Sprint",
                "Reading a Name Badge",
                "Slow Intro Phrases",
                "Meeting Someone New",
                "Badge & Audio Mix",
                "Both-Way Introductions",
                "Front Desk Check-In",
                "Speaking Your Origin",
                "Pronoun Order Tip",
                "New Neighbor Story",
                "Level 2 Checkpoint",
            )
            else -> listOf(
                "$tag Essentials",
                "Building $tag Phrases",
                "$tag Pattern Tip",
                "$tag Audio Lab",
                "$tag Section Review",
                "Reading $tag Notes",
                "Slow $tag Listening",
                "$tag Small Talk",
                "Read & Hear $tag",
                "Both-Way $tag",
                "Real-Life $tag",
                "Speaking $tag Aloud",
                "$tag Structure Check",
                "$tag Mini-Story",
                "Level $chapterNumber Checkpoint",
            )
        }

        return listOf(
            LessonSlotSpec(1, 1, titles[0], "Core words & sounds for $tag ($cefrLevel)", Archetype.VOCAB_INTRO, "Introduce foundational words & pronunciation"),
            LessonSlotSpec(2, 1, titles[1], "Combining new $tag words into simple phrases", Archetype.WORD_BUILDER, "Word bank & phrase assembly"),
            LessonSlotSpec(3, 1, titles[2], "Essential pattern rule for $tag", Archetype.MICRO_GRAMMAR, "Micro-grammar tip & guided examples"),
            LessonSlotSpec(4, 1, titles[3], "Audio recognition for $tag with Normal & 0.55x", Archetype.LISTENING_LAB, "Ear training & listening comprehension"),
            LessonSlotSpec(5, 1, titles[4], "Section 1 synthesis across Lessons 1–4", Archetype.SECTION_REVIEW, "Rapid recall & pair matching"),
            LessonSlotSpec(6, 2, titles[5], "Short reading passage on $tag with tap glosses", Archetype.READING_CORNER, "Interactive reading & comprehension"),
            LessonSlotSpec(7, 2, titles[6], "Spoken $tag sentences & slow 0.55x dictation", Archetype.LISTENING_DRILL, "Audio dictation & listening tray"),
            LessonSlotSpec(8, 2, titles[7], "Everyday polite exchanges around $tag", Archetype.CONVERSATION_PRACTICE, "Natural replies & situational prompts"),
            LessonSlotSpec(9, 2, titles[8], "Combined reading snippet & spoken audio check", Archetype.READING_LISTENING_MIX, "Cross-modal reading & listening"),
            LessonSlotSpec(10, 2, titles[9], "Switching Target <-> English cleanly for $tag", Archetype.BIDIRECTIONAL_DRILL, "Bidirectional translation drills"),
            LessonSlotSpec(11, 3, titles[10], "Practical real-life scenario using $tag", Archetype.SCENARIO_PRACTICE, "Applied real-world communication"),
            LessonSlotSpec(12, 3, titles[11], "Pronunciation & speaking check for $tag", Archetype.SPEAKING_STUDIO, "Speaking practice & fluency"),
            LessonSlotSpec(13, 3, titles[12], "Applied structure & spotting $tag mistakes", Archetype.GRAMMAR_IN_CONTEXT, "Contextual cloze & error fixing"),
            LessonSlotSpec(14, 3, titles[13], "4-turn interactive conversation story on $tag", Archetype.DIALOGUE_STORY, "Animated dialogue story & comprehension"),
            LessonSlotSpec(15, 3, titles[14], "Final synthesis of vocabulary, audio & syntax", Archetype.CHAPTER_CHECKPOINT, "End-of-level boss checkpoint"),
        )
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

        // Upgrade ALL existing lessons cleanly to latest distinct titles/archetypes/microTopics
        // while preserving completion state and bestAccuracy on already-completed lessons.
        defaultSlots.forEach { slot ->
            val existing = existingRows[slot.lessonNumber] ?: return@forEach
            val curTitle = existing[LessonsTable.title]
            val curArchetype = existing[LessonsTable.lessonArchetype]
            val isCompleted = existing[LessonsTable.isCompleted]
            val plan = byNum[slot.lessonNumber]
            val rawPlanTitle = plan?.title?.trim().orEmpty()
            val finalTitle = if (
                rawPlanTitle.isNotBlank() &&
                !rawPlanTitle.startsWith("Foundation ") &&
                !rawPlanTitle.startsWith("Practice ") &&
                !rawPlanTitle.startsWith("Mastery ")
            ) {
                trimWordSafe(rawPlanTitle, 44)
            } else {
                slot.title
            }
            val finalTopic = plan?.microTopic?.trim()?.takeIf { it.isNotBlank() } ?: slot.microTopic
            val finalArchetype = slot.archetype // Always enforce the structured 15-lesson archetype variety!
            val finalWords = plan?.targetWords?.filter { it.isNotBlank() } ?: slot.targetWords

            val needsUpgrade = existing[LessonsTable.cacheSchemaVersion] < CACHE_SCHEMA_VERSION ||
                existing[LessonsTable.microTopic].isBlank() ||
                curArchetype == Archetype.MIXED_PRACTICE ||
                curTitle.startsWith("Foundation ") ||
                curTitle.startsWith("Practice ") ||
                curTitle.startsWith("Mastery ") ||
                curTitle.startsWith("Level Checkpoint •") ||
                (!isCompleted && plan != null && (curTitle != finalTitle || existing[LessonsTable.microTopic] != finalTopic || curArchetype != finalArchetype))

            if (needsUpgrade) {
                LessonsTable.update({ LessonsTable.id eq existing[LessonsTable.id].value }) {
                    it[sectionNumber] = slot.sectionNumber
                    it[title] = finalTitle
                    it[focusArea] = finalTopic
                    it[lessonArchetype] = finalArchetype
                    it[microTopic] = finalTopic
                    if (finalWords.isNotEmpty()) {
                        it[targetVocabJson] = finalWords
                    }
                    if (!isCompleted && existing[LessonsTable.cacheSchemaVersion] < CACHE_SCHEMA_VERSION) {
                        it[exercisesJson] = null
                        it[cacheSchemaVersion] = CACHE_SCHEMA_VERSION
                    }
                }
            }
        }
    }

    fun backfillAllExistingChapterLessons() {
        transaction {
            val chapterIdsWithLessons = LessonsTable.selectAll()
                .map { it[LessonsTable.chapterId].value }
                .distinct()
            chapterIdsWithLessons.forEach { chId ->
                val chRow = ChaptersTable.selectAll().where { ChaptersTable.id eq chId }.singleOrNull() ?: return@forEach
                val planned = chRow[ChaptersTable.syllabusMetadata]?.let { meta ->
                    runCatching { plannerJson.decodeFromJsonElement(UnitChapterPlanDto.serializer(), meta).lessons }.getOrNull()
                }.orEmpty()
                ensureLessonsForChapterInternal(
                    chapterId = chId,
                    chapterNumber = chRow[ChaptersTable.chapterNumber],
                    chapterTitle = chRow[ChaptersTable.title],
                    chapterType = chRow[ChaptersTable.chapterType],
                    cefrLevel = chRow[ChaptersTable.cefrLevel],
                    plannedLessons = planned,
                )
            }
        }
    }

    private fun normalizeArchetype(candidate: String?, fallback: String): String {
        val valid = setOf(
            Archetype.VOCAB_INTRO,
            Archetype.WORD_BUILDER,
            Archetype.MICRO_GRAMMAR,
            Archetype.LISTENING_LAB,
            Archetype.SECTION_REVIEW,
            Archetype.READING_CORNER,
            Archetype.LISTENING_DRILL,
            Archetype.CONVERSATION_PRACTICE,
            Archetype.READING_LISTENING_MIX,
            Archetype.BIDIRECTIONAL_DRILL,
            Archetype.SCENARIO_PRACTICE,
            Archetype.SPEAKING_STUDIO,
            Archetype.GRAMMAR_IN_CONTEXT,
            Archetype.DIALOGUE_STORY,
            Archetype.CHAPTER_CHECKPOINT,
            Archetype.GRAMMAR_RULE_INTRO,
            Archetype.CONJUGATION_DRILL,
            Archetype.CLOZE_BUILDER,
            Archetype.LISTENING_GRAMMAR,
            Archetype.EXPANDED_RULES,
            Archetype.READING_GRAMMAR,
            Archetype.SYNTAX_TRANSFORMS,
            Archetype.SPOKEN_SYNTAX_LAB,
            Archetype.SPOT_THE_MISTAKE,
            Archetype.APPLIED_READING,
        )
        val upper = candidate?.trim()?.uppercase()
        return if (upper != null && upper in valid) upper else fallback
    }
}
