package com.nocturne.music.core.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.gson.Gson
import kotlinx.coroutines.ensureActive
import com.nocturne.music.BuildConfig
import com.nocturne.music.R
import com.nocturne.music.core.utils.NocturneLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ChangelogItem(
    val title: String,
    val description: String? = null
)

internal fun Gson.parseUpdateInfo(json: String): UpdateInfo {
    // Gson may bypass Kotlin constructor defaults for missing or null JSON fields.
    val info = requireNotNull(fromJson(json, UpdateInfo::class.java))
    require(info.versionCode >= 0 && !info.versionName.isNullOrBlank() && !info.downloadUrl.isNullOrBlank())
    return info.copy(
        releaseNotes = info.releaseNotes.orEmpty(),
        changelog = info.changelog?.filterNotNull()?.filter { !it.title.isNullOrBlank() }
    )
}

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String? = "",
    val downloadUrl: String,
    val sha256: String? = null,
    val bannerUrl: String? = null,
    val size: String? = null,
    val releaseDate: String? = null,
    val changelog: List<ChangelogItem>? = null,
    val additionalNotes: String? = null
)

fun parseReleaseNotesToChangelog(notes: String?): List<ChangelogItem> {
    if (notes.isNullOrBlank()) return emptyList()
    val lines = notes.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val items = mutableListOf<ChangelogItem>()

    var currentTitle: String? = null
    val currentDesc = StringBuilder()

    fun flush() {
        if (currentTitle != null) {
            items.add(ChangelogItem(currentTitle!!, currentDesc.toString().trim().ifEmpty { null }))
            currentDesc.clear()
            currentTitle = null
        }
    }

    for (line in lines) {
        if (line.startsWith("#")) {
            flush()
            currentTitle = line.trimStart('#').trim()
        } else if (line.contains(":") && (line.startsWith("•") || line.startsWith("-") || !line.contains("\n"))) {
            flush()
            val colonIdx = line.indexOf(":")
            val titlePart = line.substring(0, colonIdx).removePrefix("•").removePrefix("-").trim()
            val descPart = line.substring(colonIdx + 1).trim()
            items.add(ChangelogItem(titlePart, descPart.ifEmpty { null }))
        } else if (line.startsWith("•") || line.startsWith("-")) {
            flush()
            currentTitle = line.removePrefix("•").removePrefix("-").trim()
        } else {
            if (currentTitle != null) {
                if (currentDesc.isNotEmpty()) currentDesc.append("\n")
                currentDesc.append(line)
            } else {
                if (line.contains(":")) {
                    val colonIdx = line.indexOf(":")
                    val titlePart = line.substring(0, colonIdx).trim()
                    val descPart = line.substring(colonIdx + 1).trim()
                    items.add(ChangelogItem(titlePart, descPart.ifEmpty { null }))
                } else {
                    items.add(ChangelogItem(line, null))
                }
            }
        }
    }
    flush()
    return items
}

sealed class UpdateState {
    object Idle : UpdateState()
    data class UpdateAvailable(val info: UpdateInfo) : UpdateState()
    data class Downloading(val progress: Float) : UpdateState() // 0.0 to 1.0
    data class Downloaded(val info: UpdateInfo, val file: File) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

sealed class CheckResult {
    object UpToDate : CheckResult()
    data class UpdateFound(val info: UpdateInfo) : CheckResult()
    data class Error(val message: String) : CheckResult()
}

@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    val bannerManager: UpdateBannerManager
) {
    companion object {
        private const val PREFS_NAME = "nocturne_updater_prefs"
        private const val KEY_CACHED_UPDATE_INFO = "cached_update_info_json"
        private const val KEY_DOWNLOADED_APK_VERSION_CODE = "downloaded_apk_version_code"
        private const val KEY_DOWNLOADED_APK_VERSION_NAME = "downloaded_apk_version_name"
        private const val KEY_DOWNLOADED_APK_SHA256 = "downloaded_apk_sha256"
        private const val KEY_LAST_NOTIFIED_UPDATE = "last_notified_update_version"
    }

    private val gson = Gson()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _latestInfo = MutableStateFlow<UpdateInfo?>(null)
    val latestInfo: StateFlow<UpdateInfo?> = _latestInfo.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    fun getDownloadedApkFile(): File {
        val cacheDir = context.externalCacheDir ?: context.cacheDir
        return File(cacheDir, "update.apk")
    }

    fun isDownloadedApkReady(targetVersionName: String, expectedSha: String? = null): Boolean {
        val apkFile = getDownloadedApkFile()
        if (!apkFile.exists() || apkFile.length() <= 0) return false
        val recordedName = prefs.getString(KEY_DOWNLOADED_APK_VERSION_NAME, null)
        if (recordedName.isNullOrBlank() ||
            normalizeVersionName(recordedName) != normalizeVersionName(targetVersionName)
        ) return false
        if (!expectedSha.isNullOrBlank()) {
            val actualSha = sha256OfFile(apkFile) ?: return false
            if (!actualSha.equals(expectedSha.trim(), ignoreCase = true)) {
                apkFile.delete()
                return false
            }
        }
        return true
    }

    fun cleanupInstalledApk(
        currentVersionCode: Int,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ) {
        try {
            val downloadedName = prefs.getString(KEY_DOWNLOADED_APK_VERSION_NAME, null)
            val downloadedCode = prefs.getInt(KEY_DOWNLOADED_APK_VERSION_CODE, -1)
            val installedIsNewerOrSame = !downloadedName.isNullOrBlank() &&
                !isVersionNewer(downloadedName, currentVersionName)
            val legacyInstalled = downloadedName.isNullOrBlank() &&
                downloadedCode != -1 &&
                currentVersionCode >= downloadedCode
            if (installedIsNewerOrSame || legacyInstalled) {
                val apkFile = getDownloadedApkFile()
                if (apkFile.exists()) {
                    apkFile.delete()
                    NocturneLog.d("UpdateManager", "Cleaned up downloaded update.apk for installed version $currentVersionName")
                }
                prefs.edit()
                    .remove(KEY_DOWNLOADED_APK_VERSION_CODE)
                    .remove(KEY_DOWNLOADED_APK_VERSION_NAME)
                    .remove(KEY_DOWNLOADED_APK_SHA256)
                    .apply()
            }
        } catch (e: Exception) {
            NocturneLog.w("UpdateManager", "Failed to clean up installed APK: ${e.message}")
        }
    }

    init {
        try {
            val cachedJson = prefs.getString(KEY_CACHED_UPDATE_INFO, null)
            if (!cachedJson.isNullOrBlank()) {
                val parsed = gson.parseUpdateInfo(cachedJson)
                _latestInfo.value = parsed
                val apkFile = getDownloadedApkFile()
                if (isDownloadedApkReady(parsed.versionName, parsed.sha256)) {
                    _updateState.value = UpdateState.Downloaded(parsed, apkFile)
                }
            }
        } catch (_: Exception) {}
    }

    fun resetState() {
        _updateState.value = UpdateState.Idle
    }

    suspend fun checkForUpdates(
        currentVersionCode: Int,
        postNotificationOnFound: Boolean = true
    ): CheckResult = withContext(Dispatchers.IO) {
        _isChecking.value = true
        try {
            val currentVersionName = BuildConfig.VERSION_NAME
            // Automatically purge leftover update.apk if app was already upgraded
            cleanupInstalledApk(currentVersionCode, currentVersionName)

            // Optional remote banner sync (no-op while no banner URL is configured)
            try {
                bannerManager.syncBanner()
            } catch (_: Exception) {
            }

            val request = Request.Builder()
                .url(GitHubReleaseChannel.API_LATEST_RELEASE_URL)
                .cacheControl(okhttp3.CacheControl.Builder().noCache().noStore().build())
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "Nocturne/$currentVersionName")
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
                .build()
            val (httpCode, body) = okHttpClient.newCall(request).execute().use { response ->
                response.code to response.body?.string()
            }

            when {
                httpCode == 404 -> return@withContext CheckResult.Error("No releases published on GitHub yet")
                httpCode == 403 || httpCode == 429 ->
                    return@withContext CheckResult.Error("GitHub rate limit reached. Try again in a few minutes.")
                httpCode !in 200..299 || body.isNullOrBlank() ->
                    return@withContext CheckResult.Error("Unable to fetch update info (HTTP $httpCode)")
            }

            val parsed = try {
                parseGitHubRelease(body)
            } catch (e: Exception) {
                NocturneLog.w("UpdateManager", "Invalid release payload: ${NocturneLog.describe(e)}")
                return@withContext CheckResult.Error("Invalid release info from GitHub")
            }

            var updateInfo = parsed.info
            // Releases published before GitHub exposed asset digests ship a SHA256SUMS.txt asset.
            if (updateInfo.sha256.isNullOrBlank() && !parsed.fallbackChecksumUrl.isNullOrBlank()) {
                val checksum = fetchChecksumSha(parsed.fallbackChecksumUrl, parsed.apkAssetName, currentVersionName)
                if (!checksum.isNullOrBlank()) updateInfo = updateInfo.copy(sha256 = checksum)
            }

            // Persist latest release info to memory and disk for offline & up-to-date display
            _latestInfo.value = updateInfo
            try {
                prefs.edit().putString(KEY_CACHED_UPDATE_INFO, gson.toJson(updateInfo)).apply()
            } catch (_: Exception) {
            }

            if (isVersionNewer(updateInfo.versionName, currentVersionName)) {
                val apkFile = getDownloadedApkFile()
                if (isDownloadedApkReady(updateInfo.versionName, updateInfo.sha256)) {
                    _updateState.value = UpdateState.Downloaded(updateInfo, apkFile)
                } else {
                    _updateState.value = UpdateState.UpdateAvailable(updateInfo)
                }
                if (postNotificationOnFound) {
                    showUpdateNotification(updateInfo)
                }
                CheckResult.UpdateFound(updateInfo)
            } else {
                cleanupInstalledApk(currentVersionCode, currentVersionName)
                _updateState.value = UpdateState.Idle
                CheckResult.UpToDate
            }
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            NocturneLog.w("UpdateManager", "Update check failed: ${NocturneLog.describe(e)}")
            CheckResult.Error(e.message ?: "Network error")
        } finally {
            _isChecking.value = false
        }
    }

    private fun fetchChecksumSha(url: String, assetName: String, currentVersionName: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Nocturne/$currentVersionName")
                .header("Accept", "text/plain")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val text = response.body?.string() ?: return null
                parseSha256Sums(text, assetName)
            }
        } catch (e: Exception) {
            NocturneLog.w("UpdateManager", "Checksum fetch failed: ${NocturneLog.describe(e)}")
            null
        }
    }

    suspend fun downloadAndInstallUpdate(updateInfo: UpdateInfo) {
        withContext(Dispatchers.IO) {
            try {
                _updateState.value = UpdateState.Downloading(0f)

                val request = Request.Builder()
                    .url(updateInfo.downloadUrl)
                    .header("Accept", "application/octet-stream")
                    .header("User-Agent", "Nocturne/${BuildConfig.VERSION_NAME}")
                    .build()
                val apkFile = getDownloadedApkFile()
                val expectedSha = updateInfo.sha256?.trim()?.lowercase()
                val stage = File.createTempFile("nocturne-update-", ".apk", apkFile.parentFile)
                try {
                    val call = okHttpClient.newCall(request)
                    // The catalog deadline is too short for an APK on slower mobile connections.
                    call.timeout().timeout(10, java.util.concurrent.TimeUnit.MINUTES)
                    call.execute().use { response ->
                        val body = response.body
                        if (response.code != 200 || body == null) {
                            _updateState.value = UpdateState.Error("Failed to start download")
                            return@withContext
                        }
                        val expectedLength = body.contentLength()
                        var copied = 0L
                        var lastPercent = -1
                        FileOutputStream(stage).use { output ->
                            val input = body.byteStream()
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                copied += count
                                if (expectedLength > 0) {
                                    val percent = (100L * copied / expectedLength).toInt()
                                    if (percent != lastPercent) {
                                        _updateState.value = UpdateState.Downloading(percent / 100f)
                                        lastPercent = percent
                                    }
                                }
                            }
                        }
                        check(copied > 0L && (expectedLength < 0L || copied == expectedLength))
                    }
                    if (expectedSha != null && sha256OfFile(stage) != expectedSha) {
                        _updateState.value = UpdateState.Error("Update file failed integrity verification")
                        return@withContext
                    }
                    if (!isValidUpdateApk(stage, updateInfo)) {
                        _updateState.value = UpdateState.Error("Downloaded file is not a valid Astel update")
                        return@withContext
                    }
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    check(stage.renameTo(apkFile))
                } finally {
                    stage.delete()
                }

                // Persist downloaded APK version and SHA for cross-navigation and cross-session persistence
                prefs.edit()
                    .remove(KEY_DOWNLOADED_APK_VERSION_CODE)
                    .putString(KEY_DOWNLOADED_APK_VERSION_NAME, normalizeVersionName(updateInfo.versionName))
                    .putString(KEY_DOWNLOADED_APK_SHA256, expectedSha ?: "")
                    .apply()

                _updateState.value = UpdateState.Downloaded(updateInfo, apkFile)
                installApk(apkFile)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                NocturneLog.w("UpdateManager", "Download failed: ${NocturneLog.describe(e)}")
                _updateState.value = UpdateState.Error("Download failed")
            }
        }
    }

    fun installDownloadedApk() {
        val ready = _updateState.value as? UpdateState.Downloaded ?: return
        installApk(ready.file)
    }

    private fun isValidUpdateApk(stage: File, updateInfo: UpdateInfo): Boolean {
        return try {
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val archive = pm.getPackageArchiveInfo(stage.absolutePath, 0) ?: return false
            if (archive.packageName != context.packageName) return false
            @Suppress("DEPRECATION")
            val installed = pm.getPackageInfo(context.packageName, 0)
            val installedCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(installed)
            val archiveCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(archive)
            // Must be a strictly newer build of the same package.
            if (archiveCode <= installedCode) return false
            if (updateInfo.versionCode > 0 && archiveCode != updateInfo.versionCode.toLong()) return false
            // When both names are available they must describe the same release.
            val archiveName = normalizeVersionName(archive.versionName)
            val expectedName = normalizeVersionName(updateInfo.versionName)
            if (archiveName.isNotBlank() && expectedName.isNotBlank() && archiveName != expectedName) return false
            true
        } catch (e: Exception) {
            NocturneLog.w("UpdateManager", "APK validation failed: ${NocturneLog.describe(e)}")
            false
        }
    }

    private fun sha256OfFile(file: File): String? {
        return try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            NocturneLog.w("UpdateManager", "Checksum computation failed: ${NocturneLog.describe(e)}")
            null
        }
    }

    fun installApk(apkFile: File) {
        try {
            if (!apkFile.exists() || apkFile.length() <= 0) {
                NocturneLog.w("UpdateManager", "Cannot install: APK file does not exist or is empty")
                return
            }

            // Android 8.0+ requires the user to allow "Install unknown apps" for Astel. Open the
            // per-app settings screen once; the downloaded state stays ready so Install can be
            // tapped again after the permission is granted.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val manageIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                try {
                    context.startActivity(manageIntent)
                } catch (e: Exception) {
                    try {
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        })
                    } catch (_: Exception) {
                    }
                }
                return
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            val resInfoList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            for (resolveInfo in resInfoList) {
                val pkg = resolveInfo.activityInfo.packageName
                context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            // Keep the Downloaded state so the user can retry launching the installer.
            NocturneLog.w("UpdateManager", "Installer launch failed: ${NocturneLog.describe(e)}")
        }
    }

    private fun showUpdateNotification(updateInfo: UpdateInfo) {
        // Notify at most once per release version so cold starts do not keep re-posting the same alert.
        val normalizedVersion = normalizeVersionName(updateInfo.versionName)
        if (prefs.getString(KEY_LAST_NOTIFIED_UPDATE, null) == normalizedVersion) return
        prefs.edit().putString(KEY_LAST_NOTIFIED_UPDATE, normalizedVersion).apply()

        val channelId = "NOCTURNE_UPDATES"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "App Updates",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when a new Astel release is available"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            nm?.createNotificationChannel(channel)
        }

        val intent = Intent(context, com.nocturne.music.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_update", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            2001,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val bodyText = "Astel V${updateInfo.versionName} is ready to install. Tap to update."
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Update Available")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(updateInfo.releaseNotes.orEmpty().ifBlank { bodyText }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val canPostNotification = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (canPostNotification) {
            try {
                NotificationManagerCompat.from(context).notify(2001, builder.build())
            } catch (e: Exception) {
                NocturneLog.w("UpdateManager", "Notification failed: ${NocturneLog.describe(e)}")
            }
        }
    }
}
