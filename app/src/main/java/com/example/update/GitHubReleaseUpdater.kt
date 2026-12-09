package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class GitHubReleaseAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    @Json(name = "content_type") val contentType: String? = null
)

data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "published_at") val publishedAt: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

interface GitHubReleaseApi {
    @Headers(
        "Accept: application/vnd.github+json",
        "User-Agent: EncodalSwiftKey-Android"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubReleaseDto

    @Headers(
        "Accept: application/vnd.github+json",
        "User-Agent: EncodalSwiftKey-Android"
    )
    @GET("repos/{owner}/{repo}/releases")
    suspend fun getReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 5
    ): List<GitHubReleaseDto>
}

data class ReleaseUpdateInfo(
    val tagName: String,
    val title: String,
    val whatsNewBody: String,
    val htmlUrl: String,
    val publishedDate: String,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val isNewerThanCurrent: Boolean
)

data class LocalWhatsNewItem(
    val title: String,
    val detail: String
)

object GitHubReleaseUpdater {

    val builtInWhatsNew: List<LocalWhatsNewItem> = listOf(
        LocalWhatsNewItem(
            title = "Core KeyboardView (QWERTY & Special Symbols)",
            detail = "Full standard QWERTY layout with corner symbol hints, long-press accent & symbol picker, ?123 and =\\< symbol pages, and glowing Flow swipe."
        ),
        LocalWhatsNewItem(
            title = "Copilot AI Companion & Meme Maker",
            detail = "Rewrite tones, compose drafts, run Smart Fix & quick replies, and generate custom AI stickers and memes."
        ),
        LocalWhatsNewItem(
            title = "100+ Themes, Photo Art & 700+ Languages",
            detail = "Personalize with colorful themes or your own photos and type seamlessly across up to 5 active languages."
        ),
        LocalWhatsNewItem(
            title = "Google Sign-In & Cloud Sync",
            detail = "Back up and restore your keyboard theme, layout preferences, learned words, and pinned clipboard clips."
        )
    )

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val api: GitHubReleaseApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubReleaseApi::class.java)
    }

    fun parseOwnerRepo(input: String): Pair<String, String>? {
        val cleaned = input.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .trim('/')
        val parts = cleaned.split("/").filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        if (owner.isBlank() || repo.isBlank()) return null
        return owner to repo
    }

    suspend fun fetchLatestRelease(repoInput: String): Result<ReleaseUpdateInfo> = withContext(Dispatchers.IO) {
        val parsed = parseOwnerRepo(repoInput)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid GitHub repo as owner/repo"))
        val (owner, repo) = parsed

        return@withContext try {
            val dto = try {
                api.getLatestRelease(owner, repo)
            } catch (http: HttpException) {
                if (http.code() == 404) {
                    val list = api.getReleases(owner, repo).filter { !it.draft }
                    list.firstOrNull() ?: throw IllegalStateException("No published GitHub releases found for $owner/$repo.")
                } else {
                    throw http
                }
            }

            val apkAsset = dto.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
            }

            val info = ReleaseUpdateInfo(
                tagName = dto.tagName.ifBlank { "v${BuildConfig.VERSION_NAME}" },
                title = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                whatsNewBody = dto.body?.takeIf { it.isNotBlank() } ?: "New Encodal SwiftKey release available.",
                htmlUrl = dto.htmlUrl,
                publishedDate = dto.publishedAt?.take(10).orEmpty(),
                apkAssetName = apkAsset?.name,
                apkDownloadUrl = apkAsset?.browserDownloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L,
                isNewerThanCurrent = isRemoteVersionNewer(dto.tagName, BuildConfig.VERSION_NAME)
            )
            Result.success(info)
        } catch (e: HttpException) {
            val msg = when (e.code()) {
                404 -> "Repository or releases not found for $owner/$repo."
                403 -> "GitHub API rate limit reached. Try again shortly."
                else -> "GitHub API error (${e.code()})."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isRemoteVersionNewer(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = extractVersionParts(remoteTag)
        val localParts = extractVersionParts(currentVersion)
        if (remoteParts.isEmpty() || localParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun extractVersionParts(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return clean.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    }

    fun downloadApkDirectly(
        context: Context,
        apkUrl: String,
        apkFileName: String
    ): Result<Long> {
        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return Result.failure(IllegalStateException("DownloadManager unavailable on this device"))
            val safeName = apkFileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
                .ifBlank { "encodal-swiftkey-release.apk" }
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("Encodal SwiftKey ($safeName)")
                .setDescription("Downloading release APK from GitHub")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setMimeType("application/vnd.android.package-archive")
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeName)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            val downloadId = dm.enqueue(request)
            Result.success(downloadId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openExternalReleaseUrl(context: Context, url: String) {
        if (url.isBlank()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun formatFileSizeMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
