package com.openword.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class UserSummary(
    val id: String = "",
    val email: String = "",
    val displayName: String = "Learner",
    val username: String = "openword_learner",
    val avatarUrl: String? = null,
    val role: String = "user",
    val timezone: String = "UTC",
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val currentPerfectStreak: Int = 0,
    val bestPerfectStreak: Int = 0,
    val bestAnswerStreak: Int = 0,
    val lastLessonCompletedDate: String? = null,
    val totalXp: Int = 0,
    val onboardingCompleted: Boolean = false,
    val privacyPolicyAcceptedAt: String? = null,
    val privacyPolicyVersion: String = "1.0",
) {
    val isAdmin: Boolean get() = role.equals("admin", ignoreCase = true)
}

@Serializable
data class LanguageDto(
    val id: String = "",
    val code: String = "en",
    val name: String = "English",
    val nativeName: String = "English",
    val isRtl: Boolean = false,
    val ttsLocale: String = "en-US",
    val description: String = "",
)

@Serializable
data class EnrollmentDto(
    val id: String = "",
    val languageId: String = "",
    val languageCode: String = "en",
    val languageName: String = "English",
    val nativeName: String = "English",
    val isRtl: Boolean = false,
    val ttsLocale: String = "en-US",
    val difficulty: String = "beginner",
    val currentChapterNumber: Int = 1,
    val currentLessonNumber: Int = 1,
    val totalChaptersUnlocked: Int = 500,
    val languageXp: Int = 0,
    val isActive: Boolean = true,
)
