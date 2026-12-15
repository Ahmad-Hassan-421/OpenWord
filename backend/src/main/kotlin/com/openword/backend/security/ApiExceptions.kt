package com.openword.backend.security

import kotlinx.serialization.Serializable

@Serializable
data class UniformErrorResponse(
    val success: Boolean = false,
    val code: String,
    val error: String = code,
    val message: String,
    val retryAfterSeconds: Long? = null,
    val nextRefillAt: String? = null,
)

sealed class OpenWordException(
    val code: String,
    override val message: String,
    val httpStatusCode: Int,
    val retryAfterSeconds: Long? = null,
    val nextRefillAt: String? = null,
) : RuntimeException(message)

class ValidationException(message: String, code: String = "VALIDATION_ERROR") :
    OpenWordException(code, message, 400)

class UnauthorizedException(message: String = "Authentication required.", code: String = "UNAUTHORIZED") :
    OpenWordException(code, message, 401)

class ForbiddenException(message: String = "You do not have permission to perform this action.", code: String = "FORBIDDEN") :
    OpenWordException(code, message, 403)

class NotFoundException(message: String = "Requested resource was not found.", code: String = "NOT_FOUND") :
    OpenWordException(code, message, 404)

class ConflictException(message: String, code: String = "CONFLICT") :
    OpenWordException(code, message, 409)

class GeminiRateLimitException(
    retryAfterSeconds: Long,
    nextRefillAt: String,
    message: String = "AI tutor quota reached. Please wait for the short recharge countdown.",
) : OpenWordException(
    code = "GEMINI_QUOTA_EXCEEDED",
    message = message,
    httpStatusCode = 429,
    retryAfterSeconds = retryAfterSeconds,
    nextRefillAt = nextRefillAt,
)

class LessonGenerationException(
    message: String = "Could not generate a unique lesson right now. Please tap Retry.",
    code: String = "LESSON_GENERATION_UNAVAILABLE",
    httpStatusCode: Int = 503,
) : OpenWordException(code, message, httpStatusCode)
