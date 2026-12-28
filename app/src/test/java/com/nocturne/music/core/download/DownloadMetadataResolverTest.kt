package com.nocturne.music.core.download

import com.nocturne.music.core.data.lyrics.LyricLine
import com.nocturne.music.core.music.TrackLinks
import com.nocturne.music.core.sources.TrackMatcher
import com.nocturne.music.core.utils.CatalogMetadataMatcher
import com.nocturne.music.core.utils.CatalogTrackMetadata
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadMetadataResolverTest {

    @Test
    fun catalogMatcher_skipsKaraokeSpoofAtIndexZeroAndSelectsRealTrack() {
        val results = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("kind", "song")
                    put("trackName", "Blinding Lights (Karaoke Version)")
                    put("artistName", "Karaoke Stars")
                    put("collectionName", "Top Karaoke Hits")
                    put("primaryGenreName", "Karaoke")
                    put("releaseDate", "2020-02-01T08:00:00Z")
                    put("trackTimeMillis", 200_000L)
                    put("artworkUrl100", "https://is1-ssl.mzstatic.com/image/thumb/karaoke/100x100bb.jpg")
                }
            )
            put(
                JSONObject().apply {
                    put("kind", "song")
                    put("trackName", "Blinding Lights")
                    put("artistName", "The Weeknd")
                    put("collectionName", "After Hours")
                    put("collectionArtistName", "The Weeknd")
                    put("primaryGenreName", "R&B/Soul")
                    put("releaseDate", "2019-11-29T08:00:00Z")
                    put("trackNumber", 9)
                    put("trackCount", 14)
                    put("discNumber", 1)
                    put("discCount", 1)
                    put("trackTimeMillis", 200_040L)
                    put("artworkUrl100", "https://is1-ssl.mzstatic.com/image/thumb/real/100x100bb.jpg")
                }
            )
        }

        val match = CatalogMetadataMatcher.selectBestCatalogMatch(
            results = results,
            queryTitle = "Blinding Lights (Official Video)",
            queryArtist = "The Weeknd - Topic",
            durationSec = 200,
        )

        assertNotNull(match)
        assertEquals("Blinding Lights", match!!.title)
        assertEquals("The Weeknd", match.artist)
        assertEquals("After Hours", match.album)
        assertEquals("R&B/Soul", match.genre)
        assertEquals("2019", match.releaseYear)
        assertEquals(9, match.trackNumber)
        assertEquals(14, match.trackCount)
        assertEquals(1, match.discNumber)
        assertEquals(1, match.discCount)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/real/100x100bb.jpg", match.artworkUrl)
    }

    @Test
    fun catalogMatcher_rejectsWrongArtistAndBadDurationMismatch() {
        val results = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("kind", "song")
                    put("trackName", "Midnight City")
                    put("artistName", "Different Artist")
                    put("collectionName", "Cover Album")
                    put("trackTimeMillis", 244_000L)
                    put("artworkUrl100", "https://is1-ssl.mzstatic.com/image/thumb/wrong/100x100bb.jpg")
                }
            )
            put(
                JSONObject().apply {
                    put("kind", "song")
                    put("trackName", "Midnight City")
                    put("artistName", "M83")
                    put("collectionName", "Short Edit")
                    put("trackTimeMillis", 90_000L)
                    put("artworkUrl100", "https://is1-ssl.mzstatic.com/image/thumb/short/100x100bb.jpg")
                }
            )
        }

        val match = CatalogMetadataMatcher.selectBestCatalogMatch(
            results = results,
            queryTitle = "Midnight City",
            queryArtist = "M83",
            durationSec = 244,
        )

        assertNull(match)
    }

    @Test
    fun mergeMetadata_enrichesDistributorChannelAndNoisyVideoTitleWithoutDownloadsAlbumPollution() {
        val merged = DownloadMetadataResolver.mergeMetadata(
            videoId = "BddP6PYo2gs",
            rawTitle = "Kesariya (Official Video) | Arijit Singh",
            rawArtist = "T-Series",
            callerMeta = null,
            targetMeta = TrackMatcher.Target(
                title = "Kesariya (Official Video)",
                artist = "SonyMusicIndiaVEVO",
                durationSec = 268,
            ),
            trackLinks = TrackLinks(
                videoId = "BddP6PYo2gs",
                title = "Kesariya",
                artist = "Pritam, Arijit Singh, Amitabh Bhattacharya",
                albumName = "Brahmastra (Original Motion Picture Soundtrack)",
            ),
            catalogMeta = CatalogTrackMetadata(
                title = "Kesariya",
                artist = "Pritam & Arijit Singh",
                album = "Brahmāstra (Original Motion Picture Soundtrack)",
                albumArtist = "Pritam",
                genre = "Bollywood",
                releaseYear = "2022",
                trackNumber = 1,
                trackCount = 5,
                discNumber = 1,
                discCount = 1,
                artworkUrl = "https://is1-ssl.mzstatic.com/image/thumb/kesariya/100x100bb.jpg",
            ),
            fetchedLyrics = "[00:12.34] Mujhko itna bataaye koi",
        )

        assertEquals("Kesariya", merged.title)
        assertEquals("Pritam, Arijit Singh, Amitabh Bhattacharya", merged.artist)
        assertEquals("Brahmāstra (Original Motion Picture Soundtrack)", merged.album)
        assertEquals("Pritam", merged.albumArtist)
        assertEquals("Bollywood", merged.genre)
        assertEquals("2022", merged.year)
        assertEquals(1, merged.trackNumber)
        assertEquals(5, merged.totalTracks)
        assertEquals(1, merged.discNumber)
        assertEquals(1, merged.totalDiscs)
        assertEquals("[00:12.34] Mujhko itna bataaye koi", merged.lyrics)
    }

    @Test
    fun mergeMetadata_neverFallsBackToPlaylistFolderNameWhenAlbumUnknown() {
        val merged = DownloadMetadataResolver.mergeMetadata(
            videoId = "abc123def45",
            rawTitle = "Unreleased Demo",
            rawArtist = "Indie Artist - Topic",
            callerMeta = null,
        )

        assertEquals("Unreleased Demo", merged.title)
        assertEquals("Indie Artist", merged.artist)
        assertEquals("", merged.album)
        assertEquals("Indie Artist", merged.albumArtist)
    }

    @Test
    fun formatLyricsAndHelpers_produceStandardLrcYearAndMediaStoreTrack() {
        val formattedSynced = DownloadMetadataResolver.formatLyricsForTag(
            listOf(
                LyricLine(timeMs = 12_340L, text = "First line"),
                LyricLine(timeMs = 65_080L, text = "Second line"),
            )
        )
        assertEquals("[01:05.08] Second line", formattedSynced.lines()[1])
        assertTrue(formattedSynced.startsWith("[00:12.34] First line"))

        assertEquals("2021", AudioTagWriter.extractYear("2021-09-03T07:00:00Z"))
        assertEquals(2005, DownloadMetadataResolver.encodeMediaStoreTrackNumber(trackNumber = 5, discNumber = 2))
        assertEquals(5, DownloadMetadataResolver.encodeMediaStoreTrackNumber(trackNumber = 5, discNumber = null))
        assertEquals(
            "Midnight City - M83.opus",
            DownloadMetadataResolver.buildOutputFileName("Midnight City", "M83 - Topic", "opus"),
        )
    }

    private fun song(
        trackName: String,
        artistName: String,
        collectionName: String,
        trackTimeMillis: Long = 200_000L,
        artwork: String = "https://is1-ssl.mzstatic.com/image/thumb/real/100x100bb.jpg",
    ): JSONObject = JSONObject().apply {
        put("kind", "song")
        put("trackName", trackName)
        put("artistName", artistName)
        put("collectionName", collectionName)
        put("trackTimeMillis", trackTimeMillis)
        put("artworkUrl100", artwork)
    }

    @Test
    fun catalogMatcher_neverMatchesTitleOnlyWhenArtistIsMissingOrWeak() {
        val results = JSONArray().apply {
            put(song("Reflection", "Enslaved", "Vertebrae", 465_000L))
            put(song("Reflection", "Christina Aguilera", "Mulan", 216_000L))
            put(song("Reflection", "TOOL", "Lateralus", 668_000L))
        }
        // Missing / weak artist: title-only artwork matching is refused outright.
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", ""))
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", "Unknown"))
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", "A"))
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", "youtube"))

        val tool = CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", "Tool")
        assertNotNull(tool)
        assertEquals("TOOL", tool!!.artist)
        assertEquals("Lateralus", tool.album)

        // Asking for a specific artist never falls through to a same-named song by another artist.
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", "Missing Band"))
    }

    @Test
    fun catalogMatcher_requiresExactTitleAndRejectsSimilarNamedTracks() {
        val results = JSONArray().apply {
            put(song("Love Story", "Tool", "Album A", 240_000L))
            put(song("Love", "Tool", "Album B", 240_000L))
        }
        val match = CatalogMetadataMatcher.selectBestCatalogMatch(results, "Love", "Tool")
        assertNotNull(match)
        assertEquals("Love", match!!.title)
        assertEquals("Album B", match.album)

        val onlySimilar = JSONArray().apply {
            put(song("Love Story", "Tool", "Album A", 240_000L))
        }
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(onlySimilar, "Love", "Tool"))
    }

    @Test
    fun catalogMatcher_rejectsWrongAlbumHintAndWrongDuration() {
        val results = JSONArray().apply {
            put(song("Reflection", "TOOL", "Lateralus", 668_000L))
        }
        assertNotNull(
            CatalogMetadataMatcher.selectBestCatalogMatch(
                results,
                queryTitle = "Reflection",
                queryArtist = "Tool",
                albumHint = "Lateralus",
                durationSec = 668,
            )
        )
        assertNull(
            CatalogMetadataMatcher.selectBestCatalogMatch(
                results,
                queryTitle = "Reflection",
                queryArtist = "Tool",
                albumHint = "Some Other Album",
                durationSec = 668,
            )
        )
        assertNull(
            CatalogMetadataMatcher.selectBestCatalogMatch(
                results,
                queryTitle = "Reflection",
                queryArtist = "Tool",
                albumHint = "Lateralus",
                durationSec = 620,
            )
        )
    }

    @Test
    fun catalogMatcher_usesIsrcAndStableCatalogIdsWhenPresent() {
        val results = JSONArray().apply {
            put(
                song("Reflection (Remaster)", "Different Credit", "Lateralus", 668_000L).apply {
                    put("isrc", "USUG10200001")
                    put("trackId", 1474185412L)
                    put("collectionId", 1474185410L)
                    put("artistId", 107134L)
                }
            )
        }
        // Exact ISRC identifies the recording without needing fuzzy title/artist matching.
        val matched = CatalogMetadataMatcher.selectBestCatalogMatch(
            results,
            queryTitle = "Reflection",
            queryArtist = "",
            isrc = "usug10200001",
        )
        assertNotNull(matched)
        assertEquals("USUG10200001", matched!!.isrc)
        assertEquals("1474185410", matched.collectionId)
        // A conflicting ISRC is never accepted, even with matching title and artist.
        assertNull(
            CatalogMetadataMatcher.selectBestCatalogMatch(
                results,
                queryTitle = "Reflection",
                queryArtist = "Different Credit",
                isrc = "USUG10200002",
            )
        )
        // Catalog album/artist ids must match when both sides provide them.
        assertNotNull(
            CatalogMetadataMatcher.selectBestCatalogMatch(
                results,
                queryTitle = "Reflection",
                queryArtist = "Different Credit",
                isrc = "USUG10200001",
                albumId = "1474185410",
                artistId = "107134",
            )
        )
        assertNull(
            CatalogMetadataMatcher.selectBestCatalogMatch(
                results,
                queryTitle = "Reflection",
                queryArtist = "Different Credit",
                isrc = "USUG10200001",
                albumId = "9999999999",
            )
        )
    }

    @Test
    fun catalogMatcher_refusesAmbiguousDifferentAlbumCoversWithoutAlbumHint() {
        val results = JSONArray().apply {
            put(
                song(
                    "Reflection",
                    "TOOL",
                    "Lateralus",
                    668_000L,
                    "https://is1-ssl.mzstatic.com/image/thumb/lateralus/100x100bb.jpg",
                )
            )
            put(
                song(
                    "Reflection",
                    "TOOL",
                    "Lateralus (Deluxe Edition)",
                    668_000L,
                    "https://is1-ssl.mzstatic.com/image/thumb/hits/100x100bb.jpg",
                )
            )
        }
        // Both candidates are exact title + artist + duration, but carry different album art.
        assertNull(CatalogMetadataMatcher.selectBestCatalogMatch(results, "Reflection", "TOOL"))
        val lateralus = CatalogMetadataMatcher.selectBestCatalogMatch(
            results,
            "Reflection",
            "TOOL",
            albumHint = "Lateralus",
        )
        assertNotNull(lateralus)
        assertEquals("Lateralus", lateralus!!.album)
        assertTrue(lateralus.artworkUrl!!.contains("/lateralus/"))
    }
}
