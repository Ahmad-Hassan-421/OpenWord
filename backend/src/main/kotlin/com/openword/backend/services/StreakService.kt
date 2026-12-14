package com.openword.backend.services

import com.openword.backend.db.UsersTable
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.UUID

data class StreakUpdateResult(
    val currentStreak: Int,
    val longestStreak: Int,
    val lastLessonCompletedDate: LocalDate,
)

object StreakService {

    fun resolveZone(timezone: String?): ZoneId {
        return runCatching {
            if (timezone.isNullOrBlank()) ZoneId.of("UTC") else ZoneId.of(timezone.trim())
        }.getOrDefault(ZoneId.of("UTC"))
    }

    fun syncAndCheckExpiration(userId: UUID): Int {
        return transaction {
            val row = UsersTable.selectAll().where { UsersTable.id eq userId }.singleOrNull()
                ?: return@transaction 0

            val zone = resolveZone(row[UsersTable.timezone])
            val today = LocalDate.now(zone)
            val lastDate = row[UsersTable.lastLessonCompletedDate]
            val currentStreak = row[UsersTable.currentStreak]

            if (currentStreak > 0 && lastDate != null && lastDate.isBefore(today.minusDays(1))) {
                UsersTable.update({ UsersTable.id eq userId }) {
                    it[UsersTable.currentStreak] = 0
                    it[updatedAt] = OffsetDateTime.now()
                }
                0
            } else {
                currentStreak
            }
        }
    }

    fun recordLessonCompletion(userId: UUID, xpEarned: Int): StreakUpdateResult {
        return transaction {
            val row = UsersTable.selectAll().where { UsersTable.id eq userId }.single()
            val zone = resolveZone(row[UsersTable.timezone])
            val today = LocalDate.now(zone)
            val lastDate = row[UsersTable.lastLessonCompletedDate]
            val prevStreak = row[UsersTable.currentStreak]
            val prevLongest = row[UsersTable.longestStreak]

            val newStreak = when {
                lastDate == today -> maxOf(prevStreak, 1)
                lastDate == today.minusDays(1) -> prevStreak + 1
                else -> 1 // Missed >= 1 full day (or first lesson ever) -> resets strictly to 0, becomes 1 today
            }
            val newLongest = maxOf(prevLongest, newStreak)
            val newTotalXp = row[UsersTable.totalXp] + xpEarned

            UsersTable.update({ UsersTable.id eq userId }) {
                it[currentStreak] = newStreak
                it[longestStreak] = newLongest
                it[lastLessonCompletedDate] = today
                it[totalXp] = newTotalXp
                it[updatedAt] = OffsetDateTime.now()
            }

            StreakUpdateResult(
                currentStreak = newStreak,
                longestStreak = newLongest,
                lastLessonCompletedDate = today,
            )
        }
    }
}
