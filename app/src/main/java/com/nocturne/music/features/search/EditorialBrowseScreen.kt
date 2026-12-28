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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nocturne.music.core.components.FluidPullRefreshIndicator
import com.nocturne.music.core.components.editorial.EditorialArtwork
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialEmptyState
import com.nocturne.music.core.components.editorial.EditorialHeroCard
import com.nocturne.music.core.components.editorial.EditorialIconButton
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialSkeletonBox
import com.nocturne.music.core.components.editorial.EditorialType
import com.nocturne.music.core.music.MoodCategoryCurator
import com.nocturne.music.core.music.MoodGenre
import com.nocturne.music.core.music.MoodGenreSection
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding

/**
 * New / Browse: a data-driven editorial discovery surface built from the catalog's real
 * mood and genre collections. No categories are hardcoded; whatever the provider returns is
 * rendered, including empty and error states.
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun EditorialBrowseScreen(
    onCategoryNavigate: (title: String, browseId: String, params: String?) -> Unit,
    onSearchClick: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val exploreState by viewModel.exploreState.collectAsStateWithLifecycle()
    val pullRefreshState = rememberPullRefreshState(
        refreshing = exploreState is ExploreUiState.Loading,
        onRefresh = { viewModel.loadExplore(force = true) },
    )
    val sections = remember(exploreState) {
        (exploreState as? ExploreUiState.Success)?.sections.orEmpty().mapNotNull { section ->
            val uniqueItems = section.items.distinctBy { it.browseId to it.params }
            if (uniqueItems.isEmpty()) null else section.copy(items = uniqueItems)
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
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 212.dp),
        ) {
            item(key = "browse_header") {
                BrowseHeader(onSearchClick = onSearchClick)
            }

            when (val state = exploreState) {
                is ExploreUiState.Loading -> {
                    item(key = "browse_skeleton") {
                        BrowseSkeleton()
                    }
                }
                is ExploreUiState.Error -> {
                    item(key = "browse_error") {
                        EditorialEmptyState(
                            icon = Icons.Rounded.Refresh,
                            title = "Browse is taking a break",
                            message = state.message.ifBlank { "The catalog didn't return any collections. Check your connection and try again." },
                            actionLabel = "Try again",
                            onAction = { viewModel.loadExplore(force = true) },
                        )
                    }
                }
                is ExploreUiState.Success -> {
                    val hero = sections.firstOrNull()?.items?.firstOrNull()
                    if (hero != null) {
                        item(key = "browse_hero") {
                            EditorialSectionHeader(
                                title = "Featured",
                                subtitle = "Start with something new",
                                modifier = Modifier.padding(top = 10.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            EditorialHeroCard(
                                eyebrow = sections.firstOrNull()?.title.orEmpty().ifBlank { "Browse" },
                                title = hero.title,
                                subtitle = "Explore this collection",
                                artworkModel = hero.thumbnailUrl,
                                onClick = { onCategoryNavigate(hero.title, hero.browseId, hero.params) },
                                modifier = Modifier
                                    .padding(horizontal = EditorialDimens.pageHorizontal)
                                    .fillMaxWidth()
                                    .height(EditorsHeroHeight),
                            )
                        }
                    }
                    items(
                        items = sections,
                        key = { section -> "browse_section_${section.title}_${section.items.firstOrNull()?.browseId}" },
                    ) { section ->
                        BrowseSection(
                            section = section,
                            onCategoryClick = { item -> onCategoryNavigate(item.title, item.browseId, item.params) },
                        )
                    }
                }
            }
        }

        FluidPullRefreshIndicator(
            refreshing = exploreState is ExploreUiState.Loading,
            state = pullRefreshState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
            color = EditorialColors.accent,
        )
    }
}

private val EditorsHeroHeight = 204.dp

@Composable
private fun BrowseHeader(onSearchClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialDimens.pageHorizontal)
            .padding(top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "New",
                style = EditorialType.pageTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Moods, genres and fresh discoveries",
                style = EditorialType.cardSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        EditorialIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = "Search",
            onClick = onSearchClick,
        )
    }
}

@Composable
private fun BrowseSection(
    section: MoodGenreSection,
    onCategoryClick: (MoodGenre) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 26.dp)) {
        EditorialSectionHeader(
            title = section.title.ifBlank { "Explore" },
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            section.items.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { item ->
                        EditorialCategoryCard(
                            item = item,
                            onClick = { onCategoryClick(item) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun EditorialCategoryCard(
    item: MoodGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = remember(item.title) { MoodCategoryCurator.curate(item) }
    val context = LocalContext.current
    val imageRequest = remember(item.thumbnailUrl) {
        item.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context).data(url).crossfade(180).build()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .aspectRatio(1.62f)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = info.gradientColors,
                    start = androidx.compose.ui.geometry.Offset.Zero,
                    end = androidx.compose.ui.geometry.Offset.Infinite,
                )
            )
            .clickable(onClick = onClick),
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Dark scrim keeps the title readable over bright or dark artwork.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.04f),
                        0.45f to Color.Black.copy(alpha = 0.10f),
                        1.0f to Color.Black.copy(alpha = 0.74f),
                    )
                ),
        )
        Text(
            text = info.title.ifBlank { item.title },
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun BrowseSkeleton() {
    Column(modifier = Modifier.padding(top = 10.dp)) {
        EditorialSkeletonBox(
            modifier = Modifier
                .padding(horizontal = EditorialDimens.pageHorizontal)
                .fillMaxWidth(0.4f)
                .height(18.dp),
        )
        Spacer(Modifier.height(12.dp))
        EditorialSkeletonBox(
            modifier = Modifier
                .padding(horizontal = EditorialDimens.pageHorizontal)
                .fillMaxWidth()
                .height(EditorsHeroHeight),
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(28.dp))
        repeat(3) {
            EditorialSkeletonBox(
                modifier = Modifier
                    .padding(horizontal = EditorialDimens.pageHorizontal)
                    .fillMaxWidth(0.38f)
                    .height(18.dp),
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.padding(horizontal = EditorialDimens.pageHorizontal),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                repeat(2) {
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
            Spacer(Modifier.height(26.dp))
        }
    }
}
