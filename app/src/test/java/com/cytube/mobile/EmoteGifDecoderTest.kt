package com.cytube.mobile

import android.content.ContextWrapper
import android.graphics.drawable.BitmapDrawable
import coil.decode.ImageSource
import coil.request.Options
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

/** The emote prefetch's GIFs (EmoteGifDecoder.Factory(measureOnly = true)). */
class EmoteGifDecoderTest {

    @get:Rule val temp = TemporaryFolder()

    /** A [width]x[height] GIF of [frames] frames (their pictures 1x1: only
     *  the blocks are read here, never the pictures). */
    private fun gif(width: Int, height: Int, frames: Int): ByteArray {
        val b = ByteArrayOutputStream()
        fun u16(n: Int) { b.write(n and 0xFF); b.write(n shr 8 and 0xFF) }
        b.write("GIF89a".toByteArray())
        u16(width)
        u16(height)
        b.write(byteArrayOf(0x80.toByte(), 0, 0))
        b.write(byteArrayOf(0, 0, 0, -1, -1, -1))
        repeat(frames) {
            b.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0, 10, 0, 0, 0))
            b.write(0x2C)
            u16(0)
            u16(0)
            u16(1)
            u16(1)
            b.write(0)
            b.write(byteArrayOf(2, 2, 0x4C, 0x01, 0))
        }
        b.write(0x3B)
        return b.toByteArray()
    }

    @Test fun aMovingGifIsOnlyMeasured() {
        val measured = EmoteGifDecoder.measure(gif(498, 112, frames = 2))!!
        assertEquals(498, measured.intrinsicWidth)
        assertEquals(112, measured.intrinsicHeight)
        // Coil keeps only BitmapDrawables in memory, so a chat row asking
        // for this GIF can never be handed the size in its place.
        assertFalse((measured as Any) is BitmapDrawable)
    }

    @Test fun aStillGifIsLeftToBeDecodedAsUsual() {
        assertNull(EmoteGifDecoder.measure(gif(64, 64, frames = 1)))
        assertNull(EmoteGifDecoder.measure("not a gif at all".toByteArray()))
    }

    @Test fun thePrefetchsDecoderMeasuresAMovingGif() = runBlocking {
        val source = ImageSource(Buffer().write(gif(300, 100, frames = 3)), temp.root)
        val result = EmoteGifDecoder(source, Options(ContextWrapper(null)), measureOnly = true).decode()
        assertTrue(result.drawable is SizeOnlyDrawable)
        assertEquals(300, result.drawable.intrinsicWidth)
        assertEquals(100, result.drawable.intrinsicHeight)
        assertFalse(result.isSampled)
    }

    @Test fun thePrefetchMeasuresAGifInAFileWithoutReadingItWhole() = runBlocking {
        val file = temp.newFile("emote.gif").apply { writeBytes(gif(240, 80, frames = 4)) }
        val source = ImageSource(file.toOkioPath())
        val result = EmoteGifDecoder(source, Options(ContextWrapper(null)), measureOnly = true).decode()
        assertTrue(result.drawable is SizeOnlyDrawable)
        assertEquals(240, result.drawable.intrinsicWidth)
        assertEquals(80, result.drawable.intrinsicHeight)
    }
}
