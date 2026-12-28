package com.openword.app.core.network

import java.io.IOException
import kotlin.random.Random
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Retries safe/idempotent requests on transient failures with exponential backoff + jitter (SDPRG 03.17).
 * Never retries non-idempotent POST/PUT/PATCH/DELETE unless an `Idempotency-Key` header is present.
 */
class RetryInterceptor(
    private val maxRetries: Int = 2,
    private val baseDelayMs: Long = 350L,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
    private val jitter: () -> Long = { Random.nextLong(0L, 120L) },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!isRetryable(request)) return chain.proceed(request)

        var attempt = 0
        while (true) {
            try {
                val response = chain.proceed(request)
                if (!shouldRetryStatus(response.code) || attempt >= maxRetries) {
                    return response
                }
                val retryAfterMs = parseRetryAfterMs(response.header("Retry-After"))
                response.close()
                sleeper(retryAfterMs ?: backoffMs(attempt))
                attempt += 1
            } catch (io: IOException) {
                if (attempt >= maxRetries) throw io
                sleeper(backoffMs(attempt))
                attempt += 1
            }
        }
    }

    private fun isRetryable(request: Request): Boolean {
        val method = request.method.uppercase()
        if (method == "GET" || method == "HEAD") return true
        return !request.header("Idempotency-Key").isNullOrBlank()
    }

    private fun shouldRetryStatus(code: Int): Boolean = code == 429 || code in 502..504

    private fun backoffMs(attempt: Int): Long = (baseDelayMs shl attempt) + jitter()

    private fun parseRetryAfterMs(raw: String?): Long? {
        val seconds = raw?.trim()?.toLongOrNull() ?: return null
        return (seconds.coerceIn(1L, 10L)) * 1000L
    }
}
