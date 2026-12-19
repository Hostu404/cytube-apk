package com.cytube.mobile.net

import org.json.JSONObject

/**
 * The channel's options, as the website's channel settings have them
 * (page "General" and "Admin" settings; js_util.js handleModPermissions):
 * each field shown as the website shows it, and a change sent as the
 * website sends it (js_ui.js): a switch as true or false, a text box as
 * typed, a time box as seconds, and the two antiflood numbers together.
 */
object ChannelOptions {
    enum class Kind {
        SWITCH,
        TEXT,
        /** Shown as HH:MM:SS, sent as seconds (the website's time boxes). */
        TIME,
        /** Shown as HH:MM:SS, sent as typed (the website's max video length). */
        TIME_TEXT,
        /** One of chat_antiflood_params' two numbers, sent with the other. */
        ANTIFLOOD
    }

    data class Field(
        val key: String,
        val label: String,
        val kind: Kind,
        /** Only for admins and up, as the website disables it below that. */
        val adminOnly: Boolean = false,
        val hint: String = ""
    )

    val FIELDS = listOf(
        Field("allow_voteskip", "Allow voteskip", Kind.SWITCH),
        Field("voteskip_ratio", "Voteskip ratio", Kind.TEXT, hint = "0.5"),
        Field("allow_dupes", "Allow duplicate videos on the playlist", Kind.SWITCH),
        Field("maxlength", "Max video length", Kind.TIME_TEXT, hint = "HH:MM:SS"),
        Field("playlist_max_duration_per_user", "Max total queue time per user", Kind.TIME, hint = "HH:MM:SS"),
        Field("afk_timeout", "Auto-AFK delay (seconds)", Kind.TEXT, hint = "0 (disabled)"),
        Field("enable_link_regex", "Convert URLs in chat to links", Kind.SWITCH),
        Field("chat_antiflood", "Throttle chat", Kind.SWITCH),
        Field("chat_antiflood_burst", "Messages allowed before throttling", Kind.ANTIFLOOD),
        Field("chat_antiflood_sustained", "Messages per second after that", Kind.ANTIFLOOD),
        Field("new_user_chat_delay", "Delay before new accounts can chat", Kind.TIME, hint = "0"),
        Field("new_user_chat_link_delay", "Delay before new accounts can post links", Kind.TIME, hint = "0"),
        Field("pagetitle", "Page title", Kind.TEXT, adminOnly = true),
        Field("password", "Password", Kind.TEXT, adminOnly = true, hint = "leave blank to disable"),
        Field("externalcss", "External CSS", Kind.TEXT, adminOnly = true, hint = "Stylesheet URL"),
        Field("externaljs", "External JavaScript", Kind.TEXT, adminOnly = true, hint = "Script URL"),
        Field("show_public", "List channel publicly", Kind.SWITCH, adminOnly = true),
        Field("torbanned", "Block connections from Tor", Kind.SWITCH, adminOnly = true),
        Field("block_anonymous_users", "Block anonymous users", Kind.SWITCH, adminOnly = true),
        Field("allow_ascii_control", "Allow ASCII control characters (e.g. newlines)", Kind.SWITCH, adminOnly = true),
        Field("playlist_max_per_user", "Maximum # of videos per user", Kind.TEXT, adminOnly = true)
    )

    /** What each field shows for the channel's options [o] (its channelOpts):
     *  a switch "true" or "false", the rest as the website fills its boxes. */
    fun valuesFrom(o: JSONObject): Map<String, String> {
        val antiflood = o.optJSONObject("chat_antiflood_params")
        return FIELDS.associate { f ->
            f.key to when (f.kind) {
                Kind.SWITCH -> o.optBoolean(f.key, false).toString()
                Kind.TIME, Kind.TIME_TEXT -> formatTime(o.optLong(f.key, 0L))
                Kind.ANTIFLOOD -> antiflood?.opt(f.key.removePrefix("chat_antiflood_"))?.let(::plain).orEmpty()
                // None as blank: a channel without a password has false.
                Kind.TEXT -> o.opt(f.key).let { v ->
                    if (v == null || v == JSONObject.NULL || v == false) "" else plain(v)
                }
            }
        }
    }

    /**
     * What to send for the fields changed from [before] to [after] (all of
     * them: what's unchanged as it was), each its
     * own setOptions, as the website sends each change; the two antiflood
     * numbers together. IllegalArgumentException, naming the field, for a
     * time that can't be read.
     */
    fun changes(before: Map<String, String>, after: Map<String, String>): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        var antiflood = false
        for (f in FIELDS) {
            val value = after[f.key] ?: continue
            if (value == before[f.key]) continue
            when (f.kind) {
                Kind.SWITCH -> out += JSONObject().put(f.key, value.toBoolean())
                Kind.TEXT, Kind.TIME_TEXT -> out += JSONObject().put(f.key, value)
                Kind.TIME -> {
                    val seconds = try {
                        ModRequests.pollTimeout(value)
                    } catch (e: IllegalArgumentException) {
                        null
                    } ?: throw IllegalArgumentException("${f.label}: write it as seconds or HH:MM:SS.")
                    out += JSONObject().put(f.key, seconds)
                }
                Kind.ANTIFLOOD -> antiflood = true
            }
        }
        if (antiflood) {
            out += JSONObject().put(
                "chat_antiflood_params",
                JSONObject()
                    .put("burst", after["chat_antiflood_burst"].orEmpty())
                    .put("sustained", after["chat_antiflood_sustained"].orEmpty())
            )
        }
        return out
    }

    /** [seconds] as the website shows a time: MM:SS, or HH:MM:SS from an hour. */
    fun formatTime(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = s % 3600 / 60
        val sec = s % 60
        fun two(n: Long) = n.toString().padStart(2, '0')
        return if (h == 0L) "${two(m)}:${two(sec)}" else "${two(h)}:${two(m)}:${two(sec)}"
    }

    /** A number as the website shows it: 0.5, and 5 not 5.0. */
    private fun plain(v: Any?): String = when (v) {
        null, JSONObject.NULL -> ""
        is Double -> if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else v.toString()
        else -> v.toString()
    }
}
