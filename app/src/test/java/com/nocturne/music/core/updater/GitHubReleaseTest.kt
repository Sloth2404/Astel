package com.nocturne.music.core.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The in-app "Check Update" flow now reads the latest published release from GitHub Releases
 * (`Sloth2404/Nocturne`). These tests lock parsing, asset selection, version comparison,
 * release-note cleanup and checksum extraction.
 */
class GitHubReleaseTest {

    private val releaseDigest = "d91f63d26cce1fafe161822ac4b842fe6a2f2f24477c5dec9794fe003387dad8"
    private val debugDigest = "9ec041a96137143a53e0f89bc3d60fbfa00b04441743226e97e55f528c91f836"

    private fun sampleReleaseJson(
        tag: String? = "v1.7.0",
        draft: Boolean = false,
        prerelease: Boolean = false,
        digestValue: String? = "sha256:$releaseDigest",
        releaseUrl: String? = "https://github.com/Sloth2404/Nocturne/releases/download/v1.7.0/Nocturne-v1.7.0-release.apk",
        includeApk: Boolean = true,
        includeDebug: Boolean = true,
        includeChecksumAsset: Boolean = true,
    ): String {
        val assets = mutableListOf<String>()
        if (includeApk) {
            if (includeDebug) {
                assets += """{"name":"Nocturne-v1.7.0-debug.apk","size":81453581,"digest":"sha256:$debugDigest","content_type":"application/vnd.android.package-archive","browser_download_url":"https://github.com/Sloth2404/Nocturne/releases/download/v1.7.0/Nocturne-v1.7.0-debug.apk"}"""
            }
            assets += """{"name":"Nocturne-v1.7.0-release.apk","size":67635177,"digest":${if (digestValue == null) "null" else "\"$digestValue\""},"content_type":"application/vnd.android.package-archive","browser_download_url":${if (releaseUrl == null) "null" else "\"$releaseUrl\""}}"""
        }
        if (includeChecksumAsset) {
            assets += """{"name":"SHA256SUMS.txt","size":186,"digest":"sha256:181060820b90d6659b2efe280c97323c1d8074a9c1edc9f237847af964ec2c4b","content_type":"text/plain; charset=utf-8","browser_download_url":"https://github.com/Sloth2404/Nocturne/releases/download/v1.7.0/SHA256SUMS.txt"}"""
        }
        val body = "## Nocturne v1.7.0\\n\\nNocturne is a GPLv3 open-source music player.\\n\\n### Highlights\\n\\n- **Smart update checks:** fetches releases from GitHub.\\n- **Contained artwork:** covers are never cropped.\\n\\n| File | Size |\\n|---|---|\\n| `Nocturne-v1.7.0-release.apk` | 64.5 MiB |\\n\\n---\\n"
        return """{"tag_name":${if (tag == null) "null" else "\"$tag\""},"name":"Nocturne v1.7.0","body":"$body","html_url":"https://github.com/Sloth2404/Nocturne/releases/tag/v1.7.0","published_at":"2026-12-25T17:06:16Z","draft":$draft,"prerelease":$prerelease,"assets":[${assets.joinToString(",")}]}"""
    }

    @Test
    fun parsesLatestGitHubReleaseIntoUpdateInfo() {
        val parsed = parseGitHubRelease(sampleReleaseJson())
        val info = parsed.info

        assertEquals("1.7.0", info.versionName)
        // GitHub releases do not expose the Android versionCode; the download validator checks
        // the APK's own manifest instead.
        assertEquals(0, info.versionCode)
        assertEquals("Nocturne-v1.7.0-release.apk", parsed.apkAssetName)
        assertEquals(
            "https://github.com/Sloth2404/Nocturne/releases/download/v1.7.0/Nocturne-v1.7.0-release.apk",
            info.downloadUrl,
        )
        assertEquals(releaseDigest, info.sha256)
        assertEquals("64.5 MB", info.size)
        assertEquals("25 December 2026", info.releaseDate)
        assertEquals(
            "https://github.com/Sloth2404/Nocturne/releases/download/v1.7.0/SHA256SUMS.txt",
            parsed.fallbackChecksumUrl,
        )
        assertNull(info.bannerUrl)
        assertNull(info.changelog)
    }

    @Test
    fun releaseNotesAreCleanedAndParsableForTheUpdateScreen() {
        val info = parseGitHubRelease(sampleReleaseJson()).info
        val notes = info.releaseNotes.orEmpty()

        assertFalse(notes.contains("**"))
        assertFalse(notes.contains("`"))
        assertFalse(notes.contains("](http"))
        assertFalse(notes.contains("| File |"))
        assertFalse(notes.contains("|---|"))
        assertTrue(notes.contains("Nocturne is a GPLv3 open-source music player"))
        assertTrue(notes.contains("Smart update checks"))
        assertTrue(notes.contains("Highlights"))

        val items = parseReleaseNotesToChangelog(notes)
        assertTrue(items.isNotEmpty())
        assertTrue(items.any { it.title.contains("Smart update checks") })
        assertTrue(items.any { it.description?.contains("fetches releases from GitHub") == true })
    }

    @Test
    fun picksNonDebugApkWhenNoAssetIsNamedRelease() {
        val json = """{
            "tag_name":"v1.7.1","draft":false,"prerelease":false,
            "published_at":"2026-12-26T10:00:00Z",
            "assets":[
                {"name":"Nocturne-v1.7.1-debug.apk","size":1000,"browser_download_url":"https://github.com/Sloth2404/Nocturne/releases/download/v1.7.1/Nocturne-v1.7.1-debug.apk"},
                {"name":"Nocturne-v1.7.1.apk","size":2000,"browser_download_url":"https://github.com/Sloth2404/Nocturne/releases/download/v1.7.1/Nocturne-v1.7.1.apk"}
            ]}"""
        val parsed = parseGitHubRelease(json)
        assertEquals("Nocturne-v1.7.1.apk", parsed.apkAssetName)
        assertEquals("1.7.1", parsed.info.versionName)
        assertEquals("26 December 2026", parsed.info.releaseDate)
    }

    @Test
    fun missingDigestFallsBackToChecksumAsset() {
        val parsed = parseGitHubRelease(sampleReleaseJson(digestValue = null))
        assertNull(parsed.info.sha256)
        assertTrue(parsed.fallbackChecksumUrl?.endsWith("SHA256SUMS.txt") == true)

        val sums = """
            $debugDigest  Nocturne-v1.7.0-debug.apk
            $releaseDigest  Nocturne-v1.7.0-release.apk
        """.trimIndent()
        assertEquals(releaseDigest, parseSha256Sums(sums, "Nocturne-v1.7.0-release.apk"))
        assertNull(parseSha256Sums(sums, "Nocturne-v1.7.0-other.apk"))
    }

    @Test
    fun digestAndChecksumParsingValidateHex() {
        assertEquals(releaseDigest, parseSha256FromDigest("sha256:${releaseDigest.uppercase()}"))
        assertNull(parseSha256FromDigest("md5:abc"))
        assertNull(parseSha256FromDigest("sha256:not-a-hash"))
        assertNull(parseSha256FromDigest(null))

        val sums = """
            not-a-hash  file.apk
            *$releaseDigest *Nocturne-v1.7.0-release.apk
            $debugDigest  sub/dir/Nocturne-v1.7.0-debug.apk
        """.trimIndent()
        assertEquals(releaseDigest, parseSha256Sums("$releaseDigest *Nocturne-v1.7.0-release.apk", "Nocturne-v1.7.0-release.apk"))
        assertEquals(debugDigest, parseSha256Sums(sums, "Nocturne-v1.7.0-debug.apk"))
    }

    @Test
    fun rejectsDraftUntrustedOrIncompleteReleases() {
        assertTrue(runCatching { parseGitHubRelease(sampleReleaseJson(tag = null)) }.isFailure)
        assertTrue(runCatching { parseGitHubRelease(sampleReleaseJson(draft = true)) }.isFailure)
        assertTrue(runCatching { parseGitHubRelease(sampleReleaseJson(includeApk = false)) }.isFailure)
        // APK hosted outside GitHub releases must never be accepted.
        assertTrue(runCatching {
            parseGitHubRelease(
                sampleReleaseJson(includeDebug = false, releaseUrl = "https://evil.example.com/Nocturne-v1.7.0-release.apk")
            )
        }.isFailure)
        assertTrue(runCatching {
            parseGitHubRelease(
                sampleReleaseJson(includeDebug = false, releaseUrl = "http://github.com/Sloth2404/Nocturne/releases/download/v1.7.0/Nocturne-v1.7.0-release.apk")
            )
        }.isFailure)
        // An untrusted asset is skipped; only the trusted GitHub asset may be selected.
        val mixed = parseGitHubRelease(
            sampleReleaseJson(releaseUrl = "https://evil.example.com/Nocturne-v1.7.0-release.apk")
        )
        assertEquals("Nocturne-v1.7.0-debug.apk", mixed.apkAssetName)
        assertTrue(mixed.info.downloadUrl.startsWith("https://github.com/Sloth2404/Nocturne/releases/"))
        // A repo outside Nocturne's releases must not be accepted either.
        assertTrue(runCatching {
            parseGitHubRelease(
                sampleReleaseJson(
                    includeDebug = false,
                    releaseUrl = "https://github.com/someone/OtherApp/releases/download/v1.7.0/Nocturne-v1.7.0-release.apk"
                )
            )
        }.isFailure)
        assertTrue(runCatching { parseGitHubRelease("not json") }.isFailure)
    }

    @Test
    fun versionComparisonHandlesSemverAndPreReleases() {
        assertTrue(isVersionNewer("1.7.0", "1.6.0"))
        assertTrue(isVersionNewer("v1.7.0", "1.6.0"))
        assertFalse(isVersionNewer("1.6.0", "1.6.0"))
        assertFalse(isVersionNewer("1.6.0", "1.7.0"))
        assertTrue(isVersionNewer("1.10.0", "1.9.9"))
        assertTrue(isVersionNewer("1.6.1", "1.6"))
        assertFalse(isVersionNewer("1.6", "1.6.0"))
        assertTrue(isVersionNewer("1.6.0", "1.6.0-beta.1"))
        assertFalse(isVersionNewer("1.6.0-beta.1", "1.6.0"))
        assertEquals("1.7.0", normalizeVersionName("  v1.7.0 "))
        assertEquals(listOf(1, 10, 2), parseVersionParts("v1.10.2-rc1"))
    }

    @Test
    fun sizeAndDateFormatting() {
        assertEquals("64.5 MB", formatReleaseSize(67635177L))
        assertEquals("500 KB", formatReleaseSize(512000L))
        assertNull(formatReleaseSize(null))
        assertNull(formatReleaseSize(0L))
        assertEquals("25 December 2026", formatReleaseDate("2026-12-25T17:06:16Z"))
        assertNull(formatReleaseDate(null))
        assertNull(formatReleaseDate("  "))
        assertEquals("2026-12-25", formatReleaseDate("2026-12-25"))
    }
}
