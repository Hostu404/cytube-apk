package com.cytube.mobile.net

import androidx.compose.runtime.Immutable

/**
 * What a channel's CSS adds to someone's name in chat: a cake on their
 * birthday, a crown, an emote (`.chat-msg-Name .username::after {content:
 * "🎂"}`, or a picture: `content: url(…)`, or a background picture on an
 * empty ::before), and the name the website shows instead where the CSS
 * hides theirs and puts text in its place (`.chat-msg-Name .username
 * {display: none}` with `.chat-msg-Name span:nth-child(2)::before
 * {content: "Other: "}`); and how it draws the name itself, a VIP's in
 * gold, or a glow or rainbow (`.chat-msg-Name .username {color: gold}`).
 *
 * Read from rules for one person's messages (.chat-msg-Name, as for hidden
 * messages, or everyone's whose name starts so), on the name (.username,
 * strong, or the name's span: span:nth-child(2) while the website shows
 * times, as it does unless told not to) or at the start of the line (the
 * message's own ::before). Pictures are https only and load as emotes do;
 * text is a few characters at most, without control characters.
 */
@Immutable
data class NameFlair(
    val before: List<FlairPart> = emptyList(),
    val after: List<FlairPart> = emptyList(),
    /** The name the website shows instead; null to show theirs. */
    val replacement: String? = null,
    /** How the name itself is drawn (its colour, a gradient, a glow, a
     *  colour or glow that changes); null for as usual. */
    val look: TextLook? = null,
    /** How the text of their messages is drawn (its colour, size, a
     *  glow): a channel's "vanity colours", or a bot's quieter lines. */
    val messageLook: TextLook? = null
)

@Immutable
sealed interface FlairPart {
    /** [color]: ARGB, null for the name's own. */
    data class Text(val text: String, val color: Int? = null) : FlairPart

    /** [aspect]: width over height where the CSS gives both, else null for
     *  the picture's own. */
    data class Picture(val url: String, val aspect: Float? = null) : FlairPart
}

/** Everyone's [NameFlair] in a channel's CSS. */
@Immutable
class NameFlairs internal constructor(
    private val byName: Map<String, NameFlair>,
    /** By the start of a name (div[class^="chat-msg-Bot"]), in the order to
     *  look. */
    private val byPrefix: List<Pair<String, NameFlair>>
) {
    fun forName(name: String): NameFlair? =
        byName[name] ?: byPrefix.firstOrNull { name.startsWith(it.first) }?.second

    /** These with [later]'s (a stylesheet after this one on the page) over
     *  them. */
    fun then(later: NameFlairs): NameFlairs = when {
        later.isEmpty() -> this
        isEmpty() -> later
        else -> NameFlairs(byName + later.byName, later.byPrefix + byPrefix)
    }

    private fun isEmpty() = byName.isEmpty() && byPrefix.isEmpty()

    override fun equals(other: Any?) = other is NameFlairs && byName == other.byName && byPrefix == other.byPrefix
    override fun hashCode() = byName.hashCode() * 31 + byPrefix.hashCode()

    companion object {
        val NONE = NameFlairs(emptyMap(), emptyList())
    }
}

/** Gathers one stylesheet's name flair, rule by rule, later ones winning. */
internal class NameFlairReader {
    private class Draft {
        var lineBefore: List<FlairPart>? = null
        var nameBefore: List<FlairPart>? = null
        var nameAfter: List<FlairPart>? = null
        var hidesName = false
        /** What the rules for the name itself say, later ones last. */
        var lookDecls: LinkedHashMap<String, String>? = null
        /** And those for their messages' text. */
        var messageDecls: LinkedHashMap<String, String>? = null
    }

    /** The user list's, by name: .userlist-Name and its ::before, ::after. */
    private val listByName = LinkedHashMap<String, Draft>()

    private val byName = LinkedHashMap<String, Draft>()
    private val byPrefix = LinkedHashMap<String, Draft>()

    fun add(selector: String, decls: Map<String, String>) {
        val m = FLAIR.matchEntire(selector)
        if (m != null) {
            val parts = flairParts(decls) ?: return
            val draft = draftFor(m.groupValues[1], m.groupValues[2]) ?: return
            val onName = m.groupValues[3].isNotEmpty()
            when {
                // After the whole message: nowhere near the name.
                m.groupValues[4] == "after" -> if (onName) draft.nameAfter = parts
                onName -> draft.nameBefore = parts
                else -> draft.lineBefore = parts
            }
            return
        }
        if (decls["display"] == "none") {
            HIDDEN_NAME.matchEntire(selector)?.let { h -> draftFor(h.groupValues[1], "")?.hidesName = true }
        }
        NAME_LOOK.matchEntire(selector)?.let { l ->
            val draft = draftFor(l.groupValues[1], l.groupValues[2]) ?: return
            val into = draft.lookDecls ?: LinkedHashMap<String, String>().also { draft.lookDecls = it }
            moveIn(into, decls)
            return
        }
        MESSAGE_LOOK.matchEntire(selector)?.let { m ->
            val draft = draftFor(m.groupValues[1], m.groupValues[2]) ?: return
            val into = draft.messageDecls ?: LinkedHashMap<String, String>().also { draft.messageDecls = it }
            moveIn(into, decls)
            return
        }
        USER_LIST_NAME.matchEntire(selector)?.let { u ->
            val name = u.groupValues[1]
            val draft = listByName[name] ?: if (listByName.size < MAX_FLAIR_NAMES) Draft().also { listByName[name] = it } else return
            when (u.groupValues[2]) {
                "before" -> flairParts(decls)?.let { draft.nameBefore = it }
                "after" -> flairParts(decls)?.let { draft.nameAfter = it }
                else -> moveIn(draft.lookDecls ?: LinkedHashMap<String, String>().also { draft.lookDecls = it }, decls)
            }
        }
    }

    /** [decls] into [into], each moved to the end, so a later shorthand or
     *  longhand is the later one. */
    private fun moveIn(into: LinkedHashMap<String, String>, decls: Map<String, String>) {
        for ((prop, value) in decls) { into.remove(prop); into[prop] = value }
    }

    /** The user list's flair and looks, read as [read]'s. */
    fun readUserList(lookOf: (Map<String, String>) -> TextLook? = { null }): NameFlairs {
        val names = HashMap<String, NameFlair>()
        for ((name, draft) in listByName) flairOf(draft, lookOf)?.let { names[name] = it }
        return if (names.isEmpty()) NameFlairs.NONE else NameFlairs(names, emptyList())
    }

    private fun draftFor(name: String, prefix: String): Draft? = when {
        name.isNotEmpty() -> byName[name] ?: if (byName.size < MAX_FLAIR_NAMES) Draft().also { byName[name] = it } else null
        prefix.isNotEmpty() -> byPrefix[prefix] ?: if (byPrefix.size < MAX_FLAIR_NAMES) Draft().also { byPrefix[prefix] = it } else null
        else -> null
    }

    /** [lookOf] reads the rules for a name itself as a TextLook, as the
     *  stylesheet's own text looks are read. */
    fun read(lookOf: (Map<String, String>) -> TextLook? = { null }): NameFlairs {
        val names = HashMap<String, NameFlair>()
        for ((name, draft) in byName) flairOf(draft, lookOf)?.let { names[name] = it }
        // Longest first: the most particular one wins, as the later, more
        // specific rule would.
        val prefixes = byPrefix.entries.sortedByDescending { it.key.length }
            .mapNotNull { (prefix, draft) -> flairOf(draft, lookOf)?.let { prefix to it } }
        return if (names.isEmpty() && prefixes.isEmpty()) NameFlairs.NONE else NameFlairs(names, prefixes)
    }

    private fun flairOf(d: Draft, lookOf: (Map<String, String>) -> TextLook?): NameFlair? {
        val look = d.lookDecls?.let(lookOf)
        val messageLook = d.messageDecls?.let(lookOf)
        // The app puts its own space between a name and its flair.
        fun trimmed(parts: List<FlairPart>) = parts.mapNotNull { p ->
            if (p is FlairPart.Text) p.text.trim().takeIf { it.isNotEmpty() }?.let { p.copy(text = it) } else p
        }
        val before = trimmed(d.lineBefore.orEmpty() + d.nameBefore.orEmpty())
        val after = trimmed(d.nameAfter.orEmpty())
        if (d.hidesName) {
            // The website shows what's written round the hidden name in its
            // place ("Other: ", as the name is written there itself).
            val text = (before + after).filterIsInstance<FlairPart.Text>().joinToString("") { it.text }
                .trim().removeSuffix(":").trim()
            if (text.isNotEmpty()) {
                return NameFlair(
                    before = before.filterIsInstance<FlairPart.Picture>(),
                    after = after.filterIsInstance<FlairPart.Picture>(),
                    replacement = text.take(MAX_FLAIR_TEXT),
                    look = look,
                    messageLook = messageLook
                )
            }
        }
        if (before.isEmpty() && after.isEmpty() && look == null && messageLook == null) return null
        return NameFlair(before, after, look = look, messageLook = messageLook)
    }
}

/**
 * One person's (group 1) or everyone's whose name starts so (group 2)
 * messages: on the name (group 3: .username, strong, the name's span) or
 * the line itself; ::before or ::after (group 4).
 */
private val FLAIR = Regex(
    """^$MESSAGE""" +
        """((?:[ >](?:span(?::nth-child\(2\)|:nth-of-type\(2\))?[ >])?(?:strong\.username|\.username|strong)""" +
        """|[ >]span:nth-(?:child|of-type)\(2\))?)""" +
        """::?(before|after)$"""
)

/** The name in one person's messages (group 1), or everyone's whose name
 *  starts so (group 2): .chat-msg-Name .username, its strong, or its span
 *  (span:nth-child(2), while the website shows times). */
private val NAME_LOOK = Regex(
    """^$MESSAGE""" +
        """(?:[ >](?:span(?::nth-child\(2\)|:nth-of-type\(2\))?[ >])?(?:strong\.username|\.username|strong)""" +
        """|[ >]span:nth-(?:child|of-type)\(2\))$"""
)

/** The name in one person's messages, hidden: .chat-msg-Name .username. */
private val HIDDEN_NAME = Regex(
    """^(?:#messagebuffer[ >])?(?:div)?\.chat-msg-([^\s.:#\[\]>+~(),"]+)(?::not\(\.consecutive\))?[ >](?:span[ >])?(?:strong\.username|\.username|strong)$"""
)

/** One person's messages (group 1), or everyone's whose name starts so
 *  (group 2); the first of a run of them too (:not(.consecutive), as
 *  community scripts mark the rest), which is where the app shows a name. */
private const val MESSAGE =
    """(?:#messagebuffer[ >])?(?:div)?(?:\.chat-msg-([^\s.:#\[\]>+~(),"]+)|\[class\^="chat-msg-([^"]+)"])(?::not\(\.consecutive\))?"""

/** Their messages themselves (.chat-msg-Name), or the text of them (the
 *  message's span: span:nth-child(3), while the website shows times, or
 *  span:last-child). */
private val MESSAGE_LOOK = Regex(
    """^$MESSAGE(?:[ >]span:(?:nth-child\(3\)|nth-of-type\(3\)|last-child|last-of-type))?$"""
)

/** Someone in the user list (group 1), by the class community scripts give
 *  them there (.userlist-Name, its rank's class with it or not), or its
 *  ::before or ::after (group 2). */
private val USER_LIST_NAME = Regex(
    """^(?:#userlist[ >])?(?:(?:div|span)?\.userlist_item[ >])?(?:div|span)?\.userlist-([^\s.:#\[\]>+~(),"]+)(?:\.userlist_\w+)?(?:::?(before|after))?$"""
)

private const val MAX_FLAIR_NAMES = 500
private const val MAX_FLAIR_PARTS = 4
private const val MAX_FLAIR_TEXT = 32

/** What a ::before or ::after rule puts there; empty for nothing (content:
 *  none, or display: none); null where it doesn't say (no content), which
 *  leaves it as it was. */
private fun flairParts(decls: Map<String, String>): List<FlairPart>? {
    if (decls["display"] == "none") return emptyList()
    val content = decls["content"] ?: return null
    val color = decls["color"]?.let(::cssColor)
    val parts = contentParts(content, color) ?: return emptyList()
    if (parts.any { it is FlairPart.Picture || (it as FlairPart.Text).text.isNotBlank() }) return parts
    // content: "" and a picture behind it, sized by the box.
    val background = decls["background-image"] ?: decls["background"] ?: return emptyList()
    val url = URL_IN.find(background)?.groupValues?.get(1)?.let(::flairPictureUrl) ?: return emptyList()
    val width = decls["width"]?.let(::pxValue)
    val height = decls["height"]?.let(::pxValue)
    val aspect = if (width != null && height != null && width > 0f && height > 0f) (width / height).coerceIn(0.2f, 6f) else null
    return listOf(FlairPart.Picture(url, aspect))
}

/** content's strings (with their escapes, \1F382 and the like) and url()
 *  pictures; null for none or normal. */
private fun contentParts(value: String, color: Int?): List<FlairPart>? {
    val v = value.trim()
    if (v.equals("none", ignoreCase = true) || v.equals("normal", ignoreCase = true)) return null
    val parts = ArrayList<FlairPart>()
    var i = 0
    while (i < v.length && parts.size < MAX_FLAIR_PARTS) {
        val c = v[i]
        when {
            c == '"' || c == '\'' -> {
                val text = StringBuilder()
                var j = i + 1
                while (j < v.length && v[j] != c) {
                    if (v[j] == '\\' && j + 1 < v.length) {
                        var k = j + 1
                        var code = 0
                        while (k < v.length && k - j <= 6 && v[k].isHexDigit()) {
                            code = code * 16 + Character.digit(v[k], 16)
                            k++
                        }
                        if (k > j + 1) {
                            if (k < v.length && v[k].isWhitespace()) k++
                            if (code in 1..0x10FFFF && code !in 0xD800..0xDFFF) text.appendCodePoint(code)
                            j = k
                        } else {
                            if (v[j + 1] != '\n') text.append(v[j + 1])
                            j += 2
                        }
                        continue
                    }
                    text.append(v[j])
                    j++
                }
                cleanText(text.toString())?.let { t ->
                    val last = parts.lastOrNull()
                    if (last is FlairPart.Text) parts[parts.lastIndex] = last.copy(text = (last.text + t).take(MAX_FLAIR_TEXT))
                    else parts += FlairPart.Text(t.take(MAX_FLAIR_TEXT), color)
                }
                i = j + 1
            }
            v.regionMatches(i, "url(", 0, 4, ignoreCase = true) -> {
                // Quoted, the address can have brackets in it.
                var j = i + 4
                while (j < v.length && v[j].isWhitespace()) j++
                val raw: String
                if (j < v.length && (v[j] == '"' || v[j] == '\'')) {
                    val end = v.indexOf(v[j], j + 1)
                    if (end < 0) break
                    raw = v.substring(j + 1, end)
                    j = v.indexOf(')', end).takeIf { it >= 0 } ?: v.length
                } else {
                    val end = v.indexOf(')', j)
                    if (end < 0) break
                    raw = v.substring(j, end)
                    j = end
                }
                flairPictureUrl(raw)?.let { parts += FlairPart.Picture(it) }
                i = j + 1
            }
            c.isLetter() -> {
                // attr(), counter(), open-quote and the like: nothing shown.
                var j = i
                while (j < v.length && (v[j].isLetterOrDigit() || v[j] == '-')) j++
                i = if (j < v.length && v[j] == '(') (v.indexOf(')', j).takeIf { it >= 0 } ?: v.length) + 1 else j
            }
            else -> i++
        }
    }
    return parts
}

private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** [s] without control characters or ones that turn text round (bidi
 *  overrides), so flair can't jumble the line; null if nothing's left. */
private fun cleanText(s: String): String? {
    val out = StringBuilder(s.length)
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        val type = Character.getType(cp)
        val bidi = cp in 0x202A..0x202E || cp in 0x2066..0x2069 || cp == 0x200E || cp == 0x200F || cp == 0x061C
        if (type != Character.CONTROL.toInt() && !bidi) out.appendCodePoint(if (cp == '\n'.code) ' '.code else cp)
        i += Character.charCount(cp)
    }
    return out.toString().takeIf { it.isNotEmpty() }
}

/** A flair picture's address: https only (an http one is fetched over
 *  https, as the website's browser would); nothing else is loaded. */
private fun flairPictureUrl(raw: String): String? {
    val url = resolveMediaUrl(raw.trim().trim('"', '\'').trim())
    return url.takeIf { it.startsWith("https://", ignoreCase = true) && it.length <= 2_000 }
}

private val URL_IN = Regex("""url\(\s*['"]?([^'")]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
private val PX = Regex("""^(\d+(?:\.\d+)?)px$""")

private fun pxValue(value: String): Float? = PX.matchEntire(value.trim().lowercase())?.groupValues?.get(1)?.toFloatOrNull()
