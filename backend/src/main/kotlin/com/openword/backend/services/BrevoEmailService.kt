package com.openword.backend.services

import com.openword.backend.config.EnvConfig
import com.openword.backend.db.EmailLogsTable
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory
import java.time.LocalDate
import java.util.UUID

@Serializable
private data class BrevoSender(
    val email: String,
    val name: String,
)

@Serializable
private data class BrevoRecipient(
    val email: String,
    val name: String? = null,
)

@Serializable
private data class BrevoEmailPayload(
    val sender: BrevoSender,
    val to: List<BrevoRecipient>,
    val subject: String,
    val htmlContent: String,
)

class BrevoEmailService(
    private val envConfig: EnvConfig,
) {
    private val logger = LoggerFactory.getLogger(BrevoEmailService::class.java)

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    suspend fun sendWelcomeEmail(
        userId: UUID,
        toEmail: String,
        displayName: String,
        username: String,
    ): Boolean {
        val safeName = escapeHtml(displayName)
        val safeHandle = escapeHtml(username)
        val html = wrapEmailTemplate(
            eyebrow = "WELCOME TO OPENWORD",
            headline = "Your 500-Level Journey Begins, $safeName!",
            bodyHtml = """
                <p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
                    Welcome aboard <strong>OpenWord</strong>. Your learner profile <strong style="color:#1CC5DC;">@$safeHandle</strong> is now active across all 10 world languages.
                </p>
                <div style="background:#1C2340;border:1px solid #2A3359;border-radius:14px;padding:16px;margin:18px 0;">
                    <div style="color:#FBB03B;font-weight:700;font-size:13px;letter-spacing:0.6px;margin-bottom:8px;">HOW OPENWORD WORKS</div>
                    <ul style="margin:0;padding-left:18px;color:#E2E8F0;font-size:14px;line-height:1.7;">
                        <li><strong>500+ Adaptive Levels:</strong> 15 bite-sized lessons inside every Level.</li>
                        <li><strong>5+1 Grammar Mastery Loop:</strong> Every 6th Level unlocks a dedicated Grammar Mastery chapter.</li>
                        <li><strong>Strict Daily Streak:</strong> Complete at least 1 lesson every day to keep your flame alive.</li>
                    </ul>
                </div>
                <p style="margin:0;color:#94A3B8;font-size:13px;">
                    Open the OpenWord Android app to finish onboarding and launch Level 1.
                </p>
            """.trimIndent(),
        )

        return sendAndLog(
            userId = userId,
            emailType = "welcome",
            toEmail = toEmail,
            toName = displayName,
            subject = "Welcome to OpenWord, $displayName!",
            htmlContent = html,
        )
    }

    suspend fun sendPasswordResetOtpEmail(
        userId: UUID,
        toEmail: String,
        displayName: String,
        otpCode: String,
    ): Boolean {
        val safeName = escapeHtml(displayName)
        val spacedOtp = otpCode.toCharArray().joinToString(" ")
        val html = wrapEmailTemplate(
            eyebrow = "SECURITY VERIFICATION",
            headline = "Reset Your OpenWord Password",
            bodyHtml = """
                <p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
                    Hi $safeName, enter this 6-digit verification code in the OpenWord app to reset your password:
                </p>
                <div style="background:#0B0E1A;border:2px solid #1CC5DC;border-radius:16px;padding:22px;text-align:center;margin:20px 0;">
                    <div style="font-family:'Courier New',monospace;font-size:34px;font-weight:800;letter-spacing:8px;color:#F8FAFC;">$spacedOtp</div>
                </div>
                <p style="margin:0 0 10px;color:#FBB03B;font-size:13px;font-weight:600;">
                    This code expires in 15 minutes and allows up to 5 verification attempts.
                </p>
                <p style="margin:0;color:#94A3B8;font-size:13px;line-height:1.5;">
                    If you did not request a password reset, you can safely ignore this email—your account remains secure.
                </p>
            """.trimIndent(),
        )

        return sendAndLog(
            userId = userId,
            emailType = "otp_reset",
            toEmail = toEmail,
            toName = displayName,
            subject = "$otpCode is your OpenWord verification code",
            htmlContent = html,
        )
    }

    suspend fun sendDifficultyApprovedEmail(
        userId: UUID,
        toEmail: String,
        displayName: String,
        languageName: String,
        newDifficulty: String,
        fromChapter: Int,
    ): Boolean {
        val safeName = escapeHtml(displayName)
        val safeLang = escapeHtml(languageName)
        val safeDiff = escapeHtml(newDifficulty.replaceFirstChar { it.uppercase() })
        val html = wrapEmailTemplate(
            eyebrow = "ROADMAP UPDATED",
            headline = "Your $safeLang Plan Is Now $safeDiff",
            bodyHtml = """
                <p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
                    Great news, $safeName! Your request to switch <strong>$safeLang</strong> to <strong style="color:#22C55E;">$safeDiff</strong> has been approved.
                </p>
                <div style="background:#1C2340;border:1px solid #2A3359;border-radius:14px;padding:16px;margin:16px 0;color:#E2E8F0;font-size:14px;">
                    All completed levels before Level $fromChapter remain preserved, and Levels $fromChapter onward are now tailored to <strong>$safeDiff</strong>.
                </div>
            """.trimIndent(),
        )

        return sendAndLog(
            userId = userId,
            emailType = "difficulty_approved",
            toEmail = toEmail,
            toName = displayName,
            subject = "Your OpenWord $languageName difficulty was updated to $safeDiff",
            htmlContent = html,
        )
    }

    suspend fun sendStreakReminderEmail(
        userId: UUID,
        toEmail: String,
        displayName: String,
        currentStreak: Int,
        activeLanguageName: String,
        currentLevel: Int,
    ): Boolean {
        val safeName = escapeHtml(displayName)
        val safeLang = escapeHtml(activeLanguageName)
        val html = wrapEmailTemplate(
            eyebrow = "DAILY STREAK AT RISK",
            headline = if (currentStreak > 0) "Protect Your $currentStreak-Day Streak!" else "Start a New OpenWord Streak Today!",
            bodyHtml = """
                <p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
                    Hey $safeName, you haven't completed a lesson today in <strong>$safeLang (Level $currentLevel)</strong>.
                </p>
                <div style="background:#1C2340;border:1px solid #F44D3A;border-radius:14px;padding:16px;margin:18px 0;">
                    <div style="color:#F44D3A;font-weight:700;font-size:14px;margin-bottom:6px;">DON'T RESET TO 0</div>
                    <div style="color:#E2E8F0;font-size:14px;line-height:1.5;">
                        Missing a full calendar day resets your OpenWord streak back to 0. Complete just one quick 3-minute lesson before midnight!
                    </div>
                </div>
                <p style="margin:0;color:#94A3B8;font-size:13px;">
                    Open the OpenWord app on your phone to jump right back into Level $currentLevel.
                </p>
            """.trimIndent(),
        )

        return sendAndLog(
            userId = userId,
            emailType = "streak_reminder",
            toEmail = toEmail,
            toName = displayName,
            subject = if (currentStreak > 0) "Keep your $currentStreak-day OpenWord streak alive!" else "Time for today's OpenWord lesson!",
            htmlContent = html,
        )
    }

    suspend fun sendSupportMessageToAdmin(
        senderName: String,
        senderEmail: String,
        subject: String,
        messageBody: String,
        userId: UUID? = null,
    ): Boolean {
        val adminEmail = envConfig.adminEmail.trim()
        if (adminEmail.isBlank() || envConfig.brevoApiKey.isBlank() || envConfig.brevoSenderEmail.isBlank()) {
            logger.warn("Brevo or ADMIN_EMAIL not configured; support message saved to DB without email forward.")
            return false
        }

        val html = wrapEmailTemplate(
            eyebrow = "OPENWORD SUPPORT MESSAGE",
            headline = "Support Inquiry: ${escapeHtml(subject)}",
            bodyHtml = """
                <p style="margin:0 0 12px;color:#CBD5E1;font-size:14px;">
                    <strong>From:</strong> ${escapeHtml(senderName)} (&lt;${escapeHtml(senderEmail)}&gt;)
                </p>
                <div style="background:#1C2340;border:1px solid #2A3359;border-radius:14px;padding:16px;margin:14px 0;color:#E2E8F0;font-size:14px;line-height:1.6;white-space:pre-wrap;">${escapeHtml(messageBody)}</div>
            """.trimIndent(),
        )

        return runCatching {
            val response = client.post("https://api.brevo.com/v3/smtp/email") {
                header("api-key", envConfig.brevoApiKey)
                contentType(ContentType.Application.Json)
                setBody(
                    BrevoEmailPayload(
                        sender = BrevoSender(
                            email = envConfig.brevoSenderEmail,
                            name = envConfig.brevoSenderName.ifBlank { "OpenWord Support" },
                        ),
                        to = listOf(BrevoRecipient(email = adminEmail, name = "OpenWord Admin")),
                        subject = "[OpenWord Support] $subject",
                        htmlContent = html,
                    ),
                )
            }
            val ok = response.status.isSuccess()
            if (userId != null) {
                logEmail(userId, "support_contact", if (ok) "sent" else "failed_${response.status.value}")
            }
            ok
        }.getOrElse { ex ->
            logger.error("Failed to forward support message via Brevo: {}", ex.message)
            false
        }
    }

    private suspend fun sendAndLog(
        userId: UUID,
        emailType: String,
        toEmail: String,
        toName: String,
        subject: String,
        htmlContent: String,
    ): Boolean {
        if (envConfig.brevoApiKey.isBlank() || envConfig.brevoSenderEmail.isBlank()) {
            logger.warn("Brevo is not configured; skipping {} email to {}", emailType, toEmail)
            logEmail(userId, emailType, "skipped_unconfigured")
            return false
        }

        return runCatching {
            val response = client.post("https://api.brevo.com/v3/smtp/email") {
                header("api-key", envConfig.brevoApiKey)
                contentType(ContentType.Application.Json)
                setBody(
                    BrevoEmailPayload(
                        sender = BrevoSender(
                            email = envConfig.brevoSenderEmail,
                            name = envConfig.brevoSenderName.ifBlank { "OpenWord" },
                        ),
                        to = listOf(BrevoRecipient(email = toEmail, name = toName)),
                        subject = subject,
                        htmlContent = htmlContent,
                    ),
                )
            }
            val ok = response.status.isSuccess()
            if (!ok) {
                val errBody = response.bodyAsText()
                logger.error("Brevo API returned {} for {} email: {}", response.status, emailType, errBody)
            }
            logEmail(userId, emailType, if (ok) "sent" else "failed_${response.status.value}")
            ok
        }.getOrElse { ex ->
            logger.error("Failed to send {} email via Brevo: {}", emailType, ex.message, ex)
            logEmail(userId, emailType, "error")
            false
        }
    }

    private fun logEmail(userId: UUID, emailType: String, status: String) {
        runCatching {
            transaction {
                EmailLogsTable.insert {
                    it[EmailLogsTable.userId] = userId
                    it[EmailLogsTable.emailType] = emailType
                    it[sentDate] = LocalDate.now()
                    it[EmailLogsTable.status] = status
                }
            }
        }
    }

    private fun wrapEmailTemplate(
        eyebrow: String,
        headline: String,
        bodyHtml: String,
    ): String {
        return """
            <!DOCTYPE html>
            <html>
            <body style="margin:0;padding:24px;background:#0B0E1A;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;">
              <div style="max-width:560px;margin:0 auto;background:#13182B;border:1px solid #2A3359;border-radius:20px;overflow:hidden;">
                <div style="height:6px;background:linear-gradient(90deg,#2C3192,#1CC5DC,#22C55E,#FBB03B,#F44D3A);"></div>
                <div style="padding:28px 28px 24px;">
                  <div style="color:#1CC5DC;font-size:11px;font-weight:700;letter-spacing:1.4px;margin-bottom:8px;">$eyebrow</div>
                  <h1 style="margin:0 0 18px;color:#F8FAFC;font-size:22px;line-height:1.3;">$headline</h1>
                  $bodyHtml
                </div>
                <div style="padding:16px 28px;background:#0E1222;border-top:1px solid #2A3359;color:#64748B;font-size:12px;">
                  OpenWord • AI-Powered Multi-Language Mastery
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
