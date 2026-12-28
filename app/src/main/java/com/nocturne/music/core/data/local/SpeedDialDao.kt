package com.nocturne.music.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedDialDao {
    @Query("SELECT * FROM speed_dial")
    fun observeAll(): Flow<List<SpeedDialEntity>>

    @Query("SELECT * FROM speed_dial")
    suspend fun getAll(): List<SpeedDialEntity>

    @Query("SELECT * FROM speed_dial WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SpeedDialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SpeedDialEntity)

    @Query("DELETE FROM speed_dial WHERE id = :id")
    suspend fun deleteById(id: String)
}
