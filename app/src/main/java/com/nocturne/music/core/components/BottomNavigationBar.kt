package com.nocturne.music.core.components

import com.nocturne.music.theme.NocturneThemeColors

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.music.core.components.editorial.EditorialColors
import com.nocturne.music.core.playback.PlaybackState
import com.nocturne.music.core.ui.frozenPlayerGlassSurface
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding
import dev.chrisbanes.haze.HazeState
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

data class BottomNavItem(
    val title: String,
    val icon: ImageVector,
    val route: String
)

/**
 * Shared geometry of the two-bar floating dock. The player morph overlay reads these same
 * values so the handoff between the docked mini-player capsule and the expanding player stays
 * pixel-aligned.
 */
internal object DockGeometry {
    /** Height shared by the floating mini-player bar and the floating navigation bar. */
    val BarHeight = 64.dp
    /** Visible gap between the mini-player (top) and the navigation bar (bottom). */
    val BarGap = 10.dp
    /** Outer margin between the floating bars and the screen edges / system navigation area. */
    val HorizontalMargin = 12.dp
    val BottomMargin = 10.dp
    /** Independent corner radius of the navigation bar (the mini-player is a full capsule). */
    val NavCornerRadius = 24.dp

    // Mini-player internals
    val ArtworkSize = 44.dp
    val ArtworkInset = 10.dp
    val TitleGap = 10.dp
    val ControlsEndPadding = 6.dp
    val ControlButtonSize = 44.dp
    val TitleEndPadding = 6.dp

    /** Horizontal start of the title/artist block measured from the bar's left edge. */
    val TitleStartFromLeft = ArtworkInset + ArtworkSize + TitleGap
    /** Vertical center of the title line measured from the bar's top edge. */
    val TitleCenterY = 24.dp
    /** Control centers measured from the bar's right edge. */
    val PlayCenterFromRight = ControlsEndPadding + ControlButtonSize + ControlButtonSize / 2
    val NextCenterFromRight = ControlsEndPadding + ControlButtonSize / 2
    val PrevCenterFromRight = ControlsEndPadding + ControlButtonSize * 2 + ControlButtonSize / 2

    /** Fixed horizontal space taken by artwork + gaps + controls inside the mini-player. */
    val MiniPlayerFixedWidth = ArtworkInset + ArtworkSize + TitleGap + TitleEndPadding +
        ControlsEndPadding + ControlButtonSize * 3
}

/** Fully rounded capsule for the mini-player; the morph overlay starts from `height / 2`. */
private val MiniPlayerShape = RoundedCornerShape(DockGeometry.BarHeight / 2)
/** Independent rounded-rectangle treatment for the navigation bar. */
private val NavBarShape = RoundedCornerShape(DockGeometry.NavCornerRadius)

/**
 * Bottom dock rebuilt as two visually independent floating components stacked vertically:
 *
 *  1. **Mini-player (top)** – a full-width capsule with circular album artwork on the left,
 *     title + artist in the middle and previous / play-pause / next controls on the right.
 *     Tapping anywhere on the bar opens the full Now Playing screen; dragging it up starts the
 *     existing continuous player morph. The whole bar reports its bounds so the morph overlay
 *     starts from the exact capsule geometry.
 *  2. **Navigation bar (bottom)** – a separate rounded bar with icon + label destinations and the
 *     existing liquid selection pill / drag-to-switch gesture. It is shown on primary tab routes
 *     only; secondary screens keep just the mini-player above the system navigation area.
 *
 * Both bars are fixed above the Android system navigation bar ([navigationBarsPadding]) and are
 * deliberately independent: separate backgrounds, shapes, heights and a visible gap between them.
 */
@Composable
fun BottomNavigationBar(
    items: List<BottomNavItem>,
    currentRoute: String,
    isHistoryDrawerOpen: Boolean,
    playbackStateProvider: () -> PlaybackState,
    hasTrack: Boolean,
    isLoadingTrack: Boolean,
    hazeState: HazeState,
    onCloseDrawer: () -> Unit,
    onItemClick: (String) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpandPlayer: () -> Unit,
    onStartDragPlayer: ((initialDeltaY: Float) -> Unit)? = null,
    onDragPlayer: ((Float) -> Unit)? = null,
    onReleaseDragPlayer: ((Float) -> Unit)? = null,
    isArtworkTransitioning: Boolean = false,
    onArtworkBoundsChanged: ((Rect) -> Unit)? = null,
    onPlayerContainerBoundsChanged: ((Rect) -> Unit)? = null,
    isMorphOverlayActiveProvider: () -> Boolean = { false },
    expansionProgressProvider: () -> Float = { 0f },
    artworkAlphaProvider: (() -> Float)? = null,
    modifier: Modifier = Modifier
) {
    val isLandscape = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val isSecondaryScreen = (currentRoute.startsWith("category/") ||
        currentRoute == "liked_songs" ||
        currentRoute == "history" ||
        currentRoute.startsWith("library/") ||
        currentRoute.startsWith("playlist/") ||
        currentRoute.startsWith("album/") ||
        currentRoute.startsWith("artist/") ||
        currentRoute.startsWith("remote_playlist/")) && hasTrack

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .landscapeSafeHorizontalPadding()
            .padding(horizontal = DockGeometry.HorizontalMargin, vertical = 0.dp)
            .padding(bottom = DockGeometry.BottomMargin),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = !isHistoryDrawerOpen,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(250)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut(tween(200)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = if (isLandscape) Modifier.widthIn(max = 580.dp).fillMaxWidth() else Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ── 1. Mini-player (top, independent floating capsule) ──────────────
                AnimatedVisibility(
                    visible = hasTrack,
                    enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 3 },
                    exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 3 },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MiniPlayerBar(
                            playbackStateProvider = playbackStateProvider,
                            isLoadingTrack = isLoadingTrack,
                            hazeState = hazeState,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onExpandPlayer = onExpandPlayer,
                            onStartDrag = onStartDragPlayer,
                            onDrag = onDragPlayer,
                            onReleaseDrag = onReleaseDragPlayer,
                            isArtworkTransitioning = isArtworkTransitioning,
                            onArtworkBoundsChanged = onArtworkBoundsChanged,
                            onPlayerContainerBoundsChanged = onPlayerContainerBoundsChanged,
                            isMorphOverlayActiveProvider = isMorphOverlayActiveProvider,
                            isInteractionEnabledProvider = {
                                !isMorphOverlayActiveProvider() && expansionProgressProvider() < 0.02f
                            },
                            artworkAlphaProvider = artworkAlphaProvider
                        )
                        // Visible gap only between the two stacked bars.
                        if (!isSecondaryScreen) {
                            Spacer(modifier = Modifier.height(DockGeometry.BarGap))
                        }
                    }
                }

                // ── 2. Bottom navigation (below, independent rounded bar) ───────────
                if (!isSecondaryScreen) {
                    BottomNavBar(
                        items = items,
                        currentRoute = currentRoute,
                        hazeState = hazeState,
                        isMorphOverlayActiveProvider = isMorphOverlayActiveProvider,
                        expansionProgressProvider = expansionProgressProvider,
                        onItemClick = onItemClick
                    )
                }
            }
        }
    }
}

/**
 * Floating mini-player capsule. Its height and capsule shape are the exact start geometry of the
 * player morph, so the overlay handoff is pixel-aligned.
 */
@Composable
private fun MiniPlayerBar(
    playbackStateProvider: () -> PlaybackState,
    isLoadingTrack: Boolean,
    hazeState: HazeState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpandPlayer: () -> Unit,
    onStartDrag: ((Float) -> Unit)?,
    onDrag: ((Float) -> Unit)?,
    onReleaseDrag: ((Float) -> Unit)?,
    isArtworkTransitioning: Boolean,
    onArtworkBoundsChanged: ((Rect) -> Unit)?,
    onPlayerContainerBoundsChanged: ((Rect) -> Unit)?,
    isMorphOverlayActiveProvider: () -> Boolean,
    isInteractionEnabledProvider: () -> Boolean,
    artworkAlphaProvider: (() -> Float)?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(DockGeometry.BarHeight)
            .onGloballyPositioned { coords ->
                onPlayerContainerBoundsChanged?.invoke(coords.boundsInRoot())
            }
            .drawWithContent {
                // The morph overlay takes over drawing the capsule while the player is expanding.
                if (!isMorphOverlayActiveProvider()) drawContent()
            }
            .then(
                if (isMorphOverlayActiveProvider()) {
                    // Frozen glass fallback avoids Haze flicker while the overlay animates.
                    Modifier
                        .clip(MiniPlayerShape)
                        .frozenPlayerGlassSurface(strength = { 1f }, imageOpacity = 0.48f)
                        .border(0.75.dp, Color.White.copy(alpha = 0.15f), MiniPlayerShape)
                } else {
                    Modifier.nocturneMinimalGlassEffect(hazeState, MiniPlayerShape)
                }
            )
    ) {
        MiniPlayerContent(
            playbackStateProvider = playbackStateProvider,
            isLoading = isLoadingTrack,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onExpand = onExpandPlayer,
            onStartDrag = onStartDrag,
            onDrag = onDrag,
            onReleaseDrag = onReleaseDrag,
            isArtworkTransitioning = isArtworkTransitioning,
            onArtworkBoundsChanged = onArtworkBoundsChanged,
            isInteractionEnabledProvider = isInteractionEnabledProvider,
            artworkAlphaProvider = artworkAlphaProvider
        )
    }
}

/**
 * Navigation bar with icon + label destinations and the existing liquid selection pill.
 * Slides away while the full player morph takes over the screen.
 */
@Composable
private fun BottomNavBar(
    items: List<BottomNavItem>,
    currentRoute: String,
    hazeState: HazeState,
    isMorphOverlayActiveProvider: () -> Boolean,
    expansionProgressProvider: () -> Float,
    onItemClick: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(DockGeometry.BarHeight)
            .graphicsLayer {
                // Slide the navigation bar below the viewport early in the player expansion.
                val p = expansionProgressProvider()
                val slideOut = FastOutSlowInEasing.transform((p / 0.26f).coerceIn(0f, 1f))
                translationY = 96.dp.toPx() * slideOut
            }
            .drawWithContent {
                if (expansionProgressProvider() < 0.26f) drawContent()
            }
            .then(
                if (isMorphOverlayActiveProvider()) {
                    Modifier
                        .clip(NavBarShape)
                        .frozenPlayerGlassSurface(strength = { 1f }, imageOpacity = 0.48f)
                        .border(0.75.dp, Color.White.copy(alpha = 0.15f), NavBarShape)
                } else {
                    Modifier.nocturneMinimalGlassEffect(hazeState, NavBarShape)
                }
            )
    ) {
        BottomNavItems(
            items = items,
            currentRoute = currentRoute,
            interactionEnabledProvider = {
                !isMorphOverlayActiveProvider() && expansionProgressProvider() < 0.05f
            },
            onItemClick = onItemClick
        )
    }
}

@Composable
private fun BottomNavItems(
    items: List<BottomNavItem>,
    currentRoute: String,
    interactionEnabledProvider: () -> Boolean = { true },
    onItemClick: (String) -> Unit
) {
    val effectiveRoute = when {
        currentRoute.startsWith("category/") -> "browse"
        currentRoute == "liked_songs" -> "library"
        currentRoute.startsWith("playlist/") -> "library"
        currentRoute.startsWith("library/") -> "library"
        else -> currentRoute
    }
    val selectedIndex = items.indexOfFirst { it.route == effectiveRoute }.coerceAtLeast(0)
    val navAccent = Color(0xFFFA2D48)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val motion = remember { LiquidPillMotion(coroutineScope, selectedIndex) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex) {
        if (!isDragging && motion.index != selectedIndex) {
            motion.animateTo(selectedIndex)
        }
    }

    val itemCount = items.size.coerceAtLeast(1)
    val currentOnItemClick by rememberUpdatedState(onItemClick)
    val currentInteractionEnabled by rememberUpdatedState(interactionEnabledProvider)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 5.dp, vertical = 5.dp)
            .pointerInput(itemCount, selectedIndex) {
                val totalWidthPx = size.width.toFloat()
                val tabWidthPx = (totalWidthPx / itemCount).coerceAtLeast(1f)
                motion.stepDp = with(density) { tabWidthPx.toDp().value }
                val velocityTracker = VelocityTracker()
                val touchSlop = viewConfiguration.touchSlop
                val maxIndex = (itemCount - 1).toFloat()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentInteractionEnabled()) return@awaitEachGesture
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    val downX = down.position.x
                    val startIndex = motion.position
                    var hasDragged = false
                    var lastHapticIndex = startIndex.roundToInt().coerceIn(0, itemCount - 1)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (!change.pressed) {
                                if (!hasDragged) {
                                    val tapIndex = ((change.position.x / tabWidthPx).toInt()).coerceIn(0, itemCount - 1)
                                    if (tapIndex != selectedIndex) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnItemClick(items[tapIndex].route)
                                    }
                                    motion.animateTo(tapIndex)
                                } else {
                                    isDragging = false
                                    val velocityX = velocityTracker.calculateVelocity().x
                                    val curPos = motion.position
                                    val targetIndex = when {
                                        velocityX > 600f -> (curPos.toInt() + 1).coerceIn(0, itemCount - 1)
                                        velocityX < -600f -> curPos.toInt().coerceIn(0, itemCount - 1)
                                        else -> curPos.roundToInt().coerceIn(0, itemCount - 1)
                                    }

                                    if (targetIndex != selectedIndex) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnItemClick(items[targetIndex].route)
                                    }
                                    motion.release(targetIndex, initialVelocityTabsPerSec = velocityX / tabWidthPx)
                                }
                                break
                            } else {
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val totalDeltaX = change.position.x - downX

                                if (!hasDragged) {
                                    if (totalDeltaX.absoluteValue > touchSlop) {
                                        hasDragged = true
                                        isDragging = true
                                        motion.startDrag()
                                        change.consume()
                                    }
                                } else {
                                    change.consume()
                                    val deltaIndex = totalDeltaX / tabWidthPx
                                    val rawIndex = startIndex + deltaIndex
                                    val clampedIndex = when {
                                        rawIndex < 0f -> (rawIndex * 0.25f).coerceAtLeast(-0.35f)
                                        rawIndex > maxIndex -> maxIndex + ((rawIndex - maxIndex) * 0.25f).coerceAtMost(0.35f)
                                        else -> rawIndex
                                    }
                                    motion.dragTo(clampedIndex)

                                    val currentTabZone = clampedIndex.roundToInt().coerceIn(0, itemCount - 1)
                                    if (currentTabZone != lastHapticIndex) {
                                        lastHapticIndex = currentTabZone
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        }
                    } finally {
                        if (isDragging) {
                            isDragging = false
                            val curPos = motion.position
                            val targetIndex = curPos.roundToInt().coerceIn(0, itemCount - 1)
                            if (targetIndex != selectedIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnItemClick(items[targetIndex].route)
                            }
                            motion.release(targetIndex)
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        LiquidSelectionPill(
            motion = motion,
            itemCount = itemCount
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = if (index == selectedIndex) navAccent else EditorialColors.textPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                // Reading motion.position inside the layer block keeps the liquid
                                // drag animation free of recompositions.
                                val dist = Math.abs(motion.position - index)
                                val progress = (1f - dist).coerceIn(0f, 1f)
                                alpha = 0.58f + 0.42f * progress
                                val scale = 1f + 0.08f * progress
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (index == selectedIndex) navAccent else EditorialColors.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer {
                            val dist = Math.abs(motion.position - index)
                            val progress = (1f - dist).coerceIn(0f, 1f)
                            alpha = 0.6f + 0.4f * progress
                        }
                    )
                }
            }
        }
    }
}

internal const val MINI_PLAYER_RING_STEPS = 240

internal fun quantizeMiniPlayerRingStep(
    positionMs: Long,
    durationMs: Long,
    steps: Int = MINI_PLAYER_RING_STEPS
): Int {
    if (durationMs <= 0L || positionMs <= 0L || steps <= 0) return 0
    return ((positionMs.coerceAtMost(durationMs) * steps) / durationMs).toInt().coerceIn(0, steps)
}

/**
 * Mini-player content: circular artwork (left), title + artist (flexible middle, ellipsized so
 * they can never collide with the controls) and previous / play-pause / next controls (right).
 * The whole bar is tappable to open the full player and draggable upwards for the morph gesture.
 */
@Composable
private fun MiniPlayerContent(
    playbackStateProvider: () -> PlaybackState,
    isLoading: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    onStartDrag: ((Float) -> Unit)? = null,
    onDrag: ((Float) -> Unit)? = null,
    onReleaseDrag: ((Float) -> Unit)? = null,
    isArtworkTransitioning: Boolean = false,
    onArtworkBoundsChanged: ((Rect) -> Unit)? = null,
    isInteractionEnabledProvider: () -> Boolean = { true },
    artworkAlphaProvider: (() -> Float)? = null
) {
    val playbackState = playbackStateProvider()
    val nowPlaying = playbackState.nowPlaying
    val artworkUri = nowPlaying.artworkUri
    val title = nowPlaying.title ?: "Now Playing"
    val artist = nowPlaying.artist?.takeIf { it.isNotBlank() } ?: "Unknown artist"
    val currentOnExpand by rememberUpdatedState(onExpand)
    val currentOnStartDrag by rememberUpdatedState(onStartDrag)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnReleaseDrag by rememberUpdatedState(onReleaseDrag)
    val currentInteractionEnabled by rememberUpdatedState(isInteractionEnabledProvider)
    val primaryContent = EditorialColors.textPrimary
    val secondaryContent = EditorialColors.textSecondary

    Row(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentInteractionEnabled()) return@awaitEachGesture
                    var isDragging = false
                    val velocityTracker = VelocityTracker()
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    val touchSlop = viewConfiguration.touchSlop
                    var dragOriginY = down.position.y

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break

                            if (!change.pressed) {
                                if (isDragging) {
                                    isDragging = false
                                    val velocity = velocityTracker.calculateVelocity().y
                                    currentOnReleaseDrag?.invoke(velocity)
                                } else if (!change.isConsumed) {
                                    // Tapping the bar (outside the control buttons) opens Now Playing.
                                    currentOnExpand()
                                }
                                break
                            }

                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val rawDeltaY = change.position.y - down.position.y

                            if (!isDragging) {
                                if (rawDeltaY < -touchSlop) {
                                    isDragging = true
                                    dragOriginY = change.position.y
                                    change.consume()
                                    currentOnStartDrag?.invoke(0f)
                                }
                            } else {
                                change.consume()
                                currentOnDrag?.invoke(change.position.y - dragOriginY)
                            }
                        }
                    } finally {
                        if (isDragging) {
                            isDragging = false
                            val velocity = velocityTracker.calculateVelocity().y
                            currentOnReleaseDrag?.invoke(velocity)
                        }
                    }
                }
            }
            .semantics {
                role = Role.Button
                onClick(label = "Open Now Playing") {
                    currentOnExpand()
                    true
                }
            }
            .padding(start = DockGeometry.ArtworkInset, end = DockGeometry.ControlsEndPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Album artwork (left)
        Box(
            modifier = Modifier
                .size(DockGeometry.ArtworkSize)
                .onGloballyPositioned { coords ->
                    if (!isArtworkTransitioning) {
                        onArtworkBoundsChanged?.invoke(coords.boundsInRoot())
                    }
                }
                .graphicsLayer {
                    alpha = artworkAlphaProvider?.invoke() ?: if (isArtworkTransitioning) 0f else 1f
                }
                .clip(CircleShape)
                .background(EditorialColors.artworkPlaceholder),
            contentAlignment = Alignment.Center
        ) {
            ProgressiveArtworkCard(
                artworkUri = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                shape = CircleShape,
                targetPx = 512,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            if (isLoading) {
                CircularProgressIndicator(color = primaryContent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
        }

        // Title + artist (flexible middle, ellipsized against the controls)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = DockGeometry.TitleGap, end = DockGeometry.TitleEndPadding)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 17.sp
                ),
                color = primaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 15.sp
                ),
                color = secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Playback controls (right): previous / play-pause / next
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            NocturneSkipButton(
                isNext = false,
                onClick = onPrevious,
                iconSize = 26.dp,
                tint = primaryContent,
                modifier = Modifier.size(DockGeometry.ControlButtonSize)
            )
            PlayPauseButton(
                isPlaying = playbackState.isPlaying,
                isBuffering = playbackState.isBuffering,
                iconSize = 26.dp,
                tint = EditorialColors.canvas,
                circleBackgroundColor = primaryContent,
                pressable = true,
                onClick = onPlayPause,
                modifier = Modifier.size(DockGeometry.ControlButtonSize)
            )
            NocturneSkipButton(
                isNext = true,
                onClick = onNext,
                iconSize = 26.dp,
                tint = primaryContent,
                modifier = Modifier.size(DockGeometry.ControlButtonSize)
            )
        }
    }
}
