package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.ChannelUser
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Test

/** How many people a channel says are in it. */
class ConnectedCountTest {

    private fun state(count: Int, vararg names: String) =
        ChannelUiState(userCount = count, users = names.map { ChannelUser(it, rank = 0.0, afk = false) }.toPersistentList())

    @Test fun theServersCountTakesInThoseWithoutAName() {
        assertEquals(12, state(12, "Ann", "Bob").connected)
    }

    @Test fun thoseInTheListUntilTheServersCountCatchesUp() {
        // It's sent every ten seconds at most, so not at all yet just after
        // joining, or from before the last few came.
        assertEquals(3, state(0, "Ann", "Bob", "Cat").connected)
        assertEquals(3, state(1, "Ann", "Bob", "Cat").connected)
        assertEquals(0, state(0).connected)
    }
}
