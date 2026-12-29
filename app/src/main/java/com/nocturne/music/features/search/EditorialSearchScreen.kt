package com.nocturne.music.features.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialEmptyState
import com.nocturne.music.core.components.editorial.EditorialIconButton
import com.nocturne.music.core.components.editorial.EditorialPlayButton
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialSkeletonBox
import com.nocturne.music.core.components.editorial.EditorialTrackRow
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.music.MoodGenre
import com.nocturne.music.core.music.SearchFilter
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import kotlinx.coroutines.launch

private val SearchFieldShape = RoundedCornerShape(13.dp)

/**
 * Search: a fast, artwork-led search across songs, albums, artists, playlists and videos.
 * Search state stays in [SearchViewModel] and playback still goes through the existing
 * PlaybackController; this file is presentation only.
 */
@Composable
fun EditorialSearchScreen(
    onTrackPlay: (Boolean) -> Unit,
    onCategoryNavigate: (title: String, browseId: String, params: String?) -> Unit = { _, _, _ -> },
    onArtistNavigate: (String) -> Unit = {},
    onAlbumNavigate: (String) -> Unit = {},
    onPlaylistNavigate: (String) -> Unit = {},
    onProfileClick: () -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentlyPlayingId by viewModel.currentlyPlayingId.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val searchResultsList by viewModel.searchResultsList.collectAsStateWithLifecycle()
    val loadingMore by viewModel.loadingMore.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val typeaheadResults by viewModel.typeaheadResults.collectAsStateWithLifecycle()
    val topMatch by viewModel.topMatch.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val exploreState by viewModel.exploreState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.searchHistory.collectAsStateWithLifecycle()
    val isHistoryLoaded by viewModel.isHistoryLoaded.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isLoadingTrack by remember { mutableStateOf(false) }
    var loadingTrackId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val voiceSearchManager = remember { VoiceSearchManager(context) }
    val voiceSearchState by voiceSearchManager.state.collectAsStateWithLifecycle()
    val voiceAmplitude by voiceSearchManager.voiceAmplitude.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose { voiceSearchManager.cleanup() }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshRegion()
    }

    LaunchedEffect(voiceSearchState) {
        when (val state = voiceSearchState) {
            is VoiceSearchState.Success -> {
                val resultText = state.text
                searchQuery = resultText
                viewModel.performSearch(resultText)
                focusManager.clearFocus()
                kotlinx.coroutines.delay(1200)
                voiceSearchManager.reset()
            }
            is VoiceSearchState.Error -> {
                kotlinx.coroutines.delay(4500)
                voiceSearchManager.reset()
            }
            else -> Unit
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val resultText = activityResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!resultText.isNullOrBlank()) {
                searchQuery = resultText
                viewModel.performSearch(resultText)
                focusManager.clearFocus()
            }
        }
    }

    fun toggleVoiceSearch() {
        when (voiceSearchState) {
            is VoiceSearchState.Listening -> voiceSearchManager.stopListening()
            is VoiceSearchState.Processing -> Unit
            else -> {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                }
                try {
                    voiceSearchLauncher.launch(intent)
                } catch (_: Exception) {
                    scope.launch { snackbarHostState.showSnackbar("Voice search is not available on this device.") }
                }
            }
        }
    }

    fun openResult(result: SearchResult) {
        focusManager.clearFocus()
        when (result.resolveBrowseKind()) {
            SearchBrowseKind.ARTIST -> onArtistNavigate(result.videoId)
            SearchBrowseKind.PLAYLIST -> onPlaylistNavigate(result.videoId)
            SearchBrowseKind.ALBUM -> onAlbumNavigate(result.videoId)
            SearchBrowseKind.SONG_OR_VIDEO -> {
                loadingTrackId = result.videoId
                isLoadingTrack = true
                onTrackPlay(true)
                viewModel.playTrack(
                    result = result,
                    onMiniPlayerShow = {
                        loadingTrackId = null
                        isLoadingTrack = false
                        onTrackPlay(false)
                    },
                    onError = { message ->
                        loadingTrackId = null
                        isLoadingTrack = false
                        onTrackPlay(false)
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    },
                )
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
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EditorialDimens.pageHorizontal)
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Search",
                    style = EditorialType.pageTitle,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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

            // Search field
            SearchInputField(
                query = searchQuery,
                onQueryChange = { value ->
                    searchQuery = value
                    viewModel.onQueryChanged(value)
                },
                onSearch = { value ->
                    if (value.isNotBlank()) {
                        viewModel.performSearch(value)
                        focusManager.clearFocus()
                    }
                },
                onClear = {
                    searchQuery = ""
                    viewModel.clearSearch()
                    voiceSearchManager.reset()
                    focusManager.clearFocus()
                },
                onVoiceClick = { toggleVoiceSearch() },
                isListening = voiceSearchState is VoiceSearchState.Listening ||
                    voiceSearchState is VoiceSearchState.Processing,
                modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
            )

            if (voiceSearchState is VoiceSearchState.Error) {
                val message = (voiceSearchState as? VoiceSearchState.Error)?.message ?: "Didn't catch that. Try again."
                Row(
                    modifier = Modifier
                        .padding(horizontal = EditorialDimens.pageHorizontal)
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(EditorialColors.surfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message,
                        style = EditorialType.caption.copy(color = EditorialColors.textPrimary),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Dismiss",
                        style = EditorialType.caption.copy(color = EditorialColors.accent, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { voiceSearchManager.reset() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (uiState !is SearchUiState.Idle && uiState !is SearchUiState.Loading) {
                SearchFilterRow(
                    filter = selectedFilter,
                    onFilterChange = { viewModel.onFilterChange(it) },
                )
            }

            AnimatedContent(
                targetState = uiState,
                contentKey = { it::class },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "editorial_search_content",
                modifier = Modifier.fillMaxSize(),
            ) { state ->
                when (state) {
                    is SearchUiState.Idle -> {
                        if (searchQuery.isNotBlank()) {
                            TypeaheadList(
                                query = searchQuery,
                                suggestions = searchSuggestions,
                                typeaheadResults = typeaheadResults,
                                currentlyPlayingId = currentlyPlayingId,
                                loadingTrackId = loadingTrackId,
                                isPlaying = playbackState.isPlaying,
                                onFillQuery = { term ->
                                    searchQuery = term
                                    viewModel.onQueryChanged(term)
                                },
                                onSearchTerm = { term ->
                                    searchQuery = term
                                    viewModel.performSearch(term)
                                    focusManager.clearFocus()
                                },
                                onOpenResult = ::openResult,
                                onBrowseResult = { result ->
                                    focusManager.clearFocus()
                                    when (result.resolveBrowseKind()) {
                                        SearchBrowseKind.ARTIST -> onArtistNavigate(result.videoId)
                                        SearchBrowseKind.ALBUM -> onAlbumNavigate(result.videoId)
                                        SearchBrowseKind.PLAYLIST -> onPlaylistNavigate(result.videoId)
                                        SearchBrowseKind.SONG_OR_VIDEO -> openResult(result)
                                    }
                                },
                            )
                        } else {
                            SearchIdleContent(
                                recentSearches = recentSearches,
                                isHistoryLoaded = isHistoryLoaded,
                                exploreState = exploreState,
                                onRecentClick = { result ->
                                    searchQuery = result.title
                                    viewModel.performSearch(result.title)
                                    focusManager.clearFocus()
                                },
                                onRemoveRecent = { result -> viewModel.removeSearchTrack(result.videoId) },
                                onCategoryClick = { category ->
                                    onCategoryNavigate(category.title, category.browseId, category.params)
                                },
                                onRetryExplore = { viewModel.loadExplore(force = true) },
                            )
                        }
                    }

                    is SearchUiState.Loading -> SearchLoadingSkeleton()

                    is SearchUiState.Success -> SearchResultsContent(
                        query = searchQuery,
                        results = searchResultsList,
                        filter = selectedFilter,
                        topMatch = topMatch,
                        spellCorrection = state.spellCorrection,
                        loadingMore = loadingMore,
                        currentlyPlayingId = currentlyPlayingId,
                        loadingTrackId = loadingTrackId,
                        isBuffering = playbackState.isBuffering,
                        isPlaying = playbackState.isPlaying,
                        onLoadMore = { viewModel.loadMoreSearchResults() },
                        onFilterChange = { viewModel.onFilterChange(it) },
                        onOpenResult = ::openResult,
                        onBrowseResult = { result ->
                            when (result.resolveBrowseKind()) {
                                SearchBrowseKind.ARTIST -> onArtistNavigate(result.videoId)
                                SearchBrowseKind.ALBUM -> onAlbumNavigate(result.videoId)
                                SearchBrowseKind.PLAYLIST -> onPlaylistNavigate(result.videoId)
                                SearchBrowseKind.SONG_OR_VIDEO -> openResult(result)
                            }
                        },
                    )

                    is SearchUiState.Empty -> EditorialEmptyState(
                        icon = Icons.Rounded.Search,
                        title = "No results for “${searchQuery.trim()}”",
                        message = "Check the spelling or try a song, artist, album or playlist name.",
                        modifier = Modifier.padding(top = 28.dp),
                        actionLabel = "Clear search",
                        onAction = {
                            searchQuery = ""
                            viewModel.clearSearch()
                        },
                    )

                    is SearchUiState.Error -> EditorialEmptyState(
                        icon = Icons.Rounded.Refresh,
                        title = "Couldn't complete that search",
                        message = state.message.ifBlank { "Check your connection and try again." },
                        modifier = Modifier.padding(top = 28.dp),
                        actionLabel = "Try again",
                        onAction = {
                            if (searchQuery.isNotBlank()) viewModel.performSearch(searchQuery)
                        },
                    )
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

@Composable
private fun SearchInputField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    onVoiceClick: () -> Unit,
    isListening: Boolean,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(SearchFieldShape)
            .background(if (focused) EditorialColors.fieldFocused else EditorialColors.field)
            .border(
                width = 1.dp,
                color = if (focused) EditorialColors.accent.copy(alpha = 0.65f) else EditorialColors.hairline,
                shape = SearchFieldShape,
            )
            .clickable { focusRequester.requestFocus() }
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = EditorialColors.textSecondary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = if (isListening) "Listening…" else "Artists, Songs, Lyrics, and More",
                    style = EditorialType.trackTitle.copy(
                        fontWeight = FontWeight.Normal,
                        color = EditorialColors.textTertiary,
                        fontSize = 15.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = EditorialType.trackTitle.copy(fontWeight = FontWeight.Normal, fontSize = 16.sp),
                cursorBrush = SolidColor(EditorialColors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = EditorialColors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isListening) EditorialColors.accent else Color.Transparent)
                .clickable(onClick = onVoiceClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = if (isListening) "Stop voice search" else "Search by voice",
                tint = if (isListening) Color.White else EditorialColors.textSecondary,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun SearchFilterRow(
    filter: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = EditorialDimens.pageHorizontal, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchFilter.entries.forEach { entry ->
            val selected = entry == filter
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) EditorialColors.textPrimary else EditorialColors.fill)
                    .clickable { onFilterChange(entry) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = entry.label,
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
private fun SearchIdleContent(
    recentSearches: List<SearchResult>,
    isHistoryLoaded: Boolean,
    exploreState: ExploreUiState,
    onRecentClick: (SearchResult) -> Unit,
    onRemoveRecent: (SearchResult) -> Unit,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetryExplore: () -> Unit,
) {
    val listState = rememberLazyListState()
    val browseCategories = remember(exploreState) {
        (exploreState as? ExploreUiState.Success)?.sections.orEmpty()
            .flatMap { it.items }
            .distinctBy { it.browseId to it.params }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 212.dp),
    ) {
        if (isHistoryLoaded && recentSearches.isNotEmpty()) {
            item(key = "recent_searches_header") {
                Spacer(Modifier.height(8.dp))
                EditorialSectionHeader(title = "Recent Searches")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = EditorialDimens.pageHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    recentSearches.take(8).forEach { result ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(EditorialColors.fill)
                                .clickable { onRecentClick(result) }
                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = result.title,
                                style = EditorialType.caption.copy(color = EditorialColors.textPrimary, fontSize = 13.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp),
                            )
                            Spacer(Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable { onRemoveRecent(result) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove ${result.title} from recent searches",
                                    tint = EditorialColors.textSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "browse_categories_header") {
            Spacer(Modifier.height(18.dp))
            EditorialSectionHeader(
                title = "Browse Categories",
                subtitle = "Moods, genres and moments to explore",
            )
            Spacer(Modifier.height(12.dp))
        }

        when (exploreState) {
            is ExploreUiState.Loading -> {
                item(key = "browse_categories_loading") {
                    Column(
                        modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(4) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                repeat(2) {
                                    EditorialSkeletonBox(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1.62f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is ExploreUiState.Error -> {
                item(key = "browse_categories_error") {
                    EditorialEmptyState(
                        icon = Icons.Rounded.Refresh,
                        title = "Categories unavailable",
                        message = exploreState.message.ifBlank { "Check your connection and try again." },
                        actionLabel = "Try again",
                        onAction = onRetryExplore,
                    )
                }
            }
            is ExploreUiState.Success -> {
                items(
                    items = browseCategories.chunked(2),
                    key = { row -> "browse_row_" + row.joinToString("|") { "${it.browseId}:${it.params.orEmpty()}" } },
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = EditorialDimens.pageHorizontal)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        row.forEach { category ->
                            EditorialCategoryCard(
                                item = category,
                                onClick = { onCategoryClick(category) },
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

@Composable
private fun TypeaheadList(
    query: String,
    suggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    currentlyPlayingId: String?,
    loadingTrackId: String?,
    isPlaying: Boolean,
    onFillQuery: (String) -> Unit,
    onSearchTerm: (String) -> Unit,
    onOpenResult: (SearchResult) -> Unit,
    onBrowseResult: (SearchResult) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 212.dp),
    ) {
        itemsIndexed(
            items = suggestions.take(5),
            key = { index, term -> "suggestion_${index}_$term" },
        ) { index, term ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSearchTerm(term) }
                    .padding(horizontal = EditorialDimens.pageHorizontal, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (index == 0) Icons.Rounded.Search else Icons.Rounded.NorthWest,
                    contentDescription = null,
                    tint = EditorialColors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = term,
                    style = EditorialType.trackTitle.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(
                modifier = Modifier
                    .padding(start = 50.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(EditorialColors.hairline),
            )
        }

        if (typeaheadResults.isNotEmpty()) {
            item(key = "typeahead_results_header") {
                Spacer(Modifier.height(12.dp))
                EditorialSectionHeader(title = "Top Results")
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(
                items = typeaheadResults.take(6),
                key = { index, result -> "typeahead_${result.videoId}_$index" },
            ) { index, result ->
                val kind = result.resolveBrowseKind()
                if (kind == SearchBrowseKind.SONG_OR_VIDEO) {
                    EditorialTrackRow(
                        track = result,
                        isPlaying = isPlaying && result.videoId == currentlyPlayingId,
                        isLoading = loadingTrackId == result.videoId,
                        onClick = { onOpenResult(result) },
                    )
                } else {
                    EditorialBrowseResultRow(
                        result = result,
                        onClick = { onBrowseResult(result) },
                    )
                }
                if (index < typeaheadResults.take(6).lastIndex) {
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
}

@Composable
private fun SearchLoadingSkeleton() {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        repeat(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EditorialDimens.pageHorizontal, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorialSkeletonBox(modifier = Modifier.size(EditorialDimens.rowArt))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    EditorialSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(14.dp),
                    )
                    Spacer(Modifier.height(7.dp))
                    EditorialSkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .height(11.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultsContent(
    query: String,
    results: List<SearchResult>,
    filter: SearchFilter,
    topMatch: SearchResult?,
    spellCorrection: String?,
    loadingMore: Boolean,
    currentlyPlayingId: String?,
    loadingTrackId: String?,
    isBuffering: Boolean,
    isPlaying: Boolean,
    onLoadMore: () -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onOpenResult: (SearchResult) -> Unit,
    onBrowseResult: (SearchResult) -> Unit,
) {
    if (results.isEmpty()) {
        EditorialEmptyState(
            icon = Icons.Rounded.Search,
            title = "No results for “${query.trim()}”",
            message = "Try a different spelling or a broader search term.",
            modifier = Modifier.padding(top = 28.dp),
        )
        return
    }
    val listState = rememberLazyListState()
    val resultSections = remember(results, filter, topMatch) {
        if (filter != SearchFilter.ALL) {
            emptyList()
        } else {
            val effectiveTop = topMatch ?: results.firstOrNull()
            val rowsWithoutTop = if (effectiveTop != null && effectiveTop.resolveBrowseKind() != SearchBrowseKind.SONG_OR_VIDEO) {
                results.filter { it.videoId != effectiveTop.videoId }
            } else {
                results
            }
            searchSections(rowsWithoutTop, filter)
        }
    }
    LaunchedEffect(listState, results, loadingMore) {
        snapshotFlow {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) to layout.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (total > 0 && lastVisible >= total - 4) onLoadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 212.dp),
    ) {
        if (!spellCorrection.isNullOrBlank()) {
            item(key = "spell_correction") {
                Text(
                    text = "Showing results for “$spellCorrection”",
                    style = EditorialType.caption.copy(color = EditorialColors.accent),
                    modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal, vertical = 6.dp),
                )
            }
        }

        if (filter == SearchFilter.ALL) {
            val effectiveTop = topMatch ?: results.firstOrNull()
            if (effectiveTop != null) {
                item(key = "top_match") {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        EditorialSectionHeader(title = "Top Result")
                        Spacer(Modifier.height(12.dp))
                        SearchTopResultCard(
                            result = effectiveTop,
                            isPlaying = isPlaying && effectiveTop.videoId == currentlyPlayingId,
                            isLoading = loadingTrackId == effectiveTop.videoId,
                            onClick = {
                                if (effectiveTop.resolveBrowseKind() == SearchBrowseKind.SONG_OR_VIDEO) {
                                    onOpenResult(effectiveTop)
                                } else {
                                    onBrowseResult(effectiveTop)
                                }
                            },
                            onPlay = { onOpenResult(effectiveTop) },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            resultSections.forEach { section ->
                section.title?.let { title ->
                    item(key = "section_header_$title") {
                        Spacer(Modifier.height(10.dp))
                        EditorialSectionHeader(
                            title = title,
                            actionLabel = "See All",
                            onAction = { section.filter?.let(onFilterChange) },
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
                itemsIndexed(
                    items = section.rows,
                    key = { index, item -> "res_${section.title}_${item.videoId}_$index" },
                ) { index, row ->
                    SearchResultRow(
                        result = row,
                        isPlaying = isPlaying && row.videoId == currentlyPlayingId,
                        isBuffering = isBuffering && row.videoId == currentlyPlayingId,
                        isLoading = loadingTrackId == row.videoId,
                        onOpenResult = onOpenResult,
                        onBrowseResult = onBrowseResult,
                    )
                    if (index < section.rows.lastIndex) {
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
        } else {
            itemsIndexed(
                items = results,
                key = { index, item -> "filtered_${item.videoId}_$index" },
            ) { index, row ->
                SearchResultRow(
                    result = row,
                    isPlaying = isPlaying && row.videoId == currentlyPlayingId,
                    isBuffering = isBuffering && row.videoId == currentlyPlayingId,
                    isLoading = loadingTrackId == row.videoId,
                    onOpenResult = onOpenResult,
                    onBrowseResult = onBrowseResult,
                )
                if (index < results.lastIndex) {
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

        if (loadingMore) {
            item(key = "search_loading_more") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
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

@Composable
private fun SearchTopResultCard(
    result: SearchResult,
    isPlaying: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EditorialColors.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val kind = result.resolveBrowseKind()
            EditorialArtwork(
                model = editorialArtworkUrl(result.thumbnailUrl),
                contentDescription = result.title,
                shape = if (kind == SearchBrowseKind.ARTIST) CircleShape else RoundedCornerShape(10.dp),
                modifier = Modifier.size(88.dp),
                placeholderIcon = if (kind == SearchBrowseKind.ARTIST) Icons.Rounded.Person else Icons.Rounded.MusicNote,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = EditorialType.sectionTitle.copy(fontSize = 20.sp, lineHeight = 24.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = result.uploader.ifBlank { "Unknown artist" },
                    style = EditorialType.trackSubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when (kind) {
                        SearchBrowseKind.ARTIST -> "Artist"
                        SearchBrowseKind.ALBUM -> "Album"
                        SearchBrowseKind.PLAYLIST -> "Playlist"
                        SearchBrowseKind.SONG_OR_VIDEO -> if (result.type == "video") "Video" else "Song"
                    },
                    style = EditorialType.caption,
                    maxLines = 1,
                )
            }
        }
        if (kind(result) == SearchBrowseKind.SONG_OR_VIDEO) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = EditorialColors.accent,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                }
                EditorialPlayButton(
                    onClick = onPlay,
                    contentDescription = if (isPlaying) "Playing ${result.title}" else "Play ${result.title}",
                )
            }
        }
    }
}

private fun kind(result: SearchResult): SearchBrowseKind = result.resolveBrowseKind()

@Composable
private fun SearchResultRow(
    result: SearchResult,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLoading: Boolean,
    onOpenResult: (SearchResult) -> Unit,
    onBrowseResult: (SearchResult) -> Unit,
) {
    val kind = result.resolveBrowseKind()
    if (kind == SearchBrowseKind.SONG_OR_VIDEO) {
        EditorialTrackRow(
            track = result,
            isPlaying = isPlaying,
            isLoading = isLoading,
            onClick = { onOpenResult(result) },
        )
    } else {
        EditorialBrowseResultRow(
            result = result,
            onClick = { onBrowseResult(result) },
        )
    }
}

@Composable
private fun EditorialBrowseResultRow(
    result: SearchResult,
    onClick: () -> Unit,
) {
    val kind = result.resolveBrowseKind()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = EditorialDimens.pageHorizontal, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorialArtwork(
            model = editorialArtworkUrl(result.thumbnailUrl),
            contentDescription = result.title,
            shape = if (kind == SearchBrowseKind.ARTIST) CircleShape else RoundedCornerShape(8.dp),
            modifier = Modifier.size(48.dp),
            placeholderIcon = if (kind == SearchBrowseKind.ARTIST) Icons.Rounded.Person else Icons.Rounded.MusicNote,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = EditorialType.trackTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(
                        when (kind) {
                            SearchBrowseKind.ARTIST -> "Artist"
                            SearchBrowseKind.ALBUM -> "Album"
                            SearchBrowseKind.PLAYLIST -> "Playlist"
                            SearchBrowseKind.SONG_OR_VIDEO -> "Song"
                        }
                    )
                    if (result.uploader.isNotBlank() && kind != SearchBrowseKind.ARTIST) {
                        append(" · ")
                        append(result.uploader)
                    }
                },
                style = EditorialType.trackSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
