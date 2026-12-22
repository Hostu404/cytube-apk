package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.MediaFrame
import com.cytube.mobile.net.MediaTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When the vote to skip is offered, on a phone and on TV, and what its button shows. */
class VoteskipTest {

    private val media = MediaFrame(
        id = "x", title = "A video", seconds = 60, duration = "1:00", type = "yt",
        currentTime = 0.0, paused = false, direct = emptyList(), embedSrc = null, scuri = null
    )
    private val state = ChannelUiState(canVoteskip = true, channelCurrentMedia = media, connection = ConnectionState.CONNECTED)

    @Test fun offeredWhileAVoteCounts() {
        assertEquals(Voteskip(voted = false, tally = null), state.voteskip)
        assertNull(state.copy(canVoteskip = false).voteskip)
        assertNull(state.copy(channelCurrentMedia = null).voteskip)
        assertNull(state.copy(personalPickActive = true).voteskip)
        assertNull(state.copy(player = MediaTypes.Player.WEB).voteskip)
        for (c in ConnectionState.entries) {
            assertEquals(c.name, c == ConnectionState.CONNECTED, state.copy(connection = c).voteskip != null)
        }
    }

    @Test fun showsTheVoteAndTheTally() {
        assertEquals(Voteskip(true, "2/5"), state.copy(votedSkip = true, voteskipTally = VoteskipTally(2, 5)).voteskip)
        // Alone in a channel, one vote is still needed.
        assertEquals("0/1", state.copy(voteskipTally = VoteskipTally(0, 0)).voteskip?.tally)
    }
}
