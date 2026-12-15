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
import org.json.JSONArray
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
data class WhatsNewItem(
    val title: String,
    val detail: String = ""
)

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
    val whatsNewItems: List<WhatsNewItem>,
    val combinedReleaseCount: Int = 1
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
        private const val RELEASES_LIST_API = "https://api.github.com/repos/1nsayne/Audra/releases?per_page=25"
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
            return compareSemVer(remoteRaw, currentRaw) > 0
        }

        private fun compareSemVer(aRaw: String, bRaw: String): Int {
            val a = parseSemVer(aRaw) ?: return 0
            val b = parseSemVer(bRaw) ?: return 0
            if (a.first != b.first) return a.first.compareTo(b.first)
            if (a.second != b.second) return a.second.compareTo(b.second)
            return a.third.compareTo(b.third)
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

    private data class ParsedReleaseCandidate(
        val cleanVersion: String,
        val tagName: String,
        val rawName: String,
        val rawBody: String,
        val htmlUrl: String,
        val apkUrl: String?,
        val apkName: String?,
        val apkSize: Long,
        val sha256Url: String?
    )

    /**
     * Checks GitHub Releases for any newer live releases strictly above [BuildConfig.VERSION_NAME].
     * When multiple live versions exist between the user's version and the latest (e.g. 1.1.0 → 1.2.1),
     * combines all intermediate release notes into one unified, user-friendly What's New summary
     * while targeting the latest APK for download.
     */
    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = fetchNewerReleasesList().ifEmpty {
                listOfNotNull(fetchSingleLatestRelease())
            }
            if (candidates.isEmpty()) return@runCatching null

            // Sort newest -> oldest and pick the newest live release that includes a valid APK asset
            val sortedNewestFirst = candidates.sortedWith { a, b ->
                compareSemVer(b.cleanVersion, a.cleanVersion)
            }
            val targetIndex = sortedNewestFirst.indexOfFirst { !it.apkUrl.isNullOrBlank() }
            if (targetIndex < 0) return@runCatching null

            val target = sortedNewestFirst[targetIndex]
            val releasesToCombine = sortedNewestFirst.subList(targetIndex, sortedNewestFirst.size)
            val summary = summarizeCombinedReleasesForUsers(
                releaseBodiesNewestFirst = releasesToCombine.map { it.rawBody },
                fallbackTitle = target.rawName
            )

            AppUpdateInfo(
                latestVersion = target.cleanVersion,
                tagName = target.tagName,
                releaseTitle = summary.title,
                apkDownloadUrl = target.apkUrl!!,
                apkFileName = target.apkName ?: "Audra-${target.tagName}.apk",
                apkSizeBytes = target.apkSize,
                sha256Url = target.sha256Url,
                releaseHtmlUrl = target.htmlUrl,
                summaryHeadline = summary.headline,
                whatsNewItems = summary.items,
                combinedReleaseCount = releasesToCombine.size
            )
        }.getOrElse { e ->
            Log.w(TAG, "checkForUpdate failed", e)
            null
        }
    }

    private fun fetchNewerReleasesList(): List<ParsedReleaseCandidate> {
        val req = Request.Builder()
            .url(RELEASES_LIST_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val bodyStr = resp.body?.string().orEmpty()
                if (bodyStr.isBlank()) return@use emptyList()
                val arr = JSONArray(bodyStr)
                val out = mutableListOf<ParsedReleaseCandidate>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseReleaseCandidateIfNewer(obj)?.let { out.add(it) }
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchSingleLatestRelease(): ParsedReleaseCandidate? {
        val req = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "GitHub release check HTTP ${resp.code}")
                    return@use null
                }
                val bodyStr = resp.body?.string().orEmpty()
                if (bodyStr.isBlank()) return@use null
                parseReleaseCandidateIfNewer(JSONObject(bodyStr))
            }
        }.getOrNull()
    }

    private fun parseReleaseCandidateIfNewer(json: JSONObject): ParsedReleaseCandidate? {
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
            return null
        }
        val tagName = json.optString("tag_name").trim()
        val cleanVersion = tagName.removePrefix("v").removePrefix("V")
        if (cleanVersion.isBlank() || !isNewerVersion(cleanVersion, BuildConfig.VERSION_NAME)) {
            return null
        }

        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L
        var sha256Url: String? = null

        if (assets != null) {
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
        }

        val rawName = json.optString("name").ifBlank { "Audra $tagName" }
        val rawBody = json.optString("body").orEmpty()
        val htmlUrl = json.optString("html_url").ifBlank {
            "https://github.com/1nsayne/Audra/releases/tag/$tagName"
        }

        return ParsedReleaseCandidate(
            cleanVersion = cleanVersion,
            tagName = tagName,
            rawName = rawName,
            rawBody = rawBody,
            htmlUrl = htmlUrl,
            apkUrl = apkUrl,
            apkName = apkName,
            apkSize = apkSize,
            sha256Url = sha256Url
        )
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
        val items: List<WhatsNewItem>
    )

    /**
     * Combines raw GitHub Release notes across one or more releases (e.g. 1.1.0 → 1.2.1) into a
     * single unified, user-friendly, deduplicated "What's New" list with zero dev jargon.
     */
    private fun summarizeCombinedReleasesForUsers(
        releaseBodiesNewestFirst: List<String>,
        fallbackTitle: String
    ): FriendlySummary {
        var cleanTitle = fallbackTitle.trim()
        val highlights = mutableListOf<String>()
        val collectedItems = mutableListOf<WhatsNewItem>()
        val seenKeys = mutableSetOf<String>()

        for ((releaseIdx, rawBody) in releaseBodiesNewestFirst.withIndex()) {
            val withoutInstall = rawBody
                .substringBefore("### Download & Install")
                .substringBefore("### Install")
                .replace(Regex("(?s)<table.*?</table>"), "")
                .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")

            var inHighlightsSection = false
            var inIncludedPatchesTable = false

            for (rawLine in withoutInstall.lines()) {
                val line = rawLine.trim()
                if (line.isBlank() || line == "---") continue

                if (releaseIdx == 0 && line.startsWith("## ") && line.contains("—")) {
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
                if (line.startsWith(">") && line.contains("Release Scope", ignoreCase = true)) continue

                if (inHighlightsSection && (line.startsWith(">") || line.startsWith("- ") || line.startsWith("* "))) {
                    val cleaned = humanizeLine(line.removePrefix(">").removePrefix("- ").removePrefix("* "))
                    if (cleaned.isNotBlank()) highlights.add(cleaned)
                    continue
                }

                if (line.startsWith("- ") || line.startsWith("* ")) {
                    val parsed = humanizeBulletToEntry(line.removePrefix("- ").removePrefix("* "))
                    if (parsed != null) {
                        val dedupKey = parsed.title.lowercase().replace(Regex("[^a-z0-9]+"), "")
                        if (dedupKey.isNotBlank() && seenKeys.add(dedupKey)) {
                            collectedItems.add(parsed)
                        }
                    }
                }
            }
        }

        val headline = highlights.firstOrNull()
            ?.let { truncateSentence(it, maxChars = 165) }
            ?: "New features, smoother playback, and improvements are ready for Audra."

        return FriendlySummary(
            title = cleanTitle,
            headline = headline,
            items = collectedItems.take(40)
        )
    }

    private fun humanizeBulletToEntry(raw: String): WhatsNewItem? {
        val text = humanizeLine(raw)
        if (text.isBlank()) return null

        val colonIdx = text.indexOf(':')
        if (colonIdx in 3..58) {
            val head = text.substring(0, colonIdx).trim()
            val tail = text.substring(colonIdx + 1).trim()
            if (head.isNotBlank()) {
                return WhatsNewItem(
                    title = head,
                    detail = truncateSentence(tail, maxChars = 140)
                )
            }
        }

        val dashIdx = text.indexOf(" — ")
        if (dashIdx in 3..58) {
            val head = text.substring(0, dashIdx).trim()
            val tail = text.substring(dashIdx + 3).trim()
            if (head.isNotBlank()) {
                return WhatsNewItem(
                    title = head,
                    detail = truncateSentence(tail, maxChars = 140)
                )
            }
        }

        return WhatsNewItem(title = truncateSentence(text, maxChars = 140), detail = "")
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
