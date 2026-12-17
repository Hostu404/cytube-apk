package com.cytube.mobile

import android.content.ContextWrapper
import coil.decode.ImageSource
import coil.request.Options
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.ByteString.Companion.decodeHex
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

/** The emote prefetch's decoders (MeasureMovingEmotes) and WebPFrames. */
class MovingEmotesTest {

    @get:Rule val temp = TemporaryFolder()

    /** Made by libwebp's img2webp: two 3x2 frames, lossless, see-through. */
    private val twoFrames = ("524946468800000057454250565038580a00000012000000020000010000414e494d06000000ffffff" +
        "ff0000414e4d4628000000000000000000010000010000640000025650384c100000002f01400000071045ae56ff0311d1" +
        "ff00414e4d462c000000000000000000020000010000640000025650384c130000002f024000100f3028833c5af31ff0a8" +
        "4144ff0300").decodeHex().toByteArray()

    /** The same kind of file with a single 39x29 frame on a 44x32 canvas.
     *  libwebp's webpmux makes one frame a still image, so this one was cut
     *  from a file of three. */
    private val oneFrame = ("524946467a00000057454250565038580a000000120000002b00001f0000414e494d0600000000000000" +
        "0000414e4d464e0000000000000000002700001d0000640000005650384c350000002f274007100f10833c5af31f38d4" +
        "44b61abd8e124948c32a121090a3ba130111fd9f8010201528366a0ef47ea639506c940a84f04f00").decodeHex().toByteArray()

    private fun u32(n: Long) = byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())

    /** A WebP of [chunks] (name, then its size), each one zeros, padded to
     *  an even length as the format has it. */
    private fun webp(vararg chunks: Pair<String, ByteArray>): ByteArray {
        val body = ByteArrayOutputStream()
        for ((name, data) in chunks) {
            body.write(name.toByteArray())
            body.write(u32(data.size.toLong()))
            body.write(data)
            if (data.size % 2 == 1) body.write(0)
        }
        val b = body.toByteArray()
        return "RIFF".toByteArray() + u32(4L + b.size) + "WEBP".toByteArray() + b
    }

    /** The VP8X chunk: [flags], and a [width]x[height] canvas. */
    private fun vp8x(flags: Int, width: Int, height: Int): Pair<String, ByteArray> {
        val w = width - 1
        val h = height - 1
        return "VP8X" to byteArrayOf(
            flags.toByte(), 0, 0, 0,
            w.toByte(), (w shr 8).toByte(), (w shr 16).toByte(),
            h.toByte(), (h shr 8).toByte(), (h shr 16).toByte()
        )
    }

    private fun chunk(name: String, size: Int) = name to ByteArray(size)

    /** VP8X flags: an animation, see-through. */
    private val moving = 0x12

    /** See-through, not an animation. */
    private val still = 0x10

    private fun measure(bytes: ByteArray) = WebPFrames.movingSize(Buffer().write(bytes))

    @Test fun anAnimatedWebPOfTwoFramesOrMoreIsMeasured() {
        assertEquals(3 to 2, measure(twoFrames))
        assertEquals(
            498 to 112,
            measure(webp(vp8x(moving, 498, 112), chunk("ANIM", 6), chunk("ANMF", 40), chunk("ANMF", 40), chunk("ANMF", 40)))
        )
        // Canvas sides are 24 bits, less one.
        assertEquals(
            16_777_216 to 1,
            measure(webp(vp8x(moving, 16_777_216, 1), chunk("ANIM", 6), chunk("ANMF", 20), chunk("ANMF", 20)))
        )
    }

    @Test fun oneThatAndroidShowsStillIsLeftAlone() {
        // A single frame, or frames without the animation flag, Android gives
        // as a still image, which Coil keeps in memory: worth decoding ahead.
        assertNull(measure(oneFrame))
        assertNull(measure(webp(vp8x(still, 64, 48), chunk("ALPH", 30), chunk("VP8 ", 100))))
        assertNull(measure(webp(vp8x(still, 64, 48), chunk("ANIM", 6), chunk("ANMF", 40), chunk("ANMF", 40))))
        // A simple WebP (no VP8X), something else, nothing.
        assertNull(measure(webp(chunk("VP8L", 40))))
        assertNull(measure(webp(chunk("VP8 ", 40))))
        assertNull(measure("GIF89a and then quite a lot more than that".toByteArray()))
        assertNull(measure(ByteArray(0)))
    }

    @Test fun oddSizedChunksArePaddedToEven() {
        assertEquals(
            44 to 32,
            measure(webp(vp8x(moving, 44, 32), chunk("ICCP", 131), chunk("ANIM", 6), chunk("ANMF", 41), chunk("ANMF", 41)))
        )
    }

    @Test fun readsNoFurtherThanTheSecondFrame() {
        val three = webp(vp8x(moving, 10, 10), chunk("ANIM", 6), chunk("ANMF", 40), chunk("ANMF", 40), chunk("ANMF", 40))
        val secondFrame = 12 + (8 + 10) + (8 + 6) + (8 + 40)
        // Its name and size are enough; what follows needn't have arrived.
        assertEquals(10 to 10, measure(three.copyOf(secondFrame + 8)))
        assertNull(measure(three.copyOf(secondFrame + 7)))
        assertNull(measure(three.copyOf(secondFrame - 1)))
        // A chunk claiming more than there is: cut short, not an error.
        val huge = webp(vp8x(moving, 10, 10), chunk("ANIM", 6), chunk("ANMF", 40)) + "ANMF".toByteArray() + u32(0xFFFF_FFF0L)
        assertEquals(10 to 10, measure(huge))
        val hugeFirst = webp(vp8x(moving, 10, 10), chunk("ANIM", 6)) + "ANMF".toByteArray() + u32(0xFFFF_FFF0L) + ByteArray(64)
        assertNull(measure(hugeFirst))
    }

    private val options = Options(ContextWrapper(null))

    private fun source(bytes: ByteArray) = ImageSource(Buffer().write(bytes), temp.root)

    @Test fun thePrefetchMeasuresAnAnimatedWebPFromAndroid9() = runBlocking {
        val result = MeasureMovingEmotes(sdk = 28).decoder(source(twoFrames), options)!!.decode()!!
        assertTrue(result.drawable is SizeOnlyDrawable)
        assertEquals(3, result.drawable.intrinsicWidth)
        assertEquals(2, result.drawable.intrinsicHeight)
    }

    @Test fun onAndroid8ItDecodesThemAheadAsBefore() {
        // Android 8 doesn't animate WebP: it shows the first frame, a still
        // image Coil keeps in memory for the row.
        assertNull(MeasureMovingEmotes(sdk = 27).decoder(source(twoFrames), options))
    }

    @Test fun whatItLeavesToTheUsualDecodersIsStillAllThere() {
        for (bytes in listOf(oneFrame, webp(chunk("VP8L", 40)), twoFrames)) {
            val image = source(bytes)
            assertNull(MeasureMovingEmotes(sdk = 27.takeIf { bytes === twoFrames } ?: 34).decoder(image, options))
            assertArrayEquals(bytes, image.source().readByteArray())
        }
    }

    @Test fun aGifThatMovesIsMeasuredToo() = runBlocking {
        val gif = ByteArrayOutputStream().apply {
            write("GIF89a".toByteArray())
            write(byteArrayOf(7, 0, 5, 0, 0x80.toByte(), 0, 0, 0, 0, 0, -1, -1, -1))
            repeat(2) {
                write(byteArrayOf(0x21, 0xF9.toByte(), 4, 0, 10, 0, 0, 0))
                write(byteArrayOf(0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0))
                write(byteArrayOf(2, 2, 0x4C, 0x01, 0))
            }
            write(0x3B)
        }.toByteArray()
        val decoder = MeasureMovingEmotes(sdk = 34).decoder(source(gif), options)
        assertTrue(decoder is EmoteGifDecoder)
        val result = decoder!!.decode()!!
        assertTrue(result.drawable is SizeOnlyDrawable)
        assertEquals(7, result.drawable.intrinsicWidth)
        assertEquals(5, result.drawable.intrinsicHeight)
    }
}
