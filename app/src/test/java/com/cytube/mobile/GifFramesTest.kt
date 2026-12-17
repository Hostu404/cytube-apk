package com.cytube.mobile

import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /** A 1x1 GIF with a frame for each of [delays] (hundredths of a second),
     *  each timing right after the colour table or the frame before; its
     *  pictures are [picture]. */
    private fun timedGif(vararg delays: Int, picture: ByteArray = byteArrayOf(2, 2, 0x4C, 0x01, 0)): ByteArray {
        val b = ByteArrayOutputStream()
        b.write("GIF89a".toByteArray())
        b.write(byteArrayOf(1, 0, 1, 0, 0x80.toByte(), 0, 0))
        b.write(byteArrayOf(0, 0, 0, -1, -1, -1))                               // its last colour isn't 0
        for (delay in delays) {
            b.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0, delay.toByte(), (delay shr 8).toByte(), 0, 0))
            b.write(byteArrayOf(0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0))
            b.write(picture)
        }
        b.write(0x3B)
        return b.toByteArray()
    }

    private fun scan(gif: ByteArray) = GifScan.read(Buffer().write(gif))

    /** The frame timings in [gif], as [timedGif] lays them out. */
    private fun delays(gif: ByteArray, frames: Int, pictureSize: Int = 5): List<Int> =
        (0 until frames).map { n -> 19 + n * (8 + 10 + pictureSize) + 4 }.map { i ->
            (gif[i].toInt() and 0xFF) or ((gif[i + 1].toInt() and 0xFF) shl 8)
        }

    @Test fun aScanAgreesWithTheCountAndSize() {
        for (gif in listOf(gif(1), gif(3), gif(4, local = true), sizedGif(100, 100, intArrayOf(80, 10, 50, 50)), sizedGif(0, 0, intArrayOf(0, 0, 120, 80)))) {
            val scan = scan(gif)!!
            assertEquals(GifFrames.count(gif), scan.frames)
            assertEquals(GifFrames.size(gif), scan.width to scan.height)
        }
        assertNull(scan("not a gif at all, but long".toByteArray()))
        // Cut short: what could be read, and no error.
        assertTrue(scan(gif(3).copyOf(40))!!.frames <= 1)
    }

    @Test fun aScanSeesATimingThatNeedsFixing() {
        assertFalse(scan(timedGif(10, 10))!!.needsDelayFix)
        assertFalse(scan(timedGif(2, 500))!!.needsDelayFix)
        assertTrue(scan(timedGif(10, 0))!!.needsDelayFix)
        assertTrue(scan(timedGif(1))!!.needsDelayFix)
    }

    @Test fun tooShortTimingsAreFixedInPlace() {
        val gif = timedGif(0, 1, 2, 10)
        assertTrue(GifFrames.fixFrameDelays(gif))
        assertEquals(listOf(10, 10, 2, 10), delays(gif, 4))
        assertFalse(scan(gif)!!.needsDelayFix)
        assertFalse("nothing left to fix", GifFrames.fixFrameDelays(gif))
    }

    @Test fun theFirstFramesTimingIsFixedToo() {
        // Straight after a colour table whose last byte isn't 0, where Coil's
        // search for a timing's opening bytes (00 21 F9 04) misses it.
        val gif = timedGif(0, 0)
        GifFrames.fixFrameDelays(gif)
        assertEquals(listOf(10, 10), delays(gif, 2))
    }

    @Test fun pictureDataThatLooksLikeATimingIsLeftAlone() {
        // A frame's picture data holding the bytes a timing starts with.
        val picture = byteArrayOf(2, 8, 0x00, 0x21, 0xF9.toByte(), 0x04, 0x00, 0x00, 0x00, 0x00, 0)
        val gif = timedGif(10, picture = picture)
        val before = gif.copyOf()
        assertFalse(GifFrames.fixFrameDelays(gif))
        assertArrayEquals(before, gif)
        assertFalse(scan(gif)!!.needsDelayFix)
    }

    @Test fun fixingNothingOrSomethingCutShortIsSafe() {
        assertFalse(GifFrames.fixFrameDelays("not a gif at all".toByteArray()))
        assertFalse(GifFrames.fixFrameDelays(ByteArray(0)))
        val cut = timedGif(10, 0).copyOf(30)
        GifFrames.fixFrameDelays(cut)
    }
}
