package com.openword.app.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.network.ApiClient
import com.openword.app.core.progress.DailyProgress
import kotlinx.serialization.encodeToString

class SessionStore(context: Context) {
    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "openword_secure_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrElse {
        context.getSharedPreferences("openword_session_fallback", Context.MODE_PRIVATE)
    }

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_JWT, token).apply()
    }

    fun getToken(): String? = prefs.getString(KEY_JWT, null)?.takeIf { it.isNotBlank() }

    fun clearToken() {
        prefs.edit().remove(KEY_JWT).apply()
    }

    fun saveSessionSnapshot(
        user: UserSummary,
        enrollments: List<EnrollmentDto>,
        activeEnrollment: EnrollmentDto?,
    ) {
        runCatching {
            val userJson = ApiClient.json.encodeToString(user)
            val enrollmentsJson = ApiClient.json.encodeToString(enrollments)
            prefs.edit()
                .putString(KEY_CACHED_USER, userJson)
                .putString(KEY_CACHED_ENROLLMENTS, enrollmentsJson)
                .putString(KEY_CACHED_ACTIVE_ENROLLMENT_ID, activeEnrollment?.id ?: "")
                .apply()
        }
    }

    fun getCachedUser(): UserSummary? {
        val raw = prefs.getString(KEY_CACHED_USER, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { ApiClient.json.decodeFromString<UserSummary>(raw) }.getOrNull()
    }

    fun getCachedEnrollments(): List<EnrollmentDto> {
        val raw = prefs.getString(KEY_CACHED_ENROLLMENTS, null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching { ApiClient.json.decodeFromString<List<EnrollmentDto>>(raw) }.getOrDefault(emptyList())
    }

    fun getCachedActiveEnrollment(): EnrollmentDto? {
        val list = getCachedEnrollments()
        if (list.isEmpty()) return null
        val activeId = prefs.getString(KEY_CACHED_ACTIVE_ENROLLMENT_ID, null)?.takeIf { it.isNotBlank() }
        return list.firstOrNull { it.id == activeId } ?: list.firstOrNull { it.isActive } ?: list.firstOrNull()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_JWT)
            .remove(KEY_CACHED_USER)
            .remove(KEY_CACHED_ENROLLMENTS)
            .remove(KEY_CACHED_ACTIVE_ENROLLMENT_ID)
            .apply()
    }

    fun savePendingFcmToken(token: String) {
        prefs.edit().putString(KEY_FCM, token).apply()
    }

    fun getPendingFcmToken(): String? = prefs.getString(KEY_FCM, null)?.takeIf { it.isNotBlank() }

    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun getDailyProgress(userId: String): DailyProgress {
        val raw = prefs.getString(KEY_DAILY_PROGRESS + userId, null) ?: return DailyProgress()
        return runCatching { ApiClient.json.decodeFromString<DailyProgress>(raw) }.getOrDefault(DailyProgress())
    }

    fun saveDailyProgress(userId: String, progress: DailyProgress) {
        prefs.edit().putString(KEY_DAILY_PROGRESS + userId, ApiClient.json.encodeToString(progress)).apply()
    }

    /** The version whose update prompt was put off, and when. */
    fun getSnoozedUpdate(): Pair<String, Long> =
        prefs.getString(KEY_SNOOZED_UPDATE, null).orEmpty() to prefs.getLong(KEY_SNOOZED_UPDATE_AT, 0L)

    fun snoozeUpdate(version: String, now: Long) {
        prefs.edit().putString(KEY_SNOOZED_UPDATE, version).putLong(KEY_SNOOZED_UPDATE_AT, now).apply()
    }

    fun hasPromptedNotificationPermission(): Boolean = prefs.getBoolean(KEY_NOTIF_PROMPTED, false)

    fun setPromptedNotificationPermission() {
        prefs.edit().putBoolean(KEY_NOTIF_PROMPTED, true).apply()
    }

    companion object {
        private const val KEY_JWT = "jwt_token"
        private const val KEY_FCM = "fcm_token"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_DAILY_PROGRESS = "daily_progress_"
        private const val KEY_SNOOZED_UPDATE = "snoozed_update"
        private const val KEY_SNOOZED_UPDATE_AT = "snoozed_update_at"
        private const val KEY_NOTIF_PROMPTED = "notif_prompted"
        private const val KEY_CACHED_USER = "cached_user_json"
        private const val KEY_CACHED_ENROLLMENTS = "cached_enrollments_json"
        private const val KEY_CACHED_ACTIVE_ENROLLMENT_ID = "cached_active_enrollment_id"
    }
}
