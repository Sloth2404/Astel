package com.nocturne.music.core.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArtworkBitmapCropperTest {

    @Test
    fun normalizeSquareArtwork_stripsYoutubeLetterboxAndGreySidePanels() {
        // Mirror a YouTube hqdefault/sddefault art-track thumbnail: 4:3 canvas, black letterbox
        // bars on top/bottom, a 16:9 frame, and a square cover centred over blurred side panels.
        val source = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.rgb(46, 56, 65)) // grey side panels
        val black = Paint().apply { color = Color.BLACK }
        canvas.drawRect(0f, 0f, 480f, 45f, black)
        canvas.drawRect(0f, 315f, 480f, 360f, black)
        val cover = Paint().apply { color = Color.rgb(250, 250, 250) }
        canvas.drawRect(105f, 45f, 375f, 315f, cover)

        val out = runBlocking { ArtworkBitmapCropper.normalizeSquareArtwork(source, 512) }

        assertEquals(512, out.width)
        assertEquals(512, out.height)
        // Sample just inside the rounded corners; bilinear filtering at the exact boundary blends
        // the first cover pixel with the adjacent side panel, which is visually negligible.
        for ((x, y) in listOf(2 to 2, 509 to 2, 2 to 509, 509 to 509, 256 to 256)) {
            val pixel = out.getPixel(x, y)
            assertEquals("alpha at $x,$y", 255, Color.alpha(pixel))
            assertTrue("no black bar/grey panel at $x,$y: ${Integer.toHexString(pixel)}", Color.red(pixel) > 235)
            assertTrue("no black bar/grey panel at $x,$y: ${Integer.toHexString(pixel)}", Color.green(pixel) > 235)
            assertTrue("no black bar/grey panel at $x,$y: ${Integer.toHexString(pixel)}", Color.blue(pixel) > 235)
        }
    }

    @Test
    fun centerCrop_fillsExactTargetForPortraitLandscapeAndSquareSources() {
        val cases = listOf(600 to 300, 300 to 600, 400 to 400)
        for ((w, h) in cases) {
            val source = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            source.eraseColor(Color.rgb(20, 140, 220))
            val out = ArtworkBitmapCropper.centerCrop(source, 480, 480)
            assertEquals(480, out.width)
            assertEquals(480, out.height)
            for ((x, y) in listOf(0 to 0, 479 to 0, 0 to 479, 479 to 479)) {
                val pixel = out.getPixel(x, y)
                assertEquals("source ${w}x$h must stay opaque at $x,$y", 255, Color.alpha(pixel))
                assertTrue("source ${w}x$h must be filled by artwork at $x,$y", Color.blue(pixel) > 180)
            }
        }
    }
}
