package com.nocturne.music.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialType

@Entity(tableName = "speed_dial")
data class SpeedDialEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val artworkUrl: String,
    val type: String,
    val isPinned: Boolean,
    val pinnedAt: Long,
    val playCount: Int,
    val lastPlayedAt: Long
) {
    fun toDomain(): SpeedDialEntry = SpeedDialEntry(
        id = id,
        title = title,
        artworkUrl = artworkUrl,
        type = SpeedDialType.fromWire(type),
        isPinned = isPinned,
        pinnedAt = pinnedAt,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt
    )
}

fun SpeedDialEntry.toEntity(): SpeedDialEntity = SpeedDialEntity(
    id = id,
    title = title,
    artworkUrl = artworkUrl,
    type = type.wire,
    isPinned = isPinned,
    pinnedAt = pinnedAt,
    playCount = playCount,
    lastPlayedAt = lastPlayedAt
)
