package com.nocturne.music.core.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.nocturne.music.core.utils.CropLetterboxTransformation

/**
 * Shared artwork rasterizer for surfaces that cannot rely on an ImageView scaleType alone
 * (RemoteViews bitmaps, MediaSession/legacy bitmap metadata, notification artwork, system
 * widgets). It always produces a fully opaque, full-bleed bitmap of the exact requested size.
 */
object ArtworkBitmapCropper {

    /**
     * CENTER_CROP [source] into an exact [targetWidth] x [targetHeight] ARGB_8888 bitmap.
     *
     * The transform is uniform (no stretching). Anything outside the target is clipped, so the
     * result has no transparent/black/grey padding even when the source is portrait, landscape or
     * has a different aspect ratio from the target.
     */
    fun centerCrop(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val dstW = targetWidth.coerceAtLeast(1)
        val dstH = targetHeight.coerceAtLeast(1)
        if (source.width == dstW && source.height == dstH && source.config == Bitmap.Config.ARGB_8888) {
            return source
        }
        val output = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val transform = ArtworkGeometry.centerCropTransform(source.width, source.height, dstW, dstH)
        val matrix = Matrix().apply {
            setScale(transform.scale, transform.scale)
            postTranslate(transform.translateX, transform.translateY)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    /** CENTER_CROP a square cover (the canonical shape for system/legacy media artwork). */
    fun centerCropSquare(source: Bitmap, sizePx: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        return centerCrop(source, size, size)
    }

    /**
     * Removes baked-in black letterbox/pillarbox bars (common in YouTube hqdefault/sddefault
     * thumbnails) and then CENTER_CROPs the remaining picture into a full-bleed square.
     *
     * For an auto-generated art-track thumbnail, stripping the 4:3 black bars leaves the 16:9 frame
     * (album cover centred over blurred side panels); the square centre crop then keeps only the
     * cover itself, eliminating both the black bars and the grey side margins.
     */
    suspend fun normalizeSquareArtwork(source: Bitmap, sizePx: Int): Bitmap {
        val sanitized = runCatching {
            CropLetterboxTransformation().transform(source, coil.size.Size.ORIGINAL)
        }.getOrDefault(source)
        return centerCropSquare(sanitized, sizePx)
    }
}
