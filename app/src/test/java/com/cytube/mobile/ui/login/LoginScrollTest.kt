package com.cytube.mobile.ui.login

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginScrollTest {
    /**
     * Where something [size] tall that starts out at [from] ends up on a page
     * [page] tall, scrolled a frame at a time by whole pixels with what's over
     * kept for the next, as Compose does it. Null if it's still at it after 20.
     */
    private fun restsAt(from: Int, size: Int, page: Int): Int? {
        var at = from
        var over = 0f
        repeat(20) {
            val by = LoginScroll.calculateScrollDistance(at.toFloat(), size.toFloat(), page.toFloat())
            if (by == 0f) return at
            val whole = (by + over).roundToInt()
            over += by - whole
            at -= whole
        }
        return null
    }

    @Test
    fun alwaysComesToRestWithTheBoxInView() {
        for (page in 60..1200 step 7) for (size in 20..200 step 3) for (from in -400..1400 step 50) {
            val at = restsAt(from, size, page)
            assertNotNull("$size tall, from $from, on a page of $page", at)
            if (size <= page) assertTrue("$size tall at $at on a page of $page", at!! >= 0 && at + size <= page)
        }
    }

    @Test
    fun leavesRoomForTheNoteUnderTheBox() {
        // The guest name on a TV: 121 pixels tall, starting past the bottom.
        val at = restsAt(870, 121, 952)!!
        assertTrue("only ${952 - (at + 121)} pixels under it", 952 - (at + 121) >= 190)
        // In view already, with room: the page stays where it is.
        assertEquals(400, restsAt(400, 121, 952))
        // No room to spare (the phone on its side, keyboard up): the box alone.
        assertEquals(23, restsAt(300, 121, 144))
    }
}
