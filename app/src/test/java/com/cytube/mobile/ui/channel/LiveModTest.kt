package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.ModPowers
import org.junit.Assert.assertEquals
import org.junit.Test

/** Moderator tools are only offered while connected: nothing could be sent
 *  otherwise (Compatibility View, or reconnecting). */
class LiveModTest {
    private val mod = ModPowers(kick = true, polls = true)

    @Test fun offeredWhileConnected() {
        assertEquals(mod, ChannelUiState(connection = ConnectionState.CONNECTED, mod = mod).liveMod)
    }

    @Test fun notWhileReconnectingOrInCompatibilityView() {
        for (c in listOf(ConnectionState.RECONNECTING, ConnectionState.DISCONNECTED, ConnectionState.CONNECTING, ConnectionState.FAILED)) {
            assertEquals(ModPowers.NONE, ChannelUiState(connection = c, mod = mod).liveMod)
        }
    }
}
