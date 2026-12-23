package com.openword.app.core.progress

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

const val DAILY_XP_GOAL = 50

private const val DAYS_KEPT = 14L

@Serializable
data class DayStats(
    val xp: Int = 0,
    val lessons: Int = 0,
    val perfectLessons: Int = 0,
    val bestAnswerStreak: Int = 0,
)

data class DailyQuest(val title: String, val progress: Int, val target: Int) {
    val isDone: Boolean get() = progress >= target
    val fraction: Float get() = (progress.toFloat() / target).coerceIn(0f, 1f)
}

/** What the learner did on recent days, keyed by ISO date. Kept on this device only. */
@Serializable
data class DailyProgress(val days: Map<String, DayStats> = emptyMap()) {

    fun on(date: LocalDate): DayStats = days[date.toString()] ?: DayStats()

    fun withLesson(date: LocalDate, xp: Int, isPerfect: Boolean, answerStreak: Int): DailyProgress {
        val before = on(date)
        val after = DayStats(
            xp = before.xp + xp,
            lessons = before.lessons + 1,
            perfectLessons = before.perfectLessons + if (isPerfect) 1 else 0,
            bestAnswerStreak = maxOf(before.bestAnswerStreak, answerStreak),
        )
        val oldestKept = date.minusDays(DAYS_KEPT).toString()
        return DailyProgress(days.filterKeys { it >= oldestKept } + (date.toString() to after))
    }

    /** Three quests a day. The third one alternates so that two days in a row differ. */
    fun questsFor(date: LocalDate): List<DailyQuest> {
        val today = on(date)
        val challenge = if (date.toEpochDay() % 2 == 0L) {
            DailyQuest("Finish a perfect lesson", today.perfectLessons, 1)
        } else {
            DailyQuest("Answer 8 in a row", today.bestAnswerStreak, 8)
        }
        return listOf(
            DailyQuest("Earn $DAILY_XP_GOAL XP", today.xp, DAILY_XP_GOAL),
            DailyQuest("Complete 3 lessons", today.lessons, 3),
            challenge,
        )
    }
}

/** Today's date where the learner lives, which is also the day the server counts for the streak. */
fun learnerToday(timezone: String): LocalDate {
    val zone = runCatching { ZoneId.of(timezone.ifBlank { "UTC" }) }.getOrDefault(ZoneOffset.UTC)
    return LocalDate.now(zone)
}
