package com.openword.backend.routes

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    val size: Long = 0,
)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class AppUpdateInfoResponse(
    val hasRelease: Boolean,
    val latestVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String?,
    val releasePageUrl: String,
)

private val updateHttpClient = HttpClient(CIO)
private val updateJson = Json { ignoreUnknownKeys = true }

fun Route.appUpdateRoutes() {
    get("/api/app/latest-release") {
        val repoUrl = "https://github.com/Ahmad-Hassan-421/OpenWord/releases"
        val result = runCatching {
            val response = updateHttpClient.get(
                "https://api.github.com/repos/Ahmad-Hassan-421/OpenWord/releases/latest",
            ) {
                header("Accept", "application/vnd.github+json")
                header("User-Agent", "OpenWord-Update-Checker")
            }
            if (response.status != HttpStatusCode.OK) {
                return@runCatching AppUpdateInfoResponse(
                    hasRelease = false,
                    latestVersion = "1.0.0",
                    releaseTitle = "No published GitHub release yet",
                    releaseNotes = "Push a tag or trigger the GitHub Actions Android Release workflow to publish an APK update.",
                    apkDownloadUrl = null,
                    apkFileName = null,
                    apkSizeBytes = 0,
                    publishedAt = null,
                    releasePageUrl = repoUrl,
                )
            }
            val rel = updateJson.decodeFromString(GitHubRelease.serializer(), response.bodyAsText())
            val apkAsset = rel.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            val cleanVersion = rel.tagName.trim().removePrefix("v").removePrefix("V").ifBlank { "1.0.0" }
            AppUpdateInfoResponse(
                hasRelease = true,
                latestVersion = cleanVersion,
                releaseTitle = rel.name.ifBlank { rel.tagName },
                releaseNotes = rel.body.ifBlank { "OpenWord Android update available." },
                apkDownloadUrl = apkAsset?.browserDownloadUrl,
                apkFileName = apkAsset?.name,
                apkSizeBytes = apkAsset?.size ?: 0,
                publishedAt = rel.publishedAt.takeIf { it.isNotBlank() },
                releasePageUrl = rel.htmlUrl.ifBlank { repoUrl },
            )
        }.getOrElse {
            AppUpdateInfoResponse(
                hasRelease = false,
                latestVersion = "1.0.0",
                releaseTitle = "Unable to check GitHub Releases",
                releaseNotes = it.message ?: "Network check failed.",
                apkDownloadUrl = null,
                apkFileName = null,
                apkSizeBytes = 0,
                publishedAt = null,
                releasePageUrl = repoUrl,
            )
        }

        call.respond(HttpStatusCode.OK, result)
    }
}
