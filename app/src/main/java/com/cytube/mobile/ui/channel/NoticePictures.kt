package com.cytube.mobile.ui.channel

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The channel notice's pictures and emotes, as inline content: each at its
 * own size, as the website draws it (the size its HTML gives it, if any),
 * but never wider than the notice or taller than [MAX_NOTICE_PICTURE_HEIGHT],
 * so a notice that's a wall of them still reads as one. Each is decoded at
 * the size it's drawn, from the shared emote copies: a huge picture costs no
 * more memory than its box, and is never blown up from a smaller decode.
 */
@Composable
internal fun noticePictures(
    urls: List<String>,
    sizes: Map<String, ChatHtml.PictureSize>,
    maxWidthPx: Int
): Map<String, InlineTextContent> {
    if (urls.isEmpty()) return emptyMap()
    val density = LocalDensity.current
    // Bumped when a picture turns out another shape or size than its box
    // was made for, so the notice lays out again with the right one.
    var version by remember(urls) { mutableIntStateOf(0) }
    return remember(urls, sizes, maxWidthPx, density, version) {
        val probePx = with(density) { MAX_NOTICE_PICTURE_HEIGHT.roundToPx() }.coerceAtLeast(1)
        urls.distinct().associateWith { url ->
            val box = noticeBox(url, sizes[url], maxWidthPx, density)
            InlineTextContent(
                Placeholder(
                    width = with(density) { box.widthPx.toSp() },
                    height = with(density) { box.heightPx.toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.AboveBaseline
                )
            ) {
                // Until its size is known, decoded as big as any notice
                // picture is drawn, which tells it.
                val decodePx = if (box.known) box.heightPx.roundToInt().coerceAtLeast(1) else probePx
                Image(
                    painter = rememberSharedEmotePainter(url, decodePx) { ratio, naturalPx ->
                        if (NoticeSizes.record(url, ratio, naturalPx)) version++
                    },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** A notice picture's box, in pixels; [known]: whether it's its real size
 *  yet, not a stand-in until the picture says. */
private class NoticeBox(val widthPx: Float, val heightPx: Float, val known: Boolean)

private fun noticeBox(url: String, given: ChatHtml.PictureSize?, maxWidthPx: Int, density: Density): NoticeBox {
    val seen = NoticeSizes[url]
    val ratio = seen?.ratio ?: EmoteAspect[url]
    val w = given?.width
    val h = given?.height
    // Its shape, and its height in CSS pixels (a dp each), as the website
    // would draw it; infinite for "bigger than any notice picture".
    var known = true
    val shape: Float
    val heightCss: Float
    when {
        w != null && h != null -> { shape = w / h; heightCss = h }
        h != null -> { shape = ratio ?: 1f; heightCss = h; known = ratio != null }
        w != null -> { shape = ratio ?: 1f; heightCss = w / shape; known = ratio != null }
        seen != null -> {
            shape = seen.ratio
            heightCss = if (seen.naturalPx == NoticeSizes.BIG) Float.POSITIVE_INFINITY else seen.naturalPx.toFloat()
        }
        else -> { shape = ratio ?: 1f; heightCss = STAND_IN_HEIGHT; known = false }
    }
    val r = shape.takeIf { it.isFinite() && it > 0f }?.coerceIn(0.05f, 20f) ?: 1f
    val maxHeightPx = with(density) { MAX_NOTICE_PICTURE_HEIGHT.toPx() }
    val maxWidth = maxWidthPx.toFloat().coerceAtLeast(1f)
    var height = (heightCss * density.density).coerceAtMost(maxHeightPx)
    var width = height * r
    if (width > maxWidth) {
        width = maxWidth
        height = maxWidth / r
    }
    return NoticeBox(width.coerceAtLeast(1f), height.coerceAtLeast(1f), known)
}

/**
 * What the notice's pictures turned out to be, by address: their width over
 * height, and their own height in pixels ([BIG] when bigger than any notice
 * picture is drawn). Kept for the most recent few hundred, so opening the
 * notice again draws them at their size straight away.
 */
private object NoticeSizes {
    const val BIG = Int.MAX_VALUE

    class Seen(val ratio: Float, val naturalPx: Int)

    private val seen = object : LinkedHashMap<String, Seen>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Seen>?) = size > MAX_SEEN
    }

    @Synchronized
    operator fun get(url: String): Seen? = seen[url]

    /** Whether that changes what's known of [url]: [naturalPx] is its own
     *  height if smaller than it was decoded at, else null. */
    @Synchronized
    fun record(url: String, ratio: Float, naturalPx: Int?): Boolean {
        if (!ratio.isFinite() || ratio <= 0f) return false
        val old = seen[url]
        // Not smaller than this decode: what was known before still holds.
        val natural = naturalPx ?: old?.naturalPx ?: BIG
        if (old != null && abs(old.ratio - ratio) < ASPECT_CHANGE && old.naturalPx == natural) return false
        seen[url] = Seen(ratio, natural)
        return true
    }
}

/** The tallest a notice picture is drawn: the notice shows 220dp at a time. */
private val MAX_NOTICE_PICTURE_HEIGHT = 180.dp

/** A picture's height, in CSS pixels, until it says what it is. */
private const val STAND_IN_HEIGHT = 24f

private const val MAX_SEEN = 400
