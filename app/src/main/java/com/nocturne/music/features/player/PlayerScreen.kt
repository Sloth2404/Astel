@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.nocturne.music.features.player

import com.nocturne.music.core.artwork.AlbumArtworkRepository
import com.nocturne.music.core.artwork.ArtworkCrossfadeLayers
import com.nocturne.music.core.artwork.ArtworkFadeDirective
import com.nocturne.music.core.artwork.ArtworkKey
import com.nocturne.music.core.artwork.ArtworkRepository
import com.nocturne.music.core.artwork.ArtworkState
import com.nocturne.music.core.artwork.MotionAlbumArtwork
import com.nocturne.music.core.artwork.MotionAlbumArtworkCatalog
import com.nocturne.music.core.artwork.albumArtworkQueryFor
import com.nocturne.music.core.artwork.originalArtworkUriString
import com.nocturne.music.core.artwork.resolveArtworkCrossfade
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap

import com.nocturne.music.theme.NocturneThemeColors
import com.nocturne.music.features.artist.ArtistCanvasPlayer

import com.nocturne.music.core.ui.backdropSource
import com.nocturne.music.core.ui.detailBackdropPreview
import androidx.compose.material3.ripple
import com.nocturne.music.features.player.lyrics.dynamic.DynamicLyricsView as ModernDynamicLyricsView
import com.nocturne.music.features.player.lyrics.kinetic.KineticLyricsView
import com.nocturne.music.features.player.lyrics.kinetic.resolveKineticDiscGeometry
import com.nocturne.music.features.player.lyrics.timeline.TimelineLyricsView
import com.nocturne.music.core.data.local.LyricsStyleNormalizer
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode

import com.nocturne.music.features.player.lyrics.dynamic.DynamicLyricLine

import com.nocturne.music.features.player.lyrics.dynamic.toDynamicLyricLines

import com.nocturne.music.features.player.lyrics.dynamic.withInstrumentalGaps

import com.nocturne.music.features.player.lyrics.dynamic.activeLyricRows

import com.nocturne.music.ui.blur.BlurRadiusSpec

import com.nocturne.music.ui.blur.blur

import androidx.compose.ui.composed

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import com.nocturne.music.core.utils.landscapeSafeHorizontalPadding

import androidx.compose.ui.draw.clipToBounds

import com.nocturne.music.core.components.DockGeometry
import com.nocturne.music.core.components.LiquidAnchorEdge
import com.nocturne.music.core.components.rectInRoot
import com.nocturne.music.core.components.rememberMixPulse

import kotlinx.coroutines.delay

import kotlinx.coroutines.launch

import com.nocturne.music.core.playback.queueEntryId
import com.nocturne.music.core.playback.formatSleepTimerDuration
import com.nocturne.music.core.playback.formatSleepTimerRemaining
import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.runtime.withFrameMillis

import androidx.compose.foundation.layout.FlowRow

import androidx.compose.foundation.gestures.animateScrollBy

import androidx.compose.ui.text.font.FontFamily

import androidx.compose.foundation.Canvas

import androidx.compose.ui.graphics.Path

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.graphics.StrokeCap

import androidx.compose.ui.graphics.StrokeJoin

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.text.font.FontStyle

import kotlin.math.PI

import kotlin.math.sin

import kotlin.math.sqrt

import kotlin.math.abs
import kotlin.math.roundToInt



import com.nocturne.music.R
import com.nocturne.music.core.music.isVideo



import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DownloadDone

import androidx.compose.animation.Crossfade

import androidx.compose.animation.animateColorAsState

import androidx.compose.animation.core.InfiniteRepeatableSpec

import androidx.compose.animation.core.RepeatMode

import androidx.compose.animation.core.Spring

import androidx.compose.animation.core.animateFloat

import androidx.compose.animation.core.animateFloatAsState

import androidx.compose.animation.core.infiniteRepeatable

import androidx.compose.animation.core.rememberInfiniteTransition

import androidx.compose.animation.core.animateDpAsState

import androidx.compose.animation.core.animateDp

import androidx.compose.animation.core.spring

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween

import androidx.compose.animation.core.FastOutSlowInEasing

import androidx.compose.animation.core.LinearEasing

import androidx.compose.animation.core.CubicBezierEasing

import androidx.compose.animation.togetherWith

import androidx.compose.animation.animateContentSize

import androidx.compose.animation.slideInHorizontally

import androidx.compose.animation.slideOutHorizontally

import androidx.compose.animation.slideInVertically

import androidx.compose.animation.slideOutVertically

import androidx.compose.animation.AnimatedVisibility

import androidx.compose.animation.expandVertically

import androidx.compose.animation.shrinkVertically

import androidx.compose.animation.fadeIn

import androidx.compose.animation.fadeOut

import androidx.compose.animation.scaleIn

import androidx.compose.animation.scaleOut

import androidx.compose.foundation.background

import androidx.compose.foundation.basicMarquee

import androidx.compose.foundation.clickable

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.interaction.DragInteraction

import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.compose.runtime.derivedStateOf

import androidx.compose.runtime.mutableLongStateOf

import androidx.compose.ui.platform.LocalConfiguration

import androidx.compose.foundation.layout.Arrangement

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.border

import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.offset

import androidx.compose.foundation.layout.statusBarsPadding

import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.rounded.FileDownload

import androidx.compose.material.icons.rounded.ArrowDownward

import androidx.compose.material.icons.rounded.Favorite

import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10

import androidx.compose.material.icons.rounded.MusicNote

import androidx.compose.material.icons.rounded.Pause

import androidx.compose.material.icons.rounded.PlayArrow

import androidx.compose.material.icons.rounded.Repeat

import androidx.compose.material.icons.rounded.RepeatOne

import androidx.compose.material.icons.rounded.Shuffle

import androidx.compose.material.icons.rounded.Tune

import androidx.compose.material.icons.rounded.SkipNext

import androidx.compose.material.icons.rounded.SkipPrevious

import androidx.compose.material.icons.rounded.AutoAwesome

import androidx.compose.material.icons.automirrored.rounded.ArrowBack

import androidx.compose.material.icons.rounded.Add

import androidx.compose.material.icons.rounded.Menu

import androidx.compose.material.icons.rounded.DragHandle

import androidx.compose.material.icons.rounded.DeleteSweep

import androidx.compose.material.icons.rounded.KeyboardArrowUp


import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.gestures.awaitEachGesture

import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.foundation.gestures.detectVerticalDragGestures

import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.foundation.gestures.scrollBy

import androidx.compose.ui.hapticfeedback.HapticFeedbackType

import androidx.compose.ui.input.pointer.positionChange

import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.ui.platform.LocalHapticFeedback

import androidx.compose.ui.platform.LocalViewConfiguration

import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.boundsInRoot

import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.ui.layout.positionInRoot

import androidx.compose.ui.platform.LocalDensity

import androidx.compose.foundation.layout.WindowInsets

import androidx.compose.foundation.layout.asPaddingValues

import androidx.compose.foundation.layout.navigationBars

import androidx.compose.ui.geometry.Rect

import androidx.compose.ui.geometry.CornerRadius

import androidx.compose.ui.geometry.Size

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.SideEffect

import androidx.compose.runtime.withFrameNanos

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.input.pointer.PointerEventPass

import androidx.compose.ui.input.pointer.PointerId

import androidx.compose.ui.unit.IntOffset

import androidx.compose.material.icons.rounded.ChatBubbleOutline

import androidx.compose.material.icons.rounded.Bedtime

import androidx.compose.material.icons.rounded.Close

import androidx.compose.material.icons.rounded.MoreHoriz

import androidx.compose.material.icons.rounded.Translate

import androidx.compose.material3.Icon

import com.nocturne.music.core.components.PlayPauseButton

import com.nocturne.music.core.components.NocturneSkipButton

import com.nocturne.music.core.components.CrossfadingLyricsContainer

import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Slider

import androidx.compose.material3.SliderDefaults

import androidx.compose.material3.Text

import androidx.compose.material3.DropdownMenu

import androidx.compose.material3.DropdownMenuItem



import androidx.compose.animation.AnimatedContent

import androidx.compose.material.icons.rounded.ChevronRight

import androidx.compose.material3.OutlinedTextFieldDefaults

import androidx.compose.material3.OutlinedTextField

import androidx.compose.material3.Button

import androidx.compose.material3.ButtonDefaults



import androidx.compose.foundation.layout.PaddingValues

import androidx.compose.runtime.Composable

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.collectAsState
import com.nocturne.music.core.playback.NowPlayingState

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.runtime.getValue

import kotlinx.coroutines.flow.MutableStateFlow

import kotlinx.coroutines.flow.StateFlow

import kotlinx.coroutines.flow.asStateFlow

import kotlinx.coroutines.flow.stateIn

import androidx.compose.ui.Alignment

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.mutableFloatStateOf

import androidx.compose.runtime.key

import androidx.compose.runtime.remember

import androidx.compose.runtime.setValue

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import kotlinx.coroutines.flow.collect

import androidx.compose.ui.zIndex

import com.nocturne.music.core.ui.FrostedGlassBox

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.draw.alpha

import androidx.compose.ui.draw.clip

import androidx.compose.ui.draw.scale

import androidx.compose.ui.draw.shadow

import androidx.compose.ui.draw.blur

import androidx.compose.ui.draw.BlurredEdgeTreatment

import androidx.compose.ui.draw.drawBehind

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.layout.ContentScale

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextAlign

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.text.buildAnnotatedString

import androidx.compose.ui.text.withStyle

import androidx.compose.ui.text.SpanStyle

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp



import com.nocturne.music.core.ui.backdropEffect

import dev.chrisbanes.haze.HazeStyle

import dev.chrisbanes.haze.HazeTint

import dev.chrisbanes.haze.hazeChild



import dev.chrisbanes.haze.HazeInputScale

import com.nocturne.music.core.ui.optimizedHazeEffect



import com.nocturne.music.features.player.CanvasArtworkPlayer

import com.nocturne.music.features.player.CanvasContentMode

import coil.compose.AsyncImage

import com.nocturne.music.core.music.SearchResult

import com.nocturne.music.core.components.pressableScale

import com.nocturne.music.core.components.LikeButton

import com.nocturne.music.core.components.nocturneGlassEffect

import com.nocturne.music.core.components.lightNocturneGlassEffect

import com.nocturne.music.core.playback.PlaybackState

import androidx.compose.foundation.gestures.detectVerticalDragGestures

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.draw.drawWithContent

import com.nocturne.music.core.utils.animatedStatusBarsPadding

import com.nocturne.music.core.utils.CropLetterboxTransformation

import androidx.compose.ui.zIndex

import com.nocturne.music.core.ui.FrostedGlassBox

import com.nocturne.music.core.ui.LocalHazeState

import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.ui.graphics.CompositingStrategy

import androidx.compose.ui.graphics.BlendMode

import com.nocturne.music.core.components.ProgressiveArtworkCard

import com.nocturne.music.core.utils.ArtworkUtils

import androidx.compose.ui.platform.LocalContext



fun buildArtworkModel(context: android.content.Context, url: String?): Any? {

    if (url.isNullOrEmpty()) return null

    return coil.request.ImageRequest.Builder(context)

        .data(url)

        .crossfade(true)

        .transformations(CropLetterboxTransformation())

        .build()

}



fun buildBlurredBackgroundModel(context: android.content.Context, url: String?): Any? {

    if (url.isNullOrEmpty()) return null

    return coil.request.ImageRequest.Builder(context)

        .data(url)

        .size(128, 128)

        .crossfade(true)

        .build()

}



@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)



private val LocalCanvasLiveHazeTick = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.State<Int>?> { null }
internal val LocalPlayerMorphSettled = androidx.compose.runtime.compositionLocalOf<androidx.compose.runtime.State<Boolean>?> { null }

@OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)
fun Modifier.whiteGlassEffect(

    hazeState: dev.chrisbanes.haze.HazeState? = null,

    shape: androidx.compose.ui.graphics.Shape,

    blurRadius: androidx.compose.ui.unit.Dp = 20.dp

): Modifier = composed {

    val effectiveHazeState = hazeState ?: LocalHazeState.current
    val morphSettledState = LocalPlayerMorphSettled.current

    val style = remember(blurRadius) {

        HazeStyle(

            blurRadius = blurRadius,

            backgroundColor = Color.White.copy(alpha = 0.15f),

            tint = HazeTint(Color.White.copy(alpha = 0.1f)),

            noiseFactor = 0f,

            fallbackTint = HazeTint(Color.White.copy(alpha = 0.15f))

        )

    }

    if (effectiveHazeState != null) {

        this.clip(shape).backdropEffect(

            state = effectiveHazeState,

            style = style

        ) {
            val settled = morphSettledState?.value ?: true
            inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.5f)
            blurEnabled = settled
            canDrawArea = { settled }
        }

    } else {

        this.clip(shape).background(Color.White.copy(alpha = 0.15f), shape)

    }

}



private fun Modifier.playerActionFrost(hazeState: dev.chrisbanes.haze.HazeState): Modifier = composed {
    // While the full player is settled the two tiny header buttons use Haze's own small blur
    // region. The full-screen backdrop preview capture/readback is then not needed and is paused
    // in backdropSource below, eliminating a periodic full-screen layer record + GPU readback.
    val settled = LocalPlayerMorphSettled.current?.value ?: true
    // Haze's native blur requires API 31+; older devices keep the downsampled preview path.
    if (settled && android.os.Build.VERSION.SDK_INT >= 31) {
        this.clip(CircleShape).optimizedHazeEffect(
            state = hazeState,
            style = dev.chrisbanes.haze.HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(dev.chrisbanes.haze.HazeTint(Color.White.copy(alpha = 0.08f))),
                blurRadius = 24.dp,
                noiseFactor = 0f,
                fallbackTint = dev.chrisbanes.haze.HazeTint(Color.Transparent)
            )
        ) {
            inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.5f)
            blurEnabled = true
            canDrawArea = { true }
        }
    } else {
        this.clip(CircleShape)
            .detailBackdropPreview(hazeState, fallback = Color.White.copy(alpha = 0.11f))
    }
}

private class CrossfadeVisualState {

    var isTransitioning by mutableStateOf(false)

    var outgoingTrackIdSnapshot by mutableStateOf<String?>(null)

    var outgoingArtworkSnapshot by mutableStateOf<String?>(null)

    var outgoingTitleSnapshot by mutableStateOf<String?>(null)

    var outgoingArtistSnapshot by mutableStateOf<String?>(null)

    var outgoingLyricsSnapshot by mutableStateOf<List<com.nocturne.music.core.music.LyricLine>>(emptyList())

    var outgoingCanvasUrlSnapshot by mutableStateOf<String?>(null)




    var incomingTrackIdSnapshot by mutableStateOf<String?>(null)

    var incomingArtworkSnapshot by mutableStateOf<String?>(null)

    var incomingTitleSnapshot by mutableStateOf<String?>(null)

    var incomingArtistSnapshot by mutableStateOf<String?>(null)

    var incomingLyricsSnapshot by mutableStateOf<List<com.nocturne.music.core.music.LyricLine>>(emptyList())

    var incomingCanvasUrlSnapshot by mutableStateOf<String?>(null)


    var lastSettledTitle by mutableStateOf("")

    var lastSettledArtist by mutableStateOf("")



    fun reset() {

        isTransitioning = false

        lastSettledTitle = ""

        lastSettledArtist = ""

        outgoingTrackIdSnapshot = null

        outgoingArtworkSnapshot = null

        outgoingTitleSnapshot = null

        outgoingArtistSnapshot = null

        outgoingLyricsSnapshot = emptyList()

        outgoingCanvasUrlSnapshot = null


        incomingTrackIdSnapshot = null

        incomingArtworkSnapshot = null

        incomingTitleSnapshot = null

        incomingArtistSnapshot = null

        incomingLyricsSnapshot = emptyList()

        incomingCanvasUrlSnapshot = null


    }

}



private class CanvasFrameHolder {

    var frame by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)

    var previousFrame by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)


    val frameTickState = androidx.compose.runtime.mutableIntStateOf(0)

    var frameTick by frameTickState

}

internal fun resolveLandscapeImmersiveBlurReveal(
    immersiveBlurAlpha: Float,
    lyricsAnimProgress: Float,
): Float = (immersiveBlurAlpha * (1f - lyricsAnimProgress)).coerceIn(0f, 1f)

internal fun allowAnimatedArtwork(enabled: Boolean, lyricsVisible: Boolean, lyricsEnabled: Boolean) =
    enabled && (!lyricsVisible || lyricsEnabled)

private class CanvasLightingHolder {

    var lightCenterX by mutableFloatStateOf(0.5f)

    var luminance by mutableFloatStateOf(0.6f)

    var tintColor by mutableStateOf(Color.White)

    var contrast by mutableFloatStateOf(0.5f)

    var sceneLuminance by mutableFloatStateOf(0.5f)

    var maxLuminance by mutableFloatStateOf(0.5f)

    var fullness by mutableFloatStateOf(0.5f)

    var nodes by mutableStateOf<List<CanvasLightingNode>>(
        listOf(
            CanvasLightingNode(0.12f, 0f, Color.White),
            CanvasLightingNode(0.31f, 0f, Color.White),
            CanvasLightingNode(0.50f, 0f, Color.White),
            CanvasLightingNode(0.69f, 0f, Color.White),
            CanvasLightingNode(0.88f, 0f, Color.White),
        )
    )

    fun update(data: CanvasLightingData) {
        sceneLuminance = data.sceneLuminance
        maxLuminance = data.maxLuminance
        fullness = data.fullness
        nodes = if (data.nodes.isEmpty()) {
            listOf(
                CanvasLightingNode(0.12f, 0f, Color.White),
                CanvasLightingNode(0.31f, 0f, Color.White),
                CanvasLightingNode(0.50f, 0f, Color.White),
                CanvasLightingNode(0.69f, 0f, Color.White),
                CanvasLightingNode(0.88f, 0f, Color.White),
            )
        } else {
            data.nodes
        }
    }

}



internal fun isSpotifyCanvasUrl(url: String?): Boolean =
    com.nocturne.music.core.data.repository.SpotifyRepository.isSpotifyCanvasUrl(url)



internal fun computeCanvasPresentationAlpha(

    isTransitioning: Boolean,

    outUrl: String?,

    inUrl: String?,

    progress: Float,

    canvasFadeAlpha: Float

): Float {

    if (isTransitioning) {

        val isOutCanvas = isSpotifyCanvasUrl(outUrl)

        val isInCanvas = isSpotifyCanvasUrl(inUrl)

        return when {

            isOutCanvas && !isInCanvas -> (1f - progress).coerceIn(0f, 1f)

            !isOutCanvas && isInCanvas -> progress.coerceIn(0f, 1f)

            isOutCanvas && isInCanvas -> 1f

            else -> 0f

        }

    } else {

        return canvasFadeAlpha

    }

}



internal fun computeArtworkBoxTargetAlpha(
    isTransitioning: Boolean,
    outCanvasUrl: String?,
    inCanvasUrl: String?,
    progress: Float,
    isCanvasVisuallyActive: Boolean,
    canvasFadeAlpha: Float,
    isPlayerOpenSettled: Boolean = true
): Float {
    if (!isPlayerOpenSettled) {
        return 1f
    }
    if (isTransitioning) {
        val isOutCanvas = isSpotifyCanvasUrl(outCanvasUrl)
        val isInCanvas = isSpotifyCanvasUrl(inCanvasUrl)
        return when {
            isOutCanvas && isInCanvas -> 0f
            isOutCanvas && !isInCanvas -> progress.coerceIn(0f, 1f)
            !isOutCanvas && isInCanvas -> (1f - progress).coerceIn(0f, 1f)
            else -> 1f
        }
    } else {
        if (isCanvasVisuallyActive && canvasFadeAlpha >= 0.99f) {
            return 0f
        }
        return (1f - canvasFadeAlpha).coerceIn(0f, 1f)
    }
}

internal fun resolveLiveMeshArtworkUri(
    isTransitioning: Boolean,
    transitionProgress: Float,
    incomingArtworkUri: String?,
    currentArtworkUri: String?,
): String? = if (isTransitioning && transitionProgress > 0.35f && !incomingArtworkUri.isNullOrEmpty()) {
    incomingArtworkUri
} else {
    currentArtworkUri
}



internal const val ARTWORK_PAUSE_COLLAPSE_DEBOUNCE_MS = 280L
internal fun resolveArtworkExpansionOnPlaybackChange(
    isPlaying: Boolean,
    isBuffering: Boolean,
    immersiveModeEnabled: Boolean,
    isCanvasMode: Boolean,
    isLyricsOpen: Boolean
): Boolean? {
    if (isCanvasMode || isLyricsOpen) return null
    if (!immersiveModeEnabled) return false
    if (isPlaying) return true
    if (isBuffering) return null
    return false
}

/**
 * Now Playing is a full-bleed, edge-to-edge surface. While the full player overlay is visible the
 * Android status bar (clock, notification icons, network and battery indicators) is always hidden
 * - in artwork, canvas and lyrics modes alike. The navigation bar / gesture indicator is never
 * touched here; it stays visible and correctly inset.
 */
internal fun shouldHideStatusBarInNowPlaying(isNowPlayingVisible: Boolean): Boolean =
    isNowPlayingVisible



internal fun isArtworkTapExpansionAllowed(

    isCanvasMode: Boolean,

    isLyricsOpen: Boolean,

    artworkBoxAlpha: Float

): Boolean {

    return !isCanvasMode && !isLyricsOpen && artworkBoxAlpha > 0.5f

}

/** Step size for the YouTube Music-style double-tap seek gesture on the full-screen album cover. */
internal const val ARTWORK_DOUBLE_TAP_SEEK_STEP_MS = 10_000L

/**
 * Legacy live-mesh / blurred-artwork backdrop stays permanently off. The full-screen player
 * keeps a pure #000000 AMOLED base and the artwork-colour ambient gradient
 * (AmbientArtworkBackground) is drawn above it for Now Playing and Lyrics; Spotify Canvas
 * (when explicitly active) still draws above both.
 */
internal const val AMOLED_PURE_BLACK_PLAYER_BACKDROP = true

/**
 * Resolves the target playback position for a double-tap on the full-screen album cover:
 * the left half rewinds by [stepMs] and the right half skips forward by [stepMs].
 * The result is always clamped to the track bounds (0..duration) whenever the duration is
 * known; unknown durations (<= 0) only clamp at zero so live streams still skip forward.
 */
internal fun computeArtworkDoubleTapSeekTarget(
    currentPositionMs: Long,
    durationMs: Long,
    forward: Boolean,
    stepMs: Long = ARTWORK_DOUBLE_TAP_SEEK_STEP_MS,
): Long {
    val position = currentPositionMs.coerceAtLeast(0L)
    val rawTarget = if (forward) position + stepMs else position - stepMs
    val clamped = rawTarget.coerceAtLeast(0L)
    return if (durationMs > 0L) clamped.coerceAtMost(durationMs) else clamped
}

/**
 * Maps a tap's x-coordinate on the album cover to a seek direction.
 * The left half rewinds; the right half (x >= half the width) skips forward.
 */
internal fun isArtworkDoubleTapForward(tapX: Float, artworkWidthPx: Float): Boolean =
    artworkWidthPx > 0f && tapX >= artworkWidthPx * 0.5f

/**
 * Whether the album cover currently accepts the double-tap seek gesture. Mirrors the conditions
 * under which the cover is actually on screen: not in Canvas mode, lyrics closed, cover not
 * faded away, and no kinetic/timeline lyric morph owning the artwork.
 */
internal fun isArtworkDoubleTapSeekEnabled(
    isCanvasMode: Boolean,
    isLyricsOpen: Boolean,
    artworkBoxAlpha: Float,
    isKineticHeroMorphActive: Boolean,
    isTimelineBackdropMorphActive: Boolean,
): Boolean = isArtworkTapExpansionAllowed(isCanvasMode, isLyricsOpen, artworkBoxAlpha) &&
    !isKineticHeroMorphActive && !isTimelineBackdropMorphActive



@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

@Composable

fun PlayerScreen(

    hazeState: dev.chrisbanes.haze.HazeState? = null,

    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope,

    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope? = null,

    playbackState: PlaybackState,

    currentPositionFlow: kotlinx.coroutines.flow.StateFlow<Long>,

    sleepTimerRemainingMsFlow: kotlinx.coroutines.flow.StateFlow<Long>,

    onPlayPause: () -> Unit,

    onNext: () -> Unit,

    onPrevious: () -> Unit,

    onSeek: (Long) -> Unit,

    onShuffleClick: () -> Unit,

    onRepeatClick: () -> Unit,

    onBack: () -> Unit,

    onSkipToQueueItem: (Int) -> Unit,

    onStartSleepTimer: (Long) -> Unit,

    onStartSleepTimerEndOfTrack: () -> Unit,

    onCancelSleepTimer: () -> Unit,

    onArtistClick: (String) -> Unit = {},

    onAlbumClick: ((String) -> Unit)? = null,

    onMoveQueueItem: ((Int, Int) -> Unit)? = null,

    onRemoveQueueItem: ((Int) -> Unit)? = null,

    /** Swipe-to-previous always jumps to the actual previous track (never restarts current). */
    onSwipePrevious: (() -> Unit)? = null,

    onDragDown: ((Float) -> Unit)? = null,

    onReleaseDragDown: ((Float) -> Unit)? = null,

    isArtworkTransitioning: Boolean = false,
    artworkAlphaProvider: (() -> Float)? = null,
    onArtworkBoundsChanged: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    morphController: PlayerMorphController? = null,
    expansionProgressProvider: () -> Float = { 1f },
    isPlayerActive: Boolean = true,
    isPlayerExpandedSettled: Boolean = true,
    isPlayerExpandedSettledProvider: () -> Boolean = { isPlayerExpandedSettled },
    useUnifiedMorphSlots: Boolean = false,
    targetCoordinates: PlayerTargetCoordinates? = null,
    deckState: PlayerOverlayDeckState? = null,
    morphStartRectProvider: (() -> Rect)? = null,
    sharedControlsOverlay: (@Composable BoxScope.() -> Unit)? = null,
    actionViewModel: PlayerActionViewModel = androidx.hilt.navigation.compose.hiltViewModel()

) {

    val localHazeState = remember { dev.chrisbanes.haze.HazeState() }

    val isLiveBackgroundEnabled by actionViewModel.userPreferencesManager.liveBackgroundEnabledFlow.collectAsStateWithLifecycle()

    val showCanvas by actionViewModel.userPreferencesManager.showCanvasFlow.collectAsStateWithLifecycle()
    val thermalStatus = com.nocturne.music.core.components.rememberPlayerThermalStatus()
    val canvasSampleMs = when {
        thermalStatus >= android.os.PowerManager.THERMAL_STATUS_SEVERE -> 200L
        thermalStatus >= android.os.PowerManager.THERMAL_STATUS_MODERATE -> 125L
        else -> null
    }

    val prioritizeSpotifyCanvas by actionViewModel.userPreferencesManager.prioritizeSpotifyCanvasFlow.collectAsStateWithLifecycle()

    val showCanvasInLyrics by actionViewModel.userPreferencesManager.showCanvasInLyricsFlow.collectAsStateWithLifecycle()

    val lyricsStyle by actionViewModel.userPreferencesManager.lyricsStyleFlow.collectAsStateWithLifecycle()

    val lyricsBlur by actionViewModel.userPreferencesManager.lyricsBlurFlow.collectAsStateWithLifecycle()

    val spotifyCanvasAutoHide by actionViewModel.userPreferencesManager.spotifyCanvasAutoHideFlow.collectAsStateWithLifecycle()

    val immersiveModeEnabled by actionViewModel.userPreferencesManager.immersiveModeEnabledFlow.collectAsStateWithLifecycle()

    val syncedLyrics by actionViewModel.userPreferencesManager.syncedLyricsFlow.collectAsStateWithLifecycle()

    val crossfadeLiveState by actionViewModel.crossfadeState.collectAsStateWithLifecycle()

    val isEngineCrossfading = crossfadeLiveState.isCrossfading

    val prioritizeSyllableSync by actionViewModel.userPreferencesManager.prioritizeSyllableSyncFlow.collectAsStateWithLifecycle()

    val lyricsSources by actionViewModel.userPreferencesManager.lyricsSourcesFlow.collectAsStateWithLifecycle()

    val lyricsSourceOrder by actionViewModel.userPreferencesManager.lyricsSourceOrderFlow.collectAsStateWithLifecycle()



    val initialLyrics = actionViewModel.lyrics.value

    val mainContentState = remember { PlayerMainContentState(initialLyrics) }

    val coroutineScope = rememberCoroutineScope()

    // YouTube Music-style horizontal swipe transition state (artwork + metadata slide in lockstep).
    val swipeTrackTransition = remember { SwipeTrackTransitionState() }
    var swipeTrackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // Button-triggered track changes share the swipe carousel's cover slide: the card animates
    // out/in first and only then invokes the real queue skip, exactly like a committed swipe.
    var artworkButtonSlideRequests by remember { mutableStateOf<List<ArtworkButtonSlideRequest>>(emptyList()) }
    var artworkButtonSlideNonce by remember { mutableLongStateOf(0L) }
    var lastPreviousButtonPressMs by remember { mutableLongStateOf(0L) }
    // Read only inside deferred lambdas/draw callbacks: pauses expensive ambient/backdrop GPU
    // work during drag/transition without recomposing PlayerScreen when the gesture starts/ends.
    val artworkInteractionActive = remember { mutableStateOf(false) }
    val ambientDriftPausedProvider: () -> Boolean = remember { { artworkInteractionActive.value } }



    LaunchedEffect(Unit) {

        actionViewModel.userPreferencesManager.translationLanguageFlow.collect {

            if (actionViewModel.isTranslated.value) {

                actionViewModel.setTranslated(false)

            }

        }

    }

    

    val context = androidx.compose.ui.platform.LocalContext.current

    val isReducedMotion = remember {
        try {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val allowSpotifyCanvas = showCanvas && prioritizeSpotifyCanvas

    val currentCanvasUrl = com.nocturne.music.core.data.repository.SpotifyRepository.filterEffectiveCanvasUrl(
        url = playbackState.currentCanvasUrl,
        showCanvas = showCanvas,
        prioritizeSpotifyCanvas = prioritizeSpotifyCanvas,
    )

    val isCurrentVideo = playbackState.currentMediaItem?.isVideo == true

    val isSpotifyCanvas = allowSpotifyCanvas && !isCurrentVideo && !currentCanvasUrl.isNullOrEmpty() && isSpotifyCanvasUrl(currentCanvasUrl)

    val isCanvasActive = isSpotifyCanvas

    val isPlayerOpenSettled = if (animatedVisibilityScope != null) {
        animatedVisibilityScope.transition.currentState == androidx.compose.animation.EnterExitState.Visible &&
            !animatedVisibilityScope.transition.isRunning
    } else {
        isPlayerExpandedSettled
    }

    val canvasPlayer: androidx.media3.exoplayer.ExoPlayer? = null



    val canvasFrameHolder = remember { CanvasFrameHolder() }

    var isCurrentCanvasRendered by remember { mutableStateOf(false) }

    var lastRenderedCanvasUrl by remember { mutableStateOf<String?>(null) }

    var retainedCanvasUrl by remember { mutableStateOf<String?>(null) }

    var isIncomingCanvasRendered by remember { mutableStateOf(false) }



    // Preserve previous frame and track rendered state when canvas URL changes

    LaunchedEffect(currentCanvasUrl) {

        if (currentCanvasUrl != null && (currentCanvasUrl == lastRenderedCanvasUrl || isIncomingCanvasRendered)) {

            isCurrentCanvasRendered = true

            lastRenderedCanvasUrl = currentCanvasUrl

        } else if (currentCanvasUrl != lastRenderedCanvasUrl) {

            isCurrentCanvasRendered = false

        }

        if (canvasFrameHolder.frame != null) {

            canvasFrameHolder.previousFrame = canvasFrameHolder.frame

        }

    }



    LaunchedEffect(mainContentState.xfadeState.isTransitioning) {

        if (!mainContentState.xfadeState.isTransitioning) {

            kotlinx.coroutines.delay(350L)

            isIncomingCanvasRendered = false

        }

    }



    LaunchedEffect(showCanvas, prioritizeSpotifyCanvas) {
        if (!showCanvas || !prioritizeSpotifyCanvas) {
            retainedCanvasUrl = null
            if (isSpotifyCanvasUrl(mainContentState.xfadeState.outgoingCanvasUrlSnapshot)) {
                mainContentState.xfadeState.outgoingCanvasUrlSnapshot = null
            }
            if (isSpotifyCanvasUrl(mainContentState.xfadeState.incomingCanvasUrlSnapshot)) {
                mainContentState.xfadeState.incomingCanvasUrlSnapshot = null
            }
            if (!showCanvas || isSpotifyCanvasUrl(lastRenderedCanvasUrl)) {
                lastRenderedCanvasUrl = null
                isCurrentCanvasRendered = false
                isIncomingCanvasRendered = false
                canvasFrameHolder.frame = null
                canvasFrameHolder.previousFrame = null
            }
        }
    }

    // Gracefully retain outgoing canvas for smooth transition without vanishing or gradient flash

    LaunchedEffect(isCanvasActive, currentCanvasUrl) {

        if (isCanvasActive && isSpotifyCanvas) {

            retainedCanvasUrl = currentCanvasUrl

        } else if (retainedCanvasUrl != null) {

            // Fade out the outgoing canvas smoothly over 350ms

            kotlinx.coroutines.delay(380L)

            if (!isCanvasActive) {

                retainedCanvasUrl = null

            }

        }

    }



    val canvasFadeAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isCanvasActive && isSpotifyCanvas && (isCurrentCanvasRendered || isIncomingCanvasRendered || currentCanvasUrl == lastRenderedCanvasUrl) && (useUnifiedMorphSlots || isPlayerOpenSettled)) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "canvasFadeAlpha"
    )

    val isKineticLyricsStyle = lyricsStyle == LyricsStyleNormalizer.KINETIC
    val isTimelineLyricsStyle = lyricsStyle == LyricsStyleNormalizer.TIMELINE
    val isCollapsingToDock = useUnifiedMorphSlots && morphController?.isCollapsingToDock == true
    LaunchedEffect(isCollapsingToDock) {
        if (isCollapsingToDock && mainContentState.isLyricsOpen) {
            mainContentState.isLyricsOpen = false
        }
    }
    val effectiveLyricsOpen = mainContentState.isLyricsOpen && !isCollapsingToDock
    val lyricsAnimProgressState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (effectiveLyricsOpen) 1f else 0f,
        animationSpec = when {
            isCollapsingToDock -> androidx.compose.animation.core.tween(durationMillis = 100, easing = FastOutSlowInEasing)
            isReducedMotion -> androidx.compose.animation.core.tween(260)
            isKineticLyricsStyle || isTimelineLyricsStyle -> androidx.compose.animation.core.spring(
                dampingRatio = 0.88f,
                stiffness = 235f,
            )
            else -> androidx.compose.animation.core.spring(dampingRatio = 0.98f, stiffness = 600f)
        },
        label = "lyrics_anim_progress"
    )
    // Dismiss lyrics inside the shrinking pill before it narrows so Lyrics never bleed into the mini-player Pill.
    val lyricsAnimProgressProvider: () -> Float = remember(useUnifiedMorphSlots, morphController) {
        {
            val raw = lyricsAnimProgressState.value
            if (useUnifiedMorphSlots) {
                (raw * phaseProgress(expansionProgressProvider(), 0.78f, 0.96f)).coerceIn(0f, 1f)
            } else {
                raw
            }
        }
    }
    val isLyricsVisible by remember(useUnifiedMorphSlots) {
        androidx.compose.runtime.derivedStateOf {
            effectiveLyricsOpen || (lyricsAnimProgressState.value > 0.005f && (!useUnifiedMorphSlots || expansionProgressProvider() > 0.78f))
        }
    }

    val isCanvasVisuallyActive = (isCanvasActive && isSpotifyCanvas && (isCurrentCanvasRendered || isIncomingCanvasRendered || currentCanvasUrl == lastRenderedCanvasUrl)) ||
        (retainedCanvasUrl != null && canvasFadeAlpha > 0.05f) ||
        (mainContentState.xfadeState.isTransitioning && (isSpotifyCanvasUrl(mainContentState.xfadeState.outgoingCanvasUrlSnapshot) || (isSpotifyCanvasUrl(mainContentState.xfadeState.incomingCanvasUrlSnapshot) && isIncomingCanvasRendered)))



    val isCanvasMode = (isCanvasActive || (retainedCanvasUrl != null && canvasFadeAlpha > 0.05f)) && !mainContentState.isLyricsOpen

    val isCanvasMinimized = isCanvasMode && mainContentState.isControlsHidden

    // Album artwork zoom-in / expanded immersive cover mode has been removed: the artwork always
    // keeps its normal rounded card geometry (only Canvas mode can still minimize its own UI).
    val isArtworkExpandedShow = false

    val isImmersive = if (isCanvasMode) isCanvasMinimized else false



    // Reset controls to visible when lyrics opens

    LaunchedEffect(mainContentState.isLyricsOpen) {

        if (mainContentState.isLyricsOpen) {

            mainContentState.isControlsHidden = false

            mainContentState.isArtworkExpanded = false

        }

    }



    var pausedMediaIdInFullScreen by remember { mutableStateOf<String?>(null) }

    // Clear stale resume state immediately whenever the song switches.
    LaunchedEffect(playbackState.currentMediaItem?.mediaId) {
        pausedMediaIdInFullScreen = null
    }

    // Album artwork never auto-expands or zooms into an immersive cover when playing/resuming.
    LaunchedEffect(
        playbackState.isPlaying,
        playbackState.isBuffering,
        isCanvasMode,
        mainContentState.isLyricsOpen,
        immersiveModeEnabled
    ) {
        pausedMediaIdInFullScreen = null
        mainContentState.isArtworkExpanded = false
    }



    // When immersive mode toggle is turned off, immediately collapse artwork expansion

    LaunchedEffect(immersiveModeEnabled) {

        if (!immersiveModeEnabled) {

            mainContentState.isArtworkExpanded = false

        }

    }



    val isAnyOverlayOpen = mainContentState.showPlaylistSheet ||

        mainContentState.showQueueSheet ||

        mainContentState.showMenuSheet ||

        mainContentState.showDownloadSheet ||

        mainContentState.showExtraControls ||

        mainContentState.showAudioPipelineDialog ||

        mainContentState.isLyricsOpen ||

        mainContentState.xfadeState.isTransitioning



    // Unified auto-hide timer:

    // Canvas mode: hides controls to compact pill (5s delay, only when spotifyCanvasAutoHide enabled)

    // Artwork/motion-loop mode: auto-expands card into immersive mode (4s delay) if immersiveModeEnabled

    // Pauses while any popup, sheet, menu, lyrics, or transition is open.

    val autoHideDelayMs = if (isCanvasMode) 5000L else 4000L

    val isMorphVisibleState = remember(morphController, isPlayerActive, useUnifiedMorphSlots) {
        derivedStateOf { if (useUnifiedMorphSlots) morphController?.isVisible == true else isPlayerActive }
    }
    NonInlineBlock {
        val visibleNow = isMorphVisibleState.value
        val settledNow = !useUnifiedMorphSlots || isPlayerExpandedSettledProvider()
        LaunchedEffect(visibleNow) {
            if (!visibleNow) {
                pausedMediaIdInFullScreen = null
                mainContentState.isControlsHidden = false
                mainContentState.isArtworkExpanded = false
                if (mainContentState.isLyricsOpen) {
                    mainContentState.isLyricsOpen = false
                }
                mainContentState.showPlaylistSheet = false
                mainContentState.showQueueSheet = false
                mainContentState.showMenuSheet = false
                mainContentState.showExtraControls = false
                mainContentState.showAudioPipelineDialog = false
            } else if (useUnifiedMorphSlots && !isPlayerExpandedSettledProvider()) {
                // Opening from mini player always lands in normal mode cleanly before auto-hide runs.
                pausedMediaIdInFullScreen = null
                mainContentState.isControlsHidden = false
                mainContentState.isArtworkExpanded = false
            }
        }

        val shouldAutoHide = when {
            !visibleNow -> false
            !settledNow -> false
            mainContentState.isLyricsOpen -> false

            isAnyOverlayOpen -> false

            isEngineCrossfading -> false

            isCanvasMode -> playbackState.isPlaying && spotifyCanvasAutoHide && !mainContentState.isControlsHidden

            else -> false

        }

        LaunchedEffect(

            shouldAutoHide,

            mainContentState.interactionCounter,

            playbackState.currentMediaItem?.mediaId

        ) {

            if (!shouldAutoHide) return@LaunchedEffect

            kotlinx.coroutines.delay(autoHideDelayMs)

            if (isCanvasMode) {

                mainContentState.isControlsHidden = true

            }

        }
    }



    val canvasMinimizeProgress by androidx.compose.animation.core.animateFloatAsState(

        targetValue = if (isCanvasMode && isCanvasMinimized) 1f else 0f,

        animationSpec = androidx.compose.animation.core.tween(

            durationMillis = 420,

            easing = androidx.compose.animation.core.FastOutSlowInEasing

        ),

        label = "canvasMinimizeProgress"

    )

    val cardAnimationSpec = when {
        (isKineticLyricsStyle || isTimelineLyricsStyle) && isLyricsVisible && isReducedMotion ->
            androidx.compose.animation.core.tween<androidx.compose.ui.unit.Dp>(260)
        (isKineticLyricsStyle || isTimelineLyricsStyle) && isLyricsVisible ->
            spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.88f, stiffness = 235f)
        else -> tween<androidx.compose.ui.unit.Dp>(durationMillis = 260, easing = FastOutSlowInEasing)
    }
    val activeCardAnimationSpec = if (isReducedMotion || (isCanvasVisuallyActive && !isLyricsVisible)) {
        androidx.compose.animation.core.snap()
    } else {
        cardAnimationSpec
    }



    val view = androidx.compose.ui.platform.LocalView.current

    val window = (view.context as? android.app.Activity)?.window

    // Android 12+: while the full Now Playing surface is open, hide non-system overlay windows
    // (chat bubbles, assistant overlays, floating notes, screen overlays from other apps) so no
    // foreign text can cover the player's artwork, metadata or transport controls. The flag is
    // only raised while the Now Playing overlay is actually visible and is cleared when collapsed
    // or disposed; system bars, media controls and Astel's own UI are never affected.
    val nowPlayingOverlayActive = morphController?.isVisible ?: true
    androidx.compose.runtime.DisposableEffect(window, nowPlayingOverlayActive) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            runCatching { window?.setHideOverlayWindows(nowPlayingOverlayActive) }
        }
        onDispose {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                runCatching { window?.setHideOverlayWindows(false) }
            }
        }
    }

    val shouldHideStatusBar = shouldHideStatusBarInNowPlaying(nowPlayingOverlayActive)

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    val isMorphSettledState = remember(useUnifiedMorphSlots, isPlayerExpandedSettled) {
        derivedStateOf { !useUnifiedMorphSlots || isPlayerExpandedSettledProvider() }
    }
    // The full Now Playing overlay owns Android status-bar visibility while it is visible:
    // hide it as soon as the player starts expanding, keep it hidden through drags, canvas/lyrics
    // modes and re-apply after backgrounding or a focus change. When the overlay collapses,
    // MainActivity's route policy restores the normal status bar for the screen underneath.
    NonInlineBlock {
        androidx.compose.runtime.DisposableEffect(window, view, lifecycleOwner, nowPlayingOverlayActive) {
            if (!nowPlayingOverlayActive) {
                onDispose { }
            } else {
                val insetsController = window?.let { androidx.core.view.WindowInsetsControllerCompat(it, view) }

                fun applyBarState(force: Boolean = true) {
                    com.nocturne.music.core.utils.StatusBarVisibilityCoordinator.apply(
                        window = window,
                        controller = insetsController,
                        hide = true,
                        force = force,
                    )
                }
                applyBarState(force = true)

                val focusListener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                    if (hasFocus) applyBarState(force = true)
                }
                view.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)

                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        applyBarState(force = true)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)

                onDispose {
                    view.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }
        }

        androidx.compose.runtime.LaunchedEffect(shouldHideStatusBar, nowPlayingOverlayActive, window, view) {
            if (!nowPlayingOverlayActive) return@LaunchedEffect
            val insetsController = window?.let { androidx.core.view.WindowInsetsControllerCompat(it, view) }
            com.nocturne.music.core.utils.StatusBarVisibilityCoordinator.apply(
                window = window,
                controller = insetsController,
                hide = shouldHideStatusBar,
                force = true,
            )
        }
    }

    

    val lyrics by actionViewModel.lyrics.collectAsStateWithLifecycle()

    val isLyricsLoading by actionViewModel.isLyricsLoading.collectAsStateWithLifecycle()

    val nextLyrics by actionViewModel.nextLyrics.collectAsStateWithLifecycle()



    val currentMediaItem = playbackState.currentMediaItem

    val isRecommended = currentMediaItem?.mediaMetadata?.extras?.getBoolean("isRecommended") == true

    // ATOMIC metadata: title/artist/artwork are derived EXCLUSIVELY from the authoritative

    // NowPlayingState snapshot (published together with currentMediaItem on every media-item

    // transition). No separately-updated async result can mix track A's title with track C's

    // artwork after rapid Next taps — all four fields describe one mediaId by construction.

    val currentTitle = playbackState.nowPlaying.title ?: "No Track"

    val currentArtist = playbackState.nowPlaying.artist ?: "Unknown"

    val artworkUri = playbackState.nowPlaying.artworkUri

    // Neighbouring covers for the interactive swipe-to-preview carousel (next / previous track).
    val carouselQueue = remember(playbackState.queueItems) {
        playbackState.queueItems.mapIndexed { index, item ->
            ArtworkCarouselSlot(
                artworkUri = item.mediaMetadata.originalArtworkUriString()?.takeIf { it.isNotBlank() },
                title = item.mediaMetadata.title?.toString().orEmpty(),
                trackId = item.mediaId.takeIf { it.isNotBlank() },
                queueIndex = index,
            )
        }
    }
    val artworkNeighborsRaw = remember(carouselQueue, playbackState.currentIndex, playbackState.repeatMode) {
        resolveArtworkCarouselNeighbors(
            items = carouselQueue,
            currentIndex = playbackState.currentIndex,
            repeatAll = playbackState.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ALL,
        )
    }
    // Build the metadata-heavy cover queries only for the two visible carousel neighbours, not
    // for every row of a potentially very large queue on each queue list update.
    val artworkNeighbors = remember(artworkNeighborsRaw, playbackState.queueItems) {
        fun withCoverQuery(slot: ArtworkCarouselSlot?): ArtworkCarouselSlot? {
            if (slot == null) return null
            val item = slot.queueIndex?.let { playbackState.queueItems.getOrNull(it) } ?: return slot
            return slot.copy(albumArtworkQuery = albumArtworkQueryFor(item))
        }
        artworkNeighborsRaw.copy(
            previous = withCoverQuery(artworkNeighborsRaw.previous),
            next = withCoverQuery(artworkNeighborsRaw.next),
        )
    }
    // Warm neighbour palettes off the main thread so a swipe/button track change starts its
    // background crossfade immediately instead of waiting for colour extraction after the skip.
    val ambientPrefetchContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(artworkNeighbors.previous?.artworkUri, artworkNeighbors.next?.artworkUri) {
        val uris = listOfNotNull(
            artworkNeighbors.previous?.artworkUri?.takeIf { it.isNotBlank() },
            artworkNeighbors.next?.artworkUri?.takeIf { it.isNotBlank() },
        )
        uris.forEach { uri ->
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.nocturne.music.core.components.AmbientPaletteStore.get(
                        ambientPrefetchContext.applicationContext,
                        uri,
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Palette prefetch is best-effort; the player still loads it when the track lands.
            }
        }
    }

    val currentTrackKey: String = playbackState.nowPlaying.mediaId
        ?: currentMediaItem?.mediaId
        ?: artworkUri
        ?: currentTitle

    // Square album cover lookup is keyed to this exact track identity. The raw provider URL stays
    // on the query only as an input candidate; it is never drawn directly in the player cover.
    val currentAlbumArtworkQuery = remember(currentMediaItem, playbackState.nowPlaying, playbackState.duration) {
        albumArtworkQueryFor(
            item = currentMediaItem,
            titleOverride = currentTitle,
            artistOverride = currentArtist,
            artworkUriOverride = artworkUri,
            durationMsOverride = playbackState.duration,
        )
    }

    // Track-change coordinator shared by the swipe gesture and the transport-button slide.
    // Swipe (fadeSwipe = true) runs the Apple Music-style transition: title/artist fade + glide
    // first, then a stationary artwork crossfade that retains the previous cover until the next
    // bitmap is ready. Buttons (fadeSwipe = false) keep the existing horizontal carousel slide
    // and 300 ms metadata slide untouched.
    val triggerTrackChange: (Int, Boolean, () -> Unit) -> Unit = { direction, fadeSwipe, skipAction ->
        val outgoingArt = artworkUri
        val outgoingTitle = currentTitle
        val outgoingArtist = currentArtist
        val outgoingKey = currentTrackKey
        swipeTrackJob?.cancel()
        swipeTrackTransition.prepare(
            direction = direction,
            outgoingArtworkUri = outgoingArt,
            outgoingTitle = outgoingTitle,
            outgoingArtist = outgoingArtist,
            outgoingTrackKey = outgoingKey,
        )
        val nowMs = android.os.SystemClock.uptimeMillis()
        if (fadeSwipe) {
            // Marks the fade-based metadata motion and arms the in-place artwork retention until
            // the new cover is ready to crossfade over the outgoing one.
            swipeTrackTransition.markSwipeCrossfade(direction, nowMs)
        } else {
            swipeTrackTransition.clearSwipeArtworkRetention()
            swipeTrackTransition.markMetaSwipe(direction, nowMs)
        }
        mainContentState.interactionCounter++
        if (mainContentState.xfadeState.isTransitioning) {
            mainContentState.xfadeState.reset()
            mainContentState.transitionProgressTarget = 0f
            actionViewModel.clearNextLyrics()
        }
        // Issue the real queue skip as the transition begins. Title, artist, palette and the live
        // artwork query all update atomically from PlaybackState; stale covers can never stick.
        skipAction()
        swipeTrackJob = coroutineScope.launch {
            swipeTrackTransition.progress.snapTo(0f)
            swipeTrackTransition.progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (fadeSwipe) {
                        SwipeTrackTransitionState.SWIPE_DURATION_MS
                    } else {
                        SwipeTrackTransitionState.SLIDE_DURATION_MS
                    },
                    easing = FastOutSlowInEasing,
                ),
            )
            swipeTrackTransition.finish()
        }
    }

    LaunchedEffect(isCanvasActive, retainedCanvasUrl) {
        if (!isCanvasActive && retainedCanvasUrl == null) {
            canvasFrameHolder.frame = null
            canvasFrameHolder.previousFrame = null
        }
    }



    // Next track info for crossfade pre-fetching and transition

    val nextMediaItem = remember(playbackState.queueItems, playbackState.currentIndex) {

        val items = playbackState.queueItems

        val idx = playbackState.currentIndex

        if (idx in 0 until items.lastIndex) items[idx + 1] else null

    }

    val nextTitle = nextMediaItem?.mediaMetadata?.title?.toString()

    val nextArtist = nextMediaItem?.mediaMetadata?.artist?.toString()

    val nextArtworkUri = nextMediaItem?.mediaMetadata?.originalArtworkUriString()



    val crossfadeEnabled = actionViewModel.userPreferencesManager.crossfadeEnabled || actionViewModel.userPreferencesManager.automixEnabled

    val crossfadeTransitionsEnabled = actionViewModel.userPreferencesManager.crossfadeTransitionsEnabled

    val crossfadeDurationSec = actionViewModel.userPreferencesManager.crossfadeDuration

    val crossfadeDurationMs = crossfadeDurationSec * 1000L

    val duration = playbackState.duration



    // ONLY use audio engine crossfade state when visual transitions are enabled

    val isVisualTransitionActive = isEngineCrossfading && crossfadeEnabled && crossfadeTransitionsEnabled

    val isCrossfadingNow = isVisualTransitionActive

    val rawProgress = if (isVisualTransitionActive) crossfadeLiveState.progress else 0f



    // Dedicated position flows for Slot 0 and Slot 1 (Ping-Pong double buffer)

    // Ensures zero parameter swapping on SyncedLyricsView, zero clock discontinuities,

    // and seamless audio playback handoff across crossfades and track changes.



    val isTranslated by actionViewModel.isTranslated.collectAsStateWithLifecycle()



    LaunchedEffect(lyrics, isTranslated, mainContentState.activeLyricsSlot, mainContentState.xfadeState.isTransitioning) {

        if (!mainContentState.xfadeState.isTransitioning) {

            val targetLyrics = if (isTranslated) {

                val targetLang = actionViewModel.userPreferencesManager.translationLanguage.ifBlank {

                    java.util.Locale.getDefault().language.ifBlank { "en" }

                }

                actionViewModel.getTranslatedLyrics(currentMediaItem?.mediaId, targetLang) ?: lyrics

            } else {

                lyrics

            }

            if (mainContentState.activeLyricsSlot == 0) {

                mainContentState.slot0Lyrics = targetLyrics

            } else {

                mainContentState.slot1Lyrics = targetLyrics

            }

        }

    }



    LaunchedEffect(currentTitle, currentArtist) {

        if (currentTitle != "No Track" && !mainContentState.xfadeState.isTransitioning) {

            val cached = actionViewModel.getCachedLyrics(currentMediaItem?.mediaId, currentTitle, currentArtist)

            val vmHasCurrentLyrics = actionViewModel.lyricsState.value.title?.trim()?.equals(currentTitle.trim(), ignoreCase = true) == true &&

                actionViewModel.lyricsState.value.lines.isNotEmpty()

            val lyricsToDisplay = cached ?: if (vmHasCurrentLyrics) actionViewModel.lyricsState.value.lines else null

            if (lyricsToDisplay != null) {

                if (mainContentState.activeLyricsSlot == 0) {

                    mainContentState.slot0Lyrics = lyricsToDisplay

                } else {

                    mainContentState.slot1Lyrics = lyricsToDisplay

                }

            } else {

                if (mainContentState.activeLyricsSlot == 0) {

                    mainContentState.slot0Lyrics = emptyList()

                } else {

                    mainContentState.slot1Lyrics = emptyList()

                }

            }

            if (mainContentState.activeLyricsSlot == 0) {

                mainContentState.slot0PositionFlow.value = 0L

            } else {

                mainContentState.slot1PositionFlow.value = 0L

            }

        }

    }



    val transitionProgress by animateFloatAsState(

        targetValue = mainContentState.transitionProgressTarget,

        animationSpec = spring(dampingRatio = 0.9f, stiffness = 150f), // Premium fluid spring, eliminates audio tick stutter completely while remaining responsive

        label = "transition_progress_smooth"

    )



    LaunchedEffect(currentTitle, currentArtist, currentMediaItem?.mediaId) {

        if (currentTitle.isNotEmpty() && currentTitle == mainContentState.xfadeState.lastSettledTitle) {

            mainContentState.xfadeState.lastSettledTitle = ""

        } else if (currentMediaItem?.mediaId != null && currentMediaItem.mediaId != mainContentState.xfadeState.incomingTrackIdSnapshot) {

            mainContentState.xfadeState.lastSettledTitle = ""

        }

        if (currentArtist.isNotEmpty() && currentArtist == mainContentState.xfadeState.lastSettledArtist) {

            mainContentState.xfadeState.lastSettledArtist = ""

        } else if (currentMediaItem?.mediaId != null && currentMediaItem.mediaId != mainContentState.xfadeState.incomingTrackIdSnapshot) {

            mainContentState.xfadeState.lastSettledArtist = ""

        }

    }



    // Continuously stream audio clock positions to the appropriate slot:

    LaunchedEffect(mainContentState.activeLyricsSlot, mainContentState.xfadeState.isTransitioning) {

        currentPositionFlow.collect { rawPos ->

            val currentPos = rawPos.coerceAtLeast(0L)

            if (mainContentState.xfadeState.isTransitioning) {

                val outPos = crossfadeLiveState.outgoingPositionMs.coerceAtLeast(0L)

                if (mainContentState.activeLyricsSlot == 0) {

                    mainContentState.slot0PositionFlow.value = if (outPos > 0L) outPos else currentPos

                } else {

                    mainContentState.slot1PositionFlow.value = if (outPos > 0L) outPos else currentPos

                }

            } else {

                if (mainContentState.activeLyricsSlot == 0) {

                    mainContentState.slot0PositionFlow.value = currentPos

                } else {

                    mainContentState.slot1PositionFlow.value = currentPos

                }

            }

        }

    }



    LaunchedEffect(mainContentState.activeLyricsSlot, mainContentState.xfadeState.isTransitioning, crossfadeLiveState.incomingPositionMs, crossfadeLiveState.outgoingPositionMs) {

        if (mainContentState.xfadeState.isTransitioning) {

            val incPos = crossfadeLiveState.incomingPositionMs.coerceAtLeast(0L)

            val outPos = crossfadeLiveState.outgoingPositionMs.coerceAtLeast(0L)

            if (mainContentState.activeLyricsSlot == 0) {

                if (outPos > 0L) mainContentState.slot0PositionFlow.value = outPos

                mainContentState.slot1PositionFlow.value = incPos

            } else {

                if (outPos > 0L) mainContentState.slot1PositionFlow.value = outPos

                mainContentState.slot0PositionFlow.value = incPos

            }

        }

    }



    // Single cohesive Crossfade Transition Manager:

    // Guarantees zero race conditions, zero premature resets, zero flashing of Song 3, and perfect role swap settlement.

    LaunchedEffect(isCrossfadingNow, rawProgress, currentMediaItem?.mediaId) {

        if (isCrossfadingNow) {

            val outId = crossfadeLiveState.outgoingTrackId ?: currentMediaItem?.mediaId

            val inId = crossfadeLiveState.incomingTrackId ?: nextMediaItem?.mediaId



            // RAPID-NEXT GATE: a transition snapshot is only valid while its outgoing track

            // is still the one captured. If another Next landed mid-fade (engine now reports

            // a different outgoing track), the stale snapshot must never be displayed —

            // reset it and capture the fresh transition below in the same pass.

            if (mainContentState.xfadeState.outgoingTrackIdSnapshot != null && outId != null && outId != mainContentState.xfadeState.outgoingTrackIdSnapshot) {

                mainContentState.xfadeState.reset()

                mainContentState.transitionProgressTarget = 0f

            }



            if (!mainContentState.xfadeState.isTransitioning) {

                mainContentState.xfadeState.isTransitioning = true

                if (mainContentState.activeLyricsSlot == 0) {

                    mainContentState.slot1PositionFlow.value = 0L

                } else {

                    mainContentState.slot0PositionFlow.value = 0L

                }

                mainContentState.xfadeState.outgoingTrackIdSnapshot = outId

                mainContentState.xfadeState.outgoingArtworkSnapshot = crossfadeLiveState.outgoingArtworkUri ?: artworkUri

                mainContentState.xfadeState.outgoingTitleSnapshot = crossfadeLiveState.outgoingTitle ?: currentTitle

                mainContentState.xfadeState.outgoingArtistSnapshot = crossfadeLiveState.outgoingArtist ?: currentArtist

                mainContentState.xfadeState.outgoingLyricsSnapshot = if (lyrics.isNotEmpty()) lyrics else mainContentState.xfadeState.outgoingLyricsSnapshot

                mainContentState.xfadeState.outgoingCanvasUrlSnapshot = currentCanvasUrl




                mainContentState.xfadeState.incomingTrackIdSnapshot = inId

                val isNextTarget = (nextMediaItem?.mediaId == inId)

                mainContentState.xfadeState.incomingArtworkSnapshot = crossfadeLiveState.incomingArtworkUri ?: (if (isNextTarget) nextArtworkUri else null)

                mainContentState.xfadeState.incomingTitleSnapshot = crossfadeLiveState.incomingTitle ?: (if (isNextTarget) nextTitle else null)

                mainContentState.xfadeState.incomingArtistSnapshot = crossfadeLiveState.incomingArtist ?: (if (isNextTarget) nextArtist else null)

                val sanitizedNextCanvas = com.nocturne.music.core.data.repository.SpotifyRepository.filterEffectiveCanvasUrl(
                    url = if (isNextTarget) playbackState.nextCanvasUrl else null,
                    showCanvas = showCanvas,
                    prioritizeSpotifyCanvas = prioritizeSpotifyCanvas,
                )

                mainContentState.xfadeState.incomingCanvasUrlSnapshot =
                    sanitizedNextCanvas?.takeIf { isSpotifyCanvasUrl(it) }

                val targetTitle = mainContentState.xfadeState.incomingTitleSnapshot ?: (if (isNextTarget) nextTitle else "") ?: ""

                val targetArtist = mainContentState.xfadeState.incomingArtistSnapshot ?: (if (isNextTarget) nextArtist else "") ?: ""

                val cached = actionViewModel.getCachedLyrics(mainContentState.xfadeState.incomingTrackIdSnapshot, targetTitle, targetArtist)

                mainContentState.xfadeState.incomingLyricsSnapshot = if (!cached.isNullOrEmpty()) cached else (if (isNextTarget) nextLyrics else emptyList())

                val inc = mainContentState.xfadeState.incomingLyricsSnapshot

                if (inc.isNotEmpty()) {

                    if (mainContentState.activeLyricsSlot == 0) {

                        mainContentState.slot1PositionFlow.value = 0L

                        mainContentState.slot1Lyrics = inc

                    } else {

                        mainContentState.slot0PositionFlow.value = 0L

                        mainContentState.slot0Lyrics = inc

                    }

                }

                mainContentState.transitionProgressTarget = rawProgress

            } else {

                // Crossfade actively progressing

                mainContentState.transitionProgressTarget = rawProgress

                val isNextTarget = (nextMediaItem?.mediaId == mainContentState.xfadeState.incomingTrackIdSnapshot)

                val nextRawCanvas = com.nocturne.music.core.data.repository.SpotifyRepository.filterEffectiveCanvasUrl(
                    url = if (isNextTarget) playbackState.nextCanvasUrl else null,
                    showCanvas = showCanvas,
                    prioritizeSpotifyCanvas = prioritizeSpotifyCanvas,
                )

                val nextIsSpotify = !nextRawCanvas.isNullOrEmpty() && isSpotifyCanvasUrl(nextRawCanvas)

                if (mainContentState.xfadeState.incomingLyricsSnapshot.isEmpty()) {

                    val targetTitle = mainContentState.xfadeState.incomingTitleSnapshot ?: (if (isNextTarget) nextTitle else "") ?: ""

                    val targetArtist = mainContentState.xfadeState.incomingArtistSnapshot ?: (if (isNextTarget) nextArtist else "") ?: ""

                    val cached = actionViewModel.getCachedLyrics(mainContentState.xfadeState.incomingTrackIdSnapshot, targetTitle, targetArtist)

                    if (!cached.isNullOrEmpty()) {

                        mainContentState.xfadeState.incomingLyricsSnapshot = cached

                    } else if (isNextTarget && nextLyrics.isNotEmpty()) {

                        mainContentState.xfadeState.incomingLyricsSnapshot = nextLyrics

                    }

                    val inc = mainContentState.xfadeState.incomingLyricsSnapshot

                    if (inc.isNotEmpty()) {

                        if (mainContentState.activeLyricsSlot == 0) {

                            mainContentState.slot1PositionFlow.value = 0L

                            mainContentState.slot1Lyrics = inc

                        } else {

                            mainContentState.slot0PositionFlow.value = 0L

                            mainContentState.slot0Lyrics = inc

                        }

                    }

                }

                if (mainContentState.xfadeState.incomingArtworkSnapshot.isNullOrEmpty()) {

                    val art = crossfadeLiveState.incomingArtworkUri ?: (if (isNextTarget) nextArtworkUri else null)

                    if (!art.isNullOrEmpty()) {

                        mainContentState.xfadeState.incomingArtworkSnapshot = art

                    }

                }

                if (mainContentState.xfadeState.incomingCanvasUrlSnapshot.isNullOrEmpty() && isNextTarget && nextIsSpotify) {

                    mainContentState.xfadeState.incomingCanvasUrlSnapshot = nextRawCanvas

                }

            }

        } else {

            // Audio crossfade is not active

            if (mainContentState.xfadeState.isTransitioning) {

                // If crossfade was explicitly cancelled/reset (incomingTrackId is null or progress is 0),

                // or if the current media item has already jumped to an entirely different track (e.g. Previous clicked):

                val isCancelledOrAborted = (crossfadeLiveState.incomingTrackId == null && !crossfadeLiveState.isCrossfading) ||

                        (currentMediaItem?.mediaId != null &&

                         currentMediaItem.mediaId != mainContentState.xfadeState.incomingTrackIdSnapshot &&

                         currentMediaItem.mediaId != mainContentState.xfadeState.outgoingTrackIdSnapshot)



                if (isCancelledOrAborted) {

                    mainContentState.xfadeState.reset()

                    mainContentState.transitionProgressTarget = 0f

                    actionViewModel.clearNextLyrics()

                } else {

                    // Lock incoming song in full view (progress 1.0) while player state syncs

                    mainContentState.transitionProgressTarget = 1f



                    // Wait for MediaController to catch up to the incoming track over IPC before handing off

                    var waitedMs = 0

                    while (currentMediaItem?.mediaId != mainContentState.xfadeState.incomingTrackIdSnapshot && waitedMs < 1_200) {

                        if (currentMediaItem?.mediaId != null &&

                            currentMediaItem?.mediaId != mainContentState.xfadeState.outgoingTrackIdSnapshot &&

                            currentMediaItem?.mediaId != mainContentState.xfadeState.incomingTrackIdSnapshot) {

                            break

                        }

                        delay(40)

                        waitedMs += 40

                    }

                    if (mainContentState.xfadeState.isTransitioning) {

                        if (currentMediaItem?.mediaId == mainContentState.xfadeState.incomingTrackIdSnapshot) {

                            val targetTitle = mainContentState.xfadeState.incomingTitleSnapshot ?: currentTitle

                            val targetArtist = mainContentState.xfadeState.incomingArtistSnapshot ?: currentArtist

                            if (currentTitle != targetTitle) {

                                mainContentState.xfadeState.lastSettledTitle = targetTitle

                            } else {

                                mainContentState.xfadeState.lastSettledTitle = ""

                            }

                            if (currentArtist != targetArtist) {

                                mainContentState.xfadeState.lastSettledArtist = targetArtist

                            } else {

                                mainContentState.xfadeState.lastSettledArtist = ""

                            }

                            if (mainContentState.xfadeState.incomingLyricsSnapshot.isNotEmpty()) {

                                actionViewModel.promoteNextLyrics(

                                    mainContentState.xfadeState.incomingTrackIdSnapshot,

                                    targetTitle,

                                    targetArtist,

                                    mainContentState.xfadeState.incomingLyricsSnapshot

                                )

                            }

                            val cachedForTarget = actionViewModel.getCachedLyrics(mainContentState.xfadeState.incomingTrackIdSnapshot, targetTitle, targetArtist) ?: emptyList()

                            val inc = if (mainContentState.xfadeState.incomingLyricsSnapshot.isNotEmpty()) mainContentState.xfadeState.incomingLyricsSnapshot else cachedForTarget

                            if (inc.isNotEmpty()) {

                                if (mainContentState.activeLyricsSlot == 0) mainContentState.slot1Lyrics = inc else mainContentState.slot0Lyrics = inc

                            }

                            val targetSlot = 1 - mainContentState.activeLyricsSlot

                            val handoffPos = if (targetSlot == 1) mainContentState.slot1PositionFlow.value else mainContentState.slot0PositionFlow.value

                            if (handoffPos > 0L) {

                                actionViewModel.updatePositionSilently(handoffPos)

                            }



                            val newActiveSlot = targetSlot

                            mainContentState.activeLyricsSlot = newActiveSlot

                            // Wipe the inactive slot completely so old or upcoming song lyrics never flash

                            if (newActiveSlot == 0) {

                                mainContentState.slot1Lyrics = emptyList()

                                mainContentState.slot1PositionFlow.value = 0L

                            } else {

                                mainContentState.slot0Lyrics = emptyList()

                                mainContentState.slot0PositionFlow.value = 0L

                            }

                            val incomingCanvas = mainContentState.xfadeState.incomingCanvasUrlSnapshot
                            if (!incomingCanvas.isNullOrEmpty() && isIncomingCanvasRendered) {
                                isCurrentCanvasRendered = true
                                lastRenderedCanvasUrl = incomingCanvas
                            }

                            mainContentState.xfadeState.reset()

                            mainContentState.transitionProgressTarget = 0f

                            actionViewModel.clearNextLyrics()

                        } else {

                            mainContentState.xfadeState.reset()

                            mainContentState.transitionProgressTarget = 0f

                            actionViewModel.clearNextLyrics()

                        }

                    }

                }

            }

        }

    }



    // Pre-fetch next lyrics when queue has a next track, ONLY after active transition has completely settled

    LaunchedEffect(nextTitle, nextArtist, crossfadeEnabled, mainContentState.xfadeState.isTransitioning) {

        if (!mainContentState.xfadeState.isTransitioning && !nextTitle.isNullOrBlank() && !nextArtist.isNullOrBlank() && crossfadeEnabled) {

            actionViewModel.fetchNextLyrics(nextMediaItem?.mediaId, nextTitle, nextArtist)

        }

    }



    LaunchedEffect(

        currentMediaItem?.mediaId,

        currentTitle,

        currentArtist,

        playbackState.duration,

        syncedLyrics,

        prioritizeSyllableSync,

        lyricsSources,

        lyricsSourceOrder

    ) {

        if (currentTitle != "No Track") {

            // Re-runs whenever track changes OR whenever the user adjusts any lyrics settings

            actionViewModel.fetchLyrics(

                currentMediaItem?.mediaId,

                currentTitle,

                currentArtist,

                playbackState.duration,

                force = false

            )

        }

    }



    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    val isLandscape = screenWidth > screenHeight

    val layoutDirection = LocalLayoutDirection.current

    val horizontalSafePadding = WindowInsets.displayCutout.union(WindowInsets.navigationBars).asPaddingValues()

    val safeStartInset = if (isLandscape) horizontalSafePadding.calculateStartPadding(layoutDirection) else 0.dp

    val safeEndInset = if (isLandscape) horizontalSafePadding.calculateEndPadding(layoutDirection) else 0.dp

    val safeHorizWidth = (screenWidth - safeStartInset - safeEndInset).coerceAtLeast(240.dp)



    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val statusBarTop = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()

    // Large square cover geometry. In portrait the cover must clear the floating 72dp top-bar
    // buttons (under the status bar) and leave a consistent gap before the title/controls deck,
    // while remaining edge-to-edge aligned with the 24dp title margins where height allows.
    val portraitHeaderBottom = statusBarTop + 72.dp + 12.dp
    // The title/controls deck above the navigation bar is a stable 350dp tall.
    val portraitTitleTop = (screenHeight - (350.dp + navBarBottom))
        .coerceAtLeast(portraitHeaderBottom + 200.dp)
    val portraitAvailableHeight = (portraitTitleTop - 18.dp - portraitHeaderBottom)
        .coerceAtLeast(200.dp)

    // Portrait Now Playing uses an edge-to-edge artwork stage from the very top of the screen.
    // The validated square source is centre-cropped (proportions preserved, never stretched) and
    // dissolves into the artwork-colour ambient gradient. Landscape keeps the existing left-cover
    // layout and Spotify Canvas keeps its full-screen video stage.
    val fullBleedArtwork = !isLandscape && !isCanvasMode
    val fullBleedArtworkHeight = (screenHeight - navBarBottom - 284.dp)
        .coerceAtMost(screenHeight * 0.68f)
        .coerceAtLeast(220.dp)
    val portraitWidthBound = (screenWidth - 48.dp)
        .coerceAtMost(500.dp)
        .coerceAtLeast(200.dp)

    // Dynamic artwork size to ensure it looks good and perfectly square on all displays.
    val maxArtworkSize = if (isLandscape) {
        (screenWidth - 56.dp).coerceAtMost(500.dp).coerceAtLeast(320.dp)
    } else {
        minOf(portraitWidthBound, portraitAvailableHeight)
    }

    // Dynamic top padding that centers the square cover inside the safe vertical band between
    // the top bar and the title/controls deck (instead of sitting underneath the top-bar icons).
    val dynamicTopPadding = if (isLandscape) {
        ((screenHeight - maxArtworkSize - 312.dp) / 2).coerceAtLeast(70.dp)
    } else {
        portraitHeaderBottom + ((portraitAvailableHeight - maxArtworkSize) / 2)
    }

    val kineticHeroDiscGeo = remember(screenWidth, screenHeight, statusBarTop, navBarBottom, safeStartInset, safeEndInset) {

        resolveKineticDiscGeometry(

            screenWidthDp = screenWidth,

            screenHeightDp = screenHeight,

            statusTopDp = statusBarTop,

            navBottomDp = navBarBottom,

            safeStartDp = safeStartInset,

            safeEndDp = safeEndInset,

        )

    }

    // Lyrics never transform the album cover into a rotating disc or an enlarged backdrop:
    // the artwork simply fades out in place while the shared ambient background and lyrics
    // fade in, keeping the cover stationary and uncropped.
    val useKineticHeroMorphTarget = false
    val useTimelineBackdropMorphTarget = false

    val kineticDiscRadius = kineticHeroDiscGeo.diameterDp / 2f

    val kineticDiscStartPad = (kineticHeroDiscGeo.centerXDp - kineticDiscRadius).coerceAtLeast(0.dp)

    val kineticDiscEndPad = (screenWidth - (kineticHeroDiscGeo.centerXDp + kineticDiscRadius)).coerceAtLeast(0.dp)

    val kineticDiscTopPad = (kineticHeroDiscGeo.centerYDp - kineticDiscRadius).coerceAtLeast(0.dp)



    // Dynamic adaptive immersive dimensions:

    // Expands to the top edge-to-edge header style, adaptively reaching all the way down to

    // meet the music title controls with zero dead zone across any screen height or aspect ratio.

    val controlsTopDp = (screenHeight - navBarBottom - 332.dp).coerceAtLeast(320.dp)

    val immersiveArtworkHeight = (controlsTopDp + 36.dp).coerceAtLeast(maxArtworkSize)



    // Landscape Left-Pane square artwork geometry (leaves right 55% for controls)

    val landscapeTopBarClearance = 56.dp

    val landscapeLeftPaneWidth = (safeHorizWidth * 0.45f).coerceAtLeast(180.dp)

    val landscapeArtSize = minOf(

        (screenHeight - navBarBottom - landscapeTopBarClearance - 24.dp).coerceAtLeast(150.dp),

        (landscapeLeftPaneWidth - 32.dp).coerceAtLeast(150.dp),

        420.dp

    )

    val landscapeArtStartPad = safeStartInset + ((landscapeLeftPaneWidth - landscapeArtSize) / 2f).coerceAtLeast(12.dp)

    val landscapeArtEndPad = (screenWidth - landscapeArtStartPad - landscapeArtSize).coerceAtLeast(0.dp)

    val landscapeArtTopPad = ((screenHeight + landscapeTopBarClearance - navBarBottom - landscapeArtSize) / 2f).coerceAtLeast(landscapeTopBarClearance)



    // The expanded/zoomed artwork geometry is permanently disabled: the cover always uses the
    // normal rounded Now Playing card size and position.
    val isExpandedShow = false



    val artworkHeight by animateDpAsState(
        targetValue = when {
            fullBleedArtwork -> fullBleedArtworkHeight
            isExpandedShow -> if (isLandscape) screenHeight else immersiveArtworkHeight
            isLandscape -> landscapeArtSize
            else -> maxArtworkSize
        },
        animationSpec = activeCardAnimationSpec,
        label = "artwork_height"
    )

    val artworkWidth by animateDpAsState(
        targetValue = screenWidth,
        animationSpec = activeCardAnimationSpec,
        label = "artwork_width"
    )

    val artworkPaddingStart by animateDpAsState(
        targetValue = when {
            fullBleedArtwork -> 0.dp
            isExpandedShow -> 0.dp
            isLandscape -> landscapeArtStartPad
            else -> ((screenWidth - maxArtworkSize) / 2)
        },
        animationSpec = activeCardAnimationSpec,
        label = "artwork_padding_start"
    )

    val artworkPaddingEnd by animateDpAsState(
        targetValue = when {
            fullBleedArtwork -> 0.dp
            isExpandedShow -> 0.dp
            isLandscape -> landscapeArtEndPad
            else -> ((screenWidth - maxArtworkSize) / 2)
        },
        animationSpec = activeCardAnimationSpec,
        label = "artwork_padding_end"
    )

    val topPadding by animateDpAsState(
        targetValue = when {
            fullBleedArtwork -> 0.dp
            isExpandedShow -> 0.dp
            isLandscape -> landscapeArtTopPad
            else -> dynamicTopPadding
        },
        animationSpec = activeCardAnimationSpec,
        label = "top_padding"
    )

    val artworkRadius by animateDpAsState(
        targetValue = when {
            fullBleedArtwork -> 0.dp
            isExpandedShow -> 0.dp
            isLandscape -> 16.dp
            else -> 16.dp
        },
        animationSpec = activeCardAnimationSpec,
        label = "artwork_radius"
    )

    val borderAlpha by animateFloatAsState(
        targetValue = if (fullBleedArtwork || isExpandedShow || mainContentState.isLyricsOpen) 0f else 1f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "border_alpha"
    )

    val topHeaderAlpha by animateFloatAsState(

        targetValue = if (isImmersive) 0f else 1f,

        animationSpec = tween(durationMillis = 240, delayMillis = if (isImmersive) 180 else 0, easing = FastOutSlowInEasing),

        label = "top_header_alpha"

    )



    // Controls entry animation – already settled when unified morph drives position
    var controlsVisible by remember(useUnifiedMorphSlots) { mutableStateOf(useUnifiedMorphSlots) }

    val controlsOffsetY by animateFloatAsState(

        targetValue = if (controlsVisible) 0f else 28f,

        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),

        label = "controls_entry"

    )

    val controlsAlpha by animateFloatAsState(

        targetValue = if (controlsVisible) 1f else 0f,

        animationSpec = tween(durationMillis = 380, delayMillis = 80, easing = FastOutSlowInEasing),

        label = "controls_alpha"

    )



    // Removed entryBlur to prevent heavy GPU recalculations during shared transition



    LaunchedEffect(Unit) {

        controlsVisible = true

    }



    val densityForDrag = LocalDensity.current
    val screenHeightPxForDrag = with(densityForDrag) { screenHeight.toPx() }
    val dragTravelPx = computeComfortableDragTravelPx(
        screenHeightPx = screenHeightPxForDrag,
        density = densityForDrag.density,
        isLandscape = isLandscape
    )
    val playerRootCoordsHolder = remember { object { var value: LayoutCoordinates? = null } }

    SideEffect {
        deckState?.let { ds ->
            ds.lyricsAnimProgressProvider = lyricsAnimProgressProvider
            ds.canvasMinimizeProgressProvider = { canvasMinimizeProgress }
            ds.isLyricsOpen = mainContentState.isLyricsOpen
            ds.isCanvasMode = isCanvasMode
            ds.isAnyModalSheetOpen = mainContentState.showPlaylistSheet ||
                mainContentState.showQueueSheet ||
                mainContentState.showMenuSheet ||
                mainContentState.showAudioPipelineDialog
        }
    }

    CompositionLocalProvider(
        LocalHazeState provides localHazeState,
        LocalCanvasLiveHazeTick provides canvasFrameHolder.frameTickState,
        LocalPlayerMorphSettled provides isMorphSettledState,
    ) {

        with(sharedTransitionScope) {

        Box(

            modifier = Modifier

                .fillMaxSize()
                .onGloballyPositioned { playerRootCoordsHolder.value = it }
                .pointerInput(morphController, dragTravelPx, mainContentState.isLyricsOpen) {
                    if (mainContentState.isLyricsOpen) return@pointerInput
                    val velocityTracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    var accumulatedDrag = 0f
                    var startProgress = 1f
                    var dragActive = false
                    detectVerticalDragGestures(
                        onDragStart = {
                            val currentP = expansionProgressProvider()
                            val blocked = mainContentState.isLyricsOpen ||
                                mainContentState.showQueueSheet ||
                                mainContentState.showMenuSheet ||
                                mainContentState.showPlaylistSheet ||
                                mainContentState.showAudioPipelineDialog
                            if (currentP > 0.02f && !blocked) {
                                dragActive = true
                                accumulatedDrag = 0f
                                startProgress = currentP
                                velocityTracker.resetTracking()
                                morphController?.startDrag(
                                    morphController.activeEntryMode,
                                    fromExpanded = true
                                )
                            } else {
                                dragActive = false
                            }
                        },
                        onDragEnd = {
                            if (dragActive) {
                                val velocityY = velocityTracker.calculateVelocity().y
                                if (morphController != null) {
                                    morphController.releaseDrag(velocityY, coroutineScope, dragTravelPx)
                                } else if (onReleaseDragDown != null) {
                                    onReleaseDragDown(velocityY)
                                } else if (accumulatedDrag > 120f) {
                                    onBack()
                                }
                                dragActive = false
                            }
                        },
                        onDragCancel = {
                            if (dragActive) {
                                if (morphController != null) {
                                    morphController.releaseDrag(0f, coroutineScope, dragTravelPx)
                                } else {
                                    onReleaseDragDown?.invoke(0f)
                                }
                                dragActive = false
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (dragActive) {
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                accumulatedDrag += dragAmount
                                if (morphController != null) {
                                    morphController.dragByDelta(accumulatedDrag, dragTravelPx)
                                } else if (accumulatedDrag > 0f) {
                                    onDragDown?.invoke(accumulatedDrag)
                                }
                            }
                        }
                    )
                }

    ) {

        // Background (Artwork or Canvas)



        // 1. Full Screen Live Fluid Dynamic Gradient Background

        // AMOLED pure-black player: the live mesh / blurred artwork backdrop is disabled so the
        // player sits on true #000000 (kept as a constant so the behaviour is explicit and testable).
        val isLiveMeshActive = isLiveBackgroundEnabled && !AMOLED_PURE_BLACK_PLAYER_BACKDROP

        val allowMotionArt = allowAnimatedArtwork(showCanvas, isLyricsVisible, showCanvasInLyrics)
        val showFullScreenCanvas = allowMotionArt && prioritizeSpotifyCanvas && !isCurrentVideo && (isCanvasActive || (retainedCanvasUrl != null && canvasFadeAlpha > 0.05f) ||
            (mainContentState.xfadeState.isTransitioning && (isSpotifyCanvasUrl(mainContentState.xfadeState.outgoingCanvasUrlSnapshot) || isSpotifyCanvasUrl(mainContentState.xfadeState.incomingCanvasUrlSnapshot))))

        val landscapeImmersiveBlurTarget = if (isLandscape && isExpandedShow && !showFullScreenCanvas && !mainContentState.isLyricsOpen) 1f else 0f
        val landscapeImmersiveBlurAlpha by animateFloatAsState(
            targetValue = landscapeImmersiveBlurTarget,
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            label = "landscape_immersive_blur"
        )
        val landscapeBackingTarget = if (landscapeImmersiveBlurTarget > 0.5f) 1f else 0f
        val landscapeBackingAlpha by animateFloatAsState(
            targetValue = landscapeBackingTarget,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "landscape_immersive_backing"
        )



        // Continuous Haze Source Layer: Ensures localHazeState ALWAYS has real drawable pixels

        // (canvas frame when playing Spotify Canvas, or live mesh / artwork when not)

        // Defers frame rendering to Draw phase via drawWithContent so frame updates never trigger recomposition

        Box(

            modifier = Modifier

                .fillMaxSize()

                .backdropSource(
                    localHazeState,
                    retainPreview = true,
                    previewRefreshMs = 240L,
                    // Capture the frosted preview only during the expand/collapse morph on API 31+
                    // (where the settled header buttons use Haze). Pre-31 devices keep the preview
                    // path while settled because they have no native Haze blur to fall back to.
                    previewAllowed = {
                        (!isMorphSettledState.value || android.os.Build.VERSION.SDK_INT < 31) &&
                            !artworkInteractionActive.value
                    },
                )

                .graphicsLayer {
                    // The moving clip owns glass until the fullscreen background is ready to take over.
                    alpha = if (useUnifiedMorphSlots) FluidMorphCurve.transform(phaseProgress(expansionProgressProvider(), 0.40f, 0.87f)) else 1f
                }

                .drawWithContent {

                    @Suppress("UNUSED_VARIABLE") val liveTick = canvasFrameHolder.frameTick
                    val f = canvasFrameHolder.frame ?: canvasFrameHolder.previousFrame

                    val canvasAlpha = if (mainContentState.xfadeState.isTransitioning) {

                        val isOutCanvas = isSpotifyCanvasUrl(mainContentState.xfadeState.outgoingCanvasUrlSnapshot)

                        val isInCanvas = isSpotifyCanvasUrl(mainContentState.xfadeState.incomingCanvasUrlSnapshot)

                        when {

                            isOutCanvas && !isInCanvas -> (1f - transitionProgress).coerceIn(0f, 1f)

                            !isOutCanvas && isInCanvas -> transitionProgress.coerceIn(0f, 1f)

                            else -> 1f

                        }

                    } else canvasFadeAlpha



                    if (showFullScreenCanvas && f != null && canvasAlpha > 0.01f) {

                        if (canvasAlpha < 0.999f) {
                            drawContent()
                        }

                        drawImage(

                            image = f,

                            dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),

                            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,

                            alpha = canvasAlpha

                        )

                    } else {

                        drawContent()

                    }

                }

        ) {

            val isCanvasOpaqueCover = showFullScreenCanvas &&
                !mainContentState.xfadeState.isTransitioning &&
                canvasFrameHolder.frame != null &&
                canvasFadeAlpha >= 0.999f

            // This solid backing blends in with the fullscreen background deck.
            Spacer(modifier = Modifier.fillMaxSize().background(NocturneThemeColors.canvas))

            // Background is always drawn underneath so when canvas fades out, the live mesh/blur is seamlessly revealed

            val meshArtworkUri = resolveLiveMeshArtworkUri(
                isTransitioning = mainContentState.xfadeState.isTransitioning,
                transitionProgress = transitionProgress,
                incomingArtworkUri = mainContentState.xfadeState.incomingArtworkSnapshot
                    ?: crossfadeLiveState.incomingArtworkUri,
                currentArtworkUri = artworkUri,
            )

            if (isLiveMeshActive) {

                NonInlineBlock {
                    val isPlayerSurfaceVisible = !useUnifiedMorphSlots || (morphController?.isVisible == true)
                    val isMorphingOrDragging by remember(morphController) {
                        derivedStateOf {
                            morphController?.isDragging == true ||
                                (morphController?.isVisible == true && !morphController.isExpandedSettled)
                        }
                    }
                    com.nocturne.music.core.components.AnimatedMeshBackground(

                        artworkUri = meshArtworkUri,

                        modifier = Modifier.fillMaxSize(),

                        thermalStatus = thermalStatus,
                        isAnimating = !isMorphingOrDragging && com.nocturne.music.core.components.shouldAnimateMeshBackground(
                            isLiveBackgroundEnabled = isLiveMeshActive,
                            isPlaying = playbackState.isPlaying,
                            isReducedMotion = isReducedMotion,
                            isPlayerVisible = isPlayerSurfaceVisible,
                            isMorphingOrDragging = isMorphingOrDragging,
                            isOccludedByOpaqueCanvas = isCanvasOpaqueCover
                        )

                    )
                }

            } else if (!AMOLED_PURE_BLACK_PLAYER_BACKDROP && !meshArtworkUri.isNullOrEmpty()) {

                AsyncImage(

                    model = remember(meshArtworkUri) { buildBlurredBackgroundModel(context, meshArtworkUri) },

                    contentDescription = null,

                    contentScale = ContentScale.Crop,

                    modifier = Modifier

                        .fillMaxSize()

                        .blur(28.dp, BlurredEdgeTreatment.Unbounded)

                )

            }

            // Stationary full-screen artwork backing for Landscape Immersive Haze sampling (crossfades onto the live gradient)
            var settledLandscapeArtUri by remember { mutableStateOf<String?>(null) }
            if (!AMOLED_PURE_BLACK_PLAYER_BACKDROP && isLandscape && !showFullScreenCanvas) {
                val retainedArtUri = settledLandscapeArtUri?.takeIf { it.isNotEmpty() && it != artworkUri }
                if (!retainedArtUri.isNullOrEmpty() && landscapeBackingAlpha > 0.005f) {
                    AsyncImage(
                        model = remember(retainedArtUri) { buildArtworkModel(context, retainedArtUri) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = landscapeBackingAlpha }
                    )
                }
                if (!artworkUri.isNullOrEmpty()) {
                    AsyncImage(
                        model = remember(artworkUri) { buildArtworkModel(context, artworkUri) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onSuccess = { settledLandscapeArtUri = artworkUri },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = landscapeBackingAlpha }
                    )
                }
            }

            // Artwork-colour ambient background shared by Now Playing and Lyrics. Mounted once at
            // the player-surface level so its drift clock and palette survive the Now Playing <-> Lyrics
            // toggle without restarting or flipping colours. Colour gradients only (never the artwork
            // bitmap). Gated by playback/lifecycle/thermal/reduced-motion inside the composable.
            com.nocturne.music.core.components.AmbientArtworkBackground(
                artworkUri = meshArtworkUri,
                modifier = Modifier.fillMaxSize(),
                isAnimating = isMorphVisibleState.value &&
                    (playbackState.isPlaying || isEngineCrossfading),
                isReducedMotion = isReducedMotion,
                thermalStatus = thermalStatus,
                isOccludedByOpaqueCanvas = isCanvasOpaqueCover,
                driftPausedProvider = ambientDriftPausedProvider,
            )
        }



        // 1. Full-screen clear, sharp Canvas Video Background (Full-screen in main player mode when canvas active)

        if (showFullScreenCanvas) {

            val isTransitioning = mainContentState.xfadeState.isTransitioning

            val outCanvas = if (isTransitioning) {

                mainContentState.xfadeState.outgoingCanvasUrlSnapshot?.takeIf { isSpotifyCanvasUrl(it) }

            } else null

            val inCanvas = if (isTransitioning) {

                mainContentState.xfadeState.incomingCanvasUrlSnapshot?.takeIf { isSpotifyCanvasUrl(it) }

            } else null

            val currentUrl = currentCanvasUrl?.takeIf { isSpotifyCanvas }



            val activeCanvasList = when {

                isTransitioning && outCanvas != null && inCanvas != null -> {

                    val outAlphaProvider: () -> Float = {

                        if (!isIncomingCanvasRendered) 1f else (1f - transitionProgress).coerceIn(0f, 1f)

                    }

                    val inAlphaProvider: () -> Float = {

                        if (!isIncomingCanvasRendered) 0f else transitionProgress.coerceIn(0f, 1f)

                    }

                    listOf(

                        outCanvas to outAlphaProvider,

                        inCanvas to inAlphaProvider

                    )

                }

                isTransitioning && outCanvas != null -> {

                    listOf(outCanvas to { if (transitionProgress < 0.5f) 1f else (1f - (transitionProgress - 0.5f) * 2f).coerceIn(0f, 1f) })

                }

                isTransitioning && inCanvas != null -> {

                    listOf(inCanvas to { transitionProgress.coerceIn(0f, 1f) })

                }

                currentUrl != null -> {

                    listOf(currentUrl to {
                        val morphMix = if (useUnifiedMorphSlots) phaseProgress(expansionProgressProvider(), 0.20f, 0.75f) else 1f
                        canvasFadeAlpha * morphMix
                    })

                }

                else -> emptyList()

            }



            val isCanvasMorphReady by remember(useUnifiedMorphSlots) {
                derivedStateOf { !useUnifiedMorphSlots || expansionProgressProvider() > 0.80f }
            }
            for ((canvasUrl, alphaProvider) in activeCanvasList) {
                androidx.compose.runtime.key(canvasUrl) {
                    val isIncomingItem = (isTransitioning && canvasUrl == inCanvas)
                    CanvasArtworkPlayer(
                        url = canvasUrl,
                        isPlaying = playbackState.isPlaying && (if (useUnifiedMorphSlots) isCanvasMorphReady else isPlayerActive),
                        contentMode = CanvasContentMode.CROP,
                        presentationAlpha = alphaProvider,
                        onRenderedChanged = { isRendered ->
                            if (isRendered) {
                                if (isIncomingItem) {
                                    isIncomingCanvasRendered = true
                                    lastRenderedCanvasUrl = canvasUrl
                                }
                                if (canvasUrl == currentCanvasUrl) {
                                    isCurrentCanvasRendered = true
                                    lastRenderedCanvasUrl = canvasUrl
                                    canvasFrameHolder.previousFrame = null
                                }
                            }
                        },
                        onFrameCaptured = { capturedBitmap ->
                            if (useUnifiedMorphSlots && expansionProgressProvider() < 0.96f) return@CanvasArtworkPlayer
                            val canCapture = when {
                                isTransitioning && outCanvas != null && inCanvas != null -> {
                                    if (isIncomingItem) {
                                        transitionProgress >= 0.5f && isIncomingCanvasRendered
                                    } else {
                                        transitionProgress < 0.5f || !isIncomingCanvasRendered
                                    }
                                }
                                else -> true
                            }
                            if (canCapture) {
                                canvasFrameHolder.frame = capturedBitmap
                                canvasFrameHolder.frameTick++
                            }
                        },
                        onLightingCaptured = { lightingData ->
                            if (!useUnifiedMorphSlots || expansionProgressProvider() >= 0.96f) {
                                mainContentState.canvasLighting.update(lightingData)
                            }
                        },
                        refreshFrameEveryMs = canvasSampleMs,
                        frameCapturePx = 160,
                        pausedForTransition = false,
                        isLyricsOpen = effectiveLyricsOpen && !isCollapsingToDock,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val progress = lyricsAnimProgressProvider()
                                alpha = 1f
                                if (progress > 0.005f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                    val blurPx = progress * 48f
                                    renderEffect = androidx.compose.ui.graphics.BlurEffect(
                                        blurPx,
                                        blurPx,
                                        androidx.compose.ui.graphics.TileMode.Clamp
                                    )
                                } else {
                                    renderEffect = null
                                }
                            },
                    )
                }
            }

        }



        // 56% Lower Progressive Blur Deck

        // Covers the lower 56% when controls are expanded, smoothly fading out as controls minimize.

        val renderEffectBlurSupported = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

        // Keep mounted whenever showFullScreenCanvas is active (even while minimized or in lyrics)
        // so Haze's 48dp RenderEffect buffer stays warm across Portrait/Landscape toggles.
        if (showFullScreenCanvas) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(if (isLandscape) 0.74f else 0.56f)
                    .graphicsLayer {
                        val progress = lyricsAnimProgressProvider()
                        val morphAlpha = if (useUnifiedMorphSlots) phaseProgress(expansionProgressProvider(), 0.42f, 0.92f) else 1f
                        val rawAlpha = ((1f - canvasMinimizeProgress) * (1f - progress) * morphAlpha).coerceIn(0f, 1f)
                        alpha = rawAlpha.coerceAtLeast(0.004f)
                    }
                    .then(
                        if (renderEffectBlurSupported) {
                            Modifier.optimizedHazeEffect(
                                state = localHazeState,
                                style = HazeStyle(
                                    backgroundColor = NocturneThemeColors.canvas.copy(alpha = 0.35f),
                                    tints = emptyList(),
                                    blurRadius = 48.dp,
                                    noiseFactor = 0f,
                                    fallbackTint = HazeTint(Color.Transparent),
                                ),
                            ) {
                                val settled = isMorphSettledState.value
                                inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.33f)
                                blurEnabled = settled
                                canDrawArea = { settled }
                                mask = Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.28f to Color.Black,
                                    1.00f to Color.Black,
                                )
                            }
                        } else {
                            Modifier.background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.28f to Color.Black.copy(alpha = 0.50f),
                                    1.00f to Color.Black.copy(alpha = 0.75f),
                                )
                            )
                        }
                    )
            )
        }



        // 50% Video Dimming Layer while controls are active
        // Locked 1:1 to canvasMinimizeProgress & lyrics progress so it never desyncs from the 56% blur deck.
        if (showFullScreenCanvas) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val morphAlpha = if (useUnifiedMorphSlots) phaseProgress(expansionProgressProvider(), 0.38f, 0.92f) else 1f
                        val lp = lyricsAnimProgressProvider()
                        alpha = (0.5f * (1f - canvasMinimizeProgress) * (1f - lp) * morphAlpha).coerceIn(0f, 1f)
                    }
                    .background(NocturneThemeColors.canvas)
            )
        }

        if (showFullScreenCanvas && isLyricsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = lyricsAnimProgressProvider() }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.30f)
                            )
                        )
                    )
            )
        }



        // 2. Blurred Canvas Video Background is seamlessly handled by the unified Canvas layer above
        // with dynamic progressive blur (0.dp -> 60.dp) driven by lyricsAnimProgress



        // Subtle top atmospheric vignette so top bar controls remain legible over bright artwork

        if (!showFullScreenCanvas) {

            Box(

                modifier = Modifier

                    .fillMaxSize()

                    .background(

                        Brush.verticalGradient(

                            0.00f to Color.Black.copy(alpha = if (mainContentState.isLyricsOpen) 0.45f else 0.16f),

                            0.15f to Color.Black.copy(alpha = if (mainContentState.isLyricsOpen) 0.30f else 0.03f),

                            0.35f to Color.Transparent,

                            1.00f to Color.Transparent

                        )

                    )

            )

        }



        // Separate clean touch handlers for Canvas mode (minimizes to pill) and Artwork mode (expands card only)

        val onToggleCanvasImmersive: () -> Unit = {

            if (!mainContentState.isLyricsOpen) {

                mainContentState.isControlsHidden = !mainContentState.isControlsHidden

                mainContentState.interactionCounter++

            }

        }



        // Album artwork zoom-in removed: a single tap on the cover no longer expands it.
        val onToggleArtworkImmersive: () -> Unit = {
            mainContentState.isArtworkExpanded = false
        }



        // Background click area: ONLY active in Canvas immersive mode to toggle back to normal.

        // In normal mode, this background clickable is disabled so that tapping empty areas

        // below the music name or clicking buttons never accidentally triggers immersive mode.

        Box(

            modifier = Modifier

                .fillMaxSize()

                .then(

                    if (isCanvasMode && mainContentState.isControlsHidden && !mainContentState.isLyricsOpen) {

                        Modifier.clickable(

                            interactionSource = remember { MutableInteractionSource() },

                            indication = null,

                            enabled = true,

                            onClick = onToggleCanvasImmersive

                        )

                    } else Modifier

                )

        )



        // When Spotify Canvas is actively playing in full screen and lyrics are not open, fade out the square artwork box

        // Only hide the artwork box when canvas is visually active and rendered, preventing empty screen flashes

        val targetArtworkBoxAlpha = computeArtworkBoxTargetAlpha(
            isTransitioning = mainContentState.xfadeState.isTransitioning,
            outCanvasUrl = mainContentState.xfadeState.outgoingCanvasUrlSnapshot,
            inCanvasUrl = mainContentState.xfadeState.incomingCanvasUrlSnapshot,
            progress = transitionProgress,
            isCanvasVisuallyActive = isCanvasVisuallyActive && !mainContentState.isLyricsOpen,
            canvasFadeAlpha = canvasFadeAlpha,
            isPlayerOpenSettled = isPlayerOpenSettled
        )

        val artworkBoxAlpha = targetArtworkBoxAlpha.coerceIn(0f, 1f)
        // Artwork fades out in place while Lyrics opens and fades back in when they close; it
        // never moves, scales, rotates or becomes a backdrop.
        val artworkLyricsFadeProvider: () -> Float = {
            (1f - phaseProgress(lyricsAnimProgressProvider(), 0f, 0.55f)).coerceIn(0f, 1f)
        }

        

        // Keep PlayerArtworkCard skippable on track changes: every callback/config is remembered
        // and reads the latest values through State delegates, so playbackState updates in
        // PlayerScreen do not recompose the whole artwork/gesture stack at slide start.
        val latestArtworkAlphaProvider by rememberUpdatedState(artworkAlphaProvider)
        val latestArtworkLyricsFadeProvider by rememberUpdatedState(artworkLyricsFadeProvider)
        val latestOnArtworkBoundsChanged by rememberUpdatedState(onArtworkBoundsChanged)
        val latestExpansionProgressProvider by rememberUpdatedState(expansionProgressProvider)
        val latestMorphStartRectProvider by rememberUpdatedState(morphStartRectProvider)
        val latestOnToggleCanvasImmersive by rememberUpdatedState(onToggleCanvasImmersive)
        val latestOnToggleArtworkImmersive by rememberUpdatedState(onToggleArtworkImmersive)
        val latestTriggerTrackChange by rememberUpdatedState(triggerTrackChange)
        val latestOnNext by rememberUpdatedState(onNext)
        val latestOnPrevious by rememberUpdatedState(onPrevious)
        val latestOnSwipePrevious by rememberUpdatedState(onSwipePrevious)
        val latestOnSeek by rememberUpdatedState(onSeek)
        val latestDurationMs by rememberUpdatedState(playbackState.duration)
        val latestPositionFlow by rememberUpdatedState(currentPositionFlow)
        val artworkMorphConfig = remember(morphController, useUnifiedMorphSlots, isArtworkTransitioning) {
            PlayerArtworkMorphConfig(
                isArtworkTransitioning = isArtworkTransitioning,
                artworkAlphaProvider = { (latestArtworkAlphaProvider?.invoke() ?: 1f) * latestArtworkLyricsFadeProvider() },
                onArtworkBoundsChanged = if (onArtworkBoundsChanged != null) {
                    { rect -> latestOnArtworkBoundsChanged?.invoke(rect) }
                } else null,
                useUnifiedMorphSlots = useUnifiedMorphSlots,
                expansionProgressProvider = { latestExpansionProgressProvider() },
                isCircleEntryProvider = { morphController?.activeEntryMode == MiniPlayerEntryMode.CIRCLE },
                morphStartRectProvider = if (morphStartRectProvider != null) {
                    { latestMorphStartRectProvider?.invoke() ?: androidx.compose.ui.geometry.Rect.Zero }
                } else null,
                kineticHeroMorphProvider = null,
                timelineBackdropMorphProvider = null,
                isPlayerVisibleProvider = { isMorphVisibleState.value },
            )
        }
        val artworkCardToggleCanvas = remember { { latestOnToggleCanvasImmersive() } }
        val artworkCardToggleArtwork = remember { { latestOnToggleArtworkImmersive() } }
        val artworkCardSwipeNext = remember { { latestTriggerTrackChange(1, true, latestOnNext) } }
        val artworkCardSwipePrevious = remember { { latestTriggerTrackChange(-1, true, latestOnSwipePrevious ?: latestOnPrevious) } }
        val artworkCardButtonNext = remember { { latestTriggerTrackChange(1, false, latestOnNext) } }
        val artworkCardButtonPrevious = remember { { latestTriggerTrackChange(-1, false, latestOnPrevious) } }
        val artworkCardPositionProvider = remember { { latestPositionFlow.value } }
        val artworkCardDurationProvider = remember { { latestDurationMs } }
        val artworkCardSeekTo = remember { { targetMs: Long -> latestOnSeek(targetMs) } }

        // Artwork Box Container: Handles animated dimensions, expanding in immersive mode and shrinking for lyrics
        NonInlineBlock {
            PlayerArtworkCard(
                hazeState = localHazeState,
                geometry = PlayerArtworkGeometry(
                    topPadding = topPadding,
                    artworkWidth = artworkWidth,
                    artworkHeight = artworkHeight,
                    artworkPaddingStart = artworkPaddingStart,
                    artworkPaddingEnd = artworkPaddingEnd,
                    artworkRadius = artworkRadius,
                    artworkBoxAlpha = artworkBoxAlpha,
                    borderAlpha = borderAlpha,
                    transitionProgress = transitionProgress,
                    screenWidthDp = screenWidth,
                    isLandscape = isLandscape,
                    isLyricsOpen = effectiveLyricsOpen && !isCollapsingToDock,
                    lyricsBlur = lyricsBlur,
                    fullBleedArtwork = fullBleedArtwork,
                ),
                mediaConfigState = rememberUpdatedState(
                    PlayerArtworkMediaConfig(
                        artworkUri = artworkUri,
                        currentTitle = currentTitle,
                        trackId = currentTrackKey,
                        previousTrack = artworkNeighbors.previous,
                        nextTrack = artworkNeighbors.next,
                        isCanvasMode = isCanvasMode,
                        fullResolution = false,
                        albumArtworkQuery = currentAlbumArtworkQuery,
                    )
                ),
                isCanvasMode = isCanvasMode,
                interactionActiveState = artworkInteractionActive,
                morphConfig = artworkMorphConfig,
                onToggleCanvasImmersive = artworkCardToggleCanvas,
                onToggleArtworkImmersive = artworkCardToggleArtwork,
                buttonSlideRequests = remember(artworkButtonSlideRequests) { ArtworkButtonSlides(artworkButtonSlideRequests) },
                currentPositionProvider = artworkCardPositionProvider,
                durationMsProvider = artworkCardDurationProvider,
                onSeekTo = artworkCardSeekTo,
                onSwipeNext = artworkCardSwipeNext,
                onSwipePrevious = artworkCardSwipePrevious,
                onButtonSlideNext = artworkCardButtonNext,
                onButtonSlidePrevious = artworkCardButtonPrevious,
                swipeTransitionState = swipeTrackTransition,
            )
        }

        if (fullBleedArtwork) {
            // Smooth artwork-to-background dissolution: the lower part of the full-bleed cover
            // fades into the artwork-derived ambient palette, and this tinted scrim keeps the
            // metadata, timeline and transport controls legible over bright covers.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .graphicsLayer {
                        val settle = if (useUnifiedMorphSlots) {
                            FluidMorphCurve.transform(phaseProgress(expansionProgressProvider(), 0.55f, 0.95f))
                        } else 1f
                        val lyricsFade = 1f - phaseProgress(lyricsAnimProgressProvider(), 0f, 0.55f)
                        alpha = (settle * artworkBoxAlpha * lyricsFade).coerceIn(0f, 1f)
                    }
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.42f),
                            0.06f to Color.Black.copy(alpha = 0.26f),
                            0.13f to Color.Black.copy(alpha = 0.06f),
                            0.21f to Color.Transparent,
                            0.42f to Color.Transparent,
                            0.54f to Color.Black.copy(alpha = 0.10f),
                            0.66f to Color.Black.copy(alpha = 0.24f),
                            0.78f to Color.Black.copy(alpha = 0.38f),
                            0.90f to Color.Black.copy(alpha = 0.48f),
                            1.00f to Color.Black.copy(alpha = 0.56f),
                        )
                    )
            )
        }

        // Landscape Immersive Elements-Area Live Frosted Blur + Scrim (Music Image)
        if (isLandscape && !showFullScreenCanvas) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.62f)
                    .fillMaxHeight()
                    .zIndex(2f)
                    .graphicsLayer {
                        val reveal = resolveLandscapeImmersiveBlurReveal(
                            immersiveBlurAlpha = landscapeImmersiveBlurAlpha,
                            lyricsAnimProgress = lyricsAnimProgressProvider(),
                        )
                        // Binary alpha prevents HWUI RenderEffect strobing; slide offscreen on toggle instead of fading RenderEffect alpha.
                        alpha = if (reveal > 0.002f) 1f else 0f
                        translationX = size.width * (1f - reveal)
                    }
                    .then(
                        if (renderEffectBlurSupported) {
                            Modifier.optimizedHazeEffect(
                                state = localHazeState,
                                style = HazeStyle(
                                    backgroundColor = NocturneThemeColors.canvas.copy(alpha = 0.35f),
                                    tints = emptyList(),
                                    blurRadius = 48.dp,
                                    noiseFactor = 0f,
                                    fallbackTint = HazeTint(Color.Transparent),
                                ),
                            ) {
                                val settled = isMorphSettledState.value
                                inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.5f)
                                blurEnabled = settled
                                canDrawArea = { settled }
                                mask = Brush.horizontalGradient(
                                    0.00f to Color.Transparent,
                                    0.26f to Color.Black,
                                    1.00f to Color.Black,
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.24f to Color.Black.copy(alpha = 0.48f),
                            1.00f to Color.Black.copy(alpha = 0.72f),
                        )
                    )
            )
        }





        // FULLSCREEN NOCTURNE LYRICS (True Edge-to-Edge with no insets gaps!)
        val showBlurredCanvas = showFullScreenCanvas && isCanvasActive && isLyricsVisible && !isVisualTransitionActive

        if (lyricsStyle == LyricsStyleNormalizer.ASTEL_STYLE && isLyricsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(14f)
                    .graphicsLayer {
                        val progress = lyricsAnimProgressProvider()
                        alpha = progress
                        translationY = if (isReducedMotion) 0f else (size.height * 0.12f * (1f - progress))
                    }
            ) {

                NeonRainLyricsComponent(

                    lyrics = if (mainContentState.activeLyricsSlot == 0) mainContentState.slot0Lyrics else mainContentState.slot1Lyrics,

                    playbackState = playbackState,

                    currentPositionFlow = currentPositionFlow,

                    isLyricsOpen = effectiveLyricsOpen && !isCollapsingToDock,

                    artworkUri = if (mainContentState.xfadeState.isTransitioning) (mainContentState.xfadeState.outgoingArtworkSnapshot ?: artworkUri) else artworkUri,

                    showBlurredCanvas = showBlurredCanvas,

                    canvasPlayer = canvasPlayer,

                    onSeek = onSeek,

                    lyricsBlur = lyricsBlur,

                    syncedLyrics = syncedLyrics,

                    prioritizeSyllableSync = prioritizeSyllableSync,

                    modifier = Modifier.fillMaxSize(),

                    isTransitioning = mainContentState.xfadeState.isTransitioning,

                    transitionProgress = transitionProgress,

                    activeSlot = mainContentState.activeLyricsSlot,

                    slot0Lyrics = mainContentState.slot0Lyrics,

                    slot1Lyrics = mainContentState.slot1Lyrics,

                    outgoingLyrics = if (mainContentState.activeLyricsSlot == 0) mainContentState.slot0Lyrics else mainContentState.slot1Lyrics,

                    incomingLyrics = if (mainContentState.activeLyricsSlot == 0) mainContentState.slot1Lyrics else mainContentState.slot0Lyrics,

                    nextArtworkUri = if (mainContentState.xfadeState.isTransitioning) (mainContentState.xfadeState.incomingArtworkSnapshot ?: crossfadeLiveState.incomingArtworkUri) else null,

                    nextPositionFlow = mainContentState.nextPositionFlow

                )



                // Universal LyricsProviderPill

                val currentLyricsSource by actionViewModel.currentLyricsSource.collectAsStateWithLifecycle()

                val currentDisplaySource by actionViewModel.currentDisplaySource.collectAsStateWithLifecycle()

                val lyricsProviderStates by actionViewModel.lyricsProviderStates.collectAsStateWithLifecycle()

                var isNocturneProviderExpanded by remember { mutableStateOf(false) }

                if (isNocturneProviderExpanded) {

                    Box(

                        modifier = Modifier

                            .fillMaxSize()

                            .clickable(

                                interactionSource = remember { MutableInteractionSource() },

                                indication = null,

                                onClick = { isNocturneProviderExpanded = false }

                            )

                            .zIndex(19f)

                    )

                }

                Box(

                    modifier = Modifier

                        .align(Alignment.BottomCenter)

                        .navigationBarsPadding()

                        .landscapeSafeHorizontalPadding()

                        .padding(bottom = if (isLandscape) 12.dp else 24.dp)

                        .zIndex(20f)

                ) {

                    LyricsProviderPill(

                        currentSource = currentLyricsSource,

                        displaySource = currentDisplaySource,

                        states = lyricsProviderStates,

                        isExpanded = isNocturneProviderExpanded,

                        isLoading = isLyricsLoading,

                        onExpandedChange = { isNocturneProviderExpanded = it },

                        onSelectSource = actionViewModel::selectLyricsProvider,

                        onRefreshAll = actionViewModel::refreshLyricsSearch,

                        artworkUri = artworkUri,

                        hazeState = hazeState

                    )

                }

            }

        } else if ((lyricsStyle == LyricsStyleNormalizer.KINETIC || lyricsStyle == LyricsStyleNormalizer.TIMELINE) && isLyricsVisible) {
            val currentLyricsSource by actionViewModel.currentLyricsSource.collectAsStateWithLifecycle()
            val currentDisplaySource by actionViewModel.currentDisplaySource.collectAsStateWithLifecycle()
            val lyricsProviderStates by actionViewModel.lyricsProviderStates.collectAsStateWithLifecycle()

            val useIncomingEdgeSlot = mainContentState.xfadeState.isTransitioning && transitionProgress >= 0.45f
            val activeEdgeSlot = if (useIncomingEdgeSlot) {
                1 - mainContentState.activeLyricsSlot
            } else {
                mainContentState.activeLyricsSlot
            }
            val edgeLyrics = if (activeEdgeSlot == 0) mainContentState.slot0Lyrics else mainContentState.slot1Lyrics
            val edgePosFlow = if (activeEdgeSlot == 0) mainContentState.slot0PositionFlow else mainContentState.slot1PositionFlow
            val fallbackArt = currentMediaItem?.mediaMetadata?.originalArtworkUriString()
            val edgeTrackKey = if (mainContentState.xfadeState.isTransitioning) {
                if (useIncomingEdgeSlot) {
                    mainContentState.xfadeState.incomingTrackIdSnapshot ?: playbackState.nowPlaying.mediaId ?: currentMediaItem?.mediaId
                } else {
                    mainContentState.xfadeState.outgoingTrackIdSnapshot ?: playbackState.nowPlaying.mediaId ?: currentMediaItem?.mediaId
                }
            } else {
                playbackState.nowPlaying.mediaId ?: currentMediaItem?.mediaId ?: fallbackArt
            }
            val edgeArtworkUri = if (mainContentState.xfadeState.isTransitioning) {
                if (useIncomingEdgeSlot) {
                    mainContentState.xfadeState.incomingArtworkSnapshot ?: crossfadeLiveState.incomingArtworkUri ?: fallbackArt
                } else {
                    mainContentState.xfadeState.outgoingArtworkSnapshot ?: fallbackArt
                }
            } else {
                fallbackArt
            }

            if (lyricsStyle == LyricsStyleNormalizer.KINETIC) {
                KineticLyricsView(
                    lyrics = edgeLyrics,
                    currentPositionFlow = edgePosFlow,
                    playbackState = playbackState,
                    onSeek = onSeek,
                    artworkUri = edgeArtworkUri,
                    lyricsBlur = lyricsBlur,
                    syncedLyrics = syncedLyrics,
                    currentSource = currentLyricsSource,
                    displaySource = currentDisplaySource,
                    isLoading = isLyricsLoading && edgeLyrics.isEmpty(),
                    lyricsProviderStates = lyricsProviderStates,
                    onSelectLyricsProvider = actionViewModel::selectLyricsProvider,
                    onRefreshLyricsProviders = actionViewModel::refreshLyricsSearch,
                    hazeState = localHazeState,
                    trackKey = edgeTrackKey,
                    openProgressProvider = lyricsAnimProgressProvider,
                    drawAmbientWash = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(14f)
                )
            } else {
                TimelineLyricsView(
                    lyrics = edgeLyrics,
                    currentPositionFlow = edgePosFlow,
                    playbackState = playbackState,
                    onSeek = onSeek,
                    artworkUri = edgeArtworkUri,
                    lyricsBlur = lyricsBlur,
                    syncedLyrics = syncedLyrics,
                    currentSource = currentLyricsSource,
                    displaySource = currentDisplaySource,
                    isLoading = isLyricsLoading && edgeLyrics.isEmpty(),
                    lyricsProviderStates = lyricsProviderStates,
                    onSelectLyricsProvider = actionViewModel::selectLyricsProvider,
                    onRefreshLyricsProviders = actionViewModel::refreshLyricsSearch,
                    hazeState = localHazeState,
                    trackKey = edgeTrackKey,
                    trackDurationMs = playbackState.duration,
                    openProgressProvider = lyricsAnimProgressProvider,
                    drawOwnArtworkBackground = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(14f)
                )
            }
        }



        // LAYER 2: Foreground UI (TopBar + Controls)

        Box(

            modifier = Modifier

                .fillMaxSize()

                // The fading shared deck can still participate in hit testing at alpha zero.
                .zIndex(if (mainContentState.isLyricsOpen || isLyricsVisible) 17f else 15f)

                .navigationBarsPadding()

                .animatedStatusBarsPadding()

        ) {

            val canvasTopAlpha = (1f - canvasMinimizeProgress).coerceIn(0f, 1f)

            val effectiveTopAlpha = if (mainContentState.isLyricsOpen) {

                1f

            } else if (isCanvasMode) {

                canvasTopAlpha

            } else {

                topHeaderAlpha

            }

            val effectiveTopOffsetY = if (isCanvasMode && !mainContentState.isLyricsOpen) (-16.dp * canvasMinimizeProgress) else 0.dp

            val isLayer2Interactive by remember {
                derivedStateOf { !useUnifiedMorphSlots || expansionProgressProvider() > 0.55f }
            }

            val isTopBarInteractive = if (!isLayer2Interactive) {
                false
            } else if (mainContentState.isLyricsOpen) {

                true

            } else if (isCanvasMode) {

                canvasMinimizeProgress < 0.2f

            } else {

                !mainContentState.isArtworkExpanded && topHeaderAlpha > 0.8f

            }



            // Top bar (floating at the top)

            Box(

                modifier = Modifier

                    .fillMaxWidth()

                    .landscapeSafeHorizontalPadding()

                    .padding(horizontal = if (isLandscape) 20.dp else 28.dp)

                    .height(if (isLandscape) 56.dp else 72.dp)

                    .align(Alignment.TopCenter)

                    .zIndex(20f)

                    .graphicsLayer {

                        val topReveal = if (useUnifiedMorphSlots) FluidMorphCurve.transform(phaseProgress(expansionProgressProvider(), 0.30f, 0.86f)) else 1f
                        alpha = effectiveTopAlpha * topReveal

                        translationY = effectiveTopOffsetY.toPx() + if (useUnifiedMorphSlots) 18.dp.toPx() * (1f - topReveal) else 0f

                    }

            ) {

                // Keep the tap target stationary while the glass face animates.
                val lyricsStillFading by remember(lyricsAnimProgressProvider) {
                    derivedStateOf { lyricsAnimProgressProvider() > 0.01f }
                }
                val lyricsOpen = mainContentState.isLyricsOpen
                val headerActionEnabled = isTopBarInteractive && (lyricsOpen || !lyricsStillFading)
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Down-chevron collapse button and its circular container were removed from
                    // Now Playing. Only the existing lyrics Close control keeps this top-left slot
                    // while lyrics are open, leaving lyrics controls and spacing unchanged.
                    if (lyricsOpen) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = if (lyricsOpen) "Close Lyrics" else "Back"
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = headerActionEnabled,
                                role = Role.Button,
                                onClick = {
                                    mainContentState.interactionCounter++
                                    if (mainContentState.isLyricsOpen) {
                                        mainContentState.isLyricsOpen = false
                                    } else if (!lyricsOpen && !lyricsStillFading) {
                                        onBack()
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .pressableScale(enabled = headerActionEnabled)
                                .clip(CircleShape)
                                .then(
                                    if (useUnifiedMorphSlots) Modifier.playerActionFrost(localHazeState)
                                    else Modifier.then(
                                    Modifier.optimizedHazeEffect(
                                        state = localHazeState,
                                        style = HazeStyle(
                                            backgroundColor = Color.Transparent,
                                            tints = listOf(HazeTint(Color.White.copy(alpha = 0.08f))),
                                            blurRadius = 24.dp,
                                            noiseFactor = 0f,
                                            fallbackTint = HazeTint(Color.Transparent)
                                        )
                                    ) {
                                        val settled = isMorphSettledState.value
                                        inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.5f)
                                        blurEnabled = settled
                                        canDrawArea = { settled }
                                    }
                                )
                                .background(Color.Black.copy(alpha = 0.24f), CircleShape)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Subtle dark lens keeps the collapse/close glyph readable over white artwork.
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.28f))
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    }


                    // Translate Button positioned near the X button

                    LyricsTranslateButton(

                        st = mainContentState,

                        fallbackLyrics = lyrics,

                        mediaId = currentMediaItem?.mediaId,

                        actionViewModel = actionViewModel,

                        coroutineScope = coroutineScope

                    )

                }

                

                

            }

            

            val requestAnimatedSkip: (Int, () -> Unit) -> Unit = { direction, skipAction ->
                val neighbor = if (direction > 0) artworkNeighbors.next else artworkNeighbors.previous
                // Previous button keeps its standard restart-past-3s behavior: a restart has no
                // incoming track to slide in, so it runs directly instead of sliding to a neighbour.
                // A rapid second Previous press is PlaybackController's "go to previous entry" path.
                val nowMs = android.os.SystemClock.uptimeMillis()
                val rapidPrevious = direction < 0 && nowMs - lastPreviousButtonPressMs < 1_200L
                if (direction < 0) lastPreviousButtonPressMs = nowMs
                val previousRestartsOnly = direction < 0 &&
                    !rapidPrevious &&
                    !shouldAnimatePreviousButtonSkip(currentPositionFlow.value, isEngineCrossfading)
                val canAnimate = neighbor != null &&
                    !previousRestartsOnly &&
                    !mainContentState.isLyricsOpen &&
                    !isCanvasMode &&
                    artworkBoxAlpha > 0.5f &&
                    !mainContentState.xfadeState.isTransitioning
                if (canAnimate) {
                    artworkButtonSlideNonce += 1L
                    val request = ArtworkButtonSlideRequest(direction, artworkButtonSlideNonce)
                    artworkButtonSlideRequests = (artworkButtonSlideRequests + request).takeLast(8)
                } else {
                    skipAction()
                }
            }

            val latestPmcPlayPause by rememberUpdatedState(onPlayPause)
            val latestPmcShuffle by rememberUpdatedState(onShuffleClick)
            val latestPmcRepeat by rememberUpdatedState(onRepeatClick)
            val latestPmcArtistClick by rememberUpdatedState(onArtistClick)
            val latestPmcAlbumClick by rememberUpdatedState(onAlbumClick)
            val latestPmcStartSleep by rememberUpdatedState(onStartSleepTimer)
            val latestPmcStartSleepEnd by rememberUpdatedState(onStartSleepTimerEndOfTrack)
            val latestPmcCancelSleep by rememberUpdatedState(onCancelSleepTimer)
            val latestPmcLyricsAnim by rememberUpdatedState(lyricsAnimProgressProvider)
            val latestPmcExpansion by rememberUpdatedState(expansionProgressProvider)
            val latestPmcRequestSkip by rememberUpdatedState(requestAnimatedSkip)
            val stablePmcWake: () -> Unit = remember {
                {
                    mainContentState.isControlsHidden = false
                    mainContentState.interactionCounter++
                }
            }
            val stablePmcCanvasTick: () -> Int = remember { { canvasFrameHolder.frameTick } }
            val stablePmcNext = remember { { latestPmcRequestSkip(1, latestOnNext) } }
            val stablePmcPrevious = remember { { latestPmcRequestSkip(-1, latestOnPrevious) } }
            val stablePmcPlayPause = remember { { latestPmcPlayPause() } }
            val stablePmcShuffle = remember { { latestPmcShuffle() } }
            val stablePmcRepeat = remember { { latestPmcRepeat() } }
            val stablePmcSeek = remember { { pos: Long -> latestOnSeek(pos) } }
            val stablePmcArtistClick = remember { { target: String -> latestPmcArtistClick(target) } }
            val stablePmcAlbumClick: ((String) -> Unit)? = if (onAlbumClick != null) {
                remember { { id: String -> latestPmcAlbumClick?.invoke(id) } }
            } else null
            val stablePmcStartSleep = remember { { ms: Long -> latestPmcStartSleep(ms) } }
            val stablePmcStartSleepEnd = remember { { latestPmcStartSleepEnd() } }
            val stablePmcCancelSleep = remember { { latestPmcCancelSleep() } }
            val stablePmcLyricsAnim = remember { { latestPmcLyricsAnim() } }
            val stablePmcExpansion = remember { { latestPmcExpansion() } }
            val stablePmcCircleEntry = remember(morphController) {
                { morphController?.activeEntryMode == MiniPlayerEntryMode.CIRCLE }
            }
            val stablePmcRootCoords = remember { { playerRootCoordsHolder.value } }
            PlayerMainContent(

                st = mainContentState,

                hazeState = localHazeState,

                playbackStateState = rememberUpdatedState(playbackState),

                currentPositionFlow = currentPositionFlow,

                lyricsStyle = lyricsStyle,

                lyricsBlur = lyricsBlur,

                isLyricsLoading = isLyricsLoading,

                showBlurredCanvas = showBlurredCanvas,

                controlsOffsetY = controlsOffsetY,

                controlsAlpha = controlsAlpha,

                crossfadeLiveState = crossfadeLiveState,

                isImmersive = isImmersive,

                isCanvasActive = isCanvasActive,

                isCanvasMode = isCanvasMode,

                isCanvasMinimized = isCanvasMinimized,

                canvasMinimizeProgress = canvasMinimizeProgress,

                canvasFrameTickProvider = stablePmcCanvasTick,

                onWakeControls = stablePmcWake,

                onToggleCanvasImmersive = artworkCardToggleCanvas,

                onToggleArtworkImmersive = artworkCardToggleArtwork,

                onNext = stablePmcNext,

                onPrevious = stablePmcPrevious,

                onPlayPause = stablePmcPlayPause,

                onShuffleClick = stablePmcShuffle,

                onRepeatClick = stablePmcRepeat,

                transitionProgress = transitionProgress,

                lyricsAnimProgressProvider = stablePmcLyricsAnim,
                isLyricsVisible = isLyricsVisible,

                onSeek = stablePmcSeek,

                onArtistClick = stablePmcArtistClick,

                onAlbumClick = stablePmcAlbumClick,

                onStartSleepTimer = stablePmcStartSleep,

                onStartSleepTimerEndOfTrack = stablePmcStartSleepEnd,

                onCancelSleepTimer = stablePmcCancelSleep,
                isReducedMotion = isReducedMotion,
                isPlayerVisible = if (useUnifiedMorphSlots) true else isPlayerActive,
                useUnifiedMorphSlots = useUnifiedMorphSlots,
                expansionProgressProvider = stablePmcExpansion,
                isCircleEntryProvider = stablePmcCircleEntry,
                targetCoordinates = targetCoordinates,
                deckState = deckState,
                playerRootCoordsProvider = stablePmcRootCoords,
                swipeTrackTransition = swipeTrackTransition,
                actionViewModel = actionViewModel

            )

        } // closes top-level Column

        if (sharedControlsOverlay != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(16f)
            ) {
                sharedControlsOverlay()
            }
        }

        PlayerAlertBanner(
            mainContentState = mainContentState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(30f)
        )

    } // closes Box

    } // closes with(sharedTransitionScope)



    KeepAliveWhileDialogActive(visible = mainContentState.showPlaylistSheet) {
        PlayerAddToPlaylistDialog(
            visible = mainContentState.showPlaylistSheet,
            onDismiss = { mainContentState.showPlaylistSheet = false },
            hazeState = localHazeState,
            currentMediaItem = currentMediaItem,
            actionViewModel = actionViewModel,
            onAlert = mainContentState::showAlert,
            liquidSourceBounds = mainContentState.playlistTriggerBounds,
            onLiquidTriggerAlpha = { mainContentState.playlistTriggerAlpha = it }
        )
    }

    KeepAliveWhileDialogActive(visible = mainContentState.showMenuSheet) {
        PlayerMenuSheetDialog(
            showMenuSheet = mainContentState.showMenuSheet,
            onDismiss = { mainContentState.showMenuSheet = false },
            hazeState = localHazeState,
            playbackState = playbackState,
            sleepTimerRemainingMsFlow = sleepTimerRemainingMsFlow,
            currentMediaItem = currentMediaItem,
            onStartSleepTimer = onStartSleepTimer,
            onStartSleepTimerEndOfTrack = onStartSleepTimerEndOfTrack,
            onCancelSleepTimer = onCancelSleepTimer,
            onShuffleClick = onShuffleClick,
            onRepeatClick = onRepeatClick,
            actionViewModel = actionViewModel,
            onAlert = mainContentState::showAlert,
            liquidSourceBounds = mainContentState.menuTriggerBounds,
            onLiquidTriggerAlpha = { mainContentState.menuTriggerAlpha = it }
        )
    }

    KeepAliveWhileDialogActive(visible = mainContentState.showQueueSheet) {
        PlayerQueueSheetDialog(
            showQueueSheet = mainContentState.showQueueSheet,
            onDismiss = { mainContentState.showQueueSheet = false },
            hazeState = localHazeState,
            playbackState = playbackState,
            onSkipToQueueItem = onSkipToQueueItem,
            onMoveQueueItem = onMoveQueueItem,
            onRemoveQueueItem = onRemoveQueueItem,
            liquidSourceBounds = mainContentState.queueTriggerBounds,
            onLiquidTriggerAlpha = { mainContentState.queueTriggerAlpha = it }
        )
    }

    }

} // closes PlayerScreen fun (restored after queue-dialog extraction)

@Composable
private fun KeepAliveWhileDialogActive(
    visible: Boolean,
    exitGraceMs: Long = 500L,
    content: @Composable () -> Unit,
) {
    var keepAlive by remember { mutableStateOf(visible) }
    if (visible && !keepAlive) {
        keepAlive = true
    }
    if (keepAlive) {
        LaunchedEffect(visible) {
            if (!visible) {
                delay(exitGraceMs)
                keepAlive = false
            }
        }
        content()
    }
}



internal data class QueueUiEntry(
    val key: String,
    val timelineIndex: Int,
    val mediaItem: androidx.media3.common.MediaItem,
)

/**
 * Builds invariant occurrence-disambiguated keys (`mediaId#occ`) across a section of queue indices
 * so duplicate tracks never collide or recreate Compose rows while dragging.
 */
internal fun <T> buildQueueSectionEntries(
    queueItems: List<T>,
    indices: Iterable<Int>,
    idOf: (T) -> String,
): List<Triple<String, Int, T>> {
    val seenCounts = HashMap<String, Int>()
    val result = mutableListOf<Triple<String, Int, T>>()
    for (idx in indices) {
        val item = queueItems.getOrNull(idx) ?: continue
        val rawId = idOf(item)
        val occ = seenCounts[rawId] ?: 0
        seenCounts[rawId] = occ + 1
        result.add(Triple("$rawId#$occ", idx, item))
    }
    return result
}

internal fun buildQueueMediaEntries(
    queueItems: List<androidx.media3.common.MediaItem>,
    indices: Iterable<Int>,
): List<QueueUiEntry> =
    buildQueueSectionEntries(queueItems, indices) { it.queueEntryId() }
        .map { (key, idx, item) -> QueueUiEntry(key, idx, item) }

internal fun computeQueueEdgeScrollFactor(
    pointerY: Float,
    listHeight: Float,
    edgeZonePx: Float,
    canScrollUp: Boolean,
    canScrollDown: Boolean,
): Float {
    if (!pointerY.isFinite() || listHeight <= 1f || edgeZonePx <= 1f) return 0f
    return when {
        pointerY < edgeZonePx && canScrollUp -> -((edgeZonePx - pointerY.coerceAtLeast(0f)) / edgeZonePx).coerceIn(0f, 1f)
        pointerY > (listHeight - edgeZonePx) && canScrollDown -> ((pointerY - (listHeight - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
        else -> 0f
    }
}

/**
 * Checks whether the dragged item's live visual center crossed an adjacent visible neighbor midpoint
 * and returns `(targetPos, adjustedDragOffsetDelta)`.
 */
internal fun findQueueSwapStep(
    draggedOffset: Float,
    draggedSize: Float,
    dragDeltaY: Float,
    currentPos: Int,
    itemKeys: List<String>,
    visibleBounds: Map<String, Pair<Float, Float>>,
): Pair<Int, Float>? {
    if (currentPos !in itemKeys.indices) return null
    val visualCenterY = draggedOffset + dragDeltaY + (draggedSize * 0.5f)
    if (dragDeltaY > 0f && currentPos < itemKeys.lastIndex) {
        val nextKey = itemKeys[currentPos + 1]
        val next = visibleBounds[nextKey] ?: return null
        // Skip until LazyColumn re-measures updated neighbor order after a swap
        if (next.first <= draggedOffset) return null
        val nextCenterY = next.first + (next.second * 0.5f)
        if (visualCenterY > nextCenterY) {
            val stride = next.first - draggedOffset
            return (currentPos + 1) to (dragDeltaY - stride)
        }
    } else if (dragDeltaY < 0f && currentPos > 0) {
        val prevKey = itemKeys[currentPos - 1]
        val prev = visibleBounds[prevKey] ?: return null
        // Skip until LazyColumn re-measures updated neighbor order after a swap
        if (prev.first >= draggedOffset) return null
        val prevCenterY = prev.first + (prev.second * 0.5f)
        if (visualCenterY < prevCenterY) {
            val stride = draggedOffset - prev.first
            return (currentPos - 1) to (dragDeltaY + stride)
        }
    }
    return null
}

@Composable

fun QueueTrackItem(

    index: Int,

    mediaItem: androidx.media3.common.MediaItem,

    isPlaying: Boolean,

    isActive: Boolean,

    canReorder: Boolean = false,

    canSwipeRemove: Boolean = false,

    entryKey: Any = mediaItem.mediaId,

    isBeingDragged: Boolean = false,

    onDragStart: ((PointerId) -> Unit)? = null,

    onDragEnd: (() -> Unit)? = null,

    onDragCancel: (() -> Unit)? = null,

    onMoveUp: (() -> Unit)? = null,

    onMoveDown: (() -> Unit)? = null,

    onRemove: (() -> Unit)? = null,

    modifier: Modifier = Modifier,

    onClick: () -> Unit

) {

    val title = mediaItem.mediaMetadata.title?.toString() ?: "Unknown"

    val artist = mediaItem.mediaMetadata.artist?.toString() ?: "Unknown"

    val artworkUri = mediaItem.mediaMetadata.originalArtworkUriString() ?: ""

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val scope = rememberCoroutineScope()
    val swipeOffsetX = remember(entryKey) { androidx.compose.animation.core.Animatable(0f) }
    var isActivelySwiping by remember(entryKey) { mutableStateOf(false) }
    var activeSwipeX by remember(entryKey) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val currentSwipeX = if (isActivelySwiping) activeSwipeX else swipeOffsetX.value
    var rowWidthPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val swipeThresholdPx = (rowWidthPx * 0.28f).coerceAtLeast(with(density) { 86.dp.toPx() })
    val hasSwipeModifier = canSwipeRemove && !isActive && onRemove != null
    val canDismissBySwipe = hasSwipeModifier && !isBeingDragged
    val currentOnRemove by rememberUpdatedState(onRemove)
    val currentCanDismiss by rememberUpdatedState(canDismissBySwipe)

    val swipeHandleGuardPx = if (canReorder && !isActive) with(density) { 56.dp.toPx() } else 0f

    val rowSwipeModifier = if (hasSwipeModifier) {
        Modifier.pointerInput(entryKey, swipeHandleGuardPx) {
            val touchSlop = viewConfig.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // Keep 2-line reorder handle strictly for up/down drag; only allow Left->Right swipe in tap-to-play area
                if (down.position.x < swipeHandleGuardPx) return@awaitEachGesture
                val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var totalDx = 0f
                var totalDy = 0f
                var isHorizontalSwiping = false
                var didCrossThreshold = false
                var dragX = 0f

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (isHorizontalSwiping) {
                                change.consume()
                                val velX = tracker.calculateVelocity().x
                                val finalX = dragX
                                val w = rowWidthPx.coerceAtLeast(with(density) { 260.dp.toPx() })
                                val dismiss = finalX >= swipeThresholdPx || (velX > 450f && finalX > w * 0.12f)
                                isActivelySwiping = false
                                scope.launch {
                                    swipeOffsetX.snapTo(finalX)
                                    if (dismiss) {
                                        swipeOffsetX.animateTo(
                                            targetValue = w * 1.15f,
                                            animationSpec = tween(150, easing = FastOutSlowInEasing)
                                        )
                                        currentOnRemove?.invoke()
                                    } else {
                                        swipeOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                                        )
                                    }
                                }
                            }
                            break
                        }
                        if (!currentCanDismiss) {
                            if (!isHorizontalSwiping) break
                        }
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        tracker.addPosition(change.uptimeMillis, change.position)

                        if (!isHorizontalSwiping) {
                            if (totalDx > touchSlop * 0.55f && totalDx > abs(totalDy) * 1.02f) {
                                isHorizontalSwiping = true
                                isActivelySwiping = true
                                dragX = (totalDx - touchSlop * 0.35f).coerceAtLeast(0f)
                                activeSwipeX = dragX
                                change.consume()
                            } else if (abs(totalDy) > touchSlop * 1.15f && abs(totalDy) > abs(totalDx) * 1.25f) {
                                // Vertical scroll owns this gesture
                                break
                            } else if (totalDx < -touchSlop) {
                                // Only left-to-right swipe removes items
                                break
                            }
                        } else {
                            change.consume()
                            val maxSlide = (rowWidthPx.coerceAtLeast(with(density) { 280.dp.toPx() })) * 1.1f
                            dragX = (dragX + delta.x).coerceIn(0f, maxSlide)
                            activeSwipeX = dragX
                            val nowCrossed = dragX >= swipeThresholdPx
                            if (nowCrossed != didCrossThreshold) {
                                didCrossThreshold = nowCrossed
                                if (nowCrossed) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        }
                    }
                } catch (_: Throwable) {
                    isActivelySwiping = false
                    activeSwipeX = 0f
                    scope.launch { swipeOffsetX.snapTo(0f) }
                }
            }
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
            .then(rowSwipeModifier)
    ) {
        if (canSwipeRemove && !isActive) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .graphicsLayer {
                        val frac = (currentSwipeX / swipeThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        alpha = frac
                    }
                    .background(
                        if (currentSwipeX >= swipeThresholdPx) Color(0xFFDC2626).copy(alpha = 0.42f)
                        else Color(0xFFDC2626).copy(alpha = 0.24f)
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val frac = (currentSwipeX / swipeThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val s = 0.85f + 0.15f * frac
                        scaleX = s
                        scaleY = s
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Remove from queue",
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        }

    Row(

        modifier = Modifier

            .fillMaxWidth()

            .graphicsLayer {
                if (canSwipeRemove && !isActive && currentSwipeX > 0f) {
                    val w = rowWidthPx.coerceAtLeast(1f)
                    translationX = currentSwipeX
                    alpha = (1f - (currentSwipeX / (w * 1.15f)) * 0.45f).coerceIn(0.15f, 1f)
                }
            }

            .clip(RoundedCornerShape(12.dp))

            .background(

                if (isBeingDragged) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)

                else if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

                else Color.Transparent

            )

            .then(

                if (isBeingDragged) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))

                else Modifier

            )

            .padding(
                start = if (canReorder && !isActive) 4.dp else 12.dp,
                end = 12.dp,
                top = 6.dp,
                bottom = 6.dp
            ),

        verticalAlignment = Alignment.CenterVertically

    ) {

        if (isActive) {

            Icon(

                imageVector = Icons.Rounded.MusicNote,

                contentDescription = null,

                tint = MaterialTheme.colorScheme.primary,

                modifier = Modifier.size(20.dp)

            )

            Spacer(modifier = Modifier.width(12.dp))

        } else if (canReorder) {

            val currentOnDragStart by rememberUpdatedState(onDragStart)

            val currentOnDragEnd by rememberUpdatedState(onDragEnd)

            val currentOnDragCancel by rememberUpdatedState(onDragCancel)

            var isHandlePressed by remember { mutableStateOf(false) }

            Box(

                modifier = Modifier

                    .size(52.dp)

                    .clip(CircleShape)

                    .pointerInput(entryKey) {
                        val touchSlop = viewConfig.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            isHandlePressed = true
                            var dragStarted = false
                            var pointerActive = true
                            val holdJob = scope.launch {
                                delay(95L)
                                if (pointerActive && !dragStarted) {
                                    dragStarted = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnDragStart?.invoke(down.id)
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        change?.consume()
                                        pointerActive = false
                                        holdJob.cancel()
                                        if (dragStarted) {
                                            dragStarted = false
                                            currentOnDragEnd?.invoke()
                                        }
                                        break
                                    }
                                    // Keep events consumed on the handle so LazyColumn scroll / row swipe never steal this gesture
                                    change.consume()
                                    if (!dragStarted) {
                                        val absDy = abs(change.position.y - down.position.y)
                                        val absDx = abs(change.position.x - down.position.x)
                                        if (absDy > touchSlop * 0.4f && absDy >= absDx) {
                                            holdJob.cancel()
                                            dragStarted = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentOnDragStart?.invoke(down.id)
                                        }
                                    }
                                }
                            } finally {
                                pointerActive = false
                                holdJob.cancel()
                                isHandlePressed = false
                                // Do not abort drag here: LazyColumn's Initial pass ends the drag on pointer release even if scrolled temporarily off-screen.
                                dragStarted = false
                            }
                        }
                    },

                contentAlignment = Alignment.Center

            ) {

                Icon(

                    imageVector = Icons.Rounded.DragHandle,

                    contentDescription = "Hold and drag to reorder track",

                    tint = if (isBeingDragged || isHandlePressed) MaterialTheme.colorScheme.primary else Color(0xFF9CA3AF),

                    modifier = Modifier.size(24.dp)

                )

            }

            Spacer(modifier = Modifier.width(4.dp))

        } else {

            Text(

                text = "$index",

                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),

                color = Color(0xFF4B5563),

                modifier = Modifier.width(24.dp)

            )

            Spacer(modifier = Modifier.width(8.dp))

        }

        // Isolate row click & squish from the 2-line drag handle; stationary outer Box intercepts Left->Right swipe over this area
        val isRowInteractive = !isBeingDragged && currentSwipeX <= 2f
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .pressableScale(enabled = isRowInteractive)
                .clickable(enabled = isRowInteractive, onClick = onClick)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {



        Box(modifier = Modifier.size(48.dp)) {

            if (artworkUri.isNotEmpty()) {

                val context = LocalContext.current

                AsyncImage(

                    model = remember(artworkUri) {

                        ArtworkUtils.buildFastThumbnailModel(context, artworkUri, 144)

                    },

                    contentDescription = null,

                    contentScale = ContentScale.Crop,

                    modifier = Modifier

                        .fillMaxSize()

                        .clip(RoundedCornerShape(6.dp))

                )

            } else {

                Box(

                    modifier = Modifier

                        .fillMaxSize()

                        .clip(RoundedCornerShape(6.dp))

                        .background(NocturneThemeColors.surface),

                    contentAlignment = Alignment.Center

                ) {

                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))

                }

            }

        }



        Spacer(modifier = Modifier.width(16.dp))



        Column(modifier = Modifier.weight(1f)) {

            Text(

                text = title,

                style = MaterialTheme.typography.bodyLarge.copy(

                    fontWeight = if (isActive) androidx.compose.ui.text.font.FontWeight.Bold else FontWeight.SemiBold,

                    color = if (isActive) MaterialTheme.colorScheme.primary else Color.White

                ),

                maxLines = 1,

                overflow = TextOverflow.Ellipsis

            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(

                text = artist,

                style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFF9CA3AF)),

                maxLines = 1,

                overflow = TextOverflow.Ellipsis

            )

        }

        

        if (isActive && isPlaying) {

            Text(

                text = "Playing",

                style = MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),

                color = MaterialTheme.colorScheme.primary

            )

        }

        }

    }

    }

}



private const val SCROLL_LEAD_MIN_MS = 350L

private const val SCROLL_LEAD_MAX_MS = 500L



private fun scrollLead(lines: List<DynamicLyricLine>, positionMs: Long): Long {

    val current = lines.indexOfLast { it.timeMs <= positionMs }

    if (current < 0) return SCROLL_LEAD_MIN_MS

    val next = lines.getOrNull(current + 1) ?: return SCROLL_LEAD_MIN_MS

    val gap = next.timeMs - lines[current].endMs

    return gap.coerceIn(SCROLL_LEAD_MIN_MS, SCROLL_LEAD_MAX_MS)

}



@Composable

private fun ClassicInstrumentalWaveLine(

    startTimeMs: Long,

    untilMs: Long,

    livePositionMs: Long,

    onSeek: (Long) -> Unit,

    modifier: Modifier = Modifier

) {

    val isInterludeActive = livePositionMs in startTimeMs until untilMs

    val span = (untilMs - startTimeMs).coerceAtLeast(1L)

    val rawMusicProgress = ((livePositionMs - startTimeMs).toFloat() / span).coerceIn(0f, 1f)



    // Fluid real-time progress interpolation across audio clock ticks

    val musicProgress by animateFloatAsState(

        targetValue = rawMusicProgress,

        animationSpec = tween(durationMillis = 150, easing = LinearEasing),

        label = "wave_progress_${startTimeMs}"

    )



    // Fluid height allocation with gentle bounce

    val swell by animateFloatAsState(

        targetValue = if (isInterludeActive) 1f else 0f,

        animationSpec = spring(

            dampingRatio = 0.82f,

            stiffness = Spring.StiffnessMediumLow

        ),

        label = "wave_swell_${startTimeMs}"

    )



    if (swell > 0.005f) {

        // Continuous fluid wave motion scoped strictly to the visible/expanding interlude window

        val infiniteTransition = rememberInfiniteTransition(label = "wave_interlude_${startTimeMs}")

        val wavePhase by infiniteTransition.animateFloat(

            initialValue = 0f,

            targetValue = (2f * PI).toFloat(),

            animationSpec = infiniteRepeatable(

                animation = tween(durationMillis = 2200, easing = LinearEasing),

                repeatMode = RepeatMode.Restart

            ),

            label = "wave_phase_${startTimeMs}"

        )

        Box(

            contentAlignment = Alignment.CenterStart,

            modifier = modifier

                .fillMaxWidth()

                .height(42.dp * swell)

                .clipToBounds()

                .clickable(

                    interactionSource = remember { MutableInteractionSource() },

                    indication = null,

                    onClick = { onSeek(startTimeMs) }

                )

        ) {

            Canvas(

                modifier = Modifier

                    .width(170.dp)

                    .height(30.dp)

                    .graphicsLayer {

                        alpha = swell

                    }

            ) {

                // Wave line stretches from left to right as the music progresses, bounded at 170dp

                val headX = size.width * musicProgress

                if (headX <= 2f) return@Canvas



                val midY = size.height / 2f

                val waveAmplitude = 3.2.dp.toPx()

                val waveLength = 32.dp.toPx()



                val path = Path()

                var started = false

                val step = 1.5f

                var x = 0f

                while (x <= headX) {

                    val normalX = x / headX

                    // Smooth organic envelope: zero at boundaries so it anchors to baseline cleanly

                    val envelope = sqrt(sin(normalX * PI.toFloat()).coerceIn(0f, 1f))



                    // Dynamic multi-wave liquid undulation: wave crests breathe, ripple, and travel organically

                    val k1 = (x / waveLength) * 2f * PI.toFloat()

                    val wave1 = sin(k1 - wavePhase)

                    val wave2 = sin(2f * k1 - 2f * wavePhase + (PI.toFloat() / 4f)) * kotlin.math.cos(0.5f * k1 - wavePhase)

                    val combinedWave = wave1 * 0.75f + wave2 * 0.25f



                    val y = midY + combinedWave * waveAmplitude * envelope

                    if (!started) {

                        path.moveTo(x, y)

                        started = true

                    } else {

                        path.lineTo(x, y)

                    }

                    x += step

                }



                // Fog gradient stops: dissolves softly into mist at both ends (no hard cuts, no glowing tip dot)

                val leftFog = minOf(headX * 0.15f, 14.dp.toPx())

                val rightFog = minOf(headX * 0.35f, 28.dp.toPx()).coerceAtLeast(2f)



                val p0 = 0f

                val p1 = (leftFog / headX).coerceIn(0f, 0.25f)

                val p2 = ((headX - rightFog) / headX).coerceIn(p1, 0.95f)

                val p3 = 1f



                // Outer ambient fog bloom gradient

                val outerFogBrush = Brush.horizontalGradient(

                    colorStops = arrayOf(

                        p0 to Color.White.copy(alpha = 0f),

                        p1 to Color.White.copy(alpha = 0.22f * swell),

                        p2 to Color.White.copy(alpha = 0.22f * swell),

                        p3 to Color.White.copy(alpha = 0f)

                    ),

                    startX = 0f,

                    endX = headX

                )



                // Core luminous wave gradient (dissolves to 0 alpha at headX like fog)

                val coreFogBrush = Brush.horizontalGradient(

                    colorStops = arrayOf(

                        p0 to Color.White.copy(alpha = 0f),

                        p1 to Color.White.copy(alpha = 0.95f * swell),

                        p2 to Color.White.copy(alpha = 0.95f * swell),

                        p3 to Color.White.copy(alpha = 0f)

                    ),

                    startX = 0f,

                    endX = headX

                )



                // Outer luminous ambient glow (soft bloom)

                drawPath(

                    path = path,

                    brush = outerFogBrush,

                    style = Stroke(

                        width = 4.4.dp.toPx(),

                        cap = StrokeCap.Round,

                        join = StrokeJoin.Round

                    )

                )



                // Core crisp wave line

                drawPath(

                    path = path,

                    brush = coreFogBrush,

                    style = Stroke(

                        width = 1.8.dp.toPx(),

                        cap = StrokeCap.Round,

                        join = StrokeJoin.Round

                    )

                )

            }

        }

    }

}



@Composable

private fun ClassicBackingVocalView(

    backingLine: DynamicLyricLine,

    livePositionMs: Long,

    parentHighlightTransition: Float,

    onSeek: (Long) -> Unit,

    modifier: Modifier = Modifier

) {

    val backingStart = backingLine.timeMs

    val backingEnd = backingLine.endMs

    val isBackingSinging = livePositionMs in backingStart until backingEnd

    val isBackingPassed = livePositionMs >= backingEnd



    val backingTransition by animateFloatAsState(

        targetValue = if (isBackingSinging) 1f else 0f,

        animationSpec = tween(

            durationMillis = if (isBackingSinging) 320 else 550,

            easing = FastOutSlowInEasing

        ),

        label = "backing_transition_${backingStart}"

    )



    // Fluid blur-out as it gets off:

    // When active, blur is 0.dp. As it finishes, blur increases up to 6.dp, softly defocusing and blurring out!

    val blurRadius = ((1f - backingTransition) * 6f).coerceIn(0f, 6f).dp

    val backingDimAlpha = if (isBackingPassed) 0.30f else 0.22f

    val backingAlpha = (backingDimAlpha + (1f - backingDimAlpha) * backingTransition) * (0.35f + 0.65f * parentHighlightTransition)

    val density = LocalDensity.current.density



    Box(

        modifier = modifier

            .fillMaxWidth()

            .padding(start = 12.dp, top = 2.dp, bottom = 4.dp)

            .then(

                if (blurRadius > 0.1.dp) {

                    Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded)

                } else Modifier

            )

            .graphicsLayer {

                alpha = backingAlpha

                translationX = 4f * density * backingTransition

            }

            .clickable(

                interactionSource = remember { MutableInteractionSource() },

                indication = null,

                onClick = { onSeek(backingStart) }

            )

    ) {

        Text(

            text = backingLine.text.trim(),

            style = MaterialTheme.typography.bodyMedium.copy(

                fontFamily = FontFamily.SansSerif,

                fontSize = 15.5.sp,

                fontStyle = FontStyle.Italic,

                fontWeight = FontWeight.Normal,

                lineHeight = 22.sp

            ),

            color = Color.White

        )

    }

}



@Composable

fun SyncedLyricsView(

    lyrics: List<com.nocturne.music.core.music.LyricLine>,

    currentPositionFlow: kotlinx.coroutines.flow.StateFlow<Long>,

    playbackState: PlaybackState,

    onSeek: (Long) -> Unit,

    lyricsBlur: Boolean = true,

    isLoading: Boolean = false,

    syncedLyrics: Boolean = true,

    lyricsSourcesEmpty: Boolean = false,

    prioritizeSyllableSync: Boolean = true,

    currentSource: com.nocturne.music.core.music.lyrics.LyricsSource? = null,

    displaySource: com.nocturne.music.core.music.lyrics.LyricsSource? = null,

    lyricsProviderStates: Map<com.nocturne.music.core.music.lyrics.LyricsSource, com.nocturne.music.core.music.lyrics.LyricsProviderState> = emptyMap(),

    onSelectLyricsProvider: (com.nocturne.music.core.music.lyrics.LyricsSource) -> Unit = {},

    onRefreshLyricsProviders: (() -> Unit)? = null,

    hazeState: dev.chrisbanes.haze.HazeState? = null,

    artworkUri: String? = null,

    modifier: Modifier = Modifier

) {

    val currentPosition by currentPositionFlow.collectAsStateWithLifecycle()

    val lyricsKey = remember(lyrics, displaySource) {

        if (lyrics.isEmpty()) "" else {
            val hasWordTimings = lyrics.any { it.words.isNotEmpty() && !it.wordsAreSynthetic }
            "${displaySource?.name}_${hasWordTimings}_${lyrics.size}_${lyrics.firstOrNull()?.startTimeMs}_${lyrics.firstOrNull()?.text}"
        }

    }



    val maxSongMs = remember(lyrics) {

        lyrics.maxOfOrNull { it.endTimeMs.coerceAtLeast(it.startTimeMs) } ?: Long.MAX_VALUE

    }



    val anchorClock = remember(lyricsKey) { com.nocturne.music.core.music.lyrics.AnchorClock() }



    LaunchedEffect(currentPosition, playbackState.playbackSpeed, playbackState.isPlaying, lyricsKey) {

        val raw = currentPosition.coerceAtLeast(0L)

        if (maxSongMs == Long.MAX_VALUE || raw <= maxSongMs + 2000L) {

            anchorClock.reAnchor(raw, playbackState.playbackSpeed, playbackState.isPlaying)

        }

    }



    var livePositionMs by remember { mutableLongStateOf(currentPosition) }

    LaunchedEffect(playbackState.isPlaying) {

        if (playbackState.isPlaying) {

            while (true) {

                withFrameMillis {

                    livePositionMs = anchorClock.positionAt(System.nanoTime())

                }

            }

        } else {

            livePositionMs = currentPosition

        }

    }

    var isSyncedProviderExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(currentPosition) {

        if (!playbackState.isPlaying) {

            livePositionMs = currentPosition

        }

    }



    Box(

        modifier = modifier.fillMaxSize()

    ) {

        val isNotFound = (lyrics.size == 1 && (lyrics[0].text == "Lyrics not found for this track." || lyrics[0].text.startsWith("Lyrics unavailable"))) || (!isLoading && lyrics.isEmpty())

        if (isNotFound) {

            Column(

                modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),

                verticalArrangement = Arrangement.Center,

                horizontalAlignment = Alignment.CenterHorizontally

            ) {

                Icon(

                    Icons.Rounded.MusicNote, 

                    contentDescription = null, 

                    tint = Color.White.copy(alpha = 0.5f), 

                    modifier = Modifier.size(64.dp)

                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(

                    when {

                        !syncedLyrics -> "Synced Lyrics Disabled"

                        lyricsSourcesEmpty -> "No Lyrics Sources Enabled"

                        else -> "No Lyrics Available"

                    },

                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),

                    color = Color.White

                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(

                    when {

                        !syncedLyrics -> "Enable Synced Lyrics in Appearance Settings to follow lyrics along with music."

                        lyricsSourcesEmpty -> "Enable one or more lyrics sources in Settings to fetch synced lyrics."

                        else -> "No lyrics available from this provider. Try switching providers below."

                    },

                    style = MaterialTheme.typography.bodyLarge,

                    color = Color(0xFF6B7280),

                    textAlign = TextAlign.Center

                )

            }

        } else if (isLoading) {

            val infiniteTransition = rememberInfiniteTransition(label = "shimmer")

            val shimmerAlpha by infiniteTransition.animateFloat(

                initialValue = 0.22f,

                targetValue = 0.65f,

                animationSpec = infiniteRepeatable(

                    animation = tween(850, easing = FastOutSlowInEasing),

                    repeatMode = RepeatMode.Reverse

                ),

                label = "shimmer_alpha"

            )

            val skeletonFractions = remember { listOf(0.85f, 0.65f, 0.92f, 0.50f, 0.78f, 0.60f) }

            Column(

                modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),

                verticalArrangement = Arrangement.Center

            ) {

                skeletonFractions.forEachIndexed { index, fraction ->

                    Box(

                        modifier = Modifier

                            .fillMaxWidth(fraction)

                            .height(34.dp)

                            .alpha(shimmerAlpha)

                            .clip(RoundedCornerShape(12.dp))

                            .background(Color.White)

                    )

                    if (index < skeletonFractions.lastIndex) {

                        Spacer(modifier = Modifier.height(24.dp))

                    }

                }

            }

        } else {

            // Rich swept lyric lines mapping with exact instrumental break gap injection

            val dynamicLines = remember(lyricsKey, prioritizeSyllableSync) {

                if (lyrics.isEmpty()) emptyList()

                else {

                    val sanitized = if (!prioritizeSyllableSync) {

                        lyrics.map { if (it.wordsAreSynthetic) it.copy(words = emptyList()) else it }

                    } else lyrics

                    sanitized.toDynamicLyricLines().withInstrumentalGaps()

                }

            }



            val isSynced = remember(dynamicLines) { dynamicLines.any { it.timeMs > 0 } }



            // Active lyric rows logic (handles multi-row held notes and concurrent overlapping vocals)

            val activeRows by remember(dynamicLines, isSynced) {

                derivedStateOf {

                    if (!isSynced || dynamicLines.isEmpty()) emptyList()

                    else activeLyricRows(dynamicLines, livePositionMs)

                }

            }



            val scrollLine = activeRows.firstOrNull() ?: -1



            // Lead auto-scrolling logic (anticipates next line with 350-500ms lead time)

            val leadLine by remember(dynamicLines, isSynced) {

                derivedStateOf {

                    if (!isSynced || dynamicLines.isEmpty()) -1

                    else {

                        val now = livePositionMs

                        activeLyricRows(dynamicLines, now + scrollLead(dynamicLines, now)).firstOrNull() ?: -1

                    }

                }

            }



            val focusLine = if (leadLine >= 0) leadLine else scrollLine



            val listState = rememberLazyListState()

            val interactionSource = listState.interactionSource

            var isUserDragging by remember { mutableStateOf(false) }



            // Distinguishes genuine user touch drag from programmatic auto-scroll (never self-locks)

            LaunchedEffect(interactionSource) {

                interactionSource.interactions.collect { interaction ->

                    when (interaction) {

                        is DragInteraction.Start -> {

                            isUserDragging = true

                        }

                        is DragInteraction.Stop,

                        is DragInteraction.Cancel -> {

                            delay(3500)

                            isUserDragging = false

                        }

                    }

                }

            }



            // Initial positioning on lyrics load or track switch

            var hasInitiallyPlaced by remember(lyricsKey) { mutableStateOf(false) }

            LaunchedEffect(lyricsKey) {

                if (dynamicLines.isNotEmpty() && isSynced && !hasInitiallyPlaced) {

                    val initialIdx = focusLine.coerceAtLeast(0)

                    listState.scrollToItem((initialIdx - 1).coerceAtLeast(0), 0)

                    hasInitiallyPlaced = true

                }

            }



            // Continuous gliding auto-scroll centering focus line at ~38% viewport height

            LaunchedEffect(focusLine, isUserDragging, isSynced) {

                if (!isSynced || isUserDragging || dynamicLines.isEmpty() || focusLine !in dynamicLines.indices) {

                    return@LaunchedEffect

                }



                delay(20)



                val layoutInfo = listState.layoutInfo

                val visibleItems = layoutInfo.visibleItemsInfo

                val viewportHeight = layoutInfo.viewportSize.height.toFloat()

                if (viewportHeight <= 0f) return@LaunchedEffect



                val goldenCenter = viewportHeight * 0.38f

                val targetItem = visibleItems.find { it.index == focusLine }



                if (targetItem != null) {

                    val itemCenter = targetItem.offset + targetItem.size / 2f

                    val scrollDelta = itemCenter - goldenCenter

                    if (abs(scrollDelta) > 4f) {

                        listState.animateScrollBy(

                            value = scrollDelta,

                            animationSpec = spring(

                                dampingRatio = 0.88f,

                                stiffness = 110f

                            )

                        )

                    }

                } else {

                    val targetIndex = (focusLine - 1).coerceAtLeast(0)

                    listState.animateScrollToItem(targetIndex, scrollOffset = 0)

                    val itemNow = listState.layoutInfo.visibleItemsInfo.find { it.index == focusLine }

                    if (itemNow != null) {

                        val delta = (itemNow.offset + itemNow.size / 2f) - goldenCenter

                        if (abs(delta) > 4f) {

                            listState.animateScrollBy(

                                value = delta,

                                animationSpec = spring(

                                    dampingRatio = 0.88f,

                                    stiffness = 110f

                                )

                            )

                        }

                    }

                }

            }



            val density = LocalDensity.current.density
            val lyricsConfig = LocalConfiguration.current
            val isLyricsLandscape = lyricsConfig.screenWidthDp > lyricsConfig.screenHeightDp
            val lyricsLayoutDir = LocalLayoutDirection.current
            val lyricsHorizSafe = WindowInsets.displayCutout.union(WindowInsets.navigationBars).asPaddingValues()
            val lyricsSafeStart = if (isLyricsLandscape) lyricsHorizSafe.calculateStartPadding(lyricsLayoutDir) else 0.dp
            val lyricsSafeEnd = if (isLyricsLandscape) lyricsHorizSafe.calculateEndPadding(lyricsLayoutDir) else 0.dp

            androidx.compose.foundation.lazy.LazyColumn(

                state = listState,

                modifier = Modifier.fillMaxSize(),

                contentPadding = PaddingValues(

                    top = if (isLyricsLandscape) 64.dp else 100.dp,

                    bottom = if (isLyricsLandscape) 140.dp else 240.dp,

                    start = 28.dp + lyricsSafeStart,

                    end = 28.dp + lyricsSafeEnd

                ),

                verticalArrangement = Arrangement.spacedBy(16.dp)

            ) {

                itemsIndexed(

                    items = dynamicLines,

                    key = { index, line -> if (line.isGap) "gap_${line.timeMs}_${index}" else "${index}_${line.timeMs}" }

                ) { index, line ->

                    if (line.isGap) {

                        val until = dynamicLines.getOrNull(index + 1)?.timeMs ?: line.endMs

                        ClassicInstrumentalWaveLine(

                            startTimeMs = line.timeMs,

                            untilMs = until,

                            livePositionMs = livePositionMs,

                            onSeek = onSeek,

                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)

                        )

                    } else {

                        val trimmed = line.text.trim()

                        val backingLine = line.background



                        if (trimmed.isNotEmpty() || backingLine != null) {

                            val isActive = isSynced && index in activeRows

                            val isPassed = isSynced && index < focusLine && !isActive



                            val distance = abs(index - (activeRows.firstOrNull() ?: focusLine))

                            val restingDimAlpha = when (distance) {

                                0 -> 0.38f

                                1 -> 0.35f

                                2 -> 0.30f

                                else -> 0.25f

                            }



                            // Smooth highlight ease-out: 600ms luxurious fade when highlight gets off, 380ms bloom on new line

                            val highlightTransition by animateFloatAsState(

                                targetValue = if (isActive) 1f else 0f,

                                animationSpec = tween(

                                    durationMillis = if (isActive) 380 else 600,

                                    easing = FastOutSlowInEasing

                                ),

                                label = "highlight_transition_${index}"

                            )



                            val currentLineAlpha = restingDimAlpha + (1.0f - restingDimAlpha) * highlightTransition

                            val lineScale = 1.0f + 0.02f * highlightTransition

                            val lineShiftDp = 6.dp * highlightTransition



                            Box(

                                modifier = Modifier

                                    .fillMaxWidth()

                                    .animateContentSize(

                                        animationSpec = spring(

                                            dampingRatio = 0.85f,

                                            stiffness = Spring.StiffnessMediumLow

                                        )

                                    )

                                    .graphicsLayer {

                                        scaleX = lineScale

                                        scaleY = lineScale

                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)

                                    }

                                    .padding(start = lineShiftDp, end = 12.dp)

                                    .padding(vertical = 4.dp)

                            ) {

                                Column(modifier = Modifier.fillMaxWidth()) {

                                    if (line.isWordSynced) {

                                        // Word-synced line (swept highlight with fluid continuous animation)

                                        FlowRow(

                                            modifier = Modifier.fillMaxWidth(),

                                            horizontalArrangement = Arrangement.Start,

                                            verticalArrangement = Arrangement.spacedBy(6.dp)

                                        ) {

                                            line.words.forEach { word ->

                                                val startMs = word.startMs

                                                val endMs = word.endMs

                                                val duration = (endMs - startMs).coerceAtLeast(1L)

                                                val settleDurationMs = 260L

                                                val timeSinceEnd = livePositionMs - endMs



                                                val isSinging = isActive && livePositionMs in startMs until endMs

                                                val isSettling = isActive && timeSinceEnd in 0L..settleDurationMs

                                                val isDone = livePositionMs >= (endMs + settleDurationMs) || (isPassed && !isActive)



                                                // Smooth continuous ease-in during singing (first 75ms or 25% of word)

                                                val inDuration = minOf(75f, duration * 0.25f).coerceAtLeast(1f)

                                                val inProgress = if (isSinging) {

                                                    ((livePositionMs - startMs).toFloat() / inDuration).coerceIn(0f, 1f)

                                                } else if (livePositionMs >= endMs) 1f else 0f

                                                val easeIn = sin(inProgress * (PI.toFloat() / 2f))



                                                // Smooth continuous quadratic decay during settling (starts at 1.0 at endMs, decays to 0.0)

                                                val settleDecay = if (isSettling) {

                                                    val t = 1f - (timeSinceEnd.toFloat() / settleDurationMs).coerceIn(0f, 1f)

                                                    t * t

                                                } else 0f



                                                val wordActivity = if (isSinging) {

                                                    easeIn

                                                } else if (isSettling) {

                                                    settleDecay

                                                } else 0f



                                                val floatY = -2.4f * wordActivity * highlightTransition

                                                val scale = 1f + 0.03f * wordActivity * highlightTransition

                                                val glowAlpha = 0.08f * wordActivity * highlightTransition



                                                // Word alpha: starts at 0.38f, glides continuously to 1.0f as sung, stays 1.0f when settling/done

                                                val wordProgress = if (isSinging) {

                                                    ((livePositionMs - startMs).toFloat() / duration).coerceIn(0f, 1f)

                                                } else if (livePositionMs >= endMs) 1f else 0f



                                                val wordBaseAlpha = when {

                                                    isSinging -> 0.38f + 0.62f * wordProgress

                                                    isSettling || isDone || livePositionMs >= endMs -> 1.0f

                                                    else -> 0.38f

                                                }

                                                val wordAlpha = wordBaseAlpha * currentLineAlpha



                                                Box(

                                                    modifier = Modifier

                                                        .graphicsLayer {

                                                            translationY = floatY * density

                                                            scaleX = scale

                                                            scaleY = scale

                                                            alpha = wordAlpha

                                                        }

                                                        .clip(RoundedCornerShape(6.dp))

                                                        .drawBehind {

                                                            if (glowAlpha > 0.002f) {

                                                                drawRoundRect(

                                                                    color = Color.White.copy(alpha = glowAlpha),

                                                                    cornerRadius = CornerRadius(6f * density, 6f * density)

                                                                )

                                                            }

                                                        }

                                                        .clickable(

                                                            interactionSource = remember { MutableInteractionSource() },

                                                            indication = null,

                                                            onClick = { onSeek(startMs) }

                                                        )

                                                        .padding(horizontal = 2.dp, vertical = 2.dp)

                                                ) {

                                                    Text(

                                                        text = word.text,

                                                        style = MaterialTheme.typography.bodyLarge.copy(

                                                            fontFamily = FontFamily.SansSerif,

                                                            fontSize = 19.5.sp,

                                                            fontWeight = FontWeight.Normal,

                                                            lineHeight = 28.sp,

                                                        ),

                                                        color = Color.White

                                                    )

                                                }

                                            }

                                        }

                                    } else {

                                        // Whole-line synced (line-synced: entire line highlights together)

                                        val words = remember(line.text) {

                                            line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

                                        }

                                        FlowRow(

                                            modifier = Modifier

                                                .fillMaxWidth()

                                                .clickable(

                                                    interactionSource = remember { MutableInteractionSource() },

                                                    indication = null,

                                                    onClick = { if (isSynced && line.timeMs >= 0) onSeek(line.timeMs) }

                                                ),

                                            horizontalArrangement = Arrangement.Start,

                                            verticalArrangement = Arrangement.spacedBy(6.dp)

                                        ) {

                                            words.forEach { wordText ->

                                                Text(

                                                    text = wordText,

                                                    style = MaterialTheme.typography.bodyLarge.copy(

                                                        fontFamily = FontFamily.SansSerif,

                                                        fontSize = 19.5.sp,

                                                        fontWeight = FontWeight.Normal,

                                                        lineHeight = 28.sp,

                                                    ),

                                                    color = Color.White.copy(alpha = currentLineAlpha),

                                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)

                                                )

                                            }

                                        }

                                    }



                                    // Background vocal / ad-lib (background vocal styling)

                                    if (backingLine != null) {

                                        ClassicBackingVocalView(

                                            backingLine = backingLine,

                                            livePositionMs = livePositionMs,

                                            parentHighlightTransition = highlightTransition,

                                            onSeek = onSeek

                                        )

                                    }

                                }

                            }

                        }

                    }

                }

            }



            if (isSyncedProviderExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { isSyncedProviderExpanded = false }
                        )
                        .zIndex(19f)
                )
            }

            Box(

                modifier = Modifier

                    .align(Alignment.BottomCenter)

                    .navigationBarsPadding()

                    .landscapeSafeHorizontalPadding()

                    .padding(bottom = if (isLyricsLandscape) 12.dp else 24.dp)

                    .zIndex(20f)

            ) {

                LyricsProviderPill(

                    currentSource = currentSource,

                    displaySource = displaySource ?: currentSource,

                    states = lyricsProviderStates,

                    isExpanded = isSyncedProviderExpanded,

                    isLoading = isLoading,

                    onExpandedChange = { isSyncedProviderExpanded = it },

                    onSelectSource = onSelectLyricsProvider,

                    onRefreshAll = onRefreshLyricsProviders,

                    artworkUri = artworkUri,

                    hazeState = hazeState

                )

            }

        }

    }

}





/**

 * Gap threshold for a genuine instrumental stretch (ms). Real lyrical pauses between

 * sung lines are typically 0.5–2.5s; anything at or beyond this is a deliberate

 * instrumental section (solos, breakdowns, intros/outros).

 */



private fun getOrSynthesizeWords(

    line: com.nocturne.music.core.music.LyricLine,

    nextLineStartMs: Long

): List<com.nocturne.music.core.music.LyricWord> {

    if (line.words.isNotEmpty()) return line.words

    val tokens = line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    if (tokens.isEmpty()) return emptyList()

    val lineStart = line.startTimeMs

    val estimatedDuration = (tokens.size * 320L + line.text.length * 40L).coerceIn(1200L, 5000L)

    val effectiveEnd = if (line.endTimeMs > lineStart + 400L) {

        line.endTimeMs

    } else if (nextLineStartMs > lineStart) {

        minOf(nextLineStartMs - 150L, lineStart + estimatedDuration).coerceAtLeast(lineStart + 600L)

    } else {

        lineStart + estimatedDuration

    }

    val totalDuration = (effectiveEnd - lineStart).coerceAtLeast(tokens.size * 140L)

    val weights = tokens.map { it.length.coerceAtLeast(1) + 1.5f }

    val totalWeight = weights.sum()

    var curStart = lineStart

    return tokens.mapIndexed { idx, token ->

        val weight = weights[idx]

        val wordDuration = if (idx == tokens.lastIndex) {

            effectiveEnd - curStart

        } else {

            ((totalDuration * weight) / totalWeight).toLong().coerceAtLeast(120L)

        }

        val end = (curStart + wordDuration).coerceAtMost(effectiveEnd)

        val word = com.nocturne.music.core.music.LyricWord(token, curStart, end)

        curStart = end

        word

    }

}



internal const val INSTRUMENTAL_GAP_THRESHOLD_MS = 4_000L



/**

 * Inserts explicit interlude lines into [lines] wherever two consecutive VOCAL anchor

 * lines are separated by at least [INSTRUMENTAL_GAP_THRESHOLD_MS] of REAL timestamp space.

 *

 * Contract:

 *  - Pure function of the input timestamps: the interlude spans exactly [prevEnd, nextStart]

 *    as the provider timed them. Nothing is stretched, shifted or estimated.

 *  - NOTHING is dropped: provider interludes (". . ." markers), background vocals and

 *    songwriter lines all pass through verbatim. A provider interlude already models its

 *    stretch, so it resets the anchor (no duplicate synthesized gap over the same span).

 *  - Background/songwriter lines never anchor the vocal timeline (they ride across gaps)

 *    but they are preserved in place.

 *  - Idempotent: running it on its own output yields the identical list (the synthesized

 *    interlude is a provider-style interlude, so it resets the anchor on the second pass).

 */

internal fun synthesizeInstrumentalGaps(

    lines: List<com.nocturne.music.features.player.fluid.models.Line>

): List<com.nocturne.music.features.player.fluid.models.Line> {

    if (lines.size < 2) return lines

    val out = ArrayList<com.nocturne.music.features.player.fluid.models.Line>(lines.size + 4)

    var previousVocalEnd: Long? = null

    for (line in lines) {

        val isVocalAnchor = !line.isInterlude && !line.isSongwriter && !line.isBackground && line.words.isNotEmpty()

        if (isVocalAnchor) {

            val prevEnd = previousVocalEnd

            if (prevEnd != null) {

                val gap = line.startMs - prevEnd

                if (gap >= INSTRUMENTAL_GAP_THRESHOLD_MS) {

                    out += com.nocturne.music.features.player.fluid.models.Line(

                        words = emptyList(),

                        startMs = prevEnd,

                        isInterlude = true,

                        interludeEndMs = line.startMs

                    )

                }

            }

            out += line

            previousVocalEnd = line.endMs

        } else {

            out += line

            if (line.isInterlude) {

                // Provider-marked stretch: the gap is already represented; do not synthesize

                // a duplicate interlude over the same span.

                previousVocalEnd = null

            }

            // background/songwriter lines leave the anchor untouched.

        }

    }

    return out

}



private val AppleMusicAccent = Color(0xFFFA2D48)

/**
 * Apple Music-style secondary transport control (Shuffle). Sits at the outer edge of the
 * five-control transport row and tints with the Apple Music accent while shuffle is enabled.
 */
@Composable
private fun AppleMusicShuffleButton(
    enabled: Boolean,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint by animateColorAsState(
        targetValue = if (enabled) AppleMusicAccent else Color.White.copy(alpha = 0.86f),
        animationSpec = tween(220),
        label = "apple_shuffle_tint",
    )
    Box(
        modifier = modifier
            .size(buttonSize)
            .pressableScale()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.20f)),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_player_shuffle),
            contentDescription = if (enabled) "Shuffle on" else "Shuffle off",
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Apple Music-style secondary transport control (Repeat / Repeat One). Tints with the Apple
 * Music accent whenever repeat is active and swaps cleanly between the two glyphs.
 */
@Composable
private fun AppleMusicRepeatButton(
    repeatMode: Int,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActive = repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
    val tint by animateColorAsState(
        targetValue = if (isActive) AppleMusicAccent else Color.White.copy(alpha = 0.86f),
        animationSpec = tween(220),
        label = "apple_repeat_tint",
    )
    Box(
        modifier = modifier
            .size(buttonSize)
            .pressableScale()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.20f)),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.AnimatedContent(
            targetState = repeatMode,
            transitionSpec = {
                (fadeIn(tween(160)) + scaleIn(initialScale = 0.82f, animationSpec = tween(180)))
                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.82f, animationSpec = tween(120)))
            },
            label = "apple_repeat_icon",
        ) { mode ->
            val isOne = mode == androidx.media3.common.Player.REPEAT_MODE_ONE
            Icon(
                painter = androidx.compose.ui.res.painterResource(
                    if (isOne) R.drawable.ic_player_repeat_one else R.drawable.ic_player_repeat
                ),
                contentDescription = when (mode) {
                    androidx.media3.common.Player.REPEAT_MODE_ONE -> "Repeat one"
                    androidx.media3.common.Player.REPEAT_MODE_ALL -> "Repeat all"
                    else -> "Repeat off"
                },
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable

private fun PlayerProgressRow(

    currentPositionFlow: kotlinx.coroutines.flow.StateFlow<Long>,

    duration: Long,

    isPlaying: Boolean,

    isBuffering: Boolean,

    onSeek: (Long) -> Unit,

    progressBarStyle: String,

    musicQuality: String,

    mediaId: String? = null,

    audioQualityMap: Map<String, com.nocturne.music.core.audio.AudioQuality> = emptyMap(),

    userPreferencesManager: com.nocturne.music.core.data.local.UserPreferencesManager,

    crossfadeCoordinator: com.nocturne.music.core.playback.CrossfadeCoordinator,

    showAudioPipelineDialog: Boolean = false,

    onShowAudioPipelineDialogChange: ((Boolean) -> Unit)? = null,

    onSliderBoundsChanged: ((LayoutCoordinates) -> Unit)? = null,

    isReducedMotion: Boolean = false,

    isPlayerVisible: Boolean = true

) {

    if (showAudioPipelineDialog) {

        AudioPipelineDialog(

            userPreferencesManager = userPreferencesManager,

            crossfadeCoordinator = crossfadeCoordinator,

            onDismiss = { onShowAudioPipelineDialogChange?.invoke(false) }

        )

    }



    fun formatTime(ms: Long): String {

        if (ms <= 0 && isBuffering) return "--:--"

        val totalSeconds = ms / 1000

        val minutes = totalSeconds / 60

        val seconds = totalSeconds % 60

        return String.format("%d:%02d", minutes, seconds)

    }

    val currentPosition by if (isPlayerVisible) {
        currentPositionFlow.collectAsStateWithLifecycle()
    } else {
        remember(currentPositionFlow) { mutableLongStateOf(currentPositionFlow.value) }
    }

    val crossfadeState by crossfadeCoordinator.crossfadeState.collectAsStateWithLifecycle()

    val mixBlend = crossfadeCoordinator.mixBlend.collectAsStateWithLifecycle()

    val mixPulse = rememberMixPulse(mixBlend = { mixBlend.value }, enabled = !isReducedMotion && isPlayerVisible)

    val isMixing = crossfadeState.isCrossfading && crossfadeState.isAutomix

    

    val sliderProgress = if (duration > 0) {

        (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    } else 0f



    Column(modifier = Modifier.fillMaxWidth()) {

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords -> onSliderBoundsChanged?.invoke(coords) }
        ) {
        if (progressBarStyle == "Linear") {

            com.nocturne.music.core.components.NocturneSlider(

                value = sliderProgress,

                onValueChange = { newProgress ->

                    if (duration > 0) {

                        val newPosition = (newProgress * duration).toLong()

                        onSeek(newPosition)

                    }

                },

                activeColor = Color.White,

                inactiveColor = Color.White.copy(alpha = 0.15f),

                thumbColor = Color.White,

                transitionWindow = crossfadeState.transitionWindow,

                isMixing = isMixing,

                mixPulse = mixPulse,

                showThumb = false,

                isBuffering = isBuffering,

                bufferingKey = mediaId,

                isReducedMotion = isReducedMotion,

                modifier = Modifier.fillMaxWidth()

            )

        } else {

            com.nocturne.music.core.components.SquigglySlider(

                value = sliderProgress,

                onValueChange = { newProgress ->

                    if (duration > 0) {

                        val newPosition = (newProgress * duration).toLong()

                        onSeek(newPosition)

                    }

                },

                isPlaying = com.nocturne.music.core.components.shouldAnimateSquigglySlider(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    isReducedMotion = isReducedMotion,
                    isPlayerVisible = isPlayerVisible
                ),

                activeColor = Color.White,

                inactiveColor = Color.White.copy(alpha = 0.15f),

                thumbColor = Color.White,

                transitionWindow = crossfadeState.transitionWindow,

                isMixing = isMixing,

                mixPulse = mixPulse,

                showThumb = false,

                isBuffering = isBuffering,

                bufferingKey = mediaId,

                isReducedMotion = isReducedMotion,

                modifier = Modifier.fillMaxWidth()

            )

        }

        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(

            modifier = Modifier

                .fillMaxWidth()

                .heightIn(min = 32.dp),

            contentAlignment = Alignment.Center

        ) {

            Row(

                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement = Arrangement.SpaceBetween,

                verticalAlignment = Alignment.CenterVertically

            ) {

                Text(

                    formatTime(currentPosition),

                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),

                    color = Color.White.copy(alpha = 0.5f)

                )

                

                Text(

                    if (duration <= 0L) "--:--" else "-" + formatTime(duration - currentPosition),

                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),

                    color = Color.White.copy(alpha = 0.5f)

                )

            }

            

            val trackAudioQuality = remember(mediaId, audioQualityMap) { mediaId?.let { audioQualityMap[it] } }



            Box(

                modifier = Modifier

                    .align(Alignment.Center)

                    .graphicsLayer { alpha = 1f - mixPulse.cover },

                contentAlignment = Alignment.Center

            ) {

                PlaybackQualityLabel(

                    mediaId = mediaId,

                    isBuffering = isBuffering,

                    userPreferencesManager = userPreferencesManager,

                    crossfadeCoordinator = crossfadeCoordinator,

                    trackAudioQuality = trackAudioQuality,

                    onClick = { if (mixPulse.cover <= 0.05f) onShowAudioPipelineDialogChange?.invoke(true) }

                )

            }



            val mixingShown by remember { derivedStateOf { mixPulse.cover > 0f } }

            if (mixingShown) {

                Text(

                    text = "Mixing",

                    modifier = Modifier

                        .align(Alignment.Center)

                        .graphicsLayer { alpha = mixPulse.cover * mixPulse.alpha(1f, restShare = 0.5f) },

                    style = MaterialTheme.typography.labelMedium.copy(

                        fontWeight = FontWeight.SemiBold,

                        fontSize = 12.sp,

                        letterSpacing = 0.5.sp

                    ),

                    color = Color.White.copy(alpha = 0.85f),

                    maxLines = 1

                )

            }

        }

    }

}



@Composable

private fun NonInlineBlock(content: @Composable () -> Unit) {

    content()

}















@Composable

fun InteractiveArtistText(

    artistString: String,

    onArtistClick: (String) -> Unit,

    fontSize: androidx.compose.ui.unit.TextUnit = 18.sp,

    modifier: Modifier = Modifier

) {

    val artists = artistString.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    var expanded by remember { mutableStateOf(false) }



    if (artists.isEmpty()) {

        Text(

            text = "Unknown",

            style = MaterialTheme.typography.titleMedium.copy(

                fontWeight = FontWeight.Medium,

                fontSize = fontSize

            ),

            color = Color.White.copy(alpha = 0.7f),

            maxLines = 1,

            overflow = TextOverflow.Ellipsis,

            modifier = modifier

        )

        return

    }



    if (artists.size <= 2) {

        Row(

            verticalAlignment = Alignment.CenterVertically,

            modifier = modifier.fillMaxWidth()

        ) {

            artists.forEachIndexed { index, artist ->

                Text(

                    text = artist,

                    style = MaterialTheme.typography.titleMedium.copy(

                        fontWeight = FontWeight.Medium,

                        fontSize = fontSize

                    ),

                    color = Color.White.copy(alpha = 0.7f),

                    maxLines = 1,

                    overflow = TextOverflow.Ellipsis,

                    modifier = Modifier

                        .clickable(

                            interactionSource = remember { MutableInteractionSource() },

                            indication = null

                        ) { onArtistClick(artist) }

                )

                if (index < artists.size - 1) {

                    Text(

                        text = ", ",

                        style = MaterialTheme.typography.titleMedium.copy(

                            fontWeight = FontWeight.Medium,

                            fontSize = fontSize

                        ),

                        color = Color.White.copy(alpha = 0.7f)

                    )

                }

            }

        }

    } else {

        val displayStr = artists.take(2).joinToString(", ") + "..."

        

        Box(modifier = modifier) {

            Text(

                text = displayStr,

                style = MaterialTheme.typography.titleMedium.copy(

                    fontWeight = FontWeight.Medium,

                    fontSize = fontSize

                ),

                color = Color.White.copy(alpha = 0.7f),

                maxLines = 1,

                overflow = TextOverflow.Ellipsis,

                modifier = Modifier

                    .clickable(

                        interactionSource = remember { MutableInteractionSource() },

                        indication = null

                    ) { expanded = true }

                    .padding(vertical = 4.dp)

            )



            DropdownMenu(

                expanded = expanded,

                onDismissRequest = { expanded = false },

                modifier = Modifier

                    .background(NocturneThemeColors.canvas.copy(alpha = 0.98f))

                    .padding(4.dp)

            ) {

                artists.forEach { artist ->

                    DropdownMenuItem(

                        text = {

                            Row(verticalAlignment = Alignment.CenterVertically) {

                                

                                Text(

                                    text = artist,

                                    color = Color.White,

                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)

                                )

                            }

                        },

                        onClick = {

                            expanded = false

                            onArtistClick(artist)

                        }

                    )

                }

            }

        }

    }

}/**

 * Extracted from PlayerScreen to keep that composable under the ART verifier's

 * method-size limit (VerifyError on class load for very large methods).

 */

@Composable

private fun PlayerQueueSheetDialog(

    showQueueSheet: Boolean,

    onDismiss: () -> Unit,

    hazeState: dev.chrisbanes.haze.HazeState,

    playbackState: PlaybackState,

    onSkipToQueueItem: (Int) -> Unit,

    onMoveQueueItem: ((Int, Int) -> Unit)?,

    onRemoveQueueItem: ((Int) -> Unit)? = null,

    liquidSourceBounds: androidx.compose.ui.geometry.Rect? = null,

    onLiquidTriggerAlpha: ((Float) -> Unit)? = null

) {

    com.nocturne.music.core.components.NocturneDialog(

        visible = showQueueSheet,

        onDismissRequest = onDismiss,

        showButtons = false,

        useDialogWindow = false,

        hazeState = hazeState,

        liquidSourceBounds = liquidSourceBounds,

        liquidAnchorEdge = LiquidAnchorEdge.BOTTOM_CENTER,

        onLiquidTriggerAlpha = onLiquidTriggerAlpha,

        liquidTriggerContent = {
            val compactDeck = LocalConfiguration.current.let {
                it.screenWidthDp > it.screenHeightDp && it.screenHeightDp < 480
            }
            Icon(
                painter = androidx.compose.ui.res.painterResource(com.nocturne.music.R.drawable.ic_player_queue),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(if (compactDeck) 22.dp else 24.dp),
            )
        },

        modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.85f)

    ) {

        Column(

            modifier = Modifier.fillMaxSize()

        ) {

            Row(

                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),

                horizontalArrangement = Arrangement.SpaceBetween,

                verticalAlignment = Alignment.CenterVertically

            ) {

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {

                    Text(

                        text = "Queue",

                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, fontSize = 22.sp),

                        color = Color.White

                    )

                    Text(

                        text = "${playbackState.queueItems.size} tracks in queue",

                        style = MaterialTheme.typography.labelMedium,

                        color = Color(0xFF9CA3AF)

                    )

                }

                Box(

                    modifier = Modifier

                        .size(34.dp)

                        .clip(CircleShape)

                        .background(Color.White.copy(alpha = 0.09f))

                        .clickable(onClick = onDismiss),

                    contentAlignment = Alignment.Center

                ) {

                    Icon(

                        imageVector = Icons.Rounded.Close,

                        contentDescription = "Close queue",

                        tint = Color(0xFFD1D5DB),

                        modifier = Modifier.size(18.dp)

                    )

                }

            }

            Box(

                modifier = Modifier

                    .fillMaxWidth()

                    .height(1.dp)

                    .background(Color.White.copy(alpha = 0.08f))

            )

            Spacer(modifier = Modifier.height(10.dp))

            

            val currentIndex = playbackState.currentIndex

            val rawNextItems = remember(playbackState.queueItems, currentIndex) {
                buildQueueMediaEntries(
                    queueItems = playbackState.queueItems,
                    indices = ((currentIndex + 1).coerceAtLeast(0)) until playbackState.queueItems.size
                )
            }

            val prevEntries = remember(playbackState.queueItems, currentIndex) {
                buildQueueMediaEntries(
                    queueItems = playbackState.queueItems,
                    indices = 0 until currentIndex.coerceAtLeast(0).coerceAtMost(playbackState.queueItems.size)
                )
            }

            var localNextItems by remember { mutableStateOf(rawNextItems) }

            var draggingKey by remember { mutableStateOf<String?>(null) }

            var dragOffsetY by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

            var draggedCurrentPos by remember { androidx.compose.runtime.mutableIntStateOf(-1) }

            var draggedStartTimelineIdx by remember { androidx.compose.runtime.mutableIntStateOf(-1) }

            var draggingPointerId by remember { mutableStateOf<PointerId?>(null) }

            var livePointerYInList by remember { androidx.compose.runtime.mutableFloatStateOf(Float.NaN) }

            var dragTouchOffsetInItem by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

            var listHeightPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

            val queueLazyListState = rememberLazyListState()

            val queueHaptic = LocalHapticFeedback.current

            val density = LocalDensity.current

            val canSwipeToRemove = onRemoveQueueItem != null

            fun finishDrag() {
                val activeKey = draggingKey ?: return
                val curIdx = playbackState.currentIndex
                if (draggedStartTimelineIdx != -1 && draggedCurrentPos != -1 && localNextItems.getOrNull(draggedCurrentPos)?.key == activeKey) {
                    val targetTimelineIdx = curIdx + 1 + draggedCurrentPos
                    if (draggedStartTimelineIdx != targetTimelineIdx) {
                        onMoveQueueItem?.invoke(draggedStartTimelineIdx, targetTimelineIdx)
                    }
                }
                draggingKey = null
                draggingPointerId = null
                dragOffsetY = 0f
                draggedCurrentPos = -1
                draggedStartTimelineIdx = -1
                dragTouchOffsetInItem = 0f
            }

            fun cancelDrag() {
                if (draggingKey != null) {
                    localNextItems = rawNextItems
                }
                draggingKey = null
                draggingPointerId = null
                dragOffsetY = 0f
                draggedCurrentPos = -1
                draggedStartTimelineIdx = -1
                dragTouchOffsetInItem = 0f
            }

            fun syncDraggedPositionAndSwaps() {
                val activeKey = draggingKey ?: return
                val curPos = draggedCurrentPos
                if (curPos !in localNextItems.indices) return
                val visible = queueLazyListState.layoutInfo.visibleItemsInfo
                if (visible.isEmpty()) return
                val boundsByKey = HashMap<String, Pair<Float, Float>>(visible.size)
                var draggedOffset = 0f
                var draggedSize = 0f
                var foundDragged = false
                for (info in visible) {
                    val k = info.key as? String ?: continue
                    val entryBounds = info.offset.toFloat() to info.size.toFloat()
                    boundsByKey[k] = entryBounds
                    if (k == activeKey) {
                        draggedOffset = info.offset.toFloat()
                        draggedSize = info.size.toFloat()
                        foundDragged = true
                    }
                }
                val keys = localNextItems.map { it.key }
                if (!foundDragged || draggedSize <= 1f) {
                    // Recover gracefully if fast auto-scroll moved the dragged slot out of the viewport
                    val firstVisPos = keys.indexOfFirst { it in boundsByKey }
                    val lastVisPos = keys.indexOfLast { it in boundsByKey }
                    if (firstVisPos in keys.indices && lastVisPos in keys.indices) {
                        val anchorPos = if (curPos < firstVisPos) firstVisPos else if (curPos > lastVisPos) lastVisPos else return
                        val anchorBounds = boundsByKey[keys[anchorPos]] ?: return
                        val list = localNextItems.toMutableList()
                        val moved = list.removeAt(curPos)
                        list.add(anchorPos, moved)
                        localNextItems = list
                        draggedCurrentPos = anchorPos
                        if (livePointerYInList.isFinite()) {
                            val topLimit = maxOf(0f, (boundsByKey[keys.first()]?.first ?: 0f) - 4f)
                            val bottomLimit = (listHeightPx - anchorBounds.second).coerceAtLeast(topLimit)
                            val desiredTop = (livePointerYInList - dragTouchOffsetInItem).coerceIn(topLimit, bottomLimit)
                            dragOffsetY = desiredTop - anchorBounds.first
                        }
                    }
                    return
                }
                // Keep dragged card visually clamped within Next Up / viewport bounds so it never clips under Queue header
                if (livePointerYInList.isFinite()) {
                    val firstNextOffset = boundsByKey[keys.firstOrNull()]?.first
                    val lastNextBounds = boundsByKey[keys.lastOrNull()]
                    val topLimit = if (firstNextOffset != null) maxOf(0f, firstNextOffset - 4f) else 0f
                    val viewportBottom = (listHeightPx - draggedSize).coerceAtLeast(topLimit)
                    val bottomLimit = if (lastNextBounds != null) {
                        minOf(viewportBottom, lastNextBounds.first + lastNextBounds.second - draggedSize + 4f).coerceAtLeast(topLimit)
                    } else {
                        viewportBottom
                    }
                    val desiredVisualTop = (livePointerYInList - dragTouchOffsetInItem).coerceIn(topLimit, bottomLimit)
                    dragOffsetY = desiredVisualTop - draggedOffset
                }
                while (true) {
                    val step = findQueueSwapStep(
                        draggedOffset = draggedOffset,
                        draggedSize = draggedSize,
                        dragDeltaY = dragOffsetY,
                        currentPos = draggedCurrentPos,
                        itemKeys = keys,
                        visibleBounds = boundsByKey
                    ) ?: break
                    val (targetPos, nextDelta) = step
                    val targetBounds = boundsByKey[keys[targetPos]] ?: break
                    val list = localNextItems.toMutableList()
                    val moved = list.removeAt(draggedCurrentPos)
                    list.add(targetPos, moved)
                    localNextItems = list
                    draggedCurrentPos = targetPos
                    dragOffsetY = nextDelta
                    draggedOffset = targetBounds.first
                    queueHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    // One swap per layout pass; snapshotFlow on visibleItemsInfo immediately chains subsequent swaps cleanly
                    break
                }
            }

            LaunchedEffect(rawNextItems) {
                if (draggingKey == null) {
                    localNextItems = rawNextItems
                }
            }

            // Auto-scroll to Now Playing on open and smoothly when the active track changes while open
            LaunchedEffect(showQueueSheet) {
                if (showQueueSheet) {
                    queueLazyListState.scrollToItem(0)
                } else {
                    cancelDrag()
                }
            }
            LaunchedEffect(currentIndex) {
                if (showQueueSheet && draggingKey == null && currentIndex >= 0) {
                    queueLazyListState.animateScrollToItem(0)
                }
            }

            // Chain fast multi-row swaps cleanly right after LazyColumn re-measures updated item offsets
            LaunchedEffect(draggingKey) {
                if (draggingKey != null) {
                    androidx.compose.runtime.snapshotFlow { queueLazyListState.layoutInfo.visibleItemsInfo }
                        .collect {
                            syncDraggedPositionAndSwaps()
                        }
                }
            }

            // Smooth 120Hz/60Hz frame-synced edge auto-scroll driven by stationary LazyColumn coordinates
            LaunchedEffect(draggingKey) {
                if (draggingKey != null) {
                    var lastNanoTime = 0L
                    while (true) {
                        val nowNanos = withFrameNanos { it }
                        val dt = if (lastNanoTime == 0L) 0.016f else ((nowNanos - lastNanoTime) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
                        lastNanoTime = nowNanos

                        val curY = livePointerYInList
                        val listH = listHeightPx
                        val edgeZone = with(density) { 104.dp.toPx() }
                        val maxScrollVelocity = with(density) { 700.dp.toPx() }

                        val canScrollUp = queueLazyListState.canScrollBackward
                        val canScrollDown = draggedCurrentPos < localNextItems.lastIndex && queueLazyListState.canScrollForward

                        val speedFactor = computeQueueEdgeScrollFactor(
                            pointerY = curY,
                            listHeight = listH,
                            edgeZonePx = edgeZone,
                            canScrollUp = canScrollUp,
                            canScrollDown = canScrollDown
                        )

                        if (speedFactor != 0f) {
                            val scrollDelta = speedFactor * maxScrollVelocity * dt
                            val consumed = queueLazyListState.dispatchRawDelta(scrollDelta)
                            if (consumed != 0f) {
                                syncDraggedPositionAndSwaps()
                            }
                        }
                    }
                }
            }

            androidx.compose.foundation.lazy.LazyColumn(

                state = queueLazyListState,

                userScrollEnabled = draggingKey == null,

                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),

                verticalArrangement = Arrangement.spacedBy(8.dp),

                modifier = Modifier

                    .weight(1f)

                    .onSizeChanged { size ->
                        listHeightPx = size.height.toFloat()
                    }

                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val trackedId = draggingPointerId
                                val p = if (trackedId != null) {
                                    event.changes.firstOrNull { it.id == trackedId } ?: event.changes.firstOrNull()
                                } else {
                                    event.changes.firstOrNull { it.pressed } ?: event.changes.firstOrNull()
                                }
                                if (p != null) {
                                    val curListY = p.position.y
                                    livePointerYInList = curListY
                                    if (draggingKey != null) {
                                        if (p.pressed) {
                                            syncDraggedPositionAndSwaps()
                                        } else {
                                            finishDrag()
                                        }
                                    }
                                } else if (draggingKey != null) {
                                    finishDrag()
                                }
                            }
                        }
                    }

            ) {

                item(key = "header_now_playing") {

                    Text(

                        text = "Now Playing",

                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),

                        color = MaterialTheme.colorScheme.primary,

                        modifier = Modifier.padding(bottom = 8.dp)

                    )

                }

                

                val currentItem = playbackState.currentMediaItem

                if (currentItem != null && currentIndex >= 0) {

                    item(key = "now_playing_${currentItem.mediaId}_$currentIndex") {

                        QueueTrackItem(

                            index = currentIndex + 1,

                            mediaItem = currentItem,

                            isPlaying = playbackState.isPlaying,

                            isActive = true,

                            onClick = {

                                onDismiss()

                            }

                        )

                    }

                }

                

                if (localNextItems.isNotEmpty()) {

                    item(key = "header_next_up") {

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(

                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),

                            horizontalArrangement = Arrangement.SpaceBetween,

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            Row(verticalAlignment = Alignment.CenterVertically) {

                                Text(

                                    text = "Next Up",

                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),

                                    color = Color(0xFF9CA3AF)

                                )

                                if (playbackState.isLoadingRadio) {

                                    Spacer(modifier = Modifier.width(8.dp))

                                    androidx.compose.material3.CircularProgressIndicator(

                                        modifier = Modifier.size(12.dp),

                                        strokeWidth = 1.5.dp,

                                        color = MaterialTheme.colorScheme.primary

                                    )

                                }

                            }

                            Text(

                                text = if (canSwipeToRemove) "Hold ≡ to move • Swipe →" else "Hold ≡ to move",

                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),

                                color = Color(0xFF6B7280)

                            )

                        }

                    }

                    

                    itemsIndexed(

                        items = localNextItems,

                        key = { _, entry -> entry.key }

                    ) { itemPos, entry ->

                        val isBeingDragged = draggingKey == entry.key

                        val canMoveUp = itemPos > 0

                        val canMoveDown = itemPos < localNextItems.lastIndex

                        QueueTrackItem(

                            index = currentIndex + 1 + itemPos + 1,

                            mediaItem = entry.mediaItem,

                            isPlaying = false,

                            isActive = false,

                            canReorder = true,

                            canSwipeRemove = canSwipeToRemove,

                            entryKey = entry.key,

                            isBeingDragged = isBeingDragged,

                            onDragStart = { pointerId ->
                                draggingKey = entry.key
                                draggingPointerId = pointerId
                                draggedCurrentPos = itemPos
                                draggedStartTimelineIdx = entry.timelineIndex
                                dragOffsetY = 0f
                                val info = queueLazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == entry.key }
                                dragTouchOffsetInItem = if (info != null && livePointerYInList.isFinite()) {
                                    (livePointerYInList - info.offset).coerceIn(0f, info.size.toFloat())
                                } else {
                                    0f
                                }
                            },

                            onDragEnd = { finishDrag() },

                            onDragCancel = { cancelDrag() },

                            onMoveUp = if (canMoveUp) {
                                {
                                    val targetTimelineIdx = entry.timelineIndex - 1
                                    onMoveQueueItem?.invoke(entry.timelineIndex, targetTimelineIdx)
                                }
                            } else null,

                            onMoveDown = if (canMoveDown) {
                                {
                                    val targetTimelineIdx = entry.timelineIndex + 1
                                    onMoveQueueItem?.invoke(entry.timelineIndex, targetTimelineIdx)
                                }
                            } else null,

                            onRemove = if (canSwipeToRemove) {
                                {
                                    val idxInLocal = localNextItems.indexOfFirst { it.key == entry.key }
                                    if (idxInLocal >= 0) {
                                        val currentIdxInQueue = playbackState.currentIndex + 1 + idxInLocal
                                        localNextItems = localNextItems.filterNot { it.key == entry.key }
                                        onRemoveQueueItem?.invoke(currentIdxInQueue)
                                    }
                                }
                            } else null,

                            modifier = Modifier

                                .animateItem(
                                    placementSpec = if (isBeingDragged) null else spring(
                                        dampingRatio = 0.85f,
                                        stiffness = 450f,
                                        visibilityThreshold = IntOffset(1, 1)
                                    )
                                )

                                .zIndex(if (isBeingDragged) 10f else 1f)

                                .graphicsLayer {

                                    translationY = if (isBeingDragged) dragOffsetY else 0f

                                    scaleX = if (isBeingDragged) 1.012f else 1f

                                    scaleY = if (isBeingDragged) 1.015f else 1f

                                },

                            onClick = {

                                if (draggingKey == null) {

                                    val targetIdx = currentIndex + 1 + itemPos

                                    onSkipToQueueItem(targetIdx)

                                    onDismiss()

                                }

                            }

                        )

                    }

                }

                

                if (prevEntries.isNotEmpty()) {

                    item(key = "header_previously_played") {

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(

                            text = "Previously Played",

                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),

                            color = Color(0xFF6B7280),

                            modifier = Modifier.padding(bottom = 8.dp)

                        )

                    }

                    

                    items(
                        items = prevEntries,
                        key = { "prev_${it.key}" }
                    ) { entry ->

                        QueueTrackItem(

                            index = entry.timelineIndex + 1,

                            mediaItem = entry.mediaItem,

                            isPlaying = false,

                            isActive = false,

                            canSwipeRemove = canSwipeToRemove,

                            entryKey = "prev_${entry.key}",

                            onRemove = if (canSwipeToRemove) {
                                { onRemoveQueueItem?.invoke(entry.timelineIndex) }
                            } else null,

                            modifier = Modifier
                                .animateItem()
                                .alpha(0.5f),

                            onClick = {

                                onSkipToQueueItem(entry.timelineIndex)

                                onDismiss()

                            }

                        )

                    }

                }



                if (localNextItems.isEmpty() && playbackState.isLoadingRadio) {

                    item {

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(

                            text = "Next Up • Similar Tracks",

                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),

                            color = Color(0xFF6B7280),

                            modifier = Modifier.padding(bottom = 8.dp)

                        )

                        Box(

                            modifier = Modifier

                                .fillMaxWidth()

                                .padding(vertical = 32.dp),

                            contentAlignment = Alignment.Center

                        ) {

                            Row(

                                verticalAlignment = Alignment.CenterVertically,

                                horizontalArrangement = Arrangement.spacedBy(10.dp)

                            ) {

                                androidx.compose.material3.CircularProgressIndicator(

                                    modifier = Modifier.size(18.dp),

                                    strokeWidth = 2.dp,

                                    color = MaterialTheme.colorScheme.primary

                                )

                                Text(

                                    text = "Finding similar tracks...",

                                    style = MaterialTheme.typography.bodyMedium,

                                    color = Color(0xFF9CA3AF)

                                )

                            }

                        }

                    }

                }

            }

        }

    }

}



/**

 * Extracted from PlayerScreen to keep that composable under the ART verifier's

 * method-size limit (VerifyError on class load for very large methods).

 */

@Composable

private fun LyricsTranslateButton(

    st: PlayerMainContentState,

    fallbackLyrics: List<com.nocturne.music.core.music.LyricLine>,

    mediaId: String?,

    actionViewModel: PlayerActionViewModel,

    coroutineScope: kotlinx.coroutines.CoroutineScope

) {

    val isTranslated by actionViewModel.isTranslated.collectAsStateWithLifecycle()

    val isTranslating by actionViewModel.isTranslating.collectAsStateWithLifecycle()



    androidx.compose.animation.AnimatedVisibility(

        visible = st.isLyricsOpen,

        enter = fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.8f),

        exit = fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.8f)

    ) {

        val hazeState = LocalHazeState.current
        val morphSettledState = LocalPlayerMorphSettled.current

        Box(

            modifier = Modifier

                .size(42.dp)

                .clip(CircleShape)

                .then(

                    if (hazeState != null) {

                        Modifier.optimizedHazeEffect(

                            state = hazeState,

                            style = HazeStyle(

                                backgroundColor = Color.Transparent,

                                tints = listOf(

                                    HazeTint(

                                        if (isTranslated) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)

                                        else Color.White.copy(alpha = 0.08f)

                                    )

                                ),

                                blurRadius = 24.dp,

                                noiseFactor = 0f,

                                fallbackTint = HazeTint(Color.Transparent)

                            )

                        ) {

                            val settled = morphSettledState?.value ?: true
                            inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.5f)

                            blurEnabled = settled
                            canDrawArea = { settled }

                        }

                    } else Modifier

                )

                .background(

                    if (isTranslated) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)

                    else Color.White.copy(alpha = 0.06f),

                    CircleShape

                )

                .pressableScale()

                .clickable(

                    interactionSource = remember { MutableInteractionSource() },

                    indication = null,

                    enabled = !isTranslating,

                    onClick = {

                        if (isTranslated) {

                            actionViewModel.setTranslated(false)

                        } else {

                            val activeLyrics = if (st.activeLyricsSlot == 0) st.slot0Lyrics else st.slot1Lyrics

                            val currentLyrics = if (activeLyrics.isNotEmpty()) activeLyrics else fallbackLyrics

                            if (currentLyrics.isNotEmpty()) {

                                val targetLang = actionViewModel.userPreferencesManager.translationLanguage.ifBlank {

                                    java.util.Locale.getDefault().language.ifBlank { "en" }

                                }

                                actionViewModel.toggleTranslation(

                                    mediaId = mediaId,

                                    currentLyrics = currentLyrics,

                                    targetLanguage = targetLang

                                )

                            }

                        }

                    }

                ),

            contentAlignment = Alignment.Center

        ) {

            if (isTranslating) {

                androidx.compose.material3.CircularProgressIndicator(

                    modifier = Modifier.size(20.dp),

                    color = MaterialTheme.colorScheme.primary,

                    strokeWidth = 2.dp

                )

            } else {

                Icon(

                    imageVector = Icons.Rounded.Translate,

                    contentDescription = if (isTranslated) "Show Original Lyrics" else "Translate Lyrics",

                    tint = if (isTranslated) MaterialTheme.colorScheme.primary else Color.White,

                    modifier = Modifier.size(20.dp)

                )

            }

        }

    }

}



@Composable

private fun PlayerAddToPlaylistDialog(

    visible: Boolean,

    onDismiss: () -> Unit,

    hazeState: dev.chrisbanes.haze.HazeState,

    currentMediaItem: androidx.media3.common.MediaItem?,

    actionViewModel: PlayerActionViewModel,

    onAlert: (String) -> Unit = {},

    liquidSourceBounds: androidx.compose.ui.geometry.Rect? = null,

    onLiquidTriggerAlpha: ((Float) -> Unit)? = null

) {

    var sheetState by remember { mutableStateOf(0) }

    var newPlaylistName by remember { mutableStateOf("") }

    val playlists by actionViewModel.playlists.collectAsStateWithLifecycle()

    LaunchedEffect(visible) {
        if (!visible) {
            delay(360)
            sheetState = 0
            newPlaylistName = ""
        }
    }

    com.nocturne.music.core.components.NocturneDialog(

        visible = visible,

        onDismissRequest = {

            onDismiss()

        },

        title = if (sheetState == 0) "Add to Playlist" else "New Playlist",

        showButtons = sheetState == 1,

        cancelButtonRed = sheetState == 1,

        confirmText = "Create",

        useDialogWindow = false,

        hazeState = hazeState,

        scrollableContent = sheetState == 1,

        liquidSourceBounds = liquidSourceBounds,

        liquidAnchorEdge = LiquidAnchorEdge.BOTTOM_CENTER,

        onLiquidTriggerAlpha = onLiquidTriggerAlpha,

        liquidTriggerContent = {
            val compactDeck = LocalConfiguration.current.let {
                it.screenWidthDp > it.screenHeightDp && it.screenHeightDp < 480
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(if (compactDeck) 24.dp else 28.dp),
            )
        },

        modifier = Modifier.fillMaxWidth(0.9f).heightIn(max = 500.dp),

        onConfirm = {

            if (sheetState == 1 && newPlaylistName.isNotBlank()) {

                val targetPlaylistName = newPlaylistName.trim()

                actionViewModel.createPlaylist(targetPlaylistName) { newPlaylistId ->

                    if (currentMediaItem != null) {

                        val trackId = currentMediaItem.mediaId

                        val trackTitle = currentMediaItem.mediaMetadata.title?.toString() ?: "Unknown"

                        val trackArtist = currentMediaItem.mediaMetadata.artist?.toString() ?: "Unknown"

                        val trackThumb = currentMediaItem.mediaMetadata.originalArtworkUriString() ?: ""

                        actionViewModel.addTrackToPlaylist(newPlaylistId, trackId, trackTitle, trackArtist, trackThumb)

                        onAlert("Added to '$targetPlaylistName'")

                    }

                }

                onDismiss()

                sheetState = 0

                newPlaylistName = ""

            }

        }

    ) {

        androidx.compose.animation.AnimatedContent(

            targetState = sheetState,

            transitionSpec = {

                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.spring(stiffness = 300f)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.spring(stiffness = 300f)) { it / 2 }).togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.spring(stiffness = 300f)) + androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.spring(stiffness = 300f)) { -it / 2 })

            },

            label = "playlistSheet"

        ) { state ->

            when (state) {

                0 -> {

                    Column {

                        Row(

                            modifier = Modifier

                                .fillMaxWidth()

                                .clip(RoundedCornerShape(12.dp))

                                .pressableScale()

                                .clickable { sheetState = 1 }

                                .padding(vertical = 12.dp),

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            Box(

                                modifier = Modifier

                                    .size(50.dp)

                                    .background(MaterialTheme.colorScheme.primary, CircleShape),

                                contentAlignment = Alignment.Center

                            ) {

                                Icon(Icons.Rounded.Add, contentDescription = "Create", tint = Color.White, modifier = Modifier.size(24.dp))

                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Text(

                                text = "New Playlist",

                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),

                                color = Color.White

                            )

                        }



                        androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.weight(1f, fill = false)) {

                            items(playlists) { playlist ->

                                Row(

                                    modifier = Modifier

                                        .fillMaxWidth()

                                        .clip(RoundedCornerShape(12.dp))

                                        .pressableScale()

                                        .clickable {

                                            if (currentMediaItem != null) {

                                                val trackId = currentMediaItem.mediaId

                                                val trackTitle = currentMediaItem.mediaMetadata.title?.toString() ?: "Unknown"

                                                val trackArtist = currentMediaItem.mediaMetadata.artist?.toString() ?: "Unknown"

                                                val trackThumb = currentMediaItem.mediaMetadata.originalArtworkUriString() ?: ""

                                                actionViewModel.addTrackToPlaylist(playlist.id, trackId, trackTitle, trackArtist, trackThumb)

                                                onAlert("Added to '${playlist.name}'")

                                            }

                                            onDismiss()

                                        }

                                        .padding(vertical = 12.dp),

                                    verticalAlignment = Alignment.CenterVertically

                                ) {

                                    Box(

                                        modifier = Modifier

                                            .size(50.dp)

                                            .clip(RoundedCornerShape(8.dp))

                                            .background(NocturneThemeColors.surface),

                                        contentAlignment = Alignment.Center

                                    ) {

                                        val customCover = playlist.customCoverUri

                                        val urls = playlist.coverArtUrl?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

                                        if (!customCover.isNullOrBlank()) {

                                            AsyncImage(

                                                model = customCover,

                                                contentDescription = playlist.name,

                                                contentScale = ContentScale.Crop,

                                                modifier = Modifier.fillMaxSize()

                                            )

                                        } else if (urls.isNotEmpty()) {

                                            com.nocturne.music.core.components.CompositePlaylistCover(

                                                urls = urls,

                                                modifier = Modifier.fillMaxSize()

                                            )

                                        } else {

                                            Icon(

                                                imageVector = Icons.Rounded.MusicNote,

                                                contentDescription = null,

                                                tint = Color.Gray,

                                                modifier = Modifier.size(24.dp)

                                            )

                                        }

                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {

                                        Text(

                                            text = playlist.name,

                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),

                                            color = Color.White,

                                            maxLines = 1,

                                            overflow = TextOverflow.Ellipsis

                                        )

                                        Text(

                                            text = "${playlist.trackCount} songs",

                                            style = MaterialTheme.typography.bodyMedium,

                                            color = Color.White

                                        )

                                    }

                                }

                            }

                        }

                    }

                }

                1 -> {

                    androidx.compose.material3.OutlinedTextField(

                        value = newPlaylistName,

                        onValueChange = { newPlaylistName = it },

                        placeholder = { Text("Playlist name", color = Color.Gray) },

                        singleLine = true,

                        modifier = Modifier.fillMaxWidth(),

                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(

                            focusedTextColor = Color.White,

                            unfocusedTextColor = Color.White

                        )

                    )

                }

            }

        }

    }

}



/**

 * Extracted from PlayerScreen to keep that composable under the ART verifier's

 * method-size limit (VerifyError on class load for very large methods).

 */

@Composable

private fun PlayerMenuSheetDialog(

    showMenuSheet: Boolean,

    onDismiss: () -> Unit,

    hazeState: dev.chrisbanes.haze.HazeState,

    playbackState: PlaybackState,

    sleepTimerRemainingMsFlow: kotlinx.coroutines.flow.StateFlow<Long>,

    currentMediaItem: androidx.media3.common.MediaItem?,

    onStartSleepTimer: (Long) -> Unit,

    onStartSleepTimerEndOfTrack: () -> Unit,

    onCancelSleepTimer: () -> Unit,

    onShuffleClick: () -> Unit = {},

    onRepeatClick: () -> Unit = {},

    actionViewModel: PlayerActionViewModel,

    onAlert: (String) -> Unit = {},

    liquidSourceBounds: androidx.compose.ui.geometry.Rect? = null,

    onLiquidTriggerAlpha: ((Float) -> Unit)? = null

) {

    val context = androidx.compose.ui.platform.LocalContext.current
    val downloadFolders by actionViewModel.downloadFolders.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by sleepTimerRemainingMsFlow.collectAsStateWithLifecycle()

    // Local state for the "New Folder" flow (reset on dismiss/close).

    var newPlaylistName by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }

    var menuContentState by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }

    LaunchedEffect(showMenuSheet) {
        if (!showMenuSheet) {
            delay(360)
            menuContentState = 0
            newPlaylistName = ""
        }
    }

    val closeMenu = {

        onDismiss()

    }





    com.nocturne.music.core.components.NocturneDialog(

        visible = showMenuSheet,

        scrollableContent = true,

        liquidSourceBounds = liquidSourceBounds,

        liquidAnchorEdge = LiquidAnchorEdge.TOP_END,

        onLiquidTriggerAlpha = onLiquidTriggerAlpha,

        liquidTriggerContent = {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        },

        modifier = Modifier.fillMaxWidth(0.85f),

        onDismissRequest = {

            closeMenu()

        },

        title = when (menuContentState) {

            1, 2 -> "Sleep Timer"

            3 -> "Cancel Sleep Timer"

            4 -> "Download to Folder"

            5 -> "New Folder"

            else -> "Options"

        },

        showButtons = menuContentState == 5,

        cancelButtonRed = menuContentState == 5,

        confirmText = "Create",

        onConfirm = {

            if (menuContentState == 5 && newPlaylistName.isNotBlank()) {

                actionViewModel.createDownloadFolder(newPlaylistName) { newPlaylistId ->

                    if (currentMediaItem != null) {

                        val trackId = currentMediaItem.mediaId

                        val trackTitle = currentMediaItem.mediaMetadata.title?.toString() ?: "Unknown"

                        val trackArtist = currentMediaItem.mediaMetadata.artist?.toString() ?: "Unknown"

                        val trackThumb = currentMediaItem.mediaMetadata.originalArtworkUriString() ?: ""

                        actionViewModel.startDownload(newPlaylistId, trackId, trackTitle, trackArtist, trackThumb)
                        onAlert("Downloading '$trackTitle'")

                    }

                }

                closeMenu()

            }

        },

        useDialogWindow = false,

        hazeState = hazeState

    ) {

        AnimatedContent(

                targetState = menuContentState,

                transitionSpec = { 

                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.spring(stiffness = 300f)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.spring(stiffness = 300f)) { it / 2 }).togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.spring(stiffness = 300f)) + androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.spring(stiffness = 300f)) { -it / 2 })

                },

                label = "menuContent"

            ) { state ->

            when (state) {

                0 -> {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .clickable(enabled = showMenuSheet) {
                                    val nextShuffled = !playbackState.shuffleEnabled
                                    onShuffleClick()
                                    onAlert(if (nextShuffled) "Shuffled" else "Shuffle Off")
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playbackState.shuffleEnabled) AppleMusicAccent else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = "Shuffle",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (playbackState.shuffleEnabled) "On" else "Off",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (playbackState.shuffleEnabled) AppleMusicAccent else Color.White.copy(alpha = 0.55f)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .clickable(enabled = showMenuSheet) {
                                    val repeatMode = playbackState.repeatMode
                                    onRepeatClick()
                                    onAlert(
                                        when (repeatMode) {
                                            androidx.media3.common.Player.REPEAT_MODE_OFF -> "Repeat All"
                                            androidx.media3.common.Player.REPEAT_MODE_ALL -> "Repeat One"
                                            else -> "Repeat Off"
                                        }
                                    )
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (playbackState.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Repeat",
                                tint = if (playbackState.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) AppleMusicAccent else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = "Repeat",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = when (playbackState.repeatMode) {
                                    androidx.media3.common.Player.REPEAT_MODE_ONE -> "One"
                                    androidx.media3.common.Player.REPEAT_MODE_ALL -> "All"
                                    else -> "Off"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (playbackState.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) AppleMusicAccent else Color.White.copy(alpha = 0.55f)
                            )
                        }
                        Row(


                            modifier = Modifier

                                .fillMaxWidth()

                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))

                                .clickable(enabled = showMenuSheet) {

                                    if (playbackState.sleepTimerActive) {

                                        menuContentState = 3

                                    } else {

                                        menuContentState = 1

                                    }

                                }

                                .padding(16.dp),

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            Icon(

                                imageVector = if (playbackState.sleepTimerActive) Icons.Rounded.Close else Icons.Rounded.Bedtime,

                                contentDescription = "Sleep Timer",

                                tint = if (playbackState.sleepTimerActive) MaterialTheme.colorScheme.primary else Color.White,

                                modifier = Modifier.size(24.dp)

                            )

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (playbackState.sleepTimerActive) "Cancel Sleep Timer" else "Sleep Timer",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                if (playbackState.sleepTimerActive) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (playbackState.sleepTimerEndOfTrack) {
                                            "Stops at end of track"
                                        } else {
                                            "Pauses in ${formatSleepTimerRemaining(sleepTimerRemainingMs)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                }
                            }

                        }

                        

                        Row(

                            modifier = Modifier

                                .fillMaxWidth()

                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))

                                .clickable(enabled = showMenuSheet) {

                                    menuContentState = 4

                                }

                                .padding(16.dp),

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            Icon(

                                imageVector = Icons.Rounded.FileDownload,

                                contentDescription = "Download to Folder",

                                tint = Color.White,

                                modifier = Modifier.size(24.dp)

                            )

                            Spacer(modifier = Modifier.width(16.dp))

                            Text(

                                text = "Download to Folder",

                                style = MaterialTheme.typography.titleMedium,

                                color = Color.White

                            )

                        }

                        val audioQualityMap by actionViewModel.audioQuality.collectAsStateWithLifecycle()
                        val nerdStats by com.nocturne.music.core.sources.NerdStats.current.collectAsStateWithLifecycle()
                        val currentMediaId = currentMediaItem?.mediaId ?: playbackState.nowPlaying.mediaId
                        val currentUri = currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                        val isLocalTrack = com.nocturne.music.core.playback.PlaybackFallback.shouldSkipFallback(
                            currentMediaId,
                            currentUri
                        )
                        val currentQuality = audioQualityMap[currentMediaId]
                        val isDirectOriginal = !isLocalTrack &&
                            currentQuality == null &&
                            (currentUri.contains("direct=1") ||
                                currentUri.contains("fallback=1") ||
                                nerdStats?.sourceName.equals("YouTube", ignoreCase = true))

                        val upgradeSubtitle = when {
                            isLocalTrack -> "Not available for local files"
                            nerdStats?.isDolbyAtmos == true -> "Playing Dolby Atmos"
                            currentQuality?.lossless == true || nerdStats?.isLossless == true ->
                                "Playing ${currentQuality?.codec ?: "Lossless"} · Retry higher"
                            !isDirectOriginal && !nerdStats?.sourceName.isNullOrBlank() ->
                                "Playing ${nerdStats?.sourceName} · Retry lossless"
                            else -> "Retry lossless / Hi-Res audio"
                        }
                        val originalSubtitle = when {
                            isLocalTrack -> "Already using local audio"
                            isDirectOriginal -> "Playing original YouTube audio"
                            else -> "Switch to real audio without upgrade"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .clickable(enabled = showMenuSheet && !isLocalTrack) {
                                    actionViewModel.manualUpgradeQuality()
                                    closeMenu()
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Upgrade Quality",
                                tint = if (isLocalTrack) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Upgrade Quality",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isLocalTrack) Color.White.copy(alpha = 0.4f) else Color.White
                                )
                                Text(
                                    text = upgradeSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = if (isLocalTrack) 0.3f else 0.65f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .clickable(enabled = showMenuSheet && !isLocalTrack) {
                                    actionViewModel.revertToOriginalAudio()
                                    closeMenu()
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Original Audio",
                                tint = if (isLocalTrack) Color.White.copy(alpha = 0.4f) else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Original Audio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isLocalTrack) Color.White.copy(alpha = 0.4f) else Color.White
                                )
                                Text(
                                    text = originalSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = if (isLocalTrack) 0.3f else 0.65f)
                                )
                            }
                        }

                    }

                }

                1 -> {

                    // Sleep Timer Presets

                    Column {

                        val presets = listOf(

                            Pair("5 minutes", 5 * 60 * 1000L),

                            Pair("15 minutes", 15 * 60 * 1000L),

                            Pair("30 minutes", 30 * 60 * 1000L),

                            Pair("45 minutes", 45 * 60 * 1000L),

                            Pair("1 hour", 60 * 60 * 1000L)

                        )

                        

                        presets.forEach { (label, durationMs) ->

                            Row(

                                modifier = Modifier

                                    .fillMaxWidth()

                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))

                                    .clickable {
                                        onStartSleepTimer(durationMs)
                                        onAlert("Sleep timer set for ${formatSleepTimerDuration(durationMs)}")
                                        closeMenu()
                                    }

                                    .padding(horizontal = 16.dp, vertical = 14.dp),

                                verticalAlignment = Alignment.CenterVertically

                            ) {

                                Text(

                                    text = label,

                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),

                                    color = Color.White

                                )

                            }

                        }

                        

                        Row(

                            modifier = Modifier

                                .fillMaxWidth()

                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))

                                .clickable {
                                    onStartSleepTimerEndOfTrack()
                                    onAlert("Sleep timer will stop at end of track")
                                    closeMenu()
                                }

                                .padding(horizontal = 16.dp, vertical = 14.dp),

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            Text(

                                text = "Stop at end of track",

                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),

                                color = Color.White

                            )

                        }

                        

                        Spacer(modifier = Modifier.height(16.dp))

                        Spacer(modifier = Modifier.fillMaxWidth().height(1.dp).background(NocturneThemeColors.surfaceElevated))

                        Spacer(modifier = Modifier.height(16.dp))

                        

                        Row(

                            modifier = Modifier

                                .fillMaxWidth()

                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))

                                .clickable { menuContentState = 2 }

                                .padding(horizontal = 16.dp, vertical = 14.dp),

                            verticalAlignment = Alignment.CenterVertically,

                            horizontalArrangement = Arrangement.SpaceBetween

                        ) {

                            Text(

                                text = "Custom",

                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),

                                color = Color.White

                            )

                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Custom", tint = Color.Gray)

                        }

                    }

                }

                2 -> {

                    // Custom Sleep Timer

                    var customMinutes by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("15") }

                    Column {

                        Row(

                            modifier = Modifier

                                .fillMaxWidth()

                                .padding(vertical = 24.dp),

                            horizontalArrangement = Arrangement.Center,

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            OutlinedTextField(

                                value = customMinutes,

                                onValueChange = { newValue -> 

                                    if (newValue.isEmpty() || newValue.all { it.isDigit() }) {

                                        customMinutes = newValue

                                    }

                                },

                                textStyle = androidx.compose.ui.text.TextStyle(

                                    color = Color.White,

                                    fontSize = 32.sp,

                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,

                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center

                                ),

                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),

                                suffix = { Text("min", color = Color.Gray, fontSize = 20.sp) },

                                modifier = Modifier.width(160.dp),

                                colors = OutlinedTextFieldDefaults.colors(

                                    focusedBorderColor = MaterialTheme.colorScheme.primary,

                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),

                                    focusedContainerColor = Color.Transparent,

                                    unfocusedContainerColor = Color.Transparent

                                )

                            )

                        }

                        

                        Button(

                            onClick = {
                                val mins = (customMinutes.toLongOrNull() ?: 15L).coerceIn(1L, 1440L)
                                onStartSleepTimer(mins * 60 * 1000L)
                                onAlert("Sleep timer set for $mins min")
                                closeMenu()
                            },

                            modifier = Modifier.fillMaxWidth(),

                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),

                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),

                            contentPadding = PaddingValues(vertical = 16.dp)

                        ) {

                            Text("Start Timer", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 16.sp)

                        }

                    }

                }

                3 -> {

                    // Cancel Sleep Timer

                    Column {

                        Text(

                            text = "Are you sure you want to turn off the sleep timer?",

                            color = Color.Gray,

                            modifier = Modifier.padding(bottom = 24.dp)

                        )

                        

                        Row(

                            modifier = Modifier.fillMaxWidth(),

                            horizontalArrangement = Arrangement.End

                        ) {

                            androidx.compose.material3.TextButton(

                                onClick = { menuContentState = 0 }

                            ) {

                                Text("Cancel", color = Color.Gray)

                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Button(

                                onClick = {
                                    onCancelSleepTimer()
                                    onAlert("Sleep timer cancelled")
                                    closeMenu()
                                },

                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)

                            ) {

                                Text("Stop Timer", color = Color.White)

                            }

                        }

                    }

                }

                4 -> {

                    // Download to Folder

                    

                    Column {

                        Row(

                            modifier = Modifier

                                .fillMaxWidth()

                                .clip(RoundedCornerShape(12.dp))

                                .pressableScale()

                                .clickable { menuContentState = 5 }

                                .padding(vertical = 12.dp),

                            verticalAlignment = Alignment.CenterVertically

                        ) {

                            Box(

                                modifier = Modifier

                                    .size(50.dp)

                                    .background(MaterialTheme.colorScheme.primary, CircleShape),

                                contentAlignment = Alignment.Center

                            ) {

                                Icon(Icons.Rounded.Add, contentDescription = "Create", tint = Color.White, modifier = Modifier.size(24.dp))

                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Text(

                                text = "New Folder",

                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),

                                color = MaterialTheme.colorScheme.primary

                            )

                        }

                        

                        androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {

                            items(downloadFolders) { playlist ->

                                Row(

                                    modifier = Modifier

                                        .fillMaxWidth()

                                        .clip(RoundedCornerShape(12.dp))

                                        .pressableScale()

                                        .clickable {

                                            if (currentMediaItem != null) {

                                                val trackId = currentMediaItem.mediaId

                                                val trackTitle = currentMediaItem.mediaMetadata.title?.toString() ?: "Unknown"

                                                val trackArtist = currentMediaItem.mediaMetadata.artist?.toString() ?: "Unknown"

                                                val trackThumb = currentMediaItem.mediaMetadata.originalArtworkUriString() ?: ""

                                                actionViewModel.startDownload(playlist.id, trackId, trackTitle, trackArtist, trackThumb)
                                                onAlert("Downloading '$trackTitle'")

                                            }

                                            closeMenu()

                                        }

                                        .padding(vertical = 12.dp),

                                    verticalAlignment = Alignment.CenterVertically

                                ) {

                                    Box(

                                        modifier = Modifier

                                            .size(50.dp)

                                            .clip(RoundedCornerShape(8.dp))

                                            .background(NocturneThemeColors.surface),

                                        contentAlignment = Alignment.Center

                                    ) {

                                        Icon(

                                            imageVector = Icons.Rounded.FileDownload,

                                            contentDescription = null,

                                            tint = Color.Gray,

                                            modifier = Modifier.size(24.dp)

                                        )

                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {

                                        Text(

                                            text = playlist.name,

                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),

                                            color = Color.White,

                                            maxLines = 1,

                                            overflow = TextOverflow.Ellipsis

                                        )

                                        Text(

                                            text = " songs",

                                            style = MaterialTheme.typography.bodyMedium,

                                            color = Color.White

                                        )

                                    }

                                }

                            }

                        }

                    }

                }

                5 -> {

                    // New Folder text field

                    androidx.compose.material3.OutlinedTextField(

                        value = newPlaylistName,

                        onValueChange = { newPlaylistName = it },

                        placeholder = { Text("Folder name", color = Color.Gray) },

                        singleLine = true,

                        modifier = Modifier.fillMaxWidth(),

                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(

                            focusedTextColor = Color.White,

                            unfocusedTextColor = Color.White

                        )

                    )

                }

            }

    }

    }

}



/**

 * Shared UI state for the extracted player content composables. Lives across

 * recomposition in PlayerScreen and is mutated by PlayerScreen, PlayerMainContent

 * and PlayerArtworkCard so every half always sees the same values.

 */

@Composable
private fun CrossfadingPlayerLyricsSlots(
    st: PlayerMainContentState,
    lyricsStyle: String,
    playbackState: PlaybackState,
    onSeek: (Long) -> Unit,
    artworkUri: String?,
    lyricsBlur: Boolean,
    isLyricsLoading: Boolean,
    syncedLyrics: Boolean,
    lyricsSourcesEmpty: Boolean,
    prioritizeSyllableSync: Boolean,
    currentSource: com.nocturne.music.core.music.lyrics.LyricsSource?,
    displaySource: com.nocturne.music.core.music.lyrics.LyricsSource?,
    lyricsProviderStates: Map<com.nocturne.music.core.music.lyrics.LyricsSource, com.nocturne.music.core.music.lyrics.LyricsProviderState>,
    onSelectLyricsProvider: (com.nocturne.music.core.music.lyrics.LyricsSource) -> Unit,
    onRefreshLyricsProviders: (() -> Unit)? = null,
    hazeState: dev.chrisbanes.haze.HazeState,
    transitionProgress: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        val lyricsKey0 = remember(st.slot0Lyrics, displaySource, prioritizeSyllableSync) {
            if (st.slot0Lyrics.isEmpty()) "slot0_empty" else {
                val wordSync = st.slot0Lyrics.any { it.words.isNotEmpty() && !it.wordsAreSynthetic }
                "${displaySource?.name}_${wordSync}_${st.slot0Lyrics.size}_${st.slot0Lyrics.firstOrNull()?.startTimeMs}_${st.slot0Lyrics.firstOrNull()?.text}"
            }
        }
        val lyricsKey1 = remember(st.slot1Lyrics, displaySource, prioritizeSyllableSync) {
            if (st.slot1Lyrics.isEmpty()) "slot1_empty" else {
                val wordSync = st.slot1Lyrics.any { it.words.isNotEmpty() && !it.wordsAreSynthetic }
                "${displaySource?.name}_${wordSync}_${st.slot1Lyrics.size}_${st.slot1Lyrics.firstOrNull()?.startTimeMs}_${st.slot1Lyrics.firstOrNull()?.text}"
            }
        }

        CrossfadingLyricsContainer(
            isTransitioning = st.xfadeState.isTransitioning,
            progress = transitionProgress,
            activeSlot = st.activeLyricsSlot,
            slot0Content = {
                androidx.compose.runtime.key(lyricsKey0) {
                    PlayerLyricsSlotView(
                        lyricsStyle = lyricsStyle,
                        lyrics = st.slot0Lyrics,
                        currentPositionFlow = st.slot0PositionFlow,
                        playbackState = playbackState,
                        onSeek = onSeek,
                        artworkUri = artworkUri,
                        lyricsBlur = lyricsBlur,
                        isLoading = isLyricsLoading && st.slot0Lyrics.isEmpty(),
                        syncedLyrics = syncedLyrics,
                        lyricsSourcesEmpty = lyricsSourcesEmpty,
                        prioritizeSyllableSync = prioritizeSyllableSync,
                        currentSource = currentSource,
                        displaySource = displaySource,
                        lyricsProviderStates = lyricsProviderStates,
                        onSelectLyricsProvider = onSelectLyricsProvider,
                        onRefreshLyricsProviders = onRefreshLyricsProviders,
                        hazeState = hazeState
                    )
                }
            },
            slot1Content = {
                androidx.compose.runtime.key(lyricsKey1) {
                    PlayerLyricsSlotView(
                        lyricsStyle = lyricsStyle,
                        lyrics = st.slot1Lyrics,
                        currentPositionFlow = st.slot1PositionFlow,
                        playbackState = playbackState,
                        onSeek = onSeek,
                        artworkUri = artworkUri,
                        lyricsBlur = lyricsBlur,
                        isLoading = isLyricsLoading && st.slot1Lyrics.isEmpty(),
                        syncedLyrics = syncedLyrics,
                        lyricsSourcesEmpty = lyricsSourcesEmpty,
                        prioritizeSyllableSync = prioritizeSyllableSync,
                        currentSource = currentSource,
                        displaySource = displaySource,
                        lyricsProviderStates = lyricsProviderStates,
                        onSelectLyricsProvider = onSelectLyricsProvider,
                        onRefreshLyricsProviders = onRefreshLyricsProviders,
                        hazeState = hazeState
                    )
                }
            }
        )
    }
}

@Composable
private fun PlayerLyricsSlotView(
    lyricsStyle: String,
    lyrics: List<com.nocturne.music.core.music.LyricLine>,
    currentPositionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    playbackState: PlaybackState,
    onSeek: (Long) -> Unit,
    artworkUri: String?,
    lyricsBlur: Boolean,
    isLoading: Boolean,
    syncedLyrics: Boolean,
    lyricsSourcesEmpty: Boolean,
    prioritizeSyllableSync: Boolean,
    currentSource: com.nocturne.music.core.music.lyrics.LyricsSource?,
    displaySource: com.nocturne.music.core.music.lyrics.LyricsSource?,
    lyricsProviderStates: Map<com.nocturne.music.core.music.lyrics.LyricsSource, com.nocturne.music.core.music.lyrics.LyricsProviderState>,
    onSelectLyricsProvider: (com.nocturne.music.core.music.lyrics.LyricsSource) -> Unit,
    onRefreshLyricsProviders: (() -> Unit)? = null,
    hazeState: dev.chrisbanes.haze.HazeState
) {
    when {
        lyricsStyle == LyricsStyleNormalizer.DYNAMIC -> {
            ModernDynamicLyricsView(
                lyrics = lyrics,
                currentPositionFlow = currentPositionFlow,
                playbackState = playbackState,
                onSeek = onSeek,
                artworkUri = artworkUri,
                lyricsBlur = lyricsBlur,
                showFluidBackground = false,
                syncedLyrics = syncedLyrics,
                prioritizeSyllableSync = prioritizeSyllableSync,
                currentSource = currentSource,
                displaySource = displaySource,
                lyricsProviderStates = lyricsProviderStates,
                onSelectLyricsProvider = onSelectLyricsProvider,
                onRefreshLyricsProviders = onRefreshLyricsProviders,
                hazeState = hazeState,
                modifier = Modifier.fillMaxSize()
            )
        }
        lyricsStyle == LyricsStyleNormalizer.KINETIC -> {
            KineticLyricsView(
                lyrics = lyrics,
                currentPositionFlow = currentPositionFlow,
                playbackState = playbackState,
                onSeek = onSeek,
                artworkUri = artworkUri,
                lyricsBlur = lyricsBlur,
                syncedLyrics = syncedLyrics,
                currentSource = currentSource,
                displaySource = displaySource,
                isLoading = isLoading,
                lyricsProviderStates = lyricsProviderStates,
                onSelectLyricsProvider = onSelectLyricsProvider,
                onRefreshLyricsProviders = onRefreshLyricsProviders,
                hazeState = hazeState,
                modifier = Modifier.fillMaxSize()
            )
        }
        lyricsStyle == LyricsStyleNormalizer.TIMELINE -> {
            TimelineLyricsView(
                lyrics = lyrics,
                currentPositionFlow = currentPositionFlow,
                playbackState = playbackState,
                onSeek = onSeek,
                artworkUri = artworkUri,
                lyricsBlur = lyricsBlur,
                syncedLyrics = syncedLyrics,
                currentSource = currentSource,
                displaySource = displaySource,
                isLoading = isLoading,
                lyricsProviderStates = lyricsProviderStates,
                onSelectLyricsProvider = onSelectLyricsProvider,
                onRefreshLyricsProviders = onRefreshLyricsProviders,
                hazeState = hazeState,
                modifier = Modifier.fillMaxSize()
            )
        }
        else -> {
            SyncedLyricsView(
                lyrics = lyrics,
                currentPositionFlow = currentPositionFlow,
                playbackState = playbackState,
                onSeek = onSeek,
                lyricsBlur = lyricsBlur,
                isLoading = isLoading,
                syncedLyrics = syncedLyrics,
                lyricsSourcesEmpty = lyricsSourcesEmpty,
                prioritizeSyllableSync = prioritizeSyllableSync,
                currentSource = currentSource,
                displaySource = displaySource,
                lyricsProviderStates = lyricsProviderStates,
                onSelectLyricsProvider = onSelectLyricsProvider,
                onRefreshLyricsProviders = onRefreshLyricsProviders,
                hazeState = hazeState,
                artworkUri = artworkUri,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@androidx.compose.runtime.Stable
private class PlayerMainContentState(initialLyrics: List<com.nocturne.music.core.music.LyricLine> = emptyList()) {

    var isLyricsOpen by androidx.compose.runtime.mutableStateOf(false)

    var showExtraControls by androidx.compose.runtime.mutableStateOf(false)

    var activeLyricsSlot by androidx.compose.runtime.mutableStateOf(0)

    val xfadeState = CrossfadeVisualState()

    val canvasLighting = CanvasLightingHolder()

    var isControlsHidden by androidx.compose.runtime.mutableStateOf(false)

    var isArtworkExpanded by androidx.compose.runtime.mutableStateOf(false)

    var slot0Lyrics by androidx.compose.runtime.mutableStateOf<List<com.nocturne.music.core.music.LyricLine>>(initialLyrics)

    var slot1Lyrics by androidx.compose.runtime.mutableStateOf<List<com.nocturne.music.core.music.LyricLine>>(emptyList())

    val slot0PositionFlow = kotlinx.coroutines.flow.MutableStateFlow(0L)

    val slot1PositionFlow = kotlinx.coroutines.flow.MutableStateFlow(0L)

    var transitionProgressTarget by androidx.compose.runtime.mutableStateOf(0f)

    var interactionCounter by androidx.compose.runtime.mutableStateOf(0)

    var showPlaylistSheet by androidx.compose.runtime.mutableStateOf(false)

    var showQueueSheet by androidx.compose.runtime.mutableStateOf(false)

    var showMenuSheet by androidx.compose.runtime.mutableStateOf(false)

    var menuTriggerBounds: androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect.Zero

    var playlistTriggerBounds: androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect.Zero

    var queueTriggerBounds: androidx.compose.ui.geometry.Rect = androidx.compose.ui.geometry.Rect.Zero

    var menuTriggerAlpha by androidx.compose.runtime.mutableStateOf(1f)

    var playlistTriggerAlpha by androidx.compose.runtime.mutableStateOf(1f)

    var queueTriggerAlpha by androidx.compose.runtime.mutableStateOf(1f)

    var showDownloadSheet by androidx.compose.runtime.mutableStateOf(false)

    var showAudioPipelineDialog by androidx.compose.runtime.mutableStateOf(false)

    var alertMessage by androidx.compose.runtime.mutableStateOf<String?>(null)

    var alertCounter by androidx.compose.runtime.mutableStateOf(0)

    fun showAlert(message: String) {
        alertMessage = message
        alertCounter++
    }

    val nextPositionFlow: kotlinx.coroutines.flow.MutableStateFlow<Long>

        get() = if (activeLyricsSlot == 0) slot1PositionFlow else slot0PositionFlow

}

@Composable
private fun PlayerAlertBanner(
    mainContentState: PlayerMainContentState,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(mainContentState.alertCounter) {
        if (mainContentState.alertMessage != null) {
            kotlinx.coroutines.delay(2200L)
            mainContentState.alertMessage = null
        }
    }

    val message = mainContentState.alertMessage
    androidx.compose.animation.AnimatedVisibility(
        visible = message != null,
        enter = androidx.compose.animation.fadeIn(tween(180)) +
            androidx.compose.animation.slideInVertically(tween(220)) { -it / 2 },
        exit = androidx.compose.animation.fadeOut(tween(180)) +
            androidx.compose.animation.slideOutVertically(tween(180)) { -it / 2 },
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 12.dp, start = 24.dp, end = 24.dp)
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xEB000000),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}



/**

 * Extracted from PlayerScreen to keep that composable under the ART verifier's

 * method-size limit (VerifyError on class load for very large methods). Holds the

 * lyrics containers (default + swept style) and the controls column. All mutable

 * UI state lives on [PlayerMainContentState] so both halves stay in sync.

 */

/**
 * Isolates a small restart scope around playbackState reads so a track metadata/buffering update
 * recomposes only the affected controls/metadata block instead of the entire 1600-line
 * PlayerMainContent body. State reads inside [content] via the supplied value never invalidate
 * the parent PlayerMainContent scope.
 */
@Composable
private fun ObservePlaybackState(
    playbackStateState: State<PlaybackState>,
    content: @Composable (PlaybackState) -> Unit,
) {
    content(playbackStateState.value)
}

@Composable
private fun ObserveNowPlaying(
    playbackStateState: State<PlaybackState>,
    content: @Composable (NowPlayingState, androidx.media3.common.MediaItem?) -> Unit,
) {
    val snapshot by remember(playbackStateState) {
        derivedStateOf {
            val pb = playbackStateState.value
            pb.nowPlaying to pb.currentMediaItem
        }
    }
    content(snapshot.first, snapshot.second)
}

/**
 * Keeps the Now Playing transport glyph stable while buffering: buffering makes Media3 report
 * isPlaying=false even when playback was active (seek/stall) or just requested. Retain the last
 * settled play/pause icon through the buffering interval so the button never flips to a spinner
 * or briefly toggles Play/Pause while the seekbar shows the loading sweep.
 */
@Composable
private fun stableTransportIsPlaying(isPlaying: Boolean, isBuffering: Boolean): Boolean {
    val lastStablePlaying = remember { booleanArrayOf(isPlaying) }
    if (!isBuffering) {
        lastStablePlaying[0] = isPlaying
        return isPlaying
    }
    return lastStablePlaying[0] || isPlaying
}

@Composable

private fun PlayerMainContent(

    st: PlayerMainContentState,

    hazeState: dev.chrisbanes.haze.HazeState,

    playbackStateState: State<PlaybackState>,

    currentPositionFlow: kotlinx.coroutines.flow.StateFlow<Long>,

    lyricsStyle: String,

    lyricsBlur: Boolean,

    isLyricsLoading: Boolean,

    showBlurredCanvas: Boolean,

    controlsOffsetY: Float,

    controlsAlpha: Float,

    crossfadeLiveState: com.nocturne.music.core.playback.CrossfadeCoordinator.CrossfadeState,

    isImmersive: Boolean = false,

    isCanvasActive: Boolean = false,

    isCanvasMode: Boolean = false,

    isCanvasMinimized: Boolean = false,

    canvasMinimizeProgress: Float = 0f,

    canvasFrameTickProvider: () -> Int = { 0 },

    onWakeControls: () -> Unit = {},

    onToggleCanvasImmersive: () -> Unit = {},

    onToggleArtworkImmersive: () -> Unit = {},

    onNext: () -> Unit,

    onPrevious: () -> Unit,

    onPlayPause: () -> Unit,

    onShuffleClick: () -> Unit,

    onRepeatClick: () -> Unit,

    transitionProgress: Float,

    lyricsAnimProgressProvider: () -> Float,
    isLyricsVisible: Boolean,
    isReducedMotion: Boolean = false,
    isPlayerVisible: Boolean = true,
    onSeek: (Long) -> Unit,

    onArtistClick: (String) -> Unit,

    onAlbumClick: ((String) -> Unit)? = null,

    onStartSleepTimer: (Long) -> Unit,

    onStartSleepTimerEndOfTrack: () -> Unit,

    onCancelSleepTimer: () -> Unit,

    useUnifiedMorphSlots: Boolean = false,
    expansionProgressProvider: () -> Float = { 1f },
    isCircleEntryProvider: () -> Boolean = { false },
    targetCoordinates: PlayerTargetCoordinates? = null,
    deckState: PlayerOverlayDeckState? = null,
    playerRootCoordsProvider: () -> LayoutCoordinates? = { null },

    swipeTrackTransition: SwipeTrackTransitionState = remember { SwipeTrackTransitionState() },

    actionViewModel: PlayerActionViewModel

) {

    val progressBarStyle by actionViewModel.userPreferencesManager.progressBarStyleFlow.collectAsStateWithLifecycle()

    val musicQuality by actionViewModel.userPreferencesManager.musicQualityFlow.collectAsStateWithLifecycle()

    val audioQualityMap by actionViewModel.audioQuality.collectAsStateWithLifecycle()

    val syncedLyrics by actionViewModel.userPreferencesManager.syncedLyricsFlow.collectAsStateWithLifecycle()

    val crossfadeLiveState by actionViewModel.crossfadeState.collectAsStateWithLifecycle()

    val isEngineCrossfading = crossfadeLiveState.isCrossfading

    val lyricsSources by actionViewModel.userPreferencesManager.lyricsSourcesFlow.collectAsStateWithLifecycle()

    val prioritizeSyllableSync by actionViewModel.userPreferencesManager.prioritizeSyllableSyncFlow.collectAsStateWithLifecycle()

    val currentLyricsSource by actionViewModel.currentLyricsSource.collectAsStateWithLifecycle()

    val currentDisplaySource by actionViewModel.currentDisplaySource.collectAsStateWithLifecycle()

    val lyricsProviderStates by actionViewModel.lyricsProviderStates.collectAsStateWithLifecycle()



    NonInlineBlock {

            Box(modifier = Modifier.fillMaxSize()) {

                // Default/Synced LyricsView: stays inside the masked offscreen box (Swept, Kinetic & Timeline render true edge-to-edge)

                if (lyricsStyle != LyricsStyleNormalizer.ASTEL_STYLE && lyricsStyle != LyricsStyleNormalizer.KINETIC && lyricsStyle != LyricsStyleNormalizer.TIMELINE && isLyricsVisible) {

                    CrossfadingPlayerLyricsSlots(
                        st = st,
                        lyricsStyle = lyricsStyle,
                        playbackState = playbackStateState.value,
                        onSeek = onSeek,
                        artworkUri = playbackStateState.value.currentMediaItem?.mediaMetadata?.originalArtworkUriString(),
                        lyricsBlur = lyricsBlur,
                        isLyricsLoading = isLyricsLoading,
                        syncedLyrics = syncedLyrics,
                        lyricsSourcesEmpty = lyricsSources.isEmpty(),
                        prioritizeSyllableSync = prioritizeSyllableSync,
                        currentSource = currentLyricsSource,
                        displaySource = currentDisplaySource,
                        lyricsProviderStates = lyricsProviderStates,
                        onSelectLyricsProvider = actionViewModel::selectLyricsProvider,
                        onRefreshLyricsProviders = actionViewModel::refreshLyricsSearch,
                        hazeState = hazeState,
                        transitionProgress = transitionProgress,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                val progress = lyricsAnimProgressProvider()
                                alpha = progress
                                translationY = if (isReducedMotion) 0f else (size.height * 0.12f * (1f - progress))
                            }
                    )

                }



                // Controls View

                val isLandscape = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
                val landscapeCompactDeck = isLandscape && LocalConfiguration.current.screenHeightDp < 480
                val playerControlMetrics = resolvePlayerControlMetrics(
                    screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat(),
                    screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat(),
                )
                val actionBtnSize = if (landscapeCompactDeck) 48.dp else 54.dp
                val actionIconSize = if (landscapeCompactDeck) 22.dp else 24.dp
                val addIconSize = if (landscapeCompactDeck) 24.dp else 28.dp
                val extraOuterSize = if (landscapeCompactDeck) 48.dp else 52.dp
                val extraInnerSize = if (landscapeCompactDeck) 46.dp else 48.dp
                val extraIconSize = if (landscapeCompactDeck) 22.dp else 26.dp

                val isControlsVisible by remember {
                    androidx.compose.runtime.derivedStateOf {
                        !st.isLyricsOpen || lyricsAnimProgressProvider() < 0.995f
                    }
                }

                if (isControlsVisible) {

                    val lyricsPointerBlocker = if (st.isLyricsOpen) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    } else Modifier

                    val canvasTapModifier = if (!st.isLyricsOpen && isCanvasMode) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleCanvasImmersive
                        )
                    } else Modifier

                    val renderControlsDeck: @Composable (Modifier) -> Unit = { deckContainerModifier ->

                        // Controls container (from minor upper side of music name down to bottom).
                        // Empty space taps and button taps here must NEVER trigger immersive mode.
                        Box(

                            modifier = deckContainerModifier

                                .clickable(

                                    interactionSource = remember { MutableInteractionSource() },

                                    indication = null,

                                    enabled = true,

                                    onClick = { /* Consume clicks in controls & pill area to prevent toggling immersive mode */ }

                                )

                        ) {

                            Column(

                                modifier = Modifier

                                    .fillMaxWidth()

                                    .padding(

                                        start = if (isLandscape && !isCanvasMode) 12.dp else (24.dp - 10.dp * canvasMinimizeProgress).coerceAtLeast(14.dp),

                                        end = if (isLandscape && !isCanvasMode) 24.dp else (24.dp - 10.dp * canvasMinimizeProgress).coerceAtLeast(14.dp),

                                        bottom = if (isLandscape) (8.dp + 4.dp * canvasMinimizeProgress) else (12.dp * canvasMinimizeProgress).coerceAtLeast(0.dp)

                                    )

                            ) {

                                // 1. Title Row & Symmetrical Adaptive Canvas Pill

                                val titleRowHeight = (if (landscapeCompactDeck) 54.dp else 58.dp) + 16.dp * canvasMinimizeProgress

                                Box(

                                    modifier = Modifier

                                        .fillMaxWidth()

                                        .height(titleRowHeight)

                                ) {

                                    // Symmetrical Frosted Glass Pill with Liquid Glass Lensing (1:1 lockstep with Title Row bounds).
                                    // Kept mounted while isCanvasMode so Haze RenderEffect never cold-flashes on Normal <-> Immersive toggle.

                                    if (isCanvasMode) {

                                        val pillRadius = 37.dp

                                        val nodes = st.canvasLighting.nodes
                                        val node0 = nodes.getOrNull(0) ?: CanvasLightingNode(0.12f, 0f, Color.White)
                                        val node1 = nodes.getOrNull(1) ?: CanvasLightingNode(0.31f, 0f, Color.White)
                                        val node2 = nodes.getOrNull(2) ?: CanvasLightingNode(0.50f, 0f, Color.White)
                                        val node3 = nodes.getOrNull(3) ?: CanvasLightingNode(0.69f, 0f, Color.White)
                                        val node4 = nodes.getOrNull(4) ?: CanvasLightingNode(0.88f, 0f, Color.White)

                                        // Complete void threshold: if maxLum < 0.015 (pitch black), voidFactor = 0 (strictly no reflection)
                                        val voidFactor = ((st.canvasLighting.maxLuminance - 0.015f) / 0.035f).coerceIn(0f, 1f)

                                        // Independent animated alpha & tint for each stationary node.
                                        // Fixed spatial locations mean zero horizontal shift/sliding across the rim.
                                        // Smooth 260ms easing ensures smooth animated fade when entering dark/black scenes.
                                        val animatedLum0 by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (node0.luminance >= 0.02f) node0.luminance else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                            label = "pill_node0_lum"
                                        )
                                        val animatedTint0 by androidx.compose.animation.animateColorAsState(
                                            targetValue = node0.tintColor,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.LinearEasing),
                                            label = "pill_node0_tint"
                                        )

                                        val animatedLum1 by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (node1.luminance >= 0.02f) node1.luminance else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                            label = "pill_node1_lum"
                                        )
                                        val animatedTint1 by androidx.compose.animation.animateColorAsState(
                                            targetValue = node1.tintColor,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.LinearEasing),
                                            label = "pill_node1_tint"
                                        )

                                        val animatedLum2 by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (node2.luminance >= 0.02f) node2.luminance else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                            label = "pill_node2_lum"
                                        )
                                        val animatedTint2 by androidx.compose.animation.animateColorAsState(
                                            targetValue = node2.tintColor,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.LinearEasing),
                                            label = "pill_node2_tint"
                                        )

                                        val animatedLum3 by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (node3.luminance >= 0.02f) node3.luminance else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                            label = "pill_node3_lum"
                                        )
                                        val animatedTint3 by androidx.compose.animation.animateColorAsState(
                                            targetValue = node3.tintColor,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.LinearEasing),
                                            label = "pill_node3_tint"
                                        )

                                        val animatedLum4 by androidx.compose.animation.core.animateFloatAsState(
                                            targetValue = if (node4.luminance >= 0.02f) node4.luminance else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                            label = "pill_node4_lum"
                                        )
                                        val animatedTint4 by androidx.compose.animation.animateColorAsState(
                                            targetValue = node4.tintColor,
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.LinearEasing),
                                            label = "pill_node4_tint"
                                        )

                                        val morphSettledState = LocalPlayerMorphSettled.current
                                        Box(

                                            modifier = Modifier

                                                .matchParentSize()

                                                .graphicsLayer {
                                                    alpha = canvasMinimizeProgress.coerceAtLeast(0.004f)
                                                }

                                                .clip(RoundedCornerShape(pillRadius))

                                                .background(NocturneThemeColors.canvas.copy(alpha = 0.52f))

                                                .then(

                                                    Modifier.optimizedHazeEffect(

                                                        state = hazeState,

                                                        style = HazeStyle(

                                                            backgroundColor = NocturneThemeColors.canvas.copy(alpha = 0.42f),

                                                            tints = listOf(

                                                                HazeTint(Color.White.copy(alpha = 0.08f)),

                                                                HazeTint(Color.Black.copy(alpha = 0.28f))

                                                            ),

                                                            blurRadius = 38.dp,

                                                            noiseFactor = 0f,

                                                            fallbackTint = HazeTint(Color.Transparent)

                                                        )

                                                    ) {

                                                        val settled = morphSettledState?.value ?: true
                                                        inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(0.5f)

                                                        blurEnabled = settled
                                                        canDrawArea = { settled && canvasMinimizeProgress > 0.005f }

                                                    }

                                                )

                                                .drawWithCache {

                                                    val strokeWidth = 1.35.dp.toPx()

                                                    val inset = strokeWidth / 2f

                                                    val radiusPx = pillRadius.toPx()

                                                    val rimRadiusPx = (radiusPx - inset).coerceAtLeast(0f)

                                                    // Open Top Meniscus Path: Covers only the upward rim and shoulders; zero bottom stroke

                                                    val topMeniscusPath = Path().apply {

                                                        moveTo(inset, inset + rimRadiusPx)

                                                        arcTo(

                                                            rect = Rect(inset, inset, inset + rimRadiusPx * 2f, inset + rimRadiusPx * 2f),

                                                            startAngleDegrees = 180f,

                                                            sweepAngleDegrees = 90f,

                                                            forceMoveTo = false

                                                        )

                                                        lineTo(size.width - inset - rimRadiusPx, inset)

                                                        arcTo(

                                                            rect = Rect(size.width - inset - rimRadiusPx * 2f, inset, size.width - inset, inset + rimRadiusPx * 2f),

                                                            startAngleDegrees = 270f,

                                                            sweepAngleDegrees = 90f,

                                                            forceMoveTo = false

                                                        )

                                                    }

                                                    // Calculate individual alpha for each stationary node:
                                                    // Perceptual response curve makes minor light in dark scenes (0.02 - 0.15) clearly visible (0.28 - 0.45)
                                                    // Each node fades smoothly to 0 over 260ms when the canvas goes black
                                                    val alpha0 = if (animatedLum0 > 0.01f) ((0.15f + 0.80f * java.lang.Math.pow(animatedLum0.toDouble(), 0.65).toFloat()) * voidFactor * canvasMinimizeProgress).coerceIn(0f, 0.95f) else 0f
                                                    val alpha1 = if (animatedLum1 > 0.01f) ((0.15f + 0.80f * java.lang.Math.pow(animatedLum1.toDouble(), 0.65).toFloat()) * voidFactor * canvasMinimizeProgress).coerceIn(0f, 0.95f) else 0f
                                                    val alpha2 = if (animatedLum2 > 0.01f) ((0.15f + 0.80f * java.lang.Math.pow(animatedLum2.toDouble(), 0.65).toFloat()) * voidFactor * canvasMinimizeProgress).coerceIn(0f, 0.95f) else 0f
                                                    val alpha3 = if (animatedLum3 > 0.01f) ((0.15f + 0.80f * java.lang.Math.pow(animatedLum3.toDouble(), 0.65).toFloat()) * voidFactor * canvasMinimizeProgress).coerceIn(0f, 0.95f) else 0f
                                                    val alpha4 = if (animatedLum4 > 0.01f) ((0.15f + 0.80f * java.lang.Math.pow(animatedLum4.toDouble(), 0.65).toFloat()) * voidFactor * canvasMinimizeProgress).coerceIn(0f, 0.95f) else 0f

                                                    // Stationary multi-stop meniscus brush:
                                                    // Nodes are pinned at fixed coordinates (0.12, 0.31, 0.50, 0.69, 0.88), completely eliminating
                                                    // any horizontal shifting/sliding artifacts. Each location on the rim reflects its own light.
                                                    val stationaryLensingBrush = if (alpha0 > 0.01f || alpha1 > 0.01f || alpha2 > 0.01f || alpha3 > 0.01f || alpha4 > 0.01f) {
                                                        Brush.horizontalGradient(
                                                            0.00f to Color.Transparent,
                                                            0.03f to animatedTint0.copy(alpha = alpha0 * 0.5f),
                                                            0.12f to animatedTint0.copy(alpha = alpha0),
                                                            0.31f to animatedTint1.copy(alpha = alpha1),
                                                            0.50f to animatedTint2.copy(alpha = alpha2),
                                                            0.69f to animatedTint3.copy(alpha = alpha3),
                                                            0.88f to animatedTint4.copy(alpha = alpha4),
                                                            0.97f to animatedTint4.copy(alpha = alpha4 * 0.5f),
                                                            1.00f to Color.Transparent
                                                        )
                                                    } else null

                                                    onDrawWithContent {
                                                        drawContent()

                                                        if (stationaryLensingBrush != null) {
                                                            drawPath(
                                                                path = topMeniscusPath,
                                                                brush = stationaryLensingBrush,
                                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                                            )
                                                        }
                                                    }
                                                }
                                        )

                                    }



                                    Row(

                                        modifier = Modifier

                                            .fillMaxSize()

                                            .padding(

                                                start = (18.dp * canvasMinimizeProgress).coerceAtLeast(0.dp),

                                                end = (14.dp * canvasMinimizeProgress).coerceAtLeast(0.dp)

                                            ),

                                        horizontalArrangement = Arrangement.SpaceBetween,

                                        verticalAlignment = Alignment.CenterVertically

                                    ) {
                                    ObserveNowPlaying(playbackStateState) { np, nowMediaItem ->
                                    val currentMediaItem = nowMediaItem
                                    val currentTitle = np.title ?: "No Track"
                                    val currentArtist = np.artist ?: "Unknown"

                                    // Title & Artist

                                    val displayTitle = if (st.xfadeState.isTransitioning && transitionProgress > 0.35f && !st.xfadeState.incomingTitleSnapshot.isNullOrEmpty()) {

                                        st.xfadeState.incomingTitleSnapshot!!

                                    } else if (st.xfadeState.lastSettledTitle.isNotEmpty() && (currentMediaItem?.mediaId == st.xfadeState.incomingTrackIdSnapshot || st.xfadeState.incomingTrackIdSnapshot == null)) {

                                        st.xfadeState.lastSettledTitle

                                    } else currentTitle



                                    val displayArtist = if (st.xfadeState.isTransitioning && transitionProgress > 0.35f && !st.xfadeState.incomingArtistSnapshot.isNullOrEmpty()) {

                                        st.xfadeState.incomingArtistSnapshot!!

                                    } else if (st.xfadeState.lastSettledArtist.isNotEmpty() && (currentMediaItem?.mediaId == st.xfadeState.incomingTrackIdSnapshot || st.xfadeState.incomingTrackIdSnapshot == null)) {

                                        st.xfadeState.lastSettledArtist

                                    } else currentArtist



                                    val titleFontSize = ((if (landscapeCompactDeck) 20f else 24f) - (if (landscapeCompactDeck) 4.5f else 7.5f) * canvasMinimizeProgress).sp

                                    val artistFontSize = ((if (landscapeCompactDeck) 15f else 18f) - (if (landscapeCompactDeck) 2.5f else 4.5f) * canvasMinimizeProgress).sp



                                    val currentVideoId = currentMediaItem?.mediaId ?: ""

                                    val rawAlbumId = currentMediaItem?.mediaMetadata?.extras?.getString("albumId")

                                    val albumId = rawAlbumId?.takeIf { it.startsWith("MPRE") || it.startsWith("OLAK") }



                                    var resolvedLinks by remember(currentVideoId) { mutableStateOf<com.nocturne.music.core.music.TrackLinks?>(null) }

                                    LaunchedEffect(currentVideoId) {

                                        if (shouldFetchTrackLinks(currentVideoId)) {

                                            resolvedLinks = actionViewModel.getTrackLinks(currentVideoId)

                                        }

                                    }

                                    val activeAlbumId = albumId ?: resolvedLinks?.albumId



                                    var titleOverflowing by remember { mutableStateOf(false) }



                                    val titleStyle = MaterialTheme.typography.headlineMedium.copy(
                                        shadow = null,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        fontSize = titleFontSize,
                                        lineHeight = titleFontSize * if (landscapeCompactDeck) 1.15f else 1.25f
                                    )
                                    val artistStyle = MaterialTheme.typography.titleMedium.copy(
                                        shadow = null,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                        fontSize = artistFontSize
                                    )

                                    val primaryArtistIdFromExtras = currentMediaItem?.mediaMetadata?.extras?.getString("artistId")
                                        ?.takeIf { it.startsWith("UC") || it.startsWith("FE") }
                                    val browseIdsFromExtras = remember(currentMediaItem) {
                                        readArtistBrowseIdsFromExtras(currentMediaItem?.mediaMetadata?.extras)
                                    }
                                    val mergedArtistBrowseIds = remember(browseIdsFromExtras, resolvedLinks) {
                                        if (resolvedLinks?.artistBrowseIds.isNullOrEmpty()) {
                                            browseIdsFromExtras
                                        } else {
                                            browseIdsFromExtras + resolvedLinks!!.artistBrowseIds
                                        }
                                    }

                                    val artistCreditsList = remember(displayArtist, resolvedLinks, primaryArtistIdFromExtras, mergedArtistBrowseIds) {

                                        splitCreditLine(

                                            artist = displayArtist,

                                            primaryArtistId = resolvedLinks?.artistId ?: primaryArtistIdFromExtras,

                                            artistBrowseIds = mergedArtistBrowseIds,

                                        )

                                    }



                                    SideEffect {
                                        deckState?.let { ds ->
                                            ds.displayTitle = displayTitle
                                            ds.albumTargetId = activeAlbumId
                                        }
                                    }

                                    Column(

                                        modifier = Modifier

                                            .weight(1f)

                                            .padding(end = 12.dp),

                                        verticalArrangement = Arrangement.Center

                                    ) {

                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            if (useUnifiedMorphSlots) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(if (landscapeCompactDeck) 26.dp else 30.dp)
                                                        .onGloballyPositioned { coords ->
                                                            if (canvasMinimizeProgress <= 0.01f) {
                                                                val rootCoords = playerRootCoordsProvider()
                                                                val pos = if (rootCoords != null && rootCoords.isAttached && coords.isAttached) {
                                                                    rootCoords.localPositionOf(coords, Offset.Zero)
                                                                } else {
                                                                    coords.positionInRoot()
                                                                }
                                                                targetCoordinates?.let { tc ->
                                                                    tc.titleTopLeft = pos
                                                                    tc.titleWidthPx = coords.size.width.toFloat()
                                                                }
                                                            }
                                                        }
                                                )
                                            }

                                            Box(
                                                modifier = Modifier.graphicsLayer {
                                                    alpha = if (useUnifiedMorphSlots) computeMorphControlsHandoff(expansionProgressProvider()) else 1f
                                                }
                                            ) {
                                                androidx.compose.animation.AnimatedContent(

                                                    targetState = displayTitle,

                                                    transitionSpec = {
    val meta = swipeTrackTransition.metaTransitionIfRecent(
        android.os.SystemClock.uptimeMillis()
    )
    when (meta.motion) {
        SwipeMetaMotion.FADE -> {
            // Apple Music-style swipe: metadata leads with a subtle fade + vertical glide; the
            // stationary artwork crossfade starts shortly after (SWIPE_ARTWORK_START_DELAY_MS),
            // measured from the frame this metadata transition actually began.
            swipeTrackTransition.noteSwipeMetaFadeStarted(android.os.SystemClock.uptimeMillis())
            (
                fadeIn(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_IN_MS,
                        delayMillis = SwipeTrackTransitionState.META_FADE_IN_DELAY_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) + slideInVertically(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_IN_MS,
                        delayMillis = SwipeTrackTransitionState.META_FADE_IN_DELAY_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) { fullHeight ->
                    (fullHeight * SwipeTrackTransitionState.META_FADE_DRIFT_FRACTION).toInt()
                }
                ).togetherWith(
                fadeOut(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_OUT_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) + slideOutVertically(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_OUT_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) { fullHeight ->
                    -(fullHeight * SwipeTrackTransitionState.META_FADE_DRIFT_FRACTION).toInt()
                }
            )
        }
        SwipeMetaMotion.SLIDE -> {
            // Transport-button slide: outgoing metadata exits horizontally, incoming enters from
            // the opposite side over the same 300 ms as the artwork carousel.
            val dir = meta.direction
            (
                slideInHorizontally(
                    tween(SwipeTrackTransitionState.SLIDE_DURATION_MS, easing = FastOutSlowInEasing)
                ) { full -> dir * full } +
                    fadeIn(tween(160, easing = FastOutSlowInEasing))
                ).togetherWith(
                slideOutHorizontally(
                    tween(SwipeTrackTransitionState.SLIDE_DURATION_MS, easing = FastOutSlowInEasing)
                ) { full -> -dir * full } +
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
            )
        }
        SwipeMetaMotion.NONE -> {
            (fadeIn(tween(350, easing = FastOutSlowInEasing)) +
                slideInVertically(spring(dampingRatio = 0.75f, stiffness = 400f), initialOffsetY = { it / 4 })).togetherWith(
                fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                    slideOutVertically(spring(dampingRatio = 0.75f, stiffness = 400f), targetOffsetY = { -it / 4 })
            )
        }
    }
},

                                                    modifier = Modifier.clipToBounds(),

                                                    label = "player_title_anim"

                                                ) { t ->

                                                    MarqueeText(

                                                        text = t,

                                                        style = titleStyle,

                                                        color = Color.White,

                                                        enabled = true,

                                                        enableTextBlur = false,

                                                        onOverflowChange = { titleOverflowing = it },

                                                        modifier = Modifier.opensPage(activeAlbumId) { id ->

                                                            onAlbumClick?.invoke(id)

                                                        }

                                                    )

                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height((3.dp * (1f - canvasMinimizeProgress * 0.25f)).coerceAtLeast(2.dp)))

                                        Box(
                                            modifier = Modifier.graphicsLayer {
                                                if (useUnifiedMorphSlots) {
                                                    val p = expansionProgressProvider()
                                                    val artistP = FluidMorphCurve.transform(phaseProgress(p, 0.28f, 0.78f))
                                                    alpha = artistP
                                                    translationY = 14.dp.toPx() * (1f - artistP)
                                                }
                                            }
                                        ) {
                                        androidx.compose.animation.AnimatedContent(

                                            targetState = displayArtist,

                                            transitionSpec = {
    val meta = swipeTrackTransition.metaTransitionIfRecent(
        android.os.SystemClock.uptimeMillis()
    )
    when (meta.motion) {
        SwipeMetaMotion.FADE -> {
            // Apple Music-style swipe: metadata leads with a subtle fade + vertical glide; the
            // stationary artwork crossfade starts shortly after (SWIPE_ARTWORK_START_DELAY_MS),
            // measured from the frame this metadata transition actually began.
            swipeTrackTransition.noteSwipeMetaFadeStarted(android.os.SystemClock.uptimeMillis())
            (
                fadeIn(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_IN_MS,
                        delayMillis = SwipeTrackTransitionState.META_FADE_IN_DELAY_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) + slideInVertically(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_IN_MS,
                        delayMillis = SwipeTrackTransitionState.META_FADE_IN_DELAY_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) { fullHeight ->
                    (fullHeight * SwipeTrackTransitionState.META_FADE_DRIFT_FRACTION).toInt()
                }
                ).togetherWith(
                fadeOut(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_OUT_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) + slideOutVertically(
                    tween(
                        durationMillis = SwipeTrackTransitionState.META_FADE_OUT_MS,
                        easing = FastOutSlowInEasing,
                    )
                ) { fullHeight ->
                    -(fullHeight * SwipeTrackTransitionState.META_FADE_DRIFT_FRACTION).toInt()
                }
            )
        }
        SwipeMetaMotion.SLIDE -> {
            // Transport-button slide: outgoing metadata exits horizontally, incoming enters from
            // the opposite side over the same 300 ms as the artwork carousel.
            val dir = meta.direction
            (
                slideInHorizontally(
                    tween(SwipeTrackTransitionState.SLIDE_DURATION_MS, easing = FastOutSlowInEasing)
                ) { full -> dir * full } +
                    fadeIn(tween(160, easing = FastOutSlowInEasing))
                ).togetherWith(
                slideOutHorizontally(
                    tween(SwipeTrackTransitionState.SLIDE_DURATION_MS, easing = FastOutSlowInEasing)
                ) { full -> -dir * full } +
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
            )
        }
        SwipeMetaMotion.NONE -> {
            (fadeIn(tween(350, easing = FastOutSlowInEasing)) +
                slideInVertically(spring(dampingRatio = 0.75f, stiffness = 400f), initialOffsetY = { it / 4 })).togetherWith(
                fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                    slideOutVertically(spring(dampingRatio = 0.75f, stiffness = 400f), targetOffsetY = { -it / 4 })
            )
        }
    }
},

                                            modifier = Modifier.clipToBounds(),

                                            label = "player_artist_anim"

                                        ) { a ->

                                            val credits = if (a == displayArtist) artistCreditsList else splitCreditLine(a)

                                            ArtistCreditsMarquee(

                                                text = a,

                                                credits = credits,

                                                style = artistStyle,

                                                color = Color.White.copy(alpha = 0.78f),

                                                enabled = true,

                                                enableTextBlur = false,

                                                startDelayMillis = if (titleOverflowing) MARQUEE_ARTIST_STAGGER_MS else 0L,

                                                onOpenArtist = { browseId, name ->

                                                    val target = resolveClickedArtistTarget(

                                                        clickedBrowseId = browseId,

                                                        clickedName = name,

                                                        primaryArtistId = resolvedLinks?.artistId ?: primaryArtistIdFromExtras,

                                                        artistBrowseIds = mergedArtistBrowseIds,

                                                        credits = credits,

                                                    )

                                                    onArtistClick(target)

                                                }

                                            )

                                        }

                                        }

                                    }

                                    

                                    val endActionAreaWidth by androidx.compose.animation.core.animateDpAsState(
                                        targetValue = if (canvasMinimizeProgress > 0.01f) 96.dp else 92.dp,
                                        animationSpec = androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                        label = "endActionAreaWidth"
                                    )

                                    // Favorite and three-dot options aligned with the title/artist stack.
                                    // Kept mounted while minimising so the canvas pill can swap in mini controls.
                                    Box(
                                        modifier = Modifier.width(endActionAreaWidth),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        val moreAlpha = (1f - canvasMinimizeProgress * 1.5f).coerceIn(0f, 1f)
                                        val likeReveal = if (useUnifiedMorphSlots) {
                                            FluidMorphCurve.transform(phaseProgress(expansionProgressProvider(), 0.28f, 0.83f))
                                        } else 1f
                                        val likeAlpha = (moreAlpha * likeReveal).coerceIn(0f, 1f)
                                        val actionScale = lerpFloat(0.72f, 1f, likeReveal) * (0.80f + 0.20f * moreAlpha)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .graphicsLayer {
                                                        alpha = likeAlpha.coerceAtLeast(0.004f)
                                                        scaleX = actionScale
                                                        scaleY = actionScale
                                                        translationY = if (useUnifiedMorphSlots) 14.dp.toPx() * (1f - likeReveal) else 0f
                                                    }
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.10f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                LikeButton(
                                                    track = SearchResult(
                                                        videoId = currentMediaItem?.mediaId ?: "",
                                                        title = currentTitle,
                                                        uploader = currentArtist,
                                                        thumbnailUrl = currentMediaItem?.mediaMetadata?.originalArtworkUriString() ?: ""
                                                    ),
                                                    modifier = Modifier.size(44.dp),
                                                    iconSize = 23.dp,
                                                    showBackground = false,
                                                    unlikedColor = Color.White.copy(alpha = 0.95f),
                                                    likedColor = AppleMusicAccent,
                                                    hazeState = hazeState,
                                                    enabled = moreAlpha > 0.1f && (!useUnifiedMorphSlots || likeReveal > 0.25f),
                                                    onClick = { st.interactionCounter++ }
                                                )
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .onGloballyPositioned { coords -> st.menuTriggerBounds = coords.rectInRoot() }
                                                    .graphicsLayer {
                                                        alpha = (likeAlpha * st.menuTriggerAlpha).coerceIn(0f, 1f)
                                                        scaleX = actionScale
                                                        scaleY = actionScale
                                                        translationY = if (useUnifiedMorphSlots) 14.dp.toPx() * (1f - likeReveal) else 0f
                                                    }
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.10f))
                                                    .pressableScale(enabled = moreAlpha > 0.1f && (!useUnifiedMorphSlots || likeReveal > 0.25f))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.20f)),
                                                        enabled = moreAlpha > 0.1f && (!useUnifiedMorphSlots || likeReveal > 0.25f),
                                                        role = Role.Button,
                                                        onClick = {
                                                            st.interactionCounter++
                                                            st.isLyricsOpen = false
                                                            st.showPlaylistSheet = false
                                                            st.showQueueSheet = false
                                                            st.showMenuSheet = true
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreHoriz,
                                                    contentDescription = "More options",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }

if (canvasMinimizeProgress > 0.4f) {
                                            // Symmetrical Compact Play/Pause & Next (centered vertically inside the pill)
                                            val miniControlsAlpha = ((canvasMinimizeProgress - 0.4f) / 0.6f).coerceIn(0f, 1f)
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.graphicsLayer {
                                                    alpha = miniControlsAlpha
                                                    translationX = 12.dp.toPx() * (1f - miniControlsAlpha)
                                                    scaleX = 0.85f + 0.15f * miniControlsAlpha
                                                    scaleY = 0.85f + 0.15f * miniControlsAlpha
                                                }
                                            ) {
                                                // Compact Play/Pause: 42.dp unified circle + symbol
                                                ObservePlaybackState(playbackStateState) { miniPb ->
                                                PlayPauseButton(
                                                    isPlaying = stableTransportIsPlaying(miniPb.isPlaying, miniPb.isBuffering),
                                                    isBuffering = miniPb.isBuffering,
                                                    showBufferingIndicator = false,
                                                    onClick = {
                                                        st.interactionCounter++
                                                        onPlayPause()
                                                    },
                                                    iconSize = 22.dp,
                                                    tint = Color.Black,
                                                    circleBackgroundColor = Color.White,
                                                    pressable = true,
                                                    modifier = Modifier.size(42.dp)
                                                )
                                                }

                                                // Compact Next: Clean floating next symbol without circle or outline
                                                Box(
                                                    modifier = Modifier.size(42.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    NocturneSkipButton(
                                                        isNext = true,
                                                        iconSize = 22.dp,
                                                        tint = Color.White,
                                                        onClick = {
                                                            st.interactionCounter++
                                                            if (st.xfadeState.isTransitioning) {
                                                                st.xfadeState.reset()
                                                                st.transitionProgressTarget = 0f
                                                                actionViewModel.clearNextLyrics()
                                                            }
                                                            onNext()
                                                        },
                                                        modifier = Modifier.size(42.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    }

                                }

                            }

                                androidx.compose.animation.AnimatedVisibility(

                                    visible = !(isCanvasActive && isCanvasMinimized),

                                    enter = androidx.compose.animation.expandVertically(

                                        animationSpec = androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing),

                                        expandFrom = Alignment.Top

                                    ) + androidx.compose.animation.fadeIn(

                                        animationSpec = androidx.compose.animation.core.tween(250)

                                    ),

                                    exit = androidx.compose.animation.shrinkVertically(

                                        animationSpec = androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing),

                                        shrinkTowards = Alignment.Top

                                    ) + androidx.compose.animation.fadeOut(

                                        animationSpec = androidx.compose.animation.core.tween(250)

                                    )

                                ) {

                                    Column(modifier = Modifier.fillMaxWidth()) {

                                        Spacer(modifier = Modifier.height(if (landscapeCompactDeck) 4.dp else if (isLandscape) 6.dp else 16.dp))



                                            // 2. Progress & Time

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .graphicsLayer {
                                                        if (useUnifiedMorphSlots) {
                                                            val p = expansionProgressProvider()
                                                            val isCircle = isCircleEntryProvider()
                                                            if (isCircle) {
                                                                val scrubberReveal = FluidMorphCurve.transform(phaseProgress(p, 0.72f, 0.96f))
                                                                alpha = scrubberReveal
                                                                translationY = 10.dp.toPx() * (1f - scrubberReveal)
                                                            } else {
                                                                val revealP = FluidMorphCurve.transform(phaseProgress(p, 0.40f, 0.92f))
                                                                alpha = revealP
                                                                translationY = 18.dp.toPx() * (1f - revealP)
                                                            }
                                                        }
                                                    }
                                            ) {

                                                ObservePlaybackState(playbackStateState) { pb ->
                                                PlayerProgressRow(

                                                    currentPositionFlow = currentPositionFlow,

                                                    duration = pb.duration,

                                                    isPlaying = pb.isPlaying,

                                                    isBuffering = pb.isBuffering,

                                                    onSeek = { pos ->

                                                        st.interactionCounter++

                                                        onSeek(pos)

                                                    },

                                                    progressBarStyle = progressBarStyle,

                                                    musicQuality = musicQuality,

                                                    mediaId = pb.currentMediaItem?.mediaId,

                                                    audioQualityMap = audioQualityMap,

                                                    userPreferencesManager = actionViewModel.userPreferencesManager,

                                                    crossfadeCoordinator = actionViewModel.crossfadeCoordinator,

                                                    showAudioPipelineDialog = st.showAudioPipelineDialog,

                                                    onShowAudioPipelineDialogChange = {

                                                        st.showAudioPipelineDialog = it

                                                        st.interactionCounter++

                                                    },

                                                    onSliderBoundsChanged = { coords ->
                                                        if (useUnifiedMorphSlots && canvasMinimizeProgress <= 0.01f) {
                                                            val root = playerRootCoordsProvider()
                                                            val tc = targetCoordinates
                                                            if (root != null && tc != null && root.isAttached && coords.isAttached) {
                                                                tc.progressTrackRect = root.localBoundingBoxOf(coords, clipBounds = false)
                                                            }
                                                        }
                                                    },

                                                    isReducedMotion = isReducedMotion,

                                                    isPlayerVisible = if (useUnifiedMorphSlots) (LocalPlayerMorphSettled.current?.value ?: true) else isPlayerVisible

                                                )
                                                }

                                            }



                                            Spacer(modifier = Modifier.height(((if (landscapeCompactDeck) 8.dp else if (isLandscape) 10.dp else 22.dp) * (1f - canvasMinimizeProgress)).coerceAtLeast(0.dp)))



                                            // 3. Playback Controls Row

                                            Row(

                                                modifier = Modifier

                                                    .fillMaxWidth()

                                                    .graphicsLayer {

                                                        translationY = controlsOffsetY

                                                        alpha = controlsAlpha * (if (useUnifiedMorphSlots) computeMorphControlsHandoff(expansionProgressProvider()) else 1f)

                                                    },

                                                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),

                                                verticalAlignment = Alignment.CenterVertically

                                            ) {


                                    NocturneSkipButton(

                                        isNext = false,

                                        iconSize = playerControlMetrics.skipIconSizeDp.dp,

                                        tint = Color.White,

                                        onClick = {

                                            st.interactionCounter++

                                            if (st.xfadeState.isTransitioning) {

                                                st.xfadeState.reset()

                                                st.transitionProgressTarget = 0f

                                                actionViewModel.clearNextLyrics()

                                            }

                                            onPrevious()

                                        },

                                        modifier = Modifier
                                            .size(playerControlMetrics.skipButtonSizeDp.dp)
                                            .onGloballyPositioned { coords ->
                                                if (useUnifiedMorphSlots && canvasMinimizeProgress <= 0.01f) {
                                                    val rootCoords = playerRootCoordsProvider()
                                                    val pos = if (rootCoords != null && rootCoords.isAttached && coords.isAttached) {
                                                        rootCoords.localPositionOf(coords, Offset.Zero)
                                                    } else {
                                                        coords.positionInRoot()
                                                    }
                                                    targetCoordinates?.let { tc ->
                                                        tc.previousCenterX = pos.x + coords.size.width * 0.5f
                                                    }
                                                }
                                            }

                                    )




                                    ObservePlaybackState(playbackStateState) { pb ->
                                    PlayPauseButton(
                                        isPlaying = stableTransportIsPlaying(pb.isPlaying, pb.isBuffering),
                                        isBuffering = pb.isBuffering,
                                        showBufferingIndicator = false,
                                        onClick = {
                                            st.interactionCounter++
                                            onPlayPause()
                                        },
                                        iconSize = playerControlMetrics.playIconSizeDp.dp,
                                        tint = Color.White,
                                        circleBackgroundColor = null,
                                        pressable = true,
                                        modifier = Modifier
                                            .size(playerControlMetrics.playButtonSizeDp.dp)
                                            .onGloballyPositioned { coords ->
                                                if (useUnifiedMorphSlots && canvasMinimizeProgress <= 0.01f) {
                                                    val rootCoords = playerRootCoordsProvider()
                                                    val pos = if (rootCoords != null && rootCoords.isAttached && coords.isAttached) {
                                                        rootCoords.localPositionOf(coords, Offset.Zero)
                                                    } else {
                                                        coords.positionInRoot()
                                                    }
                                                    targetCoordinates?.let { tc ->
                                                        tc.playPauseCenterX = pos.x + coords.size.width * 0.5f
                                                        tc.controlsCenterY = pos.y + coords.size.height * 0.5f
                                                    }
                                                }
                                            }
                                    )
                                    }




                                    NocturneSkipButton(

                                        isNext = true,

                                        iconSize = playerControlMetrics.skipIconSizeDp.dp,

                                        tint = Color.White,

                                        onClick = {

                                            st.interactionCounter++

                                            if (st.xfadeState.isTransitioning) {

                                                st.xfadeState.reset()

                                                st.transitionProgressTarget = 0f

                                                actionViewModel.clearNextLyrics()

                                            }

                                            onNext()

                                        },

                                        modifier = Modifier
                                            .size(playerControlMetrics.skipButtonSizeDp.dp)
                                            .onGloballyPositioned { coords ->
                                                if (useUnifiedMorphSlots && canvasMinimizeProgress <= 0.01f) {
                                                    val rootCoords = playerRootCoordsProvider()
                                                    val pos = if (rootCoords != null && rootCoords.isAttached && coords.isAttached) {
                                                        rootCoords.localPositionOf(coords, Offset.Zero)
                                                    } else {
                                                        coords.positionInRoot()
                                                    }
                                                    targetCoordinates?.let { tc ->
                                                        tc.nextCenterX = pos.x + coords.size.width * 0.5f
                                                    }
                                                }
                                            }

                                    )


                                                                    } // closes Row 3



                                Spacer(modifier = Modifier.height((if (landscapeCompactDeck) 12.dp else if (isLandscape) 12.dp else 24.dp) * (1f - canvasMinimizeProgress)))



                                // 4. Bottom Action Row

                                Row(

                                    modifier = Modifier

                                        .fillMaxWidth()

                                        .padding(horizontal = if (isLandscape) 8.dp else 0.dp)
                                        .graphicsLayer {
                                            if (useUnifiedMorphSlots) {
                                                val p = expansionProgressProvider()
                                                val revealP = FluidMorphCurve.transform(phaseProgress(p, 0.34f, 0.89f))
                                                alpha = revealP
                                                translationY = 18.dp.toPx() * (1f - revealP)
                                            }
                                        },

                                    horizontalArrangement = Arrangement.SpaceEvenly,

                                    verticalAlignment = Alignment.CenterVertically

                                ) {

                                // Lyrics

                                Box(

                                    modifier = Modifier

                                        .size(actionBtnSize)

                                        .pressableScale()

                                        .clickable(

                                            interactionSource = remember { MutableInteractionSource() },

                                            indication = null,

                                            onClick = { 

                                                st.interactionCounter++

                                                if (st.isLyricsOpen) {

                                                    st.isLyricsOpen = false

                                                } else {

                                                    st.showPlaylistSheet = false

                                                    st.showQueueSheet = false

                                                    st.showMenuSheet = false

                                                    st.isLyricsOpen = true

                                                }

                                            }

                                        ),

                                    contentAlignment = Alignment.Center

                                ) {

                                    Icon(

                                        painter = androidx.compose.ui.res.painterResource(com.nocturne.music.R.drawable.ic_player_lyrics),

                                        contentDescription = "Lyrics",

                                        tint = Color.White,

                                        modifier = Modifier.size(actionIconSize)

                                    )

                                }

                                

                                // Add to Playlist (+)

                                Box(

                                    modifier = Modifier

                                        .onGloballyPositioned { coords -> st.playlistTriggerBounds = coords.rectInRoot() }

                                        .size(actionBtnSize)

                                        .graphicsLayer { alpha = st.playlistTriggerAlpha }

                                        .pressableScale()

                                        .clickable(

                                            interactionSource = remember { MutableInteractionSource() },

                                            indication = null,

                                            onClick = { 

                                                st.interactionCounter++

                                                if (st.showPlaylistSheet) {

                                                    st.showPlaylistSheet = false

                                                } else {

                                                    st.isLyricsOpen = false

                                                    st.showQueueSheet = false

                                                    st.showMenuSheet = false

                                                    st.showPlaylistSheet = true 

                                                }

                                            }

                                        ),

                                    contentAlignment = Alignment.Center

                                ) {

                                    Icon(

                                        imageVector = Icons.Rounded.Add,

                                        contentDescription = "Add to Playlist",

                                        tint = Color.White,

                                        modifier = Modifier.size(addIconSize)

                                    )

                                }

                                

                                // Queue

                                Box(

                                    modifier = Modifier

                                        .onGloballyPositioned { coords -> st.queueTriggerBounds = coords.rectInRoot() }

                                        .size(actionBtnSize)

                                        .graphicsLayer { alpha = st.queueTriggerAlpha }

                                        .pressableScale()

                                        .clickable(

                                            interactionSource = remember { MutableInteractionSource() },

                                            indication = null,

                                            onClick = { 

                                                st.interactionCounter++

                                                if (st.showQueueSheet) {

                                                    st.showQueueSheet = false

                                                } else {

                                                    st.isLyricsOpen = false

                                                    st.showPlaylistSheet = false

                                                    st.showMenuSheet = false

                                                    st.showQueueSheet = true 

                                                }

                                            }

                                        ),

                                    contentAlignment = Alignment.Center

                                ) {

                                    Icon(

                                        painter = androidx.compose.ui.res.painterResource(com.nocturne.music.R.drawable.ic_player_queue),

                                        contentDescription = "Queue",

                                        tint = Color.White,

                                        modifier = Modifier.size(actionIconSize)

                                    )

                                }

                            } // closes Row 4

                        } // closes Column

                    } // closes AnimatedVisibility

                Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else (24.dp * (1f - canvasMinimizeProgress) + 16.dp * canvasMinimizeProgress).coerceAtLeast(0.dp)))

            } // closes Column (main controls column)

        } // closes Box (outer container)

                    } // closes renderControlsDeck

                    if (!isLandscape) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val progress = lyricsAnimProgressProvider()
                                    alpha = (1f - progress).coerceIn(0f, 1f)
                                    translationY = if (isReducedMotion) 0f else ((size.height * 0.12f) * progress)
                                }
                                .then(lyricsPointerBlocker),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .then(canvasTapModifier)
                            )
                            renderControlsDeck(Modifier.fillMaxWidth())
                        }
                    } else if (isCanvasMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val progress = lyricsAnimProgressProvider()
                                    alpha = (1f - progress).coerceIn(0f, 1f)
                                    translationY = if (isReducedMotion) 0f else ((size.height * 0.12f) * progress)
                                }
                                .then(lyricsPointerBlocker)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(canvasTapModifier)
                            )
                            renderControlsDeck(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .landscapeSafeHorizontalPadding()
                                    .widthIn(max = 560.dp)
                                    .fillMaxWidth()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val progress = lyricsAnimProgressProvider()
                                    alpha = (1f - progress).coerceIn(0f, 1f)
                                    translationY = if (isReducedMotion) 0f else ((size.height * 0.12f) * progress)
                                }
                                .then(lyricsPointerBlocker)
                                .landscapeSafeHorizontalPadding()
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxWidth(0.55f)
                                    .padding(
                                        top = when {
                                            st.isArtworkExpanded -> 8.dp
                                            landscapeCompactDeck -> 52.dp
                                            else -> 56.dp
                                        },
                                        bottom = 4.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                val needsFallbackScroll = maxHeight < 252.dp
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (needsFallbackScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                                    contentAlignment = Alignment.Center
                                ) {
                                    renderControlsDeck(Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

        } // closes if (isControlsVisible)

    } // closes Box

} // NonInlineBlock

}



/**

 * Extracted from PlayerScreen to keep that composable under the ART verifier's

 * method-size limit. Holds the animated shared-bounds artwork card (crossfade

 * cover-flow, canvas video overlay).

 */

private const val PLAYER_ALBUM_COVER_TARGET_PX = 1200
private const val PLAYER_ALBUM_COVER_UPGRADE_DELAY_MS = 420L
private const val PLAYER_ARTWORK_CROSSFADE_MS = 220

@androidx.compose.runtime.Immutable
private data class PlayerArtworkGeometry(
    val topPadding: androidx.compose.ui.unit.Dp,
    val artworkWidth: androidx.compose.ui.unit.Dp,
    val artworkHeight: androidx.compose.ui.unit.Dp,
    val artworkPaddingStart: androidx.compose.ui.unit.Dp,
    val artworkPaddingEnd: androidx.compose.ui.unit.Dp,
    val artworkRadius: androidx.compose.ui.unit.Dp,
    val artworkBoxAlpha: Float,
    val borderAlpha: Float,
    val transitionProgress: Float,
    val screenWidthDp: androidx.compose.ui.unit.Dp = 400.dp,
    val isLandscape: Boolean = false,
    val isLyricsOpen: Boolean = false,
    val lyricsBlur: Boolean = true,
    val fullBleedArtwork: Boolean = false,
)

@androidx.compose.runtime.Immutable
private data class PlayerArtworkMediaConfig(
    val artworkUri: String?,
    val currentTitle: String,
    val trackId: String? = null,
    val previousTrack: ArtworkCarouselSlot? = null,
    val nextTrack: ArtworkCarouselSlot? = null,
    val isCanvasMode: Boolean = false,
    val fullResolution: Boolean,
    val albumArtworkQuery: AlbumArtworkRepository.Query? = null,
)

/**
 * Snapshot of the outgoing live artwork content kept on screen while a committed swipe slides the
 * current cover out. This keeps the current cover live without interruption and
 * prevents the incoming track from swapping into the outgoing card mid-slide.
 */
private data class ArtworkCarouselFrozenCommit(
    val mediaConfig: PlayerArtworkMediaConfig,
)

/**
 * Request from a transport Previous/Next button to run the same carousel slide the swipe gesture
 * uses. A monotonically increasing [nonce] ensures one button press triggers exactly one slide even
 * across recompositions.
 */
private data class ArtworkButtonSlideRequest(
    val direction: Int,
    val nonce: Long,
)

@androidx.compose.runtime.Immutable
private data class ArtworkButtonSlides(
    val items: List<ArtworkButtonSlideRequest> = emptyList(),
)

@androidx.compose.runtime.Immutable
private data class PlayerArtworkMorphConfig(
    val isArtworkTransitioning: Boolean = false,
    val artworkAlphaProvider: (() -> Float)? = null,
    val onArtworkBoundsChanged: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    val useUnifiedMorphSlots: Boolean = false,
    val expansionProgressProvider: () -> Float = { 1f },
    val isCircleEntryProvider: () -> Boolean = { true },
    val morphStartRectProvider: (() -> Rect)? = null,
    val kineticHeroMorphProvider: (() -> Float)? = null,
    val timelineBackdropMorphProvider: (() -> Float)? = null,
    /** False while the unified player overlay is collapsed to the mini-player. */
    val isPlayerVisibleProvider: () -> Boolean = { true },
)

/**
 * Drives the carousel's release-anchored slide directly from the Choreographer animation callback.
 *
 * Why not Compose `Animatable`/`withFrameNanos` here? A coroutine launched from the pointer-release
 * handler only starts executing on the next frame dispatch, and `Animatable` anchors its tween at the
 * first frame it observes - so the cover could sit still for one frame after the finger lifted and
 * then make a larger step, which reads as a tiny hitch at the start of the two-cover transition on
 * 120 Hz panels. Posting a [android.view.Choreographer.FrameCallback] synchronously at release
 * guarantees a callback on the very next VSYNC (or the same frame's animation phase), and the
 * explicit elapsed-time evaluation ([carouselSlideProgress]) makes the first visible step exact.
 */
private class CarouselSlideFrames(
    private val fromPx: Float,
    private val durationMs: Int,
    private val generation: Int,
    private val isCurrent: (Int) -> Boolean,
    private val evaluate: (fromPx: Float, progress: Float) -> Float,
    private val onOffset: (Float) -> Unit,
    private val onFinished: () -> Unit,
) : android.view.Choreographer.FrameCallback {
    private val startNs = System.nanoTime()
    private val choreographer = android.view.Choreographer.getInstance()
    private var finished = false

    fun start() {
        choreographer.postFrameCallback(this)
    }

    fun cancel() {
        if (!finished) {
            finished = true
            choreographer.removeFrameCallback(this)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (finished || !isCurrent(generation)) return
        val progress = carouselSlideProgress(startNs, frameTimeNanos, durationMs)
        onOffset(evaluate(fromPx, progress))
        if (progress >= 1f) {
            finished = true
            onFinished()
        } else {
            choreographer.postFrameCallback(this)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.PlayerArtworkCard(
    hazeState: dev.chrisbanes.haze.HazeState,
    geometry: PlayerArtworkGeometry,
    mediaConfigState: State<PlayerArtworkMediaConfig>,
    isCanvasMode: Boolean,
    interactionActiveState: MutableState<Boolean>,
    morphConfig: PlayerArtworkMorphConfig,
    onToggleCanvasImmersive: () -> Unit = {},
    onToggleArtworkImmersive: () -> Unit = {},
    currentPositionProvider: () -> Long = { 0L },
    durationMsProvider: () -> Long = { 0L },
    onSeekTo: (Long) -> Unit = {},
    onSwipeNext: () -> Unit = {},
    onSwipePrevious: () -> Unit = {},
    onButtonSlideNext: () -> Unit = {},
    onButtonSlidePrevious: () -> Unit = {},
    buttonSlideRequests: ArtworkButtonSlides = ArtworkButtonSlides(),
    swipeTransitionState: SwipeTrackTransitionState? = null,
) {
    val artworkTapEnabled = !geometry.isLyricsOpen &&
        morphConfig.kineticHeroMorphProvider == null &&
        morphConfig.timelineBackdropMorphProvider == null
    // YouTube Music-style double-tap seek (±10s by half) is active only while the actual album
    // cover is visible; canvas mode keeps its plain single-tap controls toggle.
    val doubleTapSeekEnabled = artworkTapEnabled &&
        isArtworkDoubleTapSeekEnabled(
            isCanvasMode = isCanvasMode,
            isLyricsOpen = geometry.isLyricsOpen,
            artworkBoxAlpha = geometry.artworkBoxAlpha,
            isKineticHeroMorphActive = morphConfig.kineticHeroMorphProvider != null,
            isTimelineBackdropMorphActive = morphConfig.timelineBackdropMorphProvider != null,
        )
    val haptic = LocalHapticFeedback.current
    val currentOnToggleCanvasImmersive by rememberUpdatedState(onToggleCanvasImmersive)
    val currentOnToggleArtworkImmersive by rememberUpdatedState(onToggleArtworkImmersive)
    val currentPosition by rememberUpdatedState(currentPositionProvider)
    val currentDuration by rememberUpdatedState(durationMsProvider)
    val currentOnSeekTo by rememberUpdatedState(onSeekTo)
    val currentOnSwipeNext by rememberUpdatedState(onSwipeNext)
    val currentOnSwipePrevious by rememberUpdatedState(onSwipePrevious)
    val currentOnButtonSlideNext by rememberUpdatedState(onButtonSlideNext)
    val currentOnButtonSlidePrevious by rememberUpdatedState(onButtonSlidePrevious)

    // Double-tap seek accumulation + feedback state lives with the artwork card so the badge is
    // drawn inside the artwork bounds, accumulates 10s -> 20s -> 30s, and resets on track change.
    var seekAccumulator by remember { mutableStateOf<ArtworkSeekAccumulator?>(null) }
    var seekFeedback by remember { mutableStateOf<ArtworkSeekFeedback?>(null) }
    var seekNonce by remember { mutableLongStateOf(0L) }
    // Last validated cover URL the live card actually showed (including a retained previous
    // cover while the next track resolves). Carousel previews fall back to this URL until their
    // own neighbour cover is ready, so a committed slide or drag never uncovers a placeholder.
    val displayedCoverUrlState = remember { mutableStateOf<String?>(null) }
    val onDisplayedCoverUrlChange: (String) -> Unit = remember {
        { url -> if (displayedCoverUrlState.value != url) displayedCoverUrlState.value = url }
    }
    LaunchedEffect(seekFeedback?.nonce) {
        val active = seekFeedback ?: return@LaunchedEffect
        kotlinx.coroutines.delay(ArtworkGestureSpec.SEEK_FEEDBACK_VISIBLE_MS)
        if (seekFeedback?.nonce == active.nonce) {
            seekFeedback = null
            seekAccumulator = null
        }
    }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { mediaConfigState.value.artworkUri }.collect {
            seekFeedback = null
            seekAccumulator = null
        }
    }

    // Swipe track changes are stationary artwork crossfades (Apple Music style) handled by the
    // live cover itself via swipeTransitionState; no cover translation or neighbour strip is
    // shown for a swipe. The remaining carousel state below powers the Previous/Next transport
    // button slide (and its pre-composed neighbour preview layer), which stays unchanged.
    val carouselScope = rememberCoroutineScope()
    var carouselAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var carouselActive by remember { mutableStateOf(false) }
    var carouselPrevious by remember { mutableStateOf<ArtworkCarouselSlot?>(null) }
    var carouselNext by remember { mutableStateOf<ArtworkCarouselSlot?>(null) }
    val carouselFrozenCommitState = remember { mutableStateOf<ArtworkCarouselFrozenCommit?>(null) }
    var carouselFrozenCommit by carouselFrozenCommitState
    var carouselOffsetPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    // Monotonic token so a cancelled animation job can never wipe the state of a newer job.
    var carouselGeneration by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Bumped when a committed carousel slide hands back to the live card: the preview already
    // showed the incoming cover, so the live card snaps to it instead of crossfading from the
    // outgoing track's retained bitmap.
    var artworkHandoffSnapNonce by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val carouselDensity = LocalDensity.current
    val carouselCardWidthDp = (geometry.artworkWidth - geometry.artworkPaddingStart - geometry.artworkPaddingEnd).coerceAtLeast(0.dp)
    val carouselCardWidthPx = with(carouselDensity) { carouselCardWidthDp.toPx() }
    val carouselGapPx = with(carouselDensity) { ArtworkCarouselSpec.GAP_DP.dp.toPx() }
    val carouselExitFadePx = with(carouselDensity) { ArtworkCarouselSpec.EXIT_FADE_DP.dp.toPx() }
    val carouselStepPx = (carouselCardWidthPx + carouselGapPx).coerceAtLeast(1f)
    val currentCarouselStepPx by rememberUpdatedState(carouselStepPx)

    // Single cleanup path: returns the button-slide carousel to rest.
    val clearCarouselState: () -> Unit = {
        carouselFrozenCommit = null
        carouselActive = false
        interactionActiveState.value = false
        carouselOffsetPx = 0f
        carouselAnimJob = null
        // Refresh the idle preview slots for the track that is now live so the next button
        // slide never binds a stale neighbour or recomposes when it starts.
        val idleConfig = mediaConfigState.value
        if (carouselPrevious != idleConfig.previousTrack) carouselPrevious = idleConfig.previousTrack
        if (carouselNext != idleConfig.nextTrack) carouselNext = idleConfig.nextTrack
    }

    var pendingButtonSlides by remember { mutableStateOf<List<ArtworkSwipeDirection>>(emptyList()) }
    var lastHandledButtonNonce by remember { mutableLongStateOf(buttonSlideRequests.items.lastOrNull()?.nonce ?: 0L) }

    // Slide engine for the Previous/Next transport buttons (and their queued presses). The live
    // cover translates from [startOffsetPx] to the neighbour page step over the 300 ms
    // release-anchored Choreographer timeline, while the outgoing snapshot is frozen before the
    // skip so metadata, palette and cover start together. Swipes no longer use this path: they
    // run the stationary crossfade in SwipeTrackTransitionState.
    fun launchCommittedSlide(
        direction: ArtworkSwipeDirection,
        startOffsetPx: Float,
        flingVelocityX: Float,
        onCommit: () -> Unit,
    ) {
        val config = mediaConfigState.value
        val neighbor = if (direction == ArtworkSwipeDirection.NEXT) config.nextTrack else config.previousTrack
        val targetPx = if (direction == ArtworkSwipeDirection.NEXT) -currentCarouselStepPx else currentCarouselStepPx
        if (neighbor != null) {
            val generation = carouselGeneration + 1
            carouselGeneration = generation
            carouselAnimJob?.cancel()
            carouselActive = true
            interactionActiveState.value = true
            if (carouselPrevious != config.previousTrack) carouselPrevious = config.previousTrack
            if (carouselNext != config.nextTrack) carouselNext = config.nextTrack
            val slideDone = kotlinx.coroutines.CompletableDeferred<Unit>()
            val slide = CarouselSlideFrames(
                fromPx = startOffsetPx,
                durationMs = ArtworkCarouselSpec.COMMIT_DURATION_MS,
                generation = generation,
                isCurrent = { g -> carouselGeneration == g },
                evaluate = { from, progress ->
                    carouselCommitOffsetPx(
                        fromPx = from,
                        targetPx = targetPx,
                        flingVelocityPxPerSec = flingVelocityX,
                        progress = progress,
                    )
                },
                onOffset = { px -> carouselOffsetPx = px },
                onFinished = { slideDone.complete(Unit) },
            )
            // Freeze the outgoing card before starting the slide + skip. Because contentMediaConfig
            // is derived from the same data class, assigning an equal snapshot does not invalidate
            // the card's composition.
            carouselFrozenCommit = ArtworkCarouselFrozenCommit(mediaConfig = config)
            slide.start()
            // Trigger the real skip / metadata swipe now so the title, artist, palette and artwork
            // leave and enter together (no sequential 300 ms + 300 ms handoff).
            onCommit()
            carouselAnimJob = carouselScope.launch {
                try {
                    slideDone.await()
                    // Hold the centred target preview until the real track swap has landed, then
                    // reveal the new live card in the same frame so the old artwork never flashes.
                    val handoffDeadlineMs =
                        android.os.SystemClock.uptimeMillis() + ArtworkCarouselSpec.COMMIT_HANDOFF_TIMEOUT_MS
                    while (true) {
                        val liveConfig = mediaConfigState.value
                        val matched = artworkCarouselHandoffReady(
                            slot = neighbor,
                            trackId = liveConfig.trackId,
                            artworkUri = liveConfig.artworkUri,
                            title = liveConfig.currentTitle,
                            outgoingTrackId = config.trackId,
                        )
                        if (matched || android.os.SystemClock.uptimeMillis() >= handoffDeadlineMs) break
                        androidx.compose.runtime.withFrameNanos { }
                    }
                } finally {
                    slide.cancel()
                    if (carouselGeneration == generation) {
                        artworkHandoffSnapNonce += 1
                        clearCarouselState()
                        val nextDirection = pendingButtonSlides.firstOrNull()
                        if (nextDirection != null) {
                            pendingButtonSlides = pendingButtonSlides.drop(1)
                            val nextConfig = mediaConfigState.value
                            val nextNeighbor = if (nextDirection == ArtworkSwipeDirection.NEXT) nextConfig.nextTrack else nextConfig.previousTrack
                            if (nextNeighbor != null) {
                                carouselOffsetPx = 0f
                                launchCommittedSlide(nextDirection, 0f, 0f) {
                                    when (nextDirection) {
                                        ArtworkSwipeDirection.NEXT -> currentOnButtonSlideNext()
                                        ArtworkSwipeDirection.PREVIOUS -> currentOnButtonSlidePrevious()
                                    }
                                }
                            } else {
                                when (nextDirection) {
                                    ArtworkSwipeDirection.NEXT -> currentOnButtonSlideNext()
                                    ArtworkSwipeDirection.PREVIOUS -> currentOnButtonSlidePrevious()
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (carouselActive) {
                carouselGeneration += 1
                carouselAnimJob?.cancel()
                clearCarouselState()
            }
            onCommit()
        }
    }

    // Swipe-to-change is a stationary Apple Music-style transition: the artwork never translates
    // while dragging or after release. A committed swipe cancels any in-flight button slide and
    // hands straight to [currentOnSwipeNext]/[currentOnSwipePrevious], which starts the metadata
    // fade first and then the in-place artwork crossfade via SwipeTrackTransitionState.
    val commitCarouselSwipe: (ArtworkSwipeDirection, Float) -> Unit = { direction, _ ->
        if (carouselActive || carouselAnimJob != null || carouselFrozenCommit != null) {
            // A swipe supersedes a transport-button slide; bump the generation first so the old
            // job's finally block cannot clear the new state, then drop the frozen outgoing card
            // and slide offset without snapping the artwork.
            carouselGeneration += 1
            carouselAnimJob?.cancel()
            clearCarouselState()
        }
        when (direction) {
            ArtworkSwipeDirection.NEXT -> currentOnSwipeNext()
            ArtworkSwipeDirection.PREVIOUS -> currentOnSwipePrevious()
        }
    }

    LaunchedEffect(buttonSlideRequests) {
        for (request in buttonSlideRequests.items) {
            if (request.nonce <= lastHandledButtonNonce) continue
            lastHandledButtonNonce = request.nonce
            val direction = if (request.direction >= 0) ArtworkSwipeDirection.NEXT else ArtworkSwipeDirection.PREVIOUS
            val buttonCommit: () -> Unit = {
                when (direction) {
                    ArtworkSwipeDirection.NEXT -> currentOnButtonSlideNext()
                    ArtworkSwipeDirection.PREVIOUS -> currentOnButtonSlidePrevious()
                }
            }
            val config = mediaConfigState.value
            val neighbor = if (direction == ArtworkSwipeDirection.NEXT) config.nextTrack else config.previousTrack
            if (neighbor == null) {
                buttonCommit()
                continue
            }
            val busy = carouselActive || carouselAnimJob?.isActive == true || carouselFrozenCommit != null
            if (busy) {
                pendingButtonSlides = pendingButtonSlides + direction
            } else {
                carouselOffsetPx = 0f
                launchCommittedSlide(direction, 0f, 0f, buttonCommit)
            }
        }
    }

    LaunchedEffect(doubleTapSeekEnabled) {
        if (!doubleTapSeekEnabled) {
            carouselGeneration += 1
            carouselAnimJob?.cancel()
            clearCarouselState()
        }
    }
    val artworkLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(artworkLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE ||
                event == androidx.lifecycle.Lifecycle.Event.ON_STOP
            ) {
                // Leaving the foreground must never preserve a half-dragged carousel.
                carouselGeneration += 1
                carouselAnimJob?.cancel()
                clearCarouselState()
            }
        }
        artworkLifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            artworkLifecycleOwner.lifecycle.removeObserver(observer)
            carouselGeneration += 1
            carouselAnimJob?.cancel()
        }
    }

    // Warm the adjacent covers ahead of the first drag so the preview appears instantaneously.
    val artworkPreviewVm: com.nocturne.music.core.components.ArtworkViewModel =
        androidx.hilt.navigation.compose.hiltViewModel()
    // Opening Now Playing (or any queue change while it is open) warms the live cover and BOTH
    // swipe neighbours through the same repository state machine. Cache keys collapse raw URL /
    // duration metadata churn so this never repeats work for the same track identity.
    LaunchedEffect(Unit) {
        var lastKeys: Triple<String?, String?, String?>? = null
        androidx.compose.runtime.snapshotFlow {
            val config = mediaConfigState.value
            Triple(
                config.albumArtworkQuery,
                config.previousTrack?.albumArtworkQuery,
                config.nextTrack?.albumArtworkQuery,
            )
        }.collect { window ->
            val keys = Triple(
                window.first?.cacheKey(),
                window.second?.cacheKey(),
                window.third?.cacheKey(),
            )
            if (keys == lastKeys) return@collect
            lastKeys = keys
            artworkPreviewVm.albumArtworkRepository.prefetchPlayerWindow(
                current = window.first,
                previous = window.second,
                next = window.third,
            )
        }
    }
    LaunchedEffect(Unit) {
        var lastPair: Pair<ArtworkCarouselSlot?, ArtworkCarouselSlot?>? = null
        androidx.compose.runtime.snapshotFlow {
            mediaConfigState.value.previousTrack to mediaConfigState.value.nextTrack
        }.collect { pair ->
            if (pair == lastPair) return@collect
            lastPair = pair
            val previous = pair.first
            val next = pair.second
            // Square album-cover previews are resolved/validated by AlbumArtworkRepository from
            // each slot's own track-bound query (never from a raw video thumbnail URL).
            // A follow-up drag or commit resumes from the current live state; no stale slots.
            // Never touch an in-flight commit (animating slide or frozen handoff): the commit job
            // owns the frozen snapshot until its handoff completes so the preview layer and live
            // card swap in one frame.
            if (carouselAnimJob?.isActive != true && carouselFrozenCommit == null) {
                val prevSlot = previous
                val nextSlot = next
                if (carouselPrevious != prevSlot) carouselPrevious = prevSlot
                if (carouselNext != nextSlot) carouselNext = nextSlot
                carouselFrozenCommit = null
                carouselActive = false
                interactionActiveState.value = false
                carouselOffsetPx = 0f
                carouselAnimJob = null
            }
        }
    }

    val surfaceModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            // Translate the live artwork card only for the transport-button carousel slide.
            // Swipe changes leave the cover stationary and crossfade in place.
            val active = carouselActive
            alpha = if (active) {
                currentArtworkExitAlpha(
                    offsetPx = carouselOffsetPx,
                    stepPx = carouselStepPx,
                    fadeDistancePx = carouselExitFadePx,
                )
            } else 1f
            translationX = if (active) carouselOffsetPx else 0f
        }
        .playerArtworkMorphModifiers(
            isLyricsOpen = geometry.isLyricsOpen,
            isCanvasMode = isCanvasMode,
            isLandscape = geometry.isLandscape,
            useUnifiedMorphSlots = morphConfig.useUnifiedMorphSlots,
            topPadding = geometry.topPadding,
            artworkPaddingEnd = geometry.artworkPaddingEnd,
            screenWidthDp = geometry.screenWidthDp,
            artworkRadius = geometry.artworkRadius,
            artworkBoxAlpha = geometry.artworkBoxAlpha,
            borderAlpha = geometry.borderAlpha,
            isArtworkTransitioning = morphConfig.isArtworkTransitioning,
            artworkAlphaProvider = morphConfig.artworkAlphaProvider,
            onArtworkBoundsChanged = morphConfig.onArtworkBoundsChanged,
            expansionProgressProvider = morphConfig.expansionProgressProvider,
            isCircleEntryProvider = morphConfig.isCircleEntryProvider,
            morphStartRectProvider = morphConfig.morphStartRectProvider,
            hazeState = hazeState,
            kineticHeroMorphProvider = morphConfig.kineticHeroMorphProvider,
            timelineBackdropMorphProvider = morphConfig.timelineBackdropMorphProvider,
            lyricsBlur = geometry.lyricsBlur,
            backdropPreviewAllowedProvider = { !interactionActiveState.value },
            fullBleedFadeProvider = if (geometry.fullBleedArtwork) {
                {
                    if (morphConfig.useUnifiedMorphSlots) {
                        FluidMorphCurve.transform(phaseProgress(morphConfig.expansionProgressProvider(), 0.82f, 1.0f))
                    } else 1f
                }
            } else null,
        )

    // Gestures live on a stationary overlay matching the card bounds, NOT on the translated
    // button-slide visual surface above. Keeping the pointer node fixed means swipe distances
    // stay measured in stable screen coordinates; swipes crossfade the artwork in place without
    // any drag translation.
    val artworkGestureModifier = if (doubleTapSeekEnabled) {
        Modifier
            .pointerInput(Unit) {
                detectArtworkGestures(
                    onSingleTap = { currentOnToggleArtworkImmersive() },
                    onDoubleTapSeek = { tapXFraction ->
                        val forward = isArtworkDoubleTapForward(tapXFraction, 1f)
                        val direction = if (forward) {
                            ArtworkSeekDirection.FORWARD
                        } else {
                            ArtworkSeekDirection.REWIND
                        }
                        val nowMs = android.os.SystemClock.uptimeMillis()
                        val result = accumulateArtworkDoubleTapSeek(
                            previous = seekAccumulator,
                            direction = direction,
                            currentPositionMs = currentPosition(),
                            durationMs = currentDuration(),
                            nowMs = nowMs,
                        )
                        seekAccumulator = result.accumulator
                        seekNonce += 1L
                        seekFeedback = ArtworkSeekFeedback(
                            direction = direction,
                            accumulatedMs = artworkSeekAccumulatedMs(result.accumulator.stepCount),
                            nonce = seekNonce,
                        )
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnSeekTo(result.targetMs)
                    },
                    onSwipe = { swipeDirection, flingVelocityX ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        commitCarouselSwipe(swipeDirection, flingVelocityX)
                    },
                )
            }
            .semantics {
                onClick(label = "Toggle immersive artwork") {
                    currentOnToggleArtworkImmersive()
                    true
                }
            }
    } else {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = artworkTapEnabled,
            onClick = { if (isCanvasMode) currentOnToggleCanvasImmersive() else currentOnToggleArtworkImmersive() }
        )
    }

    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .zIndex(
                when {
                    morphConfig.timelineBackdropMorphProvider != null -> 3f
                    geometry.isLyricsOpen || morphConfig.kineticHeroMorphProvider != null -> 10f
                    else -> 0f
                }
            )
            .padding(
                top = geometry.topPadding.coerceAtLeast(0.dp),
                start = geometry.artworkPaddingStart.coerceAtLeast(0.dp),
                end = geometry.artworkPaddingEnd.coerceAtLeast(0.dp)
            )
            .width(geometry.artworkWidth.coerceAtLeast(0.dp))
            .height(geometry.artworkHeight.coerceAtLeast(0.dp))
    ) {
        // Pre-composed even when idle (see below), so carouselActive is intentionally NOT read
        // here: flipping it on the first slide frame must only update the layer's alpha/offset,
        // never recompose the artwork card. Swipes never activate this layer.
        if (carouselPrevious != null || carouselNext != null) {
            // Neighbour preview layer drawn BEHIND the live cover for transport-button slides.
            // It stays pre-composed (and rasterised at an imperceptible 1% alpha while parked
            // off-screen) for the current queue neighbours, so the first slide frame already has
            // both 544 px preview textures on the GPU instead of composing + uploading them
            // mid-slide. Once the slide starts the same layer is revealed at full alpha and
            // translated by one shared graphicsLayer that shifts both static cards with the live
            // cover.
            ArtworkCarouselSwipeLayer(
                previous = carouselPrevious,
                next = carouselNext,
                geometry = geometry,
                albumRepository = artworkPreviewVm.albumArtworkRepository,
                fallbackCoverUrlState = displayedCoverUrlState,
                cardWidthDp = carouselCardWidthDp,
                animatePlaceholder = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .layout { measurable, constraints ->
                        // The preview layer must have its origin at the screen's left edge so the
                        // neighbour slots sit symmetrically around the live cover with an exact
                        // GAP_DP gutter (YouTube Music spacing). Do NOT use
                        // `offset(-paddingStart).requiredWidth(screenWidth)` here: a requiredWidth
                        // node that is wider than the card-width constraints already centers its
                        // overflow content by -(screenWidth - cardWidth) / 2 (= -paddingStart), so
                        // the extra negative offset shifted the whole layer left by one more
                        // paddingStart. That made the gutter direction-dependent:
                        // previous = GAP + paddingStart, next = GAP - paddingStart.
                        val layerWidthPx = geometry.screenWidthDp.roundToPx()
                        val layerHeightPx = geometry.artworkHeight.roundToPx()
                        val placeable = measurable.measure(
                            androidx.compose.ui.unit.Constraints.fixed(layerWidthPx, layerHeightPx)
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(x = -geometry.artworkPaddingStart.roundToPx(), y = 0)
                        }
                    }
                    .graphicsLayer {
                        translationX = carouselOffsetPx
                        alpha = if (carouselActive) 1f else 0.01f
                    },
            )
        }
        Box(modifier = surfaceModifier, contentAlignment = Alignment.Center) {
            PlayerArtworkCardContent(
                geometry = geometry,
                mediaConfigState = mediaConfigState,
                frozenCommitState = carouselFrozenCommitState,
                albumRepository = artworkPreviewVm.albumArtworkRepository,
                artworkRepository = artworkPreviewVm.repository,
                snapToCurrentArtworkNonce = artworkHandoffSnapNonce,
                onDisplayedCoverUrlChange = onDisplayedCoverUrlChange,
                swipeTransitionState = swipeTransitionState,
                isPlayerVisibleProvider = morphConfig.isPlayerVisibleProvider,
            )
            // YouTube Music-style seek feedback, confined to the tapped half of the album cover.
            ArtworkSeekFeedbackOverlay(
                feedback = seekFeedback,
                modifier = Modifier.matchParentSize(),
            )
        }
        // Stationary, topmost gesture surface over the card: the button-slide visual cover
        // translates underneath it and no carousel layer can intercept touches.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(artworkGestureModifier)
        )
    }
}

@Composable
private fun ArtworkCarouselSwipeLayer(
    previous: ArtworkCarouselSlot?,
    next: ArtworkCarouselSlot?,
    geometry: PlayerArtworkGeometry,
    albumRepository: AlbumArtworkRepository,
    fallbackCoverUrlState: State<String?>,
    cardWidthDp: androidx.compose.ui.unit.Dp,
    animatePlaceholder: Boolean,
    modifier: Modifier = Modifier,
) {
    // Until a neighbour's validated cover is ready, its preview shows the cover the live card
    // actually displayed (including a retained previous cover during rapid skip bursts or a slow
    // network) instead of flashing the neutral music-note placeholder at the carousel centre.
    val fallbackCoverUrl = fallbackCoverUrlState.value
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shape = RoundedCornerShape(geometry.artworkRadius.coerceAtLeast(0.dp))
    val cardWidthPx = with(density) { cardWidthDp.toPx() }
    val gapPx = with(density) { ArtworkCarouselSpec.GAP_DP.dp.toPx() }
    val paddingStartPx = with(density) { geometry.artworkPaddingStart.toPx() }
    val previousLeftPx = artworkCarouselPreviewLeftPx(
        paddingStartPx = paddingStartPx,
        cardWidthPx = cardWidthPx,
        gapPx = gapPx,
        direction = -1,
    )
    val nextLeftPx = artworkCarouselPreviewLeftPx(
        paddingStartPx = paddingStartPx,
        cardWidthPx = cardWidthPx,
        gapPx = gapPx,
        direction = 1,
    )
    Box(modifier = modifier) {
        if (previous != null) {
            ArtworkCarouselPreviewCard(
                slot = previous,
                fallbackCoverUrl = fallbackCoverUrl,
                shape = shape,
                animatePlaceholder = animatePlaceholder,
                albumRepository = albumRepository,
                fullBleed = geometry.fullBleedArtwork,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(x = previousLeftPx.roundToInt(), y = 0) }
                    .size(width = cardWidthDp, height = geometry.artworkHeight),
            )
        }
        if (next != null) {
            ArtworkCarouselPreviewCard(
                slot = next,
                fallbackCoverUrl = fallbackCoverUrl,
                shape = shape,
                animatePlaceholder = animatePlaceholder,
                albumRepository = albumRepository,
                fullBleed = geometry.fullBleedArtwork,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(x = nextLeftPx.roundToInt(), y = 0) }
                    .size(width = cardWidthDp, height = geometry.artworkHeight),
            )
        }
    }
}

@Composable
private fun ArtworkCarouselPreviewCard(
    slot: ArtworkCarouselSlot?,
    fallbackCoverUrl: String?,
    shape: RoundedCornerShape,
    animatePlaceholder: Boolean,
    albumRepository: AlbumArtworkRepository,
    fullBleed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val previewModifier = if (fullBleed) {
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Black,
                        0.46f to Color.Black,
                        0.58f to Color.Black.copy(alpha = 0.82f),
                        0.70f to Color.Black.copy(alpha = 0.38f),
                        0.84f to Color.Black.copy(alpha = 0.08f),
                        1.00f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    } else modifier
    // Previews are decorative duplicates of the live cover (the live card carries the semantics),
    // and stay pre-composed off-screen at rest, so they expose no accessibility nodes.
    val query = slot?.albumArtworkQuery
    // Key the collection by query identity: collectAsStateWithLifecycle remembers its last
    // emitted value when the flow instance changes, which would leak the neighbouring queue
    // track's previous cover (or a Loading state) into the swapped preview slot.
    val coverState by androidx.compose.runtime.key(query?.cacheKey()) {
        albumRepository.stateOf(query).collectAsStateWithLifecycle()
    }
    LaunchedEffect(query?.cacheKey()) {
        if (query != null) albumRepository.prefetchNeighbor(query)
    }
    val targetUrl = (coverState as? AlbumArtworkRepository.State.Ready)?.url?.takeIf { it.isNotBlank() }
    // A neighbour preview must always describe ITS OWN queue entry. While its validated cover
    // is still loading, show that track's raw provider artwork or its neutral placeholder —
    // never the live/previous track's cover (stale-artwork bug).
    val readyUrl = targetUrl ?: query?.rawArtworkUri?.trim()?.takeIf { it.isNotEmpty() }
    if (readyUrl.isNullOrBlank()) {
        com.nocturne.music.core.components.NeutralAlbumArtPlaceholder(
            modifier = previewModifier,
            shape = shape,
            contentDescription = null,
        )
    } else {
        com.nocturne.music.core.components.ProgressiveArtworkCard(
            artworkUri = readyUrl,
            contentDescription = null,
            contentScale = if (fullBleed) ContentScale.Crop else ContentScale.Fit,
            shape = if (fullBleed) RoundedCornerShape(0.dp) else shape,
            targetPx = ArtworkCarouselSpec.PREVIEW_TARGET_PX,
            fullResolution = false,
            containedBackdrop = false,
            animatePlaceholder = animatePlaceholder,
            neutralPlaceholder = true,
            modifier = previewModifier,
        )
    }
}

@Composable
private fun PlayerArtworkCardContent(
    geometry: PlayerArtworkGeometry,
    mediaConfigState: State<PlayerArtworkMediaConfig>,
    frozenCommitState: State<ArtworkCarouselFrozenCommit?>,
    albumRepository: AlbumArtworkRepository,
    artworkRepository: ArtworkRepository,
    snapToCurrentArtworkNonce: Int,
    onDisplayedCoverUrlChange: (String) -> Unit,
    swipeTransitionState: SwipeTrackTransitionState? = null,
    isPlayerVisibleProvider: () -> Boolean = { true },
) {
    // Read BOTH states directly in this small content scope (no derivedStateOf short-circuit):
    // the outgoing snapshot wins while a committed button slide is settling, then the live config
    // is picked up immediately the moment the snapshot is released.
    val frozenCommit = frozenCommitState.value
    val liveConfig = mediaConfigState.value
    val mediaConfig = frozenCommit?.mediaConfig ?: liveConfig
    // Apple Music-style animated album cover for Tool's Lateralus (bundled local loop). It is
    // mounted only while the actual artwork card is on screen — not while collapsed to the
    // mini-player, hidden behind lyrics, or covered by a full-screen Spotify Canvas — so the
    // extra decoder never runs invisibly. The static cover remains underneath as fallback.
    val motionArtwork = if (isPlayerVisibleProvider() &&
        !geometry.isLyricsOpen &&
        !mediaConfig.isCanvasMode &&
        geometry.artworkBoxAlpha > 0.02f
    ) {
        MotionAlbumArtworkCatalog.forQuery(mediaConfig.albumArtworkQuery)
    } else null
    PlayerArtworkSteadyCard(
        albumArtworkQuery = mediaConfig.albumArtworkQuery,
        albumRepository = albumRepository,
        artworkRepository = artworkRepository,
        currentTitle = mediaConfig.currentTitle,
        artworkRadius = geometry.artworkRadius,
        contentScale = if (geometry.fullBleedArtwork) ContentScale.Crop else ContentScale.Fit,
        snapToCurrentArtworkNonce = snapToCurrentArtworkNonce,
        onDisplayedCoverUrlChange = onDisplayedCoverUrlChange,
        swipeTransitionState = swipeTransitionState,
        trackKey = mediaConfig.trackId ?: mediaConfig.artworkUri ?: mediaConfig.currentTitle,
        motionArtwork = motionArtwork,
    )
}

@Composable
private fun Modifier.playerArtworkMorphModifiers(
    isLyricsOpen: Boolean,
    isCanvasMode: Boolean,
    isLandscape: Boolean,
    useUnifiedMorphSlots: Boolean,
    topPadding: androidx.compose.ui.unit.Dp,
    artworkPaddingEnd: androidx.compose.ui.unit.Dp,
    screenWidthDp: androidx.compose.ui.unit.Dp,
    artworkRadius: androidx.compose.ui.unit.Dp,
    artworkBoxAlpha: Float,
    borderAlpha: Float,
    isArtworkTransitioning: Boolean,
    artworkAlphaProvider: (() -> Float)?,
    onArtworkBoundsChanged: ((androidx.compose.ui.geometry.Rect) -> Unit)?,
    expansionProgressProvider: () -> Float,
    isCircleEntryProvider: () -> Boolean,
    morphStartRectProvider: (() -> Rect)?,
    hazeState: dev.chrisbanes.haze.HazeState,
    kineticHeroMorphProvider: (() -> Float)? = null,
    timelineBackdropMorphProvider: (() -> Float)? = null,
    lyricsBlur: Boolean = true,
    backdropPreviewAllowedProvider: () -> Boolean = { true },
    fullBleedFadeProvider: (() -> Float)? = null,
): Modifier {
    val clampedRadius = artworkRadius.coerceAtLeast(0.dp)
    // In full-bleed portrait mode the lower artwork is dissolved into the ambient gradient via
    // `fullBleedFadeProvider`. Legacy square/landscape cards stay unmasked; the scrim/feather
    // layers only engage while the cover morphs into a Kinetic / Timeline lyrics hero.
    val morphScrimActive = kineticHeroMorphProvider != null || timelineBackdropMorphProvider != null
    return this
        .graphicsLayer {
            val p = expansionProgressProvider()
            if (useUnifiedMorphSlots && !isLyricsOpen && kineticHeroMorphProvider == null && timelineBackdropMorphProvider == null && morphStartRectProvider != null) {
                val sr = morphStartRectProvider()
                val isCircle = isCircleEntryProvider()
                val targetW = size.width.coerceAtLeast(1f)
                val targetH = size.height.coerceAtLeast(1f)
                val targetLeft = (screenWidthDp.toPx() - artworkPaddingEnd.toPx() - targetW)
                val targetTop = topPadding.toPx()
                // Pill entry: artwork inset left and top (circular artwork centered in the
                // mini-player capsule). Circle entry keeps its original 7dp orb margin.
                val startMarginX = if (isCircle) 7.dp.toPx() else DockGeometry.ArtworkInset.toPx()
                val startMarginY = if (isCircle) 7.dp.toPx() else DockGeometry.ArtworkInset.toPx()
                val curvedPos = computeMorphArtworkOffset(
                    startX = sr.left + startMarginX,
                    startY = sr.top + startMarginY,
                    targetX = targetLeft,
                    targetY = targetTop,
                    progress = p,
                    isCircleEntry = isCircle,
                    arcDipPx = 42.dp.toPx(),
                )
                translationX = curvedPos.x - targetLeft
                translationY = curvedPos.y - targetTop
                transformOrigin = TransformOrigin.Center
                scaleX = 1f
                scaleY = 1f
                shadowElevation = 0f
                alpha = lerpFloat(1f, artworkBoxAlpha, phaseProgress(p, 0.25f, 0.78f)) *
                    (artworkAlphaProvider?.invoke()?.coerceIn(0f, 1f) ?: 1f)
                val axisP = FluidMorphCurve.transform(p)
                val startSize = 44.dp.toPx()
                val curW = lerpFloat(startSize, targetW, axisP)
                val curH = lerpFloat(startSize, targetH, axisP)
                val curRadius = lerpFloat(startSize * 0.5f, clampedRadius.toPx(), axisP)
                clip = true
                shape = MorphRoundRectShape(
                    left = 0f,
                    top = 0f,
                    right = curW,
                    bottom = curH,
                    cornerRadiusPx = curRadius,
                )
            } else {
                clip = false
                shape = androidx.compose.ui.graphics.RectangleShape
                translationX = 0f
                translationY = 0f
                scaleX = 1f
                scaleY = 1f
                shadowElevation = 0f
                alpha = artworkAlphaProvider?.invoke()?.let { it * artworkBoxAlpha } ?: if (isArtworkTransitioning) 0f else artworkBoxAlpha
            }
        }
        .drawWithContent {
            drawContent()
            val p = expansionProgressProvider()
            if (useUnifiedMorphSlots && !isLyricsOpen && kineticHeroMorphProvider == null && timelineBackdropMorphProvider == null && morphStartRectProvider != null) {
                val axisP = FluidMorphCurve.transform(p)
                val targetW = size.width.coerceAtLeast(1f)
                val targetH = size.height.coerceAtLeast(1f)
                val startSize = 44.dp.toPx()
                val curW = lerpFloat(startSize, targetW, axisP)
                val curH = lerpFloat(startSize, targetH, axisP)
                val curRadius = lerpFloat(startSize * 0.5f, clampedRadius.toPx(), axisP)
                val opticalGlow = computeMorphOpticalGlowAlpha(p)
                val cardBorderA = if (fullBleedFadeProvider != null) 0f else borderAlpha * (phaseProgress(p, 0.34f, 1.00f) + 0.32f * opticalGlow).coerceIn(0f, 1f)
                if (cardBorderA > 0.005f) {
                    val strokeW = lerpFloat(1.dp.toPx(), 1.6.dp.toPx(), opticalGlow)
                    if (p < 0.99f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = (0.14f + 0.12f * opticalGlow) * cardBorderA),
                            topLeft = Offset.Zero,
                            size = Size(curW, curH),
                            cornerRadius = CornerRadius(curRadius, curRadius),
                            style = Stroke(width = strokeW)
                        )
                    } else {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.20f * cardBorderA),
                                    Color.White.copy(alpha = 0.09f * cardBorderA),
                                    Color.Transparent
                                )
                            ),
                            topLeft = Offset.Zero,
                            size = Size(curW, curH),
                            cornerRadius = CornerRadius(curRadius, curRadius),
                            style = Stroke(width = strokeW)
                        )
                    }
                }
            }
        }
        .then(
            if (onArtworkBoundsChanged != null) {
                Modifier.onGloballyPositioned { coords ->
                    if (!isArtworkTransitioning) onArtworkBoundsChanged.invoke(coords.boundsInRoot())
                }
            } else Modifier
        )
        .graphicsLayer {
            if (useUnifiedMorphSlots && !isLyricsOpen && kineticHeroMorphProvider == null && timelineBackdropMorphProvider == null && morphStartRectProvider != null) {
                val p = expansionProgressProvider()
                val axisP = FluidMorphCurve.transform(p)
                val targetW = size.width.coerceAtLeast(1f)
                val targetH = size.height.coerceAtLeast(1f)
                val startSize = 44.dp.toPx()
                val curW = lerpFloat(startSize, targetW, axisP)
                val curH = lerpFloat(startSize, targetH, axisP)
                val uniformScale = maxOf(curW / targetW, curH / targetH).coerceAtLeast(0.001f)
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = (curW - targetW * uniformScale) * 0.5f
                translationY = (curH - targetH * uniformScale) * 0.5f
                scaleX = uniformScale
                scaleY = uniformScale
            } else {
                translationX = 0f
                translationY = 0f
                scaleX = 1f
                scaleY = 1f
            }
        }
        .then(if (((!isLandscape && !isLyricsOpen && !isCanvasMode && kineticHeroMorphProvider == null) || timelineBackdropMorphProvider != null)) Modifier.backdropSource(hazeState, zIndex = 1f, previewAllowed = backdropPreviewAllowedProvider) else Modifier)
        .then(
            if (fullBleedFadeProvider == null && (!useUnifiedMorphSlots || isLyricsOpen || kineticHeroMorphProvider != null || timelineBackdropMorphProvider != null)) {
                Modifier
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            if (isLyricsOpen) {
                                listOf(Color.White.copy(alpha = 0.18f * borderAlpha), Color.White.copy(alpha = 0.03f * borderAlpha))
                            } else {
                                listOf(Color.White.copy(alpha = 0.18f * borderAlpha), Color.White.copy(alpha = 0.08f * borderAlpha), Color.Transparent)
                            }
                        ),
                        shape = RoundedCornerShape(clampedRadius)
                    )
                    .clip(RoundedCornerShape(clampedRadius))
            } else Modifier
        )
        .graphicsLayer {
            val heroP = kineticHeroMorphProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            val timeP = timelineBackdropMorphProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            val fullBleedReveal = fullBleedFadeProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            if ((!isLyricsOpen && morphScrimActive) || heroP > 0.005f || timeP > 0.005f || fullBleedReveal > 0.005f) {
                compositingStrategy = CompositingStrategy.Offscreen
            } else {
                compositingStrategy = CompositingStrategy.Auto
            }
            if (heroP > 0.005f) {
                val eased = FastOutSlowInEasing.transform(heroP)
                val spinP = phaseProgress(heroP, 0.42f, 1.0f)
                rotationZ = spinP * 10f
                val heroZoom = 1f + (0.04f * eased) + (0.06f * sin(spinP * PI.toFloat()))
                scaleX = heroZoom
                scaleY = heroZoom
                if (lyricsBlur && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val blurPx = eased * 8.dp.toPx()
                    if (blurPx > 0.5f) {
                        renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                    }
                }
            } else if (timeP > 0.005f) {
                val eased = FastOutSlowInEasing.transform(timeP)
                val backdropZoom = 1f + (0.12f * eased)
                scaleX = backdropZoom
                scaleY = backdropZoom
                if (lyricsBlur && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val blurPx = eased * 44f
                    renderEffect = if (blurPx > 0.8f) {
                        BlurEffect(blurPx, blurPx, TileMode.Clamp)
                    } else null
                } else {
                    renderEffect = null
                }
            }
        }
        .drawWithContent {
            drawContent()
            val fullBleedReveal = fullBleedFadeProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            if (fullBleedReveal > 0.005f) {
                // Bottom-weighted DstIn dissolve: the cover is opaque at the top and melts
                // into the artwork-colour gradient behind the metadata and controls.
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Black,
                        0.46f to Color.Black,
                        0.58f to Color.Black.copy(alpha = 1f - 0.18f * fullBleedReveal),
                        0.70f to Color.Black.copy(alpha = 1f - 0.62f * fullBleedReveal),
                        0.84f to Color.Black.copy(alpha = 1f - 0.92f * fullBleedReveal),
                        1.00f to Color.Black.copy(alpha = 1f - fullBleedReveal),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (!morphScrimActive) return@drawWithContent
            val p = expansionProgressProvider()
            val heroP = kineticHeroMorphProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            val timeP = timelineBackdropMorphProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
            val dissolveFactor = if (isLandscape) borderAlpha else 1f
            val heroFade = (1f - phaseProgress(maxOf(heroP, timeP), 0f, 0.28f)).coerceIn(0f, 1f)
            val scrimP = (if (useUnifiedMorphSlots) phaseProgress(p, 0.86f, 1.00f) else 1f) * dissolveFactor * heroFade
            if (!isLyricsOpen && scrimP > 0.005f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Black,
                        0.50f to Color.Black,
                        0.68f to Color.Black.copy(alpha = 1f - 0.10f * scrimP),
                        0.80f to Color.Black.copy(alpha = 1f - 0.40f * scrimP),
                        0.90f to Color.Black.copy(alpha = 1f - 0.75f * scrimP),
                        1.00f to Color.Black.copy(alpha = 1f - scrimP),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (timeP > 0.005f && (!lyricsBlur || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S)) {
                drawRect(Color.Black.copy(alpha = 0.52f * FastOutSlowInEasing.transform(timeP)))
            }
            val radialFeather = phaseProgress(heroP, 0.30f, 0.88f)
            if (radialFeather > 0.005f) {
                drawRect(
                    brush = Brush.radialGradient(
                        0.00f to Color.Black,
                        0.62f to Color.Black,
                        0.86f to Color.Black.copy(alpha = 1f - 0.54f * radialFeather),
                        1.00f to Color.Black.copy(alpha = 1f - radialFeather),
                        center = center,
                        radius = size.minDimension * 0.50f
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}

private data class PlayerDisplayedArtwork(
    val identity: String,
    val bitmap: android.graphics.Bitmap,
    val coverUrl: String,
)

/**
 * The large player cover.
 *
 *  - Validation seeds the decoded square bitmap into [ArtworkRepository] under the canonical
 *    [ArtworkKey], so the first frame after Ready draws it directly (no second base-tier Coil
 *    request and no placeholder gap). A higher-resolution decode of the SAME identity swaps in
 *    silently after the crossfade window.
 *  - During a swipe the existing cover stays on screen while the next track's artwork resolves,
 *    then both bitmaps crossfade in place (Apple Music style, no translation, scaling or crop).
 *    If another swipe arrives mid-fade, the more-visible layer becomes the new base so a stale
 *    track can never remain on screen. Non-swipe track changes still snap immediately so an old
 *    cover is never composed under a new track's title while its artwork loads.
 *  - Both layers preserve the source aspect ratio exactly: `ContentScale.Crop` fills the
 *    edge-to-edge portrait stage (no stretching), while landscape and legacy card geometry use
 *    `ContentScale.Fit` inside the clipped container.
 */
@Composable
private fun PlayerArtworkSteadyCard(
    albumArtworkQuery: AlbumArtworkRepository.Query?,
    albumRepository: AlbumArtworkRepository,
    artworkRepository: ArtworkRepository,
    currentTitle: String,
    artworkRadius: androidx.compose.ui.unit.Dp,
    contentScale: ContentScale = ContentScale.Fit,
    snapToCurrentArtworkNonce: Int = 0,
    onDisplayedCoverUrlChange: (String) -> Unit = {},
    swipeTransitionState: SwipeTrackTransitionState? = null,
    trackKey: String? = null,
    motionArtwork: MotionAlbumArtwork? = null,
) {
    val radiusShape = RoundedCornerShape(artworkRadius.coerceAtLeast(0.dp))
    val artworkTrackKey = albumArtworkQuery?.cacheKey() ?: "no-track"
    val coverTrackKey = trackKey ?: artworkTrackKey
    // Key the collection by query identity: collectAsStateWithLifecycle's remembered state does
    // not reset its value when the flow instance changes, so without this the first frame after
    // a track change would read the previous track's Ready state (and then miss the handoff snap).
    val coverState by androidx.compose.runtime.key(artworkTrackKey) {
        albumRepository.stateOf(albumArtworkQuery).collectAsStateWithLifecycle()
    }
    LaunchedEffect(artworkTrackKey) {
        if (albumArtworkQuery != null) albumRepository.prefetchCurrent(albumArtworkQuery)
    }
    val readyUrl = (coverState as? AlbumArtworkRepository.State.Ready)?.url
    // Paint the CURRENT track's own raw provider artwork immediately while validation/catalog
    // lookup is still running. Never wait on a previous track's cover or strict catalog results.
    val provisionalRawUrl = albumArtworkQuery?.rawArtworkUri
        ?.trim()
        ?.takeIf { it.isNotEmpty() && (coverState is AlbumArtworkRepository.State.Loading ||
            coverState is AlbumArtworkRepository.State.Unavailable) }
    val effectiveUrl = readyUrl?.takeIf { it.isNotBlank() } ?: provisionalRawUrl
    val readyKey = remember(effectiveUrl) { effectiveUrl?.let { ArtworkKey.parse(it) } }
    val artworkStateFlow = remember(readyKey) { artworkRepository.stateOf(readyKey) }
    // Same flow-switch guard for the bitmap state keyed by the cover's canonical ArtworkKey.
    val artworkState by androidx.compose.runtime.key(readyKey) {
        artworkStateFlow.collectAsStateWithLifecycle()
    }
    val targetBitmap = when (val state = artworkState) {
        is ArtworkState.Available -> state.bitmap
        is ArtworkState.Enhancing -> state.base
        is ArtworkState.HighResolutionReady -> state.bitmap
        is ArtworkState.Failed -> state.retained
        ArtworkState.Unavailable -> null
    }?.takeUnless { it.isRecycled || it.width <= 0 || it.height <= 0 }
    val target = effectiveUrl?.takeIf { it.isNotBlank() }?.let { url ->
        val key = readyKey
        if (key != null && targetBitmap != null) {
            PlayerDisplayedArtwork(key.value, targetBitmap, url)
        } else null
    }

    // If the seeded bitmap was evicted (rare aggressive trim), restore the base decode first;
    // otherwise only the higher-resolution same-identity upgrade runs, after the transition.
    LaunchedEffect(readyKey, effectiveUrl) {
        val key = readyKey ?: return@LaunchedEffect
        if (artworkRepository.currentBitmap(key) == null) {
            artworkRepository.request(key, ArtworkRepository.BASE_TIER_PX)
        }
        delay(PLAYER_ALBUM_COVER_UPGRADE_DELAY_MS)
        artworkRepository.request(key, PLAYER_ALBUM_COVER_TARGET_PX)
    }

    // Persistent cover layers. Non-swipe track changes reset them in the effect below and hide
    // stale layers synchronously through layersUsable, preserving the instant-current-artwork
    // guarantee. Swipe changes arm artwork retention (SwipeTrackTransitionState), keep the
    // outgoing bitmap visible while the next cover resolves, then crossfade in place.
    var shown by remember { mutableStateOf<PlayerDisplayedArtwork?>(null) }
    var incoming by remember { mutableStateOf<PlayerDisplayedArtwork?>(null) }
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    var lastSnapNonce by remember {
        androidx.compose.runtime.mutableIntStateOf(snapToCurrentArtworkNonce)
    }
    var snapPending by remember { mutableStateOf(false) }
    var layersTrackKey by remember { mutableStateOf<String?>(null) }
    var incomingIsSwipeFade by remember { mutableStateOf(false) }
    val isUnavailable = target == null &&
        coverState is AlbumArtworkRepository.State.Unavailable &&
        provisionalRawUrl == null

    val snapRequestedNow = snapToCurrentArtworkNonce != lastSnapNonce
    val swipeRetaining = !snapRequestedNow && !snapPending &&
        swipeTransitionState?.shouldRetainArtwork(
            android.os.SystemClock.uptimeMillis(),
            coverTrackKey,
        ) == true
    val layersUsable = layersTrackKey == coverTrackKey || swipeRetaining

    // Render an already-ready target on the very first composition (no one-frame placeholder
    // flash). A carousel handoff (button slide) draws its ready target immediately; a swipe keeps
    // its retained outgoing base on screen until the incoming crossfade takes over.
    val snapDue = (snapPending || snapRequestedNow) && target != null
    val visible = when {
        isUnavailable -> null
        snapDue -> target
        layersUsable -> shown ?: target
        else -> target
    }
    val visibleIncoming = if (!isUnavailable && !snapDue && layersUsable) incoming else null

    LaunchedEffect(
        coverTrackKey,
        artworkTrackKey,
        target?.identity,
        target?.bitmap,
        snapToCurrentArtworkNonce,
        isUnavailable,
    ) {
        if (snapToCurrentArtworkNonce != lastSnapNonce) {
            lastSnapNonce = snapToCurrentArtworkNonce
            snapPending = true
        }
        val nowMs = android.os.SystemClock.uptimeMillis()
        val snapRequested = snapPending
        val retainForSwipe = !snapRequested &&
            swipeTransitionState?.shouldRetainArtwork(nowMs, coverTrackKey) == true
        val keyMatches = layersTrackKey == coverTrackKey

        // Non-swipe track change (auto-advance, unanimated skip, button-slide handoff): drop the
        // previous track's layers immediately so its cover can never sit under the new title.
        if (!retainForSwipe && !keyMatches) {
            incomingIsSwipeFade = false
            fade.snapTo(1f)
            when {
                isUnavailable -> {
                    shown = null
                    incoming = null
                    layersTrackKey = coverTrackKey
                    snapPending = false
                }
                target != null -> {
                    shown = target
                    incoming = null
                    layersTrackKey = coverTrackKey
                    snapPending = false
                }
                else -> {
                    // Cover still resolving: show placeholder now; keep a pending handoff snap so
                    // the cover appears directly once it is ready.
                    shown = null
                    incoming = null
                    layersTrackKey = coverTrackKey
                }
            }
            return@LaunchedEffect
        }

        if (isUnavailable) {
            // Genuinely unavailable track: clear retained layers so the neutral placeholder shows.
            incomingIsSwipeFade = false
            fade.snapTo(1f)
            shown = null
            incoming = null
            layersTrackKey = coverTrackKey
            snapPending = false
            if (retainForSwipe) swipeTransitionState?.consumeArtworkRetention(coverTrackKey)
            return@LaunchedEffect
        }

        if (target == null) {
            // New artwork is still resolving. A swipe keeps the outgoing layers visible and the
            // retention armed, so the crossfade starts the instant the bitmap becomes ready.
            return@LaunchedEffect
        }

        val snap = snapPending && !retainForSwipe
        snapPending = false
        val currentLayers = if (keyMatches || retainForSwipe) {
            ArtworkCrossfadeLayers(shown = shown, incoming = incoming)
        } else {
            ArtworkCrossfadeLayers()
        }
        val decision = resolveArtworkCrossfade(
            current = currentLayers,
            next = target,
            identityOf = { it.identity },
            unavailable = false,
            snap = snap,
            incomingProgress = fade.value,
        )
        val swipeFade = retainForSwipe &&
            decision.fadeDirective == ArtworkFadeDirective.START_INCOMING_FROM_ZERO
        when (decision.fadeDirective) {
            ArtworkFadeDirective.SNAP_VISIBLE -> {
                // Apply the layer swap and opaque fade together so no frame can show the
                // incoming cover at a stale alpha (e.g. a full-alpha flash before a fade).
                fade.snapTo(1f)
                incomingIsSwipeFade = false
                shown = decision.layers.shown
                incoming = decision.layers.incoming
            }
            ArtworkFadeDirective.START_INCOMING_FROM_ZERO -> {
                // Snap to transparent BEFORE publishing the incoming layer so the first composed
                // frame of the new cover starts at alpha 0 over the retained previous cover.
                fade.snapTo(0f)
                incomingIsSwipeFade = swipeFade
                shown = decision.layers.shown
                incoming = decision.layers.incoming
            }
            ArtworkFadeDirective.KEEP_RUNNING,
            ArtworkFadeDirective.NONE -> {
                if (decision.layers != ArtworkCrossfadeLayers(shown = shown, incoming = incoming)) {
                    shown = decision.layers.shown
                    incoming = decision.layers.incoming
                }
            }
        }
        layersTrackKey = coverTrackKey
        if (retainForSwipe) swipeTransitionState?.consumeArtworkRetention(coverTrackKey)
    }

    // Animate only the incoming layer's alpha over the retained base. Keying on the incoming
    // identity (not the object/bitmap) lets a same-identity sharper decode swap into the fading
    // layer without restarting the animation or resetting the alpha. Swipe crossfades wait out
    // the remaining metadata lead-in, then dissolve over the Apple Music-style artwork duration.
    LaunchedEffect(incoming?.identity) {
        val currentIdentity = incoming?.identity ?: return@LaunchedEffect
        val swipeFade = incomingIsSwipeFade
        val trackAtStart = coverTrackKey
        fade.snapTo(0f)
        if (swipeFade) {
            val remaining = swipeTransitionState?.swipeArtworkStartDelayRemainingMs(
                android.os.SystemClock.uptimeMillis()
            ) ?: 0L
            if (remaining > 0L) delay(remaining)
        }
        fade.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (swipeFade) {
                    SwipeTrackTransitionState.SWIPE_ARTWORK_FADE_MS
                } else {
                    PLAYER_ARTWORK_CROSSFADE_MS
                },
                easing = FastOutSlowInEasing,
            ),
        )
        val finished = incoming
        if (finished != null && finished.identity == currentIdentity) {
            shown = finished
            incoming = null
            incomingIsSwipeFade = false
            layersTrackKey = trackAtStart
            fade.snapTo(1f)
        }
    }

    // Publish only covers that were actually drawn so carousel previews can retain the last
    // visible cover (not merely the latest query, which may still be resolving) as fallback.
    LaunchedEffect(visible?.coverUrl) {
        visible?.coverUrl?.takeIf { it.isNotBlank() }?.let(onDisplayedCoverUrlChange)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (visible == null) {
            // Initial loading or genuinely unavailable: neutral placeholder, never a video thumb.
            com.nocturne.music.core.components.NeutralAlbumArtPlaceholder(
                modifier = Modifier.fillMaxSize(),
                shape = radiusShape,
                contentDescription = currentTitle,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(radiusShape)
                    .semantics { contentDescription = currentTitle },
                contentAlignment = Alignment.Center,
            ) {
                PlayerArtworkBitmapLayer(
                    bitmap = visible.bitmap,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
                val incomingArt = visibleIncoming
                if (incomingArt != null) {
                    PlayerArtworkBitmapLayer(
                        bitmap = incomingArt.bitmap,
                        contentScale = contentScale,
                        modifier = Modifier
                            .fillMaxSize()
                            // Read the animation state in the draw/layer phase: the fade advances
                            // without recomposing this card or any sibling UI every frame.
                            .graphicsLayer { alpha = fade.value },
                    )
                }
            }
        }
        if (motionArtwork != null) {
            // Local, silent looping cover. ArtistCanvasPlayer keeps its own TextureView faded in
            // only after the first decoded frame, and releases its ExoPlayer on disposal or when
            // the player page is hidden; the static cover above remains the fallback.
            Box(modifier = Modifier.fillMaxSize().clip(radiusShape)) {
                ArtistCanvasPlayer(
                    videoUrl = motionArtwork.squareAssetUrl,
                    isPlaying = true,
                    fitContent = contentScale != ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun PlayerArtworkBitmapLayer(
    bitmap: android.graphics.Bitmap,
    contentScale: ContentScale = ContentScale.Fit,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    Image(
        bitmap = imageBitmap,
        contentDescription = null,
        contentScale = contentScale,
        alignment = Alignment.Center,
        modifier = modifier,
    )
}
