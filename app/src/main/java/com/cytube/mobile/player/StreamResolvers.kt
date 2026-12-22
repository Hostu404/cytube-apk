package com.cytube.mobile.player

import com.cytube.mobile.di.Graph
import com.cytube.mobile.net.MediaTypes
import com.cytube.mobile.net.TextTrackSource

/** A playable stream a resolver found for an item. */
data class ResolvedStream(
    val url: String,
    val mimeType: String?,
    /** Request headers the stream itself needs (only Google Drive's so far). */
    val headers: Map<String, String> = emptyMap(),
    /** Which format this is (the resolver's quality label, e.g. "360p"), so
     *  the on-disk media cache keeps different encodes of the same video
     *  apart — see NativePlayerHandle.loadUrl. */
    val variant: String = "",
    /** Subtitles the resolver found with the stream (YouTube's captions). */
    val textTracks: List<TextTrackSource> = emptyList(),
    /** Whether subtitles inside the stream come on by themselves with CC on,
     *  as [textTracks] do: YouTube's captions are inside it for most videos,
     *  and never marked as its default. See NativePlayerHandle.loadUrl. */
    val ownSubtitlesCarryOver: Boolean = false
)

/**
 * The player types whose stream has to be looked up before Media3 can play
 * it (YouTube, Google Drive, Streamable, PeerTube), behind one interface.
 * Used by the player surface and by ChannelViewModel, which loads the next
 * item itself while the app is in the background.
 */
object StreamResolvers {

    fun handles(player: MediaTypes.Player): Boolean = player in RESOLVED

    /** A fresh cached stream for [id], without any network work. */
    fun cached(player: MediaTypes.Player, id: String): ResolvedStream? = when (player) {
        MediaTypes.Player.YOUTUBE -> YouTubeResolver.cached(id)?.let(::youTubeStream)
        MediaTypes.Player.GDRIVE -> GoogleDriveResolver.cached(id)?.let { driveStream(it) }
        MediaTypes.Player.STREAMABLE -> StreamableResolver.cached(id)?.let { ResolvedStream(it.url, it.mimeType, variant = it.label) }
        MediaTypes.Player.PEERTUBE -> PeerTubeResolver.cached(id)?.let { ResolvedStream(it.url, it.mimeType, variant = it.label) }
        else -> null
    }

    /** Lookups under way, by player and id; see [resolve]. */
    private val lookups = SharedLookups<Pair<MediaTypes.Player, String>, Result<ResolvedStream>>(Graph.appScope)

    /**
     * [id]'s stream. One lookup at a time per item: asked again while it's
     * being looked up (the player surface and ChannelViewModel's background
     * load or look-ahead, both after the same item), the second caller gets
     * the first lookup's answer rather than starting another (see
     * SharedLookups).
     */
    suspend fun resolve(player: MediaTypes.Player, id: String): Result<ResolvedStream> {
        if (player !in RESOLVED) return Result.failure(IllegalArgumentException("$player has no stream resolver"))
        return lookups.get(player to id) { lookUp(player, id) }
    }

    private suspend fun lookUp(player: MediaTypes.Player, id: String): Result<ResolvedStream> = when (player) {
        MediaTypes.Player.YOUTUBE -> YouTubeResolver.resolve(Graph.http, id).map(::youTubeStream)
        MediaTypes.Player.GDRIVE -> GoogleDriveResolver.resolve(Graph.http, id).map { driveStream(it) }
        MediaTypes.Player.STREAMABLE -> StreamableResolver.resolve(Graph.http, id).map { ResolvedStream(it.url, it.mimeType, variant = it.label) }
        MediaTypes.Player.PEERTUBE -> PeerTubeResolver.resolve(Graph.http, id).map { ResolvedStream(it.url, it.mimeType, variant = it.label) }
        else -> Result.failure(IllegalArgumentException("$player has no stream resolver"))
    }

    /** Drops a cached stream after playback of it failed, so the next
     *  attempt (rejoining, or the item coming round again) resolves a fresh
     *  one instead of reusing the dead link until the cache expires. A
     *  lookup still under way isn't joined either: the next one is new. */
    fun invalidate(player: MediaTypes.Player, id: String) {
        lookups.forget(player to id)
        when (player) {
            MediaTypes.Player.YOUTUBE -> YouTubeResolver.invalidate(id)
            MediaTypes.Player.GDRIVE -> GoogleDriveResolver.invalidate(id)
            MediaTypes.Player.STREAMABLE -> StreamableResolver.invalidate(id)
            MediaTypes.Player.PEERTUBE -> PeerTubeResolver.invalidate(id)
            else -> Unit
        }
    }

    /** For messages: "Google Drive lookup failed: …". */
    fun providerName(player: MediaTypes.Player): String = when (player) {
        MediaTypes.Player.YOUTUBE -> "YouTube"
        MediaTypes.Player.GDRIVE -> "Google Drive"
        MediaTypes.Player.STREAMABLE -> "Streamable"
        MediaTypes.Player.PEERTUBE -> "PeerTube"
        else -> player.name
    }

    private fun youTubeStream(it: YouTubeResolver.Resolved) =
        ResolvedStream(it.url, it.mimeType, variant = it.label, textTracks = it.textTracks, ownSubtitlesCarryOver = true)

    private fun driveStream(it: GoogleDriveResolver.Resolved) =
        ResolvedStream(it.url, it.mimeType, GoogleDriveResolver.STREAM_HEADERS, it.label)

    private val RESOLVED = setOf(
        MediaTypes.Player.YOUTUBE,
        MediaTypes.Player.GDRIVE,
        MediaTypes.Player.STREAMABLE,
        MediaTypes.Player.PEERTUBE
    )
}
