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
        showNotification(applicationContext, title, body)
    }

    companion object {
        const val CHANNEL_ID = "openword_reminders"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "OpenWord Reminders & Updates",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Daily streak reminders, roadmap updates, and study nudges"
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun showNotification(context: Context, title: String, body: String) {
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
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
