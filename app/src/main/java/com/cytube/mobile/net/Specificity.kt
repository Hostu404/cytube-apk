package com.cytube.mobile.net

/**
 * How strongly a rule's selector holds, as the browser ranks rules that set
 * the same thing: its ids, then its classes, attributes and pseudo-classes,
 * then its tags and pseudo-elements; the one with more of the first wins,
 * then of the second, then of the third, and only then the later rule. As
 * one number: ids count 10000, classes 100, tags 1 (each kind at most 99).
 * `:not()`, `:is()` and `:has()` count as their most specific argument,
 * `:where()` as nothing.
 */
internal fun selectorSpecificity(selector: String): Int {
    var ids = 0
    var classes = 0
    var tags = 0
    var i = 0
    val s = selector
    // Whether the next name starts a compound (so it's a tag).
    var compoundStart = true
    while (i < s.length) {
        val c = s[i]
        when {
            c == ' ' || c == '>' || c == '+' || c == '~' || c == ',' -> { compoundStart = true; i++ }
            c == '*' -> { compoundStart = false; i++ }
            c == '#' -> { ids++; i = skipName(s, i + 1); compoundStart = false }
            c == '.' -> { classes++; i = skipName(s, i + 1); compoundStart = false }
            c == '[' -> { classes++; i = skipBracket(s, i); compoundStart = false }
            c == ':' -> {
                compoundStart = false
                if (s.startsWith("::", i)) {
                    tags++
                    i = skipArgs(s, skipName(s, i + 2))
                } else {
                    val end = skipName(s, i + 1)
                    val name = s.substring(i + 1, end).lowercase()
                    if (end < s.length && s[end] == '(') {
                        val close = matchingParen(s, end)
                        val inner = s.substring(end + 1, close.coerceAtMost(s.length))
                        when (name) {
                            "where" -> Unit
                            "not", "is", "has", "matches", "any" -> {
                                val best = selectorList(inner).maxOfOrNull { selectorSpecificity(it.trim()) } ?: 0
                                ids += best / 10_000; classes += best / 100 % 100; tags += best % 100
                            }
                            else -> classes++
                        }
                        i = (close + 1).coerceAtMost(s.length)
                    } else {
                        // The old one-colon pseudo-elements count as tags.
                        if (name in LEGACY_PSEUDO_ELEMENTS) tags++ else classes++
                        i = end
                    }
                }
            }
            c.isLetter() || c == '_' || c == '-' -> {
                if (compoundStart) tags++
                compoundStart = false
                i = skipName(s, i)
            }
            else -> i++
        }
    }
    return ids.coerceAtMost(99) * 10_000 + classes.coerceAtMost(99) * 100 + tags.coerceAtMost(99)
}

/**
 * A selector list's selectors: split at its commas, but not those inside
 * `:is(…)`, `:not(…)` and the like, `[…]` or quotes.
 */
internal fun selectorList(list: String): List<String> {
    val out = ArrayList<String>()
    var depth = 0
    var bracket = false
    var quote = 0.toChar()
    var start = 0
    for (j in list.indices) {
        val c = list[j]
        when {
            quote != 0.toChar() -> if (c == quote) quote = 0.toChar()
            c == '"' || c == '\'' -> quote = c
            c == '[' -> bracket = true
            c == ']' -> bracket = false
            bracket -> Unit
            c == '(' -> depth++
            c == ')' -> if (depth > 0) depth--
            c == ',' && depth == 0 -> { out.add(list.substring(start, j)); start = j + 1 }
        }
    }
    out.add(list.substring(start))
    return out
}

/**
 * One value per key as the cascade leaves it: the one set most strongly
 * (!important, then the more specific selector, then the later rule). At
 * most [capacity] keys.
 */
internal class Cascaded<K>(private val capacity: Int) {
    private val values = LinkedHashMap<K, String>()
    private val ranks = HashMap<K, Int>()

    fun set(key: K, value: String, rank: Int) {
        val now = ranks[key]
        if (now == null && values.size >= capacity) return
        if (now != null && rank < now) return
        values[key] = value
        ranks[key] = rank
    }

    /** The keys whose value passes [test], in the order first set. */
    fun keysWhere(test: (String) -> Boolean): LinkedHashSet<K> =
        values.entries.filter { test(it.value) }.mapTo(LinkedHashSet()) { it.key }
}

/** An !important declaration's rank above any selector's. */
internal const val IMPORTANT_RANK = 1_000_000

private val LEGACY_PSEUDO_ELEMENTS = setOf("before", "after", "first-line", "first-letter")

private fun skipName(s: String, from: Int): Int {
    var j = from
    while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '-' || s[j] == '_' || s[j] == '\\')) j += if (s[j] == '\\') 2 else 1
    return j.coerceAtMost(s.length)
}

private fun skipArgs(s: String, from: Int): Int =
    if (from < s.length && s[from] == '(') (matchingParen(s, from) + 1).coerceAtMost(s.length) else from

private fun skipBracket(s: String, open: Int): Int {
    var quote = 0.toChar()
    for (j in open + 1 until s.length) {
        val c = s[j]
        when {
            quote != 0.toChar() -> if (c == quote) quote = 0.toChar()
            c == '"' || c == '\'' -> quote = c
            c == ']' -> return j + 1
        }
    }
    return s.length
}

private fun matchingParen(s: String, open: Int): Int {
    var depth = 0
    for (j in open until s.length) {
        when (s[j]) {
            '(' -> depth++
            ')' -> if (--depth == 0) return j
        }
    }
    return s.length
}
