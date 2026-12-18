package com.cytube.mobile.net

/**
 * Settings a channel's script (Channel Settings > Edit > JavaScript) gives
 * the community scripts it loads, read from its text: the app never runs a
 * channel's script, only reads plain values written in it.
 */
object ChannelScript {

    /** How many emotes a message shows at most, as `window.EMOTESPERLINE`
     *  sets it for the scripts big channels load (v4c's, Nexus): 0 for none
     *  at all, null for no limit (unset, or -1 and below). Commented-out
     *  settings don't count. */
    fun emotesPerMessage(js: String): Int? {
        if ("EMOTESPERLINE" !in js) return null
        val text = BLOCK_COMMENT.replace(js.take(MAX_SCRIPT_CHARS), " ")
        var value: Int? = null
        for (line in text.lineSequence()) {
            // A setting is a statement of its own, as these scripts' own
            // instructions write it; the last one is the one that counts.
            EMOTES_PER_LINE.matchEntire(line.trim())?.let { value = it.groupValues[1].toIntOrNull() }
        }
        return value?.takeIf { it >= 0 }?.coerceAtMost(MAX_EMOTES)
    }

    private const val MAX_SCRIPT_CHARS = 500_000
    private const val MAX_EMOTES = 1_000
    private val BLOCK_COMMENT = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
    private val EMOTES_PER_LINE = Regex("""^(?:window\.)?EMOTESPERLINE\s*=\s*(-?\d{1,6})\s*;?\s*(?://.*)?$""")
}
