package com.nocturne.music.core.updater

import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * GitHub Releases channel used by Nocturne's in-app updater.
 *
 * "Check Update" queries the latest published release of this repository, picks the release APK
 * asset, downloads it, verifies its SHA-256 digest (from the release asset metadata, or the
 * attached `SHA256SUMS.txt` when the API does not expose a digest) and hands it to the system
 * package installer.
 */
object GitHubReleaseChannel {
    const val OWNER = "Sloth2404"
    const val REPO = "Nocturne"
    const val API_LATEST_RELEASE_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$OWNER/$REPO/releases"
}

internal data class GitHubReleaseDto(
    val tag_name: String? = null,
    val name: String? = null,
    val body: String? = null,
    val html_url: String? = null,
    val published_at: String? = null,
    val draft: Boolean? = null,
    val prerelease: Boolean? = null,
    val assets: List<GitHubAssetDto>? = null,
)

internal data class GitHubAssetDto(
    val name: String? = null,
    val browser_download_url: String? = null,
    val size: Long? = null,
    val digest: String? = null,
    val content_type: String? = null,
)

/** Result of parsing a GitHub "latest release" API payload. */
internal data class ParsedGitHubRelease(
    val info: UpdateInfo,
    val apkAssetName: String,
    /** URL of an attached `SHA256SUMS.txt` asset, used only when the API exposes no digest. */
    val fallbackChecksumUrl: String?,
)

private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
private val MULTI_BLANK_LINES_REGEX = Regex("\\n{3,}")

/** Normalizes a version name / tag: trims whitespace and strips a single leading `v`/`V`. */
internal fun normalizeVersionName(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.startsWith("v", ignoreCase = true)) trimmed.substring(1).trim() else trimmed
}

/** Splits a version name into numeric components, ignoring pre-release/build suffixes. */
internal fun parseVersionParts(version: String): List<Int> {
    val core = normalizeVersionName(version).substringBefore('-').substringBefore('+')
    if (core.isBlank()) return listOf(0)
    return core.split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

/**
 * Returns true when [remoteVersion] is strictly newer than [currentVersion] using dotted numeric
 * comparison (so 1.10.0 > 1.9.0). A stable release is newer than a pre-release with the same
 * numeric components; pre-releases are never considered newer than the matching stable version.
 */
internal fun isVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
    val remote = parseVersionParts(remoteVersion)
    val current = parseVersionParts(currentVersion)
    val count = maxOf(remote.size, current.size)
    for (i in 0 until count) {
        val r = remote.getOrElse(i) { 0 }
        val c = current.getOrElse(i) { 0 }
        if (r != c) return r > c
    }
    val remoteStable = !normalizeVersionName(remoteVersion).contains('-')
    val currentStable = !normalizeVersionName(currentVersion).contains('-')
    return remoteStable && !currentStable
}

/** True for https URLs hosted on GitHub or GitHub's release asset CDN. */
internal fun isTrustedGitHubDownloadUrl(url: String?, requireRepoPath: Boolean = false): Boolean {
    val trimmed = url?.trim().orEmpty()
    if (!trimmed.startsWith("https://")) return false
    val host = trimmed.substringAfter("https://").substringBefore('/').substringBefore(':').lowercase(Locale.US)
    if (host == "github.com") {
        if (!requireRepoPath) return true
        val path = trimmed.substringAfter("https://").substringAfter('/')
        return path.startsWith("${GitHubReleaseChannel.OWNER}/${GitHubReleaseChannel.REPO}/releases/", ignoreCase = true)
    }
    return host == "objects.githubusercontent.com" ||
        host == "release-assets.githubusercontent.com" ||
        host.endsWith(".githubusercontent.com")
}

/** Picks the release APK asset (preferring `*-release.apk` over debug builds). */
internal fun selectApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
    val apks = assets.filter { asset ->
        val name = asset.name.orEmpty()
        name.endsWith(".apk", ignoreCase = true) && isTrustedGitHubDownloadUrl(asset.browser_download_url)
    }
    return apks.firstOrNull { it.name.orEmpty().contains("release", ignoreCase = true) }
        ?: apks.firstOrNull { !it.name.orEmpty().contains("debug", ignoreCase = true) }
        ?: apks.firstOrNull()
}

/** Formats an asset size in bytes as a short human-readable string such as `64.5 MB`. */
internal fun formatReleaseSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0L) return null
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

/** Formats GitHub's ISO-8601 `published_at` timestamp as e.g. `25 December 2026`. */
internal fun formatReleaseDate(publishedAt: String?): String? {
    val raw = publishedAt?.trim().orEmpty()
    if (raw.isBlank()) return null
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(raw)
        if (date != null) {
            SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(date)
        } else {
            raw.substringBefore('T').takeIf { it.length >= 10 }
        }
    } catch (_: Exception) {
        raw.substringBefore('T').takeIf { it.length >= 10 }
    }
}

/** Extracts a lowercase SHA-256 from GitHub's asset `digest` field (`sha256:<hex>`). */
internal fun parseSha256FromDigest(digest: String?): String? {
    val value = digest?.trim().orEmpty()
    if (!value.startsWith("sha256:", ignoreCase = true)) return null
    val hex = value.substringAfter(':').trim()
    return hex.lowercase(Locale.US).takeIf { SHA256_REGEX.matches(it) }
}

/** Finds the SHA-256 for [assetName] inside a `SHA256SUMS.txt` payload. */
internal fun parseSha256Sums(text: String, assetName: String): String? {
    if (text.isBlank() || assetName.isBlank()) return null
    for (rawLine in text.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        val parts = line.split(Regex("\\s+"), limit = 2)
        if (parts.size != 2) continue
        val hash = parts[0].trim()
        if (!SHA256_REGEX.matches(hash)) continue
        val name = parts[1].trim().trimStart('*').substringAfterLast('/')
        if (name.equals(assetName, ignoreCase = true)) return hash.lowercase(Locale.US)
    }
    return null
}

/**
 * Converts GitHub-flavored markdown release notes into the plain text shape expected by
 * [parseReleaseNotesToChangelog]: drops markdown tables and horizontal rules, unwraps links,
 * removes bold/italic/inline-code markers and collapses blank lines.
 */
internal fun cleanReleaseNotes(body: String?): String {
    if (body.isNullOrBlank()) return ""
    val keptLines = body.replace("\r\n", "\n").lines().filter { rawLine ->
        val trimmed = rawLine.trim()
        if (trimmed.startsWith("|") && trimmed.endsWith("|")) return@filter false
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") return@filter false
        true
    }
    var text = keptLines.joinToString("\n")
    text = MARKDOWN_LINK_REGEX.replace(text) { match -> match.groupValues[1] }
    text = text
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
    return text.replace(MULTI_BLANK_LINES_REGEX, "\n\n").trim()
}

/**
 * Parses the GitHub `/releases/latest` JSON payload into an [UpdateInfo] ready for the existing
 * download/install pipeline. Throws [IllegalArgumentException] when the payload is not a usable
 * published release with a downloadable APK asset.
 */
internal fun parseGitHubRelease(json: String): ParsedGitHubRelease {
    val dto = try {
        Gson().fromJson(json, GitHubReleaseDto::class.java)
    } catch (e: Exception) {
        throw IllegalArgumentException("Invalid GitHub release response", e)
    } ?: throw IllegalArgumentException("Empty GitHub release response")
    require(dto.draft != true) { "Release is still a draft" }
    val versionName = normalizeVersionName(dto.tag_name)
    require(versionName.isNotBlank()) { "Release has no tag" }
    val assets = dto.assets.orEmpty()
    val apk = selectApkAsset(assets) ?: throw IllegalArgumentException("Release has no APK asset")
    val downloadUrl = apk.browser_download_url?.trim().orEmpty()
    require(isTrustedGitHubDownloadUrl(downloadUrl, requireRepoPath = true)) {
        "Release APK is not hosted on GitHub"
    }
    val notes = cleanReleaseNotes(dto.body)
    val sha256 = parseSha256FromDigest(apk.digest)
    val checksumUrl = assets.firstOrNull { asset ->
        asset.name.orEmpty().equals("SHA256SUMS.txt", ignoreCase = true) &&
            isTrustedGitHubDownloadUrl(asset.browser_download_url, requireRepoPath = true)
    }?.browser_download_url?.trim()
    val info = UpdateInfo(
        versionCode = 0,
        versionName = versionName,
        releaseNotes = notes,
        downloadUrl = downloadUrl,
        sha256 = sha256,
        bannerUrl = null,
        size = formatReleaseSize(apk.size),
        releaseDate = formatReleaseDate(dto.published_at),
        changelog = null,
        additionalNotes = null,
    )
    return ParsedGitHubRelease(
        info = info,
        apkAssetName = apk.name.orEmpty(),
        fallbackChecksumUrl = checksumUrl,
    )
}
