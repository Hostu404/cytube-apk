package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.PlaylistItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TV's ↑ in sync: what's next in the playlist. */
class TvNowPlayingTest {
    private fun item(uid: Int) = PlaylistItem(uid, "Item $uid", "1:00", "yt", "id$uid", "someone")
    private val list = listOf(item(7), item(3), item(9))

    @Test fun theOneAfter() {
        assertEquals("Item 3", TvNowPlaying.next(list, 7)?.title)
        assertEquals("Item 9", TvNowPlaying.next(list, 3)?.title)
    }

    // The server goes back to the top after the last.
    @Test fun afterTheLastTheFirst() {
        assertEquals("Item 7", TvNowPlaying.next(list, 9)?.title)
    }

    @Test fun noneToName() {
        assertNull(TvNowPlaying.next(listOf(item(7)), 7))          // the one item, over and over
        assertNull(TvNowPlaying.next(emptyList(), 7))              // a playlist we can't see
        assertNull(TvNowPlaying.next(list, -1))                    // not said yet
    }
}
