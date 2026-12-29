package com.nocturne.music.core.artwork

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import com.nocturne.music.core.utils.ArtworkUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Pure artwork-source classification and aspect/dimension validation policy.
 *
 * Album presentation must only draw a genuine, complete square album cover. YouTube video
 * thumbnails (hqdefault/sddefault/maxresdefault), channel/artist avatars (yt3) and arbitrary
 * remote images are not album covers and must never be cropped into the square cover card.
 */
internal object AlbumArtworkPolicy {
    const val MIN_SQUARE_SIDE_PX = 200
    const val MAX_ASPECT_DELTA = 0.02f

    enum class UrlKind {
        LOCAL,
        CATALOG_COVER,
        PROVIDER_SQUARE,
        VIDEO_THUMBNAIL,
        ARTIST_OR_UNTRUSTED,
        UNKNOWN,
    }

    /**
     * Dimensions/aspect guard applied after decoding a candidate image and before it may be
     * displayed as album artwork. Genuine covers are square (allow <= 2% scan/codec rounding) and
     * at least [MIN_SQUARE_SIDE_PX] on both sides so they stay sharp in the large player card.
     */
    fun isValidSquareAlbumCover(
        width: Int,
        height: Int,
        minSide: Int = MIN_SQUARE_SIDE_PX,
        maxAspectDelta: Float = MAX_ASPECT_DELTA,
    ): Boolean {
        if (width <= 0 || height <= 0) return false
        val short = minOf(width, height)
        val long = maxOf(width, height)
        if (short < minSide) return false
        return (long - short).toFloat() / long.toFloat() <= maxAspectDelta
    }

    fun classifyUrl(rawUrl: String?): UrlKind {
        val url = rawUrl?.trim().orEmpty()
        if (url.isEmpty()) return UrlKind.UNKNOWN
        val lower = url.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            val authorityAndPath = lower.substringAfter("://")
            val host = authorityAndPath.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
            val pathAndQuery = authorityAndPath.substringAfter('/', "")
            return when {
                host == "ytimg.com" || host.endsWith(".ytimg.com") ||
                    host == "youtube.com" || host.endsWith(".youtube.com") ||
                    host == "youtu.be" -> UrlKind.VIDEO_THUMBNAIL
                isCatalogCoverHost(host) -> UrlKind.CATALOG_COVER
                host.endsWith(".googleusercontent.com") || host.endsWith(".ggpht.com") -> {
                    if (host == "yt3.googleusercontent.com" || host == "yt3.ggpht.com" ||
                        host.startsWith("yt3.")
                    ) {
                        UrlKind.ARTIST_OR_UNTRUSTED
                    } else if (hasGoogleSquareCrop(pathAndQuery)) {
                        UrlKind.PROVIDER_SQUARE
                    } else {
                        UrlKind.UNKNOWN
                    }
                }
                else -> UrlKind.UNKNOWN
            }
        }
        if (lower.startsWith("content://") || lower.startsWith("file://") || lower.startsWith("/")) {
            return UrlKind.LOCAL
        }
        return UrlKind.UNKNOWN
    }

    private fun isCatalogCoverHost(host: String): Boolean =
        host == "mzstatic.com" || host.endsWith(".mzstatic.com") ||
            host == "dzcdn.net" || host.endsWith(".dzcdn.net") ||
            host == "deezer.com" || host.endsWith(".deezer.com")

    /**
     * Google image URLs use `=w544-h544-l90-rj` (explicit width/height crop). A square-sized
     * parameter pair means the provider already serves a square crop; the decoded probe still
     * validates the actual aspect ratio before anything is shown.
     */
    private fun hasGoogleSquareCrop(pathAndQuery: String): Boolean {
        val params = pathAndQuery.substringAfter('=', "")
        if (params.isEmpty()) return false
        // `=s544` style is an explicit square crop.
        if (Regex("^s\\d+(?:[-&]|$)").containsMatchIn(params)) return true
        val sizeMatch = Regex("(?:^|[-])([wh])(\\d+)(?=[-&]|$)").findAll(params).take(2).toList()
        if (sizeMatch.size < 2) return false
        val first = sizeMatch[0].groupValues
        val second = sizeMatch[1].groupValues
        if (first[1] == second[1]) return false
        return first[2].toIntOrNull() != null && second[2].toIntOrNull() != null
    }

    /**
     * A provider square thumbnail can only be used as a fallback cover when it comes from the
     * YouTube Music catalog-style square CDN, not from a video item, channel avatar or unknown
     * upload. The decoded result is still square/aspect validated separately.
     */
    fun providerSquareFallbackAllowed(
        query: AlbumArtworkRepository.Query,
        rawUrl: String?,
    ): Boolean {
        if (classifyUrl(rawUrl) != UrlKind.PROVIDER_SQUARE) return false
        val type = query.itemType?.trim()?.lowercase(Locale.ROOT).orEmpty()
        // Catalog songs (and rows without an explicit type) may carry the YouTube Music square
        // cover crop directly from lh3/googleusercontent; video items/thumbnails never may.
        // Requiring album metadata here slowed first play by forcing a catalog lookup round-trip.
        return type.isEmpty() || type == "song" || type == "track"
    }
}

/**
 * Resolves and validates the single square album cover for a track before the player draws it.
 *
 * Sources are checked strictly in this order:
 * 1. local downloaded / MediaStore / embedded artwork (validated square),
 * 2. a provider-supplied catalog cover URL (Apple mzstatic / Deezer CDN, validated square),
 * 3. a YouTube Music catalog square thumbnail from lh3/googleusercontent for non-video tracks
 *    with album context (validated square),
 * 4. a strict Apple Music / iTunes catalog metadata match ([ArtworkUtils.fetchVerifiedCatalogMetadata],
 *    exact title + artist + album/ISRC/duration rules) whose cover is decoded and validated square.
 *
 * Otherwise the state is [State.Unavailable] and the player draws its neutral placeholder.
 * Video thumbnails (`i.ytimg.com`, `img.youtube.com`, channel avatars) are never returned.
 *
 * All network / decoding runs on [Dispatchers.IO]. The probe fetches exactly the same base-tier
 * Coil request that [com.nocturne.music.core.components.ProgressiveArtworkCard] uses for display,
 * so the validated bitmap is a Coil memory/disk cache hit and no extra display decode is paid.
 */
@Singleton
class AlbumArtworkRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val artworkRepository: ArtworkRepository,
) {
    @Immutable
    data class Query(
        val trackId: String? = null,
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val durationMs: Long = 0L,
        val isrc: String? = null,
        val itemType: String? = null,
        val albumId: String? = null,
        val rawArtworkUri: String? = null,
    ) {
        /** Stable per-track identity. Duration/raw URL variants never split the same cover lookup. */
        fun cacheKey(): String {
            val id = trackId?.trim().orEmpty().ifBlank {
                normalize(rawArtworkUri).takeIf { it.isNotEmpty() }.orEmpty()
            }
            return listOf(id, normalize(title), normalize(artist), normalize(album)).joinToString("|")
        }

        /** Album-level key used to reuse one verified cover across tracks of the same release. */
        fun albumCacheKey(): String? {
            val a = normalize(artist)
            val al = normalize(album)
            if (a.isEmpty() || al.isEmpty()) return null
            return "$a|$al"
        }

        companion object {
            private val WHITESPACE = Regex("\\s+")
            private fun normalize(raw: String?): String =
                raw?.trim().orEmpty().lowercase(Locale.ROOT).replace(WHITESPACE, " ")
        }
    }

    enum class Source { LOCAL, CATALOG_PROVIDER, PROVIDER_SQUARE, VERIFIED_CATALOG, RAW_FALLBACK }

    sealed interface State {
        data object Loading : State
        data class Ready(val url: String, val source: Source) : State
        data object Unavailable : State
    }

    private class Entry(initial: State = State.Loading) {
        val flow = MutableStateFlow<State>(initial)
        val observable: StateFlow<State> = flow.asStateFlow()
        var job: Job? = null
        var completedAtMs: Long = 0L
    }

    private val lock = Any()
    private val entries = object : LinkedHashMap<String, Entry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > MAX_ENTRIES
    }
    private val readyByKey = object : LinkedHashMap<String, State.Ready>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, State.Ready>?): Boolean =
            size > MAX_READY_ENTRIES
    }
    private val persistedTrackCovers = LinkedHashMap<String, String>()
    private val persistedAlbumCovers = LinkedHashMap<String, String>()
    private var persistedLoaded = false
    private val prefs by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private var currentPrefetchJob: Job? = null
    private var currentTargetKey: String? = null
    private var lastCurrentStartAtMs = 0L
    private var lastCurrentKey: String? = null
    private val neighborPrefetchJobs = arrayOfNulls<Job>(NEIGHBOR_SLOT_COUNT)
    private val neighborTargetKeys = arrayOfNulls<String>(NEIGHBOR_SLOT_COUNT)
    private val catalogSemaphore = Semaphore(2)
    private val unavailableFlow: StateFlow<State> = MutableStateFlow<State>(State.Unavailable)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Observable validated cover state for [query]. Does not start work by itself; call
     * [prefetchCurrent] / [prefetchQueueWindow] / [prefetchPlayerWindow] / [prefetchNeighbor].
     */
    fun stateOf(query: Query?): StateFlow<State> {
        if (query == null) return unavailableFlow
        return synchronized(lock) { entryFor(query).observable }
    }

    private fun cancelEntryIfNotTargetLocked(key: String, protectedKey: String? = null) {
        if (key == currentTargetKey || key == protectedKey) return
        if (key == neighborTargetKeys[0] || key == neighborTargetKeys[1]) return
        val entry = entries[key] ?: return
        if (entry.job?.isActive == true) {
            entry.job?.cancel()
            entry.job = null
        }
    }

    /**
     * Current track. Starts immediately on the first call so opening Now Playing / starting a
     * track resolves right away, but coalesces a burst of very rapid skips into the last track
     * instead of firing catalog lookups for tracks that were never really heard.
     */
    fun prefetchCurrent(query: Query?) {
        if (query == null) return
        val key = query.cacheKey()
        val entry = synchronized(lock) { entryFor(query) }
        synchronized(lock) {
            // Cancel the previous current track's in-flight resolve when superseded so rapid
            // skips cannot queue obsolete catalog lookups ahead of the latest track.
            val previousTarget = currentTargetKey
            if (previousTarget != null && previousTarget != key) {
                cancelEntryIfNotTargetLocked(previousTarget, protectedKey = key)
            }
            if (isSettled(entry)) {
                if (currentTargetKey != key) {
                    currentTargetKey = key
                    currentPrefetchJob?.cancel()
                    currentPrefetchJob = null
                }
                return
            }
            if (currentTargetKey == key && currentPrefetchJob?.isActive == true) return
            val now = clock()
            val rapidSwitch = lastCurrentKey != null &&
                lastCurrentKey != key &&
                now - lastCurrentStartAtMs in 0L until RAPID_SWITCH_WINDOW_MS
            val delayMs = if (rapidSwitch) {
                (RAPID_SWITCH_WINDOW_MS - (now - lastCurrentStartAtMs)).coerceAtLeast(0L)
            } else 0L
            currentTargetKey = key
            lastCurrentKey = key
            lastCurrentStartAtMs = now
            currentPrefetchJob?.cancel()
            currentPrefetchJob = scope.launch {
                if (delayMs > 0L) delay(delayMs)
                if (currentTargetKey != key) return@launch
                ensureStarted(entry, query)
            }
        }
    }

    /**
     * Background queue window: current plus BOTH adjacent entries (Previous and Next). Each
     * neighbour has its own debounce slot, so warming one direction never cancels the other.
     */
    fun prefetchQueueWindow(current: Query?, previous: Query?, next: Query?) {
        prefetchCurrent(current)
        enqueueNeighbor(previous, NEIGHBOR_SLOT_PREVIOUS, UPCOMING_DEBOUNCE_MS)
        enqueueNeighbor(next, NEIGHBOR_SLOT_NEXT, UPCOMING_DEBOUNCE_MS)
    }

    /**
     * Player-open window: accelerate the current track and both neighbours. The short debounce
     * still coalesces rapid skip bursts while ensuring a swipe preview / Next / Previous is
     * already warm when the user first sees Now Playing.
     */
    fun prefetchPlayerWindow(current: Query?, previous: Query?, next: Query?) {
        prefetchCurrent(current)
        enqueueNeighbor(previous, NEIGHBOR_SLOT_PREVIOUS, NEIGHBOR_DEBOUNCE_MS)
        enqueueNeighbor(next, NEIGHBOR_SLOT_NEXT, NEIGHBOR_DEBOUNCE_MS)
    }

    /** Backwards-compatible alias for warming only the upcoming (Next) entry. */
    fun prefetchUpcoming(query: Query?) {
        enqueueNeighbor(query, NEIGHBOR_SLOT_NEXT, UPCOMING_DEBOUNCE_MS)
    }

    private fun enqueueNeighbor(query: Query?, slot: Int, delayMs: Long) {
        synchronized(lock) {
            val previousKey = neighborTargetKeys[slot]
            if (query == null) {
                neighborTargetKeys[slot] = null
                neighborPrefetchJobs[slot]?.cancel()
                neighborPrefetchJobs[slot] = null
                previousKey?.let { cancelEntryIfNotTargetLocked(it) }
                return
            }
            val key = query.cacheKey()
            val entry = entryFor(query)
            if (previousKey != null && previousKey != key) {
                cancelEntryIfNotTargetLocked(previousKey, protectedKey = key)
            }
            if (isSettled(entry)) {
                if (neighborTargetKeys[slot] == key) {
                    neighborPrefetchJobs[slot]?.cancel()
                    neighborPrefetchJobs[slot] = null
                }
                neighborTargetKeys[slot] = key
                return
            }
            if (neighborTargetKeys[slot] == key && neighborPrefetchJobs[slot]?.isActive == true) return
            neighborTargetKeys[slot] = key
            neighborPrefetchJobs[slot]?.cancel()
            neighborPrefetchJobs[slot] = scope.launch {
                if (delayMs > 0L) delay(delayMs)
                if (neighborTargetKeys[slot] == key) ensureStarted(entry, query)
            }
        }
    }

    /** Adjacent carousel previews: short debounce so a drag shows real covers without API bursts. */
    suspend fun prefetchNeighbor(query: Query?) {
        if (query == null) return
        val entry = synchronized(lock) { entryFor(query) }
        if (isSettled(entry)) return
        delay(NEIGHBOR_DEBOUNCE_MS)
        ensureStarted(entry, query)
    }

    private fun isSettled(entry: Entry): Boolean {
        val state = entry.flow.value
        if (state is State.Ready) return true
        if (entry.job?.isActive == true) return true
        if (state is State.Unavailable && clock() - entry.completedAtMs < UNAVAILABLE_RETRY_MS) return true
        return false
    }

    private fun entryFor(query: Query): Entry {
        val key = query.cacheKey()
        return entries.getOrPut(key) {
            Entry(readyByKey[key] ?: State.Loading)
        }
    }

    private fun ensurePersistedLoadedLocked() {
        if (persistedLoaded) return
        persistedLoaded = true
        try {
            prefs.all.forEach { (k, value) ->
                val url = value as? String ?: return@forEach
                if (url.isBlank()) return@forEach
                when {
                    k.startsWith(TRACK_PREFIX) -> persistedTrackCovers[k.removePrefix(TRACK_PREFIX)] = url
                    k.startsWith(ALBUM_PREFIX) -> persistedAlbumCovers[k.removePrefix(ALBUM_PREFIX)] = url
                }
            }
        } catch (_: Exception) {
            // A damaged/corrupt preference entry just disables reuse; live lookup still runs.
        }
    }

    private fun persistedCoverForLocked(trackKey: String, albumKey: String?): String? {
        ensurePersistedLoadedLocked()
        return persistedTrackCovers[trackKey] ?: albumKey?.let { persistedAlbumCovers[it] }
    }

    private fun rememberReady(
        trackKey: String,
        query: Query,
        ready: State.Ready,
        persist: Boolean = true,
    ): State.Ready {
        synchronized(lock) {
            readyByKey.remove(trackKey)
            readyByKey[trackKey] = ready
            if (persist && ready.source != Source.LOCAL &&
                ready.source != Source.RAW_FALLBACK && ready.url.startsWith("http", ignoreCase = true)
            ) {
                ensurePersistedLoadedLocked()
                val editor = prefs.edit()
                putPersistedLocked(
                    map = persistedTrackCovers,
                    key = trackKey,
                    url = ready.url,
                    prefix = TRACK_PREFIX,
                    maxEntries = MAX_PERSISTED_TRACKS,
                    editor = editor,
                )
                if (ready.source == Source.CATALOG_PROVIDER || ready.source == Source.VERIFIED_CATALOG) {
                    query.albumCacheKey()?.let { albumKey ->
                        putPersistedLocked(
                            map = persistedAlbumCovers,
                            key = albumKey,
                            url = ready.url,
                            prefix = ALBUM_PREFIX,
                            maxEntries = MAX_PERSISTED_ALBUMS,
                            editor = editor,
                        )
                    }
                }
                runCatching { editor.apply() }
            }
        }
        return ready
    }

    private fun putPersistedLocked(
        map: LinkedHashMap<String, String>,
        key: String,
        url: String,
        prefix: String,
        maxEntries: Int,
        editor: android.content.SharedPreferences.Editor,
    ) {
        map.remove(key)
        map[key] = url
        editor.putString(prefix + key, url)
        while (map.size > maxEntries) {
            val oldest = map.keys.firstOrNull() ?: break
            map.remove(oldest)
            editor.remove(prefix + oldest)
        }
    }

    private fun forgetPersistedCoverLocked(trackKey: String, albumKey: String?, url: String) {
        ensurePersistedLoadedLocked()
        var changed = false
        val editor = prefs.edit()
        if (persistedTrackCovers[trackKey] == url) {
            persistedTrackCovers.remove(trackKey)
            editor.remove(TRACK_PREFIX + trackKey)
            changed = true
        }
        if (albumKey != null && persistedAlbumCovers[albumKey] == url) {
            persistedAlbumCovers.remove(albumKey)
            editor.remove(ALBUM_PREFIX + albumKey)
            changed = true
        }
        if (changed) runCatching { editor.apply() }
    }

    private fun ensureStarted(entry: Entry, query: Query) {
        synchronized(lock) {
            if (isSettled(entry)) return
            entry.flow.value = State.Loading
            val entryKey = query.cacheKey()
            entry.job = scope.launch {
                val result = try {
                    resolve(query) { provisional ->
                        synchronized(lock) {
                            // Publish the current track's own artwork immediately while stricter
                            // validation/catalog lookup is still running (never wait on a network
                            // round trip before the first cover paints).
                            if (entries[entryKey] === entry && entry.flow.value is State.Loading) {
                                entry.flow.value = provisional
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    State.Unavailable
                }
                synchronized(lock) {
                    val stillCurrent = entries[entryKey] === entry
                    if (stillCurrent) {
                        entry.flow.value = result
                        entry.completedAtMs = clock()
                    }
                    entry.job = null
                }
            }
        }
    }

    private fun isDisplayableArtworkUrl(raw: String): Boolean {
        val value = raw.trim()
        if (value.isEmpty()) return false
        return value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("content://", ignoreCase = true) ||
            value.startsWith("file://", ignoreCase = true) ||
            value.startsWith("/")
    }

    private suspend fun resolve(
        query: Query,
        onProvisional: (State.Ready) -> Unit,
    ): State {
        val trackKey = query.cacheKey()
        synchronized(lock) { readyByKey[trackKey] }?.let { return it }

        val raw = query.rawArtworkUri?.trim().orEmpty()
        val rawKind = AlbumArtworkPolicy.classifyUrl(raw)
        val albumKey = query.albumCacheKey()
        val persistedUrl = synchronized(lock) { persistedCoverForLocked(trackKey, albumKey) }

        // Immediate, track-owned artwork: the raw provider image/persisted cover for THIS track
        // paints right away; validated square/catalog sources replace it only after validation.
        val provisional: State.Ready? = when {
            rawKind == AlbumArtworkPolicy.UrlKind.LOCAL && isDisplayableArtworkUrl(raw) ->
                State.Ready(raw, Source.LOCAL)
            rawKind == AlbumArtworkPolicy.UrlKind.CATALOG_COVER && isDisplayableArtworkUrl(raw) ->
                State.Ready(raw, Source.CATALOG_PROVIDER)
            !persistedUrl.isNullOrBlank() && persistedUrl != raw && isDisplayableArtworkUrl(persistedUrl) ->
                State.Ready(persistedUrl, sourceForPersistedUrl(persistedUrl))
            AlbumArtworkPolicy.providerSquareFallbackAllowed(query, raw) && isDisplayableArtworkUrl(raw) ->
                State.Ready(raw, Source.PROVIDER_SQUARE)
            isDisplayableArtworkUrl(raw) -> State.Ready(raw, Source.RAW_FALLBACK)
            else -> null
        }
        if (provisional != null) {
            coroutineContext.ensureActive()
            onProvisional(provisional)
        }

        // Warm the raw cover into the shared Coil/ArtworkRepository cache even when it is not a
        // trusted square album cover (video/provider thumbnails). Neighbour prefetch therefore
        // downloads/decodes the next track's artwork BEFORE the user skips, so the first frame of
        // the new track can paint immediately instead of waiting on a network round trip.
        val rawWillBeValidated = rawKind == AlbumArtworkPolicy.UrlKind.LOCAL ||
            rawKind == AlbumArtworkPolicy.UrlKind.CATALOG_COVER ||
            AlbumArtworkPolicy.providerSquareFallbackAllowed(query, raw)
        if (!rawWillBeValidated && isDisplayableArtworkUrl(raw)) {
            coroutineContext.ensureActive()
            artworkRepository.loadCandidateBitmap(raw, ArtworkRepository.BASE_TIER_PX)
        }

        // 1. Local downloaded / MediaStore / embedded artwork always wins and works offline.
        if (rawKind == AlbumArtworkPolicy.UrlKind.LOCAL) {
            if (validateSquareCandidate(raw) != null) {
                return rememberReady(trackKey, query, State.Ready(raw, Source.LOCAL))
            }
        }

        // 2. Already a trusted catalog CDN cover supplied by the track's metadata provider.
        if (rawKind == AlbumArtworkPolicy.UrlKind.CATALOG_COVER) {
            if (validateSquareCandidate(raw) != null) {
                return rememberReady(trackKey, query, State.Ready(raw, Source.CATALOG_PROVIDER))
            }
        }

        // 2b. Reuse a previously validated cover for this track/album. This avoids the catalog
        // lookup round-trip entirely on replay/relaunch and makes same-album neighbour tracks
        // resolve from one warm image cache entry.
        if (!persistedUrl.isNullOrBlank() && persistedUrl != raw) {
            if (validateSquareCandidate(persistedUrl) != null) {
                val source = sourceForPersistedUrl(persistedUrl)
                return rememberReady(trackKey, query, State.Ready(persistedUrl, source), persist = false)
            }
            synchronized(lock) { forgetPersistedCoverLocked(trackKey, albumKey, persistedUrl) }
        }

        // 3. YouTube Music catalog square crop (only for non-video song/track rows).
        if (AlbumArtworkPolicy.providerSquareFallbackAllowed(query, raw)) {
            if (validateSquareCandidate(raw) != null) {
                return rememberReady(trackKey, query, State.Ready(raw, Source.PROVIDER_SQUARE))
            }
        }

        // 4. Strict Apple Music / iTunes catalog lookup, then decode/validate the real cover.
        val catalogUrl = findVerifiedCatalogCover(query)
        if (!catalogUrl.isNullOrBlank() && validateSquareCandidate(catalogUrl) != null) {
            return rememberReady(trackKey, query, State.Ready(catalogUrl, Source.VERIFIED_CATALOG))
        }

        // 5. Never regress to a placeholder/previous track when this track actually has its own
        // artwork URL. The raw fallback is memory-only (not persisted as an album cover).
        if (isDisplayableArtworkUrl(raw)) {
            val fallbackSource = when (rawKind) {
                AlbumArtworkPolicy.UrlKind.LOCAL -> Source.LOCAL
                AlbumArtworkPolicy.UrlKind.CATALOG_COVER -> Source.CATALOG_PROVIDER
                else -> Source.RAW_FALLBACK
            }
            return rememberReady(
                trackKey = trackKey,
                query = query,
                ready = State.Ready(raw, fallbackSource),
                persist = false,
            )
        }
        return State.Unavailable
    }

    private fun sourceForPersistedUrl(url: String): Source = when (AlbumArtworkPolicy.classifyUrl(url)) {
        AlbumArtworkPolicy.UrlKind.LOCAL -> Source.LOCAL
        AlbumArtworkPolicy.UrlKind.CATALOG_COVER -> Source.CATALOG_PROVIDER
        AlbumArtworkPolicy.UrlKind.PROVIDER_SQUARE -> Source.PROVIDER_SQUARE
        else -> Source.VERIFIED_CATALOG
    }

    private suspend fun findVerifiedCatalogCover(query: Query): String? {
        val title = query.title.trim()
        val artist = query.artist.trim()
        if (title.isBlank() || artist.isBlank()) return null
        val durationSec = query.durationMs.takeIf { it > 0L }?.let { (it / 1000L).toInt() }
        val isrc = query.isrc?.trim()?.takeIf { it.isNotBlank() }
        val meta = try {
            catalogSemaphore.withPermit {
                ArtworkUtils.fetchVerifiedCatalogMetadata(
                    title = title,
                    artist = artist,
                    albumHint = query.album.trim(),
                    durationSec = durationSec,
                    isrc = isrc,
                    allowEditionVariants = true,
                    maxSearchQueries = 2,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val art = meta?.artworkUrl?.trim().orEmpty()
        return art.takeIf {
            it.isNotBlank() && AlbumArtworkPolicy.classifyUrl(it) == AlbumArtworkPolicy.UrlKind.CATALOG_COVER
        }
    }

    /**
     * Loads the candidate at the shared base tier, verifies real decoded pixel dimensions /
     * aspect, and seeds the decoded bitmap into [ArtworkRepository] under its canonical
     * [ArtworkKey]. The player then draws that exact bitmap immediately (no second base-tier
     * Coil request or placeholder frame) and only upgrades to the player tier in the background.
     *
     * The load goes through ArtworkRepository's coalesced Coil path, so validation, mini-player
     * and neighbour prefetch for the same canonical image share one in-flight fetch/decode.
     */
    private suspend fun validateSquareCandidate(
        candidateUrl: String,
    ): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        val key = ArtworkKey.parse(candidateUrl) ?: return@withContext null
        val bitmap = artworkRepository.loadCandidateBitmap(
            candidateUrl = candidateUrl,
            sidePx = ArtworkRepository.BASE_TIER_PX,
        ) ?: return@withContext null
        if (bitmap.isRecycled ||
            !AlbumArtworkPolicy.isValidSquareAlbumCover(bitmap.width, bitmap.height)
        ) {
            return@withContext null
        }
        artworkRepository.seedValidated(key, bitmap)
        bitmap
    }

    private fun clock(): Long = android.os.SystemClock.elapsedRealtime()

    companion object {
        /** Rapid skip bursts within this window wait for the last target instead of resolving every tap. */
        const val RAPID_SWITCH_WINDOW_MS = 180L
        const val NEIGHBOR_DEBOUNCE_MS = 150L
        const val UPCOMING_DEBOUNCE_MS = 220L
        const val UNAVAILABLE_RETRY_MS = 20_000L
        private const val NEIGHBOR_SLOT_PREVIOUS = 0
        private const val NEIGHBOR_SLOT_NEXT = 1
        private const val NEIGHBOR_SLOT_COUNT = 2
        private const val MAX_ENTRIES = 96
        private const val MAX_READY_ENTRIES = 256
        private const val MAX_PERSISTED_TRACKS = 200
        private const val MAX_PERSISTED_ALBUMS = 80
        private const val PREFS_NAME = "nocturne_album_covers"
        private const val TRACK_PREFIX = "t|"
        private const val ALBUM_PREFIX = "a|"
    }
}

private fun android.os.Bundle?.extraString(key: String): String? =
    try {
        this?.getString(key)?.trim()?.takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

private fun android.net.Uri?.queryValue(key: String): String? =
    try {
        this?.getQueryParameter(key)?.trim()?.takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

/**
 * Builds the track-bound album cover query from a MediaItem plus the authoritative now-playing
 * fields. Used for the live cover and for each queued carousel neighbour so every card resolves
 * its own identity and can never display another track's artwork after a rapid skip.
 */
internal fun albumArtworkQueryFor(
    item: MediaItem?,
    titleOverride: String? = null,
    artistOverride: String? = null,
    artworkUriOverride: String? = null,
    durationMsOverride: Long = 0L,
): AlbumArtworkRepository.Query {
    val metadata = item?.mediaMetadata
    val extras = metadata?.extras
    val uri = item?.localConfiguration?.uri
    val title = titleOverride?.trim()?.takeIf { it.isNotEmpty() }
        ?: metadata?.title?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: ""
    val artist = artistOverride?.trim()?.takeIf { it.isNotEmpty() }
        ?: metadata?.artist?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: ""
    val album = metadata?.albumTitle?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?: extras.extraString("albumName")
        ?: uri.queryValue("l")
        ?: ""
    val rawArtwork = artworkUriOverride?.trim()?.takeIf { it.isNotEmpty() }
        ?: metadata?.originalArtworkUriString()?.trim()?.takeIf { it.isNotEmpty() }
    val metadataDuration = metadata?.durationMs?.takeIf { it > 0L } ?: 0L
    val uriDuration = uri.queryValue("d")?.toLongOrNull()?.takeIf { it > 0L }?.times(1000L) ?: 0L
    val durationMs = durationMsOverride.takeIf { it > 0L }
        ?: metadataDuration.takeIf { it > 0L }
        ?: uriDuration
    val type = extras.extraString("type")
        ?: if (uri.queryValue("m") == "1") "video" else null
    val albumId = extras.extraString("albumId") ?: uri.queryValue("albumId")
    val isrc = extras.extraString("isrc") ?: uri.queryValue("isrc")
    return AlbumArtworkRepository.Query(
        trackId = item?.mediaId?.trim()?.takeIf { it.isNotEmpty() },
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        isrc = isrc,
        itemType = type,
        albumId = albumId,
        rawArtworkUri = rawArtwork,
    )
}

/**
 * Queue indices of the immediate Previous/Next entries for [currentIndex] in a queue of
 * [queueSize]. Wrapping matches the carousel/player navigation: wrap only with repeat-all.
 */
internal fun albumArtworkNeighborIndices(
    currentIndex: Int,
    queueSize: Int,
    repeatAll: Boolean,
): Pair<Int?, Int?> {
    if (queueSize <= 0 || currentIndex !in 0 until queueSize) return null to null
    val previous = when {
        currentIndex > 0 -> currentIndex - 1
        repeatAll && queueSize > 1 -> queueSize - 1
        else -> null
    }
    val next = when {
        currentIndex < queueSize - 1 -> currentIndex + 1
        repeatAll && queueSize > 1 -> 0
        else -> null
    }
    return previous to next
}
