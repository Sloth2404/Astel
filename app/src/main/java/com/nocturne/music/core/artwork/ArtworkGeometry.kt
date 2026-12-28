package com.nocturne.music.core.artwork

/**
 * Pure-JVM geometry for CENTER_CROP artwork rendering.
 *
 * Every widget/system artwork surface must fill its target rectangle edge to edge without
 * letterboxing or stretching. The source is scaled uniformly by the larger of the horizontal and
 * vertical coverage ratios, then centred; the excess edge is clipped by the target bitmap/canvas.
 */
object ArtworkGeometry {

    data class CenterCropTransform(
        val scale: Float,
        val translateX: Float,
        val translateY: Float,
        val scaledWidth: Float,
        val scaledHeight: Float,
    )

    fun centerCropTransform(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
    ): CenterCropTransform {
        val srcW = sourceWidth.coerceAtLeast(1).toFloat()
        val srcH = sourceHeight.coerceAtLeast(1).toFloat()
        val dstW = targetWidth.coerceAtLeast(1).toFloat()
        val dstH = targetHeight.coerceAtLeast(1).toFloat()

        // max() (not min()) is the CENTER_CROP contract: cover the target completely,
        // preserve aspect ratio, and let the excess dimension overflow and be clipped.
        val scale = maxOf(dstW / srcW, dstH / srcH)
        val scaledW = srcW * scale
        val scaledH = srcH * scale
        return CenterCropTransform(
            scale = scale,
            translateX = (dstW - scaledW) / 2f,
            translateY = (dstH - scaledH) / 2f,
            scaledWidth = scaledW,
            scaledHeight = scaledH,
        )
    }
}
