package com.openword.app.core.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyProgressTest {
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun lessonsOnTheSameDayAddUp() {
        val progress = DailyProgress()
            .withLesson(today, xp = 30, isPerfect = true, answerStreak = 9)
            .withLesson(today, xp = 25, isPerfect = false, answerStreak = 4)
        assertEquals(DayStats(xp = 55, lessons = 2, perfectLessons = 1, bestAnswerStreak = 9), progress.on(today))
    }

    @Test
    fun aNewDayStartsFromZero() {
        val progress = DailyProgress().withLesson(today, xp = 30, isPerfect = true, answerStreak = 9)
        assertEquals(DayStats(), progress.on(today.plusDays(1)))
    }

    @Test
    fun oldDaysAreDropped() {
        val progress = DailyProgress()
            .withLesson(today.minusDays(30), xp = 10, isPerfect = false, answerStreak = 1)
            .withLesson(today, xp = 10, isPerfect = false, answerStreak = 1)
        assertEquals(setOf(today.toString()), progress.days.keys)
    }

    @Test
    fun questsFollowTheDay() {
        val quests = DailyProgress().withLesson(today, xp = 80, isPerfect = false, answerStreak = 2).questsFor(today)
        assertEquals(4, quests.size)
        assertTrue(quests[0].isDone)
        assertEquals(1f, quests[0].fraction)
        assertFalse(quests[1].isDone)
        assertNotEquals(
            DailyProgress().questsFor(today)[3].title,
            DailyProgress().questsFor(today.plusDays(1))[3].title,
        )
    }
}
