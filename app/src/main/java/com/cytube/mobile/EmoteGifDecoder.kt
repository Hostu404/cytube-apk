package com.cytube.mobile

import android.graphics.drawable.Animatable
import android.os.Build
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.DecodeUtils
import coil.decode.Decoder
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.ImageSource
import coil.decode.isGif
import coil.fetch.SourceResult
import coil.request.Options
import kotlinx.coroutines.CancellationException
import okio.BufferedSource
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * GIF emotes. From Android 9, Android's own decoder (ImageDecoder) animates
 * them, decoding each frame off the main thread. The old Movie decoder
 * (GifDecoder) draws every frame in software on the main thread, which adds up
 * on a busy, emote-heavy channel, so it's kept only for:
 *  - Android 8, which has no ImageDecoder;
 *  - the GIFs ImageDecoder shows still though they have more than one frame:
 *    some emote packs' odd frame metadata makes it quietly give the first
 *    frame alone, so a still result is checked against the GIF's own frame
 *    count (see GifFrames).
 *
 * [measureOnly]: for the emote prefetch, a GIF that moves is only measured
 * (see MeasureMovingEmotes).
 */
internal class EmoteGifDecoder(
    private val source: ImageSource,
    private val options: Options,
    private val measureOnly: Boolean = false
) : Decoder {

    override suspend fun decode(): DecodeResult {
        if (measureOnly || Build.VERSION.SDK_INT >= 28) fromFile()?.let { return it }
        return fromCopy()
    }

    /**
     * Straight from the GIF's file (Coil's disk cache, where nearly every
     * emote comes from), with no copy of it made first. Its blocks are read
     * as they stream past for its frames, size and timings. Android's
     * decoder (ImageDecoder) then reads the file itself, where before the GIF
     * was copied two or three times on its way there (and on Android 9 and
     * 10 written out again to a file of its own). Null for what only
     * [fromCopy] does: a GIF not in a file, too big, with a timing to fix,
     * or one ImageDecoder shows still though it moves.
     */
    private suspend fun fromFile(): DecodeResult? {
        val path = source.fileOrNull() ?: return null
        val fileSystem = source.fileSystem
        val length = fileSystem.metadataOrNull(path)?.size ?: return null
        if (length > GifBytes.MAX_BYTES) return null
        val scan = try {
            fileSystem.source(path).buffer().use { GifScan.read(it) }
        } catch (_: IOException) {
            null
        } ?: return null
        if (measureOnly) {
            if (scan.frames < 2 || scan.width <= 0 || scan.height <= 0) return null
            return DecodeResult(SizeOnlyDrawable(scan.width, scan.height), isSampled = false)
        }
        if (scan.needsDelayFix || Build.VERSION.SDK_INT < 28) return null
        val decoded = try {
            // A source of its own on the same file, so the cache entry stays
            // open for [fromCopy] should it be needed after all.
            ImageDecoderDecoder(ImageSource(path, fileSystem), options, enforceMinimumFrameDelay = false).decode()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        return decoded.takeIf { it.drawable is Animatable || scan.frames < 2 }
    }

    /** From one copy of the GIF read whole, its too-short frame timings fixed
     *  in that copy (see GifFrames.fixFrameDelays). */
    private suspend fun fromCopy(): DecodeResult {
        val bytes = source.use { GifBytes.read(it.source()) }
        if (measureOnly) measure(bytes)?.let { return DecodeResult(it, isSampled = false) }
        GifFrames.fixFrameDelays(bytes)
        // Read from [bytes] as each decoder goes, not from a whole copy made
        // up front: a decoder that needs one (ImageDecoder, on Android 11+)
        // makes its own.
        fun copy() = ImageSource(ByteArrayInputStream(bytes).source().buffer(), options.context)
        if (Build.VERSION.SDK_INT >= 28) {
            val decoded = try {
                ImageDecoderDecoder(copy(), options, enforceMinimumFrameDelay = false).decode()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (decoded != null && (decoded.drawable is Animatable || GifFrames.count(bytes, atMost = 2) < 2)) return decoded
        }
        return GifDecoder(copy(), options).decode()
    }

    class Factory : Decoder.Factory {
        override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader): Decoder? =
            if (DecodeUtils.isGif(result.source.source())) EmoteGifDecoder(result.source, options) else null
    }

    companion object {
        /** [gif]'s size alone if it moves (two frames or more); null if it's
         *  still, or says no size. */
        fun measure(gif: ByteArray): SizeOnlyDrawable? {
            if (GifFrames.count(gif, atMost = 2) < 2) return null
            val (width, height) = GifFrames.size(gif) ?: return null
            return SizeOnlyDrawable(width, height)
        }
    }
}

/** A GIF read whole, as EmoteGifDecoder decodes it. */
internal object GifBytes {
    /** The biggest GIF decoded. It's held whole while it's decoded, and
     *  ImageDecoder takes a copy of its own, so one much bigger (an emote or
     *  poll picture pointing at a huge file) could run the app out of memory.
     *  Past this it fails to load like any broken image. */
    const val MAX_BYTES = 32L * 1024 * 1024

    /** All of [source], or an IOException, having read no more than about
     *  [max] bytes, if it's longer than that. */
    fun read(source: BufferedSource, max: Long = MAX_BYTES): ByteArray {
        if (source.request(max + 1)) throw IOException("GIF over $max bytes")
        return source.readByteArray()
    }
}

/**
 * What a GIF's blocks say, read as it streams past without keeping it: its
 * frames, its size as Android sizes it (see GifFrames.size), and whether a
 * frame's timing needs fixing (see GifFrames.fixFrameDelays).
 */
internal class GifScan(val frames: Int, val width: Int, val height: Int, val needsDelayFix: Boolean) {
    companion object {
        /** [gif]'s blocks; as many as could be read if it's cut short. Null
         *  if it isn't a GIF. */
        fun read(gif: BufferedSource): GifScan? {
            if (!gif.request(13) || gif.buffer[0] != 'G'.code.toByte() || gif.buffer[1] != 'I'.code.toByte() ||
                gif.buffer[2] != 'F'.code.toByte()
            ) return null
            gif.skip(6)
            var width = gif.readShortLe().toInt() and 0xFFFF
            var height = gif.readShortLe().toInt() and 0xFFFF
            val packed = gif.readByte()
            gif.skip(2)
            var frames = 0
            var needsDelayFix = false
            if (skip(gif, GifFrames.colourTableSize(packed).toLong())) {
                blocks@ while (gif.request(1)) {
                    when (gif.readByte().toInt() and 0xFF) {
                        0x21 -> {                                               // an extension
                            if (!gif.request(1)) break@blocks
                            val label = gif.readByte().toInt() and 0xFF
                            // A frame's timing: its block's size (4), packed byte, then the delay.
                            if (label == 0xF9 && gif.request(4) && gif.buffer[0] == 4.toByte()) {
                                val delay = (gif.buffer[2].toInt() and 0xFF) or ((gif.buffer[3].toInt() and 0xFF) shl 8)
                                if (delay < GifFrames.MINIMUM_FRAME_DELAY) needsDelayFix = true
                            }
                            if (!skipSubBlocks(gif)) break@blocks
                        }
                        0x2C -> {                                               // a frame
                            if (!gif.request(9)) break@blocks
                            val left = gif.readShortLe().toInt() and 0xFFFF
                            val top = gif.readShortLe().toInt() and 0xFFFF
                            val frameWidth = gif.readShortLe().toInt() and 0xFFFF
                            val frameHeight = gif.readShortLe().toInt() and 0xFFFF
                            val framePacked = gif.readByte()
                            if (frames == 0) {
                                width = maxOf(width, left + frameWidth)
                                height = maxOf(height, top + frameHeight)
                            }
                            frames++
                            // Its colours, the LZW code size, then its picture.
                            if (!skip(gif, GifFrames.colourTableSize(framePacked) + 1L) || !skipSubBlocks(gif)) break@blocks
                        }
                        else -> break@blocks                                    // the end
                    }
                }
            }
            return GifScan(frames, width, height, needsDelayFix)
        }

        private fun skip(gif: BufferedSource, count: Long): Boolean {
            if (!gif.request(count)) return false
            gif.skip(count)
            return true
        }

        /** Past the data sub-blocks: each a length byte and that many
         *  bytes, up to a zero length. False if they run off the end. */
        private fun skipSubBlocks(gif: BufferedSource): Boolean {
            while (gif.request(1)) {
                val n = gif.readByte().toLong() and 0xFF
                if (n == 0L) return true
                if (!skip(gif, n)) return false
            }
            return false
        }
    }
}

/** A GIF's frames counted, and its size, from its blocks, without decoding it. */
internal object GifFrames {
    /** Frame timings, in hundredths of a second: one under the minimum is
     *  shown at the default, as browsers (and Coil) do, not as fast as
     *  possible. */
    const val MINIMUM_FRAME_DELAY = 2
    const val DEFAULT_FRAME_DELAY = 10

    /**
     * Sets each of [gif]'s frame timings under [MINIMUM_FRAME_DELAY] to
     * [DEFAULT_FRAME_DELAY], in place. Coil's own GIF decoder does the same
     * in a fresh copy, looking for the bytes a timing starts with anywhere in
     * the file; this follows the blocks, so it never mistakes picture data
     * for a timing, and it doesn't miss the first frame's. Whether any changed.
     */
    fun fixFrameDelays(gif: ByteArray): Boolean {
        if (!isGif(gif)) return false
        var i = 13 + colourTableSize(gif[10])
        var changed = false
        while (i < gif.size) {
            when (gif[i].toInt() and 0xFF) {
                0x21 -> {                                                       // an extension
                    if (i + 7 < gif.size && (gif[i + 1].toInt() and 0xFF) == 0xF9 && gif[i + 2].toInt() == 4) {
                        val delay = (gif[i + 4].toInt() and 0xFF) or ((gif[i + 5].toInt() and 0xFF) shl 8)
                        if (delay < MINIMUM_FRAME_DELAY) {
                            gif[i + 4] = DEFAULT_FRAME_DELAY.toByte()
                            gif[i + 5] = 0
                            changed = true
                        }
                    }
                    i = skipSubBlocks(gif, i + 2) ?: return changed
                }
                0x2C -> {                                                       // a frame
                    if (i + 10 > gif.size) return changed
                    i = skipSubBlocks(gif, i + 10 + colourTableSize(gif[i + 9]) + 1) ?: return changed
                }
                else -> return changed                                          // the end
            }
        }
        return changed
    }

    /** How many frames [gif] has, counting no further than [atMost]; 0 if
     *  it isn't a GIF, and as many as could be read if it's cut short. */
    fun count(gif: ByteArray, atMost: Int = Int.MAX_VALUE): Int {
        if (!isGif(gif)) return 0
        var i = 13 + colourTableSize(gif[10])
        var frames = 0
        while (i < gif.size) {
            when (gif[i].toInt() and 0xFF) {
                0x21 -> i = skipSubBlocks(gif, i + 2) ?: return frames                    // an extension
                0x2C -> {                                                                 // a frame
                    if (++frames >= atMost || i + 10 > gif.size) return frames
                    i = skipSubBlocks(gif, i + 10 + colourTableSize(gif[i + 9]) + 1) ?: return frames
                }
                else -> return frames                                                     // the end
            }
        }
        return frames
    }

    /**
     * [gif]'s width and height as Android's own decoder (ImageDecoder) sizes
     * it: its logical screen, made big enough for its first frame, as Skia's
     * GIF reader does for files that get the screen wrong (often 0x0). Null
     * if it isn't a GIF, or that comes to no size.
     */
    fun size(gif: ByteArray): Pair<Int, Int>? {
        if (!isGif(gif)) return null
        var width = u16(gif, 6)
        var height = u16(gif, 8)
        val frame = firstFrame(gif)
        if (frame != null && frame + 10 <= gif.size) {
            width = maxOf(width, u16(gif, frame + 1) + u16(gif, frame + 5))
            height = maxOf(height, u16(gif, frame + 3) + u16(gif, frame + 7))
        }
        return if (width > 0 && height > 0) width to height else null
    }

    private fun isGif(gif: ByteArray): Boolean =
        gif.size >= 13 && gif[0] == 'G'.code.toByte() && gif[1] == 'I'.code.toByte() && gif[2] == 'F'.code.toByte()

    /** Where [gif]'s first frame (its image descriptor) starts, past any
     *  extensions before it; null if there's none. */
    private fun firstFrame(gif: ByteArray): Int? {
        var i = 13 + colourTableSize(gif[10])
        while (i < gif.size) {
            when (gif[i].toInt() and 0xFF) {
                0x21 -> i = skipSubBlocks(gif, i + 2) ?: return null                      // an extension
                0x2C -> return i                                                          // a frame
                else -> return null                                                       // the end
            }
        }
        return null
    }

    /** The little-endian 16-bit number at [at]. */
    private fun u16(b: ByteArray, at: Int): Int = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)

    /** The colour table a block's packed byte says follows it, in bytes. */
    fun colourTableSize(packed: Byte): Int {
        val p = packed.toInt() and 0xFF
        return if (p and 0x80 != 0) 3 * (1 shl ((p and 0x07) + 1)) else 0
    }

    /** Past the data sub-blocks from [from]: each a length byte and that
     *  many bytes, up to a zero length. Null if they run off the end. */
    private fun skipSubBlocks(b: ByteArray, from: Int): Int? {
        var i = from
        while (i < b.size) {
            val n = b[i].toInt() and 0xFF
            i += 1 + n
            if (n == 0) return i
        }
        return null
    }
}
