package com.nocturne.music.core.artwork

import android.content.Context
import android.util.LruCache
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Scale
import coil.size.Size
import com.nocturne.music.core.data.repository.DownloadRepository
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.utils.CropLetterboxTransformation
import com.nocturne.music.core.utils.NocturneLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.coroutines.coroutineContext

/**
 * Deterministic state of one logical artwork ([ArtworkKey]). Every UI surface observes this
 * through [ArtworkRepository.stateOf]; there are no per-screen artwork fetches anymore.
 */
sealed interface ArtworkState {

    /** No artwork known for this key (blank/failed parse). UI shows the intentional placeholder. */
    data object Unavailable : ArtworkState

    /** A usable artwork bitmap is ready. All tiers resolve to this same image content. */
    data class Available(val bitmap: android.graphics.Bitmap) : ArtworkState

    /**
     * Base bitmap is displayed; a higher-quality representation of the SAME artwork identity is
     * being fetched/decoded in the background. UI keeps showing [base] untouched.
     */
    data class Enhancing(val base: android.graphics.Bitmap) : ArtworkState

    /**
     * The high-quality decode of the SAME artwork identity finished. UI swaps the bitmap with
     * NO transition — same composition, only sharper.
     */
    data class HighResolutionReady(val bitmap: android.graphics.Bitmap) : ArtworkState

    /**
     * Enhancement failed or was superseded. The last good bitmap is retained — never blank the
     * artwork because an upgrade request failed.
     */
    data class Failed(val retained: android.graphics.Bitmap?) : ArtworkState
}

/**
 * The single authoritative artwork pipeline for the whole app.
 *
 * Contract:
 *  - One [ArtworkState] per [ArtworkKey]; Home/Search/Mini/Full/Queue/Notification all read the
 *    same flow, so they can never disagree about what the artwork is.
 *  - Progressive enhancement is same-identity only: the hi-res request is built from the key's
 *    own tier URL, so whatever arrives is by construction the same image, just larger. If the
 *    decode fails, the previous state is retained untouched.
 *  - Rapid track switching is generation-token safe: each [request] call captures a generation;
 *    a late-arriving load may only commit if its generation is still current AND the caller's
 *    captured bitmap is not newer than what is already displayed.
 *  - Decoding happens off the main thread via Coil (its own dispatcher); commit happens on the
 *    repository scope so flows emit off the UI thread and Compose just recomposes once.
 */
@Singleton
class ArtworkRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val states = HashMap<String, MutableStateFlow<ArtworkState>>()
    private val inflight = HashMap<String, Job>()
    private val generations = HashMap<String, Long>()
    private val studioUpgradedKeys = HashSet<String>()
    private val mutex = Mutex()

    /** Fallback dimension when the caller does not supply a target size. */
    private val defaultTargetPx: Int =
        max(
            context.resources.displayMetrics.widthPixels,
            context.resources.displayMetrics.heightPixels
        ).coerceAtMost(2048)

    /** KB-bounded bitmap-level dedup so high-res 4K covers cannot spike JVM heap. */
    private val bitmapPool = object : LruCache<String, android.graphics.Bitmap>(
        com.nocturne.music.ImageCacheBudget.artworkBitmapPoolKb(Runtime.getRuntime().maxMemory())
    ) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    /** Coalesces identical in-flight Coil fetch/decode work across validation, mini and player. */
    private class SharedLoad {
        lateinit var deferred: Deferred<android.graphics.Bitmap?>
        val waiters = AtomicInteger(0)
    }

    private val inFlightLoads = ConcurrentHashMap<String, SharedLoad>()

    fun trimMemory(aggressive: Boolean) {
        if (aggressive) {
            bitmapPool.evictAll()
            synchronized(states) {
                states.entries.removeIf { (k, flow) ->
                    inflight[k]?.isActive != true && flow.subscriptionCount.value == 0
                }
                studioUpgradedKeys.retainAll(states.keys)
            }
        } else {
            bitmapPool.trimToSize(bitmapPool.maxSize() / 2)
        }
    }

    private fun flowFor(key: ArtworkKey): MutableStateFlow<ArtworkState> = synchronized(states) {
        states.getOrPut(key.value) { MutableStateFlow(ArtworkState.Unavailable) }
    }

    /** Observe the authoritative state for a key. */
    fun stateOf(key: ArtworkKey?): StateFlow<ArtworkState> =
        if (key == null) MutableStateFlow(ArtworkState.Unavailable).asStateFlow() else flowFor(key).asStateFlow()

    /**
     * Returns the best currently-known bitmap for [key] without triggering any work, so callers
     * (Mini Player, crossfade snapshots) can grab the exact pixels already on screen.
     */
    fun currentBitmap(key: ArtworkKey?): android.graphics.Bitmap? {
        if (key == null) return null
        return when (val s = flowFor(key).value) {
            is ArtworkState.Available -> s.bitmap
            is ArtworkState.Enhancing -> s.base
            is ArtworkState.HighResolutionReady -> s.bitmap
            is ArtworkState.Failed -> s.retained
            ArtworkState.Unavailable -> null
        }
    }

    /**
     * Publishes a bitmap that has ALREADY passed [AlbumArtworkPolicy] square validation under
     * its canonical [ArtworkKey]. The player draws this exact decode immediately instead of
     * issuing a second base-tier Coil request; the later player-tier request upgrades it
     * silently in the background. Never downgrades a larger already-published bitmap.
     */
    internal fun seedValidated(key: ArtworkKey?, bitmap: android.graphics.Bitmap?) {
        if (key == null || bitmap == null || bitmap.isRecycled) return
        cacheBitmapInPool(key.value, bitmap)
        synchronized(states) {
            val flow = states.getOrPut(key.value) { MutableStateFlow(ArtworkState.Unavailable) }
            flow.value = when (val current = flow.value) {
                is ArtworkState.HighResolutionReady ->
                    if (current.bitmap.isRecycled || bitmap.width > current.bitmap.width) {
                        ArtworkState.Available(bitmap)
                    } else current
                is ArtworkState.Enhancing ->
                    if (current.base.isRecycled || bitmap.width > current.base.width) {
                        ArtworkState.Enhancing(bitmap)
                    } else current
                is ArtworkState.Available ->
                    if (current.bitmap.isRecycled || bitmap.width > current.bitmap.width) {
                        ArtworkState.Available(bitmap)
                    } else current
                is ArtworkState.Failed -> {
                    val retained = current.retained
                    if (retained == null || retained.isRecycled || bitmap.width >= retained.width) {
                        ArtworkState.Available(bitmap)
                    } else current
                }
                ArtworkState.Unavailable -> ArtworkState.Available(bitmap)
            }
        }
    }

    /**
     * Ensures [key] resolves to a displayable bitmap as fast as possible and, once displayed,
     * silently upgrades it to the [targetPx]-tier decode of the same identity.
     *
     * Progressive sequence implemented here:
     *  EXISTING ARTWORK → DISPLAY IMMEDIATELY → BACKGROUND HIGH-RES → DECODE OFF-UI-THREAD →
     *  ATOMIC/SILENT REPLACEMENT → (Coil memory/disk caches retain both tiers).
     */
    fun request(key: ArtworkKey?, targetPx: Int = defaultTargetPx) {
        if (key == null) return
        val alreadyHave = currentBitmap(key)
        val isStudioUpgraded = synchronized(states) { studioUpgradedKeys.contains(key.value) }
        if (alreadyHave != null && (isStudioUpgraded || alreadyHave.width >= targetPx)) return // good enough, done

        // Claim the generation synchronously in call order. Assigning it inside the coroutine
        // allowed an older call to be scheduled last and overwrite a newer request's state.
        val gen = synchronized(generations) {
            val next = (generations[key.value] ?: 0L) + 1L
            generations[key.value] = next
            next
        }
        // Cancel the previous producer for this key; commitIfCurrent also rejects any late result.
        synchronized(states) { inflight.remove(key.value)?.cancel() }

        val job = scope.launch {
            // Tier 1: something displayable, immediately.
            if (alreadyHave == null) {
                val base = loadBitmapWithRetry(key, BASE_TIER_PX) ?: run {
                    commitIfCurrent(key, gen) { current ->
                        // A validated seed / upgrade may have won while the base load failed.
                        current
                    }
                    return@launch
                }
                commitIfCurrent(key, gen) { current -> mergeBaseState(current, base) }
            }
            // Tier 2: same-identity enhancement toward the requested size.
            if (targetPx > BASE_TIER_PX) {
                commitIfCurrent(key, gen) { s ->
                    when (s) {
                        is ArtworkState.Available -> ArtworkState.Enhancing(s.bitmap)
                        is ArtworkState.Enhancing -> s
                        is ArtworkState.HighResolutionReady -> s
                        is ArtworkState.Failed -> ArtworkState.Enhancing(s.retained ?: return@commitIfCurrent s)
                        ArtworkState.Unavailable -> s
                    }
                }
                val hi = loadBitmapWithRetry(key, targetPx)
                if (hi == null) {
                    // Enhancement failed: retain whatever is on screen. Never blank, never flash.
                    commitIfCurrent(key, gen) { s ->
                        when (s) {
                            is ArtworkState.Enhancing -> ArtworkState.Failed(s.base)
                            is ArtworkState.Available -> s
                            else -> s
                        }
                    }
                } else {
                    commitIfCurrent(key, gen) { s ->
                        val previous = when (s) {
                            is ArtworkState.Enhancing -> s.base
                            is ArtworkState.Available -> s.bitmap
                            is ArtworkState.Failed -> s.retained
                            else -> null
                        }
                        // Same-identity guard: only replace if we are not somehow degrading.
                        if (previous != null && previous.width > hi.width && previous.height > hi.height) {
                            s
                        } else {
                            bitmapPool.put(key.value, hi)
                            ArtworkState.HighResolutionReady(hi)
                        }
                    }
                }
            }
        }
        synchronized(states) {
            if (synchronized(generations) { generations[key.value] } == gen) {
                inflight[key.value] = job
            } else {
                job.cancel()
            }
        }
    }

    private fun mergeBaseState(current: ArtworkState, base: android.graphics.Bitmap): ArtworkState {
        fun existingWidth(): Int = when (current) {
            is ArtworkState.Available -> current.bitmap.width
            is ArtworkState.Enhancing -> current.base.width
            is ArtworkState.HighResolutionReady -> current.bitmap.width
            is ArtworkState.Failed -> current.retained?.width ?: 0
            ArtworkState.Unavailable -> 0
        }
        if (current !is ArtworkState.Unavailable && existingWidth() >= base.width) return current
        return when (current) {
            is ArtworkState.Enhancing -> ArtworkState.Enhancing(base)
            is ArtworkState.Failed -> ArtworkState.Failed(base)
            else -> ArtworkState.Available(base)
        }
    }

    /**
     * Explicit re-check used when a track's artwork URL changed shape but maps to the same key
     * (e.g. provider started serving a larger size). No-op when already enhanced.
     */
    fun refresh(key: ArtworkKey?, targetPx: Int = defaultTargetPx) {
        if (key == null) return
        request(key, targetPx)
    }

    /**
     * Upgrades [targetKey] in the background strictly using [targetKey]'s OWN 4K / max-resolution
     * URL (`playerUrl()`, falling back to `tierUrl(targetPx)` if absent) so the displayed artwork
     * always stays the exact same cover image — never swapped with another song's image.
     */
    fun upgradeTo4kSameIdentity(
        targetKey: ArtworkKey?,
        targetPx: Int = MAX_TIER_PX
    ) {
        if (targetKey == null) return
        val alreadyUpgraded = synchronized(states) { studioUpgradedKeys.contains(targetKey.value) }
        val existingBmp = currentBitmap(targetKey)
        if (alreadyUpgraded && existingBmp != null) return
        scope.launch {
            val primaryUrl = targetKey.playerUrl()
            val fallbackUrl = targetKey.tierUrl(targetPx)
            val hi = loadDirectUrlBitmap(primaryUrl, targetPx)
                ?: fallbackUrl.takeIf { it != primaryUrl }?.let { loadDirectUrlBitmap(it, targetPx) }
                ?: return@launch
            mutex.withLock {
                val prev = currentBitmap(targetKey)
                if (prev != null && prev.width > hi.width && prev.height > hi.height) {
                    return@withLock
                }
                val nextGen = (synchronized(generations) { generations[targetKey.value] } ?: 0L) + 1L
                synchronized(generations) { generations[targetKey.value] = nextGen }
                synchronized(states) { studioUpgradedKeys.add(targetKey.value) }
                cacheBitmapInPool(targetKey.value, hi)
                val flow = synchronized(states) {
                    states.getOrPut(targetKey.value) { MutableStateFlow(ArtworkState.Unavailable) }
                }
                flow.value = ArtworkState.HighResolutionReady(hi)
            }
        }
    }

    /**
     * Upgrades [targetKey] in the background with a higher-resolution decode of the SAME artwork
     * identity. Mismatched foreign URLs are rejected and routed through [upgradeTo4kSameIdentity]
     * so one track can never overwrite another track's artwork.
     */
    fun upgradeWithStudioUrl(
        targetKey: ArtworkKey?,
        studioUrl: String?,
        targetPx: Int = MAX_TIER_PX
    ) {
        if (targetKey == null) return
        val studioKey = ArtworkKey.parse(studioUrl)
        if (studioKey == null || studioKey == targetKey) {
            upgradeTo4kSameIdentity(targetKey, targetPx)
            return
        }
        // Foreign image URL rejected cleanly; upgrade the track's own key to 4K instead.
        upgradeTo4kSameIdentity(targetKey, targetPx)
    }

    /** Cancels any in-flight enhancement for a key (e.g. its track left the queue entirely). */
    fun cancel(key: ArtworkKey?) {
        if (key == null) return
        synchronized(generations) {
            generations[key.value] = (generations[key.value] ?: 0L) + 1L
        }
        synchronized(states) { inflight.remove(key.value)?.cancel() }
    }

    // ── internals ────────────────────────────────────────────────────────────────────

    /**
     * Commits [transform] of the current state only if no newer generation has claimed the key.
     * This is the cancellation-safe identity gate: a Track A response that arrives after the user
     * moved to Track B (and possibly back) cannot overwrite newer state.
     */
    private suspend fun commitIfCurrent(
        key: ArtworkKey,
        gen: Long,
        transform: (ArtworkState) -> ArtworkState
    ) {
        mutex.withLock {
            val currentGen = synchronized(generations) { generations[key.value] } ?: 0L
            if (gen != currentGen) return // stale request — drop silently
            val flow = synchronized(states) { states.getOrPut(key.value) { MutableStateFlow(ArtworkState.Unavailable) } }
            flow.value = transform(flow.value)
        }
    }

    private suspend fun loadDirectUrlBitmap(targetUrl: String, maxSidePx: Int): android.graphics.Bitmap? =
        withContext(Dispatchers.IO) {
            if (!targetUrl.startsWith("http", ignoreCase = true)) return@withContext null
            try {
                val request = ImageRequest.Builder(context)
                    .data(targetUrl)
                    .size(Size(maxSidePx, maxSidePx))
                    .scale(Scale.FIT)
                    .allowHardware(false)
                    .crossfade(false)
                    .build()
                val result = context.imageLoader.execute(request)
                if (result is coil.request.SuccessResult) {
                    (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                } else null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Loads and decodes the key's tier URL at [sidePx] via the shared Coil image loader.
     * Runs on Coil's IO dispatcher; hardware bitmaps are disabled because the same bitmap may be
     * consumed by the Media3 notification loader and palette extractors (software-safe).
     * Identical concurrent loads are coalesced so validation/display never fetch twice.
     * Never throws: failures return null and the caller retains previous state.
     */
    private suspend fun loadBitmap(key: ArtworkKey, sidePx: Int): android.graphics.Bitmap? =
        withContext(Dispatchers.IO) {
            val pooled = bitmapPool.get(key.value)
            if (pooled != null && !pooled.isRecycled && pooled.width >= sidePx) {
                return@withContext pooled
            }
            val targetUrl = key.tierUrl(sidePx)
            coalescedLoad(key.value, targetUrl, sidePx)?.also { bitmap ->
                cacheBitmapInPool(key.value, bitmap)
            }
        }

    /**
     * Bounded retry for transient network/decode failures. A missing cover stays on its previous
     * state; a temporary failure retries once after a short delay before settling.
     */
    private suspend fun loadBitmapWithRetry(
        key: ArtworkKey,
        sidePx: Int,
        attempts: Int = 2,
    ): android.graphics.Bitmap? {
        var last: android.graphics.Bitmap? = loadBitmap(key, sidePx)
        if (last != null) return last
        repeat(attempts.coerceAtLeast(1) - 1) { index ->
            coroutineContext.ensureActive()
            delay(220L * (index + 1))
            coroutineContext.ensureActive()
            last = loadBitmap(key, sidePx)
            if (last != null) return last
        }
        return null
    }

    /**
     * Shared widget source loader. Uses the same Coil singleton, disk cache, in-flight dedupe and
     * bitmap pool as the rest of the app, returning SANITIZED (letterbox-stripped) software art at
     * [targetSizePx]. Widget rendering never downloads/decodes artwork through a second path.
     */
    suspend fun loadWidgetArtworkSource(
        rawUri: String,
        targetSizePx: Int = 640,
    ): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) return@withContext null
        val key = ArtworkKey.parse(trimmed)
        val canonical = key?.value ?: trimmed
        val size = targetSizePx.coerceIn(64, 1024)
        val cacheKey = "widget-src|$canonical|$size"
        val cached = bitmapPool.get(cacheKey)
        if (cached != null && !cached.isRecycled) return@withContext cached

        val ultraUrl = ArtworkUtils.getUltraArtworkUrl(trimmed) ?: trimmed
        val raw = coalescedLoad(cacheKey, ultraUrl, size) ?: run {
            // Fallback when the ultra tier is unavailable; Coil/DownloadRepository handles local.
            val fallbackUrl = key?.tierUrl(size) ?: trimmed
            if (fallbackUrl == ultraUrl) return@withContext null
            coalescedLoad(cacheKey, fallbackUrl, size)
        } ?: return@withContext null
        coroutineContext.ensureActive()
        val sanitized = runCatching {
            CropLetterboxTransformation().transform(raw, Size.ORIGINAL)
        }.getOrDefault(raw)
        val result = if (sanitized === raw) {
            raw.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
        } else {
            sanitized.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
        }
        bitmapPool.put(cacheKey, result)
        result
    }

    /**
     * Shared validation loader: decodes a candidate at [sidePx] through the SAME coalesced
     * Coil path as [loadBitmap], but leaves publishing into the bitmap pool to the caller
     * after the square/aspect guard passes ([seedValidated]).
     */
    internal suspend fun loadCandidateBitmap(
        candidateUrl: String,
        sidePx: Int = BASE_TIER_PX,
    ): android.graphics.Bitmap? {
        val trimmed = candidateUrl.trim()
        if (trimmed.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            val key = ArtworkKey.parse(trimmed)
            val poolKey = key?.value ?: trimmed
            val pooled = bitmapPool.get(poolKey)
            if (pooled != null && !pooled.isRecycled &&
                maxOf(pooled.width, pooled.height) >= sidePx
            ) {
                return@withContext pooled
            }
            val targetUrl = key?.tierUrl(sidePx) ?: trimmed
            coalescedLoad(poolKey, targetUrl, sidePx)
        }
    }

    private suspend fun coalescedLoad(
        poolKey: String,
        targetUrl: String,
        sidePx: Int,
    ): android.graphics.Bitmap? {
        val requestKey = "$poolKey|$sidePx|$targetUrl"
        val shared = inFlightLoads.computeIfAbsent(requestKey) { key ->
            SharedLoad().apply {
                deferred = scope.async(Dispatchers.IO) {
                    try {
                        loadBitmapUncached(poolKey, targetUrl, sidePx)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        NocturneLog.w(TAG, "Artwork load failed (${e.javaClass.simpleName})")
                        null
                    }
                }.also { created ->
                    created.invokeOnCompletion { inFlightLoads.remove(key, this) }
                }
            }
        }
        shared.waiters.incrementAndGet()
        return try {
            shared.deferred.await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            val remaining = shared.waiters.decrementAndGet()
            // Cancel the shared network/decode when its last interested caller goes away
            // (e.g. a rapid skip canceled both the player and mini-player collectors).
            if (remaining <= 0 && !shared.deferred.isCompleted) {
                shared.deferred.cancel()
                inFlightLoads.remove(requestKey, shared)
            }
        }
    }

    private suspend fun loadBitmapUncached(
        poolKey: String,
        targetUrl: String,
        sidePx: Int,
    ): android.graphics.Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(targetUrl)
            .size(Size(sidePx, sidePx))
            .scale(Scale.FIT)
            .allowHardware(false)
            .crossfade(false)
            .build()
        val result = context.imageLoader.execute(request)
        val primaryBmp = if (result is coil.request.SuccessResult) {
            (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        } else null
        if (primaryBmp != null && !primaryBmp.isRecycled) return primaryBmp

        // Offline / local fallback: decode local audio URIs or match downloaded artwork by URL.
        if (!targetUrl.startsWith("http", ignoreCase = true)) {
            com.nocturne.music.core.utils.ArtworkUtils.extractLocalAudioArtworkBitmap(
                context = context,
                uriString = targetUrl,
                sidePx = sidePx
            )?.takeUnless { it.isRecycled }?.let { return it }
        }
        val localFallback = DownloadRepository.resolveLocalArtworkFallback(targetUrl)
            ?: DownloadRepository.resolveLocalArtworkFallback(poolKey)
        if (localFallback != null) {
            val fallbackRequest = ImageRequest.Builder(context)
                .data(localFallback)
                .size(Size(sidePx, sidePx))
                .scale(Scale.FIT)
                .allowHardware(false)
                .crossfade(false)
                .build()
            val fallbackResult = context.imageLoader.execute(fallbackRequest)
            if (fallbackResult is coil.request.SuccessResult) {
                val bmp = (fallbackResult.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                if (bmp != null && !bmp.isRecycled) return bmp
            }
        }
        return null
    }

    private fun cacheBitmapInPool(poolKey: String, bitmap: android.graphics.Bitmap) {
        if (bitmap.isRecycled) return
        val existing = bitmapPool.get(poolKey)
        if (existing != null && !existing.isRecycled &&
            maxOf(existing.width, existing.height) >= maxOf(bitmap.width, bitmap.height)
        ) {
            return
        }
        bitmapPool.put(poolKey, bitmap)
    }

    companion object {
        private const val TAG = "ArtworkRepository"

        /**
         * First display tier: small enough to decode in a few ms for instant display, large
         * enough to look correct on any list thumbnail or the mini player.
         */
        const val BASE_TIER_PX = 544

        /** Cap for the player artwork so a 4K fetch never decodes absurd bitmaps for no benefit. */
        const val MAX_TIER_PX = 2048
    }
}
