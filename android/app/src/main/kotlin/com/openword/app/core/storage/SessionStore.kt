package com.openword.app.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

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

    fun savePendingFcmToken(token: String) {
        prefs.edit().putString(KEY_FCM, token).apply()
    }

    fun getPendingFcmToken(): String? = prefs.getString(KEY_FCM, null)?.takeIf { it.isNotBlank() }

    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun hasPromptedNotificationPermission(): Boolean = prefs.getBoolean(KEY_NOTIF_PROMPTED, false)

    fun setPromptedNotificationPermission() {
        prefs.edit().putBoolean(KEY_NOTIF_PROMPTED, true).apply()
    }

    companion object {
        private const val KEY_JWT = "jwt_token"
        private const val KEY_FCM = "fcm_token"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_NOTIF_PROMPTED = "notif_prompted"
    }
}
