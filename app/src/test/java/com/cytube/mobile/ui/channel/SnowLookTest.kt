package com.cytube.mobile.ui.channel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How gentle the snow is in the chat (see SnowLook): fewer, smaller and
 *  softer flakes than the website's whole-page snow, but never so few or so
 *  faint that it stops looking like snow. */
class SnowLookTest {

    @Test fun asManyFlakesAsSuitTheSpace() {
        // A phone's chat, as in the screenshot: 20 of sneedtv's 24.
        assertEquals(20, SnowLook.count(available = 24, widthDp = 380f, heightDp = 430f))
        // A short chat still snows...
        assertEquals(8, SnowLook.count(available = 24, widthDp = 360f, heightDp = 120f))
        // ...a tablet's has them all, and a notice with few has those few.
        assertEquals(24, SnowLook.count(available = 24, widthDp = 800f, heightDp = 1000f))
        assertEquals(5, SnowLook.count(available = 5, widthDp = 380f, heightDp = 430f))
        assertEquals(0, SnowLook.count(available = 24, widthDp = 0f, heightDp = 0f))
    }

    @Test fun smallerAndSofterThanBeforeButStillThere() {
        // Before: 12 to 19, all at 70%.
        assertEquals(10.5f, SnowLook.sizeDp(0f), 0.001f)
        assertEquals(15.5f, SnowLook.sizeDp(1f), 0.001f)
        assertEquals(0.45f, SnowLook.alpha(0f), 0.001f)
        assertEquals(0.68f, SnowLook.alpha(1f), 0.001f)
    }

    @Test fun theCssMotionStaysInTheMiddle() {
        // sneedtv's 16 s fall: far flakes a little slower, near ones a little quicker.
        assertEquals(17_600L, SnowLook.fallMs(16_000L, 0f))
        assertEquals(16_000L, SnowLook.fallMs(16_000L, 0.5f))
        assertEquals(14_400L, SnowLook.fallMs(16_000L, 1f))
        // Its sway in full on a wide screen, three quarters on a phone.
        assertEquals(1f, SnowLook.swayFactor(800f), 0.001f)
        assertEquals(0.75f, SnowLook.swayFactor(360f), 0.001f)
        assertTrue(SnowLook.swayFactor(450f) in 0.75f..1f)
    }

    // No pattern for the eye to find: a flake falls from a new place each
    // time, and no two share a speed or a sway beat.
    @Test fun noColumnsAndNoBeatInStep() {
        val across = (0L until 60L).map { SnowLook.across(index = 3, cycle = it) }
        assertTrue(across.min() < 0.15f && across.max() > 0.85f)
        assertTrue(across.all { it in 0.02f..0.98f })
        val beats = (0 until 20).map { SnowLook.swayMs(4_000L, SnowLook.random(it, 0, SnowLook.BEAT_OF)) }
        assertEquals(20, beats.toSet().size)
        assertTrue(beats.all { it in 3_000L..5_400L })
        val falls = (0 until 20).map { SnowLook.fallMs(16_000L, 0.5f, SnowLook.random(it, 0, SnowLook.SPEED)) }
        assertEquals(20, falls.toSet().size)
        assertTrue(falls.all { it in 14_720L..17_280L })
    }

    @Test fun randomIsTheSameEachTimeAndInRange() {
        val values = (0 until 1_000).map { SnowLook.random(it, it * 7L, SnowLook.ACROSS) }
        assertTrue(values.all { it >= 0f && it < 1f })
        assertEquals(SnowLook.random(5, 9L, SnowLook.DRIFT), SnowLook.random(5, 9L, SnowLook.DRIFT))
        assertTrue(SnowLook.random(5, 9L, SnowLook.DRIFT) != SnowLook.random(5, 9L, SnowLook.AMOUNT))
        // Spread out, not bunched: about a tenth in each tenth.
        val tenths = values.groupingBy { (it * 10).toInt() }.eachCount()
        assertTrue(tenths.values.all { it in 60..140 })
    }
}
