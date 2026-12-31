package com.nocturne.music.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nocturne.music.core.music.SearchResult

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey
    val videoId: String,
    val title: String,
    val uploader: String,
    val thumbnailUrl: String,
    val timestampMs: Long,
    /** Cached result kind: song/video/artist/album (legacy rows default to song). */
    val type: String = "song"
) {
    fun toSearchResult(): SearchResult {
        return SearchResult(
            videoId = videoId,
            title = title,
            uploader = uploader,
            thumbnailUrl = com.nocturne.music.core.artwork.ArtworkIdentity
                .sanitizePersistedArtworkUrl(thumbnailUrl, videoId)
                .orEmpty(),
            type = type.ifBlank { "song" }
        )
    }

    companion object {
        fun fromSearchResult(result: SearchResult, timestampMs: Long): SearchHistoryEntity {
            return SearchHistoryEntity(
                videoId = result.videoId,
                title = result.title,
                uploader = result.uploader,
                thumbnailUrl = result.thumbnailUrl,
                timestampMs = timestampMs,
                type = result.type.ifBlank { "song" }
            )
        }
    }
}
