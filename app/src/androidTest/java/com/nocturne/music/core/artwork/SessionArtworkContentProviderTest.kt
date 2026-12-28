package com.nocturne.music.core.artwork

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class SessionArtworkContentProviderTest {

    @Test
    fun sessionUri_servesFullBleedSquareFromLetterboxedArtwork() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "session_provider_letterboxed_${System.currentTimeMillis()}.jpg")
        val source = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.rgb(46, 56, 65))
        val black = Paint().apply { color = Color.BLACK }
        canvas.drawRect(0f, 0f, 480f, 45f, black)
        canvas.drawRect(0f, 315f, 480f, 360f, black)
        val cover = Paint().apply { color = Color.rgb(245, 245, 245) }
        canvas.drawRect(105f, 45f, 375f, 315f, cover)
        FileOutputStream(file).use { out -> source.compress(Bitmap.CompressFormat.JPEG, 96, out) }

        val uri = SessionArtworkUris.sessionUri(context, Uri.fromFile(file).toString())
        assertNotNull(uri)
        assertEquals("image/png", context.contentResolver.getType(uri!!))

        val bitmap = context.contentResolver.openInputStream(uri)!!.use { input ->
            BitmapFactory.decodeStream(input)
        }
        assertNotNull(bitmap)
        assertEquals(512, bitmap!!.width)
        assertEquals(512, bitmap.height)
        for ((x, y) in listOf(8 to 8, 503 to 8, 8 to 503, 503 to 503, 256 to 256)) {
            val pixel = bitmap.getPixel(x, y)
            assertEquals("opaque at $x,$y", 255, Color.alpha(pixel))
            assertTrue("no bars/panels at $x,$y: ${Integer.toHexString(pixel)}", Color.red(pixel) > 210)
            assertTrue("no bars/panels at $x,$y: ${Integer.toHexString(pixel)}", Color.green(pixel) > 210)
            assertTrue("no bars/panels at $x,$y: ${Integer.toHexString(pixel)}", Color.blue(pixel) > 210)
        }
        file.delete()
    }

    @Test
    fun unsignedOrTamperedSessionUriIsRejected() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val valid = SessionArtworkUris.sessionUri(context, "https://i.ytimg.com/vi/abc12345678/hqdefault.jpg")!!
        val forged = valid.buildUpon()
            .clearQuery()
            .appendQueryParameter("sig", "00".repeat(32))
            .build()
        assertNull(context.contentResolver.getType(forged))

        var rejected = false
        try {
            context.contentResolver.openInputStream(forged)?.close()
        } catch (_: FileNotFoundException) {
            rejected = true
        } catch (_: SecurityException) {
            rejected = true
        }
        assertTrue(rejected)

        val badAuthority = valid.buildUpon().authority("com.example.other").build()
        assertNull(SessionArtworkUris.decodeVerified(context, badAuthority))
    }

    @Test
    fun metadataWrapperKeepsOriginalUriForAppUi() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val original = "https://i.ytimg.com/vi/O0YxeTjFn70/sddefault.jpg?sqp=abc"
        val raw = MediaMetadata.Builder()
            .setTitle("The Humbling River")
            .setArtist("Puscifer")
            .setArtworkUri(Uri.parse(original))
            .build()
        val wrapped = raw.withSessionArtworkUri(context)
        val sessionUri = wrapped.artworkUri.toString()
        assertTrue(sessionUri.startsWith("content://${SessionArtworkUris.authority(context)}/square/"))
        assertEquals(original, wrapped.originalArtworkUriString())

        val item = MediaItem.Builder()
            .setMediaId("O0YxeTjFn70")
            .setUri("youtube://O0YxeTjFn70")
            .setMediaMetadata(wrapped)
            .build()
        assertEquals(original, item.originalArtworkUriString())
        assertEquals(sessionUri, item.mediaMetadata.artworkUri.toString())
    }
}
