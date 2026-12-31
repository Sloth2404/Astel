package com.nocturne.music.core.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import com.nocturne.music.core.music.MusicService
import com.nocturne.music.core.music.isVideo
import com.nocturne.music.core.data.local.UserPreferencesManager
import com.nocturne.music.core.data.repository.DownloadRepository
import com.nocturne.music.core.data.repository.SpotifyRepository
import com.nocturne.music.core.data.ArtistMetadataRepairer
import com.nocturne.music.core.data.HistoryRepository
import com.nocturne.music.core.data.repository.AudioStreamRepository
import com.nocturne.music.core.data.speeddial.SpeedDialRepository
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.sources.SourceCandidate
import com.nocturne.music.core.sources.TrackMatcher
import com.nocturne.music.core.utils.NocturneLog
import com.nocturne.music.core.utils.TrackNormalizer
import com.nocturne.music.core.artwork.AlbumArtworkRepository
import com.nocturne.music.core.artwork.EXTRA_ORIGINAL_ARTWORK_URI
import com.nocturne.music.core.artwork.SessionArtworkUris
import com.nocturne.music.core.artwork.albumArtworkNeighborIndices
import com.nocturne.music.core.artwork.albumArtworkQueryFor
import com.nocturne.music.core.artwork.originalArtworkUriString
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Atomic NowPlaying unit: mediaId, title, artist and artworkUri captured TOGETHER from one
 * authoritative MediaItem. UI must render metadata exclusively from this — never by combining
 * independently-updated async results — so a rapid Next can never mix track A's title with
 * track C's artwork.
 */
@androidx.compose.runtime.Immutable
data class NowPlayingState(
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val artworkUri: String? = null
) {
    /** Captures all four fields from ONE MediaItem — the atomic construction path. */
    constructor(item: MediaItem?) : this(
        mediaId = item?.mediaId,
        title = item?.mediaMetadata?.title?.toString(),
        artist = item?.mediaMetadata?.artist?.toString(),
        artworkUri = DownloadRepository.instance?.resolvePreferredArtworkUri(
            mediaId = item?.mediaId,
            title = item?.mediaMetadata?.title?.toString(),
            artist = item?.mediaMetadata?.artist?.toString(),
            rawArtUri = item?.mediaMetadata?.originalArtworkUriString(),
            mediaUri = item?.localConfiguration?.uri?.toString()
        ) ?: item?.mediaMetadata?.originalArtworkUriString()
    )
}

/**
 * Canonical artwork-transition direction tokens published in [PlaybackState.transitionDirection].
 * - [NEXT_RIGHT_TO_LEFT] (+1): Next skip, Auto-advance, and AutoMix/Crossfade.
 * - [PREVIOUS_LEFT_TO_RIGHT] (-1): Previous skip.
 * - [PICK_UP_TO_DOWN] (2): Direct song selection from Home, Search, Library, Playlists, Queue, etc.
 */
object TrackTransitionDirection {
    const val NEUTRAL = 0
    const val NEXT_RIGHT_TO_LEFT = 1
    const val PREVIOUS_LEFT_TO_RIGHT = -1
    const val PICK_UP_TO_DOWN = 2

    fun forDirectSelection(isTrackSwitch: Boolean, fallbackDirection: Int = NEUTRAL): Int =
        if (isTrackSwitch) PICK_UP_TO_DOWN else fallbackDirection
}

@androidx.compose.runtime.Immutable
data class PlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentMediaItem: MediaItem? = null,
    val duration: Long = 0L,
    val originalQueue: List<MediaItem> = emptyList(),
    val queueItems: List<MediaItem> = emptyList(),
    val currentIndex: Int = -1,
    /**
     * Session shuffle state. ALWAYS the app-side QueueManager session — never Media3's
     * native shuffle (which is permanently disabled; it reshuffles internally and leaks
     * unbounded repeats). One authority for UI, queue and MediaSession.
     */
    val shuffleEnabled: Boolean = false,
    val sleepTimerActive: Boolean = false,
    val sleepTimerEndOfTrack: Boolean = false,
    val currentCanvasUrl: String? = null,
    val nextCanvasUrl: String? = null,
    val shuffleModeEnabled: Boolean = false,
    val repeatMode: Int = androidx.media3.common.Player.REPEAT_MODE_OFF,
    /** Authoritative playback speed from the player — lyrics clock must scale by this. */
    val playbackSpeed: Float = 1.0f,
    /** THE authoritative metadata snapshot. Written only on media-item transition / optimistic setters. */
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val isLoadingRadio: Boolean = false,
    /** +1 for Next/Auto/AutoMix (Right->Left), -1 for Previous (Left->Right), 2 for direct song pick (Up->Down), 0 for neutral. */
    val transitionDirection: Int = TrackTransitionDirection.NEUTRAL,
    /** Monotonic counter incremented on every track change so consecutive skips always trigger UI transitions. */
    val transitionNonce: Long = 0L
)

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val musicService: MusicService,
    private val queueManager: QueueManager,
    private val userPreferencesManager: UserPreferencesManager,
    private val historyRepository: HistoryRepository,
    private val spotifyRepository: SpotifyRepository,
    private val audioStreamRepository: AudioStreamRepository,
    private val crossfadeCoordinator: CrossfadeCoordinator,
    private val speedDialRepository: SpeedDialRepository,
    private val artistMetadataRepairer: ArtistMetadataRepairer,
    private val albumArtworkRepository: AlbumArtworkRepository,
) {
    init {
        artistMetadataRepairer.repairStoredWeakArtistsAsync()
    }

    // Authoritative artists resolved at runtime for tracks whose controller MediaItem still carries
    // an old placeholder/truncated artist. Applied to every published MediaItem/NowPlayingState so
    // controller sync/timeline callbacks can never revert the repaired value.
    private val resolvedArtists = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val artistRepairAttemptedIds = java.util.Collections.synchronizedSet(LinkedHashSet<String>())

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    /** Observable source identity of the active queue, for Speed dial source highlighting. */
    val activeQueueContext: StateFlow<QueueContext?> = queueManager.activeContext

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _bufferedPosition = MutableStateFlow(0L)
    val bufferedPosition: StateFlow<Long> = _bufferedPosition.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow(0L)
    val sleepTimerRemainingMs: StateFlow<Long> = _sleepTimerRemainingMs.asStateFlow()
    
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    internal var playerUiVisible = false
        set(value) {
            field = value
            if (value && mediaController?.isPlaying == true) {
                progressJob?.cancel()
                startProgressTracker()
            }
        }
    private var progressJob: Job? = null
    private val checkpoint = QueueCheckpoint(context)
    private var saveQueueJob: Job? = null
    private var restoreQueueJob: Job? = null
    private var resumeAfterRestore = false
    private val seenCanonicalIds = mutableSetOf<String>()
    private val sleepTimerHandler = Handler(Looper.getMainLooper())
    private var sleepTimerMode = SleepTimerMode.OFF
    private var sleepTimerEndAtElapsedMs = 0L
    private var sleepTimerEndOfTrackTargetId: String? = null
    private val sleepTimerTick = object : Runnable {
        override fun run() = tickSleepTimer()
    }
    
    // History Tracking State
    private var currentTrackIdForHistory: String? = null
    private var currentQueueEntryForHistory: String? = null
    private var playbackMillisForCurrentTrack = 0L
    private var hasAddedToHistoryForCurrentTrack = false
    /**
     * True only when the currently playing queue entry was started by an explicit user action
     * (tap/play/shuffle/next/previous/queue pick/widget) rather than auto-advance, radio tail or
     * automix continuation. Used to keep Home's Recently Played limited to manual song plays.
     */
    private var manualPlayForCurrentTrack = false
    /**
     * Queue entry ids the user explicitly chose to play. Consumed once when that entry becomes
     * the active track; entries that only play through natural queue advancement are never added.
     */
    private val manualPlayTracker = ManualPlayTracker()

    private fun MediaItem.manualPlayEntryKey(): String? =
        takeIf { mediaId.isNotBlank() }?.let { queueEntryId().ifBlank { mediaId } }

    private fun markManualPlay(item: MediaItem?) {
        manualPlayTracker.mark(item?.manualPlayEntryKey())
    }

    private fun consumeManualPlay(item: MediaItem?): Boolean =
        manualPlayTracker.consume(item?.manualPlayEntryKey())

    // Speed dial: remembers which queue entries already counted as a play (bounded LRU-ish set),
    // so optimistic state updates and the player's transition callback never double-count.
    private val speedDialRecordedEntryIds = LinkedHashSet<String>()

    private fun recordTrackPlayForSpeedDial(mediaItem: MediaItem?) {
        val item = mediaItem ?: return
        val id = item.mediaId
        if (id.isBlank()) return
        val title = item.mediaMetadata.title?.toString().orEmpty()
        if (title.isBlank()) return
        val entryKey = item.queueEntryId().ifBlank { id }
        synchronized(speedDialRecordedEntryIds) {
            if (!speedDialRecordedEntryIds.add(entryKey)) return
            while (speedDialRecordedEntryIds.size > 128) {
                val oldest = speedDialRecordedEntryIds.firstOrNull() ?: break
                speedDialRecordedEntryIds.remove(oldest)
            }
        }
        val artworkUrl = item.mediaMetadata.originalArtworkUriString().orEmpty()
        speedDialRepository.recordTrackPlay(id, title, artworkUrl)
    }
    private var nextTrackIdForCanvas: String? = null
    private var currentCanvasJob: Job? = null
    private var nextCanvasJob: Job? = null
    
    private var isManualSkip = false
    private var lastPreviousClickTime = 0L
    @Volatile private var pendingSkipDirection = 0
    @Volatile private var pendingSkipAtMs = 0L
    private val pendingTrackDirections = LinkedHashMap<String, Int>(8)
    private val skipDirectionLock = Any()
    private var transitionNonceCounter = 0L

    private fun clearPendingSkipDirections() {
        pendingSkipDirection = 0
        pendingSkipAtMs = 0L
        synchronized(skipDirectionLock) {
            pendingTrackDirections.clear()
        }
    }

    private fun recordPendingSkipDirection(direction: Int, targetMediaId: String? = null) {
        pendingSkipDirection = direction
        pendingSkipAtMs = android.os.SystemClock.elapsedRealtime()
        if (!targetMediaId.isNullOrBlank() && direction != 0) {
            synchronized(skipDirectionLock) {
                if (pendingTrackDirections.size >= 8) {
                    val firstKey = pendingTrackDirections.keys.firstOrNull()
                    if (firstKey != null) pendingTrackDirections.remove(firstKey)
                }
                pendingTrackDirections[targetMediaId] = direction
            }
        }
    }

    private fun consumePendingSkipDirection(newMediaId: String?): Int {
        val now = android.os.SystemClock.elapsedRealtime()
        val mapped = if (!newMediaId.isNullOrBlank()) {
            synchronized(skipDirectionLock) {
                pendingTrackDirections.remove(newMediaId)
            }
        } else null
        val fallback = if (pendingSkipDirection != 0 && (now - pendingSkipAtMs) <= 2_500L) {
            pendingSkipDirection
        } else {
            0
        }
        pendingSkipDirection = 0
        pendingSkipAtMs = 0L
        return mapped ?: fallback
    }



    /** Timeline index of the previous media-item transition — used to detect cycle wrap. */
    private var lastTimelineIndexForCycle: Int = -1

    val crossfadeCoordinatorInstance: CrossfadeCoordinator get() = crossfadeCoordinator

    private data class CanvasConfig(
        val show: Boolean,
        val token: String,
        val prioritize: Boolean,
        val cellular: Boolean,
        val metered: Boolean?
    )

    init {
        instance = this
        // Warm validated square album covers as soon as playback metadata changes, even while the
        // player screen is collapsed/not yet open. The current track starts immediately (rapid skip
        // bursts coalesce) and BOTH queue neighbours (Previous and Next) are warmed after a short
        // debounce so Next / Previous / auto-advance and swipe previews are already ready.
        scope.launch {
            _playbackState
                .map { state ->
                    val item = state.currentMediaItem
                    val now = state.nowPlaying
                    if (item == null || now.title.isNullOrBlank()) {
                        null
                    } else {
                        val currentQuery = albumArtworkQueryFor(
                            item = item,
                            titleOverride = now.title,
                            artistOverride = now.artist,
                            artworkUriOverride = now.artworkUri,
                            durationMsOverride = state.duration,
                        )
                        val items = state.queueItems
                        val (previousIndex, nextIndex) = albumArtworkNeighborIndices(
                            currentIndex = state.currentIndex,
                            queueSize = items.size,
                            repeatAll = state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ALL,
                        )
                        val previousQuery = items.getOrNull(previousIndex ?: -1)?.let { albumArtworkQueryFor(it) }
                        val nextQuery = items.getOrNull(nextIndex ?: -1)?.let { albumArtworkQueryFor(it) }
                        Triple(currentQuery, previousQuery, nextQuery)
                    }
                }
                .distinctUntilChanged { old, new ->
                    old?.first?.cacheKey() == new?.first?.cacheKey() &&
                        old?.second?.cacheKey() == new?.second?.cacheKey() &&
                        old?.third?.cacheKey() == new?.third?.cacheKey()
                }
                .collect { window ->
                    if (window != null) {
                        albumArtworkRepository.prefetchQueueWindow(
                            current = window.first,
                            previous = window.second,
                            next = window.third,
                        )
                    }
                }
        }
        scope.launch {
            queueManager.loadingRadio.collect { loading ->
                _playbackState.update { it.copy(isLoadingRadio = loading) }
            }
        }
        val initialShuffle = userPreferencesManager.shuffleEnabled
        queueManager.setShuffleEnabled(initialShuffle)
        _playbackState.value = _playbackState.value.copy(
            shuffleEnabled = initialShuffle,
            shuffleModeEnabled = initialShuffle
        )

        // Restore persisted last-played track so PlayerScreen never displays "Unknown Track"
        com.nocturne.music.features.widget.WidgetPersistence.getPersistedState(context)?.let { persisted ->
            if (!persisted.title.isNullOrBlank()) {
                val mediaId = persisted.mediaId ?: "persisted_${System.currentTimeMillis()}"
                val uri = if (AudioStreamRepository.isLocalMediaId(mediaId)) {
                    AudioStreamRepository.toLocalMediaUri(mediaId)
                } else {
                    Uri.parse("youtube://$mediaId?n=${Uri.encode(persisted.title)}&a=${Uri.encode(persisted.artist)}")
                }
                val restoredRawArt = com.nocturne.music.core.artwork.ArtworkIdentity
                    .sanitizePersistedArtworkUrl(persisted.artworkUri, mediaId)
                val resolvedArtUri = DownloadRepository.instance?.resolvePreferredArtworkUri(
                    mediaId = mediaId,
                    title = persisted.title,
                    artist = persisted.artist,
                    rawArtUri = restoredRawArt,
                    mediaUri = uri.toString()
                ) ?: restoredRawArt
                val restoreExtras = Bundle().apply {
                    if (!resolvedArtUri.isNullOrBlank()) {
                        putString(EXTRA_ORIGINAL_ARTWORK_URI, resolvedArtUri)
                    }
                }
                val metadata = MediaMetadata.Builder()
                    .setTitle(persisted.title)
                    .setArtist(persisted.artist)
                    .apply {
                        if (!resolvedArtUri.isNullOrBlank()) {
                            setArtworkUri(
                                SessionArtworkUris.sessionUri(context, resolvedArtUri)
                                    ?: Uri.parse(resolvedArtUri)
                            )
                        }
                    }
                    .setExtras(restoreExtras)
                    .build()
                val restoredItem = MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(uri)
                    .setMediaMetadata(metadata)
                    .build()
                _playbackState.value = _playbackState.value.copy(
                    currentMediaItem = restoredItem,
                    nowPlaying = NowPlayingState(
                        mediaId = mediaId,
                        title = persisted.title,
                        artist = persisted.artist,
                        artworkUri = resolvedArtUri
                    ),
                    originalQueue = listOf(restoredItem),
                    queueItems = listOf(restoredItem),
                    currentIndex = 0
                )
            }
        }

        initializeController()
        scope.launch {
            var lastPushedKey: WidgetRenderKey? = null
            var pendingUpdateJob: kotlinx.coroutines.Job? = null
            _playbackState.collect { state ->
                val key = state.toWidgetRenderKey()
                if (key == lastPushedKey) {
                    pendingUpdateJob?.cancel()
                    pendingUpdateJob = null
                    return@collect
                }
                pendingUpdateJob?.cancel()
                pendingUpdateJob = scope.launch {
                    delay(150L)
                    if (key != lastPushedKey) {
                        lastPushedKey = key
                        com.nocturne.music.features.widget.NocturneWidgetProvider.updateAll(context, state)
                    }
                }
            }
        }
        scope.launch {
            kotlinx.coroutines.flow.combine(
                userPreferencesManager.showCanvasFlow,
                userPreferencesManager.spotifySpdcTokenFlow,
                userPreferencesManager.prioritizeSpotifyCanvasFlow,
                userPreferencesManager.canvasOverCellularFlow,
                userPreferencesManager.meteredConnectionFlow
            ) { show, token, prioritize, cellular, metered ->
                CanvasConfig(show, token, prioritize, cellular, metered)
            }.collect { config ->
                currentCanvasJob?.cancel()
                nextCanvasJob?.cancel()
                nextTrackIdForCanvas = null
                val isBlockedByCellular = !config.cellular && config.metered == true
                if (!config.show || isBlockedByCellular) {
                    _playbackState.update {
                        it.copy(
                            currentCanvasUrl = null,
                            nextCanvasUrl = null
                        )
                    }
                } else {
                    _playbackState.update {
                        val sanitizedCurrent = SpotifyRepository.filterEffectiveCanvasUrl(
                            it.currentCanvasUrl,
                            config.show,
                            config.prioritize
                        )
                        it.copy(
                            currentCanvasUrl = sanitizedCurrent,
                            nextCanvasUrl = null
                        )
                    }
                    val mediaItem = mediaController?.currentMediaItem ?: _playbackState.value.currentMediaItem
                    if (mediaItem != null) {
                        val mediaId = mediaItem.mediaId
                        val title = mediaItem.mediaMetadata.title?.toString() ?: ""
                        val artist = mediaItem.mediaMetadata.artist?.toString() ?: ""
                        val album = mediaItem.mediaMetadata.albumTitle?.toString() ?: ""
                        if (title.isNotBlank()) {
                            currentCanvasJob = scope.launch(Dispatchers.IO) {
                                val effectiveUrl = fetchEffectiveCanvasUrl(title, artist, album)
                                withContext(Dispatchers.Main) {
                                    val activeId = resolveActiveTrackIdOnMain()
                                    if (shouldApplyCanvasResult(userPreferencesManager.showCanvas, mediaId, activeId)) {
                                        _playbackState.update { state ->
                                            if (state.currentMediaItem?.mediaId == mediaId || state.nowPlaying.mediaId == mediaId) {
                                                state.copy(currentCanvasUrl = effectiveUrl)
                                            } else state
                                        }
                                    }
                                }
                            }
                        }
                    }
                    prefetchNextCanvas(mediaController)
                }
            }
        }
    }

    fun ensureServiceStarted() {
        if (mediaController == null && mediaControllerFuture == null) {
            initializeController()
        }
    }

    private fun initializeController() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, NocturnePlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    if (mediaController !== controller) return
                    restoreQueueJob?.cancel()
                    resumeAfterRestore = false
                    mediaController = null
                    mediaControllerFuture = null
                    progressJob?.cancel()
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                }
            })
            .buildAsync()
        mediaControllerFuture = future
        future.addListener({
            if (mediaControllerFuture !== future) return@addListener
            val controller = try {
                future.get()
            } catch (e: Exception) {
                mediaControllerFuture = null
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                Log.w("PlaybackController", "Connection failed, retry on next playback request", e)
                return@addListener
            }
            mediaController = controller
            controller.shuffleModeEnabled = false
            setupListeners()
            syncInitialState()
            if (controller.mediaItemCount == 0) restoreIfIdle(controller)
        }, ContextCompat.getMainExecutor(context))
    }

    private fun restoreIfIdle(controller: MediaController) {
        val generation = queueManager.sessionGeneration
        restoreQueueJob = scope.launch {
            saveQueueJob?.join()
            val saved = checkpoint.read(musicService)
            val resume = resumeAfterRestore
            resumeAfterRestore = false
            if (!canRestoreQueue(mediaController === controller && controller.isConnected,
                    controller.mediaItemCount, generation, queueManager.sessionGeneration)) return@launch
            if (saved == null) {
                if (resume) _playbackState.value.currentMediaItem?.let(::playTrack)
                return@launch
            }
            try {
                controller.pause()
                controller.repeatMode = saved.repeat
                queueManager.setContext(saved.context, saved.shuffled, saved.source)
                _playbackState.update { it.copy(originalQueue = saved.source) }
                controller.setMediaItems(saved.items, saved.index, saved.position)
                if (resume) controller.play()
            } catch (failure: RuntimeException) {
                if (controller.mediaItemCount == 0) queueManager.invalidate()
                Log.w(TAG, "Could not restore session (${failure.javaClass.simpleName})")
            }
        }
    }

    private fun recordPosition(controller: MediaController) {
        val entry = controller.currentMediaItem?.queueEntryId() ?: return
        checkpoint.update(entry, controller.currentPosition, controller.repeatMode)
    }

    private fun scheduleQueueSave(controller: MediaController) {
        val owner = queueManager.currentContext() ?: return
        val items = _playbackState.value.queueItems
        if (items.isEmpty() || items.size != controller.mediaItemCount) return
        val source = queueManager.sourceItems
        val shuffled = queueManager.isShuffleEnabled()
        recordPosition(controller)
        saveQueueJob?.cancel()
        saveQueueJob = scope.launch {
            delay(180)
            if (queueManager.currentContext() === owner) checkpoint.save(owner, source, items, shuffled)
        }
    }

    private fun whenConnected(action: (MediaController) -> Unit) {
        val pending = mediaControllerFuture ?: return
        val generation = queueManager.sessionGeneration
        pending.addListener({
            if (pending !== mediaControllerFuture || generation != queueManager.sessionGeneration) return@addListener
            try {
                val controller = pending.get()
                if (controller.isConnected) action(controller)
            } catch (e: Exception) {
                Log.w(TAG, "Pending playback request failed", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun syncInitialState() {
        mediaController?.let { controller ->
            updateQueue(controller)
            val rawItem = controller.currentMediaItem
            val currentItem = rawItem?.let { applyResolvedArtist(it) } ?: _playbackState.value.currentMediaItem
            val nowPlayingState = if (rawItem != null) {
                applyResolvedArtist(NowPlayingState(rawItem))
            } else {
                _playbackState.value.nowPlaying
            }
            _playbackState.value = _playbackState.value.copy(
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                currentMediaItem = currentItem,
                nowPlaying = nowPlayingState,
                duration = controller.duration.coerceAtLeast(0L),
                currentIndex = getShuffledIndex(controller),
                shuffleModeEnabled = queueManager.isShuffleEnabled(),
                shuffleEnabled = queueManager.isShuffleEnabled(),
                repeatMode = controller.repeatMode
            )
            if (controller.isPlaying) startProgressTracker()
            prefetchNextCanvas(controller)
            scheduleArtistRepairIfNeeded(rawItem)
        }
    }

    private fun setupListeners() {
        mediaController?.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                val controller = mediaController ?: return
                if (player === controller && events.containsAny(
                        Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_REPEAT_MODE_CHANGED,
                        Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION
                    )) recordPosition(controller)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                mediaController?.let { controller ->
                    syncActiveMediaItemIfChanged(controller)
                }
                _playbackState.value = _playbackState.value.copy(isPlaying = isPlaying)
                mediaController?.let { controller ->
                    if (isPlaying || (controller.playWhenReady && controller.playbackState == Player.STATE_READY)) {
                        startProgressTracker()
                    } else if (!isPlaying && !controller.playWhenReady) {
                        progressJob?.cancel()
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                mediaController?.let { controller ->
                    syncActiveMediaItemIfChanged(controller)
                    _playbackState.value = _playbackState.value.copy(isPlaying = controller.isPlaying)
                    if (controller.isPlaying || (playWhenReady && controller.playbackState != Player.STATE_ENDED && controller.playbackState != Player.STATE_IDLE)) {
                        startProgressTracker()
                    } else if (!playWhenReady) {
                        progressJob?.cancel()
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED && sleepTimerMode == SleepTimerMode.END_OF_TRACK) {
                    clearSleepTimerState()
                }
                mediaController?.let { controller ->
                    syncActiveMediaItemIfChanged(controller)
                    val isPlaying = controller.isPlaying
                    _playbackState.value = _playbackState.value.copy(
                        isBuffering = isBuffering,
                        isPlaying = isPlaying
                    )
                    if (isPlaying || (controller.playWhenReady && playbackState == Player.STATE_READY)) {
                        startProgressTracker()
                    }
                } ?: run {
                    _playbackState.value = _playbackState.value.copy(isBuffering = isBuffering)
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
                mediaController?.let { syncActiveMediaItemIfChanged(it) }
            }

            override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
                // Speed/pitch changes must reach the lyrics clock immediately; otherwise the
                // extrapolated lyric positions drift as soon as the user changes speed.
                _playbackState.value = _playbackState.value.copy(
                    playbackSpeed = playbackParameters.speed.coerceAtLeast(0f)
                )
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                mediaController?.let { controller ->
                    syncActiveMediaItemIfChanged(controller)
                    _currentPosition.value = newPosition.positionMs.coerceAtLeast(0L)
                    _bufferedPosition.value = controller.bufferedPosition.coerceAtLeast(0L)
                    val isPlaying = controller.isPlaying
                    _playbackState.value = _playbackState.value.copy(isPlaying = isPlaying)
                    if (isPlaying || controller.playWhenReady) {
                        startProgressTracker()
                    }
                }
            }

            // Native Media3 shuffle stays permanently disabled; app-side session shuffle
            // never touches the player flag, so this legacy notification is a no-op guard.
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                mediaController?.let { controller ->
                    updateQueue(controller)
                    val isShuffle = queueManager.isShuffleEnabled()
                    _playbackState.value = _playbackState.value.copy(
                        shuffleModeEnabled = isShuffle,
                        shuffleEnabled = isShuffle,
                        currentIndex = getShuffledIndex(controller)
                    )
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val isShuffle = queueManager.isShuffleEnabled()
                _playbackState.value = _playbackState.value.copy(
                    repeatMode = repeatMode,
                    shuffleEnabled = isShuffle,
                    shuffleModeEnabled = isShuffle
                )
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    isManualSkip = false
                }
                mediaController?.let { controller ->
                    syncActiveMediaItem(controller, reason, mediaItem ?: controller.currentMediaItem)
                }
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                mediaController?.let {
                    updateQueue(it)
                    if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) scheduleQueueSave(it)
                    syncActiveMediaItemIfChanged(it)
                    prefetchNextCanvas(it)
                    _playbackState.value = _playbackState.value.copy(
                        currentIndex = getShuffledIndex(it)
                    )
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Recovery and stream/upgrade cache invalidation are owned exclusively by
                // NocturnePlaybackService so transient errors never wipe QualityUpgrade or
                // multi-candidate YouTube fallback state from the UI controller side.
            }
        })
    }
    
    private fun updateQueue(controller: MediaController) {
        val items = ArrayList<MediaItem>(controller.mediaItemCount)
        val timeline = controller.currentTimeline
        if (!timeline.isEmpty) {
            var idx = timeline.getFirstWindowIndex(controller.shuffleModeEnabled)
            var count = 0
            while (idx != androidx.media3.common.C.INDEX_UNSET && count < timeline.windowCount) {
                items.add(applyResolvedArtist(controller.getMediaItemAt(idx)))
                idx = timeline.getNextWindowIndex(idx, androidx.media3.common.Player.REPEAT_MODE_OFF, controller.shuffleModeEnabled)
                count++
            }
        }
        _playbackState.value = _playbackState.value.copy(queueItems = items)
    }

    private fun syncActiveMediaItemIfChanged(controller: MediaController) {
        val liveItem = controller.currentMediaItem ?: return
        val state = _playbackState.value
        val curItem = state.currentMediaItem
        if (curItem?.queueEntryId() != liveItem.queueEntryId() || hasMediaItemMetadataChanged(state.nowPlaying, curItem, liveItem)) {
            syncActiveMediaItem(controller, reason = null, mediaItem = liveItem)
        }
    }

    private fun syncActiveMediaItem(
        controller: MediaController,
        reason: Int?,
        mediaItem: MediaItem?,
    ) {
        _currentPosition.value = controller.currentPosition.coerceAtLeast(0L)
        _bufferedPosition.value = controller.bufferedPosition.coerceAtLeast(0L)

        // History tracking and Canvas reset for new track
        val newTrackId = mediaItem?.mediaId
        val newQueueEntry = mediaItem?.queueEntryId()
        if (newTrackId != currentTrackIdForHistory || newQueueEntry != currentQueueEntryForHistory) {
            currentTrackIdForHistory = newTrackId
            currentQueueEntryForHistory = newQueueEntry
            playbackMillisForCurrentTrack = 0L
            hasAddedToHistoryForCurrentTrack = false
            // Manual-play provenance is consumed exactly once for the entry that actually starts.
            // Auto-advance / radio / automix entries were never marked, so they resolve to false.
            manualPlayForCurrentTrack = consumeManualPlay(mediaItem)
            recordTrackPlayForSpeedDial(mediaItem)

            currentCanvasJob?.cancel()
            nextCanvasJob?.cancel()
            val preloadedCanvas = SpotifyRepository.filterEffectiveCanvasUrl(
                if (newTrackId == nextTrackIdForCanvas) _playbackState.value.nextCanvasUrl else null,
                userPreferencesManager.showCanvas,
                userPreferencesManager.prioritizeSpotifyCanvas
            )
            _playbackState.value = _playbackState.value.copy(
                currentCanvasUrl = preloadedCanvas,
                nextCanvasUrl = null
            )
            nextTrackIdForCanvas = null

            if (userPreferencesManager.showCanvas && mediaItem != null) {
                val title = mediaItem.mediaMetadata.title?.toString() ?: ""
                val artist = mediaItem.mediaMetadata.artist?.toString() ?: ""
                val album = mediaItem.mediaMetadata.albumTitle?.toString() ?: ""
                if (title.isNotBlank() && preloadedCanvas == null) {
                    currentCanvasJob = scope.launch(Dispatchers.IO) {
                        val effectiveUrl = fetchEffectiveCanvasUrl(title, artist, album)
                        if (effectiveUrl != null) {
                            withContext(Dispatchers.Main) {
                                if (shouldApplyCanvasResult(userPreferencesManager.showCanvas, newTrackId, currentTrackIdForHistory)) {
                                    _playbackState.update { it.copy(currentCanvasUrl = effectiveUrl) }
                                }
                            }
                        }
                    }
                }
            }
            // Album cover resolution/validation/prewarming is owned by the player's
            // AlbumArtworkRepository (square, validated, track-bound); raw provider video
            // thumbnails are never pre-decoded during skips here.
            prefetchNextCanvas(controller)
        }

        // SINGLE SOURCE OF TRUTH: title/artist/artwork/mediaId are published together,
        // atomically, when the player changes media items (via transition OR session.setPlayer swap).
        val prevState = _playbackState.value
        val prevMediaId = prevState.nowPlaying.mediaId
        val nextMediaId = mediaItem?.mediaId ?: ""
        val newIndex = getShuffledIndex(controller)
        val isTrackSwitch = !prevMediaId.isNullOrBlank() && nextMediaId.isNotBlank() && prevMediaId != nextMediaId
        val resolvedDirection = if (isTrackSwitch) {
            val explicit = consumePendingSkipDirection(nextMediaId)
            when {
                explicit != 0 -> explicit
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> 1
                prevState.currentIndex >= 0 && newIndex >= 0 && newIndex < prevState.currentIndex -> -1
                else -> 1
            }
        } else {
            0
        }
        val nextNonce = if (isTrackSwitch) ++transitionNonceCounter else prevState.transitionNonce

        val effectiveMediaItem = mediaItem?.let { applyResolvedArtist(it) }
        _playbackState.value = prevState.copy(
            currentMediaItem = effectiveMediaItem,
            nowPlaying = applyResolvedArtist(NowPlayingState(effectiveMediaItem)),
            duration = controller.duration.coerceAtLeast(0L),
            currentIndex = newIndex,
            shuffleEnabled = queueManager.isShuffleEnabled(),
            shuffleModeEnabled = queueManager.isShuffleEnabled(),
            transitionDirection = if (isTrackSwitch) resolvedDirection else prevState.transitionDirection,
            transitionNonce = nextNonce
        )
        _currentPosition.value = controller.currentPosition.coerceAtLeast(0L)
        _bufferedPosition.value = controller.bufferedPosition.coerceAtLeast(0L)
        scheduleArtistRepairIfNeeded(mediaItem)
        if (sleepTimerMode == SleepTimerMode.END_OF_TRACK && reason != null) {
            // AUTO/REPEAT means the current track finished naturally -> pause before the next
            // track becomes audible. Manual skips / queue edits retarget the armed timer to the
            // newly selected track instead of firing early.
            if (isNaturalTrackEndTransition(reason)) {
                finishSleepTimerAndPause()
                return
            }
            sleepTimerEndOfTrackTargetId = nextMediaId.ifBlank { null }
        }

        // Shuffle cycle exhaustion: an AUTO transition into timeline index 0 occurs ONLY
        // when REPEAT_MODE_ALL is active and all songs have played once.
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
            queueManager.isShuffleEnabled() &&
            controller.repeatMode == Player.REPEAT_MODE_ALL
        ) {
            val idx = controller.currentMediaItemIndex
            if (idx == 0 && controller.mediaItemCount > 1 &&
                lastTimelineIndexForCycle == controller.mediaItemCount - 1
            ) {
                queueManager.incrementCycle()
                reorderPending(controller, true)
            }
        }
        lastTimelineIndexForCycle = controller.currentMediaItemIndex
    }

    private fun applyResolvedArtist(item: MediaItem): MediaItem {
        val resolved = resolvedArtists[item.mediaId] ?: return item
        if (item.mediaMetadata.artist?.toString() == resolved) return item
        val updatedMetadata = item.mediaMetadata.buildUpon()
            .setArtist(resolved)
            .build()
        return item.buildUpon().setMediaMetadata(updatedMetadata).build()
    }

    private fun applyResolvedArtist(nowPlaying: NowPlayingState): NowPlayingState {
        val resolved = nowPlaying.mediaId?.let { resolvedArtists[it] } ?: return nowPlaying
        return if (nowPlaying.artist == resolved) nowPlaying else nowPlaying.copy(artist = resolved)
    }

    private fun scheduleArtistRepairIfNeeded(mediaItem: MediaItem?) {
        val item = mediaItem ?: return
        val mediaId = item.mediaId
        if (mediaId.isBlank()) return
        if (resolvedArtists.containsKey(mediaId)) return
        val rawArtist = item.mediaMetadata.artist?.toString().orEmpty()
        if (!TrackNormalizer.isWeakArtistName(rawArtist)) return
        synchronized(artistRepairAttemptedIds) {
            if (artistRepairAttemptedIds.size > 128) artistRepairAttemptedIds.clear()
            if (!artistRepairAttemptedIds.add("$mediaId|${rawArtist.lowercase()}")) return
        }
        artistMetadataRepairer.repairAsync(
            videoId = mediaId,
            title = item.mediaMetadata.title?.toString().orEmpty(),
            oldArtist = rawArtist,
            mediaUri = item.localConfiguration?.uri?.toString(),
        ) { resolved ->
            resolvedArtists[mediaId] = resolved
            applyRepairedArtist(mediaId, resolved)
        }
    }

    private fun applyRepairedArtist(videoId: String, artist: String) {
        val state = _playbackState.value
        val updatedQueue = state.queueItems.map { applyResolvedArtist(it) }
        val updatedCurrent = state.currentMediaItem?.let { applyResolvedArtist(it) }
        val updatedNow = applyResolvedArtist(state.nowPlaying)
        _playbackState.value = state.copy(
            currentMediaItem = updatedCurrent,
            nowPlaying = updatedNow,
            queueItems = updatedQueue,
        )
    }

    private fun prefetchNextCanvas(controller: MediaController?) {
        val ctrl = controller ?: return
        if (!userPreferencesManager.showCanvas) {
            nextCanvasJob?.cancel()
            nextTrackIdForCanvas = null
            _playbackState.value = _playbackState.value.copy(nextCanvasUrl = null)
            return
        }
        val timeline = ctrl.currentTimeline
        if (timeline.isEmpty) return
        val nextIndex = timeline.getNextWindowIndex(
            ctrl.currentMediaItemIndex,
            ctrl.repeatMode,
            ctrl.shuffleModeEnabled
        )
        if (nextIndex != androidx.media3.common.C.INDEX_UNSET && nextIndex < ctrl.mediaItemCount) {
            val nextItem = ctrl.getMediaItemAt(nextIndex)
            val nextId = nextItem.mediaId
            val existingAllowed = SpotifyRepository.filterEffectiveCanvasUrl(
                _playbackState.value.nextCanvasUrl,
                userPreferencesManager.showCanvas,
                userPreferencesManager.prioritizeSpotifyCanvas
            )
            if (nextId == nextTrackIdForCanvas && existingAllowed != null) return
            nextCanvasJob?.cancel()
            if (existingAllowed == null && _playbackState.value.nextCanvasUrl != null) {
                _playbackState.value = _playbackState.value.copy(nextCanvasUrl = null)
            }
            nextTrackIdForCanvas = nextId
            val title = nextItem.mediaMetadata.title?.toString() ?: ""
            val artist = nextItem.mediaMetadata.artist?.toString() ?: ""
            val album = nextItem.mediaMetadata.albumTitle?.toString() ?: ""
            if (title.isNotBlank()) {
                nextCanvasJob = scope.launch(Dispatchers.IO) {
                    val effectiveUrl = fetchEffectiveCanvasUrl(title, artist, album)
                    withContext(Dispatchers.Main) {
                        if (shouldApplyCanvasResult(userPreferencesManager.showCanvas, nextId, nextTrackIdForCanvas)) {
                            _playbackState.update { it.copy(nextCanvasUrl = effectiveUrl) }
                        }
                    }
                }
            }
        } else {
            nextCanvasJob?.cancel()
            nextTrackIdForCanvas = null
            _playbackState.value = _playbackState.value.copy(nextCanvasUrl = null)
        }
    }

    private fun getShuffledIndex(controller: MediaController): Int {
        val timeline = controller.currentTimeline
        if (timeline.isEmpty) return -1
        val targetIndex = controller.currentMediaItemIndex
        if (!controller.shuffleModeEnabled) return targetIndex
        var idx = timeline.getFirstWindowIndex(controller.shuffleModeEnabled)
        var count = 0
        while (idx != androidx.media3.common.C.INDEX_UNSET && count < timeline.windowCount) {
            if (idx == targetIndex) return count
            idx = timeline.getNextWindowIndex(idx, androidx.media3.common.Player.REPEAT_MODE_OFF, controller.shuffleModeEnabled)
            count++
        }
        return -1
    }

    private fun startProgressTracker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            var lastTick = android.os.SystemClock.elapsedRealtime()
            var lastCheckpoint = lastTick
            var lastId = currentTrackIdForHistory
            while (isActive) {
                val controller = mediaController ?: break

                syncActiveMediaItemIfChanged(controller)
                _currentPosition.value = controller.currentPosition.coerceAtLeast(0L)
                _bufferedPosition.value = controller.bufferedPosition.coerceAtLeast(0L)
                if (!controller.isPlaying) break
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastCheckpoint >= 15_000L) {
                    recordPosition(controller)
                    lastCheckpoint = now
                }
                val elapsed = now - lastTick
                lastTick = now

                if (_playbackState.value.duration != controller.duration.coerceAtLeast(0L)) {
                    _playbackState.value = _playbackState.value.copy(
                        duration = controller.duration.coerceAtLeast(0L)
                    )
                }

                // Add track to history after 20 seconds of continuous or cumulative playback
                val mediaItem = controller.currentMediaItem
                if (mediaItem != null) {
                    val videoId = mediaItem.mediaId
                    val sameTrack = lastId == videoId
                    lastId = videoId
                    if (sameTrack && videoId == currentTrackIdForHistory && !hasAddedToHistoryForCurrentTrack) {
                        playbackMillisForCurrentTrack += elapsed
                        if (playbackMillisForCurrentTrack >= 20000L) {
                            hasAddedToHistoryForCurrentTrack = true
                            val np = _playbackState.value.nowPlaying
                            val title  = np.title ?: mediaItem.mediaMetadata.title?.toString() ?: ""
                            val artist = np.artist ?: mediaItem.mediaMetadata.artist?.toString() ?: ""
                            val artwork = np.artworkUri ?: mediaItem.mediaMetadata.originalArtworkUriString() ?: ""

                            val searchResult = com.nocturne.music.core.music.SearchResult(
                                videoId = videoId,
                                title   = title,
                                uploader = artist,
                                thumbnailUrl = artwork
                            )
                            historyRepository.addTrack(
                                searchResult,
                                if (manualPlayForCurrentTrack) {
                                    com.nocturne.music.core.data.HISTORY_SOURCE_MANUAL
                                } else {
                                    com.nocturne.music.core.data.HISTORY_SOURCE_AUTO
                                }
                            )
                        }
                    }
                }
                delay(if (playerUiVisible) 100L else 1_000L)
            }
        }
    }

    /**
     * Searches YouTube Music for the track on the widget and plays it fresh from the start,
     * matching the exact search-and-play flow in the app.
     */
    suspend fun playSongFromWidget(title: String, artist: String, mediaId: String? = null) {
        if (_playbackState.value.currentMediaItem != null &&
            (mediaId.isNullOrBlank() || mediaId == _playbackState.value.currentMediaItem?.mediaId)) {
            resumePlayback()
            return
        }
        ensureServiceStarted()
        withContext(Dispatchers.IO) {
            try {
                val cleanTitle = title.trim()
                val cleanArtist = artist.trim()
                if (cleanTitle.isBlank() || cleanTitle.equals("Song title", ignoreCase = true)) {
                    _playbackState.value.currentMediaItem?.let {
                        withContext(Dispatchers.Main) { playTrack(it) }
                    }
                    return@withContext
                }

                val query = if (cleanArtist.isNotBlank() &&
                    !cleanArtist.equals("Unknown", ignoreCase = true) &&
                    !cleanArtist.equals("Astel Music", ignoreCase = true) &&
                    !cleanArtist.equals("Nocturne Music", ignoreCase = true) &&
                    !cleanArtist.equals("Artist", ignoreCase = true)) {
                    "$cleanTitle $cleanArtist"
                } else {
                    cleanTitle
                }

                // An explicit mediaId is authoritative: play it directly instead of searching by
                // text and never fall through to an unrelated first result.
                if (!mediaId.isNullOrBlank()) {
                    val uri = if (AudioStreamRepository.isLocalMediaId(mediaId)) {
                        AudioStreamRepository.toLocalMediaUri(mediaId)
                    } else {
                        Uri.parse("youtube://$mediaId").buildUpon()
                            .appendQueryParameter("n", cleanTitle)
                            .apply {
                                val clean = TrackNormalizer.cleanArtistSubtitle(cleanArtist)
                                if (clean.isNotBlank()) appendQueryParameter("a", clean)
                            }
                            .build()
                    }
                    val metadata = MediaMetadata.Builder()
                        .setTitle(cleanTitle)
                        .setArtist(TrackNormalizer.cleanArtistSubtitle(cleanArtist).ifBlank { cleanArtist }.ifBlank { "Unknown" })
                        .build()
                    val fallbackItem = MediaItem.Builder()
                        .setMediaId(mediaId)
                        .setUri(uri)
                        .setMediaMetadata(metadata)
                        .build()
                    withContext(Dispatchers.Main) {
                        playTrack(fallbackItem)
                    }
                    return@withContext
                }

                // Title-only widget entry (legacy): never play the first raw search hit. Require a
                // strict TrackMatcher match on title + artist + duration/variant gates.
                val searchResponse = musicService.searchYouTubeMusic(query)
                val widgetArtist = TrackNormalizer.cleanArtistSubtitle(cleanArtist)
                val widgetTarget = TrackMatcher.Target(title = cleanTitle, artist = widgetArtist)
                val candidates = searchResponse.results
                    .filter { (it.type.equals("song", true) || it.type.equals("video", true)) && AudioStreamRepository.isValidYouTubeVideoId(it.videoId) }
                    .map { res ->
                        SourceCandidate(
                            trackId = res.videoId,
                            title = res.title,
                            artist = res.uploader,
                            durationSec = res.durationSeconds.takeIf { it > 0 },
                            isrc = res.isrc,
                        )
                    }
                val matchId = TrackMatcher.best(candidates, widgetTarget)?.trackId
                val match = matchId?.let { id -> searchResponse.results.firstOrNull { it.videoId == id } }

                if (match != null) {
                    val mediaItem = musicService.buildMediaItem(match)
                    withContext(Dispatchers.Main) {
                        playTrack(mediaItem)
                    }
                }
            } catch (e: Exception) {
                Log.e("PlaybackController", "Failed to playSongFromWidget", e)
            }
        }
    }

    private fun isCollectionContainerItem(item: MediaItem): Boolean {
        if (com.nocturne.music.core.data.repository.AudioStreamRepository.isCollectionBrowseId(item.mediaId)) {
            return true
        }
        val itemType = item.mediaMetadata.extras?.getString("type")
        return itemType in setOf("album", "playlist", "artist")
    }

    fun playTrack(mediaItem: MediaItem) {
        if (isCollectionContainerItem(mediaItem)) return
        ensureServiceStarted()
        resumeAfterRestore = false
        restoreQueueJob?.cancel()
        val targetItem = mediaItem.withQueueEntryId() // Original artworkUri preserved — identity owned by ArtworkRepository.
        markManualPlay(targetItem)
        recordTrackPlayForSpeedDial(targetItem)
        mediaController?.shuffleModeEnabled = false
        _currentPosition.value = 0L

        // A direct selection starts its own radio session.
        val isVideo = targetItem.isVideo
        queueManager.setContext(
            QueueContext(
                sourceType = QueueSourceType.SINGLE_TRACK,
                sourceId = targetItem.mediaId,
                orderedMediaIds = listOfNotNull(targetItem.mediaId),
                startIndex = 0,
                isVideo = isVideo
            ),
            shuffle = false,
            source = listOf(targetItem)
        )
        val isShuffle = false
        userPreferencesManager.shuffleEnabled = false
        val prevMediaId = _playbackState.value.nowPlaying.mediaId
        val isTrackSwitch = !prevMediaId.isNullOrBlank() && prevMediaId != targetItem.mediaId
        clearPendingSkipDirections()
        _playbackState.value = _playbackState.value.copy(
            isLoadingRadio = false,
            originalQueue = listOf(targetItem),
            queueItems = listOf(targetItem),
            currentMediaItem = targetItem,
            nowPlaying = NowPlayingState(targetItem),
            currentIndex = 0,
            isPlaying = true,
            shuffleEnabled = isShuffle,
            shuffleModeEnabled = isShuffle,
            transitionDirection = TrackTransitionDirection.forDirectSelection(isTrackSwitch),
            transitionNonce = if (isTrackSwitch) ++transitionNonceCounter else _playbackState.value.transitionNonce
        )
        seenCanonicalIds.clear()

        if (targetItem.mediaId.isNotBlank() &&
            targetItem.localConfiguration?.uri?.scheme == "youtube" &&
            !com.nocturne.music.core.data.repository.AudioStreamRepository.isCollectionBrowseId(targetItem.mediaId)
        ) {
            val target = buildTrackTarget(targetItem)
            audioStreamRepository.prewarm(targetItem.mediaId, target)
            if (!audioStreamRepository.isBackgroundResolvePaused()) {
                com.nocturne.music.core.sources.QualityUpgrade.prewarmNext(targetItem.mediaId, target)
            }
        }

        val playAction = { controller: MediaController ->
            controller.volume = 1.0f
            controller.setMediaItem(targetItem)
            controller.prepare()
            controller.play()
        }
        mediaController?.let(playAction) ?: whenConnected(playAction)
    }
    
    fun setPlaylist(mediaItems: List<MediaItem>) {
        // Legacy entry point — treat as a bounded, contextless list (no radio).
        playPlaylist(mediaItems, 0, QueueSourceType.FOLDER, null)
    }
    
    /** Materialize the complete source once. Only the service appends recommendations. */
    fun playPlaylist(
        mediaItems: List<MediaItem>,
        startIndex: Int = 0,
        sourceType: QueueSourceType = QueueSourceType.FOLDER,
        sourceId: String? = null,
        shuffle: Boolean = false,
        selectedRow: Boolean = false
    ) {
        if (mediaItems.isEmpty()) return
        val requestedStart = mediaItems.getOrNull(startIndex)
        val playableItems = mediaItems.filterNot(::isCollectionContainerItem)
        if (playableItems.isEmpty()) return
        val adjustedStartIndex = requestedStart?.let { req ->
            playableItems.indexOfFirst { it === req }.takeIf { it >= 0 }
        } ?: startIndex.coerceIn(playableItems.indices)
        ensureServiceStarted()
        resumeAfterRestore = false
        restoreQueueJob?.cancel()

        // Tag every item with a unique queue entry UUID so duplicate songs are distinct entries
        val taggedItems = playableItems.map { it.withQueueEntryId() }
        val effectiveShuffle = shuffle
        userPreferencesManager.shuffleEnabled = effectiveShuffle

        val first = adjustedStartIndex.coerceIn(taggedItems.indices)
        val traversal = if (effectiveShuffle && !selectedRow) taggedItems else QueueSession.startingAt(taggedItems, first)
        val finalQueue = when {
            !effectiveShuffle -> traversal
            selectedRow -> traversal.take(1) + traversal.drop(1).shuffled()
            else -> taggedItems.shuffled()
        }
        val startItem = finalQueue.first()
        val finalStartIndex = 0
        // Only the explicitly selected start item of a playlist/album/mix is a manual play;
        // tracks reached later through natural queue advancement stay automatic.
        markManualPlay(startItem)
        recordTrackPlayForSpeedDial(startItem)

        val isVideo = startItem.isVideo
        queueManager.setContext(
            QueueContext(
                sourceType = sourceType,
                sourceId = sourceId,
                orderedMediaIds = taggedItems.map { it.mediaId },
                startIndex = taggedItems.indexOfFirst { it === startItem },
                selectedRow = selectedRow,
                sessionNonce = if (effectiveShuffle) System.nanoTime() else 0L,
                isVideo = isVideo
            ),
            shuffle = effectiveShuffle,
            source = traversal
        )

        mediaController?.shuffleModeEnabled = false
        _currentPosition.value = 0L
        val prevMediaId = _playbackState.value.nowPlaying.mediaId
        val isTrackSwitch = !prevMediaId.isNullOrBlank() && prevMediaId != startItem.mediaId
        clearPendingSkipDirections()
        _playbackState.value = _playbackState.value.copy(
            isLoadingRadio = false,
            originalQueue = traversal,
            queueItems = finalQueue,
            currentMediaItem = startItem,
            nowPlaying = NowPlayingState(startItem),
            currentIndex = finalStartIndex,
            isPlaying = true,
            shuffleEnabled = effectiveShuffle,
            shuffleModeEnabled = effectiveShuffle,
            transitionDirection = TrackTransitionDirection.forDirectSelection(isTrackSwitch),
            transitionNonce = if (isTrackSwitch) ++transitionNonceCounter else _playbackState.value.transitionNonce
        )

        seenCanonicalIds.clear()

        if (startItem.mediaId.isNotBlank() && startItem.localConfiguration?.uri?.scheme == "youtube") {
            val target = buildTrackTarget(startItem)
            audioStreamRepository.prewarm(startItem.mediaId, target)
            if (!audioStreamRepository.isBackgroundResolvePaused()) {
                com.nocturne.music.core.sources.QualityUpgrade.prewarmNext(startItem.mediaId, target)
            }
        }

        val playAction = { controller: androidx.media3.session.MediaController ->
            controller.volume = 1.0f
            controller.setMediaItems(finalQueue, finalStartIndex, 0L)
            controller.prepare()
            controller.play()
        }

        mediaController?.let(playAction) ?: whenConnected(playAction)
    }

    // Shuffles and apply modes removed.

    fun hasActiveSession(): Boolean {
        val controller = mediaController ?: return false
        return controller.currentMediaItem != null
    }

    fun resumePlayback() {
        ensureServiceStarted()
        val controller = mediaController
        if (controller == null) {
            whenConnected { resumePlayback() }
        } else if (controller.currentMediaItem != null) {
            if (!controller.isPlaying) controller.play()
        } else if (restoreQueueJob?.isActive == true) {
            resumeAfterRestore = true
        } else {
            _playbackState.value.currentMediaItem?.let(::playTrack)
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        when {
            resumeAfterRestore -> resumeAfterRestore = false
            controller?.isPlaying == true -> controller.pause()
            else -> resumePlayback()
        }
    }

    fun seekTo(position: Long) {
        // Optimistic update
        _currentPosition.value = position
        mediaController?.let { controller ->
            controller.seekTo(position)
            if (controller.isPlaying || controller.playWhenReady) {
                startProgressTracker()
            }
        }
        mediaController?.sendCustomCommand(
            SessionCommand("ACTION_SEEK", android.os.Bundle().apply { putLong("position", position) }),
            android.os.Bundle.EMPTY
        )
    }

    /**
     * Synchronously seeds the position flow without issuing an IPC seek command to ExoPlayer.
     * Used during crossfade handoff to avoid stale timestamp leaks.
     */
    fun updatePositionSilently(position: Long) {
        _currentPosition.value = position.coerceAtLeast(0L)
    }

    private fun MediaItem.asManualEntry(): MediaItem {
        val extras = Bundle(mediaMetadata.extras ?: Bundle.EMPTY).apply { putBoolean("isUserQueued", true) }
        return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setExtras(extras).build()).build()
            .withQueueEntryId()
    }

    fun addToQueue(mediaItem: androidx.media3.common.MediaItem) {
        mediaController?.let { controller ->
            val count = controller.mediaItemCount
            val currentIdx = controller.currentMediaItemIndex
            
            val taggedItem = mediaItem.asManualEntry()
            markManualPlay(taggedItem)

            // Find insertion point: append after the last user-queued track (FIFO order)
            var targetIndex = if (currentIdx >= 0) currentIdx + 1 else count
            for (i in (currentIdx + 1) until count) {
                val item = controller.getMediaItemAt(i)
                val isUserQueued = item.mediaMetadata.extras?.getBoolean("isUserQueued") == true
                if (isUserQueued) {
                    targetIndex = i + 1
                } else {
                    break
                }
            }
            
            controller.addMediaItem(targetIndex.coerceAtMost(count), taggedItem)
        }
    }

    private fun resolveTimelineIndex(controller: MediaController, displayIndex: Int): Int? {
        val timeline = controller.currentTimeline
        if (timeline.isEmpty || displayIndex < 0) return null
        if (!controller.shuffleModeEnabled) {
            return displayIndex.takeIf { it < controller.mediaItemCount }
        }
        var idx = timeline.getFirstWindowIndex(true)
        var step = 0
        while (idx != androidx.media3.common.C.INDEX_UNSET && step < timeline.windowCount) {
            if (step == displayIndex) return idx
            idx = timeline.getNextWindowIndex(idx, androidx.media3.common.Player.REPEAT_MODE_OFF, true)
            step++
        }
        return null
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        mediaController?.let { controller ->
            val fromTimeline = resolveTimelineIndex(controller, fromIndex) ?: return@let
            val toTimeline = resolveTimelineIndex(controller, toIndex) ?: return@let
            val count = controller.mediaItemCount
            if (fromTimeline in 0 until count && toTimeline in 0 until count && fromTimeline != toTimeline) {
                controller.moveMediaItem(fromTimeline, toTimeline)
                updateQueue(controller)
                _playbackState.value = _playbackState.value.copy(currentIndex = getShuffledIndex(controller))
            }
        }
    }

    fun removeQueueItem(displayIndex: Int) {
        mediaController?.let { controller ->
            val timelineIdx = resolveTimelineIndex(controller, displayIndex) ?: return@let
            val count = controller.mediaItemCount
            if (timelineIdx in 0 until count && timelineIdx != controller.currentMediaItemIndex) {
                controller.removeMediaItem(timelineIdx)
                updateQueue(controller)
                _playbackState.value = _playbackState.value.copy(currentIndex = getShuffledIndex(controller))
            }
        }
    }

    fun addToQueueNext(mediaItem: androidx.media3.common.MediaItem) {
        mediaController?.let { controller ->
            val nextIndex = if (controller.mediaItemCount > 0) controller.currentMediaItemIndex + 1 else 0
            val tagged = mediaItem.asManualEntry()
            markManualPlay(tagged)
            controller.addMediaItem(nextIndex, tagged)
        }
    }

    fun removeFromQueue(trackId: String) {
        mediaController?.let { controller ->
            val count = controller.mediaItemCount
            for (i in (controller.currentMediaItemIndex + 1) until count) {
                if (controller.getMediaItemAt(i).mediaId == trackId) {
                    controller.removeMediaItem(i)
                    break
                }
            }
        }
    }

    fun skipToQueueItem(index: Int) {
        ensureServiceStarted()
        sendCancelCrossfade()
        _currentPosition.value = 0L
        mediaController?.let { controller ->
            val timelineIndex = resolveTimelineIndex(controller, index)
            if (timelineIndex != null && timelineIndex in 0 until controller.mediaItemCount) {
                val target = controller.getMediaItemAt(timelineIndex)
                markManualPlay(target)
                val prevState = _playbackState.value
                val isTrackSwitch = !prevState.nowPlaying.mediaId.isNullOrBlank() &&
                    prevState.nowPlaying.mediaId != target.mediaId
                val dir = TrackTransitionDirection.forDirectSelection(isTrackSwitch, prevState.transitionDirection)
                clearPendingSkipDirections()
                _playbackState.value = prevState.copy(
                    currentMediaItem = target,
                    nowPlaying = NowPlayingState(target),
                    currentIndex = index,
                    isPlaying = true,
                    transitionDirection = dir,
                    transitionNonce = if (isTrackSwitch) ++transitionNonceCounter else prevState.transitionNonce
                )
                if (target.mediaId.isNotBlank() && target.localConfiguration?.uri?.scheme == "youtube") {
                    val trackTarget = buildTrackTarget(target)
                    audioStreamRepository.prewarm(target.mediaId, trackTarget)
                    if (!audioStreamRepository.isBackgroundResolvePaused()) {
                        com.nocturne.music.core.sources.QualityUpgrade.prewarmNext(target.mediaId, trackTarget)
                    }
                }
                controller.volume = 1.0f
                controller.seekTo(timelineIndex, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    private fun buildTrackTarget(item: MediaItem): com.nocturne.music.core.sources.TrackMatcher.Target {
        val uri = item.localConfiguration?.uri
        val dur = uri?.getQueryParameter("d")?.toIntOrNull()
            ?: item.mediaMetadata.extras?.getInt("durationSeconds")?.takeIf { it > 0 }
            ?: (item.mediaMetadata.extras?.getLong("duration")?.div(1000))?.toInt()?.takeIf { it > 0 }
        return com.nocturne.music.core.sources.TrackMatcher.Target(
            title = item.mediaMetadata.title?.toString().orEmpty(),
            artist = item.mediaMetadata.artist?.toString().orEmpty(),
            durationSec = dur,
            album = item.mediaMetadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            isrc = item.mediaMetadata.extras?.getString("isrc")?.takeIf { it.isNotBlank() },
            albumId = item.mediaMetadata.extras?.getString("albumId")?.takeIf { it.isNotBlank() },
        )
    }

    fun skipToNext() {
        ensureServiceStarted()
        _currentPosition.value = 0L
        val controller = mediaController
        val nextItem = controller?.let { ctrl ->
            val nextIdx = ctrl.nextMediaItemIndex
            if (nextIdx != androidx.media3.common.C.INDEX_UNSET && nextIdx in 0 until ctrl.mediaItemCount) {
                ctrl.getMediaItemAt(nextIdx)
            } else null
        }
        val atPlaylistEnd = queueManager.currentContext()?.continuesAfterPlaylist == true &&
            controller?.hasNextMediaItem() == false
        // A user-pressed Next explicitly chooses the upcoming queue entry.
        markManualPlay(nextItem)
        if (atPlaylistEnd || userPreferencesManager.crossfadeEnabled || userPreferencesManager.automixEnabled) {
            recordPendingSkipDirection(1, nextItem?.mediaId)
            controller?.sendCustomCommand(
                SessionCommand("ACTION_CROSSFADE_SKIP_NEXT", android.os.Bundle.EMPTY),
                android.os.Bundle.EMPTY
            )
        } else {
            crossfadeCoordinator.reset()
            sendCancelCrossfade()
            controller?.let { ctrl ->
                ctrl.volume = 1.0f
                if (ctrl.hasNextMediaItem()) {
                    recordPendingSkipDirection(1, nextItem?.mediaId)
                    ctrl.seekToNextMediaItem()
                }
            }
        }
    }

    fun skipToPrevious(forcePreviousTrack: Boolean = false) {
        ensureServiceStarted()
        val now = System.currentTimeMillis()
        val isRapidPrevious = !forcePreviousTrack && (now - lastPreviousClickTime) < 1200L
        if (!forcePreviousTrack) lastPreviousClickTime = now
        val controller = mediaController ?: return
        val xfade = crossfadeCoordinator.crossfadeState.value
        val isHandedOffMix = xfade.isCrossfading && xfade.progress >= 0.5f
        // The Previous button keeps the standard music-player behavior (restart the current
        // track past 3 s). Swipe-to-previous passes forcePreviousTrack = true so it always asks
        // for the previous queue entry instead of restarting the current song from 0:00.
        val shouldRestartOnly = !forcePreviousTrack && !isHandedOffMix && !isRapidPrevious && controller.currentPosition > 3000L
        val prevItem = if (!shouldRestartOnly) {
            val prevIdx = controller.previousMediaItemIndex
            if (prevIdx != androidx.media3.common.C.INDEX_UNSET && prevIdx in 0 until controller.mediaItemCount) {
                controller.getMediaItemAt(prevIdx)
            } else null
        } else null
        // Switching to the previous queue entry is a manual play; restarting the current song is not.
        markManualPlay(prevItem)
        if (!forcePreviousTrack || prevItem != null) {
            _currentPosition.value = 0L
        }
        recordPendingSkipDirection(if (shouldRestartOnly) 0 else -1, prevItem?.mediaId)
        controller.volume = 1.0f
        val args = Bundle().apply {
            putBoolean(EXTRA_RAPID_PREVIOUS, isRapidPrevious)
            putBoolean(EXTRA_FORCE_PREVIOUS_TRACK, forcePreviousTrack)
        }
        controller.sendCustomCommand(
            SessionCommand(ACTION_CROSSFADE_SKIP_PREVIOUS, Bundle.EMPTY),
            args
        )
    }

    /**
     * Sends ACTION_CANCEL_CROSSFADE to the service so [CrossfadeEngine] can
     * abort any in-flight fade and reset player volumes before the skip completes.
     */
    private fun sendCancelCrossfade() {
        mediaController?.sendCustomCommand(
            SessionCommand(ACTION_CANCEL_CROSSFADE, Bundle.EMPTY),
            Bundle.EMPTY
        )
    }

    private fun tickSleepTimer() {
        if (sleepTimerMode != SleepTimerMode.COUNTDOWN) return
        val remaining = sleepTimerEndAtElapsedMs - SystemClock.elapsedRealtime()
        if (remaining <= 0L) {
            finishSleepTimerAndPause()
            return
        }
        _sleepTimerRemainingMs.value = remaining
        sleepTimerHandler.postDelayed(sleepTimerTick, sleepTimerNextTickDelayMs(remaining))
    }

    private fun clearSleepTimerState() {
        sleepTimerHandler.removeCallbacks(sleepTimerTick)
        sleepTimerMode = SleepTimerMode.OFF
        sleepTimerEndAtElapsedMs = 0L
        sleepTimerEndOfTrackTargetId = null
        _sleepTimerRemainingMs.value = 0L
        _playbackState.value = _playbackState.value.copy(
            sleepTimerActive = false,
            sleepTimerEndOfTrack = false
        )
    }

    private fun finishSleepTimerAndPause() {
        clearSleepTimerState()
        pauseForSleepTimer()
    }

    private fun pauseForSleepTimer() {
        val controller = mediaController
        if (controller != null) {
            try {
                controller.sendCustomCommand(
                    SessionCommand(ACTION_SLEEP_TIMER_PAUSE, Bundle.EMPTY),
                    Bundle.EMPTY
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Sleep timer service pause command failed", t)
            }
            try {
                controller.pause()
            } catch (t: Throwable) {
                Log.w(TAG, "Sleep timer controller pause failed", t)
            }
        } else {
            ensureServiceStarted()
            whenConnected { connected ->
                try {
                    connected.sendCustomCommand(
                        SessionCommand(ACTION_SLEEP_TIMER_PAUSE, Bundle.EMPTY),
                        Bundle.EMPTY
                    )
                } catch (_: Throwable) {
                }
                try {
                    connected.pause()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun startSleepTimer(durationMs: Long) {
        sleepTimerHandler.removeCallbacks(sleepTimerTick)
        if (durationMs <= 0L) {
            clearSleepTimerState()
            return
        }
        sleepTimerMode = SleepTimerMode.COUNTDOWN
        sleepTimerEndOfTrackTargetId = null
        sleepTimerEndAtElapsedMs = SystemClock.elapsedRealtime() + durationMs
        _sleepTimerRemainingMs.value = durationMs
        _playbackState.value = _playbackState.value.copy(
            sleepTimerActive = true,
            sleepTimerEndOfTrack = false
        )
        sleepTimerHandler.post(sleepTimerTick)
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerHandler.removeCallbacks(sleepTimerTick)
        sleepTimerMode = SleepTimerMode.END_OF_TRACK
        sleepTimerEndAtElapsedMs = 0L
        sleepTimerEndOfTrackTargetId = mediaController?.currentMediaItem?.mediaId
            ?: _playbackState.value.currentMediaItem?.mediaId
        _sleepTimerRemainingMs.value = 0L
        _playbackState.value = _playbackState.value.copy(
            sleepTimerActive = true,
            sleepTimerEndOfTrack = true
        )
    }

    fun cancelSleepTimer() {
        clearSleepTimerState()
    }

    fun invalidateStreamCaches() {
        audioStreamRepository.invalidateAll()
    }

    fun reloadCurrentQuality() {
        // Quality change must invalidate cached stream URLs
        audioStreamRepository.invalidateAll()
        mediaController?.let { controller ->
            val currentItem = controller.currentMediaItem ?: return@let
            val mediaId = currentItem.mediaId
            val currentScheme = currentItem.localConfiguration?.uri?.scheme
            if (AudioStreamRepository.isLocalMediaId(mediaId) ||
                currentScheme.equals("content", ignoreCase = true) ||
                currentScheme.equals("file", ignoreCase = true)
            ) {
                return@let
            }
            val wasPlaying = controller.isPlaying || controller.playWhenReady

            val effectiveQuality = userPreferencesManager.effectiveAudioQuality
            val wantsLossless = effectiveQuality == com.nocturne.music.core.settings.AudioQuality.LOSSLESS

            if (!wantsLossless) {
                com.nocturne.music.core.sources.QualityUpgrade.unshelve(mediaId)
                com.nocturne.music.core.sources.QualityUpgrade.clear(mediaId)
                audioStreamRepository.invalidateCache(mediaId)
            }

            val currentReloadUri = currentItem.localConfiguration?.uri?.toString()
            val reloadUri = android.net.Uri.parse(
                PlaybackFallback.reloadYouTubeSourceUri(currentReloadUri, mediaId)
            )
            val targetItem = if (!wantsLossless) {
                currentItem.buildUpon()
                    .setUri(reloadUri)
                    .setMimeType(null)
                    .build()
            } else {
                val shelved = com.nocturne.music.core.sources.QualityUpgrade.forcedStream(mediaId)
                if (shelved != null) {
                    val declaredMime = StreamContainer.manifestServing(mediaId) ?: StreamContainer.manifestMimeOf(shelved.url)
                    currentItem.buildUpon()
                        .setUri(android.net.Uri.parse(shelved.url))
                        .apply { if (declaredMime != null) setMimeType(declaredMime) }
                        .build()
                } else {
                    currentItem.buildUpon()
                        .setUri(reloadUri)
                        .setMimeType(null)
                        .build()
                }
            }

            if (wasPlaying) {
                // Send ACTION_SWAP_VERSION to service for seamless dual-player crossfade
                val swapBundle = android.os.Bundle().apply {
                    putBundle(EXTRA_SWAP_MEDIA_ITEM, targetItem.toBundle())
                    putString("uri", targetItem.localConfiguration?.uri?.toString())
                    putString("mimeType", targetItem.localConfiguration?.mimeType)
                    putString("mediaId", mediaId)
                }
                val command = androidx.media3.session.SessionCommand(ACTION_SWAP_VERSION, android.os.Bundle.EMPTY)
                controller.sendCustomCommand(command, swapBundle)
                NocturneLog.d("PlaybackController", "Requested seamless quality swap for $mediaId (wantsLossless=$wantsLossless)")
            } else {
                val pos = controller.currentPosition.coerceAtLeast(0L)
                val targetIndex = controller.currentMediaItemIndex
                controller.replaceMediaItem(targetIndex, targetItem)
                controller.seekTo(targetIndex, pos)
                controller.prepare()
            }
        }
    }

    fun manualUpgradeQuality() {
        mediaController?.sendCustomCommand(
            androidx.media3.session.SessionCommand(ACTION_MANUAL_QUALITY_UPGRADE, android.os.Bundle.EMPTY),
            android.os.Bundle.EMPTY
        )
    }

    fun revertToOriginalAudio() {
        mediaController?.sendCustomCommand(
            androidx.media3.session.SessionCommand(ACTION_REVERT_ORIGINAL_AUDIO, android.os.Bundle.EMPTY),
            android.os.Bundle.EMPTY
        )
    }

    fun release() {
        mediaController?.let(::recordPosition)
        restoreQueueJob?.cancel()
        resumeAfterRestore = false
        progressJob?.cancel()
        val pending = mediaControllerFuture
        mediaControllerFuture = null
        mediaController = null
        pending?.let { MediaController.releaseFuture(it) }
    }

    /** Player action. Never replace the playing item or seek back to the beginning. */
    fun shuffleUpcoming() {
        val controller = mediaController ?: return
        if (controller.currentMediaItemIndex !in 0 until controller.mediaItemCount) return
        val enabled = !queueManager.isShuffleEnabled()
        queueManager.setShuffleEnabled(enabled)
        userPreferencesManager.shuffleEnabled = enabled
        _playbackState.update { it.copy(shuffleModeEnabled = enabled, shuffleEnabled = enabled) }
        reorderPending(controller, enabled)
        scheduleQueueSave(controller)
    }

    private fun reorderPending(controller: MediaController, shuffle: Boolean) {
        val first = controller.currentMediaItemIndex + 1
        if (first <= 0 || first + 1 >= controller.mediaItemCount) return
        val pending = (first until controller.mediaItemCount).map(controller::getMediaItemAt)
        val ranks = queueManager.sourceItems.withIndex().associate { it.value.queueEntryId() to it.index }
        val ordered = QueueSession.pendingOrder(pending, ranks, shuffle, System.nanoTime()) { it.queueEntryId() }
        if (ordered.indices.any { ordered[it] !== pending[it] }) {
            if (crossfadeCoordinator.crossfadeState.value.isCrossfading) {
                sendCancelCrossfade()
            }
            controller.replaceMediaItems(first, controller.mediaItemCount, ordered)
            updateQueue(controller)
        }
    }

    fun toggleRepeatMode() {
        mediaController?.let { controller ->
            controller.repeatMode = when (controller.repeatMode) {
                androidx.media3.common.Player.REPEAT_MODE_OFF -> androidx.media3.common.Player.REPEAT_MODE_ALL
                androidx.media3.common.Player.REPEAT_MODE_ALL -> androidx.media3.common.Player.REPEAT_MODE_ONE
                else -> androidx.media3.common.Player.REPEAT_MODE_OFF
            }
        }
    }

    private fun resolveActiveTrackIdOnMain(): String? =
        mediaController?.currentMediaItem?.mediaId
            ?: _playbackState.value.currentMediaItem?.mediaId

    private suspend fun fetchEffectiveCanvasUrl(
        title: String,
        artist: String,
        album: String,
    ): String? {
        return try {
            val fetched = spotifyRepository.getCanvasUrl(title, artist, album)
            SpotifyRepository.filterEffectiveCanvasUrl(
                fetched,
                userPreferencesManager.showCanvas,
                userPreferencesManager.prioritizeSpotifyCanvas,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NocturneLog.w(TAG, "Canvas lookup failed cleanly", e)
            null
        }
    }

    companion object {
        const val TAG = "PlaybackController"
        @Volatile
        var instance: PlaybackController? = null
            internal set

        internal fun shouldApplyCanvasResult(
            showCanvas: Boolean,
            expectedTrackId: String?,
            activeTrackId: String?,
        ): Boolean {
            if (!showCanvas) return false
            if (expectedTrackId.isNullOrBlank() || activeTrackId.isNullOrBlank()) return false
            return expectedTrackId == activeTrackId
        }

        internal fun hasMediaItemMetadataChanged(
            nowPlaying: NowPlayingState,
            currentItem: MediaItem?,
            liveItem: MediaItem?,
        ): Boolean {
            if (liveItem == null || liveItem === currentItem) return false
            if (liveItem.mediaId != (currentItem?.mediaId ?: nowPlaying.mediaId)) return true
            val liveTitle = liveItem.mediaMetadata.title?.toString()
            val curTitle = currentItem?.mediaMetadata?.title?.toString() ?: nowPlaying.title
            if (liveTitle != curTitle) return true
            val liveArtist = liveItem.mediaMetadata.artist?.toString()
            val curArtist = currentItem?.mediaMetadata?.artist?.toString() ?: nowPlaying.artist
            if (liveArtist != curArtist) {
                val sameMediaId = liveItem.mediaId == (currentItem?.mediaId ?: nowPlaying.mediaId)
                val repairedOverWeak = sameMediaId &&
                    TrackNormalizer.isWeakArtistName(liveArtist) &&
                    !TrackNormalizer.isWeakArtistName(curArtist)
                if (!repairedOverWeak) return true
            }
            val liveArt = liveItem.mediaMetadata.originalArtworkUriString()
            val curArt = currentItem?.mediaMetadata?.originalArtworkUriString()
            if (curArt != null && liveArt != curArt) return true
            if (curArt == null && liveArt != null && liveArt != nowPlaying.artworkUri) return true
            return false
        }
    }
}

internal data class WidgetRenderKey(
    val mediaId: String?,
    val title: String?,
    val artist: String?,
    val artworkUri: String?,
    val isPlaying: Boolean
)

internal fun PlaybackState.toWidgetRenderKey(): WidgetRenderKey = WidgetRenderKey(
    mediaId = nowPlaying.mediaId,
    title = nowPlaying.title,
    artist = nowPlaying.artist,
    artworkUri = nowPlaying.artworkUri,
    isPlaying = isPlaying
)
