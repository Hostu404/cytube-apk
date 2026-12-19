package com.cytube.mobile.net

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/**
 * What we may do here as a moderator (or as anyone the channel lets), as
 * cytu.be's own page decides which buttons to show (js_util.js
 * hasPermission): the channel's permission table against our rank. The
 * server checks again, and refuses the rest.
 */
@Immutable
data class ModPowers(
    /** Give or take the leader (leaderctl). */
    val leader: Boolean = false,
    val kick: Boolean = false,
    /** Mute, shadow mute and unmute. */
    val mute: Boolean = false,
    /** Ban by name or by IP address. */
    val ban: Boolean = false,
    /** Clear everyone's chat (chatclear). */
    val clearChat: Boolean = false,
    /** Move playlist items (playlistmove). */
    val move: Boolean = false,
    /** Make an item temporary or permanent (settemp). */
    val setTemp: Boolean = false,
    val shuffle: Boolean = false,
    val clearPlaylist: Boolean = false,
    /** Lock or unlock the playlist (playlistlock). */
    val lockPlaylist: Boolean = false,
    /** Open and close polls (pollctl). */
    val polls: Boolean = false,
    /** Edit the channel's notice (motdedit). */
    val motd: Boolean = false,
    /** See and change who's a moderator, admin or owner: admins and up,
     *  as the website's Moderators list. */
    val ranks: Boolean = false,
    /** The channel's options (see ChannelOptions): moderators and up, and
     *  those only admins may change ([adminOptions]). */
    val options: Boolean = false,
    val adminOptions: Boolean = false
) {
    /** Something to do to someone else in the user list. */
    val people: Boolean get() = kick || mute || ban

    companion object {
        val NONE = ModPowers()

        fun of(perms: Permissions?, rank: Double, playlistOpen: Boolean): ModPowers {
            if (perms == null) return NONE
            fun has(key: String) = perms.allows(key, rank)
            fun hasPlaylist(key: String) = perms.allowsPlaylistAction(key, rank, playlistOpen)
            return ModPowers(
                leader = has("leaderctl"),
                kick = has("kick"),
                mute = has("mute"),
                ban = has("ban"),
                clearChat = has("chatclear"),
                move = hasPlaylist("playlistmove"),
                setTemp = has("settemp"),
                shuffle = hasPlaylist("playlistshuffle"),
                clearPlaylist = hasPlaylist("playlistclear"),
                lockPlaylist = hasPlaylist("playlistlock"),
                polls = has("pollctl"),
                motd = has("motdedit"),
                ranks = rank >= Ranks.ADMIN,
                options = rank >= Ranks.MODERATOR,
                adminOptions = rank >= Ranks.ADMIN
            )
        }

        /** Whether someone of [myRank] may kick, mute or ban someone of
         *  [theirRank]: only someone ranked lower, as the server allows. */
        fun outranks(myRank: Double, theirRank: Double): Boolean = myRank > theirRank
    }
}

/** Something a moderator does to someone in the user list. */
sealed interface PersonAction {
    val name: String

    /** Gives them the leader; "" takes it from whoever has it. */
    data class Leader(override val name: String) : PersonAction
    data class Kick(override val name: String, val reason: String) : PersonAction
    data class Mute(override val name: String) : PersonAction
    /** Muted without being told: their messages still show to them. */
    data class ShadowMute(override val name: String) : PersonAction
    data class Unmute(override val name: String) : PersonAction
    data class Ban(override val name: String, val reason: String, val byIp: Boolean) : PersonAction
    /** Their rank in the channel (see Ranks). */
    data class SetRank(override val name: String, val rank: Int) : PersonAction
}

/** Someone with a rank in the channel, on its Moderators list. */
@Immutable
data class RankEntry(val name: String, val rank: Double) {
    companion object {
        fun listFrom(a: JSONArray): List<RankEntry> = (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { o -> RankEntry(o.optString("name"), o.optDouble("rank", 0.0)) }
        }.filter { it.name.isNotBlank() }
    }
}

/** A ban on the channel's ban list. [ip] as the server shows it to us. */
@Immutable
data class BanEntry(val id: Int, val name: String, val ip: String, val reason: String, val bannedBy: String) {
    companion object {
        fun listFrom(a: JSONArray): List<BanEntry> = (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { o ->
                BanEntry(
                    id = o.optInt("id", -1), name = o.optString("name"), ip = o.optString("ip"),
                    reason = o.optString("reason"), bannedBy = o.optString("bannedby")
                )
            }
        }.filter { it.id >= 0 }
    }
}

/** A rank to give someone, as the website's Moderators list offers it. */
data class RankChoice(val label: String, val rank: Int, val enabled: Boolean)

/** Channel ranks, and who may give which (js_util.js formatCSModList). */
object Ranks {
    const val MEMBER = 1
    const val MODERATOR = 2
    const val ADMIN = 3
    const val OWNER = 4
    const val FOUNDER = 5

    private val CHOICES = listOf(
        "Remove moderator" to MEMBER, "Moderator" to MODERATOR, "Admin" to ADMIN,
        "Owner" to OWNER, "Founder" to FOUNDER
    )

    /** Whether someone of [myRank] may change [theirRank] at all: someone
     *  ranked lower, or another owner for an owner. */
    fun canEdit(myRank: Double, theirRank: Double): Boolean =
        myRank > theirRank || (myRank == OWNER.toDouble() && theirRank == OWNER.toDouble())

    /** Whether someone of [myRank] may give [rank]: never above their own,
     *  nor their own unless they're an owner or more. */
    fun mayGive(myRank: Double, rank: Int): Boolean =
        !(rank > myRank || (myRank < OWNER && rank.toDouble() == myRank))

    /** What someone of [myRank] is offered for someone of [theirRank]. */
    fun choices(myRank: Double, theirRank: Double): List<RankChoice> = CHOICES.map { (label, rank) ->
        RankChoice(label, rank, enabled = rank.toDouble() != theirRank && mayGive(myRank, rank))
    }

    fun label(rank: Double): String = when {
        rank >= 255 -> "Site admin"
        rank >= FOUNDER -> "Founder"
        rank >= OWNER -> "Owner"
        rank >= ADMIN -> "Admin"
        rank >= MODERATOR -> "Moderator"
        rank >= MEMBER -> "Member"
        else -> "Guest"
    }
}

/** Something a moderator does to the playlist. */
sealed interface PlaylistAction {
    /** Item [uid] to after item [afterUid]; null for the top. */
    data class Move(val uid: Int, val afterUid: Int?) : PlaylistAction
    data class SetTemp(val uid: Int, val temp: Boolean) : PlaylistAction
    data object Shuffle : PlaylistAction
    data object Clear : PlaylistAction
    data object ToggleLock : PlaylistAction
}

/** A poll to open, as the website's poll menu has it. */
data class NewPoll(
    val title: String,
    val options: List<String>,
    /** Its results hidden until it closes. */
    val hideResults: Boolean = false,
    /** A vote still counts once its voter leaves. */
    val keepVotes: Boolean = false,
    /** Closes by itself after this many seconds; null to stay open. */
    val timeoutSeconds: Int? = null
)

/**
 * What cytu.be's own page sends for each moderator action (js_util.js's
 * user menu, playlist buttons and poll menu; js_ui.js), so the server takes
 * the app's exactly as it takes the website's.
 */
object ModRequests {
    fun kick(name: String, reason: String) = "/kick $name $reason"
    fun mute(name: String) = "/mute $name"
    fun shadowMute(name: String) = "/smute $name"
    fun unmute(name: String) = "/unmute $name"
    fun ban(name: String, reason: String) = "/ban $name $reason"
    /** The server reads a first word "range" or "wrange" as banning a
     *  whole range of addresses, so a reason starting so is quoted. */
    fun ipBan(name: String, reason: String): String {
        val first = reason.substringBefore(' ')
        val safe = if (first == "range" || first == "wrange") "\"$reason\"" else reason
        return "/ipban $name $safe"
    }
    const val CLEAR_CHAT = "/clear"

    /**
     * A chat line as the website sends it from someone of [rank]: with their
     * rank as its "modflair" (their name in their rank's colour) when they
     * wear the mod hat ([modHat]), or when it starts "/m ", which is taken
     * off. Moderators and up only: the flair is null for everyone else,
     * whose line goes as it is.
     */
    fun withModHat(text: String, rank: Double, modHat: Boolean): Pair<String, Int?> {
        if (rank < Ranks.MODERATOR) return text to null
        val flair = rank.toInt()
        return when {
            text.startsWith("/m ") -> text.substring(3) to flair
            modHat -> text to flair
            else -> text to null
        }
    }

    /** The chat command the website sends for [action]; null for one sent
     *  otherwise (the leader). */
    fun command(action: PersonAction): String? = when (action) {
        is PersonAction.Leader, is PersonAction.SetRank -> null
        is PersonAction.Kick -> kick(action.name, action.reason)
        is PersonAction.Mute -> mute(action.name)
        is PersonAction.ShadowMute -> shadowMute(action.name)
        is PersonAction.Unmute -> unmute(action.name)
        is PersonAction.Ban -> if (action.byIp) ipBan(action.name, action.reason) else ban(action.name, action.reason)
    }

    /** Gives [name] the leader; "" takes it from whoever has it. */
    fun assignLeader(name: String): JSONObject = JSONObject().put("name", name)

    /** Moves item [uid] to after item [afterUid]; null for the top. */
    fun move(uid: Int, afterUid: Int?): JSONObject =
        JSONObject().put("from", uid).put("after", afterUid ?: "prepend")

    fun setTemp(uid: Int, temp: Boolean): JSONObject = JSONObject().put("uid", uid).put("temp", temp)

    fun setRank(name: String, rank: Int): JSONObject = JSONObject().put("name", name).put("rank", rank)

    fun unban(id: Int, name: String): JSONObject = JSONObject().put("id", id).put("name", name)

    fun setMotd(motd: String): JSONObject = JSONObject().put("motd", motd)

    fun newPoll(poll: NewPoll): JSONObject = JSONObject().apply {
        put("title", poll.title)
        put("opts", JSONArray(poll.options))
        put("obscured", poll.hideResults)
        put("retainVotes", poll.keepVotes)
        poll.timeoutSeconds?.let { put("timeout", it) }
    }

    /**
     * A poll's timeout as the website reads it: seconds ("90"), minutes and
     * seconds ("5:30"), or hours, minutes and seconds ("1:00:00"). Null for
     * none (left blank); IllegalArgumentException for anything else.
     */
    fun pollTimeout(text: String): Int? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val parts = t.split(':')
        require(parts.size in 1..3 && parts.all { p -> p.isNotEmpty() && p.length <= 9 && p.all { it in '0'..'9' } }) {
            "Write it as seconds (90) or minutes:seconds (5:30)."
        }
        val n = parts.map { it.toLong() }
        val seconds = when (n.size) {
            1 -> n[0]
            2 -> n[0] * 60 + n[1]
            else -> n[0] * 3600 + n[1] * 60 + n[2]
        }
        require(seconds <= Int.MAX_VALUE) { "That's too long." }
        return seconds.toInt()
    }

    /** What went wrong, from the server's reply to newPoll ({error:
     *  {message}}); null when it opened. */
    fun replyError(reply: Any?): String? =
        (reply as? JSONObject)?.optJSONObject("error")?.let { e ->
            e.optString("message").ifBlank { "The server didn't open it." }
        }
}
