package com.audra.music.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.content.pm.PackageInfoCompat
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
    INSTALLING,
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
    val errorMessage: String? = null,
    val isSignatureConflict: Boolean = false,
    val shouldRedownload: Boolean = false
)

sealed class InstallLaunchResult {
    data object SessionCommitted : InstallLaunchResult()
    data object AlreadyUpToDate : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data class Failed(
        val reason: String,
        val isSignatureConflict: Boolean = false,
        val shouldRedownload: Boolean = false
    ) : InstallLaunchResult()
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

        fun clearCachedUpdates(context: Context) {
            val dir = File(context.cacheDir, "updates")
            if (!dir.exists()) return
            dir.listFiles()?.forEach { file ->
                runCatching { file.delete() }
            }
        }
    }

    private data class InstalledPackageMeta(
        val versionName: String,
        val versionCode: Long,
        val signingDigests: Set<String>
    )

    private val updatesDir: File by lazy {
        File(context.cacheDir, "updates").apply { mkdirs() }
    }

    fun getInstalledVersionName(): String {
        return getInstalledPackageMeta().versionName
    }

    fun isUpdateStillNeeded(remoteVersion: String): Boolean {
        return isNewerVersion(remoteVersion, getInstalledVersionName())
    }

    fun canRequestPackageInstalls(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun clearCachedUpdates() {
        clearCachedUpdates(context)
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageMeta(): InstalledPackageMeta {
        val pm = context.packageManager
        val pkgInfo: PackageInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()

        val verName = pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        val verCode = pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it) }
            ?: BuildConfig.VERSION_CODE.toLong()
        val digests = pkgInfo?.let { extractSigningDigests(it) }.orEmpty()
        return InstalledPackageMeta(
            versionName = verName,
            versionCode = verCode,
            signingDigests = digests
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(apkFile: File): PackageInfo? {
        val pm = context.packageManager
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractSigningDigests(pkgInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            pkgInfo.signatures
        } ?: return emptySet()

        val md = runCatching { MessageDigest.getInstance("SHA-256") }.getOrNull() ?: return emptySet()
        return signatures.mapNotNull { sig ->
            runCatching {
                md.reset()
                md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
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
            val installedVersion = getInstalledVersionName()
            val candidates = fetchNewerReleasesList(installedVersion).ifEmpty {
                listOfNotNull(fetchSingleLatestRelease(installedVersion))
            }
            if (candidates.isEmpty()) {
                // Already on latest version — clean up any stale APKs left from prior updates
                clearCachedUpdates()
                return@runCatching null
            }

            // Sort newest -> oldest and pick the newest live release that includes a valid APK asset
            val sortedNewestFirst = candidates.sortedWith { a, b ->
                compareSemVer(b.cleanVersion, a.cleanVersion)
            }
            val targetIndex = sortedNewestFirst.indexOfFirst { !it.apkUrl.isNullOrBlank() }
            if (targetIndex < 0) {
                clearCachedUpdates()
                return@runCatching null
            }

            val target = sortedNewestFirst[targetIndex]
            if (!isNewerVersion(target.cleanVersion, installedVersion)) {
                clearCachedUpdates()
                return@runCatching null
            }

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

    private fun fetchNewerReleasesList(installedVersion: String): List<ParsedReleaseCandidate> {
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
                    parseReleaseCandidateIfNewer(obj, installedVersion)?.let { out.add(it) }
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchSingleLatestRelease(installedVersion: String): ParsedReleaseCandidate? {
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
                parseReleaseCandidateIfNewer(JSONObject(bodyStr), installedVersion)
            }
        }.getOrNull()
    }

    private fun parseReleaseCandidateIfNewer(json: JSONObject, installedVersion: String): ParsedReleaseCandidate? {
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
            return null
        }
        val tagName = json.optString("tag_name").trim()
        val cleanVersion = tagName.removePrefix("v").removePrefix("V")
        if (cleanVersion.isBlank() || !isNewerVersion(cleanVersion, installedVersion)) {
            return null
        }

        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L
        val shaCandidates = mutableListOf<Pair<String, String>>()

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
                        shaCandidates.add(name to dlUrl)
                    }
                }
            }
        }

        // Strictly match the APK's own .sha256 checksum (never pick a Windows .exe.sha256 asset!)
        val sha256Url: String? = if (!apkName.isNullOrBlank()) {
            shaCandidates.firstOrNull { (n, _) -> n.equals("${apkName}.sha256", ignoreCase = true) }?.second
                ?: shaCandidates.firstOrNull { (n, _) -> n.endsWith(".apk.sha256", ignoreCase = true) }?.second
        } else {
            null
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
     * Returns an already-downloaded, valid APK for [info] if present in cache.
     * Automatically removes corrupt or mismatched cached APKs so retries start clean.
     */
    fun getCachedApkFile(info: AppUpdateInfo): File? {
        val safeName = info.apkFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val file = File(updatesDir, safeName)
        if (!file.exists()) return null
        if (file.length() < 1_000_000L || (info.apkSizeBytes > 0L && file.length() != info.apkSizeBytes)) {
            runCatching { file.delete() }
            return null
        }
        val archiveInfo = getArchivePackageInfo(file)
        if (archiveInfo == null || archiveInfo.packageName != context.packageName) {
            runCatching { file.delete() }
            return null
        }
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
     * Verifies [apkFile] against the installed package (integrity, version, and signing key)
     * and commits it through Android's [PackageInstaller.Session] API so [AppUpdateInstallReceiver]
     * delivers the exact install result (success, cancel, or detailed failure reason).
     */
    suspend fun installApk(
        apkFile: File,
        expectedVersion: String? = null
    ): InstallLaunchResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() < 1_000_000L) {
            runCatching { apkFile.delete() }
            return@withContext InstallLaunchResult.Failed(
                reason = "Update file is missing or incomplete. Tap Try again to re-download.",
                shouldRedownload = true
            )
        }

        val installed = getInstalledPackageMeta()
        if (!expectedVersion.isNullOrBlank() && !isNewerVersion(expectedVersion, installed.versionName)) {
            clearCachedUpdates()
            return@withContext InstallLaunchResult.AlreadyUpToDate
        }

        // Pre-validate downloaded APK before invoking Android's installer
        val archiveInfo = getArchivePackageInfo(apkFile)
        if (archiveInfo == null) {
            runCatching { apkFile.delete() }
            return@withContext InstallLaunchResult.Failed(
                reason = "The downloaded update file couldn't be read. Tap Try again to re-download a fresh copy.",
                shouldRedownload = true
            )
        }

        if (archiveInfo.packageName != context.packageName) {
            runCatching { apkFile.delete() }
            return@withContext InstallLaunchResult.Failed(
                reason = "Downloaded APK does not match Audra (${archiveInfo.packageName}). Tap Try again to re-download.",
                shouldRedownload = true
            )
        }

        val archiveVersionName = archiveInfo.versionName.orEmpty()
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)

        if (archiveVersionName.isNotBlank() &&
            !isNewerVersion(archiveVersionName, installed.versionName) &&
            archiveVersionCode <= installed.versionCode
        ) {
            clearCachedUpdates()
            return@withContext InstallLaunchResult.AlreadyUpToDate
        }

        if (archiveVersionCode < installed.versionCode) {
            runCatching { apkFile.delete() }
            return@withContext InstallLaunchResult.Failed(
                reason = "This release build ($archiveVersionCode) is older than your installed version (${installed.versionCode}).",
                shouldRedownload = false
            )
        }

        val archiveDigests = extractSigningDigests(archiveInfo)
        if (installed.signingDigests.isNotEmpty() &&
            archiveDigests.isNotEmpty() &&
            installed.signingDigests.intersect(archiveDigests).isEmpty()
        ) {
            val targetLabel = expectedVersion?.takeIf { it.isNotBlank() } ?: archiveVersionName
            return@withContext InstallLaunchResult.Failed(
                reason = "Your installed copy of Audra uses an older signing key, so Android won't allow an in-place update. Uninstall Audra once and install v$targetLabel — future updates will install automatically.",
                isSignatureConflict = true,
                shouldRedownload = false
            )
        }

        if (!canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return@withContext runCatching {
                context.startActivity(settingsIntent)
                InstallLaunchResult.NeedsInstallPermission
            }.getOrElse {
                InstallLaunchResult.Failed(
                    reason = "Enable 'Install unknown apps' for Audra in Android Settings, then tap Try again."
                )
            }
        }

        val packageInstaller = context.packageManager.packageInstaller
        // Clean up any stale uncommitted sessions left behind by earlier interrupted attempts
        runCatching {
            packageInstaller.mySessions.forEach { oldSession ->
                if (!oldSession.isActive) {
                    runCatching { packageInstaller.abandonSession(oldSession.sessionId) }
                }
            }
        }

        var sessionId = -1
        try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

            sessionId = packageInstaller.createSession(params)
            packageInstaller.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("audra_update.apk", 0L, apkFile.length()).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                        }
                        session.fsync(output)
                    }
                }

                // Explicit Intent + FLAG_MUTABLE is required on Android 12–16 so PackageInstaller
                // can attach EXTRA_STATUS, EXTRA_STATUS_MESSAGE, and Intent.EXTRA_INTENT.
                val callbackIntent = Intent(context, AppUpdateInstallReceiver::class.java).apply {
                    action = AppUpdateInstallReceiver.ACTION_INSTALL_RESULT
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags
                )
                session.commit(pendingIntent.intentSender)
            }
            InstallLaunchResult.SessionCommitted
        } catch (ce: CancellationException) {
            if (sessionId != -1) runCatching { packageInstaller.abandonSession(sessionId) }
            throw ce
        } catch (e: Exception) {
            if (sessionId != -1) runCatching { packageInstaller.abandonSession(sessionId) }
            Log.e(TAG, "Failed to commit PackageInstaller session", e)
            InstallLaunchResult.Failed(
                reason = e.message?.takeIf { it.isNotBlank() }?.let { "Could not start installer ($it). Tap Try again." }
                    ?: "Could not start Android's installer. Tap Try again.",
                shouldRedownload = false
            )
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
                val rawBody = resp.body?.string().orEmpty()
                val lines = rawBody.lines().map { it.trim() }.filter { it.isNotBlank() }
                // Prefer the line whose filename matches our APK or ends with .apk; ignore non-APK checksums
                val matchingLine = lines.firstOrNull { it.contains(file.name, ignoreCase = true) }
                    ?: lines.firstOrNull { it.contains(".apk", ignoreCase = true) }
                    ?: lines.firstOrNull { line ->
                        val parts = line.split(Regex("\\s+"))
                        parts.size == 1 && parts[0].matches(Regex("[0-9a-fA-F]{64}"))
                    }
                matchingLine?.split(Regex("\\s+"))?.firstOrNull()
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
        var searchFrom = 20
        while (searchFrom < maxChars) {
            val idx = text.indexOf(". ", startIndex = searchFrom)
            if (idx !in 20..maxChars) break
            val prefix = text.substring(0, idx + 1)
            val isAbbrev = prefix.endsWith("e.g.", ignoreCase = true) ||
                prefix.endsWith("i.e.", ignoreCase = true) ||
                prefix.endsWith("vs.", ignoreCase = true)
            if (!isAbbrev) {
                return prefix
            }
            searchFrom = idx + 2
        }
        val cut = text.take(maxChars).substringBeforeLast(' ').trimEnd(',', ';', '—', '-', '(')
        return "$cut…"
    }
}
