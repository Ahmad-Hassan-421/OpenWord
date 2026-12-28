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

enum class ThemePreference(val storageValue: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System"),
    ;

    companion object {
        fun fromStorage(raw: String?): ThemePreference =
            entries.firstOrNull { it.storageValue == raw } ?: DARK
    }
}

class SessionStore(context: Context) {
    private val settingsPrefs: SharedPreferences =
        context.getSharedPreferences("openword_preferences", Context.MODE_PRIVATE)

    private val securePrefs: SharedPreferences? = runCatching {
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
    }.getOrNull()

    // Non-sensitive fallback only for UI cache/settings; tokens are NEVER stored in plain prefs.
    private val cachePrefs: SharedPreferences = securePrefs ?: settingsPrefs

    fun saveToken(token: String) {
        securePrefs?.edit()?.putString(KEY_JWT, token)?.apply()
    }

    fun getToken(): String? = securePrefs?.getString(KEY_JWT, null)?.takeIf { it.isNotBlank() }

    fun saveRefreshToken(token: String) {
        securePrefs?.edit()?.putString(KEY_REFRESH_TOKEN, token)?.apply()
    }

    fun getRefreshToken(): String? =
        securePrefs?.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun clearToken() {
        securePrefs?.edit()
            ?.remove(KEY_JWT)
            ?.remove(KEY_REFRESH_TOKEN)
            ?.apply()
    }

    fun saveSessionSnapshot(
        user: UserSummary,
        enrollments: List<EnrollmentDto>,
        activeEnrollment: EnrollmentDto?,
    ) {
        runCatching {
            val userJson = ApiClient.json.encodeToString(user)
            val enrollmentsJson = ApiClient.json.encodeToString(enrollments)
            cachePrefs.edit()
                .putString(KEY_CACHED_USER, userJson)
                .putString(KEY_CACHED_ENROLLMENTS, enrollmentsJson)
                .putString(KEY_CACHED_ACTIVE_ENROLLMENT_ID, activeEnrollment?.id ?: "")
                .apply()
        }
    }

    fun getCachedUser(): UserSummary? {
        val raw = cachePrefs.getString(KEY_CACHED_USER, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { ApiClient.json.decodeFromString<UserSummary>(raw) }.getOrNull()
    }

    fun getCachedEnrollments(): List<EnrollmentDto> {
        val raw = cachePrefs.getString(KEY_CACHED_ENROLLMENTS, null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching { ApiClient.json.decodeFromString<List<EnrollmentDto>>(raw) }.getOrDefault(emptyList())
    }

    fun getCachedActiveEnrollment(): EnrollmentDto? {
        val list = getCachedEnrollments()
        if (list.isEmpty()) return null
        val activeId = cachePrefs.getString(KEY_CACHED_ACTIVE_ENROLLMENT_ID, null)?.takeIf { it.isNotBlank() }
        return list.firstOrNull { it.id == activeId } ?: list.firstOrNull { it.isActive } ?: list.firstOrNull()
    }

    fun clearSession() {
        clearToken()
        cachePrefs.edit()
            .remove(KEY_CACHED_USER)
            .remove(KEY_CACHED_ENROLLMENTS)
            .remove(KEY_CACHED_ACTIVE_ENROLLMENT_ID)
            .apply()
        settingsPrefs.edit()
            .remove(KEY_CACHED_USER)
            .remove(KEY_CACHED_ENROLLMENTS)
            .remove(KEY_CACHED_ACTIVE_ENROLLMENT_ID)
            .apply()
    }

    fun savePendingFcmToken(token: String) {
        securePrefs?.edit()?.putString(KEY_FCM, token)?.apply()
    }

    fun getPendingFcmToken(): String? = securePrefs?.getString(KEY_FCM, null)?.takeIf { it.isNotBlank() }

    fun isSoundEnabled(): Boolean = settingsPrefs.getBoolean(KEY_SOUND, cachePrefs.getBoolean(KEY_SOUND, true))

    fun setSoundEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun isHapticsEnabled(): Boolean = settingsPrefs.getBoolean(KEY_HAPTICS, true)

    fun setHapticsEnabled(enabled: Boolean) {
        settingsPrefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    fun getThemePreference(): ThemePreference =
        ThemePreference.fromStorage(settingsPrefs.getString(KEY_THEME, ThemePreference.DARK.storageValue))

    fun setThemePreference(pref: ThemePreference) {
        settingsPrefs.edit().putString(KEY_THEME, pref.storageValue).apply()
    }

    fun getDailyProgress(userId: String): DailyProgress {
        val raw = cachePrefs.getString(KEY_DAILY_PROGRESS + userId, null) ?: return DailyProgress()
        return runCatching { ApiClient.json.decodeFromString<DailyProgress>(raw) }.getOrDefault(DailyProgress())
    }

    fun saveDailyProgress(userId: String, progress: DailyProgress) {
        cachePrefs.edit().putString(KEY_DAILY_PROGRESS + userId, ApiClient.json.encodeToString(progress)).apply()
    }

    /** The version whose update prompt was put off, and when. */
    fun getSnoozedUpdate(): Pair<String, Long> =
        settingsPrefs.getString(KEY_SNOOZED_UPDATE, null).orEmpty() to
            settingsPrefs.getLong(KEY_SNOOZED_UPDATE_AT, 0L)

    fun snoozeUpdate(version: String, now: Long) {
        settingsPrefs.edit().putString(KEY_SNOOZED_UPDATE, version).putLong(KEY_SNOOZED_UPDATE_AT, now).apply()
    }

    fun hasPromptedNotificationPermission(): Boolean =
        settingsPrefs.getBoolean(KEY_NOTIF_PROMPTED, false)

    fun setPromptedNotificationPermission() {
        settingsPrefs.edit().putBoolean(KEY_NOTIF_PROMPTED, true).apply()
    }

    // ---- Widget & Smart Notification state (Steps 4, 5, 6, 8) ----
    fun getWidgetStreak(): Int = settingsPrefs.getInt(KEY_WIDGET_STREAK, 0)
    fun getWidgetLessonsToday(): Int = settingsPrefs.getInt(KEY_WIDGET_LESSONS_TODAY, 0)
    fun getWidgetPlayedDates(): Set<String> =
        settingsPrefs.getStringSet(KEY_WIDGET_PLAYED_DATES, emptySet()).orEmpty().toSet()

    fun getWidgetProgressHint(): String =
        settingsPrefs.getString(KEY_WIDGET_PROGRESS_HINT, "your next lesson") ?: "your next lesson"

    fun saveWidgetSnapshot(streak: Int, lessonsToday: Int, progressHint: String, playedTodayDate: String? = null) {
        val dates = getWidgetPlayedDates().toMutableSet()
        if (!playedTodayDate.isNullOrBlank()) {
            dates.add(playedTodayDate)
            // Keep last 14 days only
            while (dates.size > 14) {
                dates.minOrNull()?.let(dates::remove)
            }
        }
        settingsPrefs.edit()
            .putInt(KEY_WIDGET_STREAK, streak)
            .putInt(KEY_WIDGET_LESSONS_TODAY, lessonsToday)
            .putString(KEY_WIDGET_PROGRESS_HINT, progressHint)
            .putStringSet(KEY_WIDGET_PLAYED_DATES, dates)
            .apply()
    }

    fun nextFunMessageIndex(total: Int): Int {
        val idx = settingsPrefs.getInt(KEY_FUN_MSG_INDEX, 0) % total
        settingsPrefs.edit().putInt(KEY_FUN_MSG_INDEX, (idx + 1) % total).apply()
        return idx
    }

    fun recordLessonHour(hour: Int) {
        val list = getRecentLessonHours().toMutableList()
        list.add(hour.coerceIn(0, 23))
        val trimmed = list.takeLast(14)
        settingsPrefs.edit().putString(KEY_LESSON_HOURS, trimmed.joinToString(",")).apply()
    }

    fun getRecentLessonHours(): List<Int> =
        settingsPrefs.getString(KEY_LESSON_HOURS, "").orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }

    companion object {
        private const val KEY_JWT = "jwt_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_FCM = "fcm_token"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_THEME = "theme_preference"
        private const val KEY_DAILY_PROGRESS = "daily_progress_"
        private const val KEY_SNOOZED_UPDATE = "snoozed_update"
        private const val KEY_SNOOZED_UPDATE_AT = "snoozed_update_at"
        private const val KEY_NOTIF_PROMPTED = "notif_prompted"
        private const val KEY_CACHED_USER = "cached_user_json"
        private const val KEY_CACHED_ENROLLMENTS = "cached_enrollments_json"
        private const val KEY_CACHED_ACTIVE_ENROLLMENT_ID = "cached_active_enrollment_id"
        private const val KEY_WIDGET_STREAK = "widget_streak"
        private const val KEY_WIDGET_LESSONS_TODAY = "widget_lessons_today"
        private const val KEY_WIDGET_PLAYED_DATES = "widget_played_dates"
        private const val KEY_WIDGET_PROGRESS_HINT = "widget_progress_hint"
        private const val KEY_FUN_MSG_INDEX = "fun_msg_index"
        private const val KEY_LESSON_HOURS = "recent_lesson_hours"
    }
}
