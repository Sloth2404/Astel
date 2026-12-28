package com.nocturne.music.core.playback

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * End-to-end check of the bitmap that Nocturne hands to Media3/MediaSession, notifications and
 * third-party home-screen media widgets (e.g. Nothing Media Player).
 */
@RunWith(AndroidJUnit4::class)
class CoilBitmapLoaderArtworkTest {

    @Test
    fun loadBitmap_returnsFullBleedSquareForLetterboxedYoutubeStyleArtwork() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "test_letterboxed_hqdefault.jpg")
        val source = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.rgb(46, 56, 65)) // grey blurred side panels
        val black = Paint().apply { color = Color.BLACK }
        canvas.drawRect(0f, 0f, 480f, 45f, black)
        canvas.drawRect(0f, 315f, 480f, 360f, black)
        val cover = Paint().apply { color = Color.rgb(245, 245, 245) }
        canvas.drawRect(105f, 45f, 375f, 315f, cover)
        FileOutputStream(file).use { out -> source.compress(Bitmap.CompressFormat.JPEG, 95, out) }

        val loader = CoilBitmapLoader(context)
        val bitmap = loader.loadBitmap(Uri.fromFile(file)).get(15, TimeUnit.SECONDS)

        assertEquals(CoilBitmapLoader.ARTWORK_SIZE_PX, bitmap.width)
        assertEquals(CoilBitmapLoader.ARTWORK_SIZE_PX, bitmap.height)
        // Just inside the corners and at the centre must be cover pixels, not black bars or grey
        // side panels: this is what makes the system/third-party media widget full-bleed.
        for ((x, y) in listOf(6 to 6, 505 to 6, 6 to 505, 505 to 505, 256 to 256)) {
            val pixel = bitmap.getPixel(x, y)
            assertEquals("opaque at $x,$y", 255, Color.alpha(pixel))
            assertTrue("cover at $x,$y was ${Integer.toHexString(pixel)}", Color.red(pixel) > 210)
            assertTrue("cover at $x,$y was ${Integer.toHexString(pixel)}", Color.green(pixel) > 210)
            assertTrue("cover at $x,$y was ${Integer.toHexString(pixel)}", Color.blue(pixel) > 210)
        }
    }
}
