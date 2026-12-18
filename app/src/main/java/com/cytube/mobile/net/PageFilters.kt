package com.cytube.mobile.net

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/*
 * Colour filters a channel's CSS puts over its chat: the whole page turned
 * black and white for an event (body {filter: grayscale(1)}), or only the
 * chat (#messagebuffer {filter: saturate(0)}), and back again when the CSS
 * changes back. A moderator saving the CSS sends it to everyone in the
 * channel at once (channelCSSJS), so the app follows along as the website
 * does.
 *
 * Which rules reach the chat is worked out against CyTube's own channel page
 * ([PAGE]: html down to a chat message, and to a name in the user list), in
 * the cascade's order (!important, then specificity, then the later rule),
 * so a rule for another part of the page, for one person's messages, or for
 * a moment (:hover) leaves the chat alone, and a later `filter: none` undoes
 * an earlier filter, as on the page. Every rule of every channel is read
 * this way, not a list of known ones.
 *
 * Only colour is mirrored: grayscale, sepia, saturate and hue-rotate.
 * Brightness, contrast, invert, opacity, blur and the like could hide the
 * chat altogether, so they're left out, and a url() filter, which would load
 * an SVG, is never followed: reading CSS never loads anything.
 */

/** One sheet's say on the filter of each element of [PAGE] (by index): the
 *  declaration that wins there in it. */
@Immutable
class PageFilters internal constructor(internal val byElement: Map<Int, PageFilter>) {
    companion object {
        val NONE = PageFilters(emptyMap())
    }
}

/** A filter declaration as it reached an element: how strongly, and its
 *  colour matrix (null for `filter: none`, or for nothing mirrored). */
internal class PageFilter(val important: Boolean, val specificity: Int, val matrix: FloatArray?) {
    /** Whether this one wins over [other], coming after it. */
    fun beats(other: PageFilter): Boolean =
        if (important != other.important) important else specificity >= other.specificity
}

/**
 * What the chat's messages and the user list are drawn through, as 4x5
 * colour matrices (android.graphics.ColorMatrix's layout); null for nothing.
 * Lists, so that two are compared by their numbers.
 */
@Immutable
data class ChatFilters(val messages: List<Float>? = null, val userList: List<Float>? = null) {
    companion object {
        val NONE = ChatFilters()

        /** From each stylesheet's [PageFilters], in the order the page has
         *  them (the channel's own CSS last, so it wins a tie). */
        fun of(sheets: List<PageFilters>): ChatFilters {
            val winners = HashMap<Int, PageFilter>()
            for (sheet in sheets) {
                for ((element, filter) in sheet.byElement) {
                    val now = winners[element]
                    if (now == null || filter.beats(now)) winners[element] = filter
                }
            }
            if (winners.values.all { it.matrix == null }) return NONE
            return ChatFilters(through(MESSAGE_PATH, winners), through(USER_LIST_PATH, winners))
        }

        /** Each element's filter on [path] (outermost first) applied in
         *  turn: an element's to what's in it, the innermost first. */
        private fun through(path: IntArray, winners: Map<Int, PageFilter>): List<Float>? {
            var m: FloatArray? = null
            for (i in path.indices.reversed()) {
                val f = winners[path[i]]?.matrix ?: continue
                m = if (m == null) f else multiply(f, m)
            }
            return m?.takeIf { it.all(Float::isFinite) && !isIdentity(it) }?.toList()
        }

        private fun isIdentity(m: FloatArray): Boolean =
            m.indices.all { i -> abs(m[i] - IDENTITY[i]) < 1e-4f }

        private val IDENTITY = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }
}

/** Gathers one stylesheet's filter rules, in order, as it's read. */
internal class PageFilterReader {
    private val winners = HashMap<Int, PageFilter>()
    private var rules = 0

    /** A rule with [selectors] that sets `filter` (or -webkit-filter) to
     *  [value]. */
    fun add(selectors: List<String>, value: String, important: Boolean) {
        if (++rules > MAX_FILTER_RULES) return
        val parsed = filterMatrix(value) ?: return
        for (element in PAGE.indices) {
            // The rule reaches it as strongly as its most specific selector
            // that does.
            var best = -1
            for (selector in selectors) {
                val specificity = specificity(selector, element) ?: continue
                if (specificity > best) best = specificity
            }
            if (best < 0) continue
            val filter = PageFilter(important, best, parsed.matrix)
            val now = winners[element]
            if (now == null || filter.beats(now)) winners[element] = filter
        }
    }

    fun read(): PageFilters = if (winners.isEmpty()) PageFilters.NONE else PageFilters(HashMap(winners))
}

/** A filter value's colour matrix as far as it's mirrored (null in it for
 *  none: `none` itself, or only things that aren't mirrored); null for a
 *  value CSS would throw away, which leaves the filter as it was. */
private class FilterValue(val matrix: FloatArray?)

private fun filterMatrix(value: String): FilterValue? {
    val v = value.trim().lowercase()
    if (v in FILTER_KEYWORDS) return FilterValue(null)
    val fns = functions(v)
    if (fns.isEmpty() || fns.any { it.name !in FILTER_FUNCTIONS }) return null
    var m: FloatArray? = null
    for (fn in fns) {
        val arg = fn.args.firstOrNull()
        val f = when (fn.name) {
            "grayscale" -> grayscale((arg?.amount() ?: 1f).coerceIn(0f, 1f))
            "sepia" -> sepia((arg?.amount() ?: 1f).coerceIn(0f, 1f))
            "saturate" -> saturate((arg?.amount() ?: 1f).coerceIn(0f, MAX_SATURATE))
            "hue-rotate" -> (arg?.degrees() ?: 0f).takeIf { it.isFinite() }?.let { hueRotate(it % 360f) }
            else -> null
        } ?: continue
        m = if (m == null) f else multiply(f, m)
    }
    return FilterValue(m?.takeIf { it.all(Float::isFinite) })
}

private val FILTER_KEYWORDS = setOf("none", "initial", "inherit", "unset", "revert", "revert-layer")
private val FILTER_FUNCTIONS = setOf(
    "grayscale", "sepia", "saturate", "hue-rotate", "invert", "brightness", "contrast",
    "opacity", "blur", "drop-shadow", "url"
)

/** Saturation beyond this much would only make the chat harder to read. */
private const val MAX_SATURATE = 3f
private const val MAX_FILTER_RULES = 2_000
private const val MAX_COMPOUNDS = 12

// ---- CyTube's channel page, as far as the chat ----

/** An element of the channel page: its tag, id and classes (in order), and
 *  the index of the one it's in (-1 for none). [perSender]: a chat message,
 *  whose class is chat-msg-<who sent it>. */
private class PageElement(
    val tag: String,
    val id: String?,
    val classes: List<String>,
    val parent: Int,
    val perSender: Boolean = false
)

/** As cytu.be's channel page has them (templates/channel.pug, util.js'
 *  formatChatMessage and formatUserlistItem). Classes that vary (a user's
 *  rank class on their name, chat-shadow) aren't here, so only rules for
 *  everyone's reach them. */
private val PAGE = arrayOf(
    PageElement("html", null, emptyList(), -1),                                // 0
    PageElement("body", null, emptyList(), 0),                                 // 1
    PageElement("div", "wrap", emptyList(), 1),                                // 2
    PageElement("section", "mainpage", emptyList(), 2),                        // 3
    PageElement("div", null, listOf("container"), 3),                          // 4
    PageElement("div", "main", listOf("row"), 4),                              // 5
    PageElement("div", "chatwrap", listOf("col-lg-5", "col-md-5"), 5),         // 6
    PageElement("div", "messagebuffer", listOf("linewrap"), 6),                // 7
    PageElement("div", null, emptyList(), 7, perSender = true),                // 8: a message
    PageElement("span", null, emptyList(), 8),                                 // 9: its text
    PageElement("div", "userlist", emptyList(), 6),                            // 10
    PageElement("div", null, listOf("userlist_item"), 10),                     // 11: someone in it
    PageElement("span", null, emptyList(), 11)                                 // 12: their name
)

private val MESSAGE_PATH = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9)
private val USER_LIST_PATH = intArrayOf(0, 1, 2, 3, 4, 5, 6, 10, 11, 12)

/** The class a chat message's class starts with, the sender's name after. */
private const val MESSAGE_CLASS = "chat-msg-"

/**
 * The specificity with which [selector] (as normalizeSelector leaves it:
 * combinators with no spaces round them) reaches [PAGE]'s [element], or null
 * if it doesn't. A + or ~ (which sibling is next to it), an escape, or a
 * pseudo-class other than :root counts as not reaching it.
 */
private fun specificity(selector: String, element: Int): Int? {
    val (compounds, combinators) = splitSelector(selector) ?: return null
    if (compounds.size > MAX_COMPOUNDS) return null
    // Right to left, the last compound on the element itself; ancestors are
    // tried nearest first, and there are only a few, so this stays small.
    fun from(i: Int, el: Int): Int? {
        val own = compoundSpecificity(compounds[i], el) ?: return null
        if (i == 0) return own
        val parent = PAGE[el].parent
        return when (combinators[i - 1]) {
            '>' -> if (parent < 0) null else from(i - 1, parent)?.let { own + it }
            ' ' -> {
                var p = parent
                while (p >= 0) {
                    from(i - 1, p)?.let { return own + it }
                    p = PAGE[p].parent
                }
                null
            }
            else -> null
        }
    }
    return from(compounds.lastIndex, element)
}

/** "a b>c" -> [a, b, c] and [' ', '>']; null for one that can't be read. */
private fun splitSelector(s: String): Pair<List<String>, List<Char>>? {
    if (s.isEmpty() || '\\' in s) return null
    val compounds = ArrayList<String>()
    val combinators = ArrayList<Char>()
    val current = StringBuilder()
    var quote = 0.toChar()
    var bracket = false
    var parens = 0
    for (c in s) {
        when {
            quote != 0.toChar() -> { current.append(c); if (c == quote) quote = 0.toChar() }
            c == '"' || c == '\'' -> { quote = c; current.append(c) }
            c == '[' -> { bracket = true; current.append(c) }
            c == ']' -> { bracket = false; current.append(c) }
            c == '(' -> { parens++; current.append(c) }
            c == ')' -> { parens--; current.append(c) }
            !bracket && parens == 0 && (c == ' ' || c == '>' || c == '+' || c == '~') -> {
                if (current.isEmpty()) return null
                compounds += current.toString()
                combinators += c
                current.clear()
            }
            else -> current.append(c)
        }
    }
    if (current.isEmpty() || quote != 0.toChar() || bracket || parens != 0) return null
    compounds += current.toString()
    return compounds to combinators
}

/** The specificity of compound selector [c] (div#id.class[attr]:root) if it
 *  matches [PAGE]'s [index]: ids count 10000, classes, attributes and
 *  pseudo-classes 100, the tag 1. */
private fun compoundSpecificity(c: String, index: Int): Int? {
    val e = PAGE[index]
    var i = 0
    var specificity = 0
    if (c[0] == '*') {
        i = 1
    } else if (c[0].isLetter()) {
        val tag = ident(c, 0)
        if (!tag.equals(e.tag, ignoreCase = true)) return null
        specificity += 1
        i = tag.length
    }
    while (i < c.length) {
        when (c[i]) {
            '#' -> {
                val id = ident(c, i + 1)
                if (id.isEmpty() || id != e.id) return null
                specificity += 10_000
                i += 1 + id.length
            }
            '.' -> {
                val cls = ident(c, i + 1)
                if (cls.isEmpty() || cls !in e.classes) return null
                specificity += 100
                i += 1 + cls.length
            }
            '[' -> {
                val end = attributeEnd(c, i)
                if (end < 0 || !attributeHolds(c.substring(i + 1, end), e)) return null
                specificity += 100
                i = end + 1
            }
            ':' -> {
                // :root alone: anything else depends on the moment (:hover),
                // on where it is among its siblings, or is a pseudo-element.
                val name = ident(c, i + 1)
                if (name != "root" || index != 0) return null
                specificity += 100
                i += 1 + name.length
            }
            else -> return null
        }
    }
    return specificity
}

private fun ident(s: String, from: Int): String {
    var j = from
    while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '-' || s[j] == '_')) j++
    return s.substring(from, j)
}

/** The ] closing the attribute selector opening at [open], skipping quoted
 *  text; -1 for none. */
private fun attributeEnd(s: String, open: Int): Int {
    var quote = 0.toChar()
    for (j in open + 1 until s.length) {
        val c = s[j]
        when {
            quote != 0.toChar() -> if (c == quote) quote = 0.toChar()
            c == '"' || c == '\'' -> quote = c
            c == ']' -> return j
        }
    }
    return -1
}

private val ATTRIBUTE = Regex("""^([\w-]+)(?:([~^$*|]?=)(?:"([^"]*)"|'([^']*)'|([\w-]+))(?:\s+([is]))?)?$""")

/** Whether [body] (what's between [ and ]) holds for [e], and for every
 *  element like it: for a chat message, whoever sent it. */
private fun attributeHolds(body: String, e: PageElement): Boolean {
    val m = ATTRIBUTE.matchEntire(body.trim()) ?: return false
    val name = m.groupValues[1].lowercase()
    val op = m.groupValues[2]
    val ignoreCase = m.groupValues[6] == "i"
    var want = m.groups[3]?.value ?: m.groups[4]?.value ?: m.groupValues[5]
    if (name == "class" && e.perSender) {
        // "chat-msg-" and then a name, which could be anything.
        if (op.isEmpty()) return true
        if (ignoreCase) want = want.lowercase()
        return want.isNotEmpty() && when (op) {
            "^=" -> MESSAGE_CLASS.startsWith(want)
            "*=" -> MESSAGE_CLASS.contains(want)
            "|=" -> MESSAGE_CLASS.startsWith("$want-")
            else -> false
        }
    }
    var have = when (name) {
        "id" -> e.id
        "class" -> e.classes.takeIf { it.isNotEmpty() }?.joinToString(" ")
        else -> null
    } ?: return false
    if (op.isEmpty()) return true
    if (ignoreCase) { have = have.lowercase(); want = want.lowercase() }
    return when (op) {
        "=" -> have == want
        "~=" -> want.isNotEmpty() && want in have.split(' ')
        "^=" -> want.isNotEmpty() && have.startsWith(want)
        "$=" -> want.isNotEmpty() && have.endsWith(want)
        "*=" -> want.isNotEmpty() && have.contains(want)
        "|=" -> have == want || have.startsWith("$want-")
        else -> false
    }
}
