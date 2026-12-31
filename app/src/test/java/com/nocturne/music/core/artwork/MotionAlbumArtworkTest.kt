package com.nocturne.music.core.artwork

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MotionAlbumArtworkTest {

    @Test
    fun matchesToolLateralusAlbum() {
        assertEquals(
            MotionAlbumArtwork.LATERALUS,
            MotionAlbumArtworkCatalog.forAlbum("Lateralus", "Tool"),
        )
        assertEquals(
            MotionAlbumArtwork.LATERALUS,
            MotionAlbumArtworkCatalog.forAlbum("lateralus", "Tool - Topic"),
        )
        assertEquals(
            MotionAlbumArtwork.LATERALUS,
            MotionAlbumArtworkCatalog.forAlbum("Lateralus", listOf("Unknown", "Tool")),
        )
    }

    @Test
    fun acceptsDeluxeOrSuffixedTitles() {
        assertEquals(
            MotionAlbumArtwork.LATERALUS,
            MotionAlbumArtworkCatalog.forAlbum("Lateralus (Deluxe Version)", "Tool"),
        )
        assertEquals(
            MotionAlbumArtwork.LATERALUS,
            MotionAlbumArtworkCatalog.forAlbum("Lateralus - 2001", "Tool"),
        )
    }

    @Test
    fun playerQueryUsesTrackAlbumAndArtist() {
        val query = AlbumArtworkRepository.Query(
            trackId = "kBt5L0m2V1U",
            title = "Mantra",
            artist = "Tool",
            album = "Lateralus",
        )
        assertEquals(MotionAlbumArtwork.LATERALUS, MotionAlbumArtworkCatalog.forQuery(query))
        assertNull(
            MotionAlbumArtworkCatalog.forQuery(
                query.copy(album = "Fear Inoculum"),
            ),
        )
        assertNull(
            MotionAlbumArtworkCatalog.forQuery(
                query.copy(artist = "Brass Against", album = "Lateralus"),
            ),
        )
    }

    @Test
    fun rejectsOtherArtistsTributesAndOtherAlbums() {
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Lateralus", "Brass Against"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Lateralus", "Toolbox"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Lateralus", "Tool Tribute"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Lateralus", "Some Artist"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Fear Inoculum", "Tool"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Undertow", "Tool"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum(null, "Tool"))
        assertNull(MotionAlbumArtworkCatalog.forAlbum("Lateralus", artist = null))
        assertNull(MotionAlbumArtworkCatalog.forQuery(null))
    }
}
