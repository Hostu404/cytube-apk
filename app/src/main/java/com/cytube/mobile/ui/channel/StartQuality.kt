package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.DirectSource

/**
 * Which of an item's files to start on when the session is held to a quality
 * (an earlier item stalled, or the connection measured slow: see
 * ChannelViewModel.resolveInitialQualityIndex), apart from the view model for
 * testing.
 */
internal object StartQuality {
    /**
     * The index in [sources] (best first, as DirectSource.parse has them) of
     * the best one no higher than [capHeight]. With all of them higher, the
     * lowest there is, the nearest to it: that used to start on the very
     * highest, the worst one for the connection that set the cap (a 4K file
     * for a session held to 720p). A quality that isn't a number can't be
     * judged, so it counts as too high. FLV only when there's nothing else:
     * nothing on Android plays it.
     */
    fun underCap(sources: List<DirectSource>, capHeight: Int): Int {
        val playable = sources.indices.filter { sources[it].contentType != "video/flv" }.ifEmpty { sources.indices.toList() }
        return playable.firstOrNull { height(sources[it]) <= capHeight }
            ?: playable.minByOrNull { height(sources[it]) }
            ?: 0
    }

    private fun height(source: DirectSource): Int = source.quality.toIntOrNull() ?: Int.MAX_VALUE
}
