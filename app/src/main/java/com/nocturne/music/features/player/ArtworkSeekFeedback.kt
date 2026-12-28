package com.nocturne.music.features.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * YouTube Music-style double-tap seek feedback drawn on top of the album artwork.
 *
 * The badge is always confined to the half that was tapped (left = rewind, right = forward),
 * fades in/out smoothly, shows a directional 10-second icon inside a circular progress ring with
 * a subtle expanding ripple, and updates its accumulated amount on repeated double-taps.
 * It has no pointer input, so it never interferes with the artwork gesture surface.
 */
@Composable
internal fun ArtworkSeekFeedbackOverlay(
    feedback: ArtworkSeekFeedback?,
    modifier: Modifier = Modifier,
) {
    var lastShown by remember { mutableStateOf<ArtworkSeekFeedback?>(null) }
    LaunchedEffect(feedback) {
        if (feedback != null) lastShown = feedback
    }

    val active = feedback != null
    // Kept above the early returns so the animation state exists (at alpha 0) before the first
    // double-tap and every appearance fades in smoothly instead of popping in.
    val alpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (active) {
                ArtworkGestureSpec.SEEK_FEEDBACK_FADE_IN_MS
            } else {
                ArtworkGestureSpec.SEEK_FEEDBACK_FADE_OUT_MS
            },
            easing = FastOutSlowInEasing,
        ),
        label = "artwork_seek_feedback_alpha",
    )

    val shown = feedback ?: lastShown
    if (shown == null) return
    if (!active && alpha <= 0.001f) return

    val ringProgress = remember { Animatable(0f) }
    val rippleProgress = remember { Animatable(1f) }
    val nonce = feedback?.nonce
    LaunchedEffect(nonce) {
        if (nonce == null) return@LaunchedEffect
        ringProgress.snapTo(0f)
        rippleProgress.snapTo(0f)
        launch {
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ArtworkGestureSpec.SEEK_FEEDBACK_RIPPLE_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
        ringProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = ArtworkGestureSpec.SEEK_FEEDBACK_RING_MS,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    val isRewind = shown.direction == ArtworkSeekDirection.REWIND
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha },
    ) {
        Box(
            modifier = Modifier
                .align(if (isRewind) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            SeekFeedbackBadge(
                isRewind = isRewind,
                accumulatedMs = shown.accumulatedMs,
                ringProgress = ringProgress.value,
                rippleProgress = rippleProgress.value,
            )
        }
    }
}

@Composable
private fun SeekFeedbackBadge(
    isRewind: Boolean,
    accumulatedMs: Long,
    ringProgress: Float,
    rippleProgress: Float,
) {
    val seconds = (accumulatedMs / 1000L).coerceAtLeast(1L)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            // Subtle expanding ripple behind the badge.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rippleRadius = size.minDimension * (0.30f + 0.30f * rippleProgress.coerceIn(0f, 1f))
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f * (1f - rippleProgress.coerceIn(0f, 1f))),
                    radius = rippleRadius,
                    center = center,
                )
            }
            // Translucent dark backing keeps the white feedback legible over bright covers.
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.46f))
            )
            // Circular 10-second progress ring (fills clockwise for forward, counter-clockwise
            // for rewind).
            Canvas(modifier = Modifier.size(84.dp)) {
                val strokeWidth = 3.dp.toPx()
                val inset = strokeWidth * 0.5f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = Color.White.copy(alpha = 0.20f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                val sweep = 360f * ringProgress.coerceIn(0f, 1f)
                drawArc(
                    color = Color.White.copy(alpha = 0.95f),
                    startAngle = if (isRewind) -90f - sweep else -90f,
                    sweepAngle = if (isRewind) -sweep else sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
            Icon(
                imageVector = if (isRewind) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                contentDescription = if (isRewind) "Rewind 10 seconds" else "Forward 10 seconds",
                tint = Color.White,
                modifier = Modifier.size(42.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$seconds seconds",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.8f),
                    offset = Offset(0f, 1f),
                    blurRadius = 6f,
                )
            ),
        )
    }
}
