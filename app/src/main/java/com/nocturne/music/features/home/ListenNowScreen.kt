package com.nocturne.music.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.components.FluidPullRefreshIndicator
import com.nocturne.music.core.components.TrackActionRow
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialArtworkCard
import com.nocturne.music.core.components.editorial.EditorialArtShape
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialEmptyState
import com.nocturne.music.core.components.editorial.EditorialHeroCard
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialSkeletonBox
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.data.speeddial.SpeedDialEntry
import com.nocturne.music.core.data.speeddial.SpeedDialType
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import com.nocturne.music.features.home.domain.model.HomeShelf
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

private val HomeTrack.isArtistArtwork: Boolean
    get() = type == "artist" || videoId.startsWith("UC") || (browseId?.startsWith("UC") == true)

private val HomeTrack.isPlayableTrack: Boolean
    get() = videoId.isNotBlank() && type !in setOf("album", "single", "ep", "playlist", "artist", "chart", "radio", "mix") &&
        !videoId.startsWith("MPRE") && !videoId.startsWith("OLAK") && !videoId.startsWith("VL") && !videoId.startsWith("PL")

private fun speedDialSubtitle(type: SpeedDialType): String = when (type) {
    SpeedDialType.TRACK -> "Song"
    SpeedDialType.ALBUM -> "Album"
    SpeedDialType.PLAYLIST -> "Playlist"
    SpeedDialType.ARTIST -> "Artist"
    SpeedDialType.RADIO -> "Radio"
}

/**
 * Listen Now: the primary listening surface.
 *
 * Uses the existing HomeViewModel data pipeline (recommendations, history-backed speed dial,
 * categories and playback) and only changes the presentation layer.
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
    val account by viewModel.accountState.collectAsStateWithLifecycle()
    val loadingTrackId by viewModel.loadingTrackId.collectAsStateWithLifecycle()
    val currentlyPlayingId by viewModel.currentlyPlayingId.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val offlineDownloadedPlaylists by viewModel.offlineDownloadedPlaylists.collectAsStateWithLifecycle()
    val speedDialEntries by viewModel.speedDialEntries.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var actionTrack by remember { mutableStateOf<HomeTrack?>(null) }

    val currentShelves: List<HomeShelf> = remember(uiState) {
        when (val state = uiState) {
            is AdvancedHomeUiState.FreshDataSuccess -> state.shelves
            is AdvancedHomeUiState.CachedDataSuccess -> state.shelves
            is AdvancedHomeUiState.Error -> state.cachedShelves.orEmpty()
            is AdvancedHomeUiState.Loading -> emptyList()
        }
    }
    val isRefreshing = uiState is AdvancedHomeUiState.Loading ||
        (uiState as? AdvancedHomeUiState.CachedDataSuccess)?.isFetchingFresh == true

    LaunchedEffect(selectedCategory) {
        runCatching { listState.scrollToItem(0) }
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

    fun showError(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun playTrack(track: HomeTrack) {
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
            track.videoId.isNotBlank() -> playTrack(track)
        }
    }

    val handleSpeedDialClick: (SpeedDialEntry) -> Unit = { entry ->
        when (entry.type) {
            SpeedDialType.TRACK -> {
                onTrackLoadingChanged(true)
                viewModel.playSpeedDialTrack(
                    entry = entry,
                    onTrackStart = { onTrackLoadingChanged(false) },
                    onError = { message ->
                        onTrackLoadingChanged(false)
                        showError(message)
                    },
                )
            }
            SpeedDialType.ALBUM -> onAlbumNavigate(entry.id)
            SpeedDialType.ARTIST -> onArtistNavigate(entry.id)
            SpeedDialType.PLAYLIST, SpeedDialType.RADIO -> onPlaylistNavigate(entry.id)
        }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorialColors.canvas)
            .statusBarsPadding()
            .landscapeSafeHorizontalPadding()
            .pullRefresh(pullRefreshState),
    ) {
        val hasContent = currentShelves.isNotEmpty() || speedDialEntries.isNotEmpty() ||
            (isOffline && offlineDownloadedPlaylists.isNotEmpty())
        val errorState = uiState as? AdvancedHomeUiState.Error

        if (hasContent || uiState is AdvancedHomeUiState.Loading) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = 212.dp),
            ) {
                item(key = "listen_now_header") {
                    ListenNowHeader(
                        avatarUrl = account?.avatarUrl,
                        onProfileClick = onProfileClick,
                    )
                }

                if (categories.isNotEmpty()) {
                    item(key = "listen_now_categories") {
                        CategoryPillsRow(
                            categories = categories,
                            selectedName = selectedCategory.name,
                            onSelect = { viewModel.selectCategory(it) },
                        )
                    }
                }

                if (isOffline && offlineDownloadedPlaylists.isNotEmpty()) {
                    item(key = "offline_banner") {
                        OfflineBanner(
                            count = offlineDownloadedPlaylists.size,
                            modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal, vertical = 6.dp),
                        )
                    }
                }

                if (uiState is AdvancedHomeUiState.Loading && currentShelves.isEmpty() && speedDialEntries.isEmpty()) {
                    item(key = "listen_now_loading") {
                        ListenNowSkeleton()
                    }
                } else {
                    if (speedDialEntries.isNotEmpty()) {
                        item(key = "recently_played") {
                            SpeedDialGrid(
                                entries = speedDialEntries.take(6),
                                activeTrackId = playbackState.nowPlaying.mediaId ?: playbackState.currentMediaItem?.mediaId,
                                onClick = handleSpeedDialClick,
                            )
                        }
                    }

                    if (isOffline && offlineDownloadedPlaylists.isNotEmpty()) {
                        item(key = "offline_downloads_header") {
                            Spacer(Modifier.height(20.dp))
                            EditorialSectionHeader(
                                title = "Your Downloads",
                                subtitle = "Ready without a connection",
                            )
                        }
                        item(key = "offline_downloads_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                                horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
                                modifier = Modifier.padding(top = 12.dp),
                            ) {
                                itemsIndexed(
                                    items = offlineDownloadedPlaylists,
                                    key = { _, folder -> "offline_${folder.id}" },
                                ) { _, folder ->
                                    EditorialArtworkCard(
                                        title = folder.name,
                                        subtitle = if (folder.tracks.size == 1) "1 song" else "${folder.tracks.size} songs",
                                        artworkModel = folder.coverUrl.takeIf { it.isNotBlank() },
                                        onClick = { onDownloadedPlaylistNavigate(folder.id) },
                                        onLongClick = {
                                            viewModel.playDownloadedPlaylist(folder)
                                        },
                                        modifier = Modifier.width(EditorialDimens.cardWidth),
                                    )
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = currentShelves,
                        key = { index, shelf -> "shelf_${shelf.id}_${shelf.title}_$index" },
                    ) { index, shelf ->
                        if (index == 0) {
                            HeroShelfSection(
                                shelf = shelf,
                                onTrackClick = handleTrackClick,
                            )
                        } else {
                            StandardShelfSection(
                                shelf = shelf,
                                playingTrackId = currentlyPlayingId ?: playbackState.nowPlaying.mediaId,
                                isPlaying = playbackState.isPlaying,
                                onTrackClick = handleTrackClick,
                                onTrackLongClick = { actionTrack = it },
                            )
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "listen_now_loading_more") {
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
        }

        if (!hasContent && uiState is AdvancedHomeUiState.Error) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                ListenNowHeader(
                    avatarUrl = account?.avatarUrl,
                    onProfileClick = onProfileClick,
                )
                EditorialEmptyState(
                    icon = Icons.Rounded.Refresh,
                    title = if (isOffline) "You're offline" else "Couldn't load Listen Now",
                    message = errorState?.message?.takeIf { it.isNotBlank() }
                        ?: "Check your connection and try again. Your downloads are always available in Library.",
                    actionLabel = "Try again",
                    onAction = { viewModel.loadHomeData() },
                    modifier = Modifier.weight(1f),
                )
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
                .padding(bottom = 188.dp, start = 16.dp, end = 16.dp),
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

@Composable
private fun ListenNowHeader(
    avatarUrl: String?,
    onProfileClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .padding(top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Listen Now",
                style = EditorialType.pageTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Made for you, refreshed every day",
                style = EditorialType.cardSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                EditorialArtwork(
                    model = avatarUrl,
                    contentDescription = "Open Settings and profile",
                    shape = CircleShape,
                    modifier = Modifier.fillMaxSize(),
                    placeholderIcon = Icons.Rounded.Person,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(EditorialColors.fill),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Open Settings and profile",
                        tint = EditorialColors.textPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPillsRow(
    categories: List<HomeCategory>,
    selectedName: String,
    onSelect: (HomeCategory) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(
            items = categories,
            key = { index, category -> "category_${category.name}_$index" },
        ) { _, category ->
            val selected = category.name == selectedName
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) EditorialColors.textPrimary else EditorialColors.fill)
                    .clickable { onSelect(category) }
                    .padding(horizontal = 15.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = category.name,
                    style = EditorialType.caption.copy(
                        color = if (selected) EditorialColors.onPrimary else EditorialColors.textPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OfflineBanner(count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EditorialColors.surfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (count == 1) "Offline · 1 downloaded playlist available" else "Offline · $count downloaded playlists available",
            style = EditorialType.caption.copy(color = EditorialColors.textPrimary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpeedDialGrid(
    entries: List<SpeedDialEntry>,
    activeTrackId: String?,
    onClick: (SpeedDialEntry) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 10.dp)) {
        EditorialSectionHeader(
            title = "Recently Played",
            subtitle = "Picked up from your listening history",
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            entries.chunked(2).forEachIndexed { rowIndex, rowEntries ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    rowEntries.forEach { entry ->
                        val isActive = entry.type == SpeedDialType.TRACK && entry.id == activeTrackId
                        EditorialArtworkCard(
                            title = entry.title,
                            subtitle = speedDialSubtitle(entry.type) + if (entry.isPinned) " · Pinned" else "",
                            artworkModel = editorialArtworkUrl(entry.artworkUrl),
                            roundArtwork = entry.type == SpeedDialType.ARTIST,
                            onClick = { onClick(entry) },
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (isActive) {
                                        Modifier
                                    } else {
                                        Modifier
                                    }
                                ),
                        )
                    }
                    if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroShelfSection(
    shelf: HomeShelf,
    onTrackClick: (HomeTrack) -> Unit,
) {
    val tracks = remember(shelf.tracks) { shelf.tracks.take(8) }
    if (tracks.isEmpty()) return
    Column(modifier = Modifier.padding(top = 24.dp)) {
        EditorialSectionHeader(
            title = shelf.title.ifBlank { "Top Picks" },
            subtitle = shelf.subtitle.takeIf { it.isNotBlank() },
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
        ) {
            itemsIndexed(
                items = tracks,
                key = { index, track -> "hero_${shelf.id}_${track.videoId}_$index" },
            ) { _, track ->
                val subtitle = track.artist.ifBlank { shelf.subtitle }.ifBlank { "Featured" }
                EditorialHeroCard(
                    eyebrow = when (track.type) {
                        "album", "single", "ep" -> "Album"
                        "playlist" -> "Playlist"
                        "artist" -> "Artist"
                        "mix", "radio" -> "Radio"
                        else -> "Featured"
                    },
                    title = track.title,
                    subtitle = subtitle,
                    artworkModel = editorialArtworkUrl(track.thumbnailUrl),
                    onClick = { onTrackClick(track) },
                    onPlayClick = {
                        if (track.isPlayableTrack) onTrackClick(track) else onTrackClick(track)
                    },
                    modifier = Modifier
                        .width(292.dp)
                        .height(EditorialDimens.heroHeight),
                )
            }
        }
    }
}

@Composable
private fun StandardShelfSection(
    shelf: HomeShelf,
    playingTrackId: String?,
    isPlaying: Boolean,
    onTrackClick: (HomeTrack) -> Unit,
    onTrackLongClick: (HomeTrack) -> Unit,
) {
    val tracks = remember(shelf.tracks) { shelf.tracks.take(20) }
    if (tracks.isEmpty()) return
    Column(modifier = Modifier.padding(top = EditorialDimens.sectionGap)) {
        EditorialSectionHeader(
            title = shelf.title.ifBlank { "Made for You" },
            subtitle = shelf.subtitle.takeIf { it.isNotBlank() },
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
        ) {
            itemsIndexed(
                items = tracks,
                key = { index, track -> "card_${shelf.id}_${track.videoId}_$index" },
            ) { _, track ->
                @Suppress("UNUSED_VARIABLE")
                val rowIsPlaying = isPlaying && track.videoId == playingTrackId
                EditorialArtworkCard(
                    title = track.title,
                    subtitle = track.artist.ifBlank { shelf.subtitle }.ifBlank { "Nocturne" },
                    artworkModel = editorialArtworkUrl(track.thumbnailUrl),
                    roundArtwork = track.isArtistArtwork,
                    onClick = { onTrackClick(track) },
                    onLongClick = if (track.isPlayableTrack) {
                        { onTrackLongClick(track) }
                    } else {
                        null
                    },
                    showPlayBadge = track.isPlayableTrack,
                    onPlayClick = { onTrackClick(track) },
                    modifier = Modifier.width(EditorialDimens.cardWidth),
                )
            }
        }
    }
}

@Composable
private fun ListenNowSkeleton() {
    Column(modifier = Modifier.padding(top = 12.dp)) {
        EditorialSectionHeader(title = "Recently Played")
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(2) {
                        Column(modifier = Modifier.weight(1f)) {
                            EditorialSkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            Spacer(Modifier.height(9.dp))
                            EditorialSkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height(13.dp),
                            )
                            Spacer(Modifier.height(5.dp))
                            EditorialSkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(11.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        EditorialSectionHeader(title = "Made for You")
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
        ) {
            repeat(2) {
                Column(modifier = Modifier.width(EditorialDimens.cardWidth)) {
                    EditorialSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    )
                    Spacer(Modifier.height(9.dp))
                    EditorialSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(13.dp),
                    )
                }
            }
        }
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
