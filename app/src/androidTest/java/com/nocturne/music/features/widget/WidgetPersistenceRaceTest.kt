package com.nocturne.music.features.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nocturne.music.core.playback.NowPlayingState
import com.nocturne.music.core.playback.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicLong

@RunWith(AndroidJUnit4::class)
class WidgetPersistenceRaceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        WidgetPersistence.resetMemoryForTests()
        context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("widget_last_")) file.delete()
        }
    }

    private fun state(id: String, title: String, art: String): PlaybackState = PlaybackState(
        nowPlaying = NowPlayingState(
            mediaId = id,
            title = title,
            artist = "Artist $title",
            artworkUri = art,
        )
    )

    private fun solid(color: Int, size: Int = 8): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun bucketSet(color: Int): Map<WidgetBlurBucket, Bitmap> =
        WidgetBlurBucket.entries.associateWith { solid(color) }

    private fun await(timeoutMs: Long = 4000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        assertTrue("Condition not met within ${timeoutMs}ms", condition())
    }

    @Test
    fun rapidBitmapGenerations_commitOnlyLatestStateAndArtwork() {
        val red = Color.RED
        val blue = Color.BLUE
        WidgetPersistence.saveState(
            context,
            state("track-a", "Track A", "https://art.example/a.jpg"),
            solid(red),
            solid(red),
            bucketSet(red),
        )
        WidgetPersistence.saveState(
            context,
            state("track-b", "Track B", "https://art.example/b.jpg"),
            solid(blue),
            solid(blue),
            bucketSet(blue),
        )

        val prefs = context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
        await {
            prefs.getString("last_media_id", null) == "track-b" &&
                prefs.getString("last_artwork_uri", null) == "https://art.example/b.jpg" &&
                prefs.getLong("last_bitmap_generation", 0L) > 0L &&
                prefs.getString("last_bitmap_generation_uri", null) == "https://art.example/b.jpg" &&
                WidgetPersistence.hasPersistedArtworkFor(context, "https://art.example/b.jpg")
        }

        val persisted = WidgetPersistence.getPersistedBucketBitmap(
            context,
            WidgetBlurBucket.SQUARE_COMPACT,
            expectedArtworkUri = "https://art.example/b.jpg",
        )
        assertTrue(persisted != null)
        assertEquals(blue, persisted!!.getPixel(1, 1))

        // Track A's generation must never be returned for track B or as track A after B won.
        assertNull(
            WidgetPersistence.getPersistedBucketBitmap(
                context,
                WidgetBlurBucket.SQUARE_COMPACT,
                expectedArtworkUri = "https://art.example/a.jpg",
            )
        )
        await { !WidgetPersistence.hasPersistedArtworkFor(context, "https://art.example/a.jpg") }
        assertEquals("Track B", WidgetPersistence.getPersistedState(context)?.title)
        assertEquals("https://art.example/b.jpg", WidgetPersistence.getPersistedState(context)?.artworkUri)
    }

    @Test
    fun metadataOnlyStateChange_clearsMismatchedOldArtworkGeneration() {
        val artA = "https://art.example/a.jpg"
        val artB = "https://art.example/b.jpg"
        WidgetPersistence.saveState(
            context,
            state("track-a", "Track A", artA),
            solid(Color.RED),
            solid(Color.RED),
            bucketSet(Color.RED),
        )
        await {
            context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
                .getLong("last_bitmap_generation", 0L) > 0L &&
                WidgetPersistence.hasPersistedArtworkFor(context, artA)
        }

        // Simulates a track whose artwork could not be loaded: metadata advances to B without
        // bitmaps. A's old generation must not be served as B's artwork.
        WidgetPersistence.saveState(context, state("track-b", "Track B", artB))
        await {
            WidgetPersistence.getPersistedState(context)?.mediaId == "track-b" &&
                !WidgetPersistence.hasPersistedArtworkFor(context, artA)
        }
        assertFalse(WidgetPersistence.hasPersistedArtworkFor(context, artB))
        assertNull(
            WidgetPersistence.getPersistedBucketBitmap(
                context,
                WidgetBlurBucket.SQUARE_COMPACT,
                expectedArtworkUri = artB,
            )
        )
        assertNull(
            WidgetPersistence.getPersistedBucketBitmap(
                context,
                WidgetBlurBucket.SQUARE_COMPACT,
                expectedArtworkUri = artA,
            )
        )
    }

    @Test
    fun sameTrackMetadataOnlyUpdate_preservesCommittedArtworkGeneration() {
        val artA = "https://art.example/a.jpg"
        WidgetPersistence.saveState(
            context,
            state("track-a", "Track A", artA),
            solid(Color.GREEN),
            solid(Color.GREEN),
            bucketSet(Color.GREEN),
        )
        await {
            context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
                .getLong("last_bitmap_generation", 0L) > 0L &&
                WidgetPersistence.hasPersistedArtworkFor(context, artA)
        }

        // Play/pause metadata update for the same track/artwork.
        val paused = state("track-a", "Track A", artA).copy(isPlaying = false)
        WidgetPersistence.saveState(context, paused)
        val committedPrefs = context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
        await {
            WidgetPersistence.getPersistedState(context)?.title == "Track A" &&
                committedPrefs.getString("last_artist", null) == "Artist Track A" &&
                committedPrefs.getLong("last_bitmap_generation", 0L) > 0L
        }

        assertTrue(WidgetPersistence.hasPersistedArtworkFor(context, artA))
        val persisted = WidgetPersistence.getPersistedBucketBitmap(
            context,
            WidgetBlurBucket.SQUARE_COMPACT,
            expectedArtworkUri = artA,
        )
        assertTrue(persisted != null)
        assertEquals(Color.GREEN, persisted!!.getPixel(1, 1))
    }
}
