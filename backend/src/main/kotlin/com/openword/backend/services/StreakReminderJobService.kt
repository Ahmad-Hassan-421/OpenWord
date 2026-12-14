package com.openword.backend.services

import com.openword.backend.db.EmailLogsTable
import com.openword.backend.db.LanguagesTable
import com.openword.backend.db.UserLanguageEnrollmentsTable
import com.openword.backend.db.UsersTable
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import org.slf4j.LoggerFactory
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Serializable
data class StreakSweepSummary(
    val usersEvaluated: Int,
    val streaksReset: Int,
    val remindersSent: Int,
    val pushSent: Int,
)

class StreakReminderJobService(
    private val brevoEmailService: BrevoEmailService,
    private val firebaseService: FirebaseNotificationService,
) {
    private val logger = LoggerFactory.getLogger(StreakReminderJobService::class.java)

    suspend fun runDailySweep(): StreakSweepSummary {
        data class Candidate(
            val userId: UUID,
            val email: String,
            val displayName: String,
            val timezone: String,
            val currentStreak: Int,
            val lastLessonDate: LocalDate?,
            val activeLangName: String,
            val currentLevel: Int,
        )

        val candidates = transaction {
            UsersTable
                .selectAll()
                .where { UsersTable.onboardingCompleted eq true }
                .map { u ->
                    val uid = u[UsersTable.id].value
                    val activeEnrollment = (UserLanguageEnrollmentsTable innerJoin LanguagesTable)
                        .selectAll()
                        .where { UserLanguageEnrollmentsTable.userId eq uid }
                        .let { rows ->
                            val list = rows.toList()
                            list.firstOrNull { it[UserLanguageEnrollmentsTable.isActive] } ?: list.firstOrNull()
                        }

                    Candidate(
                        userId = uid,
                        email = u[UsersTable.email],
                        displayName = u[UsersTable.displayName],
                        timezone = u[UsersTable.timezone],
                        currentStreak = u[UsersTable.currentStreak],
                        lastLessonDate = u[UsersTable.lastLessonCompletedDate],
                        activeLangName = activeEnrollment?.get(LanguagesTable.name) ?: "OpenWord",
                        currentLevel = activeEnrollment?.get(UserLanguageEnrollmentsTable.currentChapterNumber) ?: 1,
                    )
                }
        }

        var streaksReset = 0
        var remindersSent = 0
        var pushSent = 0

        for (c in candidates) {
            val zone = StreakService.resolveZone(c.timezone)
            val today = LocalDate.now(zone)

            var effectiveStreak = c.currentStreak
            if (effectiveStreak > 0 && c.lastLessonDate != null && c.lastLessonDate.isBefore(today.minusDays(1))) {
                transaction {
                    UsersTable.update({ UsersTable.id eq c.userId }) {
                        it[currentStreak] = 0
                        it[updatedAt] = OffsetDateTime.now()
                    }
                }
                effectiveStreak = 0
                streaksReset++
            }

            // Only remind if no lesson was completed today in user's local timezone
            if (c.lastLessonDate == today) continue

            val alreadyEmailedToday = transaction {
                EmailLogsTable
                    .selectAll()
                    .where {
                        (EmailLogsTable.userId eq c.userId) and
                            (EmailLogsTable.emailType eq "streak_reminder") and
                            (EmailLogsTable.sentDate eq today)
                    }
                    .count() > 0
            }

            if (!alreadyEmailedToday) {
                val emailed = brevoEmailService.sendStreakReminderEmail(
                    userId = c.userId,
                    toEmail = c.email,
                    displayName = c.displayName,
                    currentStreak = effectiveStreak,
                    activeLanguageName = c.activeLangName,
                    currentLevel = c.currentLevel,
                )
                if (emailed) remindersSent++

                val pushed = firebaseService.sendPushToUser(
                    userId = c.userId,
                    title = if (effectiveStreak > 0) "Protect your $effectiveStreak-day streak!" else "Time for OpenWord!",
                    body = "Complete 1 quick lesson in ${c.activeLangName} (Level ${c.currentLevel}) before midnight.",
                )
                if (pushed) pushSent++
            }
        }

        val summary = StreakSweepSummary(
            usersEvaluated = candidates.size,
            streaksReset = streaksReset,
            remindersSent = remindersSent,
            pushSent = pushSent,
        )
        logger.info("Daily streak sweep finished: {}", summary)
        return summary
    }
}
