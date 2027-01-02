package com.nocturne.music.core.sources.monochrome

import com.nocturne.music.core.audio.MusicQuality
import com.nocturne.music.core.download.DownloadQuality
import com.nocturne.music.core.settings.AudioQuality
import com.nocturne.music.core.sources.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonochromeQualityTest {

    @Test
    fun nativeLosslessLabelRoundTripsWithoutSelectingOrdinaryLossless() {
        assertEquals("Native Lossless", AudioQuality.MONOCHROME_LOSSLESS.label)
        assertEquals("Native Lossless", DownloadQuality.MONOCHROME_LOSSLESS.label)
        assertEquals(AudioQuality.MONOCHROME_LOSSLESS, AudioQuality.fromName("Native Lossless"))
        assertEquals(DownloadQuality.MONOCHROME_LOSSLESS, DownloadQuality.fromName("Native Lossless"))
    }

    @Test
    fun `audio and download quality enums recognize Monochrome Lossless cleanly`() {
        assertEquals(AudioQuality.MONOCHROME_LOSSLESS, AudioQuality.fromName("Monochrome Lossless"))
        assertEquals(AudioQuality.MONOCHROME_LOSSLESS, AudioQuality.fromName("MONOCHROME_LOSSLESS"))
        assertTrue(AudioQuality.MONOCHROME_LOSSLESS.isLossless)
        assertTrue(AudioQuality.MONOCHROME_LOSSLESS.permits(SourceKind.MONOCHROME))
        assertFalse(AudioQuality.LOSSLESS.permits(SourceKind.MONOCHROME))

        assertEquals(DownloadQuality.MONOCHROME_LOSSLESS, DownloadQuality.fromName("Monochrome Lossless"))
        assertTrue(DownloadQuality.MONOCHROME_LOSSLESS.keepsLossless)
        assertTrue(MusicQuality.isLossless(MusicQuality.MONOCHROME_LOSSLESS))
    }

    @Test
    fun `monochrome focus quality fallback chains start with focused tier and degrade to best available`() {
        assertEquals(
            listOf(
                MonochromeFocusQuality.HI_RES_LOSSLESS,
                MonochromeFocusQuality.LOSSLESS,
                MonochromeFocusQuality.HIGH,
                MonochromeFocusQuality.LOW,
            ),
            MonochromeFocusQuality.HI_RES_LOSSLESS.fallbackChain(),
        )
        assertEquals(
            listOf(
                MonochromeFocusQuality.LOSSLESS,
                MonochromeFocusQuality.HI_RES_LOSSLESS,
                MonochromeFocusQuality.HIGH,
                MonochromeFocusQuality.LOW,
            ),
            MonochromeFocusQuality.LOSSLESS.fallbackChain(),
        )
        assertEquals(
            listOf(
                MonochromeFocusQuality.DOLBY_ATMOS,
                MonochromeFocusQuality.HI_RES_LOSSLESS,
                MonochromeFocusQuality.LOSSLESS,
                MonochromeFocusQuality.HIGH,
                MonochromeFocusQuality.LOW,
            ),
            MonochromeFocusQuality.DOLBY_ATMOS.fallbackChain(allowDolbyAtmos = true),
        )
    }

    @Test
    fun `monochrome catalog search parser extracts id, artist, ms duration, and filters non-playable entries`() {
        val sampleJson = """
            {
              "tracks": [
                {
                  "id": "x:Qnpp66U7rRBULXxifblhJ",
                  "title": "Blinding Lights",
                  "artistNames": ["The Weeknd"],
                  "albumTitle": "After Hours",
                  "duration": 200040,
                  "explicit": false,
                  "playable": true,
                  "artwork": "https://apiv2.monochrome.st/default/proxy/mi/cover.jpg"
                },
                {
                  "id": "x:Unplayable",
                  "title": "Hidden Track",
                  "artistNames": ["Nobody"],
                  "duration": 180000,
                  "playable": false
                }
              ]
            }
        """.trimIndent()

        val candidates = MonochromeSource.parseCatalogSearchResponse(sampleJson, limit = 10)
        assertEquals(1, candidates.size)
        val first = candidates.first()
        assertEquals("x:Qnpp66U7rRBULXxifblhJ", first.trackId)
        assertEquals("Blinding Lights", first.title)
        assertEquals("The Weeknd", first.artist)
        assertEquals("After Hours", first.album)
        assertEquals(200, first.durationSec)
        assertTrue(first.isLossless)

        assertEquals(
            "https://api.spectrima.org/api/v2/play/x%3AQnpp66U7rRBULXxifblhJ?q=lossless",
            MonochromeSource.buildPlayUrl("mono:track:x:Qnpp66U7rRBULXxifblhJ", MonochromeFocusQuality.HI_RES_LOSSLESS),
        )
        assertEquals(
            "https://api.spectrima.org/api/v2/play/x%3AQnpp66U7rRBULXxifblhJ?q=high&failed=rid123",
            MonochromeSource.buildPlayUrl("x:Qnpp66U7rRBULXxifblhJ", MonochromeFocusQuality.HIGH, failedRid = "rid123"),
        )
        assertTrue(MonochromeSource.isNumericSnowflakeId("154014286732070912"))
        assertFalse(MonochromeSource.isNumericSnowflakeId("x:Qnpp66U7rRBULXxifblhJ"))
        assertTrue(MonochromeSource.isMonochromeHostUrl("https://api.spectrima.org/api/media/audio/abc"))
        assertTrue(MonochromeSource.isMonochromeHostUrl("https://api.jukebox.work/session"))
        assertTrue(MonochromeSource.isMonochromeHostUrl("https://apiv2.monochrome.st/listen/123?q=lossless"))
        assertFalse(MonochromeSource.isMonochromeHostUrl("https://music.youtube.com/watch?v=123"))
        assertFalse(MonochromeSource.isMonochromeHostUrl("https://notmonochrome.st/audio"))
    }

    @Test
    fun `monochrome play JSON resolves media URL and only signs session-host URLs`() {
        val sampleJson = """
            {
              "url": "/api/media/audio/token123",
              "rid": "rid-1",
              "quality": "lossless",
              "lossless": true,
              "format": "flac",
              "bitrate": 989,
              "source": "Bromine"
            }
        """.trimIndent()

        val parsed = MonochromeSource.parsePlayResponse(sampleJson)!!
        assertEquals("/api/media/audio/token123", parsed.url)
        assertEquals("rid-1", parsed.rid)
        assertEquals("lossless", parsed.quality)
        assertEquals(true, parsed.lossless)
        assertEquals("flac", parsed.format)
        assertEquals(989, parsed.bitrate)
        assertEquals("Bromine", parsed.source)

        assertEquals(
            "https://api.spectrima.org/api/media/audio/token123",
            MonochromeSource.resolvePlaybackUrl(parsed.url),
        )
        assertEquals(
            "https://api.spectrima.org/api/media/audio/token123",
            MonochromeSource.appendSessionTokenIfRequired(
                "https://api.spectrima.org/api/media/audio/token123",
                "tok",
            ),
        )
        assertEquals(
            "https://api.jukebox.work/v2/play/x?q=lossless&s=tok",
            MonochromeSource.appendSessionTokenIfRequired(
                "https://api.jukebox.work/v2/play/x?q=lossless",
                "tok",
            ),
        )
        assertEquals(null, MonochromeSource.parsePlayResponse("""{"error":"SESSION_REQUIRED"}"""))
        assertEquals("https://api.jukebox.work/session", MonochromeSource.SESSION_ENDPOINT)
        assertEquals("https://api.spectrima.org/api/catalog", MonochromeSource.API_CATALOG_BASE)
        assertEquals("https://api.spectrima.org/api/v2/play", MonochromeSource.API_PLAY_BASE)
    }

    @Test
    fun `parseStreamFormat validates audio headers accurately and rejects html or json errors`() {
        assertEquals(
            null,
            MonochromeSource.parseStreamFormat(
                head = "{\"error\":\"bad\"}".toByteArray(),
                contentType = "application/json",
                tier = MonochromeFocusQuality.LOSSLESS,
            ),
        )
        assertEquals(
            null,
            MonochromeSource.parseStreamFormat(
                head = "<!DOCTYPE html>".toByteArray(),
                contentType = "text/html; charset=utf-8",
                tier = MonochromeFocusQuality.HIGH,
            ),
        )

        // Synthetic 24-bit / 96kHz fLaC header (42 bytes: 4 magic + 4 block header + 34 STREAMINFO)
        val flacHeader = ByteArray(42)
        flacHeader[0] = 'f'.code.toByte()
        flacHeader[1] = 'L'.code.toByte()
        flacHeader[2] = 'a'.code.toByte()
        flacHeader[3] = 'C'.code.toByte()
        // STREAMINFO metadata header (block type 0, last=1, length=34)
        flacHeader[4] = 0x80.toByte()
        flacHeader[7] = 34
        // sampleRate=96000 (20 bits), channels=2 (bits-1=1 -> 3 bits), bps=24 (bits-1=23 -> 5 bits)
        // 96000 = 0x17700; encoded byte18=0x17, byte19=0x70, byte20=(0 shl 4)|(1 shl 1)|(23 shr 4)=0x03, byte21=((23 and 0xF) shl 4)=0x70
        flacHeader[18] = 0x17.toByte()
        flacHeader[19] = 0x70.toByte()
        flacHeader[20] = 0x03.toByte()
        flacHeader[21] = 0x70.toByte()

        val flacFmt = MonochromeSource.parseStreamFormat(
            head = flacHeader,
            contentType = "audio/flac",
            tier = MonochromeFocusQuality.DOLBY_ATMOS,
        )!!
        assertEquals("flac", flacFmt.codec)
        assertEquals(true, flacFmt.isLossless)
        assertFalse(flacFmt.isDolbyAtmos)
        assertEquals(24, flacFmt.bitDepth)
        assertEquals(96_000, flacFmt.sampleRateHz)
        assertEquals(2, flacFmt.channels)

        // MP4/AAC header must NOT report lossless or atmos
        val mp4Header = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'M'.code.toByte(), '4'.code.toByte(), 'A'.code.toByte(), ' '.code.toByte())
        val aacFmt = MonochromeSource.parseStreamFormat(
            head = mp4Header,
            contentType = "audio/mp4",
            tier = MonochromeFocusQuality.LOSSLESS,
            headerBitrateKbps = 256,
        )!!
        assertEquals("aac", aacFmt.codec)
        assertEquals(false, aacFmt.isLossless)
        assertFalse(aacFmt.isDolbyAtmos)
        assertEquals(256, aacFmt.kbps)

        // Only eac3 content type reports Dolby Atmos
        val atmosFmt = MonochromeSource.parseStreamFormat(
            head = ByteArray(16),
            contentType = "audio/eac3",
            tier = MonochromeFocusQuality.DOLBY_ATMOS,
        )!!
        assertTrue(atmosFmt.isDolbyAtmos)
        assertEquals("eac3", atmosFmt.codec)
    }

    @Test
    fun `normalizeSessionExpiryEpochSec handles zero, millis, ttl seconds, and epoch seconds`() {
        val now = 1_765_000_000L
        assertEquals(0L, MonochromeSource.normalizeSessionExpiryEpochSec(0L, now))
        assertEquals(0L, MonochromeSource.normalizeSessionExpiryEpochSec(-5L, now))
        assertEquals(now + 3_600L, MonochromeSource.normalizeSessionExpiryEpochSec(3_600L, now))
        assertEquals(1_765_007_200L, MonochromeSource.normalizeSessionExpiryEpochSec(1_765_007_200L, now))
        assertEquals(1_765_007_200L, MonochromeSource.normalizeSessionExpiryEpochSec(1_765_007_200_000L, now))
    }

    @Test
    fun `extractSessionTokenFromUrl parses and decodes session parameter`() {
        assertEquals(
            "abc+123/xyz=",
            MonochromeSource.extractSessionTokenFromUrl("https://api.jukebox.work/v2/play/123?q=lossless&s=abc%2B123%2Fxyz%3D"),
        )
        assertEquals(
            null,
            MonochromeSource.extractSessionTokenFromUrl("https://api.jukebox.work/v2/play/123?q=lossless"),
        )
        assertEquals(null, MonochromeSource.extractSessionTokenFromUrl(null))
    }

    @Test
    fun `session manager renewal delay, backoff, and auto-verify policy handle expiry correctly`() {
        val now = 1_765_000_000L

        assertEquals(null, MonochromeSessionManager.computeRenewalDelayMs(0L, now))
        assertEquals(180_000L, MonochromeSessionManager.computeRenewalDelayMs(now + 300L, now))
        assertEquals(1_000L, MonochromeSessionManager.computeRenewalDelayMs(now + 30L, now))

        assertEquals(0L, MonochromeSessionManager.nextBackoffMs(0))
        assertEquals(30_000L, MonochromeSessionManager.nextBackoffMs(1))
        assertEquals(60_000L, MonochromeSessionManager.nextBackoffMs(2))
        assertEquals(120_000L, MonochromeSessionManager.nextBackoffMs(3))
        assertEquals(MonochromeSessionManager.MAX_BACKOFF_MS, MonochromeSessionManager.nextBackoffMs(10))

        assertFalse(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = false, hasValidSession = false, sessionAlert = true,
                interactiveRequired = false, isOnline = true, expiresAtSec = 0L, nowEpochSec = now,
            )
        )
        assertFalse(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = true, hasValidSession = false, sessionAlert = true,
                interactiveRequired = false, isOnline = false, expiresAtSec = 0L, nowEpochSec = now,
            )
        )
        assertFalse(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = true, hasValidSession = false, sessionAlert = true,
                interactiveRequired = true, isOnline = true, expiresAtSec = 0L, nowEpochSec = now,
            )
        )
        assertTrue(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = true, hasValidSession = false, sessionAlert = false,
                interactiveRequired = false, isOnline = true, expiresAtSec = 0L, nowEpochSec = now,
            )
        )
        assertTrue(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = true, hasValidSession = true, sessionAlert = true,
                interactiveRequired = false, isOnline = true, expiresAtSec = now + 3_600L, nowEpochSec = now,
            )
        )
        assertTrue(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = true, hasValidSession = true, sessionAlert = false,
                interactiveRequired = false, isOnline = true, expiresAtSec = now + 90L, nowEpochSec = now,
            )
        )
        assertFalse(
            MonochromeSessionManager.shouldAutoVerify(
                selectedAnywhere = true, hasValidSession = true, sessionAlert = false,
                interactiveRequired = false, isOnline = true, expiresAtSec = now + 3_600L, nowEpochSec = now,
            )
        )

        assertTrue(MonochromeSessionManager.isChallengeResourceError("https://monochrome.st/challenge", false))
        assertTrue(MonochromeSessionManager.isChallengeResourceError("https://tauri.localhost/", true))
        assertFalse(MonochromeSessionManager.isChallengeResourceError("https://example.com/favicon.ico", false))

        val html = MonochromeSessionManager.buildChallengeHtml("#FFFFFF")
        assertTrue(html.contains("background:#FFFFFF"))
        assertTrue(html.contains(MonochromeSource.CHALLENGE_URL))
        assertTrue(html.contains("e.origin !== 'https://monochrome.st'"))
        assertTrue(html.contains("NocturneMonochromeBridge"))
    }

    @Test
    fun `challenge polling reads turnstile field directly and parses results`() {
        val script = MonochromeSessionManager.challengeTokenPollScript()
        assertTrue(script.contains("cf-turnstile-response"))
        assertTrue(script.contains("getElementsByName"))
        assertTrue(script.contains("scrollHeight"))

        assertEquals("", MonochromeSessionManager.parseChallengePollResult(null).first)
        assertEquals("", MonochromeSessionManager.parseChallengePollResult("not-json").first)
        assertEquals("", MonochromeSessionManager.parseChallengePollResult("[]").first)
        assertEquals(0, MonochromeSessionManager.parseChallengePollResult("[]").second)

        val (token, height) = MonochromeSessionManager.parseChallengePollResult("[\"abc123\",69]")
        assertEquals("abc123", token)
        assertEquals(69, height)
        val (empty, visibleHeight) = MonochromeSessionManager.parseChallengePollResult("[\"\",120]")
        assertEquals("", empty)
        assertEquals(120, visibleHeight)

        assertTrue(MonochromeSessionManager.isCloudflareChallengeResource("https://challenges.cloudflare.com/turnstile/v0/api.js"))
        assertFalse(MonochromeSessionManager.isCloudflareChallengeResource("https://monochrome.st/challenge"))
        assertFalse(MonochromeSessionManager.isCloudflareChallengeResource(null))
        assertTrue(MonochromeSessionManager.isTurnstileInternalResource("https://challenges.cloudflare.com/cdn-cgi/challenge-platform/h/g/pat/abc"))
        assertFalse(MonochromeSessionManager.isTurnstileInternalResource("https://challenges.cloudflare.com/turnstile/v0/api.js"))
        assertTrue(MonochromeSessionManager.shouldFailVerificationForResource("https://monochrome.st/challenge", true))
        assertTrue(MonochromeSessionManager.shouldFailVerificationForResource("https://challenges.cloudflare.com/turnstile/v0/api.js", false))
        assertFalse(MonochromeSessionManager.shouldFailVerificationForResource("https://challenges.cloudflare.com/cdn-cgi/challenge-platform/h/g/pat/abc", false))
        assertFalse(MonochromeSessionManager.shouldFailVerificationForResource("https://challenges.cloudflare.com/cdn-cgi/challenge-platform/h/g/fo/abc", false))
        assertFalse(MonochromeSessionManager.shouldFailVerificationForResource("https://static.cloudflareinsights.com/beacon.min.js", false))
        assertTrue(MonochromeSessionManager.BACKGROUND_CHALLENGE_TIMEOUT_MS in 3_000L..15_000L)
        assertTrue(MonochromeSessionManager.POLL_INTERVAL_MS in 100L..1_000L)
    }

    @Test
    fun `active verified session never opens the interactive verification prompt`() {
        // Active + no alert + not flagged interactive -> do not launch the challenge dialog.
        assertFalse(
            MonochromeSessionManager.shouldOpenInteractivePrompt(
                hasValidSession = true,
                sessionAlert = false,
                interactiveRequired = false,
            )
        )

        // Missing/expired session, a server session alert, or an explicit interactive requirement
        // all still open the dialog so the user can verify or renew.
        assertTrue(
            MonochromeSessionManager.shouldOpenInteractivePrompt(
                hasValidSession = false,
                sessionAlert = false,
                interactiveRequired = false,
            )
        )
        assertTrue(
            MonochromeSessionManager.shouldOpenInteractivePrompt(
                hasValidSession = true,
                sessionAlert = true,
                interactiveRequired = false,
            )
        )
        assertTrue(
            MonochromeSessionManager.shouldOpenInteractivePrompt(
                hasValidSession = true,
                sessionAlert = false,
                interactiveRequired = true,
            )
        )
    }
}
