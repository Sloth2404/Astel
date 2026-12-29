package com.nocturne.music.core.components.editorial

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nocturne.music.core.components.TrackActionRow
import com.nocturne.music.core.music.SearchResult
import com.nocturne.music.core.utils.ArtworkUtils
import com.nocturne.music.theme.NocturneSansFontFamily
import com.nocturne.music.theme.NocturneThemeColors

/**
 * Nocturne Editorial visual language.
 *
 * One place for the artwork-first spacing, type and colour decisions used by the primary
 * Listen Now / New / Radio / Library / Search surfaces. Everything here is built from
 * semantic theme tokens so it follows the active AMOLED or Original theme.
 */
object EditorialColors {
    private val paper: Boolean get() = NocturneThemeColors.isPaper

    val canvas: Color get() = if (paper) Color(0xFFF2F2F7) else NocturneThemeColors.canvas
    val surface: Color get() = if (paper) Color(0xFFFFFFFF) else NocturneThemeColors.surface
    val surfaceLow: Color get() = if (paper) Color(0xFFFFFFFF) else NocturneThemeColors.surfaceLow
    val surfaceElevated: Color get() = if (paper) Color(0xFFFFFFFF) else NocturneThemeColors.surfaceElevated
    val field: Color get() = if (paper) Color(0xFFE8E8ED) else Color(0xFF1C1C1E)
    val fieldFocused: Color get() = if (paper) Color(0xFFFFFFFF) else Color(0xFF242426)
    val menuSurface: Color get() = if (paper) Color(0xFFFFFFFF) else Color(0xFF1C1C1E)
    val artworkPlaceholder: Color get() = if (paper) Color(0xFFE2E2E8) else NocturneThemeColors.surface
    val skeleton: Color get() = if (paper) Color(0xFFE2E2E8) else NocturneThemeColors.surface
    val hairline: Color get() = if (paper) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.09f)
    val hairlineStrong: Color get() = if (paper) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.15f)
    val fill: Color get() = if (paper) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f)
    val fillStrong: Color get() = if (paper) Color.Black.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.13f)
    val textPrimary: Color get() = if (paper) Color(0xFF0B0B0F) else Color.White
    val textSecondary: Color get() = if (paper) Color(0xFF58585F) else Color.White.copy(alpha = 0.66f)
    val textTertiary: Color get() = if (paper) Color(0xFF85858D) else Color.White.copy(alpha = 0.44f)
    /** Content color placed on top of a [fill] / [textPrimary] selected pill. */
    val onPrimary: Color get() = if (paper) Color.White else Color.Black
    val accent: Color get() = Color(0xFFFA2D48)
    val onAccent: Color get() = Color.White
    val playing: Color get() = Color(0xFFFA2D48)
}

object EditorialType {
    val pageTitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
        color = EditorialColors.textPrimary,
    )

    val largeTitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = EditorialColors.textPrimary,
    )

    val sectionTitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.35).sp,
        color = EditorialColors.textPrimary,
    )

    val cardTitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp,
        color = EditorialColors.textPrimary,
    )

    val cardSubtitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        color = EditorialColors.textSecondary,
    )

    val trackTitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp,
        color = EditorialColors.textPrimary,
    )

    val trackSubtitle: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = EditorialColors.textSecondary,
    )

    val caption: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        color = EditorialColors.textSecondary,
    )

    val eyebrow: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
        color = EditorialColors.textSecondary,
    )

    val tab: TextStyle
        get() = TextStyle(
        fontFamily = NocturneSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = EditorialColors.accent,
    )
}

object EditorialDimens {
    val pageHorizontal = 20.dp
    val sectionGap = 28.dp
    val shelfGap = 14.dp
    val cardWidth = 152.dp
    val cardArt = 152.dp
    val heroHeight = 212.dp
    val rowArt = 48.dp
    val coverCorner = 8.dp
    val dockSafeBottom = 184.dp
}

val EditorialArtShape = RoundedCornerShape(EditorialDimens.coverCorner)

/** Normalizes a catalog artwork URL for Coil; blank or missing URLs keep the neutral placeholder. */
fun editorialArtworkUrl(url: String?): String = url?.trim().orEmpty()

/** Square artwork with a neutral placeholder, stable crop and a short image crossfade. */
@Composable
fun EditorialArtwork(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = EditorialArtShape,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIcon: ImageVector = Icons.Rounded.MusicNote,
    placeholderTint: Color = EditorialColors.textTertiary,
    showHairline: Boolean = true,
) {
    val context = LocalContext.current
    val request = remember(model) {
        if (model == null || (model is String && model.isBlank())) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(model)
                .crossfade(180)
                .build()
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(EditorialColors.artworkPlaceholder)
            .then(if (showHairline) Modifier.border(0.5.dp, EditorialColors.hairline, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = placeholderIcon,
            contentDescription = null,
            tint = placeholderTint,
            modifier = Modifier.size(26.dp),
        )
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun EditorialIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 21.dp,
    background: Color = EditorialColors.fill,
    tint: Color = EditorialColors.textPrimary,
    bordered: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .then(if (bordered) Modifier.border(0.75.dp, EditorialColors.hairlineStrong, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun EditorialPlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 24.dp,
    contentDescription: String = "Play",
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(EditorialColors.accent)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = contentDescription,
            tint = EditorialColors.onAccent,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialDimens.pageHorizontal),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = EditorialType.sectionTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = EditorialType.cardSubtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = EditorialType.caption.copy(
                    color = EditorialColors.accent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * Standard square editorial card used by horizontal shelves and grids.
 */
@Composable
fun EditorialArtworkCard(
    title: String,
    subtitle: String,
    artworkModel: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    roundArtwork: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    showPlayBadge: Boolean = false,
    onPlayClick: (() -> Unit)? = null,
    titleMaxLines: Int = 2,
) {
    val shape = if (roundArtwork) CircleShape else EditorialArtShape
    Column(
        modifier = modifier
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
            )
            .padding(bottom = 2.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            EditorialArtwork(
                model = artworkModel,
                contentDescription = title,
                shape = shape,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatioSquare(),
            )
            if (showPlayBadge && onPlayClick != null) {
                EditorialPlayButton(
                    onClick = onPlayClick,
                    size = 34.dp,
                    iconSize = 20.dp,
                    contentDescription = "Play $title",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = EditorialType.cardTitle,
            maxLines = titleMaxLines,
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
    }
}

/** Keeps artwork square in any width-constrained grid cell. */
fun Modifier.aspectRatioSquare(): Modifier = this.aspectRatio(1f)

/**
 * Wide editorial feature card with artwork filling the surface, bottom scrim and play action.
 */
@Composable
fun EditorialHeroCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    artworkModel: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlayClick: (() -> Unit)? = null,
    roundArtwork: Boolean = false,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(EditorialColors.artworkPlaceholder)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        EditorialArtwork(
            model = artworkModel,
            contentDescription = title,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
            placeholderTint = Color.White.copy(alpha = 0.20f),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.10f),
                        0.42f to Color.Black.copy(alpha = 0.04f),
                        0.72f to Color.Black.copy(alpha = 0.62f),
                        1.0f to Color.Black.copy(alpha = 0.88f),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
        ) {
            Text(
                text = eyebrow.uppercase(),
                style = EditorialType.eyebrow.copy(color = Color.White.copy(alpha = 0.78f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = EditorialType.largeTitle.copy(color = Color.White, fontSize = 23.sp, lineHeight = 27.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = if (onPlayClick != null) 54.dp else 0.dp),
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = EditorialType.cardSubtitle.copy(color = Color.White.copy(alpha = 0.74f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = if (onPlayClick != null) 54.dp else 0.dp),
                )
            }
        }
        if (onPlayClick != null) {
            EditorialPlayButton(
                onClick = onPlayClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                contentDescription = "Play $title",
            )
        }
    }
}

@Composable
fun EditorialSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    val transition = rememberInfiniteTransition(label = "editorial_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "editorial_skeleton_alpha",
    )
    Box(
        modifier = modifier
            .alpha(alpha)
            .clip(shape)
            .background(EditorialColors.skeleton),
    )
}

@Composable
fun EditorialEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(EditorialColors.fill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = EditorialColors.textSecondary,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = EditorialType.sectionTitle.copy(fontSize = 20.sp, lineHeight = 25.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = EditorialType.trackSubtitle,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = actionLabel,
                style = EditorialType.cardTitle.copy(color = EditorialColors.accent, fontSize = 15.sp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.75.dp, EditorialColors.accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }
    }
}

/** Compact two-line track row with artwork, playing state and the shared overflow menu. */
@Composable
fun EditorialTrackRow(
    track: SearchResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    isLoading: Boolean = false,
    showArtwork: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    menuContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = EditorialDimens.pageHorizontal, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArtwork) {
            EditorialArtwork(
                model = editorialArtworkUrl(track.thumbnailUrl),
                contentDescription = track.title,
                modifier = Modifier.size(EditorialDimens.rowArt),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = EditorialType.trackTitle.copy(
                    color = if (isPlaying) EditorialColors.accent else EditorialColors.textPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = buildString {
                    append(track.uploader.ifBlank { "Unknown artist" })
                    if (track.durationSeconds > 0) {
                        append(" · ")
                        append(formatEditorialDuration(track.durationSeconds))
                    }
                },
                style = EditorialType.trackSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isLoading) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(18.dp),
                color = EditorialColors.accent,
                strokeWidth = 2.dp,
            )
        } else if (isPlaying) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Now playing",
                tint = EditorialColors.accent,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(20.dp),
            )
        }
        if (trailing != null) {
            trailing()
        } else {
            Box(modifier = Modifier.padding(start = 2.dp)) {
                TrackActionRow(
                    track = track,
                    iconSize = 18.dp,
                    showLikeButton = false,
                )
            }
        }
    }
}

@Composable
fun EditorialDivider(modifier: Modifier = Modifier, startInset: Dp = EditorialDimens.pageHorizontal) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(0.5.dp)
            .background(EditorialColors.hairline),
    )
}

fun formatEditorialDuration(totalSeconds: Int): String {
    if (totalSeconds <= 0) return ""
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes >= 60) {
        val hours = minutes / 60
        val rem = minutes % 60
        "%d:%02d:%02d".format(hours, rem, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

@Composable
fun EditorialScrim(modifier: Modifier = Modifier, alpha: Float = 0.86f) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = alpha),
                0.65f to Color.Black.copy(alpha = alpha * 0.72f),
                1f to Color.Transparent,
            )
        )
    )
}
