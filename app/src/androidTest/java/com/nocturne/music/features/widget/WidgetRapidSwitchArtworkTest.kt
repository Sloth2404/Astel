package com.nocturne.music.features.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nocturne.music.core.playback.NowPlayingState
import com.nocturne.music.core.playback.PlaybackState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * End-to-end stress test for the widget artwork coordinator using real rendered PNG sources,
 * the shared ArtworkRepository/Coil pipeline, bitmap generation and WidgetPersistence.
 */
@RunWith(AndroidJUnit4::class)
class WidgetRapidSwitchArtworkTest {

    private lateinit var context: Context
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val artFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = instrumentation.targetContext
        NocturneWidgetProvider.setBroadcastSuppressedForTests(true)
        NocturneWidgetProvider.resetForTests()
        WidgetPersistence.resetMemoryForTests()
        context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.filesDir.listFiles()?.forEach { if (it.name.startsWith("widget_last_")) it.delete() }
    }

    @After
    fun tearDown() {
        NocturneWidgetProvider.resetForTests()
        NocturneWidgetProvider.setBroadcastSuppressedForTests(false)
        WidgetPersistence.resetMemoryForTests()
        artFiles.forEach { it.delete() }
        artFiles.clear()
    }

    private fun writeArt(index: Int, color: Int): String {
        val file = File(context.cacheDir, "widget_rapid_art_${System.nanoTime()}_$index.png")
        val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        artFiles += file
        return Uri.fromFile(file).toString()
    }

    private fun state(index: Int, artUri: String?, title: String = "Track $index"): PlaybackState =
        PlaybackState(
            nowPlaying = NowPlayingState(
                mediaId = "track-$index",
                title = title,
                artist = "Artist $index",
                artworkUri = artUri,
            )
        )

    private fun updateOnMain(state: PlaybackState) {
        instrumentation.runOnMainSync { NocturneWidgetProvider.updateAll(context, state) }
    }

    private fun await(timeoutMs: Long = 8000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(25)
        }
        assertTrue("Condition not met within ${timeoutMs}ms", condition())
    }

    private fun assertDominantGreen(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        var greenPixels = 0
        var total = 0
        for (y in 0 until h step 8) {
            for (x in 0 until w step 8) {
                val p = bitmap.getPixel(x, y)
                total++
                if (Color.green(p) > 150 && Color.red(p) < 100 && Color.blue(p) < 100) greenPixels++
            }
        }
        assertTrue("Final artwork is not the green track (green=$greenPixels/$total)", greenPixels > total * 0.4)
    }

    @Test
    fun rapidThirtyTrackSkips_commitOnlyFinalArtworkAndSurviveLateResponses() {
        val states = (0 until 30).map { index ->
            val color = when {
                index == 29 -> Color.rgb(20, 230, 40) // final green
                index % 2 == 0 -> Color.rgb(230, 30, 30)
                else -> Color.rgb(30, 30, 230)
            }
            state(index, writeArt(index, color))
        }

        // Warm one previously cached track (index 5) so the burst mixes cached/uncached covers.
        updateOnMain(states[5])
        await {
            WidgetBitmapCache.hasAllCardVariants(states[5].nowPlaying.artworkUri!!)
        }

        // Rapid next/previous burst across all 30 tracks, ending on the 30th track.
        for (i in 0 until 30) {
            updateOnMain(states[i])
            Thread.sleep(12)
        }
        // Jump backwards and forwards again to simulate repeated next/previous stress.
        for (i in 29 downTo 10) {
            updateOnMain(states[i])
            Thread.sleep(8)
        }
        val finalState = states[29]
        updateOnMain(finalState)
        val finalArt = finalState.nowPlaying.artworkUri!!

        await {
            val prefs = context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
            prefs.getString("last_media_id", null) == "track-29" &&
                prefs.getString("last_artwork_uri", null) == finalArt &&
                prefs.getString("last_bitmap_generation_uri", null) == finalArt &&
                prefs.getLong("last_bitmap_generation", 0L) > 0L &&
                WidgetBitmapCache.hasAllCardVariants(finalArt)
        }

        val cached = WidgetBitmapCache.getBucket(WidgetBlurBucket.SQUARE_COMPACT, finalArt)
        assertNotNull(cached)
        assertDominantGreen(cached!!)
        assertEquals("Track 29", WidgetPersistence.getPersistedState(context)?.title)

        val persisted = WidgetPersistence.getPersistedBucketBitmap(
            context,
            WidgetBlurBucket.SQUARE_COMPACT,
            expectedArtworkUri = finalArt,
        )
        assertNotNull(persisted)
        assertDominantGreen(persisted!!)

        // Let any obsolete slow jobs/callbacks finish; they must not overwrite the final cover.
        Thread.sleep(700)
        assertDominantGreen(WidgetBitmapCache.getBucket(WidgetBlurBucket.SQUARE_COMPACT, finalArt)!!)
        assertDominantGreen(
            WidgetPersistence.getPersistedBucketBitmap(context, WidgetBlurBucket.SQUARE_COMPACT, finalArt)!!
        )
        for (old in states.take(29)) {
            assertNull(
                WidgetPersistence.getPersistedBucketBitmap(
                    context,
                    WidgetBlurBucket.SQUARE_COMPACT,
                    expectedArtworkUri = old.nowPlaying.artworkUri,
                )
            )
        }
    }

    @Test
    fun slowHttpArtwork_supersededByFastTrackCannotOverwriteFinalWidget() {
        val pngOut = java.io.ByteArrayOutputStream()
        Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(220, 30, 30)) }
            .compress(Bitmap.CompressFormat.PNG, 100, pngOut)
        val slowPng = pngOut.toByteArray()
        val server = java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"))
        val workers = java.util.concurrent.Executors.newCachedThreadPool()
        val acceptThread = Thread {
            while (!server.isClosed) {
                try {
                    val socket = server.accept()
                    workers.execute {
                        runCatching {
                            socket.use { s ->
                                val reader = s.getInputStream().bufferedReader()
                                reader.readLine()
                                while (true) {
                                    val line = reader.readLine() ?: break
                                    if (line.isEmpty()) break
                                }
                                // Deliberately slow response: the user will skip before this finishes.
                                Thread.sleep(1_200)
                                val head = "HTTP/1.1 200 OK\r\nContent-Type: image/png\r\nContent-Length: ${slowPng.size}\r\nConnection: close\r\n\r\n"
                                s.getOutputStream().write(head.toByteArray())
                                s.getOutputStream().write(slowPng)
                                s.getOutputStream().flush()
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (server.isClosed) break
                }
            }
        }.apply { isDaemon = true; start() }

        try {
            val previous = state(10, writeArt(10, Color.rgb(30, 40, 230)), "Previous Blue")
            val prevUri = previous.nowPlaying.artworkUri!!
            updateOnMain(previous)
            await { WidgetBitmapCache.hasAllCardVariants(prevUri) }

            val slowUri = "http://127.0.0.1:${server.localPort}/slow-cover.png"
            updateOnMain(state(11, slowUri, "Slow Red"))
            Thread.sleep(150)
            // While the slow request is pending, the previously rendered widget state is untouched.
            assertEquals("Previous Blue", WidgetPersistence.getPersistedState(context)?.title)
            assertTrue(WidgetPersistence.hasPersistedArtworkFor(context, prevUri))

            val finalState = state(12, writeArt(12, Color.rgb(20, 230, 40)), "Final Green")
            val finalUri = finalState.nowPlaying.artworkUri!!
            updateOnMain(finalState)
            await {
                val prefs = context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
                prefs.getString("last_artwork_uri", null) == finalUri &&
                    prefs.getString("last_bitmap_generation_uri", null) == finalUri &&
                    WidgetBitmapCache.hasAllCardVariants(finalUri)
            }
            // Let the slow red response arrive late; it must not replace the final green cover.
            Thread.sleep(1_500)
            assertDominantGreen(WidgetBitmapCache.getBucket(WidgetBlurBucket.SQUARE_COMPACT, finalUri)!!)
            assertDominantGreen(
                WidgetPersistence.getPersistedBucketBitmap(context, WidgetBlurBucket.SQUARE_COMPACT, finalUri)!!
            )
            assertNull(
                WidgetPersistence.getPersistedBucketBitmap(
                    context,
                    WidgetBlurBucket.SQUARE_COMPACT,
                    expectedArtworkUri = slowUri,
                )
            )
            assertEquals("Final Green", WidgetPersistence.getPersistedState(context)?.title)
        } finally {
            runCatching { server.close() }
            workers.shutdownNow()
            acceptThread.interrupt()
        }
    }

    @Test
    fun missingArtwork_keepsPreviousCoverDuringRetriesThenFallsBackWithoutStaleArt() {
        val previous = state(1, writeArt(1, Color.rgb(20, 220, 40)), "Previous")
        updateOnMain(previous)
        val prevUri = previous.nowPlaying.artworkUri!!
        await {
            val prefs = context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
            prefs.getString("last_artwork_uri", null) == prevUri &&
                prefs.getLong("last_bitmap_generation", 0L) > 0L &&
                WidgetBitmapCache.hasAllCardVariants(prevUri)
        }

        val missingUri = Uri.fromFile(File(context.cacheDir, "definitely_missing_cover_${System.nanoTime()}.png")).toString()
        val missing = state(2, missingUri, "Missing Cover")
        instrumentation.runOnMainSync {
            // Keep the previous cover on screen while the new request is still in flight/retrying.
            NocturneWidgetProvider.updateAll(context, missing)
        }
        Thread.sleep(120)
        assertEquals("Previous", WidgetPersistence.getPersistedState(context)?.title)
        assertTrue(WidgetPersistence.hasPersistedArtworkFor(context, prevUri))

        // After bounded retries the metadata advances but the mismatched old generation is cleared.
        await {
            val prefs = context.getSharedPreferences("nocturne_widget_prefs", Context.MODE_PRIVATE)
            prefs.getString("last_artwork_uri", null) == missingUri &&
                prefs.getLong("last_bitmap_generation", 0L) == 0L &&
                prefs.getString("last_bitmap_generation_uri", null) == null
        }
        assertEquals("Missing Cover", WidgetPersistence.getPersistedState(context)?.title)
        assertFalse(WidgetPersistence.hasPersistedArtworkFor(context, prevUri))
        assertFalse(WidgetPersistence.hasPersistedArtworkFor(context, missingUri))
        assertNull(WidgetBitmapCache.getBucket(WidgetBlurBucket.SQUARE_COMPACT, missingUri))
        assertNull(
            WidgetPersistence.getPersistedBucketBitmap(
                context,
                WidgetBlurBucket.SQUARE_COMPACT,
                expectedArtworkUri = missingUri,
            )
        )
    }
}
