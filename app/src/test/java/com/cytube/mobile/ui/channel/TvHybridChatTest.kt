package com.cytube.mobile.ui.channel

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Hybrid chat on TV, with the remote: what ↓ and Back do on the video. */
class TvHybridChatTest {

    @Test fun downWithoutHybridChatIsAsEver() {
        assertEquals(TvDown.FULL_CHAT, tvDown(synced = true, hybridOn = false, hybridHidden = false))
        assertEquals(TvDown.PLAYLIST, tvDown(synced = false, hybridOn = false, hybridHidden = false))
    }

    // With hybrid chat on, ↓ is only ever hybrid chat's: its box, or put
    // away, bringing it back. Never the chat screen or the playlist.
    @Test fun downIsOnlyHybridChats() {
        assertEquals(TvDown.MESSAGE_BOX, tvDown(synced = true, hybridOn = true, hybridHidden = false))
        assertEquals(TvDown.SHOW_CHAT, tvDown(synced = true, hybridOn = true, hybridHidden = true))
    }

    // With sync off, hybrid chat is off (ChannelScreen: TV has no chat then),
    // so ↓ is the playlist's as ever, whatever's in Settings.
    @Test fun syncOffIsThePlaylist() {
        assertEquals(TvDown.PLAYLIST, tvDown(synced = false, hybridOn = false, hybridHidden = false))
        assertEquals(TvDown.PLAYLIST, tvDown(synced = false, hybridOn = false, hybridHidden = true))
    }

    @Test fun backOneStepAtATime() {
        assertEquals(TvBack.CLOSE_FULL_CHAT, tvBack(fullChat = true, playlist = false, inBox = false, hybridShowing = true))
        assertEquals(TvBack.CLOSE_PLAYLIST, tvBack(fullChat = false, playlist = true, inBox = false, hybridShowing = true))
        assertEquals(TvBack.LEAVE_BOX, tvBack(fullChat = false, playlist = false, inBox = true, hybridShowing = true))
        assertEquals(TvBack.HIDE_CHAT, tvBack(fullChat = false, playlist = false, inBox = false, hybridShowing = true))
        assertEquals(TvBack.LEAVE_CHANNEL, tvBack(fullChat = false, playlist = false, inBox = false, hybridShowing = false))
    }

    // What's playing (↑) is put away before chat is, or the channel left;
    // but the box, a view on top, still goes first.
    @Test fun backPutsWhatsPlayingAwayFirst() {
        assertEquals(TvBack.CLOSE_PLAYING, tvBack(fullChat = false, playlist = false, inBox = false, hybridShowing = true, playingUp = true))
        assertEquals(TvBack.CLOSE_PLAYING, tvBack(fullChat = false, playlist = false, inBox = false, hybridShowing = false, playingUp = true))
        assertEquals(TvBack.LEAVE_BOX, tvBack(fullChat = false, playlist = false, inBox = true, hybridShowing = true, playingUp = true))
        assertEquals(TvBack.CLOSE_FULL_CHAT, tvBack(fullChat = true, playlist = false, inBox = false, hybridShowing = false, playingUp = true))
    }

    private class Row(override val index: Int, override val offset: Int, override val size: Int) : LazyListItemInfo {
        override val key: Any get() = index
    }

    /** A list 1000 px tall with 10 px of its own room at the top, whose rows start at [top] and are [sizes] tall, with [gap] of each over its message. */
    private fun cut(top: Int, vararg sizes: Int, gap: Int = 0): Int {
        var at = top
        val rows = sizes.mapIndexed { i, size -> Row(i, at, size).also { at += size } }
        return object : LazyListLayoutInfo {
            override val visibleItemsInfo: List<LazyListItemInfo> = rows
            override val viewportStartOffset = -10
            override val viewportEndOffset = 990
            override val totalItemsCount = rows.size
        }.cutAtTop { gap }
    }

    // The message the top edge cuts is left out, down to where the next starts.
    @Test fun noHalfCutMessageAtTheTop() {
        assertEquals(0, cut(400, 300, 290))                       // a few, all there
        assertEquals(0, cut(-10, 500, 500))                       // up to the very edge: still whole
        assertEquals(90, cut(-20, 100, 400, 500))                 // a sliver gone: 100 tall, 10 of it above
        assertEquals(1, cut(-109, 100, 890))                      // only its last line's edge left
        assertEquals(30, cut(-70, 40, 50, 960))                   // two of them, one right out of it
        assertEquals(0, cut(0))
    }

    // With only the gap over it cut, a message is still whole.
    @Test fun onlyTheGapOverItCut() {
        assertEquals(0, cut(-22, 100, 890, gap = 12))
        assertEquals(87, cut(-23, 100, 890, gap = 12))
        assertEquals(0, cut(-122, 100, 890, gap = 12))            // the first right out of it, the second's gap cut
    }

    // Unless that would leave the chat half empty: a very long message.
    @Test fun aVeryLongMessageStays() {
        assertEquals(0, cut(-400, 1390))                          // the only one there
        assertEquals(500, cut(-100, 590, 500))                    // to the middle: left out
        assertEquals(0, cut(-100, 591, 500))                      // past it: still there
    }
}
