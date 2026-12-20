package com.cytube.mobile.net

import androidx.compose.runtime.Immutable

/**
 * How chat text with a class moves, as the channel's CSS moves it on the
 * website (see TextLook.motion): a transform, still or animated, which on the
 * page moves a box (a shake, a spin, a pulse, a flip); and offsets (left,
 * top), still or animated, which move what's position: relative from where it
 * sits (a marquee's left: -25% to 115%). Read from every channel's CSS the
 * same way, not from a list of known effects, so a channel's new one moves
 * without an update to the app.
 */
@Immutable
data class TextMotion(
    /** Its transform, transform-origin and animation, as an emote's. */
    val style: EmoteStyle,
    /** Its offsets as its CSS sets them, outside its animation (right and
     *  bottom as negative left and top); null for none. */
    val left: CssValue? = null,
    val top: CssValue? = null,
    /** Its display and position as its CSS sets them; null when unset. */
    val display: String? = null,
    val position: String? = null,
    /** Whether its transform moves it, and whether its offsets do, where
     *  it's drawn (see [applying]). */
    val turns: Boolean = true,
    val shifts: Boolean = true
) {
    private val animatesTransform: Boolean get() = style.animation?.keyframes?.any { it.transform != null } == true
    private val animatesOffsets: Boolean get() = style.animation?.keyframes?.any { it.left != null || it.top != null } == true

    /**
     * What of it moves an element the page shows as [display] ("inline",
     * "inline-block", "block") and places as [position], as on the website: a
     * transform moves a box, never text that's part of a line, and offsets
     * move only what's position: relative. Null when none of it does.
     */
    fun applying(display: String, position: String?): TextMotion? {
        val turns = display !in NOT_BOXES && (style.transform.isNotEmpty() || animatesTransform)
        val shifts = position == "relative" && (left != null || top != null || animatesOffsets)
        return if (turns || shifts) copy(turns = turns, shifts = shifts) else null
    }

    /** Whether it changes over time (else it's drawn once, as it stays). */
    val animated: Boolean get() = style.animation != null

    private val leftPoints by lazy { style.animation?.points({ it.left }, left ?: ZERO).orEmpty() }
    private val topPoints by lazy { style.animation?.points({ it.top }, top ?: ZERO).orEmpty() }

    /**
     * Where it is [elapsedMs] after it appeared, for a box of [width] x
     * [height] px, where one of the channel's CSS px is [pxScale] px on screen
     * and its offsets' percentages are of [containerWidth] px (the width of
     * the chat, as the message's on the page). Kept from flying off much past
     * the chat, or growing over it.
     */
    fun frameAt(elapsedMs: Long, width: Float, height: Float, pxScale: Float, containerWidth: Float): EmoteFrame {
        val f = if (turns) style.frameAt(elapsedMs, width, height, pxScale) else STILL
        var dx = f.translationX
        var dy = f.translationY
        if (shifts) {
            fun px(v: CssValue, across: Boolean): Float = when (v.unit) {
                // Of the chat's width across; down, of a height the page
                // doesn't set, which counts as none.
                "%" -> if (across) v.number / 100f * containerWidth else 0f
                "em", "rem" -> v.number * EM_PX * pxScale
                else -> v.number * pxScale
            }
            var x = left?.let { px(it, true) } ?: 0f
            var y = top?.let { px(it, false) } ?: 0f
            val anim = style.animation
            val progress = anim?.progressAt(elapsedMs)
            if (anim != null && progress != null) {
                if (leftPoints.isNotEmpty()) anim.valueAt(progress, leftPoints.map { (o, v) -> o to px(v, true) }, ::lerp)?.let { x = it }
                if (topPoints.isNotEmpty()) anim.valueAt(progress, topPoints.map { (o, v) -> o to px(v, false) }, ::lerp)?.let { y = it }
            }
            dx += x
            dy += y
        }
        val reach = MAX_REACH * containerWidth.coerceAtLeast(width)
        return EmoteFrame(
            translationX = dx.finiteOr(0f).coerceIn(-reach, reach),
            translationY = dy.finiteOr(0f).coerceIn(-reach, reach),
            scaleX = f.scaleX.finiteOr(1f).coerceIn(-MAX_SCALE, MAX_SCALE),
            scaleY = f.scaleY.finiteOr(1f).coerceIn(-MAX_SCALE, MAX_SCALE),
            rotationZ = f.rotationZ.finiteOr(0f),
            rotationX = f.rotationX.finiteOr(0f),
            rotationY = f.rotationY.finiteOr(0f),
            alpha = f.alpha.finiteOr(1f).coerceIn(0f, 1f)
        )
    }

    private companion object {
        /** Shown this way, an element's transform doesn't move it. */
        val NOT_BOXES = setOf("inline", "contents", "none")
        val ZERO = CssValue(0f, "px")
        val STILL = EmoteFrame()
        /** An em, in CSS px. */
        const val EM_PX = 16f
        /** At most this many of the chat's widths from its place. */
        const val MAX_REACH = 1.5f
        /** At most this many times its size. */
        const val MAX_SCALE = 3f

        fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback
    }
}
