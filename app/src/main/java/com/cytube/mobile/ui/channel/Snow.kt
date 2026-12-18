package com.cytube.mobile.ui.channel

import android.graphics.Paint
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.graphics.withRotation
import com.cytube.mobile.net.Snowfall
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.time.Duration.Companion.milliseconds

/** Snow moves about 30 times a second: smooth enough for something this
 *  slow, at half the cost of every frame. */
private const val SNOW_FRAME_MS = 33L

/**
 * Snow falling behind the chat, as the channel's notice and CSS make it fall
 * over its page (see Snowfall): its own flakes, falling, swaying and
 * tilting as its CSS says. Kept light: a couple of dozen characters at most,
 * drawn plainly (no glow or blur) about 30 times a second by one canvas that
 * only redraws (nothing around it is composed again); not in battery saver;
 * and nothing at all while it isn't on screen.
 */
@Composable
internal fun SnowLayer(snow: Snowfall, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val saving = remember { context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }
    if (saving) return
    val density = LocalDensity.current.density
    var elapsed by remember(snow) { mutableLongStateOf(0L) }
    LaunchedEffect(snow) {
        val start = SystemClock.uptimeMillis()
        while (true) {
            delay((SNOW_FRAME_MS - SystemClock.uptimeMillis() % SNOW_FRAME_MS).milliseconds)
            withFrameMillis { }
            elapsed = SystemClock.uptimeMillis() - start
        }
    }
    val flakes = remember(snow) { List(snow.flakes.size) { Flake(it, snow) } }
    val paint = remember(snow) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = snow.floater.color ?: 0xFFFFFFFF.toInt()
            // Behind the chat's text, not over it: soft.
            alpha = (alpha * 0.7f).toInt()
            textAlign = Paint.Align.CENTER
        }
    }
    val floater = snow.floater
    Canvas(modifier) {
        val t = elapsed
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            for (f in flakes) {
                // From just above the top to just below the bottom.
                val fall = ((t + f.fallOffsetMs) % floater.fallMs).toFloat() / floater.fallMs
                val y = -0.08f * h + fall * 1.16f * h
                // Out to the side and back (0 to 1 to 0), tilting one way
                // and then the other, as the CSS's ease-in-out sway does.
                var x = f.x * w
                var tilt = 0f
                if (floater.swayMs > 0L) {
                    val phase = ((t + f.swayOffsetMs) % floater.swayMs).toFloat() / floater.swayMs
                    val c = cos(2.0 * PI * phase).toFloat()
                    x += floater.swayPx * density * (1f - c) / 2f
                    tilt = floater.tiltDeg * c
                }
                paint.textSize = f.sizeDp * density
                if (tilt != 0f) {
                    nc.withRotation(tilt, x, y) { drawText(f.glyph, x, y, paint) }
                } else {
                    nc.drawText(f.glyph, x, y, paint)
                }
            }
        }
    }
}

/** One flake: where across it falls, how far into its fall and sway it
 *  starts (so they don't all move together), and its size. Spread out
 *  evenly, with a little unevenness so it doesn't look like a grid. */
private class Flake(index: Int, snow: Snowfall) {
    val glyph = snow.flakes[index]
    private val n = snow.flakes.size
    private val wobble = ((index * 0.6180339f) % 1f)
    val x = ((index + 0.25f + 0.5f * wobble) / n).coerceIn(0.02f, 0.98f)
    val fallOffsetMs = ((index * 7 % n + wobble) / n * snow.floater.fallMs).toLong()
    val swayOffsetMs = if (snow.floater.swayMs > 0L) (wobble * snow.floater.swayMs).toLong() else 0L
    val sizeDp = 12f + 7f * ((index * 0.381966f) % 1f)
}
