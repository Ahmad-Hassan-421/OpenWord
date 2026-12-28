package com.openword.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.openword.app.MainActivity
import com.openword.app.R
import com.openword.app.core.model.RegisterFcmTokenRequestDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.storage.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OpenWordFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val store = SessionStore(applicationContext)
        store.savePendingFcmToken(token)
        if (!store.getToken().isNullOrBlank()) {
            val api = ApiClient.create(store)
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    api.registerFcmToken(RegisterFcmTokenRequestDto(token))
                }
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "OpenWord"
        val body = message.notification?.body ?: message.data["body"] ?: "Keep your daily language streak alive!"
        val channelId = message.data["channelId"]?.takeIf { it in KNOWN_CHANNELS } ?: CHANNEL_STREAKS
        val route = message.data["route"]
        showNotification(applicationContext, title, body, channelId, route)
    }

    companion object {
        const val CHANNEL_ID = "openword_reminders"
        const val CHANNEL_STREAKS = "openword_streaks"
        const val CHANNEL_UPDATES = "openword_updates"
        const val CHANNEL_SECURITY = "openword_security"
        const val CHANNEL_COMMUNITY = "openword_community"
        const val EXTRA_ROUTE = "openword_route"

        private val KNOWN_CHANNELS = setOf(
            CHANNEL_ID,
            CHANNEL_STREAKS,
            CHANNEL_UPDATES,
            CHANNEL_SECURITY,
            CHANNEL_COMMUNITY,
        )

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channels = listOf(
                    NotificationChannel(
                        CHANNEL_ID,
                        "OpenWord Reminders & Updates",
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply { description = "Daily streak reminders, roadmap updates, and study nudges" },
                    NotificationChannel(
                        CHANNEL_STREAKS,
                        "Daily Streak Reminders",
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply { description = "Reminders before midnight so you keep your streak" },
                    NotificationChannel(
                        CHANNEL_UPDATES,
                        "Roadmap & App Updates",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply { description = "Difficulty approvals and new OpenWord versions" },
                    NotificationChannel(
                        CHANNEL_SECURITY,
                        "Security Alerts",
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply { description = "Password resets, lockouts, and account security events" },
                    NotificationChannel(
                        CHANNEL_COMMUNITY,
                        "Community & Leagues",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply { description = "League results and community activity" },
                )
                channels.forEach(manager::createNotificationChannel)
            }
        }

        fun showNotification(
            context: Context,
            title: String,
            body: String,
            channelId: String = CHANNEL_ID,
            route: String? = null,
        ) {
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!route.isNullOrBlank()) putExtra(EXTRA_ROUTE, route)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                (route.hashCode() and 0x7FFF),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.openword_splash_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
        }
    }
}

object FcmTokenSync {
    fun syncIfAvailable(context: Context, sessionStore: SessionStore) {
        if (sessionStore.getToken().isNullOrBlank()) return
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) return
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    sessionStore.savePendingFcmToken(token)
                    val api = ApiClient.create(sessionStore)
                    CoroutineScope(Dispatchers.IO).launch {
                        runCatching { api.registerFcmToken(RegisterFcmTokenRequestDto(token)) }
                    }
                }
            }
        }
    }
}
