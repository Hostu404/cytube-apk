package com.cytube.mobile.ui.channel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cytube.mobile.net.PlaylistItem
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * What's playing, on TV: ↑ on the video, in sync, shows its title, how far in
 * it is and what's next in the playlist, along the top for a few seconds (see
 * ChannelScreen's TV layout). Only to be read: nothing in it takes the
 * remote. With sync off, ↑ is the time bar's (see TvTransport).
 */
internal object TvNowPlaying {
    /** How long it stays up; ↑ again, and it's that long again. */
    const val SHOW_MS = 5_000L

    /** Its time is looked at again this often while it's up. */
    const val REFRESH_MS = 250L

    /** The item after [currentUid] in [playlist]: after the last comes the
     *  first, as the server goes round. Null with none to name: only the one
     *  item, or a playlist the channel doesn't let us see. */
    fun next(playlist: List<PlaylistItem>, currentUid: Int): PlaylistItem? {
        val at = playlist.indexOfFirst { it.uid == currentUid }
        return if (at < 0 || playlist.size < 2) null else playlist[(at + 1) % playlist.size]
    }
}

/** [TvNowPlaying]'s words, over a dark ground of the caller's. */
@Composable
internal fun TvNowPlayingText(
    title: String,
    /** In seconds; 0 for live, which has no end. */
    length: Int,
    /** Where the video is, in seconds: asked for as it goes. */
    time: () -> Double,
    next: PlaylistItem?,
    modifier: Modifier = Modifier
) {
    var at by remember { mutableDoubleStateOf(time()) }
    LaunchedEffect(time) {
        while (true) {
            at = time()
            delay(TvNowPlaying.REFRESH_MS.milliseconds)
        }
    }
    Column(modifier) {
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Row {
            Text(
                if (length > 0) "${TvTransport.clock(at)} / ${TvTransport.clock(length.toDouble())}" else "Live",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                modifier = Modifier.alignByBaseline()
            )
            if (next != null) {
                Spacer(Modifier.width(24.dp))
                Text(
                    "Next: ${next.title}",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).alignByBaseline()
                )
            }
        }
    }
}
