package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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

data class ApkVerificationInfo(
    val isValidArchive: Boolean,
    val isMatchingPackage: Boolean,
    val archivePackageName: String?,
    val archiveVersionName: String?
)

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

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
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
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

    fun sanitizeApkFileName(rawName: String?): String {
        val cleaned = rawName.orEmpty().replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        val base = cleaned.ifBlank { "encodal-swiftkey-release.apk" }
        return if (base.endsWith(".apk", ignoreCase = true)) base else "$base.apk"
    }

    fun getUpdatesDirectory(context: Context): File {
        return File(context.cacheDir, "updates").apply { mkdirs() }
    }

    fun isValidApkHeaderBytes(header: ByteArray, length: Int): Boolean {
        if (length < 4) return false
        return header[0] == 0x50.toByte() && // 'P'
            header[1] == 0x4B.toByte() &&    // 'K'
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 4L) return false
        return runCatching {
            val header = ByteArray(4)
            FileInputStream(file).use { input ->
                val read = input.read(header)
                isValidApkHeaderBytes(header, read)
            }
        }.getOrDefault(false)
    }

    fun getExistingDownloadedApk(
        context: Context,
        apkFileName: String?,
        expectedSizeBytes: Long = 0L
    ): File? {
        val safeName = sanitizeApkFileName(apkFileName)
        val file = File(getUpdatesDirectory(context), safeName)
        if (!file.exists() || !isValidApkFile(file)) return null
        if (expectedSizeBytes > 0L && file.length() != expectedSizeBytes) return null
        return file
    }

    suspend fun downloadApkInApp(
        context: Context,
        apkUrl: String,
        apkFileName: String?,
        expectedSizeBytes: Long = 0L,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit = { _, _ -> },
        onSpeedProgress: ((bytesDownloaded: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanUrl = apkUrl.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Update download URL must use HTTPS."))
        }
        val updatesDir = getUpdatesDirectory(context)
        val safeName = sanitizeApkFileName(apkFileName)
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        return@withContext try {
            // Remove stale partial/old APKs before starting a fresh download
            updatesDir.listFiles()?.forEach { existing ->
                if (existing.name != partFile.name && existing.name != targetFile.name && existing.isFile) {
                    runCatching { existing.delete() }
                }
            }
            if (partFile.exists()) runCatching { partFile.delete() }

            val request = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                .header("User-Agent", "EncodalSwiftKey-Android")
                .build()

            val call = okHttpClient.newCall(request)
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (HTTP ${response.code}). Please try again.")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty APK response from server."))

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes.coerceAtLeast(0L)
                var downloaded = 0L
                val startAtMs = System.currentTimeMillis()
                var lastReportedAtMs = startAtMs
                var lastReportedBytes = 0L
                var smoothedSpeedBps = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            val elapsedMs = (now - lastReportedAtMs).coerceAtLeast(1L)
                            if (now - lastReportedAtMs >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                val deltaBytes = (downloaded - lastReportedBytes).coerceAtLeast(0L)
                                val instantBps = (deltaBytes * 1000L) / elapsedMs
                                smoothedSpeedBps = if (smoothedSpeedBps == 0L) {
                                    instantBps
                                } else {
                                    ((smoothedSpeedBps * 3L) + instantBps) / 4L
                                }
                                lastReportedAtMs = now
                                lastReportedBytes = downloaded
                                onProgress(downloaded, totalBytes)
                                onSpeedProgress?.invoke(downloaded, totalBytes, smoothedSpeedBps)
                            }
                        }
                        output.flush()
                    }
                }
                val finalTotal = if (totalBytes > 0L) totalBytes else downloaded
                val totalElapsedMs = (System.currentTimeMillis() - startAtMs).coerceAtLeast(1L)
                val avgBps = (downloaded * 1000L) / totalElapsedMs
                onProgress(downloaded, finalTotal)
                onSpeedProgress?.invoke(downloaded, finalTotal, avgBps)
            }

            if (!isValidApkFile(partFile)) {
                runCatching { partFile.delete() }
                return@withContext Result.failure(
                    IllegalStateException("Downloaded file is not a valid Android APK package.")
                )
            }

            if (targetFile.exists()) runCatching { targetFile.delete() }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                runCatching { partFile.delete() }
            }
            Result.success(targetFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            runCatching { partFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            Result.failure(e)
        }
    }

    fun inspectDownloadedApk(context: Context, apkFile: File): ApkVerificationInfo {
        if (!isValidApkFile(apkFile)) {
            return ApkVerificationInfo(
                isValidArchive = false,
                isMatchingPackage = false,
                archivePackageName = null,
                archiveVersionName = null
            )
        }
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull()

        val archivePkg = pkgInfo?.packageName
        val archiveVer = pkgInfo?.versionName
        val matches = archivePkg == null || archivePkg == context.packageName
        return ApkVerificationInfo(
            isValidArchive = true,
            isMatchingPackage = matches,
            archivePackageName = archivePkg,
            archiveVersionName = archiveVer
        )
    }

    fun canInstallUnknownApps(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchInAppApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!isValidApkFile(apkFile)) {
            return InstallLaunchResult.Failed("Downloaded APK is missing or incomplete. Please download again.")
        }
        val check = inspectDownloadedApk(context, apkFile)
        if (!check.isMatchingPackage) {
            return InstallLaunchResult.Failed(
                "Blocked install: this APK belongs to '${check.archivePackageName}', not Encodal SwiftKey."
            )
        }
        if (!canInstallUnknownApps(context)) {
            return InstallLaunchResult.NeedsPermission
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrElse { err ->
            InstallLaunchResult.Failed(err.localizedMessage ?: "Unable to start Android package installer.")
        }
    }

    fun downloadApkDirectly(
        context: Context,
        apkUrl: String,
        apkFileName: String
    ): Result<Long> {
        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return Result.failure(IllegalStateException("DownloadManager unavailable on this device"))
            val safeName = sanitizeApkFileName(apkFileName)
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("Encodal SwiftKey ($safeName)")
                .setDescription("Downloading release APK from GitHub")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setMimeType("application/vnd.android.package-archive")
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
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

    fun formatSpeedMbps(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val megabitsPerSec = (bytesPerSec.toDouble() * 8.0) / 1_000_000.0
        return if (megabitsPerSec >= 1.0) {
            String.format(java.util.Locale.US, "%.1f Mbps", megabitsPerSec)
        } else {
            val kbps = bytesPerSec.toDouble() / 1024.0
            String.format(java.util.Locale.US, "%.0f KB/s", kbps.coerceAtLeast(1.0))
        }
    }
}
