package com.openword.backend.services

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.Message
import com.google.firebase.messaging.Notification
import com.openword.backend.config.EnvConfig
import com.openword.backend.db.UsersTable
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.UUID

class FirebaseNotificationService(
    private val envConfig: EnvConfig,
) {
    private val logger = LoggerFactory.getLogger(FirebaseNotificationService::class.java)

    @Volatile
    private var initialized: Boolean = false

    fun init() {
        if (!envConfig.isFirebaseConfigured) {
            logger.warn("FIREBASE_SERVICE_ACCOUNT_BASE64 is not set; FCM push notifications disabled.")
            return
        }

        runCatching {
            if (FirebaseApp.getApps().isEmpty()) {
                val decodedBytes = Base64.getDecoder().decode(envConfig.firebaseServiceAccountBase64.trim())
                val credentials = ByteArrayInputStream(decodedBytes).use { stream ->
                    GoogleCredentials.fromStream(stream)
                }
                val options = FirebaseOptions.builder()
                    .setCredentials(credentials)
                    .build()
                FirebaseApp.initializeApp(options)
            }
            initialized = true
            logger.info("Firebase Admin SDK initialized successfully for OpenWord push notifications.")
        }.onFailure { ex ->
            initialized = false
            logger.error("Failed to initialize Firebase Admin SDK: {}", ex.message, ex)
        }
    }

    fun isReady(): Boolean = initialized && FirebaseApp.getApps().isNotEmpty()

    fun sendPushToUser(
        userId: UUID,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap(),
    ): Boolean {
        if (!isReady()) return false
        val token = transaction {
            UsersTable
                .selectAll()
                .where { UsersTable.id eq userId }
                .singleOrNull()
                ?.get(UsersTable.fcmToken)
        }?.takeIf { it.isNotBlank() } ?: return false

        return sendPushToToken(token, title, body, data)
    }

    fun sendPushToToken(
        fcmToken: String,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap(),
    ): Boolean {
        if (!isReady() || fcmToken.isBlank()) return false
        return runCatching {
            val builder = Message.builder()
                .setToken(fcmToken)
                .setNotification(
                    Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build(),
                )
            if (data.isNotEmpty()) {
                builder.putAllData(data)
            }
            val messageId = FirebaseMessaging.getInstance().send(builder.build())
            logger.info("FCM push sent successfully (messageId={}).", messageId)
            true
        }.getOrElse { ex ->
            logger.warn("Failed to deliver FCM push: {}", ex.message)
            false
        }
    }
}
