package com.example.update

import android.app.DownloadManager
import android.content.Context
import org.json.JSONObject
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
    @Json(name = "content_type") val contentType: String? = null,
    val digest: String? = null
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
    val isNewerThanCurrent: Boolean,
    val sha256Digest: String? = null
)

data class LocalWhatsNewItem(
    val title: String,
    val detail: String
)

data class ApkVerificationInfo(
    val isValidArchive: Boolean,
    val isMatchingPackage: Boolean,
    val isMatchingSignature: Boolean = true,
    val archivePackageName: String?,
    val archiveVersionName: String?
)

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

object GitHubReleaseUpdater {

    private data class CachedRelease(val savedAtMs: Long, val info: ReleaseUpdateInfo)
    private val releaseCache = java.util.concurrent.ConcurrentHashMap<String, CachedRelease>()
    private const val RELEASE_CACHE_TTL_MS = 5 * 60 * 1000L
    private const val RELEASE_CACHE_PREFS = "github_release_cache"

    private val ALLOWED_DOWNLOAD_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private val SHA256_HEX_REGEX = Regex("^[a-fA-F0-9]{64}$")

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
            title = "100+ Themes, Photo Art & Multilingual Support",
            detail = "Personalize with colorful themes or your own photos and switch between up to 5 active language presets."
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

    /** Release bodies are Markdown; keep only the change list, as plain text. */
    fun cleanReleaseNotes(body: String): String {
        val kept = ArrayList<String>()
        var skipping = false
        for (raw in body.lines()) {
            val line = raw.trim()
            if (line.startsWith("#")) {
                val heading = line.trimStart('#').trim()
                skipping = heading.startsWith("Direct APK Installation", ignoreCase = true)
                // The modal already titles the section.
                if (!skipping && !heading.startsWith("What's New", ignoreCase = true)) kept.add(heading)
                continue
            }
            if (skipping || line.startsWith("**Full Changelog**")) continue
            val bullet = if (line.startsWith("- ") || line.startsWith("* ")) "• " + line.drop(2) else line
            kept.add(bullet.replace("**", "").replace("`", ""))
        }
        return kept.joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
            .ifBlank { "No release notes were published for this version." }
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

    fun isAllowedDownloadUrl(url: String): Boolean {
        val clean = url.trim()
        val parsed = runCatching { java.net.URI(clean) }.getOrNull() ?: return false
        if (!"https".equals(parsed.scheme, ignoreCase = true)) return false
        val host = parsed.host?.lowercase() ?: return false
        return host in ALLOWED_DOWNLOAD_HOSTS || host.endsWith(".githubusercontent.com")
    }

    fun parseExpectedSha256(digest: String?): String? {
        val raw = digest?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val candidate = if (raw.startsWith("sha256:", ignoreCase = true)) {
            raw.substringAfter(":").trim()
        } else {
            raw.split(Regex("\\s+")).firstOrNull().orEmpty()
        }
        return candidate.lowercase().takeIf { SHA256_HEX_REGEX.matches(it) }
    }

    fun computeSha256(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyFileIntegrity(
        file: File,
        expectedSizeBytes: Long = 0L,
        expectedSha256: String? = null
    ): Result<Unit> {
        if (!isValidApkFile(file)) {
            return Result.failure(IllegalStateException("Downloaded file is not a valid Android APK package."))
        }
        if (expectedSizeBytes > 0L && file.length() != expectedSizeBytes) {
            return Result.failure(
                IllegalStateException(
                    "Download size mismatch (expected $expectedSizeBytes bytes, got ${file.length()} bytes)."
                )
            )
        }
        val expectedHex = parseExpectedSha256(expectedSha256)
        if (expectedHex != null) {
            val actualHex = runCatching { computeSha256(file) }.getOrNull()
                ?: return Result.failure(IllegalStateException("Could not compute SHA-256 checksum for APK."))
            if (!actualHex.equals(expectedHex, ignoreCase = true)) {
                return Result.failure(
                    IllegalStateException("APK integrity check failed: SHA-256 checksum does not match release metadata.")
                )
            }
        }
        return Result.success(Unit)
    }

    fun doCertFingerprintsMatch(installed: Set<String>, archive: Set<String>): Boolean {
        if (installed.isEmpty() || archive.isEmpty()) return false
        return installed.any { it in archive }
    }

    private fun extractCertFingerprints(pkgInfo: android.content.pm.PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val rawCerts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        } ?: return emptySet()

        val md = runCatching { java.security.MessageDigest.getInstance("SHA-256") }.getOrNull()
            ?: return emptySet()
        return rawCerts.mapNotNull { sig ->
            val bytes = sig?.toByteArray() ?: return@mapNotNull null
            md.reset()
            md.digest(bytes).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    suspend fun fetchLatestRelease(
        repoInput: String,
        context: Context? = null,
        forceRefresh: Boolean = false
    ): Result<ReleaseUpdateInfo> = withContext(Dispatchers.IO) {
        val parsed = parseOwnerRepo(repoInput)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid GitHub repo as owner/repo"))
        val (owner, repo) = parsed
        val cacheKey = "$owner/$repo".lowercase()
        val cachedRelease = releaseCache[cacheKey]
            ?: context?.let { readPersistedReleaseCache(it, cacheKey) }?.also { releaseCache[cacheKey] = it }
        if (!forceRefresh && cachedRelease != null && System.currentTimeMillis() - cachedRelease.savedAtMs < RELEASE_CACHE_TTL_MS) {
            return@withContext Result.success(cachedRelease.info)
        }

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
            val parsedDigest = parseExpectedSha256(apkAsset?.digest)
                ?: apkAsset?.let { asset ->
                    // Fallback: check optional sidecar "<name>.sha256" asset only over allowed HTTPS host
                    val sidecar = dto.assets.firstOrNull {
                        it.name.equals("${asset.name}.sha256", ignoreCase = true) &&
                            isAllowedDownloadUrl(it.browserDownloadUrl)
                    }
                    sidecar?.let { fetchSidecarSha256(it.browserDownloadUrl) }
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
                isNewerThanCurrent = isRemoteVersionNewer(dto.tagName, BuildConfig.VERSION_NAME),
                sha256Digest = parsedDigest
            )
            val cached = CachedRelease(System.currentTimeMillis(), info)
            releaseCache[cacheKey] = cached
            context?.let { persistReleaseCache(it, cacheKey, cached) }
            Result.success(info)
        } catch (e: HttpException) {
            if (e.code() == 403 || e.code() == 429 || e.code() >= 500) {
                val stale = releaseCache[cacheKey]
                    ?: context?.let { readPersistedReleaseCache(it, cacheKey) }?.also { releaseCache[cacheKey] = it }
                if (stale != null) return@withContext Result.success(stale.info)
            }
            val msg = when (e.code()) {
                404 -> "Repository or releases not found for $owner/$repo."
                403 -> "GitHub API rate limit reached. Try again shortly."
                else -> "GitHub API error (${e.code()})."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            val stale = releaseCache[cacheKey]
                ?: context?.let { readPersistedReleaseCache(it, cacheKey) }?.also { releaseCache[cacheKey] = it }
            if (stale != null) Result.success(stale.info) else Result.failure(e)
        }
    }

    private fun persistReleaseCache(context: Context, key: String, cached: CachedRelease) {
        runCatching {
            val info = cached.info
            val json = JSONObject()
                .put("savedAtMs", cached.savedAtMs)
                .put("tagName", info.tagName)
                .put("title", info.title)
                .put("whatsNewBody", info.whatsNewBody)
                .put("htmlUrl", info.htmlUrl)
                .put("publishedDate", info.publishedDate)
                .put("apkAssetName", info.apkAssetName ?: JSONObject.NULL)
                .put("apkDownloadUrl", info.apkDownloadUrl ?: JSONObject.NULL)
                .put("apkSizeBytes", info.apkSizeBytes)
                .put("isNewerThanCurrent", info.isNewerThanCurrent)
                .put("sha256Digest", info.sha256Digest ?: JSONObject.NULL)
            context.applicationContext.getSharedPreferences(RELEASE_CACHE_PREFS, Context.MODE_PRIVATE)
                .edit().putString(key, json.toString()).apply()
        }
    }

    private fun readPersistedReleaseCache(context: Context, key: String): CachedRelease? = runCatching {
        val raw = context.applicationContext.getSharedPreferences(RELEASE_CACHE_PREFS, Context.MODE_PRIVATE)
            .getString(key, null) ?: return@runCatching null
        val json = JSONObject(raw)
        val tag = json.optString("tagName").takeIf { it.isNotBlank() } ?: return@runCatching null
        val info = ReleaseUpdateInfo(
            tagName = tag,
            title = json.optString("title", tag),
            whatsNewBody = json.optString("whatsNewBody", "Latest release notes are cached."),
            htmlUrl = json.optString("htmlUrl", ""),
            publishedDate = json.optString("publishedDate", ""),
            apkAssetName = json.optString("apkAssetName").takeIf { it.isNotBlank() && it != "null" },
            apkDownloadUrl = json.optString("apkDownloadUrl").takeIf { it.isNotBlank() && it != "null" },
            apkSizeBytes = json.optLong("apkSizeBytes", 0L),
            isNewerThanCurrent = json.optBoolean("isNewerThanCurrent", false),
            sha256Digest = json.optString("sha256Digest").takeIf { it.matches(SHA256_HEX_REGEX) }
        )
        CachedRelease(json.optLong("savedAtMs", 0L), info)
    }.getOrNull()

    private fun fetchSidecarSha256(url: String): String? {
        if (!isAllowedDownloadUrl(url)) return null
        return runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "EncodalSwiftKey-Android").build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseExpectedSha256(resp.body?.string())
            }
        }.getOrNull()
    }

    private data class ParsedSemVer(val core: List<Int>, val prerelease: List<String>)

    private fun parseSemVer(raw: String): ParsedSemVer {
        val stripped = raw.trim().removePrefix("v").removePrefix("V").substringBefore("+")
        val coreStr = stripped.substringBefore("-")
        val preStr = if ('-' in stripped) stripped.substringAfter("-") else ""
        val core = coreStr.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val pre = if (preStr.isBlank()) emptyList() else preStr.split(".").filter { it.isNotBlank() }
        return ParsedSemVer(core, pre)
    }

    private fun comparePrerelease(remote: List<String>, local: List<String>): Int {
        if (remote.isEmpty() && local.isEmpty()) return 0
        if (remote.isEmpty()) return 1 // Stable > prerelease
        if (local.isEmpty()) return -1 // Prerelease < stable
        val maxLen = maxOf(remote.size, local.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrNull(i) ?: return -1
            val l = local.getOrNull(i) ?: return 1
            val rNum = r.toIntOrNull()
            val lNum = l.toIntOrNull()
            val cmp = when {
                rNum != null && lNum != null -> rNum.compareTo(lNum)
                rNum != null -> -1
                lNum != null -> 1
                else -> r.lowercase().compareTo(l.lowercase())
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun isRemoteVersionNewer(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseSemVer(remoteTag)
        val local = parseSemVer(currentVersion)
        if (remote.core.isEmpty() || local.core.isEmpty()) return false
        val maxLen = maxOf(remote.core.size, local.core.size)
        for (i in 0 until maxLen) {
            val r = remote.core.getOrElse(i) { 0 }
            val l = local.core.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return comparePrerelease(remote.prerelease, local.prerelease) > 0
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
        expectedSizeBytes: Long = 0L,
        expectedSha256: String? = null
    ): File? {
        val safeName = sanitizeApkFileName(apkFileName)
        val file = File(getUpdatesDirectory(context), safeName)
        if (!file.exists()) return null
        if (verifyFileIntegrity(file, expectedSizeBytes, expectedSha256).isFailure) return null
        return file
    }

    suspend fun downloadApkInApp(
        context: Context,
        apkUrl: String,
        apkFileName: String?,
        expectedSizeBytes: Long = 0L,
        expectedSha256: String? = null,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit = { _, _ -> },
        onSpeedProgress: ((bytesDownloaded: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit)? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanUrl = apkUrl.trim()
        if (!isAllowedDownloadUrl(cleanUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Blocked download: URL must use HTTPS on a verified GitHub Releases host.")
            )
        }
        val updatesDir = getUpdatesDirectory(context)
        val safeName = sanitizeApkFileName(apkFileName)
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        return@withContext try {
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
                val finalUrl = response.request.url.toString()
                if (!isAllowedDownloadUrl(finalUrl)) {
                    return@withContext Result.failure(
                        IllegalStateException("Blocked redirect to untrusted download host.")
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

            val integrity = verifyFileIntegrity(
                file = partFile,
                expectedSizeBytes = expectedSizeBytes,
                expectedSha256 = expectedSha256
            )
            if (integrity.isFailure) {
                runCatching { partFile.delete() }
                return@withContext Result.failure(integrity.exceptionOrNull()!!)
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
                isMatchingSignature = false,
                archivePackageName = null,
                archiveVersionName = null
            )
        }
        val signingFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(signingFlag.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, signingFlag)
            }
        }.getOrNull()

        val installedInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(signingFlag.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, signingFlag)
            }
        }.getOrNull()

        val archivePkg = pkgInfo?.packageName
        val archiveVer = pkgInfo?.versionName
        // Fail closed when package name cannot be parsed from archive
        val matchesPkg = archivePkg != null && archivePkg == context.packageName

        val installedCerts = extractCertFingerprints(installedInfo)
        val archiveCerts = extractCertFingerprints(pkgInfo)
        val matchesSig = if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty()) {
            doCertFingerprintsMatch(installedCerts, archiveCerts)
        } else {
            archiveCerts.isNotEmpty()
        }

        return ApkVerificationInfo(
            isValidArchive = pkgInfo != null,
            isMatchingPackage = matchesPkg,
            isMatchingSignature = matchesSig,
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
        if (!check.isValidArchive) {
            return InstallLaunchResult.Failed("Blocked install: downloaded APK could not be parsed.")
        }
        if (!check.isMatchingPackage) {
            return InstallLaunchResult.Failed(
                "Blocked install: this APK belongs to '${check.archivePackageName}', not Encodal SwiftKey."
            )
        }
        if (!check.isMatchingSignature) {
            return InstallLaunchResult.Failed(
                "Blocked install: APK signing certificate does not match the installed Encodal SwiftKey app."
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
            val cleanUrl = apkUrl.trim()
            if (!isAllowedDownloadUrl(cleanUrl)) {
                return Result.failure(
                    IllegalArgumentException("Blocked download: URL must use HTTPS on a verified GitHub Releases host.")
                )
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return Result.failure(IllegalStateException("DownloadManager unavailable on this device"))
            val safeName = sanitizeApkFileName(apkFileName)
            val request = DownloadManager.Request(Uri.parse(cleanUrl))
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
        if (url.isBlank() || !url.trim().startsWith("https://", ignoreCase = true)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())).apply {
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
