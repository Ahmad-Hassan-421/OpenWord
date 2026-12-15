package com.openword.backend.config

import org.slf4j.LoggerFactory
import java.io.File

data class EnvConfig(
    val appName: String,
    val port: Int,
    val appEnv: String,
    val databaseUrl: String,
    val databaseUser: String,
    val databasePassword: String,
    val geminiApiKey: String,
    val geminiModel: String,
    val brevoApiKey: String,
    val brevoSenderEmail: String,
    val brevoSenderName: String,
    val jwtSecret: String,
    val cronSecret: String,
    val adminEmail: String,
    val firebaseServiceAccountBase64: String = "",
    val awsEndpointUrlS3: String = "",
    val awsAccessKeyId: String = "",
    val awsSecretAccessKey: String = "",
    val awsRegion: String = "us-east-1",
    val avatarBucketName: String = "uploads",
    val missingKeys: List<String>,
) {
    val isDatabaseConfigured: Boolean
        get() = databaseUrl.isNotBlank()

    val isFirebaseConfigured: Boolean
        get() = firebaseServiceAccountBase64.isNotBlank()

    val isObjectStorageConfigured: Boolean
        get() = awsEndpointUrlS3.isNotBlank() &&
            awsAccessKeyId.isNotBlank() &&
            awsSecretAccessKey.isNotBlank() &&
            avatarBucketName.isNotBlank()

    companion object {
        private val logger = LoggerFactory.getLogger(EnvConfig::class.java)

        fun load(): EnvConfig {
            val envFile = when {
                File(".env").exists() -> File(".env")
                File("backend/.env").exists() -> File("backend/.env")
                else -> null
            }

            val dotMap: Map<String, String> = if (envFile != null) {
                envFile.readLines()
                    .asSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
                    .associate { line ->
                        val idx = line.indexOf('=')
                        val key = line.substring(0, idx).trim()
                        val rawVal = line.substring(idx + 1).trim()
                        val unquoted = if (
                            (rawVal.startsWith("\"") && rawVal.endsWith("\"") && rawVal.length >= 2) ||
                            (rawVal.startsWith("'") && rawVal.endsWith("'") && rawVal.length >= 2)
                        ) {
                            rawVal.substring(1, rawVal.length - 1)
                        } else {
                            rawVal
                        }
                        key to unquoted
                    }
            } else {
                emptyMap()
            }

            fun get(key: String, default: String = ""): String {
                val dotVal = dotMap[key]
                if (dotVal != null) return dotVal.trim().ifBlank { default }
                val sysVal = System.getenv(key)
                if (!sysVal.isNullOrBlank()) return sysVal.trim()
                return default
            }

            val requiredKeys = listOf(
                "DATABASE_URL",
                "GEMINI_API_KEY",
                "BREVO_API_KEY",
                "BREVO_SENDER_EMAIL",
                "JWT_SECRET",
                "CRON_SECRET",
                "ADMIN_EMAIL",
            )

            val missing = requiredKeys.filter { get(it).isBlank() }

            val config = EnvConfig(
                appName = get("APP_NAME", "OpenWord"),
                port = get("PORT", "8080").toIntOrNull() ?: 8080,
                appEnv = get("APP_ENV", "development"),
                databaseUrl = get("DATABASE_URL"),
                databaseUser = get("DATABASE_USER"),
                databasePassword = get("DATABASE_PASSWORD"),
                geminiApiKey = get("GEMINI_API_KEY"),
                geminiModel = get("GEMINI_MODEL", "gemini-3.5-flash-lite"),
                brevoApiKey = get("BREVO_API_KEY"),
                brevoSenderEmail = get("BREVO_SENDER_EMAIL"),
                brevoSenderName = get("BREVO_SENDER_NAME", "OpenWord"),
                jwtSecret = get("JWT_SECRET"),
                cronSecret = get("CRON_SECRET"),
                adminEmail = get("ADMIN_EMAIL"),
                firebaseServiceAccountBase64 = get("FIREBASE_SERVICE_ACCOUNT_BASE64"),
                awsEndpointUrlS3 = get("AWS_ENDPOINT_URL_S3"),
                awsAccessKeyId = get("AWS_ACCESS_KEY_ID"),
                awsSecretAccessKey = get("AWS_SECRET_ACCESS_KEY"),
                awsRegion = get("AWS_REGION", "us-east-1"),
                avatarBucketName = get("AVATAR_BUCKET_NAME", "uploads"),
                missingKeys = missing,
            )

            logStartupValidation(config)
            return config
        }

        private fun logStartupValidation(config: EnvConfig) {
            if (config.missingKeys.isEmpty()) {
                logger.info(
                    "Environment validated for {} [env={}, port={}]. All required keys are configured.",
                    config.appName,
                    config.appEnv,
                    config.port,
                )
            } else {
                logger.warn("===================================================================")
                logger.warn("OpenWord Startup Env Warning: Missing required configuration keys:")
                config.missingKeys.forEach { key ->
                    logger.warn("  - {} is not set (add it in backend/.env or environment variables)", key)
                }
                if (!config.isDatabaseConfigured) {
                    logger.warn("  -> Neon PostgreSQL connection is paused until DATABASE_URL is set.")
                }
                logger.warn("===================================================================")
            }
        }
    }
}
