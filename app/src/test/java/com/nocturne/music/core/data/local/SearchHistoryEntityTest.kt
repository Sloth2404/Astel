package com.nocturne.music.core.data.local

import com.nocturne.music.core.music.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryEntityTest {

    @Test
    fun roundTripKeepsSongArtistAndAlbumMetadataWithKind() {
        val samples = listOf(
            Triple("dQw4w9WgXcQ", "song", "Aashish Yadav"),
            Triple("UC1234567890123456789012", "artist", ""),
            Triple("MPREb_albumExample", "album", "Daft Punk"),
        )
        samples.forEachIndexed { index, (id, type, uploader) ->
            val original = SearchResult(
                videoId = id,
                title = "Title $index",
                uploader = uploader,
                thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                type = type,
            )
            val entity = SearchHistoryEntity.fromSearchResult(original, timestampMs = 1_000L + index)
            assertEquals(type, entity.type)
            assertEquals("Title $index", entity.title)
            assertEquals(uploader, entity.uploader)
            assertEquals(1_000L + index, entity.timestampMs)

            val restored = entity.toSearchResult()
            assertEquals(id, restored.videoId)
            assertEquals("Title $index", restored.title)
            assertEquals(uploader, restored.uploader)
            assertEquals(type, restored.type)
        }
    }

    @Test
    fun legacyRowWithoutTypeDefaultsToSong() {
        val legacy = SearchHistoryEntity(
            videoId = "dQw4w9WgXcQ",
            title = "Legacy song",
            uploader = "Artist",
            thumbnailUrl = "",
            timestampMs = 42L,
        )
        assertEquals("song", legacy.type)
        assertEquals("song", legacy.toSearchResult().type)
    }
}
