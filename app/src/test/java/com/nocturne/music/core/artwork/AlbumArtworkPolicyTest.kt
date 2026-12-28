package com.nocturne.music.core.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumArtworkPolicyTest {

    @Test
    fun squareAlbumCoverDimensionsAreAcceptedAndNonSquareOrTinyAreRejected() {
        assertTrue(AlbumArtworkPolicy.isValidSquareAlbumCover(1200, 1200))
        assertTrue(AlbumArtworkPolicy.isValidSquareAlbumCover(1000, 1001))

        // Landscape YouTube thumbnail aspect ratios (16:9, 4:3) must never pass.
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(1280, 720))
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(544, 408))
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(480, 360))

        // Too small to be a sharp large player cover.
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(100, 100))
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(199, 199))
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(0, 1200))
        assertFalse(AlbumArtworkPolicy.isValidSquareAlbumCover(1200, 0))
    }

    @Test
    fun artworkSourcesAreClassifiedSoVideoThumbnailsAndAvatarsAreNeverCovers() {
        assertEquals(
            AlbumArtworkPolicy.UrlKind.VIDEO_THUMBNAIL,
            AlbumArtworkPolicy.classifyUrl("https://i.ytimg.com/vi/f9vp7Jbc0p8/hqdefault.jpg"),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.VIDEO_THUMBNAIL,
            AlbumArtworkPolicy.classifyUrl("https://img.youtube.com/vi/f9vp7Jbc0p8/0.jpg"),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.VIDEO_THUMBNAIL,
            AlbumArtworkPolicy.classifyUrl("https://i9.ytimg.com/vi/f9vp7Jbc0p8/maxresdefault.jpg"),
        )

        assertEquals(
            AlbumArtworkPolicy.UrlKind.CATALOG_COVER,
            AlbumArtworkPolicy.classifyUrl(
                "https://is1-ssl.mzstatic.com/image/thumb/Music113/v4/fb/99/8c/cover.jpg/100x100bb.jpg"
            ),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.CATALOG_COVER,
            AlbumArtworkPolicy.classifyUrl(
                "https://cdn-images.dzcdn.net/images/cover/abc/1000x1000-000000-80-0-0.jpg"
            ),
        )

        assertEquals(
            AlbumArtworkPolicy.UrlKind.PROVIDER_SQUARE,
            AlbumArtworkPolicy.classifyUrl("https://lh3.googleusercontent.com/abc=w544-h544-l90-rj"),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.PROVIDER_SQUARE,
            AlbumArtworkPolicy.classifyUrl("https://lh3.googleusercontent.com/abc=s544"),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.ARTIST_OR_UNTRUSTED,
            AlbumArtworkPolicy.classifyUrl("https://yt3.googleusercontent.com/abc=w544-h544-l90-rj"),
        )

        assertEquals(
            AlbumArtworkPolicy.UrlKind.LOCAL,
            AlbumArtworkPolicy.classifyUrl("content://media/external/audio/albumart/1"),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.LOCAL,
            AlbumArtworkPolicy.classifyUrl("file:///storage/emulated/0/cover.jpg"),
        )
        assertEquals(
            AlbumArtworkPolicy.UrlKind.LOCAL,
            AlbumArtworkPolicy.classifyUrl("/storage/emulated/0/cover.jpg"),
        )

        // Unknown remote hosts and uncropped Google thumbnails are not trusted album covers.
        assertEquals(AlbumArtworkPolicy.UrlKind.UNKNOWN, AlbumArtworkPolicy.classifyUrl("https://example.com/cover.jpg"))
        assertEquals(AlbumArtworkPolicy.UrlKind.UNKNOWN, AlbumArtworkPolicy.classifyUrl("https://lh3.googleusercontent.com/abc"))
        assertEquals(AlbumArtworkPolicy.UrlKind.UNKNOWN, AlbumArtworkPolicy.classifyUrl(null))
    }

    @Test
    fun providerSquareFallbackAllowsNonVideoSongsAndRejectsVideoOrUnknownThumbs() {
        val providerUrl = "https://lh3.googleusercontent.com/abc=w544-h544-l90-rj"
        val song = AlbumArtworkRepository.Query(
            trackId = "f9vp7Jbc0p8",
            title = "Reflection",
            artist = "TOOL",
            album = "Lateralus",
            itemType = "song",
            albumId = "MPREb_test",
            rawArtworkUri = providerUrl,
        )
        assertTrue(AlbumArtworkPolicy.providerSquareFallbackAllowed(song, providerUrl))
        // Catalog song rows sometimes have no album label in the MediaItem; the square provider
        // crop is still usable immediately instead of forcing a slow catalog lookup.
        assertTrue(
            AlbumArtworkPolicy.providerSquareFallbackAllowed(
                song.copy(album = "", albumId = null),
                providerUrl,
            )
        )
        assertTrue(
            AlbumArtworkPolicy.providerSquareFallbackAllowed(
                song.copy(itemType = null, album = "", albumId = null),
                providerUrl,
            )
        )

        assertFalse(
            AlbumArtworkPolicy.providerSquareFallbackAllowed(song.copy(itemType = "video"), providerUrl)
        )
        assertFalse(
            AlbumArtworkPolicy.providerSquareFallbackAllowed(song.copy(itemType = "album"), providerUrl)
        )
        assertFalse(
            AlbumArtworkPolicy.providerSquareFallbackAllowed(
                song,
                "https://i.ytimg.com/vi/f9vp7Jbc0p8/hqdefault.jpg",
            )
        )
        assertFalse(
            AlbumArtworkPolicy.providerSquareFallbackAllowed(
                song,
                "https://yt3.googleusercontent.com/abc=w544-h544-l90-rj",
            )
        )
    }

    @Test
    fun queryKeyIsTrackBoundAndStableAcrossDurationOrRawUrlUpdates() {
        val base = AlbumArtworkRepository.Query(
            trackId = "f9vp7Jbc0p8",
            title = "Reflection",
            artist = "TOOL",
            album = "Lateralus",
            durationMs = 0L,
            rawArtworkUri = "https://i.ytimg.com/vi/f9vp7Jbc0p8/hqdefault.jpg",
        )
        val later = base.copy(
            durationMs = 667_925L,
            rawArtworkUri = "https://is1-ssl.mzstatic.com/image/thumb/cover/544x544bb.jpg",
        )
        assertEquals(base.cacheKey(), later.cacheKey())

        // Same track metadata after artist repair/casing normalization stays one identity.
        assertEquals(base.cacheKey(), base.copy(title = "  REFLECTION ", artist = "tool").cacheKey())

        // Different track id/title/artist/album never reuses another track's cover state.
        assertNotEquals(base.cacheKey(), base.copy(trackId = "Wh1yB_MF7ck").cacheKey())
        assertNotEquals(base.cacheKey(), base.copy(title = "Right In Two").cacheKey())
        assertNotEquals(base.cacheKey(), base.copy(artist = "A Perfect Circle").cacheKey())
        assertNotEquals(base.cacheKey(), base.copy(album = "10,000 Days").cacheKey())

        // Album-level reuse key normalizes artist/album and is absent unless both are known.
        assertEquals("tool|lateralus", base.albumCacheKey())
        assertEquals("tool|lateralus", base.copy(artist = " TOOL ", album = "Lateralus").albumCacheKey())
        assertEquals(null, base.copy(album = "").albumCacheKey())
        assertEquals(null, base.copy(artist = "").albumCacheKey())
    }

    @Test
    fun catalogCoverTierUrlsStaySquareForPlayerDecodeTiers() {
        val key = ArtworkKey.parse(
            "https://is1-ssl.mzstatic.com/image/thumb/Music113/v4/fb/99/8c/cover.jpg/100x100bb.jpg"
        )!!
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music113/v4/fb/99/8c/cover.jpg/544x544bb.jpg",
            key.tierUrl(ArtworkRepository.BASE_TIER_PX),
        )
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music113/v4/fb/99/8c/cover.jpg/1200x1200bb.jpg",
            key.tierUrl(1200),
        )
    }
}
