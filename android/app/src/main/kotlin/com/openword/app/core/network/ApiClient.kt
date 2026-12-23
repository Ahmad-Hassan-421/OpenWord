package com.openword.app.core.network

import com.openword.app.core.config.AppConfig
import com.openword.app.core.model.ApiErrorDto
import com.openword.app.core.storage.SessionStore
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun create(sessionStore: SessionStore): OpenWordApi {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = sessionStore.getToken()
                val reqBuilder = chain.request().newBuilder()
                if (!token.isNullOrBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(logging)
            .build()

        val baseUrl = AppConfig.apiBaseUrl.trimEnd('/') + "/"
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
                // The server explains why it rejected the lesson, which means nothing to a learner.
                if (parsed?.error == "LESSON_GENERATION_INVALID") return "This lesson couldn't be made just now. Tap Retry."
                if (parsed != null && parsed.message.isNotBlank()) return parsed.message
            }
            return "Server error (${throwable.code()})"
        }
        return throwable.toApiError().message
    }
}
