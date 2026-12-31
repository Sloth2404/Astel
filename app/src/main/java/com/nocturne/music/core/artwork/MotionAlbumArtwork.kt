package com.nocturne.music.core.artwork

import java.util.Locale

/**
 * Apple Music-style animated album artwork bundled with Astel.
 *
 * Only Tool's *Lateralus* ships local looping cover art; Now Playing uses the
 * square loop and the album page uses the tall artwork-only loop. Every other
 * release keeps the normal static artwork. Both loops live in `assets/` so they
 * play offline and do not depend on any provider's animated-artwork
 * availability. Each asset is the full 20-second, 600-frame source animation,
 * which is cyclic by design so its loop point is continuous.
 */
enum class MotionAlbumArtwork(
    /** 1:1 full 20 s loop used by the Now Playing cover. */
    val squareAssetUrl: String,
    /** 3:4 artwork-only full 20 s loop used by the album page header backdrop. */
    val tallAssetUrl: String,
) {
    LATERALUS(
        squareAssetUrl = "asset:///lateralus_motion_square.mp4",
        tallAssetUrl = "asset:///lateralus_motion_tall.mp4",
    ),
}

/** Maps catalogue album metadata to bundled motion artwork. */
object MotionAlbumArtworkCatalog {
    private val LATERALUS_TITLE = Regex(
        "^lateralus(?:\\s*[\\(\\[\\-–—•:].*)?$",
        RegexOption.IGNORE_CASE,
    )
    fun forAlbum(albumTitle: String?, artist: String?): MotionAlbumArtwork? =
        forAlbum(albumTitle, listOf(artist))

    fun forAlbum(albumTitle: String?, artists: List<String?>): MotionAlbumArtwork? {
        val title = albumTitle?.trim().orEmpty()
        if (title.isEmpty() || !LATERALUS_TITLE.matches(title)) return null
        if (artists.none(::mentionsTool)) return null
        return MotionAlbumArtwork.LATERALUS
    }

    /** Player-side match from the track's album/artist metadata. */
    fun forQuery(query: AlbumArtworkRepository.Query?): MotionAlbumArtwork? {
        if (query == null) return null
        return forAlbum(query.album, query.artist)
    }

    private fun mentionsTool(raw: String?): Boolean {
        val value = raw?.trim().orEmpty().lowercase(Locale.ROOT)
        if (value.isEmpty()) return false
        // Catalogue rows sometimes carry the auto-generated " - Topic" channel suffix.
        return value == "tool" || value == "tool - topic"
    }
}
