package com.nocturne.music.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nocturne.music.core.data.HistoryRepository
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialPinResult
import com.nocturne.music.core.data.speeddial.SpeedDialRepository
import com.nocturne.music.core.music.MusicService
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.playback.PlaybackController
import com.nocturne.music.core.playback.QueueContext
import com.nocturne.music.core.playback.QueueSourceType
import com.nocturne.music.features.home.data.repository.HomeRepository
import com.nocturne.music.features.home.data.repository.Resource
import com.nocturne.music.features.home.domain.model.HomeShelf
import com.nocturne.music.features.home.domain.model.HomeTrack
import com.nocturne.music.core.data.local.PlaylistTrackEntity
import com.nocturne.music.core.data.local.UserAccountManager
import com.nocturne.music.core.data.repository.DownloadRepository
import com.nocturne.music.core.data.repository.PlaylistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class HomeCategory(
    val name: String,
    val params: String?
)

data class OfflineDownloadedPlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String,
    val tracks: List<PlaylistTrackEntity>
)

sealed class AdvancedHomeUiState {
    object Loading : AdvancedHomeUiState()
    data class CachedDataSuccess(val shelves: List<HomeShelf>, val isFetchingFresh: Boolean) : AdvancedHomeUiState()
    data class FreshDataSuccess(val shelves: List<HomeShelf>) : AdvancedHomeUiState()
    data class Error(val message: String, val cachedShelves: List<HomeShelf>? = null, val confirmedOffline: Boolean = false) : AdvancedHomeUiState()
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val musicService: MusicService,
    private val playbackController: PlaybackController,
    private val downloadRepository: DownloadRepository,
    private val playlistRepository: PlaylistRepository,
    val historyRepository: HistoryRepository,
    val userAccountManager: UserAccountManager,
    private val speedDialRepository: SpeedDialRepository
) : ViewModel() {

    private val defaultCategories = listOf(
        HomeCategory("All", null),
        HomeCategory("Energize", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIBxABSgQICRADSgQIChABSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Workout", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBADSgQIDhABSgQIBxABSgQICRABSgQIChABSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Relax", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIBxADSgQICRABSgQIChABSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Focus", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIBxABSgQICRABSgQIChABSgQIAxABSgQIBhADSgQIBRAB"),
        HomeCategory("Commute", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIBxABSgQICRABSgQIChABSgQIAxADSgQIBhABSgQIBRAB"),
        HomeCategory("Feel good", "ggNCSgQIDBABSgQIDRABSgQICBADSgQIBBABSgQIDhABSgQIBxABSgQICRABSgQIChABSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Party", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhADSgQIBxABSgQICRABSgQIChABSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Romance", "ggNCSgQIDBABSgQIDRADSgQICBABSgQIBBABSgQIDhABSgQIBxABSgQICRABSgQIChABSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Sad", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIBxABSgQICRABSgQIChADSgQIAxABSgQIBhABSgQIBRAB"),
        HomeCategory("Sleep", "ggNCSgQIDBABSgQIDRABSgQICBABSgQIBBABSgQIDhABSgQIBxABSgQICRABSgQIChABSgQIAxABSgQIBhABSgQIBRAD")
    )

    private val _categories = MutableStateFlow(defaultCategories)
    val categories: StateFlow<List<HomeCategory>> = _categories.asStateFlow()

    private val _selectedCategory = MutableStateFlow(defaultCategories[0])
    val selectedCategory: StateFlow<HomeCategory> = _selectedCategory.asStateFlow()

    private val _uiState = MutableStateFlow<AdvancedHomeUiState>(AdvancedHomeUiState.Loading)
    val uiState: StateFlow<AdvancedHomeUiState> = _uiState.asStateFlow()

    val accountState: StateFlow<com.nocturne.music.core.data.local.UserAccount?> = userAccountManager.accountState

    private val _loadingTrackId = MutableStateFlow<String?>(null)
    val loadingTrackId: StateFlow<String?> = _loadingTrackId.asStateFlow()

    private val _currentlyPlayingId = MutableStateFlow<String?>(null)
    val currentlyPlayingId: StateFlow<String?> = _currentlyPlayingId.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    val isOffline: StateFlow<Boolean> = downloadRepository.observeNetworkConnected()
        .map { !it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = !downloadRepository.isNetworkConnected()
        )

    val offlineDownloadedPlaylists: StateFlow<List<OfflineDownloadedPlaylist>> =
        downloadRepository.getDownloadFolders()
            .map { folders ->
                withContext(Dispatchers.IO) {
                    folders.mapNotNull { folder ->
                        val tracks = playlistRepository.getTracksForPlaylistSync(folder.id)
                        if (tracks.isEmpty()) return@mapNotNull null
                        val firstTrackArt = tracks.firstOrNull { track ->
                            downloadRepository.getCompletedLocalArtworkUri(track.videoId) != null ||
                                track.thumbnailUrl.isNotBlank()
                        }?.let { track ->
                            downloadRepository.getCompletedLocalArtworkUri(track.videoId) ?: com.nocturne.music.core.artwork.ArtworkIdentity.sanitizePersistedArtworkUrl(track.thumbnailUrl, track.videoId).orEmpty()
                        }.orEmpty()
                        OfflineDownloadedPlaylist(
                            id = folder.id,
                            name = folder.name,
                            coverUrl = folder.customCoverUri ?: folder.coverArtUrl ?: firstTrackArt,
                            tracks = tracks
                        )
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private var homeContinuation: String? = null
    private var lastRequestedToken: String? = null
    private var lastLoadMoreTime: Long = 0L
    private val homeSeenTitles = mutableSetOf<String>()

    val playbackState = playbackController.playbackState

    /** Ranked Speed dial tiles (pinned first, then recent/frequent listening). */
    val speedDialEntries: StateFlow<List<SpeedDialEntry>> = speedDialRepository.entries

    /** Source identity of the active playback queue, used to highlight its Speed dial tile. */
    val activeQueueContext: StateFlow<QueueContext?> = playbackController.activeQueueContext

    /** Live playback position for the compact Continue Listening section. */
    val currentPosition: StateFlow<Long> = playbackController.currentPosition

    /**
     * Local collections used by the editorial "Made for You" shelf. Derived from the existing
     * playlist store and seeded from real track artwork when a playlist has no explicit cover.
     */
    private val libraryCollections: StateFlow<List<HomeCollectionSnapshot>> =
        playlistRepository.allPlaylists
            .map { playlists ->
                withContext(Dispatchers.IO) {
                    val snapshots = ArrayList<HomeCollectionSnapshot>(minOf(playlists.size, 24))
                    for (playlist in playlists.take(24)) {
                        if (playlist.trackCount <= 0) continue
                        val isArtistFavorite = playlist.spotifyPlaylistId
                            ?.startsWith(PlaylistRepository.ARTIST_FAVORITE_PREFIX) == true
                        val explicitArtwork = playlist.customCoverUri?.takeIf { it.isNotBlank() }
                            ?: playlist.coverArtUrl
                                ?.split(",")
                                ?.asSequence()
                                ?.map { it.trim() }
                                ?.firstOrNull { it.isNotBlank() }
                        val artwork = explicitArtwork ?: playlistRepository
                            .getTracksForPlaylistSync(playlist.id)
                            .firstOrNull { it.thumbnailUrl.isNotBlank() }
                            ?.thumbnailUrl
                            .orEmpty()
                        snapshots += HomeCollectionSnapshot(
                            id = playlist.id,
                            name = playlist.name,
                            isLikedSongs = playlist.isLikedSongs,
                            isArtistFavorite = isArtistFavorite,
                            trackCount = playlist.trackCount,
                            artworkUrl = artwork,
                            lastPlayedTimestamp = playlist.lastPlayedTimestamp,
                        )
                    }
                    snapshots
                }
            }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    /**
     * Editorial Home composition over the existing offline-first shelves, listening history,
     * speed dial and local collections. Pure computation; performs no network I/O.
     */
    val editorial: StateFlow<HomeEditorial> = combine(
        uiState,
        historyRepository.history,
        speedDialEntries,
        libraryCollections,
    ) { state, history, speedDial, collections ->
        val shelves = when (state) {
            is AdvancedHomeUiState.FreshDataSuccess -> state.shelves
            is AdvancedHomeUiState.CachedDataSuccess -> state.shelves
            is AdvancedHomeUiState.Error -> state.cachedShelves.orEmpty()
            is AdvancedHomeUiState.Loading -> emptyList()
        }
        HomeEditorialComposer.compose(
            shelves = shelves,
            history = history,
            speedDialEntries = speedDial,
            playlists = collections,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeEditorial(),
        )

    /** Toggles playback for the compact Continue Listening card, reusing the existing controller. */
    fun togglePlayPause() {
        playbackController.togglePlayPause()
    }

    fun toggleSpeedDialPin(entry: SpeedDialEntry, onResult: (SpeedDialPinResult) -> Unit = {}) {
        viewModelScope.launch {
            try {
                onResult(speedDialRepository.togglePin(entry))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                com.nocturne.music.core.utils.NocturneLog.w("HomeViewModel", "Speed dial pin update failed", e)
            }
        }
    }

    /** Starts a track tile immediately, in place, without navigating to the player screen. */
    fun playSpeedDialTrack(entry: SpeedDialEntry, onTrackStart: () -> Unit, onError: (String) -> Unit) {
        playTrack(
            track = HomeTrack(
                videoId = entry.id,
                title = entry.title,
                artist = "",
                thumbnailUrl = entry.artworkUrl,
                durationSeconds = 0,
                isOfficial = true,
                type = "song",
                browseId = null
            ),
            onTrackStart = onTrackStart,
            onError = onError
        )
    }

    init {
        viewModelScope.launch {
            playbackController.playbackState.collect { state ->
                val mediaId = state.currentMediaItem?.mediaId
                if (mediaId != null) {
                    _currentlyPlayingId.value = mediaId
                }
            }
        }
        loadHomeData()
        viewModelScope.launch {
            // Re-fetch only on actual sign-in / sign-out transitions, not avatar metadata refreshes
            userAccountManager.accountState
                .drop(1)
                .distinctUntilChanged { old, new -> old?.cookie == new?.cookie }
                .collect { loadHomeData() }
        }
        viewModelScope.launch {
            isOffline
                .drop(1)
                .distinctUntilChanged()
                .collect { offline ->
                    if (!offline) {
                        loadHomeData()
                    }
                }
        }
    }

    private var homeLoadJob: Job? = null

    fun selectCategory(category: HomeCategory) {
        val allCategory = _categories.value.firstOrNull() ?: defaultCategories[0]
        if (_selectedCategory.value == category) {
            if (category != allCategory) {
                _selectedCategory.value = allCategory
                loadHomeData(categoryParams = null, categoryLabel = null)
            }
            return
        }
        _selectedCategory.value = category
        loadHomeData(
            categoryParams = category.params,
            categoryLabel = category.name.takeUnless { category == allCategory }
        )
    }

    /**
     * Triggers the offline-first repository. 
     * Handles the complex state machine to ensure the user never sees a blank screen if cache exists.
     */
    fun loadHomeData(
        authToken: String? = null,
        categoryParams: String? = _selectedCategory.value.params,
        categoryLabel: String? = _selectedCategory.value.name.takeUnless { it == "All" }
    ) {
        homeContinuation = null
        lastRequestedToken = null
        lastLoadMoreTime = 0L
        homeSeenTitles.clear()
        homeLoadJob?.cancel()
        homeLoadJob = homeRepository.getHomeFeed(
            authToken = authToken,
            filterParams = categoryParams,
            categoryLabel = categoryLabel
        ).onEach { resource ->
            when (resource) {
                is Resource.Loading -> {
                    val data = resource.data?.shelves
                    if (!data.isNullOrEmpty()) {
                        _uiState.value = AdvancedHomeUiState.CachedDataSuccess(
                            shelves = data,
                            isFetchingFresh = true
                        )
                    } else {
                        _uiState.value = AdvancedHomeUiState.Loading
                    }
                }
                is Resource.Success -> {
                    homeContinuation = resource.data.continuationToken
                    resource.data.shelves.forEach { homeSeenTitles.add(it.title.lowercase().trim()) }
                    if (categoryParams == null && resource.data.chips.isNotEmpty()) {
                        val liveChips = resource.data.chips
                            .filter { it.title.isNotBlank() && !it.params.isNullOrBlank() }
                            .map { HomeCategory(it.title, it.params) }
                        if (liveChips.isNotEmpty()) {
                            val seen = hashSetOf("all")
                            val merged = buildList {
                                add(defaultCategories[0])
                                (liveChips + defaultCategories.drop(1)).forEach { chip ->
                                    if (seen.add(chip.name.lowercase().trim())) add(chip)
                                }
                            }
                            _categories.value = merged
                        }
                    }
                    _uiState.value = AdvancedHomeUiState.FreshDataSuccess(shelves = resource.data.shelves)
                }
                is Resource.Error -> {
                    val data = resource.data?.shelves
                    _uiState.value = AdvancedHomeUiState.Error(
                        message = resource.message,
                        cachedShelves = data,
                        confirmedOffline = resource.confirmedOffline,
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun loadMoreHome() {
        val token = homeContinuation ?: return
        if (_isLoadingMore.value) return
        if (token == lastRequestedToken) return

        val now = System.currentTimeMillis()
        if (now - lastLoadMoreTime < 350L) return

        lastLoadMoreTime = now
        lastRequestedToken = token
        _isLoadingMore.value = true

        viewModelScope.launch {
            try {
                val feedResult = homeRepository.loadMoreHome(token)
                val currentShelves = when (val state = _uiState.value) {
                    is AdvancedHomeUiState.FreshDataSuccess -> state.shelves
                    is AdvancedHomeUiState.CachedDataSuccess -> state.shelves
                    else -> emptyList()
                }

                val addedShelves = feedResult.shelves.filter { shelf ->
                    val norm = shelf.title.lowercase().trim()
                    norm.isNotEmpty() && homeSeenTitles.add(norm)
                }

                homeContinuation = feedResult.continuationToken.takeIf { addedShelves.isNotEmpty() }
                if (addedShelves.isNotEmpty()) {
                    _uiState.value = AdvancedHomeUiState.FreshDataSuccess(currentShelves + addedShelves)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                com.nocturne.music.core.utils.NocturneLog.e("HomeViewModel", "Safe catch during pagination", e)
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun playTrack(track: HomeTrack, onTrackStart: () -> Unit, onError: (String) -> Unit) {
        if (com.nocturne.music.core.data.repository.AudioStreamRepository.isCollectionBrowseId(track.videoId) ||
            track.type in setOf("album", "playlist", "artist")
        ) {
            _currentlyPlayingId.value = null
            _loadingTrackId.value = null
            onError("Open this item to view its tracks.")
            return
        }
        _currentlyPlayingId.value = track.videoId
        _loadingTrackId.value = track.videoId
        viewModelScope.launch {
            try {
                val searchResult = SearchResult(
                    videoId = track.videoId,
                    title = track.title,
                    uploader = track.artist,
                    thumbnailUrl = track.thumbnailUrl,
                    type = track.type
                )
                val mediaItem = musicService.buildMediaItem(searchResult)
                playbackController.playTrack(mediaItem)
                onTrackStart()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _currentlyPlayingId.value = null
                onError(e.message ?: "Playback error")
            } finally {
                _loadingTrackId.value = null
            }
        }
    }

    fun playPlaylist(tracks: List<HomeTrack>, startIndex: Int, onTrackStart: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val track = tracks.getOrNull(startIndex) ?: return@launch
            val playableTracks = tracks.filterNot {
                com.nocturne.music.core.data.repository.AudioStreamRepository.isCollectionBrowseId(it.videoId) ||
                    it.type in setOf("album", "playlist", "artist")
            }
            if (playableTracks.isEmpty()) {
                onError("Unable to stream this track. Please try another.")
                return@launch
            }
            val mappedStartIndex = playableTracks.indexOfFirst { it.videoId == track.videoId }.takeIf { it >= 0 } ?: 0
            val startTrack = playableTracks[mappedStartIndex]
            _currentlyPlayingId.value = startTrack.videoId
            _loadingTrackId.value = startTrack.videoId
            try {
                val mediaItems = playableTracks.map { t ->
                    val searchResult = SearchResult(
                        videoId = t.videoId,
                        title = t.title,
                        uploader = t.artist,
                        thumbnailUrl = com.nocturne.music.core.artwork.ArtworkIdentity.sanitizePersistedArtworkUrl(t.thumbnailUrl, t.videoId).orEmpty(),
                        type = t.type
                    )
                    musicService.buildMediaItem(searchResult)
                }
                
                if (mediaItems.isNotEmpty()) {
                    playbackController.playPlaylist(
                        mediaItems = mediaItems,
                        startIndex = mappedStartIndex,
                        sourceType = QueueSourceType.HOME_FEED,
                        sourceId = startTrack.videoId
                    )
                    onTrackStart()
                } else {
                    onError("Unable to stream this track. Please try another.")
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                onError(e.message ?: "Playback error")
            } finally {
                _loadingTrackId.value = null
            }
        }
    }

    fun playDownloadedPlaylist(folder: OfflineDownloadedPlaylist, startIndex: Int = 0) {
        if (folder.tracks.isEmpty()) return
        val clampedStart = startIndex.coerceIn(0, folder.tracks.lastIndex)
        viewModelScope.launch {
            val mediaItems = withContext(Dispatchers.IO) {
                folder.tracks.map { t ->
                    musicService.buildMediaItem(
                        SearchResult(
                            videoId = t.videoId,
                            title = t.title,
                            uploader = t.artist,
                            thumbnailUrl = com.nocturne.music.core.artwork.ArtworkIdentity.sanitizePersistedArtworkUrl(t.thumbnailUrl, t.videoId).orEmpty()
                        ),
                        preferLocalDownload = true
                    )
                }
            }
            if (mediaItems.isNotEmpty()) {
                playbackController.playPlaylist(
                    mediaItems = mediaItems,
                    startIndex = clampedStart,
                    sourceType = QueueSourceType.PLAYLIST,
                    sourceId = folder.id.toString()
                )
            }
        }
    }
}
