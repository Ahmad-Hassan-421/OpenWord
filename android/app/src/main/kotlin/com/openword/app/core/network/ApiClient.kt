package com.openword.app.core.network

import android.os.Build
import com.openword.app.BuildConfig
import com.openword.app.core.config.AppConfig
import com.openword.app.core.model.ApiErrorDto
import com.openword.app.core.storage.SessionStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

@Serializable
private data class RefreshTokenPayload(val refreshToken: String)

@Serializable
private data class RefreshTokenResponse(val token: String = "", val refreshToken: String = "")

object ApiClient {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    private val refreshLock = Any()

    fun create(sessionStore: SessionStore): OpenWordApi {
        val baseUrl = AppConfig.apiBaseUrl.trimEnd('/') + "/"
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("Cookie")
        }

        val refreshClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        val authenticator = Authenticator { _: Route?, response: Response ->
            if (response.request.header("X-Refresh-Attempted") != null) return@Authenticator null
            if (response.request.url.encodedPath.contains("/auth/login") ||
                response.request.url.encodedPath.contains("/auth/refresh") ||
                response.request.url.encodedPath.contains("/auth/signup")
            ) {
                return@Authenticator null
            }
            val currentRefresh = sessionStore.getRefreshToken() ?: return@Authenticator null
            synchronized(refreshLock) {
                val latestToken = sessionStore.getToken()
                val reqToken = response.request.header("Authorization")?.removePrefix("Bearer ")?.trim()
                if (!latestToken.isNullOrBlank() && latestToken != reqToken) {
                    return@synchronized response.request.newBuilder()
                        .header("Authorization", "Bearer $latestToken")
                        .header("X-Refresh-Attempted", "1")
                        .build()
                }
                val body = json.encodeToString(RefreshTokenPayload(currentRefresh))
                    .toRequestBody("application/json".toMediaType())
                val refreshReq = Request.Builder()
                    .url("${baseUrl}api/auth/refresh")
                    .post(body)
                    .header("X-App-Version", AppConfig.versionName)
                    .header("X-App-Platform", "android")
                    .build()
                val newPair = runCatching {
                    refreshClient.newCall(refreshReq).execute().use { res ->
                        if (!res.isSuccessful) return@use null
                        val raw = res.body?.string().orEmpty()
                        json.decodeFromString<RefreshTokenResponse>(raw)
                    }
                }.getOrNull()

                if (newPair == null || newPair.token.isBlank() || newPair.refreshToken.isBlank()) {
                    sessionStore.clearSession()
                    return@synchronized null
                }
                sessionStore.saveToken(newPair.token)
                sessionStore.saveRefreshToken(newPair.refreshToken)
                response.request.newBuilder()
                    .header("Authorization", "Bearer ${newPair.token}")
                    .header("X-Refresh-Attempted", "1")
                    .build()
            }
        }

        val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(120).ifBlank { "Android device" }

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .authenticator(authenticator)
            .addInterceptor { chain ->
                val token = sessionStore.getToken()
                val reqBuilder = chain.request().newBuilder()
                    .header("X-App-Version", AppConfig.versionName)
                    .header("X-App-Platform", "android")
                    .header("X-Supports-Refresh", "1")
                    .header("X-Device-Label", deviceLabel)
                if (!token.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(RetryInterceptor())
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenWordApi::class.java)
    }

    fun extractErrorMessage(throwable: Throwable): String {
        if (throwable is HttpException) {
            val body = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull()
            if (!body.isNullOrBlank()) {
                val parsed = runCatching { json.decodeFromString<ApiErrorDto>(body) }.getOrNull()
                if (parsed != null && parsed.message.isNotBlank()) return parsed.message
            }
            return if (throwable.code() == 429) {
                "Too many requests. Please wait a moment and try again."
            } else {
                "Server error (${throwable.code()})"
            }
        }
        return throwable.toApiError().message
    }
}
