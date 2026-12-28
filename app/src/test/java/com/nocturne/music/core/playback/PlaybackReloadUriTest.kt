package com.nocturne.music.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackReloadUriTest {
    @Test
    fun reloadUriPreservesTrackIdentityParametersAndReplacesOldQueryFlags() {
        val current = "youtube://dQw4w9WgXcQ?n=Title%20Song&a=Artist&d=213&m=0&q=reload-100&manifest_reopen=hls"
        val reloaded = PlaybackFallback.reloadYouTubeSourceUri(current, "dQw4w9WgXcQ", nowMs = 999L)
        assertEquals(
            "youtube://dQw4w9WgXcQ?n=Title%20Song&a=Artist&d=213&m=0&q=reload-999",
            reloaded,
        )
        assertTrue(reloaded.contains("d=213"))
        assertTrue(reloaded.contains("a=Artist"))
        assertTrue(!reloaded.contains("manifest_reopen"))
    }

    @Test
    fun reloadUriFallsBackToMediaIdWhenCurrentUriIsNotYouTube() {
        val reloaded = PlaybackFallback.reloadYouTubeSourceUri("https://example.com/file.mp3", "dQw4w9WgXcQ", 42L)
        assertEquals("youtube://dQw4w9WgXcQ?q=reload-42", reloaded)
    }
}
