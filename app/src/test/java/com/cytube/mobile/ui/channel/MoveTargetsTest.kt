package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.PlaylistItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a playlist item can be moved to, as the uid it goes after. */
class MoveTargetsTest {
    private val items = (1..5).map { PlaylistItem(it, "item $it", "1:00", "yt", "id$it", "bob") }

    @Test fun anItemInTheMiddle() {
        // Item 4 (index 3), with item 1 playing.
        assertEquals(
            listOf("Play next" to 1, "Move up" to 2, "Move down" to 5),
            moveTargets(items, 3, currentUid = 1)
        )
    }

    @Test fun theSecondGoesToTheTopAndTheLastDoesntGoDown() {
        assertEquals(listOf("Move up" to null, "Move down" to 3), moveTargets(items, 1, currentUid = 1))
        assertEquals(listOf("Play next" to 1, "Move up" to 3), moveTargets(items, 4, currentUid = 1))
    }

    @Test fun whatsPlayingIsntPlayedNext() {
        assertEquals(listOf("Move up" to 2, "Move down" to 5), moveTargets(items, 3, currentUid = 4))
        // Nothing playing: no "Play next"; the first can't go up.
        assertEquals(listOf("Move down" to 2), moveTargets(items, 0, currentUid = -1))
    }
}
