package com.nocturne.music.core.components

import com.nocturne.music.theme.NocturneThemeColors

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Scale
import com.nocturne.music.core.artwork.AlbumArtworkRepository
import com.nocturne.music.core.artwork.ArtworkKey
import com.nocturne.music.core.artwork.ArtworkRepository
import com.nocturne.music.core.artwork.ArtworkState
import com.nocturne.music.core.utils.ArtworkUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * A luxury animated skeleton loader for music artwork cards.
 *
 * - Continuous diagonal linear gradient shimmer sweep (1400ms infinite loop).
 * - Gentle ambient breathing glow on a centered translucent music note icon.
 * - Prevents perceived latency and eliminates empty voids across all screen states,
 *   initial loading, track transitions, network delays, or missing covers.
 */
@Composable
fun MusicCardSkeleton(
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
    shape: Shape? = null,
    animated: Boolean = true
) {
    val (translateAnim, iconAlpha) = rememberMusicCardSkeletonFrame(animated)

    val baseColor = NocturneThemeColors.canvas
    val highlightColor = NocturneThemeColors.surfaceElevated

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 350f, translateAnim - 350f),
        end = Offset(translateAnim, translateAnim)
    )

    Box(
        modifier = modifier
            .then(if (shape != null) Modifier.clip(shape) else Modifier)
            .background(shimmerBrush),
        contentAlignment = Alignment.Center
    ) {
        if (showIcon) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color(0xFF8B94AB).copy(alpha = iconAlpha),
                modifier = Modifier.fillMaxSize(0.38f)
            )
        }
    }
}

/**
 * Drives the shimmer sweep and icon pulse. When [animated] is false the same visuals are drawn at
 * a fixed frame with no infinite transition running - used by hidden pre-composed carousel
 * previews so they are ready before a drag while staying idle at rest.
 */
@Composable
private fun rememberMusicCardSkeletonFrame(animated: Boolean): Pair<Float, Float> =
    if (!animated) {
        220f to 0.32f
    } else {
        val transition = rememberInfiniteTransition(label = "music_card_skeleton")
        val translateAnim by transition.animateFloat(
            initialValue = -300f,
            targetValue = 1300f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "skeleton_sweep"
        )
        val iconAlpha by transition.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.52f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeleton_icon_pulse"
        )
        translateAnim to iconAlpha
    }

/**
 * ViewModel bridge giving composables access to the singleton [ArtworkRepository] via Hilt.
 *
 * MUST be @HiltViewModel: without it Hilt generates no factory and `hiltViewModel()` falls
 * back to reflection on a no-arg constructor — which does not exist here, so the FIRST
 * composition of any artwork surface (e.g. the mini player when playback starts) crashed
 * with NoSuchMethodException.
 */
@HiltViewModel
class ArtworkViewModel @Inject constructor(
    val repository: ArtworkRepository,
    val albumArtworkRepository: AlbumArtworkRepository,
) : ViewModel()

/**
 * Builds a tiny blurred stand-in of [bitmap] used as a subtle letterbox backdrop behind a
 * contained (Fit) artwork. Downscaling to [size] x [size] with bilinear filtering and letting the
 * GPU upscale it back produces a soft blur at negligible cost (a ~2 KB texture, no RenderEffect),
 * so it stays cheap on low-end devices and is created only once per artwork.
 */
internal fun createTinyBlurredBackdrop(bitmap: Bitmap?, size: Int = 24): ImageBitmap? {
    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
    return runCatching {
        Bitmap.createScaledBitmap(bitmap, size.coerceAtLeast(4), size.coerceAtLeast(4), true).asImageBitmap()
    }.getOrNull()
}

/**
 * A high-performance progressive artwork component — the ONE artwork renderer for every
 * surface (Home, Search, Library, Queue, Mini Player, Full Player).
 *
 * Display sequence (architecture contract):
 *  1. Frame 0: elegant skeleton (or instant bitmap if the repository already resolved it).
 *  2. As soon as ANY usable resolution is ready → display it immediately, no waiting.
 *  3. In the background the repository resolves the highest-quality decode of the SAME artwork
 *     identity ([ArtworkKey]).
 *  4. When the higher-quality bitmap is fully decoded it REPLACES the displayed one silently —
 *     no crossfade, no zoom, no fade, no scale, no visible transition of any kind. The user
 *     perceives the same image getting sharper, never the artwork changing. Both tiers are
 *     built from one canonical key, so the composition is identical by construction.
 *  5. If the upgrade fails, the currently displayed artwork is RETAINED — never blank, never
 *     flashed back to a skeleton.
 *  6. Track-to-track artwork changes are identity changes ([key] differs): the new state simply
 *     takes over. Callers that animate track changes (player cover-flow) snapshot per track;
 *     this component itself only swaps content on identity change or same-identity upgrade.
 */
@Composable
fun ProgressiveArtworkCard(
    artworkUri: String?,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    shape: Shape? = null,
    targetPx: Int = 1024,
    colorFilter: androidx.compose.ui.graphics.ColorFilter? = null,
    fullResolution: Boolean = false,
    /**
     * When true, the artwork is never cropped: it is drawn with [contentScale] (typically
     * `ContentScale.Fit`) centered on top of a subtle blurred backdrop made from the same image,
     * so the full original cover stays recognizable even when the container's aspect ratio does
     * not match the artwork.
     */
    containedBackdrop: Boolean = false,
    /**
     * Set false while this card is composed off-screen/hidden so a missing cover's placeholder
     * does not run its infinite shimmer animation until the card is actually shown.
     */
    animatePlaceholder: Boolean = true,
    /**
     * Optional delay before requesting the high-resolution repository tier. When > 0 the base
     * tier loads immediately (fast first paint) and the hi-res decode/upload is pushed past the
     * current swipe/track-change transition; ignored for target sizes at or below the base tier.
     */
    upgradeDelayMs: Long = 0L,
    /**
     * When true, draw a static neutral album placeholder (flat theme surface + note icon) while
     * loading or when the cover is unavailable instead of the shimmer skeleton. Used by the
     * Now Playing cover so a missing/unsupported thumbnail never looks like album artwork.
     */
    neutralPlaceholder: Boolean = false,
) {
    if (artworkUri.isNullOrEmpty()) {
        if (neutralPlaceholder) {
            NeutralAlbumArtPlaceholder(
                modifier = modifier,
                shape = shape,
                contentDescription = contentDescription,
            )
        } else {
            // NO ARTWORK → intentional placeholder (not an error state).
            MusicCardSkeleton(modifier = modifier, showIcon = true, shape = shape)
        }
        return
    }

    val context = LocalContext.current
    // Canonical identity: different URL variants of the same artwork collapse into one key, so
    // every surface observes the same state and shares the same Coil cache entries.
    val key = remember(artworkUri) { ArtworkKey.parse(artworkUri) }
    val viewModel: ArtworkViewModel = hiltViewModel()
    // Key by ArtworkKey so rapid skips never retain the previous song's bitmap across a single recomposition.
    val state = androidx.compose.runtime.key(key) {
        val collected by viewModel.repository.stateOf(key).collectAsStateWithLifecycle()
        LaunchedEffect(key, targetPx, upgradeDelayMs) {
            val resolvedKey = key ?: return@LaunchedEffect
            if (upgradeDelayMs > 0L && targetPx > ArtworkRepository.BASE_TIER_PX) {
                // Fast base tier immediately, then wait for the transition to settle before
                // decoding/uploading the heavy high-resolution bitmap.
                viewModel.repository.request(resolvedKey, targetPx = ArtworkRepository.BASE_TIER_PX)
                kotlinx.coroutines.delay(upgradeDelayMs)
            }
            viewModel.repository.request(resolvedKey, targetPx = targetPx)
        }
        collected
    }

    val shapeModifier = if (shape != null) Modifier.clip(shape) else Modifier

    val bitmap = when (val s = state) {
        is ArtworkState.Available -> s.bitmap
        is ArtworkState.Enhancing -> s.base
        is ArtworkState.HighResolutionReady -> s.bitmap
        is ArtworkState.Failed -> s.retained
        ArtworkState.Unavailable -> null
    }

    // Wait briefly before kicking off the secondary full-res upgrade so rapid skips do not
    // open and cancel live OkHttp BitmapFactoryDecoder streams mid-decode.
    val fullResReadyForKey by androidx.compose.runtime.produceState(
        initialValue = false,
        key1 = key,
        key2 = fullResolution
    ) {
        value = false
        if (fullResolution && key != null) {
            kotlinx.coroutines.delay(80L)
            value = true
        }
    }

    // Keep large decodes in Coil's bounded cache, out of shared transition state.
    // Key by artwork so a fast skip cannot show the previous song's successful painter.
    val upgrade = if (fullResReadyForKey && key != null) androidx.compose.runtime.key(key) {
        val metrics = context.resources.displayMetrics
        val side = minOf(metrics.widthPixels, metrics.heightPixels).coerceIn(1, ArtworkKey.PLAYER_SOURCE_PX)
        val request = remember(context, key, side) {
            ImageRequest.Builder(context)
                .data(key.playerUrl())
                .size(side, side)
                .scale(Scale.FIT)
                .crossfade(false)
                .build()
        }
        val painter = rememberAsyncImagePainter(request, contentScale = contentScale)
        (painter.state as? AsyncImagePainter.State.Success)?.painter
    } else null
    val display = upgrade ?: bitmap?.takeUnless { it.isRecycled }?.let {
        remember(it) { androidx.compose.ui.graphics.painter.BitmapPainter(it.asImageBitmap()) }
    }
    val backdropBitmap = if (containedBackdrop) remember(bitmap) { createTinyBlurredBackdrop(bitmap) } else null
    if (display != null) {
        if (containedBackdrop) {
            Box(
                modifier = modifier.then(shapeModifier),
                contentAlignment = alignment
            ) {
                if (backdropBitmap != null) {
                    // Subtle blurred cover behind the letterboxed (contained) artwork.
                    Image(
                        bitmap = backdropBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        alpha = 0.55f
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.22f))
                    )
                }
                Image(
                    painter = display,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    alignment = alignment,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Image(
                painter = display,
                contentDescription = contentDescription,
                contentScale = contentScale,
                alignment = alignment,
                colorFilter = colorFilter,
                modifier = modifier.then(shapeModifier)
            )
        }
    } else if (neutralPlaceholder) {
        // Neutral static album placeholder while loading or if the verified cover cannot decode.
        NeutralAlbumArtPlaceholder(
            modifier = modifier,
            shape = shape,
            contentDescription = contentDescription,
        )
    } else {
        // Loading (or identity failed to resolve any bitmap): shimmer skeleton.
        MusicCardSkeleton(
            modifier = modifier,
            showIcon = true,
            shape = shape,
            animated = animatePlaceholder,
        )
    }
}

/**
 * Flat neutral album placeholder. Deliberately static (no shimmer, zoom, pulse or animation) so
 * the large Now Playing cover never presents a video thumbnail/letterboxed image as cover art.
 */
@Composable
fun NeutralAlbumArtPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    contentDescription: String? = null,
) {
    val shapeModifier = if (shape != null) Modifier.clip(shape) else Modifier
    val semanticsModifier = if (!contentDescription.isNullOrBlank()) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else Modifier
    Box(
        modifier = modifier
            .then(semanticsModifier)
            .then(shapeModifier)
            .background(NocturneThemeColors.surfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color(0xFF8B94AB).copy(alpha = 0.42f),
            modifier = Modifier.fillMaxSize(0.26f),
        )
    }
}

/**
 * Fast Coil-model thumbnail for dense lists (Home shelves, search rows, queue rows) where
 * per-row repository state is unnecessary. Uses the canonical fast tier so cache keys stay
 * consistent with the rest of the app.
 */
@Composable
fun FastThumbnail(
    artworkUri: String?,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    sizePx: Int = 300,
    cropLetterbox: Boolean = false
) {
    if (artworkUri.isNullOrEmpty()) {
        MusicCardSkeleton(modifier = modifier, showIcon = true)
        return
    }
    val context = LocalContext.current
    val model = remember(artworkUri, sizePx, cropLetterbox) {
        ArtworkUtils.buildFastThumbnailModel(context, artworkUri, sizePx, cropLetterbox)
    }
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
    )
}
