package com.nocturne.music.features.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/** Rounded corner radius shared by every Hot Picks cover. */
internal val HomeHotPickShape = RoundedCornerShape(24.dp)

/** Height-to-width ratio of a Hot Picks editorial card; slightly taller than square. */
private const val HOME_HOT_PICK_ASPECT = 1.06f

/**
 * Muted flat backdrops for the featured-artist cover (artwork trio). The anchor artist's id picks
 * one stable tone so a given artist always gets the same cover, while different artists vary.
 */
private val ArtistCoverBackdrops = listOf(
    Color(0xFF8E3F53), // muted berry
    Color(0xFF5B6178), // slate blue
    Color(0xFF6B4A64), // dusty plum
    Color(0xFF5E6857), // moss
    Color(0xFF7B4038), // clay
    Color(0xFF465F72), // steel teal
)

/**
 * Hot Picks for You: four genuinely different editorial cover archetypes, one per
 * [HomeHotPickKind] - not the same template recoloured:
 *
 *  - **Featured artist / Similar artists:** flat muted backdrop with a large hero artist disc and
 *    two smaller supporting discs arranged diagonally, like Apple Music's artist covers.
 *  - **Discovery:** hard-edged diagonal colour-block geometry (purple/blue), no artwork, no glow.
 *  - **Rotation:** soft blurred warm gradient with oversized centred "IN ROTATION" display type.
 *  - **Fresh Finds:** vivid solid green with a large outlined lightning-bolt motif and a third
 *    descriptive line of copy.
 *
 * All variants share the same card dimensions, scroll physics, bottom-left text anchor, small
 * Astel wordmark and real queued tracks; each body is composed independently.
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
                ) { _, card ->
                    val isActive = isPlaying &&
                        activeTrackId != null &&
                        card.tracks.any { it.videoId == activeTrackId }
                    HomeHotPickCardView(
                        card = card,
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
    cardWidth: Dp,
    cardHeight: Dp,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(HomeHotPickShape)
            .background(card.kind.coverFallbackColor())
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Play ${card.title}",
                onLongClickLabel = "More options",
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics(mergeDescendants = true) {},
    ) {
        when (card.kind) {
            HomeHotPickKind.SIMILAR_ARTISTS -> ArtistCirclesCover(card, cardWidth, cardHeight)
            HomeHotPickKind.DISCOVERY -> DiscoveryBlocksCover(card, cardWidth, cardHeight)
            HomeHotPickKind.ROTATION -> RotationWordmarkCover(card, cardWidth, cardHeight)
            HomeHotPickKind.FRESH_FINDS -> FreshFindsBoltCover(card, cardWidth, cardHeight)
        }

        if (isActive) {
            PlayingBadge(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 14.dp, top = 14.dp)
            )
        }

        AstelServiceMark(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 13.dp, end = 14.dp)
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.dp, Color.White.copy(alpha = 0.10f), HomeHotPickShape)
        )
    }
}

private fun HomeHotPickKind.coverFallbackColor(): Color = when (this) {
    HomeHotPickKind.SIMILAR_ARTISTS -> Color(0xFF8E3F53)
    HomeHotPickKind.DISCOVERY -> Color(0xFF4D30C4)
    HomeHotPickKind.ROTATION -> Color(0xFFF25C78)
    HomeHotPickKind.FRESH_FINDS -> Color(0xFF00A651)
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// 1. Featured artist — flat muted backdrop + hero disc + two supporting discs
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun ArtistCirclesCover(
    card: HomeHotPickCard,
    cardWidth: Dp,
    cardHeight: Dp,
) {
    val backdrop = remember(card.id) {
        val index = (card.id.hashCode() and Int.MAX_VALUE) % ArtistCoverBackdrops.size
        ArtistCoverBackdrops[index]
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdrop)
    ) {
        val primary = card.visuals.getOrNull(0)
        val secondary = card.visuals.getOrNull(1)
        val tertiary = card.visuals.getOrNull(2)
        if (primary == null) {
            // No usable artwork: keep the solid artist cover clean; text and mark still identify it.
        } else if (secondary == null) {
            HotPickArtistDisc(
                visual = primary,
                size = cardWidth * 0.56f,
                modifier = Modifier.offset(x = cardWidth * 0.20f, y = cardHeight * 0.13f),
            )
        } else {
            // Large hero disc upper-left, medium disc lower-right, small disc lower-centre-left.
            // Draw the right-hand disc last so the overlapping trio reads clearly at small sizes.
            HotPickArtistDisc(
                visual = primary,
                size = cardWidth * 0.54f,
                modifier = Modifier.offset(x = cardWidth * 0.095f, y = cardHeight * 0.07f),
            )
            if (tertiary != null) {
                HotPickArtistDisc(
                    visual = tertiary,
                    size = cardWidth * 0.215f,
                    modifier = Modifier.offset(x = cardWidth * 0.285f, y = cardHeight * 0.445f),
                )
            }
            HotPickArtistDisc(
                visual = secondary,
                size = cardWidth * 0.30f,
                modifier = Modifier.offset(x = cardWidth * 0.62f, y = cardHeight * 0.31f),
            )
        }
        HotPickTextBlock(
            card = card,
            cardWidth = cardWidth,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun HotPickArtistDisc(
    visual: HomeHotPickVisual,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // A single fixed 512px decode per URL is shared across cards and circles by Coil's caches.
    val request = remember(visual.artworkUrl) {
        ImageRequest.Builder(context)
            .data(visual.artworkUrl)
            .size(512)
            .build()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// 2. Discovery — hard-edged diagonal colour blocks (no artwork, no rings, no glow)
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun DiscoveryBlocksCover(
    card: HomeHotPickCard,
    cardWidth: Dp,
    cardHeight: Dp,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Base violet field.
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF6C4BE8), Color(0xFF4323B5)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                )
            )
            // Hard-edged blue diagonal slab across the upper-right.
            val blueSlab = Path().apply {
                moveTo(w * 0.50f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.54f)
                lineTo(w * 0.16f, h * 0.54f)
                close()
            }
            drawPath(blueSlab, color = Color(0xFF3E78F2).copy(alpha = 0.94f))
            // Deeper indigo slab rising from the lower-left.
            val indigoSlab = Path().apply {
                moveTo(0f, h * 0.62f)
                lineTo(w * 0.66f, h * 0.62f)
                lineTo(w * 0.40f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(indigoSlab, color = Color(0xFF2A1378).copy(alpha = 0.78f))
            // Thin translucent diagonal stripe adds a crisp editorial accent without soft bloom.
            val accentStripe = Path().apply {
                moveTo(w * 0.78f, 0f)
                lineTo(w * 0.88f, 0f)
                lineTo(w * 0.50f, h)
                lineTo(w * 0.40f, h)
                close()
            }
            drawPath(accentStripe, color = Color.White.copy(alpha = 0.07f))
            // Subtle lower darkening so the bottom-left text stays crisp on every screen size.
            drawRect(
                brush = Brush.verticalGradient(
                    0.58f to Color.Transparent,
                    1.0f to Color(0xFF120A3E).copy(alpha = 0.36f),
                    startY = 0f,
                    endY = h,
                )
            )
        }
        HotPickTextBlock(
            card = card,
            cardWidth = cardWidth,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// 3. Rotation — soft diffuse warm gradient + oversized centred display typography
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun RotationWordmarkCover(
    card: HomeHotPickCard,
    cardWidth: Dp,
    cardHeight: Dp,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFF4F76), Color(0xFFFF7C6B), Color(0xFFFFB38E)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                )
            )
            // Large diffuse blobs create a soft out-of-focus backdrop (no hard edges, no rings).
            fun softBlob(cx: Float, cy: Float, radius: Float, color: Color, alpha: Float) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.45f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(cx, cy),
                )
            }
            softBlob(w * 0.20f, h * 0.16f, w * 0.72f, Color(0xFFFFE3EC), 0.55f)
            softBlob(w * 0.92f, h * 0.34f, w * 0.66f, Color(0xFFFF3D6E), 0.48f)
            softBlob(w * 0.52f, h * 0.86f, w * 0.78f, Color(0xFFFFC56B), 0.52f)
            softBlob(w * 0.06f, h * 0.58f, w * 0.52f, Color(0xFFFF9BC0), 0.40f)
            // Gentle lower vignette for title legibility on small screens.
            drawRect(
                brush = Brush.verticalGradient(
                    0.62f to Color.Transparent,
                    1.0f to Color(0xFF4A0F2E).copy(alpha = 0.24f),
                    startY = 0f,
                    endY = h,
                )
            )
        }

        val displaySp = (cardWidth.value * 0.165f).coerceIn(36f, 52f).sp
        val displayLine = (displaySp.value * 0.88f).sp
        Text(
            text = "IN\nROTATION",
            color = Color.White.copy(alpha = 0.94f),
            fontSize = displaySp,
            lineHeight = displayLine,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.2).sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.ui.text.TextStyle(
                shadow = Shadow(
                    color = Color(0xFF5A0F2B).copy(alpha = 0.18f),
                    offset = Offset(0f, 3f),
                    blurRadius = 16f,
                )
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = cardHeight * 0.135f, start = 12.dp, end = 12.dp)
        )

        HotPickTextBlock(
            card = card,
            cardWidth = cardWidth,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// 4. Fresh Finds — vivid solid colour + oversized outlined lightning motif + three-line copy
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun FreshFindsBoltCover(
    card: HomeHotPickCard,
    cardWidth: Dp,
    cardHeight: Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF00AE56), Color(0xFF009B49))
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val boltWidth = w * 0.56f
            val boltHeight = h * 0.45f
            val left = w * 0.21f
            val top = h * 0.065f
            fun boltPath(scale: Float, dx: Float, dy: Float): Path = Path().apply {
                moveTo(left + dx + boltWidth * scale * 0.62f, top + dy)
                lineTo(left + dx + boltWidth * scale * 0.18f, top + dy + boltHeight * scale * 0.55f)
                lineTo(left + dx + boltWidth * scale * 0.46f, top + dy + boltHeight * scale * 0.55f)
                lineTo(left + dx + boltWidth * scale * 0.28f, top + dy + boltHeight * scale)
                lineTo(left + dx + boltWidth * scale * 0.86f, top + dy + boltHeight * scale * 0.42f)
                lineTo(left + dx + boltWidth * scale * 0.56f, top + dy + boltHeight * scale * 0.42f)
                close()
            }
            val pale = Color(0xFFD9FF9E)
            val mainStroke = 3.2.dp.toPx()
            // Back bolt creates the layered double-lightning look of an energy cover.
            drawPath(
                path = boltPath(scale = 0.84f, dx = boltWidth * 0.16f, dy = -boltHeight * 0.07f),
                color = pale.copy(alpha = 0.55f),
                style = Stroke(width = mainStroke * 0.82f, join = StrokeJoin.Round)
            )
            drawPath(
                path = boltPath(scale = 1f, dx = 0f, dy = 0f),
                color = pale.copy(alpha = 0.94f),
                style = Stroke(width = mainStroke, join = StrokeJoin.Round)
            )
        }

        HotPickTextBlock(
            card = card,
            cardWidth = cardWidth,
            description = card.description,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────────────────────
// Shared editorial furniture (bottom-left copy block, Astel wordmark, Playing badge)
// ─────────────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun HotPickTextBlock(
    card: HomeHotPickCard,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val titleSize = if (cardWidth < 290.dp) 20.sp else 23.sp
    val titleLineHeight = if (cardWidth < 290.dp) 24.sp else 27.sp
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.26f),
        offset = Offset(0f, 1.5f),
        blurRadius = 7f,
    )
    Column(
        modifier = modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)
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
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = EditorialType.cardSubtitle.copy(
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    shadow = textShadow,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlayingBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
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

/** Small white Astel shooting-star wordmark at the top-right of every cover. */
@Composable
private fun AstelServiceMark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.astel_splash_logo),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.96f)),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(2.dp))
        Text(
            text = "Astel",
            color = Color.White.copy(alpha = 0.96f),
            fontSize = 14.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        )
    }
}
