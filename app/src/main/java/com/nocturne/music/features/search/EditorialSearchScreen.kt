package com.nocturne.music.features.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialEmptyState
import com.nocturne.music.core.components.editorial.EditorialPlayButton
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialSkeletonBox
import com.nocturne.music.core.components.editorial.EditorialTrackRow
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.music.SearchFilter
import com.nocturne.music.core.music.SearchResult
import kotlinx.coroutines.launch

/**
 * Search: Apple Music-inspired two-stage search.
 *
 * Stage 1 (landing): large Search heading, existing profile action, rounded search bar and a
 * two-column grid of real catalog category tiles.
 * Stage 2 (dedicated, full-screen): auto-focused search field with back arrow, persisted
 * Recently Searched list with Clear/remove actions, typeahead and full grouped results.
 *
 * Search state stays in [SearchViewModel]; playback still goes through the existing
 * PlaybackController. This file is presentation only.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EditorialSearchScreen(
    onTrackPlay: (Boolean) -> Unit,
    onCategoryNavigate: (title: String, browseId: String, params: String?) -> Unit = { _, _, _ -> },
    onArtistNavigate: (String) -> Unit = {},
    onAlbumNavigate: (String) -> Unit = {},
    onPlaylistNavigate: (String) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onSearchExpandedChange: (Boolean) -> Unit = {},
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
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var isLoadingTrack by remember { mutableStateOf(false) }
    var loadingTrackId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val landingListState = rememberLazyListState()
    val searchFieldFocusRequester = remember { FocusRequester() }

    val voiceSearchManager = remember { VoiceSearchManager(context) }
    val voiceSearchState by voiceSearchManager.state.collectAsStateWithLifecycle()
    val voiceAmplitude by voiceSearchManager.voiceAmplitude.collectAsStateWithLifecycle()
    val latestOnSearchExpandedChange by rememberUpdatedState(onSearchExpandedChange)

    DisposableEffect(Unit) {
        onDispose {
            voiceSearchManager.cleanup()
            latestOnSearchExpandedChange(false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshRegion()
    }
    LaunchedEffect(searchExpanded) {
        latestOnSearchExpandedChange(searchExpanded)
    }

    fun closeDedicatedSearch() {
        searchQuery = ""
        viewModel.clearSearch()
        voiceSearchManager.reset()
        focusManager.clearFocus()
        keyboardController?.hide()
        searchExpanded = false
        latestOnSearchExpandedChange(false)
    }
    BackHandler(enabled = searchExpanded) {
        closeDedicatedSearch()
    }

    fun submitSearch(rawQuery: String) {
        val term = rawQuery.trim()
        if (term.isBlank()) return
        searchQuery = term
        viewModel.performSearch(term)
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    // Dedicated screen: focus the field and raise the keyboard automatically once attached.
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            kotlinx.coroutines.delay(120L)
            if (searchExpanded) {
                try {
                    searchFieldFocusRequester.requestFocus()
                } catch (_: Throwable) {
                    // Field may already have been disposed if the user backed out immediately.
                }
                keyboardController?.show()
            }
        }
    }

    LaunchedEffect(voiceSearchState) {
        when (val state = voiceSearchState) {
            is VoiceSearchState.Success -> {
                val resultText = state.text.trim()
                if (resultText.isNotBlank()) submitSearch(resultText)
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
                submitSearch(resultText)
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

    fun recordBrowseResult(result: SearchResult) {
        if (result.resolveBrowseKind() != SearchBrowseKind.PLAYLIST) {
            viewModel.recordSearchResult(result)
        }
    }

    fun openResult(result: SearchResult) {
        focusManager.clearFocus()
        keyboardController?.hide()
        when (result.resolveBrowseKind()) {
            SearchBrowseKind.ARTIST -> {
                recordBrowseResult(result)
                onArtistNavigate(result.videoId)
            }
            SearchBrowseKind.PLAYLIST -> onPlaylistNavigate(result.videoId)
            SearchBrowseKind.ALBUM -> {
                recordBrowseResult(result)
                onAlbumNavigate(result.videoId)
            }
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

    fun openBrowseResult(result: SearchResult) {
        openResult(result)
    }

    val voiceErrorMessage = (voiceSearchState as? VoiceSearchState.Error)?.message
    val isListening = voiceSearchState is VoiceSearchState.Listening ||
        voiceSearchState is VoiceSearchState.Processing

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorialColors.canvas),
    ) {
        AnimatedContent(
            targetState = searchExpanded,
            transitionSpec = {
                if (targetState) {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 10 })
                        .togetherWith(fadeOut(tween(140)))
                } else {
                    fadeIn(tween(220)).togetherWith(
                        fadeOut(tween(140)) + slideOutHorizontally(tween(220)) { it / 10 }
                    )
                }
            },
            label = "search_landing_to_active",
        ) { expanded ->
            if (!expanded) {
                SearchLandingScreen(
                    exploreState = exploreState,
                    listState = landingListState,
                    onOpenSearch = {
                        voiceSearchManager.reset()
                        searchExpanded = true
                        latestOnSearchExpandedChange(true)
                    },
                    onProfileClick = onProfileClick,
                    onCategoryClick = { category ->
                        onCategoryNavigate(category.title, category.browseId, category.params)
                    },
                    onRetryExplore = { viewModel.loadExplore(force = true) },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                DedicatedSearchContent(
                    query = searchQuery,
                    onQueryChange = { value ->
                        searchQuery = value
                        viewModel.onQueryChanged(value)
                    },
                    onSearch = ::submitSearch,
                    onClearQuery = {
                        searchQuery = ""
                        viewModel.clearSearch()
                        voiceSearchManager.reset()
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                    onVoiceClick = ::toggleVoiceSearch,
                    isListening = isListening,
                    voiceErrorMessage = voiceErrorMessage,
                    onDismissVoiceError = { voiceSearchManager.reset() },
                    onBack = ::closeDedicatedSearch,
                    focusRequester = searchFieldFocusRequester,
                    uiState = uiState,
                    selectedFilter = selectedFilter,
                    onFilterChange = { viewModel.onFilterChange(it) },
                    searchSuggestions = searchSuggestions,
                    typeaheadResults = typeaheadResults,
                    searchResultsList = searchResultsList,
                    topMatch = topMatch,
                    loadingMore = loadingMore,
                    recentSearches = recentSearches,
                    isHistoryLoaded = isHistoryLoaded,
                    currentlyPlayingId = currentlyPlayingId,
                    loadingTrackId = loadingTrackId,
                    isBuffering = playbackState.isBuffering,
                    isPlaying = playbackState.isPlaying,
                    onLoadMore = { viewModel.loadMoreSearchResults() },
                    onOpenResult = ::openResult,
                    onBrowseResult = ::openBrowseResult,
                    onFillQuery = { term ->
                        searchQuery = term
                        viewModel.onQueryChanged(term)
                    },
                    onSearchTerm = ::submitSearch,
                    onRecentClick = { result ->
                        // A recent item behaves exactly like the matching search result: songs start
                        // playing immediately, artists/albums/playlists open their own page. It never
                        // re-runs a text search or replaces the Recently Searched list.
                        openResult(result)
                    },
                    onRemoveRecent = { result -> viewModel.removeSearchTrack(result.videoId) },
                    onClearHistory = { viewModel.clearSearchHistory() },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = if (searchExpanded) 24.dp else 188.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
        )
    }
}

@Composable
private fun DedicatedSearchContent(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onClearQuery: () -> Unit,
    onVoiceClick: () -> Unit,
    isListening: Boolean,
    voiceErrorMessage: String?,
    onDismissVoiceError: () -> Unit,
    onBack: () -> Unit,
    focusRequester: FocusRequester,
    uiState: SearchUiState,
    selectedFilter: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
    searchSuggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    searchResultsList: List<SearchResult>,
    topMatch: SearchResult?,
    loadingMore: Boolean,
    recentSearches: List<SearchResult>,
    isHistoryLoaded: Boolean,
    currentlyPlayingId: String?,
    loadingTrackId: String?,
    isBuffering: Boolean,
    isPlaying: Boolean,
    onLoadMore: () -> Unit,
    onOpenResult: (SearchResult) -> Unit,
    onBrowseResult: (SearchResult) -> Unit,
    onFillQuery: (String) -> Unit,
    onSearchTerm: (String) -> Unit,
    onRecentClick: (SearchResult) -> Unit,
    onRemoveRecent: (SearchResult) -> Unit,
    onClearHistory: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorialColors.canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        DedicatedSearchTopBar(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onClearQuery = onClearQuery,
            onVoiceClick = onVoiceClick,
            isListening = isListening,
            onBack = onBack,
            focusRequester = focusRequester,
        )

        if (voiceErrorMessage != null) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EditorialColors.surfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = voiceErrorMessage,
                    style = EditorialType.caption.copy(color = EditorialColors.textPrimary),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Dismiss",
                    style = EditorialType.caption.copy(
                        color = EditorialColors.accent,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismissVoiceError)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (uiState !is SearchUiState.Idle && uiState !is SearchUiState.Loading) {
            Spacer(Modifier.height(2.dp))
            SearchFilterRow(
                filter = selectedFilter,
                onFilterChange = onFilterChange,
            )
            Spacer(Modifier.height(4.dp))
        } else {
            Spacer(Modifier.height(2.dp))
        }

        AnimatedContent(
            targetState = uiState,
            contentKey = { it::class },
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "dedicated_search_content",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { state ->
            when (state) {
                is SearchUiState.Idle -> {
                    if (query.isBlank()) {
                        RecentlySearchedContent(
                            recentSearches = recentSearches,
                            isHistoryLoaded = isHistoryLoaded,
                            onRecentClick = onRecentClick,
                            onRemoveRecent = onRemoveRecent,
                            onClearHistory = onClearHistory,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TypeaheadList(
                            query = query,
                            suggestions = searchSuggestions,
                            typeaheadResults = typeaheadResults,
                            currentlyPlayingId = currentlyPlayingId,
                            loadingTrackId = loadingTrackId,
                            isPlaying = isPlaying,
                            onFillQuery = onFillQuery,
                            onSearchTerm = onSearchTerm,
                            onOpenResult = onOpenResult,
                            onBrowseResult = onBrowseResult,
                        )
                    }
                }

                is SearchUiState.Loading -> SearchLoadingSkeleton()

                is SearchUiState.Success -> SearchResultsContent(
                    query = query,
                    results = searchResultsList,
                    filter = selectedFilter,
                    topMatch = topMatch,
                    spellCorrection = state.spellCorrection,
                    loadingMore = loadingMore,
                    currentlyPlayingId = currentlyPlayingId,
                    loadingTrackId = loadingTrackId,
                    isBuffering = isBuffering,
                    isPlaying = isPlaying,
                    onLoadMore = onLoadMore,
                    onFilterChange = onFilterChange,
                    onOpenResult = onOpenResult,
                    onBrowseResult = onBrowseResult,
                )

                is SearchUiState.Empty -> EditorialEmptyState(
                    icon = Icons.Rounded.Search,
                    title = "No results for “${query.trim()}”",
                    message = "Check the spelling or try a song, artist, album or lyrics title.",
                    modifier = Modifier.padding(top = 24.dp),
                    actionLabel = "Clear search",
                    onAction = onClearQuery,
                )

                is SearchUiState.Error -> EditorialEmptyState(
                    icon = Icons.Rounded.Refresh,
                    title = "Couldn't complete that search",
                    message = state.message.ifBlank { "Check your connection and try again." },
                    modifier = Modifier.padding(top = 24.dp),
                    actionLabel = "Try again",
                    onAction = {
                        if (query.isNotBlank()) onSearch(query)
                    },
                )
            }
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
        contentPadding = PaddingValues(bottom = 24.dp),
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
                androidx.compose.material3.Icon(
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
            modifier = Modifier.padding(top = 24.dp),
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
        contentPadding = PaddingValues(bottom = 32.dp),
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
