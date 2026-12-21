package com.cytube.mobile.ui.channel

import android.graphics.Paint
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withRotation
import com.cytube.mobile.net.Snowfall
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

/** Snow moves about 30 times a second: smooth enough for something this
 *  slow, at half the cost of every frame. */
private const val SNOW_FRAME_MS = 33L

/**
 * Snow falling behind the chat, as the channel's notice and CSS make it fall
 * over its page (see Snowfall): its own flakes, falling, swaying and
 * tilting as its CSS says, on average. Gentler than the page's, as it falls
 * in the chat alone, not across a whole desktop screen: as many flakes as
 * suit the space (see SnowLook.count), small and soft, with a little depth
 * (nearer flakes a bit bigger, brighter and quicker), and a sway in
 * proportion to a narrow screen. And natural, with no pattern to it: each
 * flake falls from a new place every time, at its own speed, with a flutter,
 * swaying to its own beat with a slower wander on top, so no two move in
 * step and nothing repeats. Kept light: drawn plainly (no glow or blur) about 30 times a second
 * by one canvas that only redraws (nothing around it is composed again); not
 * in battery saver; and nothing at all while it isn't on screen.
 */
@Composable
internal fun SnowLayer(state: SnowState, modifier: Modifier = Modifier, from: Dp = 0.dp, until: Dp = Dp.Infinity) {
    val snow = state.snow
    val density = LocalDensity.current.density
    // As many as suit the space it falls in, once that's known. Each layer
    // of the same snow works out the same flakes (see Flake), so its parts
    // line up.
    val count = SnowLook.count(snow.flakes.size, state.area.width / density, state.area.height / density)
    val flakes = remember(snow, count) { List(count) { Flake(it, count, snow) } }
    val paint = remember(snow) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = snow.floater.color ?: 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
        }
    }
    val opaque = remember(snow) { (snow.floater.color ?: 0xFFFFFFFF.toInt()) ushr 24 }
    val floater = snow.floater
    Canvas(modifier.onSizeChanged { state.area = it }) {
        val t = state.elapsed
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val sway = floater.swayPx * density * SnowLook.swayFactor(w / density)
        // Only its part of the space ([from] to [until] down it), where
        // another layer of the same snow draws the rest.
        val top = from.toPx().coerceIn(0f, h)
        val bottom = if (until == Dp.Infinity) h else until.toPx().coerceIn(top, h)
        if (bottom <= top) return@Canvas
        clipRect(top = top, bottom = bottom) { drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            for (f in flakes) {
                // From just above the top to just below the bottom, a little
                // unevenly; each fall (each cycle) its own.
                val total = t + f.fallOffsetMs
                val cycle = total / f.fallMs
                val fall = (total % f.fallMs).toFloat() / f.fallMs
                val flutter = SnowLook.FLUTTER_DP * density * sin(2.0 * PI * (t.toDouble() / f.flutterMs + f.flutterPhase)).toFloat()
                val y = -0.08f * h + fall * 1.16f * h + flutter
                // From a new place across each time, drifting a little.
                var x = SnowLook.across(f.index, cycle) * w +
                    (SnowLook.random(f.index, cycle, SnowLook.DRIFT) - 0.5f) * 2f * SnowLook.DRIFT_DP * density * fall
                var tilt = 0f
                if (f.swayMs > 0L) {
                    // Out to the side and back, as the CSS's ease-in-out sway
                    // does, tilting one way and then the other, with a slower
                    // wander on top so the path never repeats.
                    val phase = ((t + f.swayOffsetMs) % f.swayMs).toFloat() / f.swayMs
                    val c = cos(2.0 * PI * phase).toFloat()
                    val amp = sway * SnowLook.swayAmount(SnowLook.random(f.index, cycle, SnowLook.AMOUNT))
                    val wander = SnowLook.WANDER * amp * sin(2.0 * PI * (t.toDouble() / f.wanderMs + f.wanderPhase)).toFloat()
                    x += SnowLook.BEAT * amp * ((1f - c) / 2f - 0.5f) + wander
                    tilt = floater.tiltDeg * SnowLook.tiltAmount(SnowLook.random(f.index, cycle, SnowLook.TILT)) * c
                }
                paint.textSize = f.sizeDp * density
                paint.alpha = (opaque * f.alpha).roundToInt()
                if (tilt != 0f) {
                    nc.withRotation(tilt, x, y) { drawText(f.glyph, x, y, paint) }
                } else {
                    nc.drawText(f.glyph, x, y, paint)
                }
            }
        } }
    }
}

/**
 * One snowfall over the chat: its clock, and the space it falls in, shared by
 * every SnowLayer that draws a part of it (under the messages, and over the
 * list's top fade, which would hide it), so they move as one. See
 * rememberSnow.
 */
@Stable
internal class SnowState(val snow: Snowfall) {
    internal var elapsed by mutableLongStateOf(0L)
    internal var area by mutableStateOf(IntSize.Zero)
}

/** [snow] falling, its clock running (about 30 times a second, by the clock,
 *  not Android's animation settings); null in battery saver, when there's
 *  none. */
@Composable
internal fun rememberSnow(snow: Snowfall): SnowState? {
    val context = LocalContext.current
    val saving = remember { context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }
    if (saving) return null
    val state = remember(snow) { SnowState(snow) }
    LaunchedEffect(state) {
        val start = SystemClock.uptimeMillis()
        while (true) {
            delay((SNOW_FRAME_MS - SystemClock.uptimeMillis() % SNOW_FRAME_MS).milliseconds)
            withFrameMillis { }
            state.elapsed = SystemClock.uptimeMillis() - start
        }
    }
    return state
}

/**
 * How gentle the snow is: how many flakes for the space, how big and how
 * see-through each is by how near it looks, how much quicker a near one
 * falls, and how far the sway goes on a narrow screen.
 */
internal object SnowLook {
    /** One flake for about this much of the chat (dp²). */
    const val AREA_PER_FLAKE = 8_000f
    /** Never fewer than this (if the notice has as many). */
    const val MIN_FLAKES = 8
    /** Far flakes this big (dp), near ones [SIZE_RANGE] more. */
    const val MIN_SIZE = 10.5f
    const val SIZE_RANGE = 5f
    /** Far flakes this solid, near ones [ALPHA_RANGE] more. */
    const val MIN_ALPHA = 0.45f
    const val ALPHA_RANGE = 0.23f
    /** Near flakes fall this much quicker than far ones, in all; the CSS's
     *  time is in the middle. */
    const val SPEED_RANGE = 0.2f
    /** And each flake this much quicker or slower again, its own. */
    const val SPEED_JITTER = 0.16f
    /** Each flake's sway beat, of the CSS's: from this... */
    const val MIN_BEAT = 0.75f
    /** ...to this much more. */
    const val BEAT_RANGE = 0.6f
    /** Of a flake's sway: the CSS's beat, and a slower wander on top. */
    const val BEAT = 0.7f
    const val WANDER = 0.45f
    /** The wander's beat, in sway beats: from this, to [WANDER_BEAT_RANGE] more. */
    const val WANDER_BEAT = 2.3f
    const val WANDER_BEAT_RANGE = 0.9f
    /** Up and down while falling, this far (dp), every 1.8 to 3.4 s. */
    const val FLUTTER_DP = 5f
    const val FLUTTER_MS = 1_800L
    const val FLUTTER_MS_RANGE = 1_600L
    /** Drift to one side over a fall, at most this far (dp). */
    const val DRIFT_DP = 14f
    /** The sway is the CSS's in full this wide (dp) and wider; narrower, a
     *  little less, never under [MIN_SWAY]. */
    const val FULL_SWAY_WIDTH = 500f
    const val MIN_SWAY = 0.75f

    /** How many of the [available] flakes fall in a [widthDp] x [heightDp] space. */
    fun count(available: Int, widthDp: Float, heightDp: Float): Int {
        if (available <= 0 || widthDp <= 0f || heightDp <= 0f) return 0
        return (widthDp * heightDp / AREA_PER_FLAKE).roundToInt().coerceAtLeast(MIN_FLAKES).coerceAtMost(available)
    }

    /** How much of the CSS's sway a space [widthDp] wide gets. */
    fun swayFactor(widthDp: Float): Float = (widthDp / FULL_SWAY_WIDTH).coerceIn(MIN_SWAY, 1f)

    fun sizeDp(near: Float): Float = MIN_SIZE + SIZE_RANGE * near
    fun alpha(near: Float): Float = MIN_ALPHA + ALPHA_RANGE * near

    /** A flake's fall, from the CSS's [cssMs]: quicker the [near]er it
     *  looks, and quicker or slower again by its own [jitter] (0 to 1). */
    fun fallMs(cssMs: Long, near: Float, jitter: Float = 0.5f): Long =
        (cssMs * (1f + SPEED_RANGE / 2f - SPEED_RANGE * near) * (1f - SPEED_JITTER / 2f + SPEED_JITTER * jitter)).toLong()

    /** A flake's sway beat, from the CSS's [cssMs], by its own [r] (0 to 1). */
    fun swayMs(cssMs: Long, r: Float): Long = (cssMs * (MIN_BEAT + BEAT_RANGE * r)).toLong()

    /** How far one fall's sway goes, of the most, and how far its tilt. */
    fun swayAmount(r: Float): Float = 0.55f + 0.45f * r
    fun tiltAmount(r: Float): Float = 0.6f + 0.4f * r

    /** Where across (0 to 1) flake [index] starts its [cycle]th fall. */
    fun across(index: Int, cycle: Long): Float = 0.02f + 0.96f * random(index, cycle, ACROSS)

    /** What random(…) is for: kept apart so each is its own. */
    const val NEAR = 1
    const val SPEED = 2
    const val START = 3
    const val BEAT_OF = 4
    const val BEAT_START = 5
    const val ACROSS = 6
    const val DRIFT = 7
    const val AMOUNT = 8
    const val TILT = 9
    const val WANDER_OF = 10
    const val WANDER_START = 11
    const val FLUTTER_OF = 12
    const val FLUTTER_START = 13

    /** 0 to 1 (not 1), the same every time for the same flake [index],
     *  [cycle] (fall) and [salt] (what it's for), and as good as random
     *  between them (SplitMix64's mix): no pattern for the eye to find. */
    fun random(index: Int, cycle: Long, salt: Int): Float {
        var z = index * GOLDEN + cycle * MIX1 + salt * MIX2
        z = (z xor (z ushr 30)) * MIX1
        z = (z xor (z ushr 27)) * MIX2
        z = z xor (z ushr 31)
        return (z ushr 40).toFloat() / (1 shl 24)
    }

    private val GOLDEN = 0x9E3779B97F4A7C15uL.toLong()
    private val MIX1 = 0xBF58476D1CE4E5B9uL.toLong()
    private val MIX2 = 0x94D049BB133111EBuL.toLong()
}

/** Flake [index] of [count]: how near it looks (and so its size, how solid
 *  it is and how fast it falls), its own speed, sway beat, wander and
 *  flutter, and where in them it starts, all its own at random so no two
 *  move together; each kind of the notice's flakes getting a turn. Where
 *  across it falls is picked afresh for each fall (see SnowLook.across). */
private class Flake(val index: Int, count: Int, snow: Snowfall) {
    val glyph = snow.flakes[index * snow.flakes.size / count]
    private val near = SnowLook.random(index, 0, SnowLook.NEAR)
    val fallMs = SnowLook.fallMs(snow.floater.fallMs, near, SnowLook.random(index, 0, SnowLook.SPEED)).coerceAtLeast(1L)
    val fallOffsetMs = (SnowLook.random(index, 0, SnowLook.START) * fallMs).toLong()
    val swayMs = if (snow.floater.swayMs > 0L) SnowLook.swayMs(snow.floater.swayMs, SnowLook.random(index, 0, SnowLook.BEAT_OF)).coerceAtLeast(1L) else 0L
    val swayOffsetMs = (SnowLook.random(index, 0, SnowLook.BEAT_START) * swayMs).toLong()
    val wanderMs = swayMs * (SnowLook.WANDER_BEAT + SnowLook.WANDER_BEAT_RANGE * SnowLook.random(index, 0, SnowLook.WANDER_OF))
    val wanderPhase = SnowLook.random(index, 0, SnowLook.WANDER_START).toDouble()
    val flutterMs = (SnowLook.FLUTTER_MS + SnowLook.FLUTTER_MS_RANGE * SnowLook.random(index, 0, SnowLook.FLUTTER_OF)).toDouble()
    val flutterPhase = SnowLook.random(index, 0, SnowLook.FLUTTER_START).toDouble()
    val sizeDp = SnowLook.sizeDp(near)
    val alpha = SnowLook.alpha(near)
}
