package com.cytube.mobile.net

import org.json.JSONObject

sealed interface CyTubeEvent {
    data object Connected : CyTubeEvent
    data object Disconnected : CyTubeEvent
    data class Reconnecting(val attempt: Int) : CyTubeEvent
    data class ConnectionFailed(val reason: String) : CyTubeEvent
    /** The server itself turned the connection down ([reason] is its own
     *  message: "Rate limit exceeded", "You are banned from the server"...).
     *  Unlike [ConnectionFailed], Socket.IO does NOT retry after this: the
     *  app has to connect again itself. */
    data class ConnectionRefused(val reason: String) : CyTubeEvent
    /** Socket.IO has used up its reconnection attempts and stopped trying. */
    data object ReconnectGaveUp : CyTubeEvent

    data class LoginResult(val success: Boolean, val name: String?, val error: String?, val guest: Boolean = false) : CyTubeEvent
    data class RankChanged(val rank: Double) : CyTubeEvent
    /** Our saved login cookie was refused: the server treats us as anonymous. */
    data object SessionExpired : CyTubeEvent
    data class NeedPassword(val wrongPasswordTried: Boolean) : CyTubeEvent
    data object PasswordAccepted : CyTubeEvent
    /** partitionChange: the channel moved backend. Re-resolve socketconfig. */
    data object PartitionChanged : CyTubeEvent
    data class Kicked(val reason: String) : CyTubeEvent
    data class ErrorMessage(val message: String) : CyTubeEvent

    /** [receivedAtMs]: SystemClock.elapsedRealtime() when the frame came off
     *  the socket, so the room's clock stays right even if the app is slow
     *  to get round to it (a chat flood); 0 = unknown, use "now". */
    data class MediaChanged(val media: MediaFrame, val receivedAtMs: Long = 0L) : CyTubeEvent
    data class MediaTimeUpdate(val update: TimeUpdate, val receivedAtMs: Long = 0L) : CyTubeEvent
    data class PlaylistReplaced(val items: List<PlaylistItem>) : CyTubeEvent
    data class CurrentItemChanged(val uid: Int) : CyTubeEvent
    /** [afterUid]: the item it goes after — [PlaylistPosition.START] for the
     *  top of the list, [PlaylistPosition.END] (or an unknown uid) for the end. */
    data class ItemQueued(val item: PlaylistItem, val afterUid: Int) : CyTubeEvent
    /** A moderator moved item [uid] to after [afterUid] (same encoding as
     *  [ItemQueued]). */
    data class ItemMoved(val uid: Int, val afterUid: Int) : CyTubeEvent
    data class ItemDeleted(val uid: Int) : CyTubeEvent
    data class PlaylistLocked(val locked: Boolean) : CyTubeEvent
    /** The channel's Moderators list, as asked for. */
    data class ChannelRanks(val entries: List<RankEntry>) : CyTubeEvent
    /** A rank we tried to set, refused, with the server's reason. */
    data class RankChangeFailed(val message: String) : CyTubeEvent
    /** The channel's ban list, as asked for. */
    data class BanList(val entries: List<BanEntry>) : CyTubeEvent
    /** A ban lifted (by anyone). */
    data class Unbanned(val id: Int) : CyTubeEvent
    /** A playlist item made temporary or permanent. */
    data class ItemTempChanged(val uid: Int, val temp: Boolean) : CyTubeEvent

    data class Chat(val message: ChatMessage) : CyTubeEvent
    data object ChatCleared : CyTubeEvent
    /** The server didn't pass on a message of ours, and [message] says why
     *  (see ChatRefusal): its spam filter ("spamFiltered"), or we're muted
     *  ("noflood"). The website shows these; before, the message just
     *  vanished. */
    data class ChatRefused(val message: String) : CyTubeEvent
    /** The server dropped a message of ours for coming too fast ("cooldown")
     *  and won't take another for about [waitMs]. */
    data class ChatCooldown(val waitMs: Long) : CyTubeEvent

    data class UserListReplaced(val users: List<ChannelUser>) : CyTubeEvent
    data class UserJoined(val user: ChannelUser) : CyTubeEvent
    data class UserLeft(val name: String) : CyTubeEvent
    data class UserCount(val count: Int) : CyTubeEvent

    /** Drink calls since this video started (a moderator's /d), as the
     *  server counts them; 0 when there are none. */
    data class DrinkCount(val count: Int) : CyTubeEvent
    /** setUserMeta carries only a user's status flags — never their rank. */
    /** Someone's meta: away, muted, and (for moderators) their other names
     *  and address, null where it doesn't say. */
    data class UserAfkChanged(
        val name: String,
        val muted: Boolean,
        val afk: Boolean,
        val aliases: List<String>? = null,
        val ip: String? = null
    ) : CyTubeEvent
    /** The channel's options, as its settings show them (see ChannelOptions). */
    data class ChannelOptionsChanged(val values: Map<String, String>) : CyTubeEvent
    data class UserRankChanged(val name: String, val rank: Double) : CyTubeEvent
    data class LeaderChanged(val name: String?) : CyTubeEvent

    data class Emotes(val emotes: List<Emote>) : CyTubeEvent
    data class EmoteUpdated(val emote: Emote) : CyTubeEvent
    data class EmoteRenamed(val oldName: String, val emote: Emote) : CyTubeEvent
    data class EmoteRemoved(val name: String) : CyTubeEvent
    /** The channel's own CSS and script (sent on joining and when they're
     *  edited). The CSS is read for emote modifiers, name colours and its
     *  background (see ChannelStyle); the script only for a background (see
     *  ChannelHeader), never run. */
    data class ChannelCss(val css: String, val js: String = "") : CyTubeEvent
    /** channelOpts' externalcss: the address of a stylesheet the channel
     *  links, or blank for none. Read for its background (ChannelHeader). */
    data class ExternalCss(val url: String) : CyTubeEvent
    data class PermissionsChanged(val permissions: Permissions) : CyTubeEvent
    /** channelOpts' allow_voteskip. */
    data class VoteskipAllowed(val allowed: Boolean) : CyTubeEvent
    /** voteskip — the running tally, sent only to ranks allowed to see it
     *  ("viewvoteskip", moderators by default). [need] is 0 when no vote is
     *  running (the server resets it on every item change). */
    data class VoteskipCount(val count: Int, val need: Int) : CyTubeEvent
    /** The server dropped our skip vote (we went AFK); we may vote again. */
    data object VoteskipVoteCleared : CyTubeEvent
    /** The server refused a "queue" request (bad link, not allowed, rate
     *  limited...). [id] is the media id it was about, when given. */
    data class QueueFailed(val message: String, val id: String?) : CyTubeEvent
    data class MotdChanged(val html: String) : CyTubeEvent

    /** Sent both when a poll is actually created and to bring a joining
     *  client up to date on one already running. */
    data class PollOpened(val poll: Poll) : CyTubeEvent
    data class PollUpdated(val counts: List<Int>, val hiddenFromOthers: Boolean = false) : CyTubeEvent
    data object PollClosed : CyTubeEvent
    /** A site-wide announcement from the server's administrators. */
    data class Announcement(val title: String, val html: String) : CyTubeEvent
}

/** Positions used by the server's "queue" and "moveVideo" frames besides a
 *  real item uid ("prepend" / "append"). Uids are never negative. */
object PlaylistPosition {
    const val START = -2
    const val END = -1

    /** The "after" field of queue/moveVideo: an item uid (number, or a
     *  number in a string), "prepend", or "append"/missing. */
    fun parse(after: Any?): Int = when (after) {
        "prepend" -> START
        is Number -> after.toInt()
        is String -> after.toIntOrNull() ?: END
        else -> END
    }
}

/**
 * What a "kick" frame says, as the notice shows it. The server sends
 * {reason} (user.js kick), and a moderator's plain "/kick name" leaves the
 * reason empty (kickban.js joins whatever follows the name): that gets a
 * sentence of its own rather than an empty notice.
 */
internal object KickReason {
    const val DEFAULT = "You were kicked from the channel."

    fun of(arg: Any?): String {
        val reason = when (arg) {
            // isNull as well: Android's optString gives a JSON null as "null".
            is JSONObject -> if (arg.isNull("reason")) null else arg.optString("reason")
            null -> null
            else -> arg.toString()
        }
        return reason?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT
    }
}

/**
 * What to tell someone whose chat message (or private message) the server
 * turned away without passing it on (src/channel/chat.js), worded as the
 * website words it (www/js/callbacks.js), for a guest as much as an account.
 */
internal object ChatRefusal {
    /** "spamFiltered": the channel's minimum account/connection age to
     *  chat ("new_user_chat_delay") or to post links ("…_link_delay"). */
    fun spamFiltered(reason: String?): String = when (reason) {
        "NEW_USER_CHAT" -> "You're too new to chat in this channel, so that message wasn't sent. " +
            "Please wait a while and try again."
        "NEW_USER_CHAT_LINK" -> "You're too new to post links in this channel, so that message wasn't sent. " +
            "Please wait a while and try again."
        else -> "The channel's spam filter stopped that message."
    }

    /** "noflood": {action, msg}, e.g. "You have been muted on this channel." */
    fun noflood(msg: String?): String =
        msg?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: "That message wasn't sent."

    /** What a cooldown is told, the one time it's said: the message is gone. */
    const val COOLDOWN = "You're sending messages too quickly, so that one wasn't sent. " +
        "Wait a moment, then send it again."

    /** "cooldown": how long until the server takes another message, in ms
     *  (it sends 1000 / its allowed rate; the website waits 200 ms more).
     *  Kept within reason should the server send something odd. */
    fun cooldownMs(arg: Any?): Long {
        val ms = (arg as? Number)?.toDouble() ?: return DEFAULT_COOLDOWN_MS
        if (ms.isNaN() || ms.isInfinite()) return DEFAULT_COOLDOWN_MS
        return (ms.toLong() + 200).coerceIn(200, 10_000)
    }

    private const val DEFAULT_COOLDOWN_MS = 1_200L
}
