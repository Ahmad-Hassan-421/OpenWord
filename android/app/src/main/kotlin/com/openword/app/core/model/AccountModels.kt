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
    val userAvatarUrl: String? = null,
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

@Serializable
data class ContactSupportRequestDto(
    val name: String,
    val email: String,
    val subject: String,
    val message: String,
)

@Serializable
data class SupportInfoDto(
    val supportEmail: String = "",
    val appName: String = "OpenWord",
)

@Serializable
data class HardDeleteAccountRequestDto(
    val password: String,
    val confirmationText: String,
)

@Serializable
data class ArchivedUserDto(
    val id: String,
    val email: String,
    val displayName: String,
    val username: String,
    val totalXp: Int,
    val currentStreak: Int,
    val deletedAt: String,
)

@Serializable
data class PagedDifficultyRequestsDto(
    val items: List<DifficultyChangeRequestDto> = emptyList(),
    val page: Int = 1,
    val pageSize: Int = 25,
    val hasMore: Boolean = false,
)

@Serializable
data class AvatarUploadResponseDto(
    val avatarUrl: String,
    val user: UserSummary,
    val enrollments: List<EnrollmentDto> = emptyList(),
    val activeEnrollment: EnrollmentDto? = null,
)

@Serializable
data class FeatureFlagsDto(
    val communityEnabled: Boolean = true,
    val leaguesEnabled: Boolean = true,
    val avatarUploadsEnabled: Boolean = true,
    val dataExportEnabled: Boolean = true,
)

@Serializable
data class RemoteAppConfigDto(
    val minSupportedVersion: String = "1.0.0",
    val latestVersion: String? = null,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val featureFlags: FeatureFlagsDto = FeatureFlagsDto(),
)

@Serializable
data class NotificationPreferencesDto(
    val streakEmails: Boolean = true,
    val streakPushes: Boolean = true,
    val communityPushes: Boolean = true,
    val productEmails: Boolean = false,
)

@Serializable
data class InAppNotificationDto(
    val id: String = "",
    val category: String = "general",
    val title: String = "",
    val body: String = "",
    val deepLink: String? = null,
    val readAt: String? = null,
    val createdAt: String = "",
) {
    val isUnread: Boolean get() = readAt.isNullOrBlank()
}

@Serializable
data class NotificationsPageDto(
    val items: List<InAppNotificationDto> = emptyList(),
    val hasMore: Boolean = false,
    val unreadCount: Int = 0,
)

@Serializable
data class ActiveSessionDto(
    val id: String = "",
    val deviceLabel: String = "Android device",
    val platform: String = "android",
    val ipAddress: String? = null,
    val lastActiveAt: String = "",
    val createdAt: String = "",
    val isCurrent: Boolean = false,
)

@Serializable
data class DataExportRequestDto(
    val password: String,
)

