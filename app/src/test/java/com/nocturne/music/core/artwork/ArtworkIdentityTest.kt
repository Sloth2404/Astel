package com.nocturne.music.core.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkIdentityTest {

    @Test
    fun youtubeThumbnailExtractionReadsTheEmbeddedVideoId() {
        assertEquals(
            "f9vp7Jbc0p8",
            ArtworkIdentity.youtubeVideoIdFromThumbnailUrl("https://i.ytimg.com/vi/f9vp7Jbc0p8/hqdefault.jpg"),
        )
        assertEquals(
            "dQw4w9WgXcQ",
            ArtworkIdentity.youtubeVideoIdFromThumbnailUrl("https://i.ytimg.com/vi_webp/dQw4w9WgXcQ/maxresdefault.webp"),
        )
        assertEquals(
            "dQw4w9WgXcQ",
            ArtworkIdentity.youtubeVideoIdFromThumbnailUrl("https://img.youtube.com/vi/dQw4w9WgXcQ/0.jpg?sqp=abc"),
        )
        assertNull(
            ArtworkIdentity.youtubeVideoIdFromThumbnailUrl(
                "https://yt3.googleusercontent.com/abc=w544-h544-l90-rj"
            ),
        )
    }

    @Test
    fun matchingThumbnailIsPreservedAndMismatchedThumbnailIsReplacedByTheTracksOwn() {
        val track = "f9vp7Jbc0p8"
        val same = "https://i.ytimg.com/vi/$track/maxresdefault.jpg"
        assertEquals(same, ArtworkIdentity.sanitizeTrackArtworkUrl(same, track))

        val other = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"
        val repaired = ArtworkIdentity.sanitizeTrackArtworkUrl(other, track)
        assertEquals(ArtworkIdentity.canonicalYouTubeThumbnail(track), repaired)
        assertTrue(repaired!!.contains(track))
        assertTrue(!repaired.contains("dQw4w9WgXcQ"))
    }

    @Test
    fun blankOrUnverifiedCatalogArtworkOnYouTubeTrackFallsBackToOwnThumbnail() {
        val track = "f9vp7Jbc0p8"
        assertEquals(
            ArtworkIdentity.canonicalYouTubeThumbnail(track),
            ArtworkIdentity.sanitizeTrackArtworkUrl(null, track),
        )
        assertEquals(
            ArtworkIdentity.canonicalYouTubeThumbnail(track),
            ArtworkIdentity.sanitizeTrackArtworkUrl(
                "https://is1-ssl.mzstatic.com/image/thumb/other/100x100bb.jpg",
                track,
            ),
        )
        assertEquals(
            ArtworkIdentity.canonicalYouTubeThumbnail(track),
            ArtworkIdentity.sanitizeTrackArtworkUrl(
                "https://e-cdns-images.dzcdn.net/images/cover/abc/500x500-000000-80-0-0.jpg",
                track,
            ),
        )
    }

    @Test
    fun providerOwnedGoogleArtworkAndLocalArtworkArePreserved() {
        val track = "f9vp7Jbc0p8"
        val google = "https://yt3.googleusercontent.com/abc=w544-h544-l90-rj"
        assertEquals(google, ArtworkIdentity.sanitizeTrackArtworkUrl(google, track))

        val localAlbumArt = "content://media/external/audio/albumart/42"
        val localAudioId = "content://media/external/audio/media/99"
        assertEquals(localAlbumArt, ArtworkIdentity.sanitizeTrackArtworkUrl(localAlbumArt, localAudioId))
        assertNull(ArtworkIdentity.sanitizeTrackArtworkUrl(null, localAudioId))
    }

    @Test
    fun persistedRowsWithUnverifiedRemoteArtUseTheTracksOwnThumbnail() {
        val track = "f9vp7Jbc0p8"
        val previousTracksGoogleArt = "https://yt3.googleusercontent.com/previous-song=w544-h544-l90-rj"
        // A fresh provider response may carry verified Google artwork...
        assertEquals(
            previousTracksGoogleArt,
            ArtworkIdentity.sanitizeTrackArtworkUrl(previousTracksGoogleArt, track),
        )
        // ...but once persisted, a Google/Spotify/catalog URL cannot be tied to this video id,
        // so it must not survive as this track's artwork.
        assertEquals(
            ArtworkIdentity.canonicalYouTubeThumbnail(track),
            ArtworkIdentity.sanitizePersistedArtworkUrl(previousTracksGoogleArt, track),
        )
        assertEquals(
            ArtworkIdentity.canonicalYouTubeThumbnail(track),
            ArtworkIdentity.sanitizePersistedArtworkUrl("https://i.scdn.co/image/abc", track),
        )
        assertEquals(
            ArtworkIdentity.canonicalYouTubeThumbnail(track),
            ArtworkIdentity.sanitizePersistedArtworkUrl("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", track),
        )
        // Matching YouTube thumbnails and local artwork remain valid persisted identities.
        val ownThumb = "https://i.ytimg.com/vi/$track/hqdefault.jpg"
        assertEquals(ownThumb, ArtworkIdentity.sanitizePersistedArtworkUrl(ownThumb, track))
        val localArt = "content://media/external/audio/albumart/42"
        assertEquals(localArt, ArtworkIdentity.sanitizePersistedArtworkUrl(localArt, track))
    }

    @Test
    fun collectionIdsAreNotMistakenForYouTubeVideoIds() {
        val albumId = "MPREb_BkcxcEobLUY"
        assertEquals(false, ArtworkIdentity.isValidYouTubeVideoId(albumId))
        assertEquals(false, ArtworkIdentity.isValidYouTubeVideoId("12345678901"))
        assertEquals(true, ArtworkIdentity.isValidYouTubeVideoId("f9vp7Jbc0p8"))
        val albumArt = "https://yt3.googleusercontent.com/album=w360-h360-l90-rj"
        assertEquals(albumArt, ArtworkIdentity.sanitizeTrackArtworkUrl(albumArt, albumId))
    }
}
