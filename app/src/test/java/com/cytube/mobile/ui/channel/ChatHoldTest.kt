package com.cytube.mobile.ui.channel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When the chat box can send, and what it says while it can't. */
class ChatHoldTest {

    private val guest = ChannelUiState(connection = ConnectionState.CONNECTED, joined = true, localRank = 0.0)

    @Test fun onlyOnceTheServerTakesIt() {
        assertEquals("Connecting…", ChannelUiState().chatHold)
        // Connected, but not in the channel yet: what's sent then is lost.
        assertEquals("Connecting…", guest.copy(joined = false).chatHold)
        assertNull(guest.chatHold)
        assertEquals("Reconnecting…", guest.copy(connection = ConnectionState.RECONNECTING).chatHold)
        assertEquals("Not connected", guest.copy(connection = ConnectionState.DISCONNECTED).chatHold)
        assertEquals("Not connected", guest.copy(connection = ConnectionState.FAILED).chatHold)
    }

    @Test fun aGuestWithoutANameYet() {
        val unnamed = guest.copy(localRank = -1.0)
        assertEquals("Joining chat…", unnamed.chatHold)
        assertEquals("Joining chat in 42s…", unnamed.copy(guestWait = 42).chatHold)
        // Not in a private message either.
        assertEquals("Joining chat in 42s…", unnamed.copy(guestWait = 42, pmTarget = "Ann").chatHold)
    }

    @Test fun aChannelThatAsksForARank() {
        val members = guest.copy(chatRank = 1.0)
        assertEquals("Log in to chat here", members.chatHold)
        // Whether they've a name yet or not: it won't be enough.
        assertEquals("Log in to chat here", members.copy(localRank = -1.0, guestWait = 42).chatHold)
        assertNull(members.copy(localRank = 1.0).chatHold)
        // Its owner can still be written to in private.
        assertNull(members.copy(pmTarget = "Ann").chatHold)

        assertEquals("Only moderators can chat here", guest.copy(chatRank = 1.5).chatHold)
        assertEquals("Only moderators can chat here", guest.copy(chatRank = 2.0, localRank = 1.0).chatHold)
        assertNull(guest.copy(chatRank = 2.0, localRank = 2.0).chatHold)
        assertEquals("Only admins can chat here", guest.copy(chatRank = 3.0, localRank = 2.0).chatHold)
        assertEquals("Nobody can chat here", guest.copy(chatRank = 1_000_000.0, localRank = 5.0).chatHold)
        // Lower than a guest's rank, for those without a name: they can't yet.
        assertEquals("Joining chat…", guest.copy(chatRank = -1.0, localRank = -1.0).chatHold)
    }
}
