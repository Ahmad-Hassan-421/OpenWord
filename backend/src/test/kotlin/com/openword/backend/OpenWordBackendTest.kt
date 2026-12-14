package com.openword.backend

import com.openword.backend.config.EnvConfig
import com.openword.backend.security.PasswordValidator
import com.openword.backend.services.CurriculumPlannerService
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenWordBackendTest {

    @Test
    fun `curriculum planner enforces 5+1 grammar loop across 1 to 600 levels`() {
        val initial500 = CurriculumPlannerService.buildChapterBlueprints("Spanish", "beginner", 1, 500)
        assertEquals(500, initial500.size)

        val extended100 = CurriculumPlannerService.buildChapterBlueprints("Spanish", "beginner", 501, 600)
        assertEquals(100, extended100.size)

        val all600 = initial500 + extended100
        all600.forEach { ch ->
            if (ch.chapterNumber % 6 == 0) {
                assertEquals("grammar", ch.chapterType, "Level ${ch.chapterNumber} must be grammar")
            } else {
                assertEquals("standard", ch.chapterType, "Level ${ch.chapterNumber} must be standard")
            }
        }
    }

    @Test
    fun `password validator enforces strong password rules`() {
        assertNotNull(PasswordValidator.validatePassword("short"))
        assertNotNull(PasswordValidator.validatePassword("alllowercase1!"))
        assertNotNull(PasswordValidator.validatePassword("ALLUPPERCASE1!"))
        assertNotNull(PasswordValidator.validatePassword("NoDigitsHere!"))
        assertNotNull(PasswordValidator.validatePassword("NoSpecial123"))
        assertNull(PasswordValidator.validatePassword("OpenWord2026!"))
    }

    @Test
    fun `username validator checks format boundaries`() {
        assertNull(PasswordValidator.validateUsername("alex_learns"))
        assertNotNull(PasswordValidator.validateUsername("ab"))
        assertNotNull(PasswordValidator.validateUsername("bad-handle!"))
        assertTrue(PasswordValidator.isValidEmail("learner@gmail.com"))
        assertFalse(PasswordValidator.isValidEmail("not-an-email"))
    }

    @Test
    fun `root endpoint responds running`() = testApplication {
        val testEnv = EnvConfig(
            appName = "OpenWord",
            port = 8080,
            appEnv = "test",
            databaseUrl = "",
            databaseUser = "",
            databasePassword = "",
            geminiApiKey = "",
            geminiModel = "gemini-2.5-flash",
            brevoApiKey = "",
            brevoSenderEmail = "",
            brevoSenderName = "OpenWord",
            jwtSecret = "test-jwt-secret",
            cronSecret = "test-cron-secret",
            adminEmail = "admin@openword.test",
            firebaseServiceAccountBase64 = "",
            missingKeys = listOf("DATABASE_URL"),
        )
        application {
            openWordModule(testEnv)
        }
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("OpenWord"))

        val headRoot = client.head("/")
        assertEquals(HttpStatusCode.OK, headRoot.status)

        val headHealth = client.head("/health")
        assertEquals(HttpStatusCode.ServiceUnavailable, headHealth.status)
    }
}
