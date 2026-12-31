package com.nocturne.music.core.artwork

import java.util.Locale

/**
 * Apple Music-style animated album artwork bundled with Astel.
 *
 * Only Tool's *Lateralus* album page ships a local looping cover; Now Playing
 * and every other release keep the normal static artwork. The loop lives in
 * `assets/` so it plays offline and does not depend on any provider's
 * animated-artwork availability.
 */
enum class MotionAlbumArtwork(
    /** 3:4 artwork-only seamless loop used by the album page header backdrop. */
    val tallAssetUrl: String,
) {
    LATERALUS(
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

    private fun mentionsTool(raw: String?): Boolean {
        val value = raw?.trim().orEmpty().lowercase(Locale.ROOT)
        if (value.isEmpty()) return false
        // Catalogue rows sometimes carry the auto-generated " - Topic" channel suffix.
        return value == "tool" || value == "tool - topic"
    }
}
