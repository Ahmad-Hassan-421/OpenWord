package com.openword.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class UpdateProfileRequestDto(
    val displayName: String,
    val avatarUrl: String? = null,
    val resetAvatarToDefault: Boolean = false,
    val timezone: String? = null,
)

@Serializable
data class ChangePasswordRequestDto(
    val currentPassword: String,
    val newPassword: String,
)

@Serializable
data class CreateDifficultyRequestDto(
    val enrollmentId: String,
    val requestedDifficulty: String,
    val reason: String? = null,
)

@Serializable
data class DifficultyChangeRequestDto(
    val id: String,
    val userId: String,
    val userDisplayName: String,
    val userUsername: String,
    val userEmail: String,
    val enrollmentId: String,
    val languageName: String,
    val currentDifficulty: String,
    val requestedDifficulty: String,
    val currentChapterAtRequest: Int,
    val reason: String? = null,
    val status: String,
    val adminNote: String? = null,
    val reviewedAt: String? = null,
    val createdAt: String,
)

@Serializable
data class AdminDecisionRequestDto(
    val adminNote: String? = null,
)

@Serializable
data class AppUpdateInfoDto(
    val hasRelease: Boolean = false,
    val latestVersion: String = "1.0.0",
    val releaseTitle: String = "",
    val releaseNotes: String = "",
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0,
    val publishedAt: String? = null,
    val releasePageUrl: String = "",
)
