package com.nocturne.music.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.artwork.originalArtworkUriString
import com.nocturne.music.core.components.editorial.EditorialArtShape
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialSkeletonBox
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.playback.PlaybackState
import com.nocturne.music.features.home.domain.model.HomeTrack
import kotlinx.coroutines.flow.StateFlow

/** Rounded square corners used by the large featured cards. */
private val HomeFeaturedShape = RoundedCornerShape(16.dp)

/** Compact heading with the time-of-day greeting and the profile avatar shortcut. */
@Composable
internal fun HomeGreetingHeader(
    greeting: HomeGreeting,
    avatarUrl: String?,
    onProfileClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting.title,
                style = EditorialType.pageTitle.copy(
                    fontSize = 29.sp,
                    lineHeight = 34.sp,
                    letterSpacing = (-0.6).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = greeting.subtitle,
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
                .clickable(role = Role.Button, onClick = onProfileClick),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                EditorialArtwork(
                    model = avatarUrl,
                    contentDescription = "Open Settings and profile",
                    shape = CircleShape,
                    modifier = Modifier.fillMaxSize(),
                    placeholderIcon = Icons.Rounded.Person,
                    showHairline = false,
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

/**
 * Hot Picks for You: large square featured cards with full-bleed artwork, a soft bottom scrim and
 * the pick's title + artist overlaid at the bottom-left, mirroring Apple Music's Top Picks.
 */
@Composable
internal fun HomeHotPicksSection(
    picks: HomeHotPicks,
    activeTrackId: String?,
    isPlaying: Boolean,
    onTrackClick: (HomeTrack) -> Unit,
    onTrackLongClick: (HomeTrack) -> Unit,
) {
    Column {
        EditorialSectionHeader(
            title = "Hot Picks for You",
            subtitle = picks.subtitle.takeIf { it.isNotBlank() },
        )
        Spacer(Modifier.height(14.dp))
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(
                items = picks.tracks,
                key = { index, track -> "hot_pick_${track.videoId}_$index" },
            ) { _, track ->
                val isActive = isPlaying && track.videoId == activeTrackId
                HomeFeaturedPickCard(
                    track = track,
                    isActive = isActive,
                    onClick = { onTrackClick(track) },
                    onLongClick = { onTrackLongClick(track) },
                )
            }
        }
    }
}

@Composable
private fun HomeFeaturedPickCard(
    track: HomeTrack,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val artwork = editorialArtworkUrl(track.thumbnailUrl)
    val eyebrow = track.artist.trim().ifBlank { "Pick for you" }
    Box(
        modifier = Modifier
            .width(228.dp)
            .aspectRatio(1f)
            .clip(HomeFeaturedShape)
            .background(EditorialColors.artworkPlaceholder)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        EditorialArtwork(
            model = artwork,
            contentDescription = track.title,
            shape = HomeFeaturedShape,
            modifier = Modifier.fillMaxSize(),
            placeholderTint = Color.White.copy(alpha = 0.20f),
            showHairline = false,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.48f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.42f),
                        1.0f to Color.Black.copy(alpha = 0.86f),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 15.dp, end = 15.dp, bottom = 14.dp),
        ) {
            Text(
                text = eyebrow,
                style = EditorialType.cardSubtitle.copy(
                    color = if (isActive) EditorialColors.accent else Color.White.copy(alpha = 0.82f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.title,
                style = EditorialType.trackTitle.copy(
                    color = Color.White,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Recently Played: compact square tiles in reverse-chronological order. */
@Composable
internal fun HomeRecentlyPlayedSection(
    items: List<HomeRecentItem>,
    activeTrackId: String?,
    isPlaying: Boolean,
    onItemClick: (HomeRecentItem) -> Unit,
) {
    Column {
        EditorialSectionHeader(title = "Recently Played")
        Spacer(Modifier.height(14.dp))
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(
                items = items,
                key = { index, item -> "recent_${item.type.name}_${item.id}_$index" },
            ) { _, item ->
                HomeShelfCard(
                    title = item.title,
                    subtitle = item.subtitle,
                    artworkUrl = item.artworkUrl,
                    isActive = isPlaying && item.track != null && item.id == activeTrackId,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

/** Made for You: liked songs, user/artist playlists and genuine history-backed mixes. */
@Composable
internal fun HomeMadeForYouSection(
    items: List<HomeMadeForYouItem>,
    onItemClick: (HomeMadeForYouItem) -> Unit,
) {
    Column {
        EditorialSectionHeader(title = "Made for You")
        Spacer(Modifier.height(14.dp))
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(
                items = items,
                key = { index, item -> "made_for_you_${item.id}_$index" },
            ) { _, item ->
                if (item.kind == HomeCollectionKind.LIKED_SONGS) {
                    Column(
                        modifier = Modifier
                            .width(EditorialDimens.cardWidth)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { onItemClick(item) },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(EditorialArtShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFF3B5C),
                                            Color(0xFFC2185B),
                                            Color(0xFF6A1B9A),
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(52.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.title,
                            style = EditorialType.cardTitle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = item.subtitle,
                            style = EditorialType.cardSubtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                    }
                } else {
                    HomeShelfCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        artworkUrl = item.artworkUrl,
                        isActive = false,
                        onClick = { onItemClick(item) },
                    )
                }
            }
        }
    }
}

/** Favourite Artists: circular artwork that opens the existing artist profile. */
@Composable
internal fun HomeFavouriteArtistsSection(
    artists: List<HomeArtistItem>,
    onArtistClick: (HomeArtistItem) -> Unit,
) {
    Column {
        EditorialSectionHeader(title = "Favourite Artists")
        Spacer(Modifier.height(14.dp))
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(
                items = artists,
                key = { index, artist -> "artist_${artist.id}_$index" },
            ) { _, artist ->
                Column(
                    modifier = Modifier
                        .width(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onArtistClick(artist) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EditorialArtwork(
                        model = artist.artworkUrl.takeIf { it.isNotBlank() },
                        contentDescription = artist.name,
                        shape = CircleShape,
                        modifier = Modifier.size(84.dp),
                        showHairline = false,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = artist.name,
                        style = EditorialType.cardTitle.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Albums You Might Like: genuine album recommendations with square cover cards. */
@Composable
internal fun HomeAlbumsSection(
    albums: List<HomeTrack>,
    subtitle: String?,
    onAlbumClick: (String) -> Unit,
) {
    Column {
        EditorialSectionHeader(
            title = "Albums You Might Like",
            subtitle = subtitle?.takeIf { it.isNotBlank() },
        )
        Spacer(Modifier.height(14.dp))
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(
                items = albums,
                key = { index, album -> "album_${album.browseId ?: album.videoId}_$index" },
            ) { _, album ->
                HomeShelfCard(
                    title = album.title,
                    subtitle = album.artist.ifBlank { "Album" },
                    artworkUrl = editorialArtworkUrl(album.thumbnailUrl),
                    isActive = false,
                    onClick = { album.browseId?.let(onAlbumClick) },
                )
            }
        }
    }
}

/**
 * Compact Continue Listening card. Only this composable collects the playback position, so the
 * once-per-second tick never recomposes the rest of Home.
 */
@Composable
internal fun HomeContinueListeningSection(
    playbackState: PlaybackState,
    positionFlow: StateFlow<Long>,
    onTogglePlayPause: () -> Unit,
) {
    val current = playbackState.currentMediaItem ?: return
    val title = playbackState.nowPlaying.title?.takeIf { it.isNotBlank() }
        ?: current.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
        ?: return
    val artist = playbackState.nowPlaying.artist?.takeIf { it.isNotBlank() }
        ?: current.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
        ?: "Unknown artist"
    val artwork = playbackState.nowPlaying.artworkUri?.takeIf { it.isNotBlank() }
        ?: current.originalArtworkUriString().orEmpty()

    val position by positionFlow.collectAsStateWithLifecycle()
    val durationMs = playbackState.duration.coerceAtLeast(0L)
    val progress = continueListeningProgress(position, durationMs)
    val status = continueListeningStatus(
        positionMs = position,
        durationMs = durationMs,
        queueSize = playbackState.queueItems.size,
        currentIndex = playbackState.currentIndex,
    )

    Column {
        Spacer(Modifier.height(32.dp))
        EditorialSectionHeader(title = "Continue Listening")
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .padding(horizontal = EditorialDimens.pageHorizontal)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(EditorialColors.surface)
                .clickable(role = Role.Button, onClick = onTogglePlayPause)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorialArtwork(
                model = homeHighResArtworkUrl(artwork).takeIf { it.isNotBlank() },
                contentDescription = title,
                shape = EditorialArtShape,
                modifier = Modifier.size(54.dp),
                showHairline = false,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = EditorialType.trackTitle.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = artist,
                    style = EditorialType.trackSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(EditorialColors.fillStrong),
                ) {
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(EditorialColors.accent),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = status,
                    style = EditorialType.caption.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(EditorialColors.accent)
                    .clickable(role = Role.Button, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pause" else "Resume",
                    tint = EditorialColors.onAccent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** Shared square shelf card: artwork first, title and subtitle underneath, no borders. */
@Composable
private fun HomeShelfCard(
    title: String,
    subtitle: String,
    artworkUrl: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = EditorialDimens.cardWidth,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .width(width)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                }
            ),
    ) {
        EditorialArtwork(
            model = artworkUrl.takeIf { it.isNotBlank() },
            contentDescription = title,
            shape = EditorialArtShape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            showHairline = false,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = EditorialType.cardTitle.copy(
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = if (isActive) EditorialColors.accent else EditorialColors.textPrimary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = EditorialType.cardSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

/** Subtle one-time reveal per section; returning to a section does not replay the animation. */
@Composable
internal fun HomeSectionReveal(
    revealKey: String,
    seenSections: MutableSet<String>,
    content: @Composable () -> Unit,
) {
    val shouldAnimate = remember(revealKey) { seenSections.add(revealKey) }
    val state = remember(revealKey) {
        MutableTransitionState(!shouldAnimate).apply { targetState = true }
    }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(animationSpec = tween(240)) +
            slideInVertically(
                animationSpec = tween(300, easing = FastOutSlowInEasing),
                initialOffsetY = { height -> height / 28 },
            ),
    ) {
        // AnimatedVisibility expects a single child; wrap so section spacers and cards stack.
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
internal fun HomeOfflinePill(
    downloadedPlaylists: Int,
    modifier: Modifier = Modifier,
) {
    val message = if (downloadedPlaylists == 1) {
        "Offline · 1 downloaded playlist available"
    } else if (downloadedPlaylists > 1) {
        "Offline · $downloadedPlaylists downloaded playlists available"
    } else {
        "Offline · Showing cached picks"
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .clip(RoundedCornerShape(12.dp))
            .background(EditorialColors.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            style = EditorialType.caption.copy(color = EditorialColors.textSecondary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Neutral loading skeleton that follows the new editorial section rhythm. */
@Composable
internal fun HomeSkeleton() {
    Column(
        modifier = Modifier.padding(top = 22.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        Column {
            HomeSkeletonTitle()
            Spacer(Modifier.height(16.dp))
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(listOf(228.dp, 228.dp)) { _, size ->
                    EditorialSkeletonBox(
                        modifier = Modifier.size(size),
                        shape = HomeFeaturedShape,
                    )
                }
            }
        }
        Column {
            HomeSkeletonTitle()
            Spacer(Modifier.height(16.dp))
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
            ) {
                itemsIndexed(listOf(1, 2, 3)) { _, _ ->
                    Column(modifier = Modifier.width(EditorialDimens.cardWidth)) {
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
}

@Composable
private fun HomeSkeletonTitle() {
    EditorialSkeletonBox(
        modifier = Modifier
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .width(168.dp)
            .height(22.dp),
        shape = RoundedCornerShape(6.dp),
    )
}

/** Offline access row: downloaded playlists stay available without a connection. */
@Composable
internal fun HomeOfflineDownloadsSection(
    downloads: List<OfflineDownloadedPlaylist>,
    onOpen: (Long) -> Unit,
    onPlay: (OfflineDownloadedPlaylist) -> Unit,
) {
    Column {
        EditorialSectionHeader(
            title = "Your Downloads",
            subtitle = "Ready without a connection",
        )
        Spacer(Modifier.height(14.dp))
        LazyRow(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(
                items = downloads,
                key = { index, folder -> "offline_${folder.id}_$index" },
            ) { _, folder ->
                HomeShelfCard(
                    title = folder.name,
                    subtitle = homeSongCountLabel(folder.tracks.size),
                    artworkUrl = folder.coverUrl,
                    isActive = false,
                    onClick = { onOpen(folder.id) },
                    onLongClick = { onPlay(folder) },
                )
            }
        }
    }
}
