package com.nocturne.music.core.components

/**
 * Geometry for drawing an image fully inside a viewport: the whole source rectangle stays visible,
 * the original aspect ratio is preserved, the result is centered, and the image is never cropped
 * or stretched (equivalent to `ContentScale.Fit`).
 */
internal data class ArtworkFitGeometry(
    val scale: Float,
    val drawWidth: Float,
    val drawHeight: Float,
    val offsetX: Float,
    val offsetY: Float,
)

/**
 * Computes a center-fit ("contain") placement of a [srcWidth] x [srcHeight] image inside a
 * [viewWidth] x [viewHeight] viewport. [extraScale] multiplies the fitted scale (used only by
 * transition effects) and [translateX] shifts the centered result horizontally.
 *
 * For any non-degenerate input the returned draw size never exceeds the fitted viewport when
 * `extraScale <= 1f`, so important parts of the artwork can never be cropped away.
 */
internal fun computeArtworkContainGeometry(
    srcWidth: Float,
    srcHeight: Float,
    viewWidth: Float,
    viewHeight: Float,
    extraScale: Float = 1f,
    translateX: Float = 0f,
): ArtworkFitGeometry {
    val safeW = srcWidth.coerceAtLeast(1f)
    val safeH = srcHeight.coerceAtLeast(1f)
    val safeViewW = viewWidth.coerceAtLeast(1f)
    val safeViewH = viewHeight.coerceAtLeast(1f)
    val fitScale = minOf(safeViewW / safeW, safeViewH / safeH)
    val scale = fitScale * extraScale.coerceAtLeast(0.01f)
    val drawW = safeW * scale
    val drawH = safeH * scale
    return ArtworkFitGeometry(
        scale = scale,
        drawWidth = drawW,
        drawHeight = drawH,
        offsetX = (safeViewW - drawW) * 0.5f + translateX,
        offsetY = (safeViewH - drawH) * 0.5f,
    )
}
