package com.cytube.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class GifFramesTest {
    /** A 1x1 GIF of [frames] frames, built by hand: header, a 2-colour table,
     *  then per frame a timing extension and an image (with its own colour
     *  table if [local]), then the end. */
    private fun gif(frames: Int, local: Boolean = false): ByteArray {
        val b = ByteArrayOutputStream()
        b.write("GIF89a".toByteArray())
        b.write(byteArrayOf(1, 0, 1, 0, 0x80.toByte(), 0, 0))
        b.write(byteArrayOf(0, 0, 0, -1, -1, -1))
        repeat(frames) {
            b.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0, 10, 0, 0, 0))
            b.write(byteArrayOf(0x2C, 0, 0, 0, 0, 1, 0, 1, 0, if (local) 0x80.toByte() else 0))
            if (local) b.write(byteArrayOf(0, 0, 0, -1, -1, -1))
            b.write(byteArrayOf(2, 2, 0x4C, 0x01, 0))
        }
        b.write(0x3B)
        return b.toByteArray()
    }

    @Test fun countsTheFrames() {
        assertEquals(1, GifFrames.count(gif(1)))
        assertEquals(3, GifFrames.count(gif(3)))
        assertEquals(4, GifFrames.count(gif(4, local = true)))
    }

    @Test fun stopsAtTheLimit() = assertEquals(2, GifFrames.count(gif(5), atMost = 2))

    @Test fun notAGifOrCutShort() {
        assertEquals(0, GifFrames.count("not a gif at all".toByteArray()))
        assertEquals(0, GifFrames.count(ByteArray(0)))
        assertTrue(GifFrames.count(gif(3).copyOf(40)) <= 1)
    }

    /** A GIF whose logical screen is [screenW]x[screenH], with a frame of
     *  each of [frames] (left, top, width, height), and before them the
     *  looping extension and a comment, as animated GIFs have. */
    private fun sizedGif(screenW: Int, screenH: Int, vararg frames: IntArray): ByteArray {
        val b = ByteArrayOutputStream()
        fun u16(n: Int) { b.write(n and 0xFF); b.write(n shr 8 and 0xFF) }
        b.write("GIF89a".toByteArray())
        u16(screenW)
        u16(screenH)
        b.write(byteArrayOf(0x81.toByte(), 0, 0))                         // a 4-colour table
        b.write(ByteArray(12))
        b.write(byteArrayOf(0x21, 0xFF.toByte(), 11))
        b.write("NETSCAPE2.0".toByteArray())
        b.write(byteArrayOf(3, 1, 0, 0, 0))
        b.write(byteArrayOf(0x21, 0xFE.toByte(), 5))
        b.write("hello".toByteArray())
        b.write(0)
        for ((left, top, width, height) in frames) {
            b.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0, 10, 0, 0, 0))
            b.write(0x2C)
            u16(left)
            u16(top)
            u16(width)
            u16(height)
            b.write(0)
            b.write(byteArrayOf(2, 2, 0x4C, 0x01, 0))
        }
        b.write(0x3B)
        return b.toByteArray()
    }

    @Test fun sizeIsTheLogicalScreen() {
        assertEquals(498 to 112, GifFrames.size(sizedGif(498, 112, intArrayOf(0, 0, 498, 112), intArrayOf(0, 0, 498, 112))))
        assertEquals(1 to 1, GifFrames.size(gif(2)))
        assertEquals(1 to 1, GifFrames.size(gif(2, local = true)))
    }

    @Test fun aFirstFrameOutsideTheScreenEnlargesIt() {
        // As Android's decoder sizes it: a screen of 0x0 is common.
        assertEquals(120 to 80, GifFrames.size(sizedGif(0, 0, intArrayOf(0, 0, 120, 80))))
        assertEquals(130 to 100, GifFrames.size(sizedGif(100, 100, intArrayOf(80, 10, 50, 50))))
        // Only the first frame: later ones are cut to the screen instead.
        assertEquals(10 to 10, GifFrames.size(sizedGif(10, 10, intArrayOf(0, 0, 10, 10), intArrayOf(0, 0, 300, 300))))
    }

    @Test fun noSizeNotAGifOrCutShort() {
        assertNull(GifFrames.size("not a gif at all".toByteArray()))
        assertNull(GifFrames.size(ByteArray(0)))
        assertNull(GifFrames.size(sizedGif(0, 0)))
        assertNull(GifFrames.size(sizedGif(0, 64, intArrayOf(0, 0, 0, 0))))
        // Cut short in the first frame's header: the screen alone, if it has one.
        val cut = sizedGif(64, 32, intArrayOf(0, 0, 200, 200))
        val frameAt = cut.indexOfFirst { it == 0x2C.toByte() }
        assertEquals(64 to 32, GifFrames.size(cut.copyOf(frameAt + 6)))
        assertNull(GifFrames.size(sizedGif(0, 0, intArrayOf(0, 0, 200, 200)).copyOf(frameAt + 6)))
    }
}
