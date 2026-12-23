package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.Ranks

/**
 * Why the chat box can't send just now, which it says while it's greyed out;
 * null when it can. The server drops a message it isn't taking without a
 * word: from someone who isn't in the channel yet, or not under a name yet (a
 * guest is let in once a minute at most), or below the rank the channel asks
 * for. The website hides its own box, or greys it out, for the same three.
 */
internal val ChannelUiState.chatHold: String?
    get() = when {
        connection == ConnectionState.RECONNECTING -> "Reconnecting…"
        connection == ConnectionState.CONNECTING || connection == ConnectionState.CONNECTED && !joined -> "Connecting…"
        connection != ConnectionState.CONNECTED -> "Not connected"
        // (A private message only takes a name.) A guest chats as rank 0.
        pmTarget == null && chatRank > localRank.coerceAtLeast(0.0) -> when {
            chatRank <= Ranks.MEMBER -> "Log in to chat here"
            chatRank <= Ranks.MODERATOR -> "Only moderators can chat here"
            chatRank <= Ranks.FOUNDER -> "Only admins can chat here"
            else -> "Nobody can chat here"
        }
        localRank < 0 -> if (guestWait == null) "Joining chat…" else "Joining chat in ${guestWait}s…"
        else -> null
    }
