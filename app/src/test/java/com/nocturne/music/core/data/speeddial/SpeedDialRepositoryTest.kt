package com.nocturne.music.core.data.speeddial

import com.nocturne.music.core.data.local.HistoryDao
import com.nocturne.music.core.data.local.HistoryEntity
import com.nocturne.music.core.data.local.SpeedDialDao
import com.nocturne.music.core.data.local.SpeedDialEntity
import com.nocturne.music.core.data.local.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Repository-level tests for the 6-pin limit, persisted pin ordering and the history fallback.
 */
class SpeedDialRepositoryTest {

    private class FakeSpeedDialDao : SpeedDialDao {
        val rows = LinkedHashMap<String, SpeedDialEntity>()
        private val flow = MutableStateFlow<List<SpeedDialEntity>>(emptyList())

        override fun observeAll(): Flow<List<SpeedDialEntity>> = flow

        override suspend fun getAll(): List<SpeedDialEntity> = rows.values.toList()

        override suspend fun getById(id: String): SpeedDialEntity? = rows[id]

        override suspend fun upsert(entity: SpeedDialEntity) {
            rows[entity.id] = entity
            flow.value = rows.values.toList()
        }

        override suspend fun deleteById(id: String) {
            rows.remove(id)
            flow.value = rows.values.toList()
        }
    }

    private class FakeHistoryDao(private val history: List<HistoryEntity> = emptyList()) : HistoryDao {
        override fun getRecentHistory(limit: Int): Flow<List<HistoryEntity>> = flowOf(history.take(limit))
        override suspend fun getAllHistory(): List<HistoryEntity> = history
        override suspend fun insertAll(history: List<HistoryEntity>) = Unit
        override suspend fun getTrackById(videoId: String): HistoryEntity? = history.firstOrNull { it.videoId == videoId }
        override suspend fun insertOrUpdate(historyEntity: HistoryEntity) = Unit
        override suspend fun recordPlay(entry: HistoryEntity, previousId: String?) = Unit
        override suspend fun deleteTrack(videoId: String) = Unit
        override fun getTotalPlayedCount(): Flow<Int?> = flowOf(0)
        override suspend fun getTopArtists(limit: Int): List<String> = emptyList()
        override suspend fun repairWeakArtist(videoId: String, artist: String) = Unit
        override suspend fun repairArtist(videoId: String, oldArtist: String, artist: String) = Unit
        override suspend fun getWeakArtistCandidates(limit: Int): List<com.nocturne.music.core.data.local.WeakArtistRow> = emptyList()
        override suspend fun clearHistory() = Unit
    }

    private fun entry(id: String, type: SpeedDialType = SpeedDialType.TRACK) = SpeedDialEntry(
        id = id,
        title = "Title $id",
        artworkUrl = "https://example.test/$id.jpg",
        type = type
    )

    private fun history(id: String, plays: Int, at: Long) = HistoryEntity(
        videoId = id,
        title = "History $id",
        uploader = "Artist",
        thumbnailUrl = "https://example.test/$id.jpg",
        timestampMs = at,
        timestampStr = "today",
        playCount = plays
    )

    @Test
    fun seventhPin_isRefusedWithLimitMessage() = runBlocking {
        val dao = FakeSpeedDialDao()
        val repo = SpeedDialRepository(dao, FakeHistoryDao())

        for (i in 1..6) {
            val result = repo.togglePin(entry("p$i"))
            assertTrue("Pin $i should succeed, was $result", result is SpeedDialPinResult.Pinned)
        }
        val seventh = repo.togglePin(entry("p7"))
        assertTrue(seventh is SpeedDialPinResult.LimitReached)
        assertEquals(6, (seventh as SpeedDialPinResult.LimitReached).limit)
        assertTrue(seventh.message.contains("6"))
        assertTrue(seventh.message.contains("Unpin", ignoreCase = true))

        val pinned = dao.getAll().filter { it.isPinned }
        assertEquals(6, pinned.size)
        assertFalse(pinned.any { it.id == "p7" })
        assertNull(dao.getById("p7"))
    }

    @Test
    fun unpinThenPinAnother_succeeds() = runBlocking {
        val dao = FakeSpeedDialDao()
        val repo = SpeedDialRepository(dao, FakeHistoryDao())
        for (i in 1..6) repo.togglePin(entry("p$i"))

        val unpinned = repo.togglePin(entry("p3"))
        assertTrue(unpinned is SpeedDialPinResult.Unpinned)
        assertEquals(5, dao.getAll().count { it.isPinned })

        val repinned = repo.togglePin(entry("p7"))
        assertTrue(repinned is SpeedDialPinResult.Pinned)
        assertEquals(6, dao.getAll().count { it.isPinned })
        assertTrue(dao.getById("p7")!!.isPinned)
    }

    @Test
    fun pinnedAtIsStrictlyIncreasing_soNewestPinSortsFirst() = runBlocking {
        val dao = FakeSpeedDialDao()
        val repo = SpeedDialRepository(dao, FakeHistoryDao())
        for (i in 1..6) repo.togglePin(entry("p$i"))

        val pinned = dao.getAll().filter { it.isPinned }.map { it.toDomain() }
        val stamps = pinned.map { it.pinnedAt }
        assertEquals(stamps.distinct().size, stamps.size)
        val arranged = SpeedDialRanking.arrange(pinned)
        assertEquals(listOf("p6", "p5", "p4", "p3", "p2", "p1"), arranged.pinned.map { it.id })
    }

    @Test
    fun pinPreservesExistingStatsAndType_whileRecordingNewPin() = runBlocking {
        val dao = FakeSpeedDialDao()
        val existing = entry("abc", SpeedDialType.TRACK).copy(playCount = 12, lastPlayedAt = 500L)
        dao.upsert(existing.toEntity())
        val repo = SpeedDialRepository(dao, FakeHistoryDao())

        val result = repo.togglePin(entry("abc"))
        assertTrue(result is SpeedDialPinResult.Pinned)
        val saved = dao.getById("abc")!!
        assertTrue(saved.isPinned)
        assertEquals(12, saved.playCount)
        assertEquals(500L, saved.lastPlayedAt)
        assertEquals("Title abc", saved.title)
        assertNotNull(saved.artworkUrl)
    }

    @Test
    fun historyFallback_populatesUnpinnedTracks_andMergesStats() {
        val repo = SpeedDialRepository(FakeSpeedDialDao(), FakeHistoryDao())
        val stored = listOf(
            entry("album-1", SpeedDialType.ALBUM).copy(isPinned = true, pinnedAt = 99L, playCount = 2, lastPlayedAt = 200L),
            entry("dup").copy(playCount = 2, lastPlayedAt = 100L)
        )
        val merged = repo.mergeWithHistory(
            stored,
            listOf(
                history("dup", plays = 5, at = 400L),
                history("fresh-track", plays = 3, at = 300L)
            )
        )
        assertEquals(3, merged.size)
        val album = merged.single { it.id == "album-1" }
        assertTrue(album.isPinned)
        assertEquals(SpeedDialType.ALBUM, album.type)
        val dup = merged.single { it.id == "dup" }
        assertEquals(5, dup.playCount)
        assertEquals(400L, dup.lastPlayedAt)
        assertFalse(dup.isPinned)
        val fresh = merged.single { it.id == "fresh-track" }
        assertEquals(SpeedDialType.TRACK, fresh.type)
        assertEquals(3, fresh.playCount)
        assertEquals(300L, fresh.lastPlayedAt)
        assertEquals("History fresh-track", fresh.title)
        assertFalse(fresh.isPinned)
    }
}
