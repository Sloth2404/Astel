package com.nocturne.music.features.home.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.nocturne.music.features.home.data.local.model.HomeShelfEntity
import com.nocturne.music.features.home.data.local.model.HomeShelfWithTracks
import com.nocturne.music.features.home.data.local.model.HomeTrackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeDao {
    
    @Transaction
    @Query("SELECT * FROM home_shelves ORDER BY displayOrder ASC")
    fun getHomeShelves(): Flow<List<HomeShelfWithTracks>>

    @Transaction
    @Query("SELECT * FROM home_shelves ORDER BY displayOrder ASC")
    suspend fun getAllHomeShelvesOnce(): List<HomeShelfWithTracks>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShelves(shelves: List<HomeShelfEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<HomeTrackEntity>)

    @Query("DELETE FROM home_shelves")
    suspend fun clearShelves()

    @Query("DELETE FROM home_tracks")
    suspend fun clearTracks()

    @Query("UPDATE home_tracks SET artist = :artist WHERE videoId = :videoId AND LOWER(TRIM(COALESCE(artist,''))) = LOWER(TRIM(:oldArtist))")
    suspend fun repairArtist(videoId: String, oldArtist: String, artist: String)

    @Query("SELECT DISTINCT videoId, title, artist FROM home_tracks WHERE LENGTH(TRIM(COALESCE(artist,''))) = 0 OR LOWER(TRIM(COALESCE(artist,''))) IN ('unknown','unknown artist','no artist','local music','youtube','song title','song','video','artist') OR LENGTH(TRIM(COALESCE(artist,''))) <= 4 LIMIT :limit")
    suspend fun getWeakArtistCandidates(limit: Int): List<com.nocturne.music.core.data.local.WeakArtistRow>

    @Transaction
    suspend fun replaceHomeData(shelves: List<HomeShelfEntity>, tracks: List<HomeTrackEntity>) {
        clearShelves()
        clearTracks()
        insertShelves(shelves)
        insertTracks(tracks)
    }
}
