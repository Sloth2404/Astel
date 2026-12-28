package com.nocturne.music.core.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumArtworkQueuePrefetchTest {

    @Test
    fun middleQueueEntryPrefetchesBothAdjacentTracks() {
        assertEquals(1 to 3, albumArtworkNeighborIndices(currentIndex = 2, queueSize = 5, repeatAll = false))
    }

    @Test
    fun queueEdgesDoNotWrapWithoutRepeatAll() {
        assertEquals(null to 1, albumArtworkNeighborIndices(0, 3, repeatAll = false))
        assertEquals(1 to null, albumArtworkNeighborIndices(2, 3, repeatAll = false))
    }

    @Test
    fun queueEdgesWrapBothDirectionsOnlyWithRepeatAll() {
        assertEquals(4 to 1, albumArtworkNeighborIndices(0, 5, repeatAll = true))
        assertEquals(3 to 0, albumArtworkNeighborIndices(4, 5, repeatAll = true))
    }

    @Test
    fun singleItemOrInvalidQueueNeverPrefetchesItselfOrCrashes() {
        assertEquals(null to null, albumArtworkNeighborIndices(0, queueSize = 1, repeatAll = true))
        assertEquals(null to null, albumArtworkNeighborIndices(0, queueSize = 1, repeatAll = false))
        assertEquals(null to null, albumArtworkNeighborIndices(0, queueSize = 0, repeatAll = true))
        assertEquals(null to null, albumArtworkNeighborIndices(-1, queueSize = 4, repeatAll = true))
        assertEquals(null to null, albumArtworkNeighborIndices(4, queueSize = 4, repeatAll = true))
        assertNull(albumArtworkNeighborIndices(0, 0, true).first)
    }

    @Test
    fun twoTrackRepeatAllNeighborsAreDistinctFromCurrentAndMatchCarouselWrapping() {
        assertEquals(null to 1, albumArtworkNeighborIndices(0, 2, repeatAll = false))
        assertEquals(1 to 1, albumArtworkNeighborIndices(0, 2, repeatAll = true))
        assertEquals(0 to 0, albumArtworkNeighborIndices(1, 2, repeatAll = true))
    }
}
