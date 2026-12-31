package com.nocturne.music.features.home

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.components.FluidPullRefreshIndicator
import com.nocturne.music.core.components.TrackActionRow
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialArtShape
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialEmptyState
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.data.speeddial.SpeedDialType
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import com.nocturne.music.features.home.domain.model.HomeTrack
import kotlinx.coroutines.launch

private fun HomeTrack.toSearchResult(): SearchResult = SearchResult(
    videoId = videoId,
    title = title,
    uploader = artist,
    thumbnailUrl = editorialArtworkUrl(thumbnailUrl),
    type = type.ifBlank { "song" },
    durationSeconds = durationSeconds,
)

/**
 * Listen Now ("Home"): the primary listening surface.
 *
 * A minimalist editorial feed built entirely from the existing HomeViewModel pipeline —
 * offline-first shelves, actual listening history, speed dial, local playlists and playback
 * state. No new network calls or fabricated statistics are introduced here.
 */
@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ListenNowScreen(
    onTrackLoadingChanged: (Boolean) -> Unit = {},
    onArtistNavigate: (String) -> Unit = {},
    onAlbumNavigate: (String) -> Unit = {},
    onPlaylistNavigate: (String) -> Unit = {},
    onLikedSongsNavigate: () -> Unit = {},
    onDownloadedPlaylistNavigate: (Long) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onBrowseClick: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editorial by viewModel.editorial.collectAsStateWithLifecycle()
    val account by viewModel.accountState.collectAsStateWithLifecycle()
    val currentlyPlayingId by viewModel.currentlyPlayingId.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val offlineDownloadedPlaylists by viewModel.offlineDownloadedPlaylists.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var actionTrack by remember { mutableStateOf<HomeTrack?>(null) }
    val seenSections = remember { mutableSetOf<String>() }

    val isRefreshing = uiState is AdvancedHomeUiState.Loading ||
        (uiState as? AdvancedHomeUiState.CachedDataSuccess)?.isFetchingFresh == true
    val hasContent = editorial.hasContent ||
        (isOffline && offlineDownloadedPlaylists.isNotEmpty())
    val activeTrackId = playbackState.nowPlaying.mediaId
        ?: playbackState.currentMediaItem?.mediaId
        ?: currentlyPlayingId

    fun showError(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun playHomeTrack(track: HomeTrack) {
        onTrackLoadingChanged(true)
        viewModel.playTrack(
            track = track,
            onTrackStart = { onTrackLoadingChanged(false) },
            onError = { message ->
                onTrackLoadingChanged(false)
                showError(message)
            },
        )
    }

    val handleTrackClick: (HomeTrack) -> Unit = { track ->
        val targetId = track.browseId ?: track.videoId
        when {
            targetId == "VLLM" || targetId == "LM" -> onLikedSongsNavigate()
            track.type == "artist" || targetId.startsWith("UC") || targetId.startsWith("FEmusic_artist") ->
                onArtistNavigate(targetId)
            track.type in setOf("playlist", "chart", "radio", "mix") ||
                targetId.startsWith("VL") || targetId.startsWith("PL") || targetId.startsWith("RD") ->
                onPlaylistNavigate(targetId)
            track.type in setOf("album", "single", "ep") ||
                targetId.startsWith("MPRE") || targetId.startsWith("OLAK") -> onAlbumNavigate(targetId)
            track.videoId.isNotBlank() -> playHomeTrack(track)
        }
    }

    val handleHotPickClick: (HomeHotPickCard) -> Unit = { card ->
        if (card.tracks.isNotEmpty()) {
            onTrackLoadingChanged(true)
            viewModel.playPlaylist(
                tracks = card.tracks,
                startIndex = 0,
                onTrackStart = { onTrackLoadingChanged(false) },
                onError = { message ->
                    onTrackLoadingChanged(false)
                    showError(message)
                },
            )
        }
    }

    val handleRecentClick: (HomeRecentItem) -> Unit = { item ->
        when (item.type) {
            SpeedDialType.TRACK -> item.track?.let(::playHomeTrack)
            SpeedDialType.ALBUM -> onAlbumNavigate(item.id)
            SpeedDialType.ARTIST -> onArtistNavigate(item.id)
            SpeedDialType.PLAYLIST, SpeedDialType.RADIO -> onPlaylistNavigate(item.id)
        }
    }

    val handleMadeForYouClick: (HomeMadeForYouItem) -> Unit = { item ->
        when (item.kind) {
            HomeCollectionKind.LIKED_SONGS -> onLikedSongsNavigate()
            HomeCollectionKind.PLAYLIST, HomeCollectionKind.ARTIST_MIX ->
                item.playlistId?.let(onDownloadedPlaylistNavigate)
            HomeCollectionKind.SHELF_MIX -> {
                if (item.tracks.isNotEmpty()) {
                    onTrackLoadingChanged(true)
                    viewModel.playPlaylist(
                        tracks = item.tracks,
                        startIndex = 0,
                        onTrackStart = { onTrackLoadingChanged(false) },
                        onError = { message ->
                            onTrackLoadingChanged(false)
                            showError(message)
                        },
                    )
                }
            }
        }
    }

    val handleArtistClick: (HomeArtistItem) -> Unit = { artist ->
        val target = artist.browseId?.takeIf { it.isNotBlank() } ?: artist.name
        onArtistNavigate(Uri.encode(target))
    }

    var manualRefreshVisible by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullRefreshState(
        refreshing = isRefreshing,
        onRefresh = {
            manualRefreshVisible = true
            viewModel.loadHomeData()
        },
    )
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) manualRefreshVisible = false
    }

    LaunchedEffect(listState, isLoadingMore) {
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && last >= total - 4
        }.collect { nearEnd ->
            if (nearEnd && !isLoadingMore) viewModel.loadMoreHome()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorialColors.canvas)
            .statusBarsPadding()
            .landscapeSafeHorizontalPadding()
            .pullRefresh(pullRefreshState),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 212.dp),
        ) {
            item(key = "home_header") {
                HomeHeader(
                    avatarUrl = account?.avatarUrl,
                    onProfileClick = onProfileClick,
                )
            }

            if (isOffline) {
                item(key = "home_offline_pill") {
                    HomeOfflinePill(
                        downloadedPlaylists = offlineDownloadedPlaylists.size,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }

            if (!hasContent && uiState is AdvancedHomeUiState.Loading) {
                item(key = "home_skeleton") {
                    HomeSkeleton()
                }
            } else if (!hasContent) {
                val errorState = uiState as? AdvancedHomeUiState.Error
                item(key = "home_empty") {
                    Spacer(Modifier.height(24.dp))
                    if (errorState != null) {
                        val offlineStyle = isOffline || errorState.confirmedOffline
                        EditorialEmptyState(
                            icon = Icons.Rounded.Search,
                            title = if (offlineStyle) "You're offline" else "Couldn't load your Home",
                            message = errorState.message
                                .takeIf { it.isNotBlank() && !it.equals("Offline", ignoreCase = true) }
                                ?: if (offlineStyle) {
                                    "Check your connection and try again. Your downloads are always available in Library."
                                } else {
                                    "Check your connection and try again."
                                },
                            actionLabel = "Try again",
                            onAction = { viewModel.loadHomeData() },
                        )
                    } else {
                        EditorialEmptyState(
                            icon = Icons.Rounded.Search,
                            title = "Find your next favourite",
                            message = "Play something you love or explore Browse. Your picks will adapt as you listen.",
                            actionLabel = "Browse",
                            onAction = onBrowseClick,
                        )
                    }
                }
            } else {
                editorial.hotPicks?.let { picks ->
                    item(key = "home_hot_picks") {
                        HomeSectionReveal("hot_picks", seenSections) {
                            Spacer(Modifier.height(22.dp))
                            HomeHotPicksSection(
                                picks = picks,
                                activeTrackId = activeTrackId,
                                isPlaying = playbackState.isPlaying,
                                onPickClick = handleHotPickClick,
                                onPickLongClick = { card -> actionTrack = card.tracks.firstOrNull() },
                            )
                        }
                    }
                }

                if (editorial.recentlyPlayed.isNotEmpty()) {
                    item(key = "home_recently_played") {
                        HomeSectionReveal("recently_played", seenSections) {
                            Spacer(Modifier.height(32.dp))
                            HomeRecentlyPlayedSection(
                                items = editorial.recentlyPlayed,
                                activeTrackId = activeTrackId,
                                isPlaying = playbackState.isPlaying,
                                onItemClick = handleRecentClick,
                            )
                        }
                    }
                }

                if (editorial.madeForYou.isNotEmpty()) {
                    item(key = "home_made_for_you") {
                        HomeSectionReveal("made_for_you", seenSections) {
                            Spacer(Modifier.height(32.dp))
                            HomeMadeForYouSection(
                                items = editorial.madeForYou,
                                onItemClick = handleMadeForYouClick,
                            )
                        }
                    }
                }

                if (editorial.favouriteArtists.isNotEmpty()) {
                    item(key = "home_favourite_artists") {
                        HomeSectionReveal("favourite_artists", seenSections) {
                            Spacer(Modifier.height(32.dp))
                            HomeFavouriteArtistsSection(
                                artists = editorial.favouriteArtists,
                                onArtistClick = handleArtistClick,
                            )
                        }
                    }
                }

                if (editorial.albumsYouMightLike.isNotEmpty()) {
                    item(key = "home_albums") {
                        HomeSectionReveal("albums", seenSections) {
                            Spacer(Modifier.height(32.dp))
                            HomeAlbumsSection(
                                albums = editorial.albumsYouMightLike,
                                subtitle = editorial.albumsSubtitle,
                                onAlbumClick = onAlbumNavigate,
                            )
                        }
                    }
                }

                if (playbackState.currentMediaItem != null) {
                    item(key = "home_continue_listening") {
                        HomeSectionReveal("continue_listening", seenSections) {
                            HomeContinueListeningSection(
                                playbackState = playbackState,
                                positionFlow = viewModel.currentPosition,
                                onTogglePlayPause = viewModel::togglePlayPause,
                            )
                        }
                    }
                }

                if (isOffline && offlineDownloadedPlaylists.isNotEmpty()) {
                    item(key = "home_offline_downloads") {
                        HomeSectionReveal("offline_downloads", seenSections) {
                            Spacer(Modifier.height(32.dp))
                            HomeOfflineDownloadsSection(
                                downloads = offlineDownloadedPlaylists,
                                onOpen = onDownloadedPlaylistNavigate,
                                onPlay = { folder -> viewModel.playDownloadedPlaylist(folder) },
                            )
                        }
                    }
                }

                if (isLoadingMore) {
                    item(key = "home_loading_more") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = EditorialColors.accent,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Loading more", style = EditorialType.caption)
                        }
                    }
                }
            }
        }

        // Auto-refresh of cached content is silent; only show the badge after a manual pull.
        if (hasContent && manualRefreshVisible) {
            FluidPullRefreshIndicator(
                refreshing = isRefreshing,
                state = pullRefreshState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
                color = EditorialColors.accent,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 172.dp, start = 16.dp, end = 16.dp),
        )
    }

    actionTrack?.let { track ->
        TrackQuickActionsSheet(
            track = track,
            onDismiss = { actionTrack = null },
            onPlay = {
                actionTrack = null
                handleTrackClick(track)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackQuickActionsSheet(
    track: HomeTrack,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EditorialColors.surfaceElevated,
        contentColor = EditorialColors.textPrimary,
        // The app's Material3 shape scale maps extraLarge to a full pill; give the sheet a
        // conventional rounded top so the header and actions stay inside their bounds.
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(EditorialColors.textTertiary.copy(alpha = 0.45f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EditorialArtwork(
                    model = editorialArtworkUrl(track.thumbnailUrl),
                    contentDescription = track.title,
                    shape = EditorialArtShape,
                    modifier = Modifier.size(56.dp),
                    showHairline = false,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = EditorialType.trackTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist.ifBlank { "Unknown artist" },
                        style = EditorialType.trackSubtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(EditorialColors.accent)
                        .clickable(onClick = onPlay)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Play",
                        style = EditorialType.caption.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                TrackActionRow(
                    track = track.toSearchResult(),
                    iconSize = 21.dp,
                    spacing = 16.dp,
                    showLikeButton = true,
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
