package com.openword.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ChapterSummaryDto(
    val id: String,
    val chapterNumber: Int,
    val title: String,
    val description: String,
    val chapterType: String, // "standard" | "grammar"
    val difficultyTier: String,
    val cefrLevel: String,
    val isCompleted: Boolean,
    val lessonsCompletedCount: Int,
    val totalQuestionsAnswered: Int = 0,
    val totalCorrectFirstTry: Int = 0,
    val isUnlocked: Boolean,
)

@Serializable
data class ChaptersPageDto(
    val enrollmentId: String,
    val languageCode: String,
    val languageName: String,
    val nativeName: String,
    val isRtl: Boolean,
    val difficulty: String,
    val currentChapterNumber: Int,
    val currentLessonNumber: Int,
    val totalChaptersUnlocked: Int,
    val offset: Int,
    val limit: Int,
    val page: Int = 1,
    val pageSize: Int = 60,
    val hasMore: Boolean = false,
    val chapters: List<ChapterSummaryDto>,
)

@Serializable
data class LessonItemDto(
    val id: String,
    val sectionNumber: Int,
    val lessonNumber: Int,
    val title: String,
    val focusArea: String,
    val isCompleted: Boolean,
    val bestAccuracy: Int,
    val isUnlocked: Boolean,
)

@Serializable
data class GuidebookRuleDto(
    val title: String,
    val explanation: String,
    val exampleTarget: String,
    val exampleTransliteration: String? = null,
    val exampleEnglish: String,
)

@Serializable
data class ChapterGuidebookDto(
    val summary: String,
    val rules: List<GuidebookRuleDto> = emptyList(),
)

@Serializable
data class ChapterDetailDto(
    val chapter: ChapterSummaryDto,
    val lessons: List<LessonItemDto>,
    val guidebook: ChapterGuidebookDto,
)

@Serializable
data class DialogueTurnDto(
    val speaker: String,
    val targetLine: String,
    val transliteration: String? = null,
    val englishLine: String,
)

@Serializable
data class MatchPairDto(
    val id: String,
    val left: String,
    val right: String,
)

@Serializable
data class WordGlossDto(
    val word: String,
    val transliteration: String? = null,
    val meaning: String,
    val partOfSpeech: String? = null,
)

@Serializable
data class QuestionGuideDto(
    val title: String,
    val hint: String,
    val patternExample: String? = null,
    val keyRule: String? = null,
)

@Serializable
data class ExerciseDto(
    val id: String,
    val type: String,
    val instruction: String,
    val prompt: String,
    val promptTransliteration: String? = null,
    val ttsText: String? = null,
    val options: List<String> = emptyList(),
    val wordBank: List<String> = emptyList(),
    val pairs: List<MatchPairDto> = emptyList(),
    val dialogue: List<DialogueTurnDto> = emptyList(),
    val correctAnswer: String,
    val acceptedAnswers: List<String> = emptyList(),
    val grammarNote: String? = null,
    val newWordTarget: String? = null,
    val newWordTransliteration: String? = null,
    val newWordMeaning: String? = null,
    val newWordPartOfSpeech: String? = null,
    val newWordUsageExample: String? = null,
    val newWordUsageEnglish: String? = null,
    val microGrammarTitle: String? = null,
    val microGrammarBody: String? = null,
    val microGrammarExample: String? = null,
    val wordBreakdown: List<WordGlossDto> = emptyList(),
    val questionGuide: QuestionGuideDto? = null,
    val taughtWords: List<String> = emptyList(),
)

@Serializable
data class LessonDetailDto(
    val enrollmentId: String,
    val languageCode: String,
    val languageName: String,
    val nativeName: String,
    val isRtl: Boolean,
    val ttsLocale: String,
    val difficulty: String,
    val chapterNumber: Int,
    val chapterTitle: String,
    val chapterType: String,
    val cefrLevel: String,
    val lessonNumber: Int,
    val sectionNumber: Int,
    val lessonTitle: String,
    val focusArea: String,
    val guidebook: ChapterGuidebookDto,
    val exercises: List<ExerciseDto>,
)

@Serializable
data class MistakeReportItemDto(
    val promptText: String,
    val correctAnswer: String,
    val grammarNote: String? = null,
)

@Serializable
data class CompleteLessonRequestDto(
    val enrollmentId: String,
    val chapterNumber: Int,
    val lessonNumber: Int,
    val accuracy: Int,
    val mistakes: List<MistakeReportItemDto> = emptyList(),
    val maxAnswerStreakInLesson: Int = 0,
    val firstTryCorrectCount: Int = 0,
    val totalQuestionsCount: Int = 0,
    val isPerfectLesson: Boolean = false,
)

@Serializable
data class CompleteLessonResponseDto(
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

@Serializable
data class ExplainMistakeRequestDto(
    val languageName: String,
    val promptText: String,
    val userAnswer: String,
    val correctAnswer: String,
    val grammarNote: String? = null,
)

@Serializable
data class ExplainMistakeResponseDto(
    val explanation: String,
)

@Serializable
data class ExtendCurriculumRequestDto(
    val enrollmentId: String,
)

@Serializable
data class ExtendCurriculumResponseDto(
    val newTotalChaptersUnlocked: Int,
    val addedFrom: Int,
    val addedTo: Int,
    val activeEnrollment: EnrollmentDto? = null,
)

@Serializable
data class AddEnrollmentRequestDto(
    val languageCode: String,
    val difficulty: String,
)


