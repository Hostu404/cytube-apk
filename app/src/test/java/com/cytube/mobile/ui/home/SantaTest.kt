package com.cytube.mobile.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Duration
import java.time.LocalDateTime
import javax.imageio.ImageIO
import kotlin.random.Random

class SantaTest {
    private fun at(y: Int, mo: Int, d: Int, h: Int = 12, mi: Int = 0) = LocalDateTime.of(y, mo, d, h, mi)
    private val sheet = File("src/main/res/drawable-nodpi/santa.png")

    @Test fun christmasEveAndChristmasDay() {
        assertFalse(Santa.isOn(at(2026, 12, 23, 23, 59)))
        assertTrue(Santa.isOn(at(2026, 12, 24, 0, 0)))
        assertTrue(Santa.isOn(at(2026, 12, 25, 23, 59)))
        assertFalse(Santa.isOn(at(2026, 12, 26, 0, 0)))
        assertFalse(Santa.isOn(at(2026, 11, 24)))
        assertFalse(Santa.isOn(at(2027, 1, 25)))
    }

    @Test fun looksAgainWhenThatChanges() {
        assertEquals(Duration.ofHours(12).toMillis(), Santa.untilChange(at(2026, 12, 23, 12, 0)))
        assertEquals(Duration.ofHours(38).toMillis(), Santa.untilChange(at(2026, 12, 24, 10, 0)))
        assertEquals(Duration.ofDays(363).toMillis(), Santa.untilChange(at(2026, 12, 26, 0, 0)))
        assertEquals(Duration.ofDays(146).toMillis(), Santa.untilChange(at(2026, 7, 31, 0, 0)))
    }

    @Test fun oneVisitInFour() {
        val random = Random(1)
        val visits = List(4000) { SantaVisit(random) }
        val coming = visits.count { it.comes }
        assertTrue("about one in four: $coming of 4000", coming in 900..1100)
        assertTrue("not set off yet", visits.none { it.setOff })
    }

    @Test fun hisSheetIsTheSizeHeIsDrawn() {
        val image = ImageIO.read(sheet)
        assertEquals(Santa.FRAMES * Santa.CELL_W, image.width)
        assertEquals(Santa.CELL_H, image.height)
    }

    @Test fun hisFeetAreOnTheSameRowInEveryFrameAndHisShadowUnderThem() {
        val image = ImageIO.read(sheet)
        fun inked(frame: Int, x: Int, y: Int) = image.getRGB(frame * Santa.CELL_W + x, y) ushr 24 != 0
        for (frame in 0 until Santa.FRAMES) {
            val (from, to) = Santa.feet(frame)
            assertTrue("frame $frame: shadow in the cell", from - 1 >= 0 && to + 1 < Santa.CELL_W)
            assertTrue("frame $frame: on his feet row", (0 until Santa.CELL_W).any { inked(frame, it, Santa.FEET_ROW) })
            for (x in listOf(from, to)) {
                assertTrue("frame $frame: a foot at $x", inked(frame, x, Santa.FEET_ROW) || inked(frame, x, Santa.FEET_ROW - 1))
            }
        }
    }
}
