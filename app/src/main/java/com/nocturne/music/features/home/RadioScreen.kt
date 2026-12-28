package com.nocturne.music.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.components.editorial.EditorialArtworkCard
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
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import com.nocturne.music.features.home.domain.model.HomeShelf
import kotlinx.coroutines.launch

private val RadioShelfKeywords = listOf("radio", "mix", "station", "for you", "endless")

private fun HomeShelf.looksLikeRadio(): Boolean {
    val haystack = "$id $title".lowercase()
    return RadioShelfKeywords.any { it in haystack } || tracks.any { it.type in setOf("radio", "mix") }
}

private fun HomeShelf.radioItems(): List<com.nocturne.music.features.home.domain.model.HomeTrack> =
    tracks.filter { shelf ->
        shelf.type in setOf("radio", "mix", "playlist", "album") ||
            shelf.videoId.startsWith("RD") || shelf.videoId.startsWith("VL") || shelf.videoId.startsWith("PL") ||
            (shelf.browseId?.startsWith("RD") == true) || (shelf.browseId?.startsWith("VL") == true)
    }.ifEmpty { tracks }

/**
 * Radio: starts an endless song radio from a real track in the listener's history, and surfaces
 * any genuine radio / mix shelves returned by the home catalog. If the provider has neither,
 * the screen explains that instead of inventing stations.
 */
@Composable
fun RadioScreen(
    onTrackLoadingChanged: (Boolean) -> Unit = {},
    onArtistNavigate: (String) -> Unit = {},
    onAlbumNavigate: (String) -> Unit = {},
    onPlaylistNavigate: (String) -> Unit = {},
    onBrowseClick: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val speedDialEntries by viewModel.speedDialEntries.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val shelves = remember(uiState) {
        when (val state = uiState) {
            is AdvancedHomeUiState.FreshDataSuccess -> state.shelves
            is AdvancedHomeUiState.CachedDataSuccess -> state.shelves
            is AdvancedHomeUiState.Error -> state.cachedShelves.orEmpty()
            is AdvancedHomeUiState.Loading -> emptyList()
        }
    }
    val seeds = remember(speedDialEntries) {
        speedDialEntries.filter { it.type == SpeedDialType.TRACK }.distinctBy { it.id }.take(12)
    }
    val radioShelves = remember(shelves) {
        shelves.filter { it.looksLikeRadio() && it.radioItems().isNotEmpty() }.take(6)
    }

    fun startRadio(entry: SpeedDialEntry) {
        onTrackLoadingChanged(true)
        viewModel.playSpeedDialTrack(
            entry = entry,
            onTrackStart = { onTrackLoadingChanged(false) },
            onError = { message ->
                onTrackLoadingChanged(false)
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
    }

    val openTrack: (com.nocturne.music.features.home.domain.model.HomeTrack) -> Unit = { track ->
        val targetId = track.browseId ?: track.videoId
        when {
            track.type == "artist" || targetId.startsWith("UC") -> onArtistNavigate(targetId)
            track.type in setOf("album", "single", "ep") || targetId.startsWith("MPRE") || targetId.startsWith("OLAK") ->
                onAlbumNavigate(targetId)
            targetId.startsWith("RD") || track.type in setOf("playlist", "radio", "mix", "chart") ||
                targetId.startsWith("VL") || targetId.startsWith("PL") -> onPlaylistNavigate(targetId)
            else -> {
                // Any playable song can also seed an endless radio.
                val seed = SpeedDialEntry(
                    id = track.videoId,
                    title = track.title,
                    artworkUrl = track.thumbnailUrl,
                    type = SpeedDialType.TRACK,
                )
                startRadio(seed)
            }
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
            contentPadding = PaddingValues(top = 10.dp, bottom = 212.dp),
        ) {
            item(key = "radio_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialDimens.pageHorizontal)
                        .padding(top = 6.dp, bottom = 16.dp),
                ) {
                    Text("Radio", style = EditorialType.pageTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Pick a seed. Nocturne keeps the music going.",
                        style = EditorialType.cardSubtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (uiState is AdvancedHomeUiState.Loading && seeds.isEmpty() && radioShelves.isEmpty()) {
                item(key = "radio_loading") {
                    Column(
                        modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
                    ) {
                        EditorialSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(196.dp),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                        )
                        Spacer(Modifier.height(28.dp))
                        EditorialSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth(0.42f)
                                .height(20.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap)) {
                            repeat(3) {
                                EditorialSkeletonBox(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(104.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                val featuredSeed = seeds.firstOrNull()
                if (featuredSeed != null) {
                    item(key = "radio_feature") {
                        EditorialHeroCard(
                            eyebrow = "Song Radio",
                            title = featuredSeed.title,
                            subtitle = "Start an endless station from this song",
                            artworkModel = editorialArtworkUrl(featuredSeed.artworkUrl),
                            onClick = { startRadio(featuredSeed) },
                            onPlayClick = { startRadio(featuredSeed) },
                            modifier = Modifier
                                .padding(horizontal = EditorialDimens.pageHorizontal)
                                .fillMaxWidth()
                                .height(202.dp),
                        )
                    }
                }

                if (radioShelves.isNotEmpty()) {
                    item(key = "radio_stations_header") {
                        Spacer(Modifier.height(26.dp))
                        EditorialSectionHeader(
                            title = "Stations & Mixes",
                            subtitle = "Curated collections from your catalog",
                        )
                    }
                    itemsIndexed(
                        items = radioShelves,
                        key = { index, shelf -> "radio_shelf_${shelf.id}_${shelf.title}_$index" },
                    ) { _, shelf ->
                        Column(modifier = Modifier.padding(top = 16.dp)) {
                            Text(
                                text = shelf.title.ifBlank { "Radio Mix" },
                                style = EditorialType.cardTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                                horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
                            ) {
                                itemsIndexed(
                                    items = shelf.radioItems().take(16),
                                    key = { index, track -> "radio_${shelf.id}_${track.videoId}_$index" },
                                ) { _, track ->
                                    EditorialArtworkCard(
                                        title = track.title,
                                        subtitle = track.artist.ifBlank { shelf.subtitle }.ifBlank { "Station" },
                                        artworkModel = editorialArtworkUrl(track.thumbnailUrl),
                                        roundArtwork = track.type == "artist",
                                        onClick = { openTrack(track) },
                                        modifier = Modifier.width(EditorialDimens.cardWidth),
                                    )
                                }
                            }
                        }
                    }
                }

                if (seeds.size > 1) {
                    item(key = "radio_seed_header") {
                        Spacer(Modifier.height(28.dp))
                        EditorialSectionHeader(
                            title = "Start From a Song",
                            subtitle = "Tap any track to build a station around it",
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(EditorialDimens.shelfGap),
                        ) {
                            itemsIndexed(
                                items = seeds.drop(1),
                                key = { index, entry -> "radio_seed_${entry.id}_$index" },
                            ) { _, entry ->
                                EditorialArtworkCard(
                                    title = entry.title,
                                    subtitle = "Song · Start radio",
                                    artworkModel = editorialArtworkUrl(entry.artworkUrl),
                                    onClick = { startRadio(entry) },
                                    showPlayBadge = true,
                                    onPlayClick = { startRadio(entry) },
                                    modifier = Modifier.width(132.dp),
                                )
                            }
                        }
                    }
                }

                if (seeds.isEmpty() && radioShelves.isEmpty()) {
                    item(key = "radio_empty") {
                        EditorialEmptyState(
                            icon = Icons.Rounded.Radio,
                            title = "Radio starts with a song",
                            message = "Play a few tracks on Listen Now or Search. The songs you listen to will appear here as one-tap radio seeds, and curated stations will show up whenever your catalog provides them.",
                            actionLabel = "Explore new music",
                            onAction = onBrowseClick,
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 188.dp, start = 16.dp, end = 16.dp),
        )
    }
}
