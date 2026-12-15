package com.audra.music.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.audra.music.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

enum class AppUpdateStatus {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    ERROR
}

@Immutable
data class AppUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val releaseTitle: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256Url: String?,
    val releaseHtmlUrl: String,
    val summaryHeadline: String,
    val whatsNewItems: List<String>,
    val extraChangesCount: Int = 0
)

@Immutable
data class AppUpdateState(
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val info: AppUpdateInfo? = null,
    val isDialogVisible: Boolean = false,
    val isMinimized: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progress: Float = 0f,
    val downloadedApkPath: String? = null,
    val errorMessage: String? = null
)

sealed class InstallLaunchResult {
    data object LaunchedInstaller : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data class Failed(val reason: String) : InstallLaunchResult()
}

class AppUpdateManager(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()
) {
    companion object {
        private const val TAG = "AudraUpdater"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/1nsayne/Audra/releases/latest"
        private const val USER_AGENT = "Audra-Android/${BuildConfig.VERSION_NAME}"

        private val ALLOWED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com",
            "raw.githubusercontent.com"
        )

        fun isNewerVersion(remoteRaw: String, currentRaw: String = BuildConfig.VERSION_NAME): Boolean {
            val remote = parseSemVer(remoteRaw) ?: return false
            val current = parseSemVer(currentRaw) ?: return false
            if (remote.first != current.first) return remote.first > current.first
            if (remote.second != current.second) return remote.second > current.second
            return remote.third > current.third
        }

        private fun parseSemVer(raw: String): Triple<Int, Int, Int>? {
            val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
            val parts = clean.split(".")
            if (parts.size < 2) return null
            val maj = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val min = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val pat = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return Triple(maj, min, pat)
        }

        fun formatMegabytes(bytes: Long): String {
            if (bytes <= 0L) return ""
            val mb = bytes / (1024.0 * 1024.0)
            return "%.1f MB".format(mb)
        }
    }

    private val updatesDir: File by lazy {
        File(context.cacheDir, "updates").apply { mkdirs() }
    }

    /**
     * Checks GitHub Releases for a strictly newer Audra release with an APK asset.
     * Returns null when already up to date or if offline.
     */
    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "GitHub release check HTTP ${resp.code}")
                    return@use null
                }
                val bodyStr = resp.body?.string().orEmpty()
                if (bodyStr.isBlank()) return@use null
                val json = JSONObject(bodyStr)
                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return@use null
                }

                val tagName = json.optString("tag_name").trim()
                val cleanVersion = tagName.removePrefix("v").removePrefix("V")
                if (cleanVersion.isBlank() || !isNewerVersion(cleanVersion, BuildConfig.VERSION_NAME)) {
                    return@use null
                }

                val assets = json.optJSONArray("assets") ?: return@use null
                var apkUrl: String? = null
                var apkName: String? = null
                var apkSize = 0L
                var sha256Url: String? = null

                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").trim()
                    val dlUrl = asset.optString("browser_download_url").trim()
                    if (!isTrustedReleaseUrl(dlUrl)) continue
                    when {
                        name.endsWith(".apk", ignoreCase = true) -> {
                            apkUrl = dlUrl
                            apkName = name
                            apkSize = asset.optLong("size", 0L)
                        }
                        name.endsWith(".sha256", ignoreCase = true) -> {
                            sha256Url = dlUrl
                        }
                    }
                }

                val safeApkUrl = apkUrl ?: return@use null
                val safeApkName = apkName ?: "Audra-$tagName.apk"
                val rawName = json.optString("name").ifBlank { "Audra $tagName" }
                val rawBody = json.optString("body").orEmpty()
                val htmlUrl = json.optString("html_url").ifBlank {
                    "https://github.com/1nsayne/Audra/releases/tag/$tagName"
                }

                val summary = summarizeReleaseNotesForUsers(rawBody, rawName)
                AppUpdateInfo(
                    latestVersion = cleanVersion,
                    tagName = tagName,
                    releaseTitle = summary.title,
                    apkDownloadUrl = safeApkUrl,
                    apkFileName = safeApkName,
                    apkSizeBytes = apkSize,
                    sha256Url = sha256Url,
                    releaseHtmlUrl = htmlUrl,
                    summaryHeadline = summary.headline,
                    whatsNewItems = summary.bullets,
                    extraChangesCount = summary.extraCount
                )
            }
        }.getOrElse { e ->
            Log.w(TAG, "checkForUpdate failed", e)
            null
        }
    }

    /**
     * Returns an already-downloaded and non-empty APK for [info] if present in cache.
     */
    fun getCachedApkFile(info: AppUpdateInfo): File? {
        val safeName = info.apkFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val file = File(updatesDir, safeName)
        if (!file.exists() || file.length() < 1_000_000L) return null
        if (info.apkSizeBytes > 0L && file.length() != info.apkSizeBytes) return null
        return file
    }

    /**
     * Downloads the release APK with live progress updates, validates its host and SHA-256 checksum
     * (when a .sha256 asset is attached), and returns the ready-to-install APK file.
     */
    suspend fun downloadUpdateApk(
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit,
        onVerifying: () -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!isTrustedReleaseUrl(info.apkDownloadUrl)) {
            throw SecurityException("Untrusted download URL")
        }

        val safeName = info.apkFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        // Reuse valid cached APK if already downloaded earlier
        val alreadyReady = getCachedApkFile(info)
        if (alreadyReady != null) {
            onVerifying()
            if (verifySha256IfAvailable(alreadyReady, info.sha256Url)) {
                return@withContext alreadyReady
            } else {
                alreadyReady.delete()
            }
        }

        // Remove older cached APKs to keep storage tidy
        updatesDir.listFiles()?.forEach { f ->
            if (f.name != safeName && f.name != partFile.name) {
                runCatching { f.delete() }
            }
        }
        if (partFile.exists()) partFile.delete()

        val req = Request.Builder()
            .url(info.apkDownloadUrl)
            .header("User-Agent", USER_AGENT)
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Download failed (HTTP ${resp.code})")
                }
                val finalUrl = resp.request.url.toString()
                if (!isTrustedReleaseUrl(finalUrl)) {
                    throw SecurityException("Redirected to untrusted host")
                }

                val body = resp.body ?: throw IllegalStateException("Empty download body")
                val total = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                var lastEmitMs = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 140L || (total > 0L && downloaded >= total)) {
                                lastEmitMs = now
                                val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                onProgress(downloaded, total, frac)
                            }
                        }
                        output.flush()
                    }
                }
            }

            onVerifying()
            if (!verifySha256IfAvailable(partFile, info.sha256Url)) {
                partFile.delete()
                throw SecurityException("Integrity check failed — please try downloading again")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            targetFile
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            throw e
        }
    }

    /**
     * Launches Android's native package installer for [apkFile] via FileProvider.
     * On Android 8+ (API 26+), guides the user to enable "Allow from this source" if not granted yet.
     */
    fun launchApkInstaller(apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) {
            return InstallLaunchResult.Failed("Update file missing — please download again")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(settingsIntent)
                InstallLaunchResult.NeedsInstallPermission
            }.getOrElse {
                InstallLaunchResult.Failed("Enable 'Install unknown apps' for Audra in Android Settings")
            }
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LaunchedInstaller
        }.getOrElse { e ->
            Log.e(TAG, "Failed to launch APK installer", e)
            InstallLaunchResult.Failed("Could not open Android installer")
        }
    }

    private fun verifySha256IfAvailable(file: File, sha256Url: String?): Boolean {
        if (sha256Url.isNullOrBlank() || !isTrustedReleaseUrl(sha256Url)) return true
        val expectedHex = runCatching {
            val req = Request.Builder()
                .url(sha256Url)
                .header("User-Agent", USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()?.trim()?.split(Regex("\\s+"))?.firstOrNull()
                    ?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
            }
        }.getOrNull() ?: return true

        val actualHex = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull() ?: return false

        return actualHex.equals(expectedHex, ignoreCase = true)
    }

    private fun isTrustedReleaseUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase()
        return host in ALLOWED_DOWNLOAD_HOSTS || host.endsWith(".githubusercontent.com")
    }

    private data class FriendlySummary(
        val title: String,
        val headline: String,
        val bullets: List<String>,
        val extraCount: Int
    )

    /**
     * Turns raw GitHub Release Markdown (compiled from PATCH_NOTES.md) into a short,
     * warm, human-friendly "What's New" summary with zero markdown symbols or dev jargon.
     */
    private fun summarizeReleaseNotesForUsers(rawBody: String, fallbackTitle: String): FriendlySummary {
        // Drop everything from "### Download & Install" or horizontal rule before install section
        val withoutInstall = rawBody
            .substringBefore("### Download & Install")
            .substringBefore("### Install")
            // Strip HTML tables (What's New screenshot grids) and markdown images
            .replace(Regex("(?s)<table.*?</table>"), "")
            .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")

        var cleanTitle = fallbackTitle.trim()
        val highlights = mutableListOf<String>()
        val bulletItems = mutableListOf<String>()
        var inHighlightsSection = false
        var inIncludedPatchesTable = false

        for (rawLine in withoutInstall.lines()) {
            val line = rawLine.trim()
            if (line.isBlank() || line == "---") continue

            // Extract codename from top "## Audra vX.Y.Z — *Codename*" heading if present
            if (line.startsWith("## ") && line.contains("—")) {
                val codename = line.substringAfter("—").replace("*", "").trim()
                if (codename.isNotBlank()) cleanTitle = codename
                continue
            }

            if (line.startsWith("### ")) {
                val heading = line.removePrefix("### ").lowercase()
                inHighlightsSection = heading.contains("highlight")
                inIncludedPatchesTable = heading.contains("included patches")
                continue
            }
            if (line.startsWith("#### ")) {
                inHighlightsSection = false
                inIncludedPatchesTable = false
                continue
            }
            if (inIncludedPatchesTable || line.startsWith("|")) continue

            // Skip Release Scope banner line
            if (line.startsWith(">") && line.contains("Release Scope", ignoreCase = true)) continue

            if (inHighlightsSection && (line.startsWith(">") || line.startsWith("- ") || line.startsWith("* "))) {
                val cleaned = humanizeLine(line.removePrefix(">").removePrefix("- ").removePrefix("* "))
                if (cleaned.isNotBlank()) highlights.add(cleaned)
                continue
            }

            if (line.startsWith("- ") || line.startsWith("* ")) {
                val cleaned = humanizeBullet(line.removePrefix("- ").removePrefix("* "))
                if (cleaned.isNotBlank()) bulletItems.add(cleaned)
            }
        }

        val headline = highlights.firstOrNull()
            ?.let { truncateSentence(it, maxChars = 155) }
            ?: "New features, smoother playback, and polish are ready for Audra."

        val maxDisplayed = 5
        val displayedBullets = bulletItems.distinct().take(maxDisplayed)
        val extraCount = (bulletItems.distinct().size - displayedBullets.size).coerceAtLeast(0)

        return FriendlySummary(
            title = cleanTitle,
            headline = headline,
            bullets = displayedBullets,
            extraCount = extraCount
        )
    }

    private fun humanizeBullet(raw: String): String {
        val text = humanizeLine(raw)
        if (text.isBlank()) return ""
        // Keep bold title + concise first sentence so each bullet reads cleanly in 1-2 lines
        val colonIdx = text.indexOf(':')
        if (colonIdx in 4..52) {
            val head = text.substring(0, colonIdx).trim()
            val tail = text.substring(colonIdx + 1).trim()
            val shortTail = truncateSentence(tail, maxChars = 88)
            return if (shortTail.isNotBlank()) "$head — $shortTail" else head
        }
        return truncateSentence(text, maxChars = 110)
    }

    private fun humanizeLine(raw: String): String {
        var s = raw.trim()
        // Strip leading version pills like "`v1.1.14` " or "**`v1.1.6`** (*Codename*): "
        s = s.replace(Regex("""^\*?\*?`?v?\d+\.\d+\.\d+`?\*?\*?\s*(?:\([^)]*\))?\s*:?\s*"""), "")
        // Strip optional "Patch Highlights:" label
        s = s.replace(Regex("""^(?:\*\*)?(?:Patch\s+)?Highlights:(?:\*\*)?\s*""", RegexOption.IGNORE_CASE), "")
        // Strip inline HTML tags & decode common entities
        s = s.replace(Regex("""<[^>]+>"""), "")
            .replace("&amp;", "&")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&nbsp;", " ")
        // Strip markdown links [text](url) -> text
        s = s.replace(Regex("""\[([^]]+)]\([^)]+\)"""), "$1")
        // Strip markdown bold/italic/code markers
        s = s.replace("**", "").replace("__", "").replace("`", "")
        s = s.replace(Regex("""(?<!\w)\*([^*]+)\*(?!\w)"""), "$1")
        // Soften technical identifiers into everyday words
        val replacements = listOf(
            "ForwardingSimpleBasePlayer" to "playback controls",
            "QueueForwardingPlayer" to "queue playback",
            "InnerTube VISIONOS" to "fast YouTube streaming",
            "VISIONOS InnerTube client" to "faster audio streaming",
            "VISIONOS" to "faster audio streaming",
            "LocalAudraLayout" to "adaptive screen layouts",
            "ArtworkPaletteExtractor" to "dynamic colors",
            "MediaMetadataRetriever" to "embedded cover art",
            "AES-256-GCM" to "encrypted",
            "network_security_config" to "HTTPS-only security",
            "android:allowBackup=\"false\"" to "private on-device storage",
            "FileProvider" to "secure system installer",
            "MediaSession" to "lockscreen & Bluetooth",
            "ArtistScreen" to "Artist Page",
            "Spotify oEmbed" to "official Spotify covers",
            "AudraIosSwitch" to "clean toggles",
            "version.properties" to "automatic versioning"
        )
        for ((tech, friendly) in replacements) {
            s = s.replace(tech, friendly, ignoreCase = true)
        }
        return s.replace(Regex("""\s+"""), " ").trim()
    }

    private fun truncateSentence(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val firstPeriod = text.indexOf(". ")
        if (firstPeriod in 20..maxChars) {
            return text.substring(0, firstPeriod + 1)
        }
        val cut = text.take(maxChars).substringBeforeLast(' ').trimEnd(',', ';', '—', '-')
        return "$cut…"
    }
}
