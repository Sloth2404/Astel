package com.nocturne.music.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp

/** One left-to-right sweep of the subtle buffering highlight along the seekbar track. */
internal const val SEEKBAR_BUFFER_SWEEP_MS = 1_150

/** Static highlight position used when the system requests reduced motion. */
internal const val SEEKBAR_BUFFER_REDUCED_PHASE = 0.62f

private const val SEEKBAR_BUFFER_BAND_FRACTION = 0.24f
private const val SEEKBAR_BUFFER_BAND_MIN_DP = 22f
private const val SEEKBAR_BUFFER_BAND_MAX_DP = 88f
private const val SEEKBAR_BUFFER_PEAK_ALPHA = 0.50f

/**
 * Drives the buffering highlight with a single [Animatable] tween. The phase is only ever read
 * from the seekbar's Canvas draw lambda, so each animation frame invalidates draw without
 * recomposing any player UI. The effect is keyed on [active] and [resetKey], so playback
 * buffering completion, pausing (inactive), seeking and track changes cancel the animation
 * immediately and restart it from the start when needed.
 */
internal class SeekbarBufferingSweep {
    private val phaseAnim = Animatable(0f)

    /** Draw-phase read only; reading inside Canvas avoids recomposition during the sweep. */
    val phase: Float
        get() = phaseAnim.value

    suspend fun animate(active: Boolean) {
        if (!active) {
            phaseAnim.snapTo(0f)
            return
        }
        phaseAnim.snapTo(0f)
        phaseAnim.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = SEEKBAR_BUFFER_SWEEP_MS,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
        )
    }
}

@Composable
internal fun rememberSeekbarBufferingSweep(
    active: Boolean,
    resetKey: Any?,
): SeekbarBufferingSweep {
    val sweep = remember { SeekbarBufferingSweep() }
    LaunchedEffect(active, resetKey) {
        sweep.animate(active)
    }
    return sweep
}

/**
 * Left edge of the sweeping highlight band for a phase in `[0, 1]`. Phase 0 starts fully just
 * outside the left track cap; phase 1 finishes fully just outside the right track cap. The
 * smoothstep curve makes entry/exit and looping feel fluid without a hard restart.
 */
internal fun seekbarBufferingBandLeft(
    sweepPhase: Float,
    startX: Float,
    endX: Float,
    bandWidthPx: Float,
): Float {
    val trackWidth = (endX - startX).coerceAtLeast(0f)
    val bandWidth = bandWidthPx.coerceAtLeast(0f)
    val t = sweepPhase.coerceIn(0f, 1f)
    val eased = t * t * (3f - 2f * t)
    return startX - bandWidth + (trackWidth + bandWidth) * eased
}

/**
 * Draws a soft, translucent capsule highlight sweeping across the seekbar track. The highlight
 * is clipped to the track span and drawn underneath the solid active progress (or, where the
 * active track is drawn first, white-over-white leaves the playback progress visually intact),
 * so actual playback progress and the loading sweep stay clearly distinguishable.
 */
internal fun DrawScope.drawSeekbarBufferingHighlight(
    sweepPhase: Float,
    startX: Float,
    endX: Float,
    centerY: Float,
    trackHeightPx: Float,
    color: Color = Color.White,
) {
    val trackWidth = endX - startX
    if (trackWidth <= 0f || trackHeightPx <= 0f || color.alpha <= 0f) return
    val bandWidth = (trackWidth * SEEKBAR_BUFFER_BAND_FRACTION)
        .coerceIn(SEEKBAR_BUFFER_BAND_MIN_DP.dp.toPx(), SEEKBAR_BUFFER_BAND_MAX_DP.dp.toPx())
        .coerceAtMost(trackWidth)
    val bandLeft = seekbarBufferingBandLeft(sweepPhase, startX, endX, bandWidth)
    val bandTop = centerY - trackHeightPx * 0.5f
    val radius = CornerRadius(trackHeightPx * 0.5f, trackHeightPx * 0.5f)
    clipRect(
        left = startX,
        top = bandTop,
        right = endX,
        bottom = centerY + trackHeightPx * 0.5f,
    ) {
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    color.copy(alpha = 0f),
                    color.copy(alpha = SEEKBAR_BUFFER_PEAK_ALPHA * color.alpha),
                    color.copy(alpha = 0f),
                ),
                startX = bandLeft,
                endX = bandLeft + bandWidth,
            ),
            topLeft = Offset(bandLeft, bandTop),
            size = Size(bandWidth, trackHeightPx),
            cornerRadius = radius,
        )
    }
}
