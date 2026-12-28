package com.openword.app.core

import com.openword.app.core.network.RetryInterceptor
import com.openword.app.core.security.DeviceSecurityCheck
import com.openword.app.core.storage.ThemePreference
import com.openword.app.core.util.Formatters
import com.openword.app.core.util.PiiMasker
import com.openword.app.core.util.Throttler
import com.openword.app.core.util.Validators
import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SdprgUtilsTest {

    @Test
    fun validatorsAcceptValidAndRejectInvalidInputs() {
        assertNull(Validators.emailError("learner@example.com"))
        assertNotNull(Validators.emailError("not-an-email"))
        assertNull(Validators.usernameError("atlas_2026"))
        assertNotNull(Validators.usernameError("ab"))
        assertNotNull(Validators.usernameError("bad name!"))
        assertNull(Validators.displayNameError("Atlas"))
        assertNotNull(Validators.displayNameError("A"))
        assertNull(Validators.passwordError("StrongPass1!"))
        assertNotNull(Validators.passwordError("weak"))
    }

    @Test
    fun piiMaskerRedactsEmailsTokensAndPhones() {
        assertEquals("a***@example.com", PiiMasker.maskEmail("alice@example.com"))
        assertEquals("********4567", PiiMasker.maskPhone("+92 300 123 4567"))
        val redacted = PiiMasker.redactText("Authorization: Bearer abc.def.ghi user alice@example.com")
        assertFalse(redacted.contains("abc.def.ghi"))
        assertFalse(redacted.contains("alice@example.com"))
        assertTrue(redacted.contains("Bearer [REDACTED]"))
        assertTrue(redacted.contains("a***@example.com"))
    }

    @Test
    fun formattersAndFuzzySearchWork() {
        assertEquals("950", Formatters.compactCount(950))
        assertEquals("1.2K", Formatters.compactCount(1200))
        assertEquals("1.5M", Formatters.compactCount(1_500_000))
        assertEquals("1.0 KB", Formatters.fileSize(1024L))
        assertEquals("1.0 MB", Formatters.fileSize(1_048_576L))

        assertTrue(Formatters.fuzzyMatches("accont", "Account Setup"))
        assertTrue(Formatters.fuzzyMatches("cafe", "Café Culture"))
        assertTrue(Formatters.fuzzyMatches("strk", "Streak Master"))
        assertFalse(Formatters.fuzzyMatches("zzzzz", "First Steps"))
    }

    @Test
    fun throttlerSuppressesRapidCallsWithinWindow() {
        var now = 1000L
        var count = 0
        val throttler = Throttler(windowMs = 500L, clock = { now })
        assertTrue(throttler.tryRun { count++ })
        now = 1200L
        assertFalse(throttler.tryRun { count++ })
        now = 1600L
        assertTrue(throttler.tryRun { count++ })
        assertEquals(2, count)
    }

    @Test
    fun deviceSecurityCheckDetectsSimulatedSuPath() {
        assertFalse(DeviceSecurityCheck.isLikelyRooted { false })
        assertTrue(DeviceSecurityCheck.isLikelyRooted { it == "/system/xbin/su" })
    }

    @Test
    fun themePreferenceRoundTripsSafely() {
        assertEquals(ThemePreference.LIGHT, ThemePreference.fromStorage("light"))
        assertEquals(ThemePreference.SYSTEM, ThemePreference.fromStorage("system"))
        assertEquals(ThemePreference.DARK, ThemePreference.fromStorage("unknown"))
    }

    @Test
    fun retryInterceptorRetriesGetOn503AndSucceeds() {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(RetryInterceptor(maxRetries = 2, baseDelayMs = 1L, sleeper = {}, jitter = { 0L }))
            .addInterceptor { chain ->
                calls++
                val code = if (calls == 1) 503 else 200
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("test")
                    .body("{}".toResponseBody())
                    .build()
            }
            .build()

        val response = client.newCall(Request.Builder().url("https://example.test/api/languages").build()).execute()
        assertEquals(200, response.code)
        assertEquals(2, calls)
    }

    @Test
    fun retryInterceptorDoesNotRetryNonIdempotentPostOn503() {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(RetryInterceptor(maxRetries = 2, baseDelayMs = 1L, sleeper = {}, jitter = { 0L }))
            .addInterceptor { chain ->
                calls++
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("unavailable")
                    .body("{}".toResponseBody())
                    .build()
            }
            .build()

        val req = Request.Builder()
            .url("https://example.test/api/community/posts")
            .post("{}".toRequestBody())
            .build()
        val response = client.newCall(req).execute()
        assertEquals(503, response.code)
        assertEquals(1, calls)
    }

    @Test
    fun retryInterceptorRetriesIdempotentPostOnIoException() {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(RetryInterceptor(maxRetries = 2, baseDelayMs = 1L, sleeper = {}, jitter = { 0L }))
            .addInterceptor { chain ->
                calls++
                if (calls == 1) throw IOException("transient")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("ok")
                    .body("{}".toResponseBody())
                    .build()
            }
            .build()

        val req = Request.Builder()
            .url("https://example.test/api/lessons/complete")
            .header("Idempotency-Key", "uuid-123")
            .post("{}".toRequestBody())
            .build()
        val response = client.newCall(req).execute()
        assertEquals(200, response.code)
        assertEquals(2, calls)
    }
}
