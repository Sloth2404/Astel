package com.nocturne.music.features.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nocturne.music.R
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.components.editorial.EditorialDimens
import com.nocturne.music.core.components.editorial.EditorialSectionHeader
import com.nocturne.music.core.components.editorial.EditorialType

/** Rounded corner radius shared by the editorial card and its hairline border. */
internal val HomeHotPickShape = RoundedCornerShape(24.dp)

/** Height-to-width ratio of a Hot Picks editorial card; slightly taller than square. */
private const val HOME_HOT_PICK_ASPECT = 1.06f

/** One authored colour story; each card gets a distinct backdrop so the carousel feels curated. */
private data class HotPickPalette(
    val colors: List<Color>,
    val glow: Color,
    val deep: Color,
    val ring: Color,
)

private val HotPickPalettes = listOf(
    HotPickPalette(
        colors = listOf(Color(0xFFFF6A3D), Color(0xFFE31B54), Color(0xFF5B0E7A)),
        glow = Color(0xFFFFD166),
        deep = Color(0xFF26062F),
        ring = Color(0xFFFFE29A),
    ),
    HotPickPalette(
        colors = listOf(Color(0xFF2563FF), Color(0xFF3B1FD6), Color(0xFF06134F)),
        glow = Color(0xFF66E0FF),
        deep = Color(0xFF050B33),
        ring = Color(0xFFA5F3FC),
    ),
    HotPickPalette(
        colors = listOf(Color(0xFFFFB703), Color(0xFFFB5607), Color(0xFF9D174D)),
        glow = Color(0xFFFFF3B0),
        deep = Color(0xFF3B0A24),
        ring = Color(0xFFFFE08A),
    ),
    HotPickPalette(
        colors = listOf(Color(0xFF00C2A8), Color(0xFF0E7490), Color(0xFF173A8A)),
        glow = Color(0xFFB9FBC0),
        deep = Color(0xFF071F33),
        ring = Color(0xFFC8FAE6),
    ),
    HotPickPalette(
        colors = listOf(Color(0xFFD946EF), Color(0xFF7C3AED), Color(0xFF1E1B6B)),
        glow = Color(0xFFFFC6F0),
        deep = Color(0xFF150A3A),
        ring = Color(0xFFF5C2FF),
    ),
    HotPickPalette(
        colors = listOf(Color(0xFFFF7A59), Color(0xFFC026D3), Color(0xFF312E81)),
        glow = Color(0xFFFFE4A3),
        deep = Color(0xFF160B47),
        ring = Color(0xFFFFD6C9),
    ),
)

/**
 * Hot Picks for You: Apple Music-style editorial recommendation covers.
 *
 * Each card is a real recommendation mix produced by [HomeEditorialComposer] from listening
 * history, the heavy-rotation and artist shelves, speed-dial artists and discovery picks. Cards
 * scroll horizontally with a consistent peek of the next cover and queue their real tracks through
 * the existing Home playback path when pressed.
 */
@Composable
internal fun HomeHotPicksSection(
    picks: HomeHotPicks,
    activeTrackId: String?,
    isPlaying: Boolean,
    onPickClick: (HomeHotPickCard) -> Unit,
    onPickLongClick: (HomeHotPickCard) -> Unit,
) {
    if (picks.cards.isEmpty()) return
    Column {
        EditorialSectionHeader(title = "Hot Picks for You")
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cardWidth = (maxWidth * 0.80f).coerceIn(256.dp, 340.dp)
            val cardHeight = cardWidth * HOME_HOT_PICK_ASPECT
            LazyRow(
                state = rememberLazyListState(),
                contentPadding = PaddingValues(horizontal = EditorialDimens.pageHorizontal),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(
                    items = picks.cards,
                    key = { _, card -> card.id },
                ) { index, card ->
                    val isActive = isPlaying &&
                        activeTrackId != null &&
                        card.tracks.any { it.videoId == activeTrackId }
                    HomeHotPickCardView(
                        card = card,
                        palette = HotPickPalettes[index % HotPickPalettes.size],
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        isActive = isActive,
                        onClick = { onPickClick(card) },
                        onLongClick = { onPickLongClick(card) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHotPickCardView(
    card: HomeHotPickCard,
    palette: HotPickPalette,
    cardWidth: Dp,
    cardHeight: Dp,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val titleSize = if (cardWidth < 290.dp) 20.sp else 23.sp
    val titleLineHeight = if (cardWidth < 290.dp) 24.sp else 27.sp
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.34f),
        offset = Offset(0f, 1.5f),
        blurRadius = 7f,
    )

    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(HomeHotPickShape)
            .background(palette.colors.first())
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Play ${card.title}",
                onLongClickLabel = "More options",
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics(mergeDescendants = true) {},
    ) {
        HotPickBackdrop(palette = palette, modifier = Modifier.matchParentSize())

        HotPickArtworkComposition(
            visuals = card.visuals,
            palette = palette,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            modifier = Modifier.fillMaxSize(),
        )

        // Soft lower scrim keeps the two-line typography readable over any artwork or palette.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(cardHeight * 0.58f)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.40f to Color.Black.copy(alpha = 0.16f),
                        0.76f to Color.Black.copy(alpha = 0.56f),
                        1.0f to Color.Black.copy(alpha = 0.80f),
                    )
                )
        )

        if (isActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 15.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.26f))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Playing",
                    color = Color.White,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                )
            }
        }

        AstelBrandMark(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 13.dp, end = 13.dp)
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 17.dp),
        ) {
            Text(
                text = card.eyebrow,
                style = EditorialType.cardSubtitle.copy(
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.1.sp,
                    shadow = textShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = card.title,
                style = EditorialType.cardTitle.copy(
                    color = Color.White,
                    fontSize = titleSize,
                    lineHeight = titleLineHeight,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    shadow = textShadow,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.dp, Color.White.copy(alpha = 0.14f), HomeHotPickShape)
        )
    }
}

/** Static layered gradient with faint editorial rings and diagonal grain; no animation cost. */
@Composable
private fun HotPickBackdrop(
    palette: HotPickPalette,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = palette.colors,
                start = Offset.Zero,
                end = Offset(w, h),
            )
        )
        val bloomCenter = Offset(w * 0.18f, h * 0.12f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.glow.copy(alpha = 0.62f), palette.glow.copy(alpha = 0.0f)),
                center = bloomCenter,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = bloomCenter,
        )
        val vignetteCenter = Offset(w * 0.92f, h * 0.88f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.deep.copy(alpha = 0.72f), Color.Transparent),
                center = vignetteCenter,
                radius = w * 0.95f,
            ),
            radius = w * 0.95f,
            center = vignetteCenter,
        )

        val ringCenter = Offset(w * 0.58f, h * 0.34f)
        val ringColor = palette.ring.copy(alpha = 0.12f)
        val hairline = 1.dp.toPx()
        for (i in 0..4) {
            drawCircle(
                color = ringColor,
                radius = w * (0.30f + i * 0.11f),
                center = ringCenter,
                style = Stroke(width = hairline),
            )
        }

        val lineCount = 12
        val step = (w + h) / lineCount
        for (i in 0 until lineCount) {
            val startX = i * step - h * 0.25f
            drawLine(
                color = Color.White.copy(alpha = 0.035f),
                start = Offset(startX, 0f),
                end = Offset(startX + h * 0.55f, h),
                strokeWidth = hairline,
            )
        }
    }
}

@Composable
private fun BoxScope.HotPickArtworkComposition(
    visuals: List<HomeHotPickVisual>,
    palette: HotPickPalette,
    cardWidth: Dp,
    cardHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val primary = visuals.firstOrNull() ?: return
    val left = visuals.getOrNull(1)
    val right = visuals.getOrNull(2)
    Box(modifier = modifier) {
        if (left == null) {
            val size = cardWidth * 0.50f
            HotPickCircle(
                visual = primary,
                size = size,
                ringColor = palette.ring.copy(alpha = 0.55f),
                elevation = 14.dp,
                modifier = Modifier.offset(x = cardWidth * 0.25f, y = cardHeight * 0.16f),
            )
            return@Box
        }

        val primarySize = cardWidth * 0.48f
        val primaryLeft = cardWidth * 0.37f
        val primaryTop = cardHeight * 0.115f

        // A soft halo separates the hero portrait from the layered backdrop.
        Box(
            modifier = Modifier
                .offset(
                    x = primaryLeft - cardWidth * 0.06f,
                    y = primaryTop - cardWidth * 0.06f,
                )
                .size(primarySize + cardWidth * 0.12f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.glow.copy(alpha = 0.32f),
                            palette.glow.copy(alpha = 0.0f),
                        )
                    )
                )
        )

        // Smaller supporting portrait sits upper-left, partially tucked behind the hero.
        HotPickCircle(
            visual = left,
            size = cardWidth * 0.275f,
            ringColor = palette.ring.copy(alpha = 0.55f),
            elevation = 10.dp,
            modifier = Modifier.offset(x = cardWidth * 0.115f, y = cardHeight * 0.20f),
        )

        HotPickCircle(
            visual = primary,
            size = primarySize,
            ringColor = Color.White.copy(alpha = 0.46f),
            elevation = 14.dp,
            modifier = Modifier.offset(x = primaryLeft, y = primaryTop),
        )

        // Optional second supporting portrait balances the lower-right of the composition.
        if (right != null) {
            HotPickCircle(
                visual = right,
                size = cardWidth * 0.23f,
                ringColor = palette.ring.copy(alpha = 0.55f),
                elevation = 10.dp,
                modifier = Modifier.offset(x = cardWidth * 0.72f, y = cardHeight * 0.43f),
            )
        }
    }
}

@Composable
private fun HotPickCircle(
    visual: HomeHotPickVisual,
    size: Dp,
    ringColor: Color,
    elevation: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // One fixed 512px decode per artwork URL is shared by the hero and supporting circles across
    // cards, so scrolling never re-decodes at a different size or flickers between requests.
    val request = remember(visual.artworkUrl) {
        ImageRequest.Builder(context)
            .data(visual.artworkUrl)
            .size(512)
            .build()
    }
    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation, CircleShape, clip = false)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.10f),
                    )
                )
            ),
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Hairline rim over the artwork keeps circular crops crisp on every background.
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.5.dp, ringColor, CircleShape)
        )
    }
}

/** Small Astel shooting-star mark, analogous to the service glyph on editorial covers. */
@Composable
private fun AstelBrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.20f)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.astel_splash_logo),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.96f)),
            modifier = Modifier.size(28.dp),
        )
    }
}
