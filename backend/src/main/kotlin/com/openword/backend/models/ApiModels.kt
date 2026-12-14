package com.openword.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val error: String,
    val message: String,
)

@Serializable
data class ApiMessageResponse(
    val success: Boolean,
    val message: String,
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val displayName: String,
    val username: String,
    val avatarUrl: String?,
    val role: String,
    val timezone: String,
    val currentStreak: Int,
    val longestStreak: Int,
    val currentPerfectStreak: Int = 0,
    val bestPerfectStreak: Int = 0,
    val bestAnswerStreak: Int = 0,
    val lastLessonCompletedDate: String?,
    val totalXp: Int,
    val onboardingCompleted: Boolean,
    val privacyPolicyAcceptedAt: String? = null,
    val privacyPolicyVersion: String = "1.0",
)

@Serializable
data class LanguageDto(
    val id: String,
    val code: String,
    val name: String,
    val nativeName: String,
    val isRtl: Boolean,
    val ttsLocale: String,
    val description: String,
)

@Serializable
data class EnrollmentDto(
    val id: String,
    val languageId: String,
    val languageCode: String,
    val languageName: String,
    val nativeName: String,
    val isRtl: Boolean,
    val ttsLocale: String,
    val difficulty: String,
    val currentChapterNumber: Int,
    val currentLessonNumber: Int,
    val totalChaptersUnlocked: Int,
    val languageXp: Int,
    val isActive: Boolean,
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: UserDto,
    val enrollments: List<EnrollmentDto>,
    val activeEnrollment: EnrollmentDto?,
)

@Serializable
data class SignUpRequest(
    val email: String,
    val password: String,
    val displayName: String? = null,
    val timezone: String? = null,
    val privacyPolicyAccepted: Boolean = false,
    val privacyPolicyVersion: String = "1.0",
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    val timezone: String? = null,
)

@Serializable
data class CheckUsernameResponse(
    val username: String,
    val available: Boolean,
    val reason: String? = null,
)

@Serializable
data class RequestOtpRequest(
    val email: String,
)

@Serializable
data class VerifyOtpRequest(
    val email: String,
    val otp: String,
)

@Serializable
data class VerifyOtpResponse(
    val verified: Boolean,
    val resetToken: String,
)

@Serializable
data class ResetPasswordRequest(
    val resetToken: String,
    val newPassword: String,
)

@Serializable
data class CompleteOnboardingRequest(
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null,
    val languageCode: String,
    val difficulty: String,
    val timezone: String? = null,
)

@Serializable
data class RegisterFcmTokenRequest(
    val fcmToken: String,
)
