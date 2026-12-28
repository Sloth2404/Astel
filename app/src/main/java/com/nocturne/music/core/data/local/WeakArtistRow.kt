package com.nocturne.music.core.data.local

/** Projection used by background repair of persisted rows with placeholder/truncated artists. */
data class WeakArtistRow(
    val videoId: String,
    val title: String,
    val artist: String,
)
