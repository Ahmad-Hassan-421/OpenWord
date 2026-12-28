package com.openword.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorDto(
    val error: String = "",
    val message: String = "Something went wrong.",
)

@Serializable
data class ApiMessageDto(
    val success: Boolean = false,
    val message: String = "",
)

@Serializable
data class AuthResponseDto(
    val token: String = "",
    val refreshToken: String = "",
    val sessionId: String = "",
    val user: UserSummary,
    val enrollments: List<EnrollmentDto> = emptyList(),
    val activeEnrollment: EnrollmentDto? = null,
)

@Serializable
data class SignUpRequestDto(
    val email: String,
    val password: String,
    val displayName: String? = null,
    val timezone: String? = null,
    val privacyPolicyAccepted: Boolean = false,
    val privacyPolicyVersion: String = "1.0",
)

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
    val timezone: String? = null,
)

@Serializable
data class CheckUsernameResponseDto(
    val username: String,
    val available: Boolean,
    val reason: String? = null,
)

@Serializable
data class RequestOtpRequestDto(
    val email: String,
)

@Serializable
data class VerifyOtpRequestDto(
    val email: String,
    val otp: String,
)

@Serializable
data class VerifyOtpResponseDto(
    val verified: Boolean,
    val resetToken: String,
)

@Serializable
data class ResetPasswordRequestDto(
    val resetToken: String,
    val newPassword: String,
)

@Serializable
data class CompleteOnboardingRequestDto(
    val displayName: String,
    val username: String,
    val avatarUrl: String? = null,
    val languageCode: String,
    val difficulty: String,
    val timezone: String? = null,
)

@Serializable
data class RegisterFcmTokenRequestDto(
    val fcmToken: String,
)
