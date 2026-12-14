package com.openword.backend.routes

import com.openword.backend.config.DatabaseFactory
import com.openword.backend.config.EnvConfig
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import kotlinx.serialization.Serializable

@Serializable
data class RootInfoResponse(
    val app: String,
    val status: String,
    val healthEndpoint: String,
)

@Serializable
data class HealthResponse(
    val app: String,
    val environment: String,
    val status: String,
    val database: String,
    val databaseMessage: String,
    val supportedLanguagesCount: Int,
    val missingEnvKeys: List<String>,
    val objectStorage: String,
    val missingObjectStorageKeys: List<String>,
)

fun Route.healthRoutes(envConfig: EnvConfig) {
    get("/") {
        call.respond(
            HttpStatusCode.OK,
            RootInfoResponse(
                app = envConfig.appName,
                status = "running",
                healthEndpoint = "/health",
            ),
        )
    }

    head("/") {
        call.respond(HttpStatusCode.OK)
    }

    get("/health") {
        val dbHealth = DatabaseFactory.checkHealth()
        val overallStatus = if (dbHealth.connected) "ok" else "degraded"
        val httpStatus = if (dbHealth.connected) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
        val missingStorageKeys = buildList {
            if (envConfig.awsEndpointUrlS3.isBlank()) add("AWS_ENDPOINT_URL_S3")
            if (envConfig.awsAccessKeyId.isBlank()) add("AWS_ACCESS_KEY_ID")
            if (envConfig.awsSecretAccessKey.isBlank()) add("AWS_SECRET_ACCESS_KEY")
            if (envConfig.avatarBucketName.isBlank()) add("AVATAR_BUCKET_NAME")
        }

        call.respond(
            httpStatus,
            HealthResponse(
                app = envConfig.appName,
                environment = envConfig.appEnv,
                status = overallStatus,
                database = dbHealth.status,
                databaseMessage = dbHealth.message,
                supportedLanguagesCount = dbHealth.languageCount,
                missingEnvKeys = envConfig.missingKeys,
                objectStorage = if (envConfig.isObjectStorageConfigured) "configured" else "not_configured",
                missingObjectStorageKeys = missingStorageKeys,
            ),
        )
    }

    head("/health") {
        val dbHealth = DatabaseFactory.checkHealth()
        val httpStatus = if (dbHealth.connected) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
        call.respond(httpStatus)
    }
}
