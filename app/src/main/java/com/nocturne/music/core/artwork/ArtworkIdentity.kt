package com.nocturne.music.core.artwork

/**
 * Pure-JVM track/artwork identity guards.
 *
 * Artwork URLs are only trustworthy when they are provably tied to the track being displayed.
 * YouTube serves thumbnails under `/vi/<videoId>/...`; if that embedded video id differs from the
 * playing track's video id, the image belongs to a different video and must never be shown.
 * Catalog CDN covers (mzstatic/Deezer) stored on a YouTube track are equally unverifiable from
 * the URL alone (legacy rows could have come from a loose iTunes lookup), so a YouTube track
 * falls back to its own canonical YouTube thumbnail instead.
 */
object ArtworkIdentity {

    private val YOUTUBE_VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val YOUTUBE_THUMB_PATH = Regex("/(?:vi|vi_webp)/([A-Za-z0-9_-]{11})(?:[/?#]|$)", RegexOption.IGNORE_CASE)
    private val CATALOG_ART_HOSTS = listOf("mzstatic.com", "dzcdn.net", "deezer.com")

    fun isValidYouTubeVideoId(raw: String?): Boolean {
        val id = raw?.trim().orEmpty()
        if (id.length != 11 || id.all { it.isDigit() }) return false
        return YOUTUBE_VIDEO_ID.matches(id)
    }

    fun canonicalYouTubeThumbnail(videoId: String): String =
        "https://i.ytimg.com/vi/${videoId.trim()}/hqdefault.jpg"

    /** Extracts the video id embedded in a YouTube thumbnail URL (`.../vi<videoId>/hqdefault.jpg`). */
    fun youtubeVideoIdFromThumbnailUrl(rawUrl: String?): String? {
        val url = normalizeScheme(rawUrl?.trim().orEmpty())
        if (url.isBlank()) return null
        val host = hostOf(url)
        if (host.isBlank()) return null
        val isYouTubeHost = host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "ytimg.com" ||
            host.endsWith(".ytimg.com") ||
            host == "ggpht.com" ||
            host.endsWith(".ggpht.com")
        if (!isYouTubeHost) return null
        return YOUTUBE_THUMB_PATH.find(url)?.groupValues?.getOrNull(1)
    }

    /** True for artwork served by a catalog CDN that cannot be verified from its URL alone. */
    fun isCatalogArtworkHost(rawUrl: String?): Boolean {
        val host = hostOf(normalizeScheme(rawUrl?.trim().orEmpty()))
        if (host.isBlank()) return false
        return CATALOG_ART_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /**
     * Returns an artwork URL that is safe to associate with [trackVideoId], or null when no
     * artwork can be verified (callers render their neutral placeholder).
     *
     * - A blank URL on a YouTube video becomes that video's own canonical thumbnail.
     * - A YouTube thumbnail whose embedded video id differs from [trackVideoId] is replaced by
     *   [trackVideoId]'s own thumbnail - never the other video's image.
     * - An unverified catalog CDN cover on a YouTube track is replaced by the track's own
     *   thumbnail.
     * - Local/content/Google-hosted images from the provider's own renderer are preserved.
     */
    fun sanitizeTrackArtworkUrl(rawUrl: String?, trackVideoId: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        val videoId = trackVideoId?.trim().orEmpty()
        if (!isValidYouTubeVideoId(videoId)) {
            return trimmed.takeIf { it.isNotBlank() }
        }
        if (trimmed.isBlank()) return canonicalYouTubeThumbnail(videoId)
        val embeddedVideoId = youtubeVideoIdFromThumbnailUrl(trimmed)
        if (embeddedVideoId != null) {
            return if (embeddedVideoId == videoId) trimmed else canonicalYouTubeThumbnail(videoId)
        }
        if (isCatalogArtworkHost(trimmed)) return canonicalYouTubeThumbnail(videoId)
        return trimmed
    }

    /**
     * Sanitizer for artwork URLs loaded from persisted storage (Room rows, queue checkpoints,
     * saved widget state) where provenance has been lost. A stored YouTube-track row may carry
     * another track's Google album image, Spotify cover or legacy catalog URL because an older
     * build copied a playlist/album header onto its tracks. Only an explicitly matching YouTube
     * thumbnail or a local/content artwork path is provably owned by the video id; every other
     * remote URL is replaced by the track's own canonical YouTube thumbnail so switching tracks
     * can never keep showing the previous song's persisted artwork.
     */
    fun sanitizePersistedArtworkUrl(rawUrl: String?, trackVideoId: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        val videoId = trackVideoId?.trim().orEmpty()
        if (!isValidYouTubeVideoId(videoId)) return trimmed.takeIf { it.isNotBlank() }
        if (trimmed.isBlank()) return canonicalYouTubeThumbnail(videoId)
        val embeddedVideoId = youtubeVideoIdFromThumbnailUrl(trimmed)
        if (embeddedVideoId != null) {
            return if (embeddedVideoId == videoId) trimmed else canonicalYouTubeThumbnail(videoId)
        }
        val isRemote = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        return if (isRemote) canonicalYouTubeThumbnail(videoId) else trimmed
    }

    private fun normalizeScheme(url: String): String = when {
        url.startsWith("//") -> "https:$url"
        else -> url
    }

    private fun hostOf(url: String): String {
        val withoutScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (withoutScheme.isBlank()) return ""
        return withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@').lowercase()
    }
}
