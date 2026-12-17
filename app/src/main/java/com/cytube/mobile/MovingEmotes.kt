package com.cytube.mobile

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.DecodeUtils
import coil.decode.Decoder
import coil.decode.ImageSource
import coil.decode.isGif
import coil.fetch.SourceResult
import coil.request.Options
import okio.BufferedSource
import okio.ByteString.Companion.encodeUtf8

/**
 * The decoders for EmoteImages.prefetch, which loads a message's emotes
 * ahead of its chat row. Coil keeps only still images in its memory cache,
 * so an emote that moves, decoded ahead, was thrown away, and the row
 * (waiting for that load: see OneFetchPerImage) then decoded it all over
 * again. So ahead of time one that moves is only downloaded and measured;
 * the row's width comes from its shape (see EmoteAspect). That's:
 *  - a GIF of two frames or more (see EmoteGifDecoder);
 *  - from Android 9, an animated WebP of two frames or more (see
 *    WebPFrames). Android 8 shows only its first frame, a still image Coil
 *    does keep, so there it's decoded ahead as before.
 * Anything else, a still image, is decoded as usual and kept in memory for
 * the row. [sdk]: the Android version, for tests.
 */
internal class MeasureMovingEmotes(private val sdk: Int = Build.VERSION.SDK_INT) : Decoder.Factory {

    override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader): Decoder? =
        decoder(result.source, options)

    /** The decoder for [source]; null leaves it to the usual ones. */
    fun decoder(source: ImageSource, options: Options): Decoder? {
        if (DecodeUtils.isGif(source.source())) return EmoteGifDecoder(source, options, measureOnly = true)
        if (sdk < 28) return null
        // Looked at without being read, so when it doesn't move the usual
        // decoders still read it from the start.
        val (width, height) = WebPFrames.movingSize(source.source().peek()) ?: return null
        return Decoder { DecodeResult(SizeOnlyDrawable(width, height), isSampled = false) }
    }
}

/**
 * A size and nothing to draw: what the prefetch gets for an emote that
 * moves (see MeasureMovingEmotes). Not a BitmapDrawable, so Coil never keeps
 * it in its memory cache, where a chat row could be handed it in place of
 * the emote.
 */
internal class SizeOnlyDrawable(private val width: Int, private val height: Int) : Drawable() {
    override fun getIntrinsicWidth(): Int = width
    override fun getIntrinsicHeight(): Int = height
    override fun draw(canvas: Canvas) = Unit
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

/** An animated WebP's frames counted, and its size, from its chunks,
 *  without decoding it. */
internal object WebPFrames {
    private val RIFF = "RIFF".encodeUtf8()
    private val WEBP = "WEBP".encodeUtf8()
    private val VP8X = "VP8X".encodeUtf8()
    private val ANMF = "ANMF".encodeUtf8()

    /** The VP8X chunk's flag for an animation, in the byte after its size.
     *  (Coil's own isAnimatedWebP reads that size in place of the flags, so
     *  it says yes to any WebP with a VP8X chunk, still ones included.) */
    private const val ANIMATION = 0x02

    /**
     * [webp]'s canvas width and height, which is how Android's decoder sizes
     * it, if it's an animated WebP of two frames or more: one Android
     * animates (a single frame it gives as a still image). Null for anything
     * else. Reads [webp] only as far as its second frame.
     */
    fun movingSize(webp: BufferedSource): Pair<Int, Int>? {
        // The file's header (12 bytes), the VP8X chunk's (8), then its
        // flags, 3 bytes kept for later, and the canvas width and height
        // less one, 24 bits each.
        if (!webp.request(30) || !webp.rangeEquals(0, RIFF) || !webp.rangeEquals(8, WEBP) ||
            !webp.rangeEquals(12, VP8X) || webp.buffer[20].toInt() and ANIMATION == 0
        ) return null
        val width = u24(webp, 24) + 1
        val height = u24(webp, 27) + 1
        webp.skip(12)
        // Each chunk: its name, its size, then that many bytes, and one more
        // when that's odd. A frame is an ANMF chunk.
        var frames = 0
        while (webp.request(8)) {
            if (webp.rangeEquals(0, ANMF) && ++frames == 2) return width to height
            webp.skip(4)
            val size = webp.readIntLe().toLong() and 0xFFFF_FFFFL
            val padded = size + (size and 1)
            if (!webp.request(padded)) return null
            webp.skip(padded)
        }
        return null
    }

    /** The little-endian 24-bit number at [at] in what [source] has read. */
    private fun u24(source: BufferedSource, at: Long): Int =
        (source.buffer[at].toInt() and 0xFF) or
            ((source.buffer[at + 1].toInt() and 0xFF) shl 8) or
            ((source.buffer[at + 2].toInt() and 0xFF) shl 16)
}
