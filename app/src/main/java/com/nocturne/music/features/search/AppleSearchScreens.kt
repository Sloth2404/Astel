package com.nocturne.music.features.search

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialSkeletonBox
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.components.editorial.editorialArtworkUrl
import com.nocturne.music.core.music.MoodCategoryCurator
import com.nocturne.music.core.music.MoodGenre
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding

private val SearchFieldShape = RoundedCornerShape(26.dp)
private val CategoryTileShape = RoundedCornerShape(18.dp)
internal const val SEARCH_FIELD_PLACEHOLDER = "Artists, Songs, Lyrics and more"

/**
 * Apple Music-inspired Search landing page: a large Search title with the existing profile
 * entry point, a rounded tappable search field, and a two-column grid of the real catalog
 * mood/genre categories returned by the existing explore pipeline.
 */
@Composable
internal fun SearchLandingScreen(
    exploreState: ExploreUiState,
    listState: LazyListState,
    onOpenSearch: () -> Unit,
    onProfileClick: () -> Unit,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetryExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = remember(exploreState) {
        (exploreState as? ExploreUiState.Success)?.sections.orEmpty()
            .flatMap { it.items }
            .distinctBy { it.browseId to it.params }
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(EditorialColors.canvas)
            .statusBarsPadding()
            .landscapeSafeHorizontalPadding(),
        contentPadding = PaddingValues(bottom = 196.dp),
    ) {
        item(key = "search_landing_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Search",
                    style = EditorialType.pageTitle.copy(
                        fontSize = 38.sp,
                        lineHeight = 42.sp,
                        letterSpacing = (-1.1).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(EditorialColors.fill)
                        .clickable(role = Role.Button, onClick = onProfileClick),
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

        item(key = "search_landing_bar") {
            SearchLandingBar(
                onClick = onOpenSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 18.dp, bottom = 24.dp),
            )
        }

        when (exploreState) {
            is ExploreUiState.Loading -> {
                items(
                    items = listOf(0, 1, 2, 3),
                    key = { "search_landing_loading_$it" },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(2) {
                            EditorialSkeletonBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.62f),
                                shape = CategoryTileShape,
                            )
                        }
                    }
                }
            }

            is ExploreUiState.Error -> {
                item(key = "search_landing_error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Categories unavailable",
                            style = EditorialType.trackTitle.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                color = EditorialColors.textPrimary,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = exploreState.message.ifBlank { "Check your connection and try again." },
                            style = EditorialType.trackSubtitle,
                            color = EditorialColors.textSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Try again",
                            style = EditorialType.trackTitle.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = EditorialColors.accent,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onRetryExplore)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            is ExploreUiState.Success -> {
                if (categories.isEmpty()) {
                    item(key = "search_landing_empty_categories") {
                        Text(
                            text = "No categories available right now.",
                            style = EditorialType.trackSubtitle,
                            color = EditorialColors.textSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                        )
                    }
                } else {
                    items(
                        items = categories.chunked(2),
                        key = { row ->
                            "search_category_" + row.joinToString("|") { "${it.browseId}:${it.params.orEmpty()}" }
                        },
                    ) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            row.forEach { category ->
                                SearchCategoryTile(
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
}

@Composable
private fun SearchLandingBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(SearchFieldShape)
            .background(EditorialColors.field)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = EditorialColors.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = SEARCH_FIELD_PLACEHOLDER,
            style = EditorialType.trackTitle.copy(
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                color = EditorialColors.textTertiary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Real catalog category tile: artwork-backed with a subtle category-colour wash and a light
 * bottom scrim for label legibility. No borders, extra badges or subtitles.
 */
@Composable
private fun SearchCategoryTile(
    item: MoodGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val curated = remember(item.title) { MoodCategoryCurator.curate(item) }
    val context = LocalContext.current
    val imageRequest = remember(item.thumbnailUrl) {
        item.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context).data(url).crossfade(200).build()
        }
    }
    val tint = curated.gradientColors.first()
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    Box(
        modifier = modifier
            .aspectRatio(1.62f)
            .clip(CategoryTileShape)
            .background(
                Brush.linearGradient(
                    colors = curated.gradientColors,
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            )
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = grayscaleFilter,
                modifier = Modifier.fillMaxSize(),
            )
            // Apple Music-style tinted photo: a desaturated cover washed in the category's
            // signature colour, then a light bottom fade solely for label legibility.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = 0.46f))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.58f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.46f),
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.60f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.22f),
                        )
                    )
            )
        }
        Text(
            text = item.title.trim().ifBlank { curated.title },
            style = EditorialType.trackTitle.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 21.sp,
                color = Color.White,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/**
 * Dedicated full-screen search top row: back arrow returning to the landing screen plus the
 * prominent rounded search field (auto-focused by the caller when this screen opens).
 */
@Composable
internal fun DedicatedSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onClearQuery: () -> Unit,
    onVoiceClick: () -> Unit,
    isListening: Boolean,
    onBack: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 16.dp)
            .padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Search",
                tint = EditorialColors.textPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(EditorialColors.field)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = EditorialColors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = if (isListening) "Listening…" else SEARCH_FIELD_PLACEHOLDER,
                        style = EditorialType.trackTitle.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = 16.sp,
                            color = EditorialColors.textPrimary.copy(alpha = 0.46f),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = EditorialType.trackTitle.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 16.sp,
                        color = EditorialColors.textPrimary,
                    ),
                    cursorBrush = SolidColor(EditorialColors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClearQuery),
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
                    .clickable(role = Role.Button, onClick = onVoiceClick),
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
}

/**
 * Dedicated search idle content when the query is empty: persisted recent searches in a clean
 * vertical list with artwork, title, artist, subtle dividers, per-row remove and a red Clear.
 */
@Composable
internal fun RecentlySearchedContent(
    recentSearches: List<SearchResult>,
    isHistoryLoaded: Boolean,
    onRecentClick: (SearchResult) -> Unit,
    onRemoveRecent: (SearchResult) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "recent_searched_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp)
                    .padding(top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recently Searched",
                    style = EditorialType.sectionTitle.copy(
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.4).sp,
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isHistoryLoaded && recentSearches.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        style = EditorialType.trackTitle.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = EditorialColors.accent,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onClearHistory)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }

        when {
            !isHistoryLoaded -> {
                items(items = listOf(0, 1, 2), key = { "recent_skeleton_$it" }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorialSkeletonBox(
                            modifier = Modifier.size(52.dp),
                            shape = RoundedCornerShape(8.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            EditorialSkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.56f)
                                    .height(14.dp),
                            )
                            Spacer(Modifier.height(7.dp))
                            EditorialSkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.34f)
                                    .height(11.dp),
                            )
                        }
                    }
                }
            }

            recentSearches.isEmpty() -> {
                item(key = "recent_searched_empty") {
                    Text(
                        text = "No recent searches yet.",
                        style = EditorialType.trackSubtitle.copy(fontSize = 14.sp),
                        color = EditorialColors.textSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }

            else -> {
                itemsIndexed(
                    items = recentSearches,
                    key = { _, item -> "recent_${item.videoId}" },
                ) { index, item ->
                    RecentSearchRow(
                        result = item,
                        onClick = { onRecentClick(item) },
                        onRemove = { onRemoveRecent(item) },
                    )
                    if (index < recentSearches.lastIndex) {
                        Box(
                            modifier = Modifier
                                .padding(start = 84.dp, end = 20.dp)
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(EditorialColors.hairline),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentSearchRow(
    result: SearchResult,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val kind = result.resolveBrowseKind()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 20.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorialArtwork(
            model = editorialArtworkUrl(result.thumbnailUrl),
            contentDescription = result.title,
            shape = if (kind == SearchBrowseKind.ARTIST) CircleShape else RoundedCornerShape(8.dp),
            modifier = Modifier.size(52.dp),
            placeholderIcon = if (kind == SearchBrowseKind.ARTIST) Icons.Rounded.Person else Icons.Rounded.MusicNote,
            showHairline = false,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.title,
                style = EditorialType.trackTitle.copy(fontSize = 16.sp, lineHeight = 20.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = recentSearchSubtitle(result),
                style = EditorialType.trackSubtitle.copy(fontSize = 13.sp, lineHeight = 17.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove ${result.title} from recent searches",
                tint = EditorialColors.textTertiary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

private fun recentSearchSubtitle(result: SearchResult): String {
    return when (result.resolveBrowseKind()) {
        SearchBrowseKind.ARTIST -> "Artist"
        SearchBrowseKind.ALBUM -> result.uploader.ifBlank { "Album" }
        SearchBrowseKind.PLAYLIST -> result.uploader.ifBlank { "Playlist" }
        SearchBrowseKind.SONG_OR_VIDEO -> result.uploader.ifBlank { "Unknown artist" }
    }
}
