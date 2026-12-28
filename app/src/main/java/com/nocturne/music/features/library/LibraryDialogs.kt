package com.nocturne.music.features.library

import com.nocturne.music.theme.NocturneThemeColors

import com.nocturne.music.core.ui.backdropSource
import android.Manifest
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import com.nocturne.music.R
import com.nocturne.music.theme.SectionHeadingFontFamily
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nocturne.music.core.components.CompositePlaylistCover
import com.nocturne.music.core.components.NocturneDialog
import com.nocturne.music.core.components.elasticListOverscrollItem
import com.nocturne.music.core.components.nocturneGlassEffect
import com.nocturne.music.core.components.pressableScale
import com.nocturne.music.core.components.tapHapticClickable
import com.nocturne.music.core.components.rememberElasticListOverscroll
import com.nocturne.music.core.data.local.DownloadEntity
import com.nocturne.music.core.data.local.DownloadState
import com.nocturne.music.core.data.local.PlaylistEntity
import com.nocturne.music.core.music.LocalFolderItem
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.utils.animatedStatusBarsPadding
import com.nocturne.music.core.utils.isLandscapeViewport
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import com.nocturne.music.core.components.SectionStartSelector
import com.nocturne.music.core.components.rememberSectionSnapFlingBehavior


@Stable
internal class LibraryDialogState {
    var showCreateDialog by mutableStateOf(false)
    var playlistToRename by mutableStateOf<PlaylistEntity?>(null)
    var renamePlaylistName by mutableStateOf("")
    var playlistToEdit by mutableStateOf<PlaylistEntity?>(null)
    var playlistToDelete by mutableStateOf<PlaylistEntity?>(null)
    var showSpotifyImportDialog by mutableStateOf(false)
    var showYouTubeImportDialog by mutableStateOf(false)
}

@Composable
internal fun LibraryDialogsHost(
    dialogState: LibraryDialogState,
    selectedTab: String,
    uiState: LibraryUiState,
    viewModel: LibraryViewModel,
    localHazeState: dev.chrisbanes.haze.HazeState,
    snackbarHostState: SnackbarHostState
) {
    val pendingTrackForPlaylist by viewModel.pendingTrackForPlaylist.collectAsStateWithLifecycle()
    var newPlaylistName by remember { mutableStateOf("") }
    var editPlaylistName by remember { mutableStateOf("") }
    var editCoverUri by remember { mutableStateOf<Uri?>(null) }
    var shouldResetCover by remember { mutableStateOf(false) }
    var spotifyLinkText by remember { mutableStateOf("") }
    var youtubeLinkText by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            editCoverUri = uri
            shouldResetCover = false
        }
    }

    var activeEditPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    LaunchedEffect(dialogState.playlistToEdit) {
        if (dialogState.playlistToEdit != null) {
            activeEditPlaylist = dialogState.playlistToEdit
            editPlaylistName = dialogState.playlistToEdit?.name.orEmpty()
            editCoverUri = null
            shouldResetCover = false
        }
    }

    var activeDeletePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    LaunchedEffect(dialogState.playlistToDelete) {
        if (dialogState.playlistToDelete != null) activeDeletePlaylist = dialogState.playlistToDelete
    }

    var activeRenamePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    LaunchedEffect(dialogState.playlistToRename) {
        if (dialogState.playlistToRename != null) activeRenamePlaylist = dialogState.playlistToRename
    }

    LaunchedEffect(dialogState.showSpotifyImportDialog) {
        if (dialogState.showSpotifyImportDialog) spotifyLinkText = ""
    }
    LaunchedEffect(dialogState.showYouTubeImportDialog) {
        if (dialogState.showYouTubeImportDialog) youtubeLinkText = ""
    }

    BackHandler(
        enabled = dialogState.showCreateDialog ||
            dialogState.playlistToEdit != null ||
            dialogState.playlistToRename != null ||
            dialogState.playlistToDelete != null ||
            dialogState.showSpotifyImportDialog ||
            dialogState.showYouTubeImportDialog ||
            pendingTrackForPlaylist != null
    ) {
        dialogState.showCreateDialog = false
        dialogState.playlistToEdit = null
        editCoverUri = null
        shouldResetCover = false
        dialogState.playlistToRename = null
        dialogState.playlistToDelete = null
        dialogState.showSpotifyImportDialog = false
        dialogState.showYouTubeImportDialog = false
        viewModel.dismissPendingImportedTrack()
    }

    LibraryDeleteDialog(
        visible = dialogState.playlistToDelete != null,
        selectedTab = selectedTab,
        playlist = activeDeletePlaylist,
        hazeState = localHazeState,
        onDismiss = { dialogState.playlistToDelete = null },
        onConfirm = { toDelete ->
            viewModel.deleteLibraryItem(toDelete) { message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
            dialogState.playlistToDelete = null
        }
    )

    LibraryRenameDialog(
        visible = dialogState.playlistToRename != null,
        selectedTab = selectedTab,
        playlist = activeRenamePlaylist,
        renameText = dialogState.renamePlaylistName,
        onTextChange = { dialogState.renamePlaylistName = it },
        existingFolders = uiState.downloadFolders,
        existingPlaylists = uiState.onlinePlaylists,
        hazeState = localHazeState,
        onDismiss = { dialogState.playlistToRename = null },
        onConfirm = { target, newName ->
            viewModel.renamePlaylist(target.id, newName)
            dialogState.playlistToRename = null
        }
    )

    LibraryEditPlaylistDialog(
        visible = dialogState.playlistToEdit != null,
        playlist = activeEditPlaylist,
        editName = editPlaylistName,
        onNameChange = { editPlaylistName = it },
        editCoverUri = editCoverUri,
        shouldResetCover = shouldResetCover,
        onPickCover = { galleryLauncher.launch("image/*") },
        onResetCover = {
            shouldResetCover = true
            editCoverUri = null
        },
        existingPlaylists = uiState.onlinePlaylists,
        hazeState = localHazeState,
        onDismiss = {
            dialogState.playlistToEdit = null
            editCoverUri = null
            shouldResetCover = false
        },
        onConfirm = { target, newName, coverUri, resetCover ->
            if (resetCover) {
                viewModel.updatePlaylist(target.id, newName, null, resetCover = true)
            } else if (coverUri != null) {
                val savedPath = ArtworkUtils.savePlaylistCover(context, target.id, coverUri)
                viewModel.updatePlaylist(target.id, newName, savedPath, resetCover = false)
            } else {
                viewModel.updatePlaylist(target.id, newName, target.customCoverUri, resetCover = false)
            }
            dialogState.playlistToEdit = null
            editCoverUri = null
            shouldResetCover = false
        }
    )

    LibraryCreateDialog(
        visible = dialogState.showCreateDialog,
        selectedTab = selectedTab,
        name = newPlaylistName,
        onNameChange = { newPlaylistName = it },
        existingFolders = uiState.downloadFolders,
        existingPlaylists = uiState.onlinePlaylists,
        hazeState = localHazeState,
        onDismiss = {
            dialogState.showCreateDialog = false
            newPlaylistName = ""
        },
        onConfirm = { trimmedName ->
            if (selectedTab == "Library") {
                viewModel.createPlaylist(trimmedName)
            } else {
                viewModel.createDownloadFolder(trimmedName)
            }
            dialogState.showCreateDialog = false
            newPlaylistName = ""
        }
    )

    LibrarySpotifyImportDialog(
        visible = dialogState.showSpotifyImportDialog,
        linkText = spotifyLinkText,
        onLinkTextChange = { spotifyLinkText = it },
        hazeState = localHazeState,
        onDismiss = {
            dialogState.showSpotifyImportDialog = false
            spotifyLinkText = ""
        },
        onConfirm = { link ->
            viewModel.importSpotifyPlaylist(
                urlOrId = link,
                onSuccess = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
            dialogState.showSpotifyImportDialog = false
            spotifyLinkText = ""
        }
    )

    LibraryYouTubeImportDialog(
        visible = dialogState.showYouTubeImportDialog,
        linkText = youtubeLinkText,
        onLinkTextChange = { youtubeLinkText = it },
        hazeState = localHazeState,
        onDismiss = {
            dialogState.showYouTubeImportDialog = false
            youtubeLinkText = ""
        },
        onConfirm = { link ->
            viewModel.importYouTubePlaylist(
                urlOrId = link,
                onSuccess = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
            dialogState.showYouTubeImportDialog = false
            youtubeLinkText = ""
        }
    )

    LibraryImportingProgressDialog(
        isImporting = uiState.isImporting,
        message = uiState.importMessage,
        hazeState = localHazeState
    )

    com.nocturne.music.core.components.ImportTargetPlaylistPickerDialog(
        pendingTrack = pendingTrackForPlaylist,
        playlists = uiState.onlinePlaylists,
        onDismiss = { viewModel.dismissPendingImportedTrack() },
        onSelectPlaylist = { playlist ->
            viewModel.confirmAddImportedTrack(
                playlist = playlist,
                onSuccess = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
        },
        onCreatePlaylist = { name ->
            viewModel.createPlaylistAndAddImportedTrack(
                name = name,
                onSuccess = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
        }
    )
}

@Composable
private fun LibraryDeleteDialog(
    visible: Boolean,
    selectedTab: String,
    playlist: PlaylistEntity?,
    hazeState: dev.chrisbanes.haze.HazeState,
    onDismiss: () -> Unit,
    onConfirm: (PlaylistEntity) -> Unit
) {
    if (!visible || playlist == null) return
    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = onDismiss,
        title = if (selectedTab == "Library") "Delete Playlist" else "Delete Folder",
        message = if (selectedTab == "Downloads") {
            "Are you sure you want to delete '${playlist.name}'? This will also delete downloaded songs."
        } else {
            "Are you sure you want to delete '${playlist.name}'?"
        },
        confirmText = "Delete",
        isDestructive = true,
        onConfirm = { onConfirm(playlist) }
    )
}

@Composable
private fun LibraryRenameDialog(
    visible: Boolean,
    selectedTab: String,
    playlist: PlaylistEntity?,
    renameText: String,
    onTextChange: (String) -> Unit,
    existingFolders: List<PlaylistEntity>,
    existingPlaylists: List<PlaylistEntity>,
    hazeState: dev.chrisbanes.haze.HazeState,
    onDismiss: () -> Unit,
    onConfirm: (PlaylistEntity, String) -> Unit
) {
    if (!visible || playlist == null) return
    val context = LocalContext.current
    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = onDismiss,
        title = if (selectedTab == "Library") "Rename Playlist" else "Rename Folder",
        confirmText = "Save",
        scrollableContent = true,
        onConfirm = {
            val trimmed = renameText.trim()
            if (trimmed.isNotBlank()) {
                val isFolder = playlist.isDownloadFolder || selectedTab == "Downloads"
                val duplicate = if (isFolder) {
                    existingFolders.any { it.id != playlist.id && it.name.trim().equals(trimmed, ignoreCase = true) }
                } else {
                    existingPlaylists.any { it.id != playlist.id && it.name.trim().equals(trimmed, ignoreCase = true) }
                }
                if (duplicate) {
                    val label = if (isFolder) "download folder" else "playlist"
                    android.widget.Toast.makeText(context, "A $label named '$trimmed' already exists", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    onConfirm(playlist, trimmed)
                }
            } else {
                onDismiss()
            }
        }
    ) {
        OutlinedTextField(
            value = renameText,
            onValueChange = onTextChange,
            placeholder = { Text(if (selectedTab == "Library") "New name" else "New folder name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LibraryEditPlaylistDialog(
    visible: Boolean,
    playlist: PlaylistEntity?,
    editName: String,
    onNameChange: (String) -> Unit,
    editCoverUri: Uri?,
    shouldResetCover: Boolean,
    onPickCover: () -> Unit,
    onResetCover: () -> Unit,
    existingPlaylists: List<PlaylistEntity>,
    hazeState: dev.chrisbanes.haze.HazeState,
    onDismiss: () -> Unit,
    onConfirm: (PlaylistEntity, String, Uri?, Boolean) -> Unit
) {
    if (!visible || playlist == null) return
    val context = LocalContext.current
    val currentCustomCover = playlist.customCoverUri
    val hasCustomCoverActive = (editCoverUri != null || (!currentCustomCover.isNullOrBlank() && !shouldResetCover))
    val previewModel: Any? = when {
        editCoverUri != null -> editCoverUri
        shouldResetCover -> null
        !currentCustomCover.isNullOrBlank() -> currentCustomCover
        else -> null
    }

    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = onDismiss,
        title = "Edit Playlist",
        confirmText = "Save",
        scrollableContent = true,
        onConfirm = {
            val trimmed = editName.trim()
            if (trimmed.isNotBlank()) {
                val duplicate = existingPlaylists.any {
                    it.id != playlist.id && it.name.trim().equals(trimmed, ignoreCase = true)
                }
                if (duplicate) {
                    android.widget.Toast.makeText(context, "A playlist named '$trimmed' already exists", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    onConfirm(playlist, trimmed, editCoverUri, shouldResetCover)
                }
            } else {
                onDismiss()
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .shadow(12.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(NocturneThemeColors.canvas)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .clickable { onPickCover() },
                contentAlignment = Alignment.Center
            ) {
                if (previewModel != null) {
                    AsyncImage(
                        model = previewModel,
                        contentDescription = "Cover Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val urls = playlist.coverArtUrl?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
                    if (urls.isNotEmpty()) {
                        CompositePlaylistCover(
                            urls = urls,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.75f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = "Change cover",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (hasCustomCoverActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickCover,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Change", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onResetCover,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF5350)),
                        border = BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.4f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Reset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onPickCover,
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.85f)),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Choose Cover from Gallery", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = editName,
                onValueChange = onNameChange,
                label = { Text("Playlist Name", fontSize = 13.sp) },
                placeholder = { Text("Enter playlist name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
private fun LibraryCreateDialog(
    visible: Boolean,
    selectedTab: String,
    name: String,
    onNameChange: (String) -> Unit,
    existingFolders: List<PlaylistEntity>,
    existingPlaylists: List<PlaylistEntity>,
    hazeState: dev.chrisbanes.haze.HazeState,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    if (!visible) return
    val context = LocalContext.current
    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = onDismiss,
        title = if (selectedTab == "Library") "New Playlist" else "New Download Folder",
        confirmText = "Create",
        cancelButtonRed = true,
        scrollableContent = true,
        onConfirm = {
            val trimmed = name.trim()
            if (trimmed.isNotBlank()) {
                val duplicate = if (selectedTab == "Library") {
                    existingPlaylists.any { it.name.trim().equals(trimmed, ignoreCase = true) }
                } else {
                    existingFolders.any { it.name.trim().equals(trimmed, ignoreCase = true) }
                }
                if (duplicate) {
                    val label = if (selectedTab == "Library") "playlist" else "download folder"
                    android.widget.Toast.makeText(context, "A $label named '$trimmed' already exists", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    onConfirm(trimmed)
                }
            } else {
                onDismiss()
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = { Text(if (selectedTab == "Library") "Playlist name" else "Folder name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LibrarySpotifyImportDialog(
    visible: Boolean,
    linkText: String,
    onLinkTextChange: (String) -> Unit,
    hazeState: dev.chrisbanes.haze.HazeState,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    if (!visible) return
    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = onDismiss,
        title = "Import from Spotify",
        confirmText = "Import",
        scrollableContent = true,
        onConfirm = {
            val link = linkText.trim()
            if (link.isNotBlank()) {
                onConfirm(link)
            } else {
                onDismiss()
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Paste any public Spotify link (Playlist, Album, or Track). No login or token required.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = Color(0xFF94A3B8),
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                value = linkText,
                onValueChange = onLinkTextChange,
                placeholder = { Text("https://open.spotify.com/playlist/..., album/..., or track/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
private fun LibraryYouTubeImportDialog(
    visible: Boolean,
    linkText: String,
    onLinkTextChange: (String) -> Unit,
    hazeState: dev.chrisbanes.haze.HazeState,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    if (!visible) return
    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = onDismiss,
        title = "Import from YouTube",
        confirmText = "Import",
        scrollableContent = true,
        onConfirm = {
            val link = linkText.trim()
            if (link.isNotBlank()) {
                onConfirm(link)
            } else {
                onDismiss()
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Paste a YouTube or YouTube Music playlist or song link to import.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = Color(0xFF94A3B8),
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                value = linkText,
                onValueChange = onLinkTextChange,
                placeholder = { Text("https://music.youtube.com/... or youtube.com/watch?v=...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
private fun LibraryImportingProgressDialog(
    isImporting: Boolean,
    message: String?,
    hazeState: dev.chrisbanes.haze.HazeState
) {
    if (!isImporting) return
    NocturneDialog(
        visible = true,
        useDialogWindow = true,
        hazeState = null,
        onDismissRequest = {},
        title = "Importing",
        showButtons = false,
        scrollableContent = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message ?: "Please wait...",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}
