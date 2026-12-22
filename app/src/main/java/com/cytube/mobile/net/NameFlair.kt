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

/**
 * Gathers name flair from the channel's rules, merged as the website's
 * cascade merges them: per property and per place (the name, its ::before
 * and ::after, the line's ::before, their messages' text), what's set most
 * strongly wins (!important, then the more specific selector, then the
 * later rule), whichever rules it came from; so a flair's picture in one
 * rule and its size in another still make one flair. Rules for everyone
 * whose name starts so ([class^="chat-msg-Bot"]) count towards each name
 * they reach: a person's own rule changes only what it sets.
 */
internal class NameFlairReader {
    /** One rule's say on one [slot] of a name: the [seq]th rule read. */
    private class Said(
        val seq: Int,
        val slot: Int,
        val decls: Map<String, String>,
        val important: Set<String>,
        val specificity: Int
    )

    private val byName = LinkedHashMap<String, MutableList<Said>>()
    private val byPrefix = LinkedHashMap<String, MutableList<Said>>()

    /** The user list's, by name: .userlist-Name and its ::before, ::after. */
    private val listByName = LinkedHashMap<String, MutableList<Said>>()
    private var seq = 0
    private var kept = 0

    /** A rule's [selector], with its [decls] ([important]: those of them
     *  that are !important). */
    fun add(selector: String, decls: Map<String, String>, important: Set<String> = emptySet()) {
        seq++
        val m = FLAIR.matchEntire(selector)
        if (m != null) {
            val onName = m.groupValues[3].isNotEmpty()
            val slot = when {
                // After the whole message: nowhere near the name.
                m.groupValues[4] == "after" -> if (onName) SLOT_AFTER else return
                onName -> SLOT_BEFORE
                else -> SLOT_LINE_BEFORE
            }
            keep(listFor(m.groupValues[1], m.groupValues[2]), slot, selector, decls, important)
            return
        }
        NAME_LOOK.matchEntire(selector)?.let { l ->
            keep(listFor(l.groupValues[1], l.groupValues[2]), SLOT_LOOK, selector, decls, important)
            return
        }
        MESSAGE_LOOK.matchEntire(selector)?.let { l ->
            keep(listFor(l.groupValues[1], l.groupValues[2]), SLOT_MESSAGE, selector, decls, important)
            return
        }
        USER_LIST_NAME.matchEntire(selector)?.let { u ->
            val name = u.groupValues[1]
            val list = listByName[name]
                ?: if (listByName.size < MAX_FLAIR_NAMES) ArrayList<Said>().also { listByName[name] = it } else null
            val slot = when (u.groupValues[2]) {
                "before" -> SLOT_BEFORE
                "after" -> SLOT_AFTER
                else -> SLOT_LOOK
            }
            keep(list, slot, selector, decls, important)
        }
    }

    private fun listFor(name: String, prefix: String): MutableList<Said>? = when {
        name.isNotEmpty() -> byName[name] ?: if (byName.size < MAX_FLAIR_NAMES) ArrayList<Said>().also { byName[name] = it } else null
        prefix.isNotEmpty() -> byPrefix[prefix] ?: if (byPrefix.size < MAX_FLAIR_NAMES) ArrayList<Said>().also { byPrefix[prefix] = it } else null
        else -> null
    }

    private fun keep(list: MutableList<Said>?, slot: Int, selector: String, decls: Map<String, String>, important: Set<String>) {
        if (list == null || kept >= MAX_FLAIR_RULES) return
        kept++
        list.add(Said(seq, slot, decls, important, selectorSpecificity(selector)))
    }

    /** [lookOf] reads the rules for a name itself as a TextLook, as the
     *  stylesheet's own text looks are read. */
    fun read(lookOf: (Map<String, String>) -> TextLook? = { null }): NameFlairs {
        val prefixes = byPrefix.keys.toList()
        val names = HashMap<String, NameFlair>()
        for ((name, own) in byName) {
            val reaching = prefixes.filter { name.startsWith(it) }
            val flair = flairOf(slots(own, reaching.map(byPrefix::getValue)), lookOf, hides = true)
            when {
                flair != null -> names[name] = flair
                // Their own rules undid all of everyone else's: still theirs,
                // so it stays undone.
                reaching.isNotEmpty() -> names[name] = NameFlair()
            }
        }
        // Longest first: the most particular one wins, as the later, more
        // specific rule would; each with the shorter ones' rules, which
        // reach the same names.
        val byStart = prefixes.sortedByDescending { it.length }.mapNotNull { p ->
            val shorter = prefixes.filter { it != p && p.startsWith(it) }.map(byPrefix::getValue)
            flairOf(slots(byPrefix.getValue(p), shorter), lookOf, hides = true)?.let { p to it }
        }
        return if (names.isEmpty() && byStart.isEmpty()) NameFlairs.NONE else NameFlairs(names, byStart)
    }

    /** The user list's flair and looks, read as [read]'s. */
    fun readUserList(lookOf: (Map<String, String>) -> TextLook? = { null }): NameFlairs {
        val names = HashMap<String, NameFlair>()
        for ((name, own) in listByName) flairOf(slots(own, emptyList()), lookOf, hides = false)?.let { names[name] = it }
        return if (names.isEmpty()) NameFlairs.NONE else NameFlairs(names, emptyList())
    }

    /** What [own] and [more] say, merged slot by slot as the cascade
     *  merges them. */
    private fun slots(own: List<Said>, more: List<List<Said>>): List<Map<String, String>> {
        val all = if (more.isEmpty()) own else (own + more.flatten()).sortedBy { it.seq }
        val decls = List(SLOTS) { LinkedHashMap<String, String>() }
        val ranks = List(SLOTS) { HashMap<String, Int>() }
        for (s in all) cascadeInto(decls[s.slot], ranks[s.slot], s.decls, s.important, s.specificity)
        return decls
    }

    private fun flairOf(
        slots: List<Map<String, String>>,
        lookOf: (Map<String, String>) -> TextLook?,
        hides: Boolean
    ): NameFlair? {
        val lookDecls = slots[SLOT_LOOK]
        val look = lookDecls.takeIf { it.isNotEmpty() }?.let(lookOf)
        val messageLook = slots[SLOT_MESSAGE].takeIf { it.isNotEmpty() }?.let(lookOf)
        // The app puts its own space between a name and its flair.
        fun trimmed(parts: List<FlairPart>) = parts.mapNotNull { p ->
            if (p is FlairPart.Text) p.text.trim().takeIf { it.isNotEmpty() }?.let { p.copy(text = it) } else p
        }
        fun partsOf(decls: Map<String, String>) = if (decls.isEmpty()) emptyList() else flairParts(decls).orEmpty()
        val before = trimmed(partsOf(slots[SLOT_LINE_BEFORE]) + partsOf(slots[SLOT_BEFORE]))
        val after = trimmed(partsOf(slots[SLOT_AFTER]))
        if (hides && lookDecls["display"]?.trim()?.lowercase() == "none") {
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

/** The places a rule can say something about a name (see NameFlairReader). */
private const val SLOT_LOOK = 0
private const val SLOT_MESSAGE = 1
private const val SLOT_BEFORE = 2
private const val SLOT_AFTER = 3
private const val SLOT_LINE_BEFORE = 4
private const val SLOTS = 5

/** Rules about names kept, all told. */
private const val MAX_FLAIR_RULES = 5_000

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

/** A url(…)'s address, read without ever going back over it (see CSS_URL in
 *  ChannelStyle.kt). */
private val URL_IN = Regex("""url\(\s*+['"]?+([^'")]++)['"]?+\s*+\)""", RegexOption.IGNORE_CASE)
private val PX = Regex("""^(\d+(?:\.\d+)?)px$""")

private fun pxValue(value: String): Float? = PX.matchEntire(value.trim().lowercase())?.groupValues?.get(1)?.toFloatOrNull()
