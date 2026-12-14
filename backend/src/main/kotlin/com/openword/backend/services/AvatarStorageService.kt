package com.openword.backend.services

import com.openword.backend.config.EnvConfig
import com.openword.backend.security.ValidationException
import org.slf4j.LoggerFactory
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import java.net.URI
import java.util.UUID

data class UploadedAvatar(
    val objectKey: String,
    val publicUrl: String,
)

class AvatarStorageService(
    private val envConfig: EnvConfig,
) {
    private val logger = LoggerFactory.getLogger(AvatarStorageService::class.java)

    private val s3Client: S3Client? by lazy {
        if (!envConfig.isObjectStorageConfigured) {
            logger.warn("Neon Object Storage (AWS_*) env vars not configured; avatar S3 uploads disabled.")
            null
        } else {
            S3Client.builder()
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .endpointOverride(URI.create(envConfig.awsEndpointUrlS3.trimEnd('/')))
                .region(Region.of(envConfig.awsRegion.ifBlank { "us-east-1" }))
                .credentialsProvider(
                    StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(envConfig.awsAccessKeyId, envConfig.awsSecretAccessKey),
                    ),
                )
                .forcePathStyle(true)
                .build()
        }
    }

    fun uploadAvatar(
        userId: UUID,
        bytes: ByteArray,
        declaredContentType: String? = null,
    ): UploadedAvatar {
        val client = s3Client ?: throw ValidationException(
            message = "Object storage is not configured on the server.",
            code = "STORAGE_UNCONFIGURED",
        )
        if (bytes.isEmpty()) {
            throw ValidationException("Uploaded avatar file is empty.", "EMPTY_FILE")
        }
        if (bytes.size > MAX_AVATAR_BYTES) {
            throw ValidationException("Avatar image exceeds maximum size of 2 MB.", "AVATAR_TOO_LARGE")
        }

        val (detectedMime, ext) = detectImageFormat(bytes)
            ?: throw ValidationException(
                message = "Unsupported image format. Please upload a valid JPEG, PNG, or WebP image.",
                code = "INVALID_IMAGE_TYPE",
            )

        if (!declaredContentType.isNullOrBlank()) {
            val clean = declaredContentType.substringBefore(";").trim().lowercase()
            if (clean !in setOf("image/jpeg", "image/jpg", "image/png", "image/webp", "application/octet-stream")) {
                throw ValidationException("Unsupported image MIME type: $clean", "INVALID_IMAGE_MIME")
            }
        }

        val bucket = envConfig.avatarBucketName
        val objectKey = "avatars/$userId/avatar_${System.currentTimeMillis()}.$ext"
        val putReq = PutObjectRequest.builder()
            .bucket(bucket)
            .key(objectKey)
            .contentType(detectedMime)
            .cacheControl("public, max-age=31536000")
            .build()

        client.putObject(putReq, RequestBody.fromBytes(bytes))
        val endpoint = envConfig.awsEndpointUrlS3.trimEnd('/')
        val publicUrl = "$endpoint/$bucket/$objectKey"
        return UploadedAvatar(objectKey = objectKey, publicUrl = publicUrl)
    }

    fun deleteObjectQuietly(objectKey: String?) {
        val cleanKey = objectKey?.trim()?.takeIf { it.isNotBlank() } ?: return
        val client = s3Client ?: return
        runCatching {
            client.deleteObject(
                DeleteObjectRequest.builder()
                    .bucket(envConfig.avatarBucketName)
                    .key(cleanKey)
                    .build(),
            )
        }.onFailure { ex ->
            logger.warn("Failed to delete avatar object {}: {}", cleanKey, ex.message)
        }
    }

    private fun detectImageFormat(bytes: ByteArray): Pair<String, String>? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg" to "jpg"
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return "image/png" to "png"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp" to "webp"
        }
        return null
    }

    companion object {
        const val MAX_AVATAR_BYTES = 2 * 1024 * 1024 // 2 MB
    }
}
