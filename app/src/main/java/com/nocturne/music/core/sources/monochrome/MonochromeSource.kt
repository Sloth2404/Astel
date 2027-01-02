package com.nocturne.music.core.sources.monochrome

import com.nocturne.music.core.audio.FlacStreamInfoParser
import com.nocturne.music.core.data.local.UserPreferencesManager
import com.nocturne.music.core.network.NocturneDns
import com.nocturne.music.core.sources.MusicSource
import com.nocturne.music.core.sources.SourceCandidate
import com.nocturne.music.core.sources.SourceConfig
import com.nocturne.music.core.sources.SourceHealth
import com.nocturne.music.core.sources.SourceKind
import com.nocturne.music.core.sources.SourceResolver
import com.nocturne.music.core.sources.SourceStream
import com.nocturne.music.core.sources.StreamFormat
import com.nocturne.music.core.sources.StreamRequest
import com.nocturne.music.core.utils.NocturneLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

class MonochromeSource(
    val config: SourceConfig,
    private val prefsManager: UserPreferencesManager? = null,
) : MusicSource {

    override val configId: String get() = config.id
    override val kind: SourceKind get() = SourceKind.MONOCHROME
    override val displayName: String get() = config.label.ifBlank { SourceKind.MONOCHROME.label }

    companion object {
        private const val TAG = "MonochromeSource"
        private const val PROBE_TIMEOUT_MS = 2_500L
        // Current Monochrome playback architecture (the old apiv2.monochrome.st host is retired
        // and returns HTTP 410 for every path):
        //  - Catalog/search: https://api.spectrima.org/api/catalog/...
        //  - Playback JSON resolver: https://api.spectrima.org/api/v2/play/{id}?q=...
        //    -> returns { url: "/api/media/audio/...", rid, quality, lossless, format, ... }
        //  - Session exchange: POST https://api.jukebox.work/session {"token": turnstileToken}
        const val API_CATALOG_BASE = "https://api.spectrima.org/api/catalog"
        const val API_PLAY_BASE = "https://api.spectrima.org/api/v2/play"
        const val API_MEDIA_BASE = "https://api.spectrima.org/api"
        const val SESSION_ENDPOINT = "https://api.jukebox.work/session"
        const val SESSION_ORIGIN = "https://monochrome.st"
        const val CHALLENGE_URL = "https://monochrome.st/challenge"
        private const val SESSION_URL_HOST = "api.jukebox.work"
        private const val USER_AGENT = "NocturneMusic/3.5.3 (Android)"
        private val NUMERIC_SNOWFLAKE_REGEX = Regex("""^\d{17,20}$""")
        private val MONOCHROME_HOST_ROOTS = listOf(
            "monochrome.st",
            "spectrima.org",
            "jukebox.work",
        )
        private const val MAX_PLAY_ATTEMPTS = 3
        private const val MAX_PLAY_TRANSIENT_RETRIES = 2
        private const val MAX_PLAY_RATE_LIMIT_RETRIES = 6
        private const val PLAY_NETWORK_BACKOFF_MS = 750L

        private val _sessionRequiredAlert = MutableStateFlow(false)
        val sessionRequiredAlert: StateFlow<Boolean> = _sessionRequiredAlert.asStateFlow()

        internal fun clearSessionAlert() {
            _sessionRequiredAlert.value = false
        }

        internal fun markSessionRequired() {
            _sessionRequiredAlert.value = true
        }

        internal fun isMonochromeHostUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            return runCatching {
                val host = URI(url).host?.lowercase(Locale.ROOT).orEmpty()
                host.isNotEmpty() && MONOCHROME_HOST_ROOTS.any { root ->
                    host == root || host.endsWith(".$root")
                }
            }.getOrDefault(false)
        }

        fun clearMonochromeCooldowns() {
            MONOCHROME_HOST_ROOTS.forEach(SourceResolver::clearHostCooldown)
        }

        internal fun extractSessionTokenFromUrl(url: String?): String? {
            if (url.isNullOrBlank()) return null
            val query = url.substringAfter('?', missingDelimiterValue = "")
            if (query.isEmpty()) return null
            for (part in query.split('&')) {
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                if (part.substring(0, eq) == "s") {
                    return runCatching {
                        java.net.URLDecoder.decode(part.substring(eq + 1), "UTF-8")
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                }
            }
            return null
        }

        internal fun invalidateSessionIfCurrent(
            prefs: UserPreferencesManager?,
            failedToken: String?,
            reason: String,
        ): Boolean {
            val current = prefs?.monochromeSessionToken.orEmpty()
            // Ignore stale 401s from an older request after the session has already renewed.
            val matches = failedToken.isNullOrBlank() || current.isBlank() || current == failedToken
            if (!matches) return false
            prefs?.clearMonochromeSession()
            _sessionRequiredAlert.value = true
            MonochromeSessionManager.notifySessionNeeded(reason)
            return true
        }

        private val httpClient: OkHttpClient by lazy {
            com.nocturne.music.core.network.NetworkModule.sharedClient.newBuilder()
                .connectTimeout(7, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }

        internal fun normalizeTrackId(rawId: String): String =
            rawId.trim().replace(Regex("^(?:tracks|mono):(?:track:)?"), "")

        internal fun isNumericSnowflakeId(rawTrackId: String): Boolean =
            NUMERIC_SNOWFLAKE_REGEX.matches(normalizeTrackId(rawTrackId))

        internal fun parseCatalogSearchResponse(body: String, limit: Int): List<SourceCandidate> {
            if (body.isBlank()) return emptyList()
            return runCatching {
                val root = JSONObject(body)
                val dataObj = root.optJSONObject("data")
                val arr: JSONArray = root.optJSONArray("tracks")
                    ?: dataObj?.optJSONArray("items")
                    ?: root.optJSONArray("items")
                    ?: return emptyList()

                buildList(minOf(arr.length(), limit)) {
                    for (i in 0 until arr.length()) {
                        if (size >= limit) break
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").ifBlank { obj.optString("trackId") }.trim()
                        val title = obj.optString("title").trim()
                        if (id.isEmpty() || title.isEmpty()) continue
                        if (obj.optBoolean("playable", true).not()) continue

                        val artist = extractPrimaryArtist(obj)
                        val album = obj.optString("albumTitle").trim().ifBlank {
                            obj.optJSONObject("album")?.optString("title")?.trim().orEmpty()
                        }.ifBlank { null }

                        val rawDuration = obj.optLong("duration", 0L)
                        val durationSec = when {
                            rawDuration <= 0L -> null
                            rawDuration > 1_800L -> (rawDuration / 1000L).toInt().coerceAtLeast(1)
                            else -> rawDuration.toInt()
                        }
                        val thumb = obj.optString("artwork").trim().ifBlank { null }
                        val explicit = if (obj.has("explicit")) obj.optBoolean("explicit") else null
                        val isrc = obj.optString("isrc").trim().ifBlank { null }

                        add(
                            SourceCandidate(
                                trackId = id,
                                title = title,
                                artist = artist,
                                album = album,
                                durationSec = durationSec,
                                durationText = durationSec?.let { secs ->
                                    String.format(Locale.ROOT, "%d:%02d", secs / 60, secs % 60)
                                },
                                thumbnailUrl = thumb,
                                format = "flac",
                                isLossless = true,
                                isDolbyAtmos = false,
                                isExplicit = explicit,
                                sourceQuality = obj.optString("audioQuality").ifBlank { "LOSSLESS" },
                                isrc = isrc,
                            )
                        )
                    }
                }
            }.getOrElse {
                NocturneLog.w(TAG, "Failed parsing Monochrome search JSON: ${it.message}")
                emptyList()
            }
        }

        private fun extractPrimaryArtist(obj: JSONObject): String {
            val namesArr = obj.optJSONArray("artistNames")
            if (namesArr != null && namesArr.length() > 0) {
                val first = namesArr.optString(0).trim()
                if (first.isNotEmpty()) return first
            }
            val artistsArr = obj.optJSONArray("artists")
            if (artistsArr != null && artistsArr.length() > 0) {
                val a0 = artistsArr.optJSONObject(0)
                val n = a0?.optString("name").orEmpty().trim()
                    .ifBlank { a0?.optString("displayName").orEmpty().trim() }
                if (n.isNotEmpty()) return n
            }
            return obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
        }

        internal data class PlayResolution(
            val url: String,
            val rid: String?,
            val quality: String?,
            val lossless: Boolean?,
            val format: String?,
            val bitrate: Int?,
            val source: String?,
        )

        internal fun buildPlayUrl(
            rawTrackId: String,
            tier: MonochromeFocusQuality,
            failedRid: String? = null,
        ): String {
            val clean = normalizeTrackId(rawTrackId)
            val encodedId = URLEncoder.encode(clean, "UTF-8")
            val sb = StringBuilder("$API_PLAY_BASE/$encodedId?q=${tier.listenParam}")
            if (!failedRid.isNullOrBlank()) {
                sb.append("&failed=").append(URLEncoder.encode(failedRid, "UTF-8"))
            }
            return sb.toString()
        }

        /** Parses the JSON returned by `GET /api/v2/play/{id}?q=...`. */
        internal fun parsePlayResponse(body: String): PlayResolution? {
            if (body.isBlank()) return null
            return runCatching {
                val json = JSONObject(body)
                val rawUrl = json.optString("url").trim()
                if (rawUrl.isEmpty()) return null
                PlayResolution(
                    url = rawUrl,
                    rid = json.optString("rid").trim().ifBlank { null },
                    quality = json.optString("quality").trim().ifBlank { null },
                    lossless = if (json.has("lossless")) json.optBoolean("lossless") else null,
                    format = json.optString("format").trim().ifBlank { null },
                    bitrate = json.optInt("bitrate", 0).takeIf { it > 0 },
                    source = json.optString("source").trim().ifBlank { null },
                )
            }.getOrNull()
        }

        /** Resolves the play response's relative media URL the same way the web client's `new URL(url, API)` does. */
        internal fun resolvePlaybackUrl(rawUrl: String, apiBase: String = API_MEDIA_BASE): String? {
            if (rawUrl.isBlank()) return null
            return runCatching { URI(apiBase).resolve(rawUrl.trim()).toString() }
                .getOrNull()
                ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
        }

        /**
         * The web client only attaches the `s` session query parameter to URLs served from the
         * session host (`api.jukebox.work`). The resolved Spectrima media URL is already signed by
         * the play endpoint and must not have the session token injected.
         */
        internal fun appendSessionTokenIfRequired(url: String, sessionToken: String): String {
            if (sessionToken.isBlank()) return url
            return runCatching {
                val parsed = url.toHttpUrlOrNull() ?: return url
                if (!parsed.host.equals(SESSION_URL_HOST, ignoreCase = true)) return url
                parsed.newBuilder().setQueryParameter("s", sessionToken).build().toString()
            }.getOrDefault(url)
        }

        internal fun parseStreamFormat(
            head: ByteArray,
            contentType: String,
            tier: MonochromeFocusQuality,
            headerBitrateKbps: Int? = null,
        ): StreamFormat? {
            val ct = contentType.lowercase(Locale.ROOT)
            if (ct.contains("text/html") || ct.contains("application/json")) return null
            if (head.isNotEmpty()) {
                val leading = head[0].toInt().toChar()
                if (leading == '<' || leading == '{') return null
            }

            val flacInfo = FlacStreamInfoParser.parse(head)
            if (flacInfo != null) {
                val estKbps = if (flacInfo.sampleRateHz > 0 && flacInfo.bitDepth > 0 && flacInfo.channels > 0) {
                    ((flacInfo.sampleRateHz.toLong() * flacInfo.bitDepth * flacInfo.channels) / 2000L)
                        .toInt()
                        .coerceAtLeast(320)
                } else {
                    null
                }
                return StreamFormat(
                    codec = "flac",
                    kbps = estKbps,
                    sampleRateHz = flacInfo.sampleRateHz,
                    bitDepth = flacInfo.bitDepth,
                    channels = flacInfo.channels,
                    isLossless = true,
                )
            }

            if (ct.contains("flac")) {
                return StreamFormat(
                    codec = "flac",
                    sampleRateHz = 44_100,
                    bitDepth = 16,
                    channels = 2,
                    isLossless = true,
                )
            }

            if (ct.contains("ec-3") || ct.contains("eac3")) {
                return StreamFormat(
                    codec = "eac3",
                    kbps = headerBitrateKbps ?: 448,
                    channels = 6,
                    isLossless = false,
                    isDolbyAtmos = true,
                )
            }

            val hasFtyp = head.size >= 8 &&
                head[4] == 'f'.code.toByte() &&
                head[5] == 't'.code.toByte() &&
                head[6] == 'y'.code.toByte() &&
                head[7] == 'p'.code.toByte()
            if (hasFtyp || ct.contains("mp4") || ct.contains("aac")) {
                return StreamFormat(
                    codec = "aac",
                    kbps = headerBitrateKbps ?: if (tier.listenParam == "low") 96 else 320,
                    isLossless = false,
                )
            }

            val hasId3 = head.size >= 3 &&
                head[0] == 'I'.code.toByte() &&
                head[1] == 'D'.code.toByte() &&
                head[2] == '3'.code.toByte()
            val hasMpegSync = head.size >= 2 &&
                head[0] == 0xFF.toByte() &&
                (head[1].toInt() and 0xE0) == 0xE0
            if (hasId3 || hasMpegSync || ct.contains("mpeg")) {
                return StreamFormat(
                    codec = "mp3",
                    kbps = headerBitrateKbps ?: 320,
                    isLossless = false,
                )
            }

            val hasOgg = head.size >= 4 &&
                head[0] == 'O'.code.toByte() &&
                head[1] == 'g'.code.toByte() &&
                head[2] == 'g'.code.toByte() &&
                head[3] == 'S'.code.toByte()
            if (hasOgg || ct.contains("ogg") || ct.contains("opus")) {
                return StreamFormat(
                    codec = "ogg",
                    kbps = headerBitrateKbps ?: 160,
                    isLossless = false,
                )
            }

            return when (tier.listenParam) {
                "lossless" -> StreamFormat(
                    codec = "flac",
                    sampleRateHz = 44_100,
                    bitDepth = 16,
                    channels = 2,
                    isLossless = true,
                )
                "high" -> StreamFormat(
                    codec = "aac",
                    kbps = headerBitrateKbps ?: 320,
                    isLossless = false,
                )
                else -> StreamFormat(
                    codec = "aac",
                    kbps = headerBitrateKbps ?: 96,
                    isLossless = false,
                )
            }
        }

        internal fun normalizeSessionExpiryEpochSec(
            rawExpires: Long,
            nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        ): Long = when {
            rawExpires <= 0L -> 0L
            rawExpires > 10_000_000_000L -> rawExpires / 1000L
            rawExpires < 100_000_000L -> nowEpochSec + rawExpires
            else -> rawExpires
        }

        private val exchangeClient: OkHttpClient by lazy {
            httpClient.newBuilder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .callTimeout(12, TimeUnit.SECONDS)
                .build()
        }

        suspend fun exchangeChallengeToken(turnstileToken: String): Result<Pair<String, Long>> = withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("token", turnstileToken).toString()
                val req = Request.Builder()
                    .url(SESSION_ENDPOINT)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Origin", SESSION_ORIGIN)
                    .header("Referer", "$SESSION_ORIGIN/")
                    .build()
                exchangeClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val serverCode = runCatching { JSONObject(raw).optString("error").trim() }.getOrNull()
                        NocturneLog.w(TAG, "Native Lossless session check failed HTTP ${resp.code}: ${raw.take(180)}")
                        error(
                            if (serverCode.isNullOrBlank()) {
                                "Native Lossless session check failed (HTTP ${resp.code})"
                            } else {
                                "Native Lossless session check failed (HTTP ${resp.code}: $serverCode)"
                            }
                        )
                    }
                    val json = JSONObject(raw)
                    val session = json.optString("session", "").trim()
                    val expires = normalizeSessionExpiryEpochSec(json.optLong("expires", 0L))
                    if (session.isEmpty()) {
                        NocturneLog.w(TAG, "Native Lossless returned an empty session")
                        error("Native Lossless returned an empty session")
                    }
                    _sessionRequiredAlert.value = false
                    NocturneLog.i(TAG, "Native Lossless session verified (expires=$expires)")
                    session to expires
                }
            }
        }
    }

    override suspend fun health(): SourceHealth = withContext(Dispatchers.IO) {
        val prefs = prefsManager
        if (prefs != null && !prefs.hasValidMonochromeSession()) {
            MonochromeSessionManager.notifySessionNeeded("health_check")
            val msg = when (MonochromeSessionManager.status.value) {
                MonochromeSessionManager.VerificationStatus.VERIFYING ->
                    "Verifying Native Lossless session in backgroundΓÇª"
                MonochromeSessionManager.VerificationStatus.INTERACTIVE_REQUIRED ->
                    "Verification action required in Profile Settings"
                else ->
                    "Session verification required ΓÇö renewing automatically"
            }
            return@withContext SourceHealth.Rejected(msg)
        }
        runCatching {
            val req = Request.Builder()
                .url("$API_CATALOG_BASE/search/tracks?q=test&limit=1")
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) SourceHealth.Ok("Native Lossless Online")
                else SourceHealth.Unreachable("HTTP ${resp.code}")
            }
        }.getOrElse { e -> SourceHealth.Unreachable(e.message ?: "Unreachable") }
    }

    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
    ): List<SourceCandidate> = withContext(Dispatchers.IO) {
        if (!config.enabled || query.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$API_CATALOG_BASE/search/tracks?q=$encoded&limit=${limit.coerceIn(1, 25)}"
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    NocturneLog.w(TAG, "Search failed HTTP ${resp.code} for '$query'")
                    return@withContext emptyList()
                }
                val body = resp.body?.string().orEmpty()
                parseCatalogSearchResponse(body, limit)
            }
        }.getOrElse { e ->
            NocturneLog.w(TAG, "Search error for '$query': ${e.message}")
            emptyList()
        }
    }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? = withContext(Dispatchers.IO) {
        if (!config.enabled || trackId.isBlank()) return@withContext null
        val prefs = prefsManager
        val nowSec = System.currentTimeMillis() / 1000L
        if (prefs != null && !prefs.hasValidMonochromeSession(nowSec)) {
            _sessionRequiredAlert.value = true
            MonochromeSessionManager.notifySessionNeeded("stream_unverified")
            return@withContext null
        }
        val expiresAtSec = prefs?.monochromeSessionExpiresAtSec ?: 0L
        if (expiresAtSec > 0L && expiresAtSec - MonochromeSessionManager.REFRESH_BEFORE_EXPIRY_SEC <= nowSec) {
            MonochromeSessionManager.notifySessionNeeded("stream_near_expiry")
        }
        val sessionToken = prefs?.monochromeSessionToken.orEmpty()
        val focusQuality = prefs?.monochromeFocusQuality ?: MonochromeFocusQuality.HI_RES_LOSSLESS
        val chain = focusQuality.fallbackChain(allowDolbyAtmos = request.wantsDolbyAtmos)
            .distinctBy { it.listenParam }

        for (tier in chain) {
            when (val outcome = resolveTier(trackId, tier, focusQuality, sessionToken, prefs)) {
                is TierResult.Found -> return@withContext outcome.stream
                TierResult.SessionRequired -> return@withContext null
                TierResult.NextTier -> continue
            }
        }
        null
    }

    private suspend fun resolveTier(
        trackId: String,
        tier: MonochromeFocusQuality,
        focusQuality: MonochromeFocusQuality,
        sessionToken: String,
        prefs: UserPreferencesManager?,
    ): TierResult {
        var failedRid: String? = null
        for (attempt in 0 until MAX_PLAY_ATTEMPTS) {
            val playUrl = buildPlayUrl(trackId, tier, failedRid)
            if (SourceResolver.isStreamUrlOrHostCooledDown(playUrl)) {
                NocturneLog.d(TAG, "Monochrome play endpoint cooled down for ${tier.listenParam}")
                return TierResult.NextTier
            }
            when (val lookup = fetchPlayResolution(playUrl, sessionToken, prefs)) {
                PlayLookup.SessionRequired -> return TierResult.SessionRequired
                PlayLookup.Missing -> {
                    NocturneLog.d(TAG, "Monochrome no playable result for $trackId q=${tier.listenParam}")
                    return TierResult.NextTier
                }
                PlayLookup.Failed, is PlayLookup.Transient -> return TierResult.NextTier
                is PlayLookup.Resolved -> {
                    val resolvedUrl = resolvePlaybackUrl(lookup.resolution.url)
                    if (resolvedUrl == null) {
                        NocturneLog.w(TAG, "Monochrome play response had unusable media url for $trackId q=${tier.listenParam}")
                        val nextFailed = lookup.resolution.rid ?: failedRid
                        if (nextFailed.isNullOrBlank() || attempt + 1 >= MAX_PLAY_ATTEMPTS) {
                            return TierResult.NextTier
                        }
                        failedRid = nextFailed
                        continue
                    }
                    val audioUrl = appendSessionTokenIfRequired(resolvedUrl, sessionToken)
                    when (val probe = probeAudioUrl(trackId, audioUrl, tier, focusQuality, sessionToken, prefs)) {
                        is AudioProbe.Found -> return TierResult.Found(probe.stream)
                        AudioProbe.SessionRequired -> return TierResult.SessionRequired
                        AudioProbe.RetryWithNextSource -> {
                            val nextFailed = lookup.resolution.rid ?: failedRid
                            if (nextFailed.isNullOrBlank() || attempt + 1 >= MAX_PLAY_ATTEMPTS) {
                                return TierResult.NextTier
                            }
                            failedRid = nextFailed
                            continue
                        }
                    }
                }
            }
        }
        return TierResult.NextTier
    }

    /**
     * Calls the playback resolver (`GET /api/v2/play/{id}?q=...`). The endpoint returns JSON with a
     * short-lived media URL plus a `rid` that can be passed back as `failed` to try another source.
     */
    private suspend fun fetchPlayResolution(
        playUrl: String,
        sessionToken: String,
        prefs: UserPreferencesManager?,
    ): PlayLookup {
        var transientAttempts = 0
        var rateLimitAttempts = 0
        while (true) {
            val req = Request.Builder()
                .url(playUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .build()
            val outcome = runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    val body = resp.body?.string().orEmpty()
                    when {
                        code == 401 || code == 403 -> {
                            if (code == 401 || body.contains("SESSION_REQUIRED", ignoreCase = true)) {
                                val invalidated = invalidateSessionIfCurrent(prefs, sessionToken, "play_http_$code")
                                if (invalidated) {
                                    NocturneLog.w(TAG, "Monochrome playback session required/expired (HTTP $code); renewing in background")
                                }
                                PlayLookup.SessionRequired
                            } else {
                                PlayLookup.Failed
                            }
                        }
                        code == 400 || code == 404 || code == 410 -> PlayLookup.Missing
                        code == 429 -> {
                            val waitMs = parseRetryAfterMs(resp.header("Retry-After"), body)
                            NocturneLog.w(TAG, "Monochrome play endpoint rate limited (HTTP 429); retry in ${waitMs}ms")
                            PlayLookup.Transient(waitMs, rateLimited = true)
                        }
                        code >= 500 -> {
                            val waitMs = PLAY_NETWORK_BACKOFF_MS * (transientAttempts + 1)
                            NocturneLog.w(TAG, "Monochrome play endpoint HTTP $code; retry in ${waitMs}ms")
                            PlayLookup.Transient(waitMs, rateLimited = false)
                        }
                        !resp.isSuccessful -> PlayLookup.Failed
                        else -> {
                            val parsed = parsePlayResponse(body)
                            if (parsed == null) PlayLookup.Failed else PlayLookup.Resolved(parsed)
                        }
                    }
                }
            }.getOrElse { e ->
                val waitMs = PLAY_NETWORK_BACKOFF_MS * (transientAttempts + 1)
                NocturneLog.w(TAG, "Monochrome play request failed (${e.message}); retry in ${waitMs}ms")
                PlayLookup.Transient(waitMs, rateLimited = false)
            }
            if (outcome is PlayLookup.Transient) {
                if (outcome.rateLimited) {
                    if (rateLimitAttempts >= MAX_PLAY_RATE_LIMIT_RETRIES) return PlayLookup.Failed
                    rateLimitAttempts += 1
                } else {
                    if (transientAttempts >= MAX_PLAY_TRANSIENT_RETRIES) return PlayLookup.Failed
                    transientAttempts += 1
                }
                delay(outcome.waitMs)
                continue
            }
            return outcome
        }
    }

    private fun parseRetryAfterMs(headerValue: String?, body: String): Long {
        val headerSecs = headerValue?.trim()?.toLongOrNull()
        val bodySecs = runCatching { JSONObject(body).optLong("retryAfter", 0L) }
            .getOrNull()
            ?.takeIf { it > 0L }
        val secs = when {
            headerSecs != null && headerSecs > 0L -> headerSecs
            bodySecs != null -> bodySecs
            else -> 1L
        }
        return (secs * 1000L).coerceIn(250L, 3_000L)
    }

    private fun probeAudioUrl(
        trackId: String,
        audioUrl: String,
        tier: MonochromeFocusQuality,
        focusQuality: MonochromeFocusQuality,
        sessionToken: String,
        prefs: UserPreferencesManager?,
    ): AudioProbe {
        if (SourceResolver.isStreamUrlOrHostCooledDown(audioUrl)) {
            return AudioProbe.RetryWithNextSource
        }
        val req = Request.Builder()
            .url(audioUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "audio/*, */*")
            .header("Range", "bytes=0-63")
            .build()

        return runCatching {
            httpClient.newCall(req).apply {
                timeout().timeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            }.execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) {
                    val errBody = resp.body?.string().orEmpty()
                    val failedToken = extractSessionTokenFromUrl(audioUrl)
                    // Only treat this as a session failure when the server says so or the URL was
                    // actually session-signed. A signed Spectrima media URL returning 401/403 just
                    // means the ephemeral media token expired, so ask the play endpoint for another
                    // source instead of discarding a valid session.
                    if (errBody.contains("SESSION_REQUIRED", ignoreCase = true) || (resp.code == 401 && failedToken != null)) {
                        val invalidated = invalidateSessionIfCurrent(prefs, failedToken, "probe_http_${resp.code}")
                        if (invalidated) {
                            NocturneLog.w(TAG, "Monochrome playback session required/expired (HTTP ${resp.code}); renewing in background")
                        }
                        return@use AudioProbe.SessionRequired
                    }
                    return@use AudioProbe.RetryWithNextSource
                }
                if (!resp.isSuccessful && resp.code != 206) {
                    NocturneLog.w(TAG, "Monochrome media HTTP ${resp.code} for $trackId q=${tier.listenParam}")
                    return@use AudioProbe.RetryWithNextSource
                }

                val contentType = resp.header("Content-Type").orEmpty()
                val headerBitrate = resp.header("X-Bitrate")?.trim()?.toIntOrNull()?.takeIf { it > 0 }
                // Range request should only return a small prefix; peekBody also caps misbehaving servers.
                val head = resp.peekBody(64).bytes()
                val format = parseStreamFormat(
                    head = head,
                    contentType = contentType,
                    tier = tier,
                    headerBitrateKbps = headerBitrate,
                ) ?: run {
                    NocturneLog.w(TAG, "Monochrome rejected non-audio payload (ct=$contentType) for $trackId")
                    return@use AudioProbe.RetryWithNextSource
                }

                _sessionRequiredAlert.value = false
                val belowRequest = when {
                    focusQuality.isDolbyAtmosTier -> !format.isDolbyAtmos
                    focusQuality.isHiResTier -> format.isLossless != true || ((format.bitDepth ?: 16) <= 16 && (format.sampleRateHz ?: 44100) <= 48000)
                    focusQuality.isLosslessTier -> format.isLossless != true
                    else -> tier != focusQuality
                }
                AudioProbe.Found(
                    SourceStream(
                        url = audioUrl,
                        format = format,
                        headers = mapOf("User-Agent" to USER_AGENT),
                        belowRequest = belowRequest,
                        sourceConfigId = configId,
                    )
                )
            }
        }.getOrElse { e ->
            NocturneLog.w(TAG, "Probe failed for $trackId at ${tier.listenParam}: ${e.message}")
            AudioProbe.RetryWithNextSource
        }
    }

    private sealed interface PlayLookup {
        data class Resolved(val resolution: PlayResolution) : PlayLookup
        data class Transient(val waitMs: Long, val rateLimited: Boolean) : PlayLookup
        data object Missing : PlayLookup
        data object SessionRequired : PlayLookup
        data object Failed : PlayLookup
    }

    private sealed interface AudioProbe {
        data class Found(val stream: SourceStream) : AudioProbe
        data object SessionRequired : AudioProbe
        data object RetryWithNextSource : AudioProbe
    }

    private sealed interface TierResult {
        data class Found(val stream: SourceStream) : TierResult
        data object SessionRequired : TierResult
        data object NextTier : TierResult
    }
}
