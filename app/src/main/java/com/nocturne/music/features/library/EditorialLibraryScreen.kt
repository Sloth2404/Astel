package com.nocturne.music.features.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.components.dockBottomContentPadding
import com.nocturne.music.core.components.editorial.EditorialArtShape
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialArtworkCard
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialEmptyState
import com.nocturne.music.core.components.editorial.EditorialIconButton
import com.nocturne.music.core.components.editorial.EditorialPlayButton
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialTrackRow
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.data.local.DownloadEntity
import com.nocturne.music.core.data.local.PlaylistEntity
import com.nocturne.music.core.data.local.PlaylistTrackEntity
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Library collection derivations (all from real persisted library data)
// ---------------------------------------------------------------------------------------------

internal data class LibrarySong(
    val videoId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val addedAt: Long,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
) {
    fun toSearchResult(): SearchResult = SearchResult(
        videoId = videoId,
        title = title,
        uploader = artist.ifBlank { "Unknown artist" },
        thumbnailUrl = artworkUrl,
        type = "song",
    )
}

internal data class LibraryArtist(
    val name: String,
    val artworkUrl: String,
    val songCount: Int,
)

private fun isWeakArtist(raw: String): Boolean {
    val name = raw.trim()
    if (name.length < 2) return true
    return name.lowercase() in setOf(
        "unknown", "unknown artist", "unknown uploader", "artist", "various artists",
        "local music", "youtube", "youtube music", "topic", "n/a",
    )
}

internal fun buildLibrarySongs(state: LibraryUiState): List<LibrarySong> {
    val merged = LinkedHashMap<String, LibrarySong>()
    state.likedTracks.forEach { track ->
        if (track.videoId.isBlank()) return@forEach
        merged[track.videoId] = LibrarySong(
            videoId = track.videoId,
            title = track.title,
            artist = track.artist,
            artworkUrl = editorialArtworkUrl(track.thumbnailUrl),
            addedAt = track.timestamp,
            isLiked = true,
        )
    }
    state.downloadedTracks.forEach { track ->
        if (track.videoId.isBlank()) return@forEach
        val existing = merged[track.videoId]
        merged[track.videoId] = LibrarySong(
            videoId = track.videoId,
            title = existing?.title?.takeIf { it.isNotBlank() } ?: track.title,
            artist = existing?.artist?.takeIf { it.isNotBlank() && !isWeakArtist(it) } ?: track.artist,
            artworkUrl = existing?.artworkUrl?.takeIf { it.isNotBlank() }
                ?: editorialArtworkUrl(track.thumbnailUrl),
            addedAt = maxOf(existing?.addedAt ?: 0L, track.addedAt),
            isLiked = existing?.isLiked == true,
            isDownloaded = true,
        )
    }
    return merged.values.sortedByDescending { it.addedAt }
}

internal fun buildLibraryArtists(songs: List<LibrarySong>): List<LibraryArtist> =
    songs.filter { !isWeakArtist(it.artist) }
        .groupBy { it.artist.trim().lowercase() }
        .map { (_, tracks) ->
            LibraryArtist(
                name = tracks.first().artist.trim(),
                artworkUrl = tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
                songCount = tracks.size,
            )
        }
        .sortedWith(compareByDescending<LibraryArtist> { it.songCount }.thenBy { it.name.lowercase() })

internal fun List<PlaylistEntity>.savedAlbums(): List<PlaylistEntity> =
    filter { it.spotifyPlaylistId?.startsWith("album:") == true }

internal fun List<PlaylistEntity>.regularPlaylists(): List<PlaylistEntity> =
    filter { it.spotifyPlaylistId?.startsWith("album:") != true }

// ---------------------------------------------------------------------------------------------
// Library home
// ---------------------------------------------------------------------------------------------

@Composable
fun EditorialLibraryScreen(
    onNavigateToLikedSongs: () -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    onNavigateToCollection: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val dialogState = remember { LibraryDialogState() }
    val localHazeState = remember { HazeState() }
    var sortByName by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val songs = remember(uiState.likedTracks, uiState.downloadedTracks) { buildLibrarySongs(uiState) }
    val artists = remember(songs) { buildLibraryArtists(songs) }
    val savedAlbums = remember(uiState.onlinePlaylists) { uiState.onlinePlaylists.savedAlbums() }
    val regularPlaylists = remember(uiState.onlinePlaylists) { uiState.onlinePlaylists.regularPlaylists() }
    val playlists = remember(regularPlaylists, sortByName) {
        if (sortByName) regularPlaylists.sortedBy { it.name.lowercase() } else regularPlaylists
    }
    val recentSongs = remember(songs) { songs.take(12) }

    val localFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importLocalFolder(
                treeUri = uri,
                onSuccess = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
                onError = { message -> scope.launch { snackbarHostState.showSnackbar(message) } },
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorialColors.canvas)
            .statusBarsPadding()
            .landscapeSafeHorizontalPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 212.dp),
        ) {
            item(key = "library_header") {
                LibraryTopBar(
                    title = "Library",
                    onProfileClick = onNavigateToProfile,
                    onAddClick = { dialogState.showCreateDialog = true },
                    trailing = {
                        Box {
                            EditorialIconButton(
                                icon = Icons.Rounded.MoreHoriz,
                                contentDescription = "Library options",
                                onClick = { showSortMenu = true },
                            )
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                modifier = Modifier.background(EditorialColors.menuSurface),
                            ) {
                                LibraryMenuItem(
                                    text = if (sortByName) "Sort playlists: Recently Added" else "Sort playlists: Name",
                                    icon = Icons.Rounded.Edit,
                                    onClick = {
                                        sortByName = !sortByName
                                        showSortMenu = false
                                    },
                                )
                                LibraryMenuItem(
                                    text = "Listening History",
                                    icon = Icons.Rounded.History,
                                    onClick = {
                                        showSortMenu = false
                                        onNavigateToHistory()
                                    },
                                )
                                LibraryMenuItem(
                                    text = "Import Spotify playlist",
                                    icon = Icons.Rounded.Add,
                                    onClick = {
                                        showSortMenu = false
                                        dialogState.showSpotifyImportDialog = true
                                    },
                                )
                                LibraryMenuItem(
                                    text = "Import YouTube playlist",
                                    icon = Icons.Rounded.Add,
                                    onClick = {
                                        showSortMenu = false
                                        dialogState.showYouTubeImportDialog = true
                                    },
                                )
                                LibraryMenuItem(
                                    text = "Import local folder",
                                    icon = Icons.Rounded.Folder,
                                    onClick = {
                                        showSortMenu = false
                                        localFolderLauncher.launch(null)
                                    },
                                )
                                if (uiState.downloadedTracks.isNotEmpty() || uiState.localPlaylists.isNotEmpty()) {
                                    LibraryMenuItem(
                                        text = "Browse all songs",
                                        icon = Icons.Rounded.MusicNote,
                                        onClick = {
                                            showSortMenu = false
                                            onNavigateToCollection("songs")
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
            }

            item(key = "library_shortcuts") {
                LibraryShortcutsCard(
                    playlistCount = regularPlaylists.size,
                    artistCount = artists.size,
                    albumCount = savedAlbums.size,
                    songCount = songs.size,
                    onPlaylists = { onNavigateToCollection("playlists") },
                    onArtists = { onNavigateToCollection("artists") },
                    onAlbums = { onNavigateToCollection("albums") },
                    onSongs = { onNavigateToCollection("songs") },
                )
            }

            if (recentSongs.isNotEmpty()) {
                item(key = "recently_added_header") {
                    Spacer(Modifier.height(28.dp))
                    EditorialSectionHeader(
                        title = "Recently Added",
                        subtitle = if (songs.size == 1) "1 song in your library" else "${songs.size} songs in your library",
                        actionLabel = "See All",
                        onAction = { onNavigateToCollection("songs") },
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
                    ) {
                        itemsIndexed(
                            items = recentSongs,
                            key = { index, song -> "recent_${song.videoId}_$index" },
                        ) { index, song ->
                            EditorialArtworkCard(
                                title = song.title,
                                subtitle = song.artist.ifBlank { "Unknown artist" },
                                artworkModel = song.artworkUrl,
                                onClick = {
                                    viewModel.playLibraryTracks(songs.map { it.toSearchResult() }, startIndex = index)
                                },
                                showPlayBadge = true,
                                onPlayClick = {
                                    viewModel.playLibraryTracks(songs.map { it.toSearchResult() }, startIndex = index)
                                },
                                modifier = Modifier.width(136.dp),
                            )
                        }
                    }
                }
            }

            item(key = "library_playlists_header") {
                Spacer(Modifier.height(28.dp))
                EditorialSectionHeader(
                    title = "Playlists",
                    subtitle = if (regularPlaylists.isEmpty()) "Create your first playlist" else null,
                    actionLabel = "New",
                    onAction = { dialogState.showCreateDialog = true },
                )
                Spacer(Modifier.height(12.dp))
            }

            if (playlists.isEmpty()) {
                item(key = "library_playlists_empty") {
                    EditorialEmptyState(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        title = "No playlists yet",
                        message = "Build a collection for a mood, a moment or a favorite artist. You can also import a playlist from Spotify or YouTube.",
                        actionLabel = "New Playlist",
                        onAction = { dialogState.showCreateDialog = true },
                    )
                }
            } else {
                items(
                    items = playlists.chunked(2),
                    key = { row -> "playlist_row_${row.joinToString("_") { it.id.toString() }}" },
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = EditorialDimens.pageHorizontal)
                            .padding(bottom = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        row.forEach { playlist ->
                            LibraryPlaylistCard(
                                playlist = playlist,
                                onClick = {
                                    if (playlist.isLikedSongs) onNavigateToLikedSongs()
                                    else onNavigateToPlaylist(playlist.id)
                                },
                                onEdit = { dialogState.playlistToEdit = playlist },
                                onRename = {
                                    dialogState.renamePlaylistName = playlist.name
                                    dialogState.playlistToRename = playlist
                                },
                                onDelete = { dialogState.playlistToDelete = playlist },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            if (uiState.downloadFolders.isNotEmpty()) {
                item(key = "library_downloads_header") {
                    Spacer(Modifier.height(12.dp))
                    EditorialSectionHeader(
                        title = "Downloaded",
                        subtitle = "Available offline",
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
                    ) {
                        items(
                            items = uiState.downloadFolders,
                            key = { folder -> "download_folder_${folder.id}" },
                        ) { folder ->
                            EditorialArtworkCard(
                                title = folder.name,
                                subtitle = when {
                                    uiState.folderActiveProgress[folder.id] != null -> "Downloading…"
                                    folder.trackCount == 1 -> "1 song"
                                    else -> "${folder.trackCount} songs"
                                },
                                artworkModel = folder.coverArtUrl?.substringBefore(",")?.takeIf { it.isNotBlank() },
                                onClick = { onNavigateToPlaylist(folder.id) },
                                onLongClick = { dialogState.playlistToEdit = folder },
                                modifier = Modifier.width(148.dp),
                            )
                        }
                    }
                }
            }

            if (uiState.localPlaylists.isNotEmpty()) {
                item(key = "library_local_header") {
                    Spacer(Modifier.height(28.dp))
                    EditorialSectionHeader(
                        title = "Local Music",
                        subtitle = "Stored on this device",
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
                    ) {
                        items(
                            items = uiState.localPlaylists,
                            key = { playlist -> "local_playlist_${playlist.id}" },
                        ) { playlist ->
                            EditorialArtworkCard(
                                title = playlist.name,
                                subtitle = if (playlist.trackCount == 1) "1 song · On device" else "${playlist.trackCount} songs · On device",
                                artworkModel = playlist.customCoverUri ?: playlist.coverArtUrl,
                                onClick = { onNavigateToPlaylist(playlist.id) },
                                onLongClick = { dialogState.playlistToEdit = playlist },
                                modifier = Modifier.width(148.dp),
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 172.dp, start = 16.dp, end = 16.dp),
        )
    }

    LibraryDialogsHost(
        dialogState = dialogState,
        selectedTab = "Library",
        uiState = uiState,
        viewModel = viewModel,
        localHazeState = localHazeState,
        snackbarHostState = snackbarHostState,
    )
}

@Composable
private fun LibraryTopBar(
    title: String,
    onProfileClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    onAddClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .padding(top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            EditorialIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBackClick,
                size = 38.dp,
                iconSize = 21.dp,
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = title,
            style = if (onBackClick == null) EditorialType.pageTitle else EditorialType.largeTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onSearchClick != null) {
            EditorialIconButton(icon = Icons.Rounded.Search, contentDescription = "Search", onClick = onSearchClick)
            Spacer(Modifier.width(8.dp))
        }
        if (onAddClick != null) {
            EditorialIconButton(icon = Icons.Rounded.Add, contentDescription = "New playlist", onClick = onAddClick)
            Spacer(Modifier.width(8.dp))
        }
        if (trailing != null) {
            trailing()
            Spacer(Modifier.width(8.dp))
        }
        if (onProfileClick != null) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(EditorialColors.fill)
                    .clickable(onClick = onProfileClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Open Settings and profile",
                    tint = EditorialColors.textPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryMenuItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = EditorialType.trackTitle.copy(
                    fontSize = 15.sp,
                    color = if (destructive) EditorialColors.accent else EditorialColors.textPrimary,
                ),
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (destructive) EditorialColors.accent else EditorialColors.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun LibraryShortcutsCard(
    playlistCount: Int,
    artistCount: Int,
    albumCount: Int,
    songCount: Int,
    onPlaylists: () -> Unit,
    onArtists: () -> Unit,
    onAlbums: () -> Unit,
    onSongs: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .padding(top = 2.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EditorialColors.surface),
    ) {
        LibraryShortcutRow(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            title = "Playlists",
            count = playlistCount,
            onClick = onPlaylists,
        )
        LibraryShortcutDivider()
        LibraryShortcutRow(
            icon = Icons.Rounded.Person,
            title = "Artists",
            count = artistCount,
            onClick = onArtists,
        )
        LibraryShortcutDivider()
        LibraryShortcutRow(
            icon = Icons.Rounded.Album,
            title = "Albums",
            count = albumCount,
            onClick = onAlbums,
        )
        LibraryShortcutDivider()
        LibraryShortcutRow(
            icon = Icons.Rounded.MusicNote,
            title = "Songs",
            count = songCount,
            onClick = onSongs,
        )
    }
}

@Composable
private fun LibraryShortcutDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 58.dp)
            .height(0.5.dp)
            .background(EditorialColors.hairline),
    )
}

@Composable
private fun LibraryShortcutRow(
    icon: ImageVector,
    title: String,
    count: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = EditorialColors.accent,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = EditorialType.trackTitle.copy(fontSize = 17.sp),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = EditorialType.cardSubtitle,
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = EditorialColors.textTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LikedSongsCover(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(EditorialArtShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFFF5F6D), Color(0xFFFF2D55), Color(0xFFC9184A)),
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(38.dp),
        )
    }
}

@Composable
internal fun LibraryPlaylistCard(
    playlist: PlaylistEntity,
    onClick: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    menuContent: (@Composable () -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val hasMenu = !playlist.isLikedSongs && (onEdit != null || onRename != null || onDelete != null)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (hasMenu) ({ menuOpen = true }) else null,
            ),
    ) {
        Box {
            if (playlist.isLikedSongs) {
                LikedSongsCover(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
            } else {
                EditorialArtwork(
                    model = playlist.customCoverUri ?: playlist.coverArtUrl?.substringBefore(","),
                    contentDescription = playlist.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
            }
            if (hasMenu) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .clickable { menuOpen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Options for ${playlist.name}",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.background(EditorialColors.menuSurface),
                    ) {
                        if (onEdit != null) {
                            LibraryMenuItem(
                                text = "Edit playlist",
                                icon = Icons.Rounded.Edit,
                                onClick = {
                                    menuOpen = false
                                    onEdit()
                                },
                            )
                        }
                        if (onRename != null) {
                            LibraryMenuItem(
                                text = "Rename",
                                icon = Icons.Rounded.Edit,
                                onClick = {
                                    menuOpen = false
                                    onRename()
                                },
                            )
                        }
                        if (menuContent != null) {
                            menuContent()
                        }
                        if (onDelete != null) {
                            LibraryMenuItem(
                                text = "Delete",
                                icon = Icons.Rounded.DeleteOutline,
                                destructive = true,
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = playlist.name,
            style = EditorialType.cardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = when {
                playlist.isLikedSongs && playlist.trackCount == 1 -> "1 song · Liked"
                playlist.isLikedSongs -> "${playlist.trackCount} songs · Liked"
                playlist.trackCount == 1 -> "1 song"
                else -> "${playlist.trackCount} songs"
            },
            style = EditorialType.cardSubtitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Library collection screens (Playlists / Artists / Albums / Songs)
// ---------------------------------------------------------------------------------------------

@Composable
fun LibraryCollectionScreen(
    collection: String,
    onNavigateBack: () -> Unit,
    onNavigateToLikedSongs: () -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val dialogState = remember { LibraryDialogState() }
    val localHazeState = remember { HazeState() }
    val scope = rememberCoroutineScope()
    val songs = remember(uiState.likedTracks, uiState.downloadedTracks) { buildLibrarySongs(uiState) }
    val artists = remember(songs) { buildLibraryArtists(songs) }
    val savedAlbums = remember(uiState.onlinePlaylists) { uiState.onlinePlaylists.savedAlbums() }
    val regularPlaylists = remember(uiState.onlinePlaylists) { uiState.onlinePlaylists.regularPlaylists() }
    val sortedRegularPlaylists = remember(regularPlaylists) {
        regularPlaylists.sortedWith(
            compareByDescending<PlaylistEntity> { it.isLikedSongs }
                .thenByDescending { it.lastPlayedTimestamp }
        )
    }

    val title = when (collection) {
        "playlists" -> "Playlists"
        "artists" -> "Artists"
        "albums" -> "Albums"
        "songs" -> "Songs"
        else -> collection.replaceFirstChar { it.uppercase() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorialColors.canvas)
            .statusBarsPadding()
            .landscapeSafeHorizontalPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (collection == "songs") 196.dp else 212.dp),
        ) {
            item(key = "collection_top_bar") {
                LibraryTopBar(
                    title = title,
                    onBackClick = onNavigateBack,
                    onAddClick = if (collection == "playlists") {
                        { dialogState.showCreateDialog = true }
                    } else null,
                    onSearchClick = if (collection == "albums" || collection == "artists") onNavigateToSearch else null,
                )
            }

            when (collection) {
                "songs" -> {
                    if (songs.isEmpty()) {
                        item(key = "songs_empty") {
                            EditorialEmptyState(
                                icon = Icons.Rounded.MusicNote,
                                title = "No songs yet",
                                message = "Songs you like or download appear here. Find something to keep in Search or on Listen Now.",
                                actionLabel = "Find music",
                                onAction = onNavigateToSearch,
                            )
                        }
                    } else {
                        item(key = "songs_actions") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = EditorialDimens.pageHorizontal)
                                    .padding(bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (songs.size == 1) "1 song" else "${songs.size} songs",
                                    style = EditorialType.cardSubtitle,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(EditorialColors.fill)
                                        .clickable {
                                            viewModel.playLibraryTracks(songs.map { it.toSearchResult() }, shuffle = true)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = null,
                                        tint = EditorialColors.textPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", style = EditorialType.caption.copy(color = EditorialColors.textPrimary))
                                }
                                Spacer(Modifier.width(10.dp))
                                EditorialPlayButton(
                                    onClick = {
                                        viewModel.playLibraryTracks(songs.map { it.toSearchResult() })
                                    },
                                    size = 38.dp,
                                    iconSize = 22.dp,
                                    contentDescription = "Play all songs",
                                )
                            }
                        }
                        itemsIndexed(
                            items = songs,
                            key = { index, song -> "song_${song.videoId}_$index" },
                        ) { index, song ->
                            EditorialTrackRow(
                                track = song.toSearchResult(),
                                onClick = {
                                    viewModel.playLibraryTracks(songs.map { it.toSearchResult() }, startIndex = index)
                                },
                            )
                            if (index < songs.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 80.dp)
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(EditorialColors.hairline),
                                )
                            }
                        }
                    }
                }

                "artists" -> {
                    if (artists.isEmpty()) {
                        item(key = "artists_empty") {
                            EditorialEmptyState(
                                icon = Icons.Rounded.Person,
                                title = "No artists yet",
                                message = "Artists from songs you like or download are collected here automatically.",
                                actionLabel = "Find music",
                                onAction = onNavigateToSearch,
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = artists,
                            key = { index, artist -> "artist_${artist.name}_$index" },
                        ) { index, artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToArtist(artist.name) }
                                    .padding(horizontal = EditorialDimens.pageHorizontal, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EditorialArtwork(
                                    model = artist.artworkUrl,
                                    contentDescription = artist.name,
                                    shape = CircleShape,
                                    modifier = Modifier.size(52.dp),
                                    placeholderIcon = Icons.Rounded.Person,
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        style = EditorialType.trackTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (artist.songCount == 1) "1 song in your library" else "${artist.songCount} songs in your library",
                                        style = EditorialType.trackSubtitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = EditorialColors.textTertiary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (index < artists.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 84.dp)
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(EditorialColors.hairline),
                                )
                            }
                        }
                    }
                }

                "albums" -> {
                    if (savedAlbums.isEmpty()) {
                        item(key = "albums_empty") {
                            EditorialEmptyState(
                                icon = Icons.Rounded.Album,
                                title = "No saved albums yet",
                                message = "When you save an album from its page, it lands here for quick access. Use Search to find one.",
                                actionLabel = "Search albums",
                                onAction = onNavigateToSearch,
                            )
                        }
                    } else {
                        items(
                            items = savedAlbums.chunked(2),
                            key = { row -> "album_row_${row.joinToString("_") { it.id.toString() }}" },
                        ) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = EditorialDimens.pageHorizontal)
                                    .padding(top = 8.dp, bottom = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                row.forEach { album ->
                                    LibraryPlaylistCard(
                                        playlist = album,
                                        onClick = { onNavigateToPlaylist(album.id) },
                                        onEdit = { dialogState.playlistToEdit = album },
                                        onRename = {
                                            dialogState.renamePlaylistName = album.name
                                            dialogState.playlistToRename = album
                                        },
                                        onDelete = { dialogState.playlistToDelete = album },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                else -> {
                    // playlists (and any unknown collection key behaves like all playlists)
                    val sorted = sortedRegularPlaylists
                    if (sorted.isEmpty()) {
                        item(key = "playlists_collection_empty") {
                            EditorialEmptyState(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                title = "No playlists yet",
                                message = "Create a playlist to start collecting the music you love.",
                                actionLabel = "New Playlist",
                                onAction = { dialogState.showCreateDialog = true },
                            )
                        }
                    } else {
                        items(
                            items = sorted.chunked(2),
                            key = { row -> "all_playlist_row_${row.joinToString("_") { it.id.toString() }}" },
                        ) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = EditorialDimens.pageHorizontal)
                                    .padding(top = 8.dp, bottom = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                row.forEach { playlist ->
                                    LibraryPlaylistCard(
                                        playlist = playlist,
                                        onClick = {
                                            if (playlist.isLikedSongs) onNavigateToLikedSongs()
                                            else onNavigateToPlaylist(playlist.id)
                                        },
                                        onEdit = { dialogState.playlistToEdit = playlist },
                                        onRename = {
                                            dialogState.renamePlaylistName = playlist.name
                                            dialogState.playlistToRename = playlist
                                        },
                                        onDelete = { dialogState.playlistToDelete = playlist },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 172.dp, start = 16.dp, end = 16.dp),
        )
    }

    LibraryDialogsHost(
        dialogState = dialogState,
        selectedTab = "Library",
        uiState = uiState,
        viewModel = viewModel,
        localHazeState = localHazeState,
        snackbarHostState = snackbarHostState,
    )
}
