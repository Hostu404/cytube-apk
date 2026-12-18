package com.cytube.mobile.net

import androidx.compose.runtime.Immutable

/**
 * A channel's own limit on the emotes in a message. CyTube has none of its
 * own: a channel that wants one hides the emotes past it in its CSS, as
 * `.channel-emote:nth-of-type(n+6) {display: none}` does (the sixth on), or
 * `.channel-emote ~ .channel-emote ~ .channel-emote {display: none}` (the
 * third on), and the app follows that as the website does: by each emote's
 * place among what's beside it in the message. Without one, every emote in
 * a message shows.
 */
@Immutable
data class EmoteLimit(
    /** Whether it counts and hides only emotes (.channel-emote), or every
     *  picture (img). */
    val emotesOnly: Boolean,
    val counting: Counting,
    /** The first one hidden: its place, counted as [counting] says (1 for
     *  the first). */
    val from: Int
) {
    enum class Counting {
        /** Among the pictures beside it (nth-of-type). */
        OF_TYPE,
        /** Among everything beside it (nth-child). */
        CHILD,
        /** Among those like it before it (a chain of ~). */
        FOLLOWING,
        /** In a run of those like it, one straight after another (a chain
         *  of +). */
        ADJACENT
    }
}

/** At most this many limits are kept from one stylesheet. */
internal const val MAX_EMOTE_LIMITS = 20

/** Where chat's emotes are on the website, before the emote itself. */
private val LIMIT_SCOPE = Regex("""^(?:(?:html|body|#wrap|#mainpage|#main|#chatwrap|#messagebuffer|\.linewrap|div|span|p)[ >])+""")
private const val PICTURE = """(?:img\.channel-emote|\.channel-emote|img)"""
private val NTH_ON = Regex("""^($PICTURE):nth-(of-type|child)\(1?n\+(\d{1,4})\)$""")
private val NTH_THEN = Regex("""^$PICTURE:nth-(of-type|child)\((\d{1,4})\)~($PICTURE)$""")
private val NOT_FIRST = Regex("""^($PICTURE):not\(:nth-(of-type|child)\(-n\+(\d{1,4})\)\)$""")
private val CHAIN = Regex("""^$PICTURE(?:([~+])$PICTURE)+$""")

/** The limit a `display: none` rule's [selector] (as normalizeSelector
 *  leaves it) sets on chat's emotes, if it's one; null otherwise. Rules for
 *  one person's messages, or for somewhere else on the page (the emote
 *  list), aren't. */
internal fun emoteLimitOf(selector: String): EmoteLimit? {
    val rest = LIMIT_SCOPE.replaceFirst(selector, "")
    NTH_ON.matchEntire(rest)?.let { m ->
        return limit(m.groupValues[1], m.groupValues[2], m.groupValues[3].toInt())
    }
    NTH_THEN.matchEntire(rest)?.let { m ->
        return limit(m.groupValues[3], m.groupValues[1], m.groupValues[2].toInt() + 1)
    }
    NOT_FIRST.matchEntire(rest)?.let { m ->
        return limit(m.groupValues[1], m.groupValues[2], m.groupValues[3].toInt() + 1)
    }
    CHAIN.matchEntire(rest)?.let { m ->
        val parts = rest.split('~', '+')
        // All alike, joined all the same way: "a ~ a ~ a" is the third on.
        if (parts.distinct().size != 1 || ('~' in rest && '+' in rest)) return null
        val counting = if (m.groupValues[1] == "~") EmoteLimit.Counting.FOLLOWING else EmoteLimit.Counting.ADJACENT
        return EmoteLimit(emotesOnly = "channel-emote" in parts[0], counting = counting, from = parts.size)
    }
    return null
}

private fun limit(picture: String, counting: String, from: Int): EmoteLimit? {
    if (from < 1) return null
    return EmoteLimit(
        emotesOnly = "channel-emote" in picture,
        counting = if (counting == "child") EmoteLimit.Counting.CHILD else EmoteLimit.Counting.OF_TYPE,
        from = from
    )
}
