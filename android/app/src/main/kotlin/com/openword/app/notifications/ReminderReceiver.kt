package com.openword.app.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.openword.app.MainActivity
import com.openword.app.R
import com.openword.app.core.permissions.PermissionsManager
import com.openword.app.core.storage.SessionStore
import com.openword.app.ui.art.AtlasBitmapRenderer
import com.openword.app.ui.art.AtlasMood
import java.time.LocalDate
import java.util.Calendar

/**
 * Handles scheduled fun reminders (every 3.5h), routine-miss nudges,
 * 2-hour streak countdown alerts (with live backwards chronometer), and boot reschedule.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            SmartReminderScheduler.scheduleAll(context)
            return
        }
        if (!PermissionsManager.hasNotificationPermission(context)) return
        OpenWordFirebaseMessagingService.ensureChannel(context)

        val store = SessionStore(context)
        if (store.getToken().isNullOrBlank()) return

        val today = LocalDate.now().toString()
        val playedToday = store.getWidgetPlayedDates().contains(today)
        val streak = store.getWidgetStreak()
        val hint = store.getWidgetProgressHint()

        when (action) {
            SmartReminderScheduler.ACTION_FUN_REMINDER -> {
                val (title, rawBody) = SmartReminderScheduler.FUN_MESSAGES[
                    store.nextFunMessageIndex(SmartReminderScheduler.FUN_MESSAGES.size),
                ]
                val body = rawBody.replace("{hint}", hint)
                showRichNotification(
                    context = context,
                    id = 4101,
                    channelId = OpenWordFirebaseMessagingService.CHANNEL_STREAKS,
                    title = title,
                    body = body,
                    mood = if (playedToday) AtlasMood.CELEBRATE else AtlasMood.HELLO,
                )
            }

            SmartReminderScheduler.ACTION_ROUTINE_MISS -> {
                if (playedToday) return
                val startHour = intent.getIntExtra("window_start", 8)
                val endHour = intent.getIntExtra("window_end", 10)
                val windowText = "${formatHour(startHour)}–${formatHour(endHour)}"
                showRichNotification(
                    context = context,
                    id = 4102,
                    channelId = OpenWordFirebaseMessagingService.CHANNEL_STREAKS,
                    title = "Did you forget your $windowText lesson?",
                    body = "You usually crush $hint around $windowText! Hop back in so Atlas doesn't miss you.",
                    mood = AtlasMood.THINK,
                )
            }

            SmartReminderScheduler.ACTION_STREAK_COUNTDOWN -> {
                if (playedToday || streak <= 0) return
                val midnight = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                showRichNotification(
                    context = context,
                    id = 4103,
                    channelId = OpenWordFirebaseMessagingService.CHANNEL_STREAKS,
                    title = "2 hours left to save your $streak-day streak!",
                    body = "Finish 1 quick lesson in $hint before midnight or your streak resets to 0.",
                    mood = AtlasMood.ANGRY,
                    countdownTargetMillis = midnight,
                )
            }
        }
    }

    private fun formatHour(hour24: Int): String = when {
        hour24 == 0 -> "12 AM"
        hour24 < 12 -> "$hour24 AM"
        hour24 == 12 -> "12 PM"
        else -> "${hour24 - 12} PM"
    }

    private fun showRichNotification(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        body: String,
        mood: AtlasMood,
        countdownTargetMillis: Long? = null,
    ) {
        val mascotBitmap = AtlasBitmapRenderer.render(mood, 384)
        val appLogo = BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.openword_splash_icon)
            .setLargeIcon(appLogo ?: mascotBitmap)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(mascotBitmap)
                    .bigLargeIcon(appLogo)
                    .setSummaryText(body),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)

        // Native live backwards-counting 2-hour streak countdown timer (Item 8)
        if (countdownTargetMillis != null && countdownTargetMillis > System.currentTimeMillis()) {
            builder
                .setWhen(countdownTargetMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setOngoing(false)
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(id, builder.build())
    }
}
