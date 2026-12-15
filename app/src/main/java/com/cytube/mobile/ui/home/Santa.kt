package com.cytube.mobile.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.cytube.mobile.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * Christmas: on Christmas Eve and Christmas Day, by the phone's own clock, a frog in a Santa suit
 * may walk across the home search bar, his sack swinging from his hand. Each time the home page
 * opens there's a one in four chance of him ([SantaVisit]), and if he comes, he walks across
 * there and then, just the once: in from the left edge of the screen and out at the right, along
 * the bar's line, in Prince's size of pixel and at his walking pace. He only sets off while the
 * bar's empty and not being typed in ([barFree]) and the page is on screen, but once he has, he
 * sees it through. Never in the way of a tap. The rest of the year there's just a check, a minute
 * apart at most while the page is open (and he's coming), for when it's Christmas.
 */
@Composable
internal fun SantaWalk(visit: SantaVisit, barFree: Boolean, modifier: Modifier = Modifier) {
    if (visit.comes && rememberChristmas()) SantaOnHisWay(visit, barFree, modifier)
}

/** This visit to the home page's chance of him, decided as it opens: one in [Santa.CHANCE] that
 *  he comes. Kept by the page, not the search bar, so that scrolling the bar away and back isn't
 *  another chance. */
@Stable
internal class SantaVisit(random: Random) {
    val comes = Santa.takesHisChance(random)

    /** He's set off: just the once, even if he's cut short (the bar scrolled away, say). */
    var setOff = false
}

@Composable
internal fun rememberSantaVisit(): SantaVisit = remember { SantaVisit(Random(santaSeed())) }

/** Whether it's Christmas, kept up to date: looked at again when that's next due to change, a
 *  minute later at most, and only once the page is on screen (there are no frames while it isn't). */
@Composable
private fun rememberChristmas(): Boolean {
    var on by remember { mutableStateOf(Santa.isOn(santaNow())) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = santaNow()
            on = Santa.isOn(now)
            delay(Santa.untilChange(now).coerceIn(1_000L, 60_000L).milliseconds)
            withFrameMillis { }
        }
    }
    return on
}

@Composable
private fun SantaOnHisWay(visit: SantaVisit, barFree: Boolean, modifier: Modifier) {
    val sheet = ImageBitmap.imageResource(R.drawable.santa)
    val pixel = princePixelSize(LocalDensity.current.density)
    val shadow = MaterialTheme.colorScheme.onSurface.copy(alpha = SHADOW_ALPHA)
    val free by rememberUpdatedState(barFree)
    var width by remember { mutableIntStateOf(0) }
    // On his way across: his frame's left edge, in his own pixels from the bar's left (null
    // while he isn't), and which of his frames is showing.
    var at by remember { mutableStateOf<Int?>(null) }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(visit) {
        if (visit.setOff) return@LaunchedEffect
        // As soon as the bar's free, and the page is on screen.
        snapshotFlow { free && width > 0 }.first { it }
        withFrameMillis { }
        visit.setOff = true
        // In from just off the left edge, a step at a time, till he's off the right, whatever
        // happens in the bar meanwhile.
        var x = -Santa.CELL_W
        frame = 0
        at = x
        while (x * pixel < width) {
            delay(Santa.STEP_MS.milliseconds)
            withFrameMillis {
                x += Santa.STEP
                frame = (frame + 1) % Santa.FRAMES
                at = x
            }
        }
        at = null
    }
    Spacer(
        // On a layer of its own (clipToBounds is one), so his steps don't redraw the bar.
        modifier
            .onSizeChanged { width = it.width }
            .clipToBounds()
            .drawBehind {
                val x = at ?: return@drawBehind
                val k = frame
                // His feet just above the bar's line, as Prince's are; in whole pixels of his, so
                // he stays crisp as he goes.
                val ground = (size.height - GROUND.toPx()).roundToInt()
                val top = ground - (Santa.FEET_ROW + 1) * pixel
                val left = x * pixel
                // His shadow, as Prince's: as wide as his feet on his bottom row, a little
                // narrower just below it.
                val (from, to) = Santa.feet(k)
                fun band(row: Int, a: Int, b: Int) = drawRect(
                    shadow,
                    topLeft = Offset((left + a * pixel).toFloat(), (top + row * pixel).toFloat()),
                    size = Size(((b - a + 1) * pixel).toFloat(), pixel.toFloat())
                )
                band(Santa.FEET_ROW, from - 1, to + 1)
                band(Santa.FEET_ROW + 1, from + 1, to - 1)
                drawImage(
                    image = sheet,
                    srcOffset = IntOffset(k * Santa.CELL_W, 0),
                    srcSize = IntSize(Santa.CELL_W, Santa.CELL_H),
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(Santa.CELL_W * pixel, Santa.CELL_H * pixel),
                    filterQuality = FilterQuality.None
                )
            }
    )
}

/** The clock and the dice, for tests to set. */
internal var santaNow: () -> LocalDateTime = { LocalDateTime.now() }
internal var santaSeed: () -> Long = { System.nanoTime() }

/** When he comes, and his sheet. */
internal object Santa {
    /** One chance in [CHANCE] of him each time the home page opens. */
    const val CHANCE = 4

    /** A step every 1/12 s, two of his pixels at a time: Prince's walking pace, 24 a second. */
    const val STEP_MS = 83L
    const val STEP = 2

    /** His sheet (R.drawable.santa): [FRAMES] frames in a row, each [CELL_W] x [CELL_H], of him
     *  walking (two strides, facing right) with his sack swinging from his hand behind him. His
     *  feet are on row [FEET_ROW] in all of them; only the sack's string hangs lower. */
    const val FRAMES = 10
    const val CELL_W = 39
    const val CELL_H = 37
    const val FEET_ROW = 35

    /** The first and last column of his feet (his bottom two rows) in each step of his stride. */
    private val FEET = arrayOf(20 to 34, 20 to 34, 22 to 31, 19 to 33, 16 to 37)

    fun isOn(now: LocalDateTime): Boolean = now.monthValue == 12 && now.dayOfMonth in 24..25

    /** Milliseconds from [now] until [isOn] next changes. */
    fun untilChange(now: LocalDateTime): Long {
        val eve = LocalDate.of(now.year, 12, 24).atStartOfDay()
        val next = when {
            now.isBefore(eve) -> eve
            isOn(now) -> eve.plusDays(2)
            else -> eve.plusYears(1)
        }
        return Duration.between(now, next).toMillis()
    }

    fun takesHisChance(random: Random): Boolean = random.nextInt(CHANCE) == 0

    /** His feet in [frame]: see [FEET]. */
    fun feet(frame: Int): Pair<Int, Int> = FEET[frame % FEET.size]
}

/** His feet's height above the bar's line, as Prince's: see SearchField. */
private val GROUND = 2.dp

/** As Prince's shadow (see CotCat). */
private const val SHADOW_ALPHA = 0.16f
