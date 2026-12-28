package com.openword.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.openword.app.MainActivity
import com.openword.app.R
import com.openword.app.core.storage.SessionStore
import com.openword.app.ui.art.AtlasBitmapRenderer
import com.openword.app.ui.art.AtlasMood
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * OpenWord Android Home Screen Widget showing:
 * - Streak count & daily lesson progress
 * - 7-day flame strip (yellowish when completed, gray when missed/pending)
 * - Animated Robot Atlas mascot escalating from happy -> impatient -> mad -> angry as time runs out!
 */
class OpenWordStreakWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> updateWidget(context, manager, id) }
    }

    companion object {
        private val FLAME_IDS = intArrayOf(
            R.id.day_flame_0,
            R.id.day_flame_1,
            R.id.day_flame_2,
            R.id.day_flame_3,
            R.id.day_flame_4,
            R.id.day_flame_5,
            R.id.day_flame_6,
        )
        private val DAY_LABEL_IDS = intArrayOf(
            R.id.day_label_0,
            R.id.day_label_1,
            R.id.day_label_2,
            R.id.day_label_3,
            R.id.day_label_4,
            R.id.day_label_5,
            R.id.day_label_6,
        )

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, OpenWordStreakWidget::class.java))
            ids.forEach { id -> updateWidget(context, manager, id) }
        }

        private fun moodAndMessage(playedToday: Boolean, streak: Int, hourOfDay: Int): Triple<AtlasMood, AtlasMood, String> =
            when {
                playedToday -> Triple(
                    AtlasMood.CELEBRATE,
                    AtlasMood.CHEER,
                    "Awesome! Today's streak is safe.",
                )
                hourOfDay >= 22 && streak > 0 -> Triple(
                    AtlasMood.ANGRY,
                    AtlasMood.MAD,
                    "Under 2 hours left! Save your streak!",
                )
                hourOfDay >= 19 -> Triple(
                    AtlasMood.MAD,
                    AtlasMood.SAD,
                    "Atlas is getting mad... take 1 lesson!",
                )
                hourOfDay >= 15 -> Triple(
                    AtlasMood.THINK,
                    AtlasMood.IDLE,
                    "Don't forget today's quick lesson!",
                )
                else -> Triple(
                    AtlasMood.HELLO,
                    AtlasMood.IDLE,
                    "Atlas is ready when you are!",
                )
            }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val store = SessionStore(context)
            val streak = store.getWidgetStreak()
            val lessonsToday = store.getWidgetLessonsToday()
            val playedDates = store.getWidgetPlayedDates()
            val today = LocalDate.now()
            val playedToday = playedDates.contains(today.toString())
            val hour = LocalTime.now().hour

            val (frame1Mood, frame2Mood, msg) = moodAndMessage(playedToday, streak, hour)
            val views = RemoteViews(context.packageName, R.layout.widget_openword_streak)

            views.setImageViewBitmap(R.id.widget_mascot_frame1, AtlasBitmapRenderer.render(frame1Mood, 220))
            views.setImageViewBitmap(R.id.widget_mascot_frame2, AtlasBitmapRenderer.render(frame2Mood, 220))
            views.setTextViewText(R.id.widget_streak_text, "$streak-day streak")
            views.setTextViewText(R.id.widget_progress_badge, "$lessonsToday/3 today")
            views.setTextViewText(R.id.widget_mood_message, msg)
            views.setTextColor(
                R.id.widget_mood_message,
                when (frame1Mood) {
                    AtlasMood.ANGRY -> Color.parseColor("#FF6B5B")
                    AtlasMood.MAD -> Color.parseColor("#FBB03B")
                    AtlasMood.CELEBRATE -> Color.parseColor("#22C55E")
                    else -> Color.parseColor("#94A3B8")
                },
            )

            // Last 7 days ending today (or Mon-Sun ending today)
            for (i in 0 until 7) {
                val date = today.minusDays((6 - i).toLong())
                val isLit = playedDates.contains(date.toString())
                views.setImageViewResource(
                    FLAME_IDS[i],
                    if (isLit) R.drawable.ic_widget_flame_on else R.drawable.ic_widget_flame_off,
                )
                val letter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH)
                views.setTextViewText(DAY_LABEL_IDS[i], letter)
                views.setTextColor(
                    DAY_LABEL_IDS[i],
                    if (isLit) Color.parseColor("#FBB03B") else Color.parseColor("#64748B"),
                )
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
