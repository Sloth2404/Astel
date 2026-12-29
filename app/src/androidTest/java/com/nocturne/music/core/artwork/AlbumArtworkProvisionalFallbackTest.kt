package com.nocturne.music.core.artwork

import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumArtworkProvisionalFallbackTest {

    @Test
    fun queryUsesOriginalArtworkUriAndRawArtworkIsNeverUnavailable() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val original = "https://i.ytimg.com/vi/f9vp7Jbc0p8/hqdefault.jpg"
        val sessionUri = SessionArtworkUris.sessionUri(context, original)!!
        val metadata = MediaMetadata.Builder()
            .setTitle("My Name Is Human")
            .setArtist("") // skips slow catalog lookup; exercises raw fallback directly
            .setArtworkUri(sessionUri)
            .setExtras(Bundle().apply {
                putString(EXTRA_ORIGINAL_ARTWORK_URI, original)
                putString("type", "video")
            })
            .build()
        val item = MediaItem.Builder()
            .setMediaId("provisional-test-${System.nanoTime()}")
            .setUri("youtube://provisional-test")
            .setMediaMetadata(metadata)
            .build()

        val query = albumArtworkQueryFor(item)
        assertEquals("Query must resolve the original artwork URL, not the session endpoint",
            original, query.rawArtworkUri)

        val artworkRepository = ArtworkRepository(context)
        val repository = AlbumArtworkRepository(context, artworkRepository)
        val state = repository.stateOf(query)
        repository.prefetchCurrent(query)

        val deadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < deadline && state.value !is AlbumArtworkRepository.State.Ready) {
            Thread.sleep(20)
        }
        val ready = state.value
        assertTrue("Expected Ready raw fallback, got $ready", ready is AlbumArtworkRepository.State.Ready)
        ready as AlbumArtworkRepository.State.Ready
        assertEquals(original, ready.url)
        assertEquals(AlbumArtworkRepository.Source.RAW_FALLBACK, ready.source)
    }
}
