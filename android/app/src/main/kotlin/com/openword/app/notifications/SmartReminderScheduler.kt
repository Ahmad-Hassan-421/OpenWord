package com.openword.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.openword.app.core.storage.SessionStore
import java.util.Calendar

/**
 * Schedules OpenWord's playful and habit-building local notifications:
 * 1. Fun progress nudges every ~3.5 hours (24 rotating unique messages before repeat)
 * 2. Routine-miss reminder when a user misses their consistent 2-hour study window (3+ days streak of that slot)
 * 3. 2-hour streak-risk warning at 22:00 local time with a live backwards countdown timer to midnight
 */
object SmartReminderScheduler {
    const val ACTION_FUN_REMINDER = "com.openword.app.action.FUN_REMINDER"
    const val ACTION_ROUTINE_MISS = "com.openword.app.action.ROUTINE_MISS"
    const val ACTION_STREAK_COUNTDOWN = "com.openword.app.action.STREAK_COUNTDOWN"

    private const val REQ_FUN = 4001
    private const val REQ_ROUTINE = 4002
    private const val REQ_COUNTDOWN = 4003
    private const val FUN_INTERVAL_MS = 3L * 60L * 60L * 1000L + 30L * 60L * 1000L // 3h 30m

    val FUN_MESSAGES: List<Pair<String, String>> = listOf(
        "Atlas tightened his headphones" to "Time to jam out with {hint}!",
        "Your brain called..." to "It wants 3 minutes of {hint}. Don't leave it on read!",
        "Beep boop! Study snack ready" to "Quick bite-sized practice on {hint} awaits.",
        "Plot twist incoming" to "You're way closer to finishing {hint} than you think!",
        "Atlas checked the stars" to "The forecast says 100% chance of crushing {hint}.",
        "Coffee break? Try a word break!" to "Knock out {hint} faster than your cup cools.",
        "Shh... hear that?" to "That's your future fluent self cheering for {hint}.",
        "Pocket-sized superpower" to "3 minutes now on {hint} = bragging rights all day.",
        "Atlas put his hands in his hoodie" to "...waiting patiently for you to start {hint}.",
        "Mini quest unlocked!" to "Complete {hint} and keep that XP climbing!",
        "No pressure, just vibes" to "Hop into {hint} whenever you've got two spare minutes.",
        "Did you know?" to "Tiny daily bursts beat giant cramming sessions. Next up: {hint}!",
        "Atlas warmed up his visor" to "Ready to glow cyan for {hint}?",
        "Your streak likes attention" to "Give it a quick high-five with {hint}.",
        "Zero-risk practice zone" to "Mistakes teach faster — try {hint} right now!",
        "Language level-up meter" to "One short step on {hint} moves the needle today.",
        "Secret robot tip" to "Say one word out loud during {hint} for instant memory boost!",
        "Atlas is humming a study beat" to "Join in on {hint} — headphones optional!",
        "Thumb workout time" to "Tap through {hint} instead of doom-scrolling for 3 minutes.",
        "Pro move detected" to "Opening {hint} right now puts you ahead of yesterday.",
        "Memory turbo-charge" to "A quick visit to {hint} locks in what you learned!",
        "Atlas saved your seat" to "Your spot at {hint} is warm and waiting.",
        "Small win loading..." to "Finish {hint} and enjoy that sweet green check!",
        "High-five pending!" to "Complete {hint} so Atlas can celebrate with you!",
    )

    /** Detects a consistent 2-hour daily study window from the last 3–14 completed lessons. */
    fun detectRoutineWindow(hours: List<Int>): IntRange? {
        if (hours.size < 3) return null
        val recent = hours.takeLast(6)
        var bestStart = -1
        var bestCount = 0
        for (start in 0..22) {
            val count = recent.count { it in start..(start + 1) }
            if (count > bestCount) {
                bestCount = count
                bestStart = start
            }
        }
        return if (bestCount >= 3) bestStart..(bestStart + 2) else null
    }

    fun scheduleAll(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        scheduleFunReminder(context, alarm)
        scheduleRoutineReminder(context, alarm)
        scheduleTwoHourStreakCountdown(context, alarm)
    }

    private fun scheduleFunReminder(context: Context, alarm: AlarmManager) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FUN_REMINDER)
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_FUN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val firstTrigger = System.currentTimeMillis() + FUN_INTERVAL_MS
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, firstTrigger, FUN_INTERVAL_MS, pi)
    }

    private fun scheduleRoutineReminder(context: Context, alarm: AlarmManager) {
        val store = SessionStore(context)
        val window = detectRoutineWindow(store.getRecentLessonHours()) ?: return
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, window.last.coerceAtMost(23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_ROUTINE_MISS
            putExtra("window_start", window.first)
            putExtra("window_end", window.last)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_ROUTINE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    private fun scheduleTwoHourStreakCountdown(context: Context, alarm: AlarmManager) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 22)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_STREAK_COUNTDOWN)
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_COUNTDOWN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }
}
