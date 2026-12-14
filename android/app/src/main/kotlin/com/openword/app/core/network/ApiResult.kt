package com.openword.app.core.network

import kotlinx.serialization.Serializable
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class ApiErrorType {
    NO_INTERNET,
    TIMEOUT,
    GEMINI_QUOTA,
    UNAUTHORIZED,
    SERVER,
    UNEXPECTED,
}

@Serializable
data class UniformErrorEnvelope(
    val success: Boolean = false,
    val code: String = "",
    val error: String = "",
    val message: String = "",
    val retryAfterSeconds: Long? = null,
    val nextRefillAt: String? = null,
)

sealed interface ApiResult<out T> {
    data object Loading : ApiResult<Nothing>
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(
        val type: ApiErrorType,
        val message: String,
        val code: String? = null,
        val retryAfterSeconds: Long? = null,
        val nextRefillAt: String? = null,
    ) : ApiResult<Nothing>
}

fun Throwable.toApiError(): ApiResult.Error {
    return when (this) {
        is UnknownHostException -> ApiResult.Error(
            type = ApiErrorType.NO_INTERNET,
            message = "No internet connection. Check Wi-Fi or mobile data and retry.",
            code = "NO_INTERNET",
        )
        is SocketTimeoutException -> ApiResult.Error(
            type = ApiErrorType.TIMEOUT,
            message = "The OpenWord server took too long to respond. Please try again.",
            code = "TIMEOUT",
        )
        is IOException -> ApiResult.Error(
            type = ApiErrorType.NO_INTERNET,
            message = "Network connection interrupted. Please retry.",
            code = "NETWORK_IO",
        )
        is HttpException -> {
            val raw = runCatching { response()?.errorBody()?.string() }.getOrNull().orEmpty()
            val env = runCatching { ApiClient.json.decodeFromString<UniformErrorEnvelope>(raw) }.getOrNull()
            val code = env?.code?.ifBlank { env.error }.orEmpty()
            val msg = env?.message?.ifBlank { null } ?: "Server error (${code()})"
            when {
                code() == 429 && code == "GEMINI_QUOTA_EXCEEDED" -> ApiResult.Error(
                    type = ApiErrorType.GEMINI_QUOTA,
                    message = msg,
                    code = code,
                    retryAfterSeconds = env?.retryAfterSeconds ?: 60L,
                    nextRefillAt = env?.nextRefillAt,
                )
                code() == 401 -> ApiResult.Error(
                    type = ApiErrorType.UNAUTHORIZED,
                    message = msg,
                    code = code.ifBlank { "UNAUTHORIZED" },
                )
                else -> ApiResult.Error(
                    type = ApiErrorType.SERVER,
                    message = msg,
                    code = code.ifBlank { "HTTP_${code()}" },
                    retryAfterSeconds = env?.retryAfterSeconds,
                    nextRefillAt = env?.nextRefillAt,
                )
            }
        }
        else -> ApiResult.Error(
            type = ApiErrorType.UNEXPECTED,
            message = message ?: "Something unexpected happened.",
            code = "UNEXPECTED",
        )
    }
}

suspend inline fun <T> safeApiCall(crossinline block: suspend () -> T): ApiResult<T> {
    return try {
        ApiResult.Success(block())
    } catch (t: Throwable) {
        t.toApiError()
    }
}
