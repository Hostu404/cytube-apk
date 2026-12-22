package com.cytube.mobile.ui.channel

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

/**
 * TV's vote to skip, left of the CC button: in the chat screen's top row and
 * at the start of hybrid chat's message box, only while there's a vote to
 * cast (see ChannelUiState.voteskip). OK votes. It then stays, dimmed, until
 * the next video, doing nothing more: the server counts one vote per video.
 * Dimmed only, not disabled as the phone's is, which would take the remote
 * off it. The tally, for those the server shows it to, is beside it, big
 * enough to read from across the room.
 *
 * Drawn, focused and moved from as TvSubtitleButton is: Right and Down go
 * where [onRight] and [onDown] say, Left has nowhere to go, Up is the
 * screen's own.
 */
@Composable
internal fun TvVoteskipButton(
    vote: Voteskip,
    onVote: () -> Unit,
    focusRequester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onRight: () -> Unit,
    onDown: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.onBackground
    Row(
        Modifier
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                onFocus(it.isFocused)
            }
            .focusable()
            .onPreviewKeyEvent { event ->
                val up = event.type == KeyEventType.KeyUp
                when (event.key) {
                    Key.DirectionRight -> { if (up) onRight(); true }
                    Key.DirectionDown -> { if (up) onDown(); true }
                    Key.DirectionLeft -> true
                    Key.Enter, Key.DirectionCenter, Key.NumPadEnter -> { if (up) onVote(); true }
                    else -> false
                }
            }
            .border(2.dp, if (focused) MaterialTheme.colorScheme.primary else Color.Transparent)
            .padding(4.dp)
            .clearAndSetSemantics {
                contentDescription = (if (vote.voted) "Voted to skip" else "Vote to skip this video") +
                    vote.tally?.let { ", $it" }.orEmpty()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.SkipNext,
            contentDescription = null,
            tint = if (vote.voted) color.copy(alpha = 0.38f) else color,
            modifier = Modifier.size(24.dp)
        )
        if (vote.tally != null) {
            Spacer(Modifier.width(2.dp))
            Text(vote.tally, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Spacer(Modifier.width(2.dp))
        }
    }
}
