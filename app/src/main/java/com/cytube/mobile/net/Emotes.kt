package com.cytube.mobile.net

import androidx.compose.runtime.Immutable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Emote substitution, ported from the official client.
 *
 * CyTube does NOT substitute emotes server-side: src/channel/chat.js has no
 * emote code at all. The server sends the message text as-is and every
 * client turns emote names into <img> itself, in www/js/util.js
 * execEmotes(), called from the chatMsg handler at util.js:1508. So a
 * message arrives with no emote <img> tags in it; this adds them.
 *
 * Faithful port of loadEmotes() / execEmotesEfficient() / emoteToImg():
 *
 *  - each emote is {name, image, source}; `source` is a JavaScript regex string
 *    compiled with the "gi" flags, and the replacement is '$1' + img, so the
 *    pattern is expected to capture a leading boundary in group 1
 *  - emotes whose name contains whitespace cannot be hashmapped, so they keep
 *    the regex path ("badEmotes" in the original). The pattern for each is
 *    built here from its name ([spacedPattern]) rather than taken from
 *    `source`: the server only ever sends one made from the name the same way
 *    (src/channel/emotes.js validateEmote), so it's the same pattern, and no
 *    pattern from outside the app is ever run
 *  - everything else is matched by splitting on non-whitespace runs and looking
 *    the token up in a map keyed by the HTML-sanitized name
 *
 * Tokens that match nothing are left alone, which is what makes unknown emotes
 * fall through as ordinary text.
 */
// Every property is a val set once in the private constructor, and every
// "mutation" (withUpdated/withRenamed/withRemoved) returns a new instance —
// genuinely immutable, but the compiler can't prove it from List/Map fields.
// @Immutable lets composables taking an EmoteSet (ChatPanel, ChatRow,
// NekoChatOverlay, the emote picker) skip recomposition when it's unchanged.
@Immutable
class EmoteSet private constructor(
    val all: List<Emote>,
    private val hashed: Map<String, Emote>,
    private val spaced: List<Pair<Regex, Emote>>,
    /** The channel's emote modifiers ("/reverse pepe"), from its CSS — see
     *  ChannelStyle. Kept with the emotes they act on, so everything that
     *  draws emotes gets them, and a change to either re-renders chat. */
    val effects: EmoteEffects = EmoteEffects.NONE
) {
    /** Different for every set ever built (sets are never changed in place),
     *  so a cache can tell them apart without holding on to old ones. */
    val id: Long = NEXT_ID.getAndIncrement()

    /** The folders the channel keeps its emote images in (see [folderOf]). */
    private val imageFolders: Set<String> by lazy { all.mapNotNullTo(HashSet()) { folderOf(it.image) } }

    /**
     * Whether [url] is in one of the folders the channel's emotes are kept
     * in: the channel's own image space, which its scripts use too (a
     * rolled Pokémon, say). Such a picture in chat is shown, where any other
     * is shown as its link (see ChatHtml).
     */
    fun inChannelImageFolder(url: String): Boolean {
        if (all.isEmpty()) return false
        val folder = folderOf(url) ?: return false
        return folder in imageFolders
    }

    /** Substitution is skipped entirely when there is nothing to substitute. */
    fun apply(message: String): String {
        if (all.isEmpty()) return message

        var out = message

        // Emotes with spaces in the name: regex path, replacement keeps group 1
        // (the space before the name, see spacedPattern).
        for ((regex, emote) in spaced) {
            out = regex.replace(out) { m -> m.groupValues[1] + imgTag(emote) }
        }

        if (hashed.isEmpty()) return out

        return TOKEN.replace(out) { m ->
            val emote = hashed[m.value]
            if (emote == null) m.value else imgTag(emote)
        }
    }

    /**
     * Does this message contain anything we would substitute? Cheap pre-check,
     * called on every incoming chat message. Scans tokens by index rather
     * than with a regex: a busy channel's messages are mostly a handful of
     * tokens with no emote in them, and this stops at the first hit.
     *
     * It really checks, spaced emotes included, rather than answering "yes"
     * whenever the channel has any spaced emote: a false "yes" costs a full
     * apply() on every message, which on a busy channel with thousands of
     * emotes is a steady load.
     */
    fun mightMatch(message: String): Boolean {
        if (all.isEmpty()) return false
        if (spaced.any { (regex, _) -> regex.containsMatchIn(message) }) return true
        if (hashed.isEmpty()) return false
        // Split where apply() splits (TOKEN), or this and apply() disagree
        // about where a word ends: Kotlin's isWhitespace() counted a
        // non-breaking space as a space, TOKEN didn't, so an emote followed
        // by one was found here and then never substituted.
        var start = 0
        val len = message.length
        while (start < len) {
            while (start < len && isEmoteSpace(message[start])) start++
            if (start >= len) break
            var end = start
            while (end < len && !isEmoteSpace(message[end])) end++
            if (hashed.containsKey(message.substring(start, end))) return true
            start = end
        }
        return false
    }

    /**
     * The emotes [line] will show once it's sent, each once: what you're
     * sending, as typed. It reaches everyone escaped, as the names here are
     * kept, so it's escaped the same way first; then its words are looked up
     * by name, in the order they come, and the few names with spaces found
     * by their patterns, just as [apply] will find them.
     */
    fun usedIn(line: String): List<Emote> {
        if (all.isEmpty() || line.isBlank()) return emptyList()
        val text = sanitize(line)
        val found = LinkedHashSet<Emote>()
        if (hashed.isNotEmpty()) for (word in TOKEN.findAll(text)) hashed[word.value]?.let(found::add)
        for ((regex, emote) in spaced) if (regex.containsMatchIn(text)) found += emote
        return found.toList()
    }

    fun withUpdated(emote: Emote): EmoteSet =
        from(all.filterNot { it.name == emote.name } + emote, effects)

    fun withRenamed(oldName: String, emote: Emote): EmoteSet =
        from(all.filterNot { it.name == oldName || it.name == emote.name } + emote, effects)

    fun withRemoved(name: String): EmoteSet =
        from(all.filterNot { it.name == name }, effects)

    /** The same emotes with the channel's modifiers [effects]. */
    fun withEffects(effects: EmoteEffects): EmoteSet =
        if (effects === this.effects) this else EmoteSet(all, hashed, spaced, effects)

    companion object {
        private val NEXT_ID = java.util.concurrent.atomic.AtomicLong(1)
        val EMPTY = EmoteSet(emptyList(), emptyMap(), emptyList())

        /** A run of anything but whitespace, as the website's own
         *  `/[^\s]+/g` finds one (see [EMOTE_SPACES]). */
        private val TOKEN = Regex("[^$EMOTE_SPACES]+")

        /**
         * Image hosts anyone can upload to, whose folders ("attachments",
         * "emote") hold everyone's pictures, not one channel's: a channel
         * keeping its emotes there doesn't make every picture from there its
         * own. Matched with their subdomains.
         */
        private val PUBLIC_UPLOAD_HOSTS = listOf(
            "discordapp.com", "discordapp.net", "discord.com",
            "imgur.com", "catbox.moe", "ibb.co", "postimg.cc", "gyazo.com",
            "redd.it", "redditmedia.com", "twimg.com", "tenor.com", "giphy.com",
            // GitHub's upload hosts; raw.githubusercontent.com is left out,
            // as its first folder there is one account's own.
            "googleusercontent.com", "user-images.githubusercontent.com",
            "private-user-images.githubusercontent.com", "github.com",
            "7tv.app", "betterttv.net", "frankerfacez.com", "jtvnw.net",
            "tumblr.com", "pinimg.com", "fbcdn.net", "cdninstagram.com"
        )

        private fun isPublicUploadHost(host: String): Boolean {
            val h = host.lowercase()
            return PUBLIC_UPLOAD_HOSTS.any { h == it || h.endsWith(".$it") }
        }

        /**
         * "host/first-folder" for an https image address, e.g.
         * "anax.feralhosting.com/tetr4" for .../tetr4/v4c-assets/x.gif: on a
         * shared host, the folder that's one person's own. Null for an image
         * straight under the host ("i.imgur.com/abc.gif"), where that first
         * part is the file itself, not a folder: the whole host is anyone's.
         */
        private fun folderOf(url: String): String? {
            val parsed = url.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps) return null
            if (isPublicUploadHost(parsed.host)) return null
            val segments = parsed.pathSegments
            if (segments.size < 2 || segments[0].isBlank()) return null
            return parsed.host.lowercase() + "/" + segments[0]
        }
        /** Whitespace as the website means it when it sorts out names that
         *  can't be looked up word by word (`/\s/` in loadEmotes). */
        private val WHITESPACE = Regex("[$EMOTE_SPACES]")

        fun from(emotes: List<Emote>, effects: EmoteEffects = EmoteEffects.NONE): EmoteSet {
            // Each name once, and only emotes that can be shown. CyTube's
            // "import emotes" takes a channel's list as given, so the same
            // emote can be in it twice, and the emote sheet (which keys its
            // tiles on them) couldn't be opened. The later one of a name wins
            // (in the earlier's place), as it does for chat below. One with
            // no name, or whose image address was refused (see
            // resolveMediaUrl), has nothing to show.
            val byName = LinkedHashMap<String, Emote>(emotes.size)
            for (e in emotes) if (e.name.isNotBlank() && e.image.isNotBlank()) byName[e.name] = e
            if (byName.isEmpty()) return if (effects === EmoteEffects.NONE) EMPTY else EmoteSet(emptyList(), emptyMap(), emptyList(), effects)
            val all = byName.values.toList()

            val hashed = HashMap<String, Emote>(all.size)
            val spaced = ArrayList<Pair<Regex, Emote>>()

            for (e in all) {
                if (e.name.contains(WHITESPACE)) {
                    // Cannot be hashmapped: matched by its pattern instead.
                    spaced.add(spacedPattern(e.name) to e)
                } else {
                    hashed[sanitize(e.name)] = e
                }
            }
            return EmoteSet(all, hashed, spaced, effects)
        }

        /**
         * The pattern for an emote whose name has a space in it: its name as
         * the message has it (escaped, see [sanitize]), at the start or after
         * a space, and at the end or before one, in any case. The pattern the
         * server sends as the emote's `source` is this same one, made from
         * the name the same way (src/channel/emotes.js validateEmote:
         * `(^|\s)` + the name, escaped, + `(?!\S)`, which the website runs with
         * "gi"), so it's built here instead of being taken from the server:
         * nothing in it is anyone's but the name's, and the name is only ever
         * matched as plain text, so no pattern can be slow to run.
         *
         * Group 1 is the space before the name (or nothing, at the start),
         * which [apply] keeps, as the website's '$1' does. A space here is
         * JavaScript's `\s` ([EMOTE_SPACES]), as everywhere in this file.
         */
        internal fun spacedPattern(name: String): Regex =
            Regex("(^|[$EMOTE_SPACES])" + Regex.escape(sanitize(name)) + "(?![^$EMOTE_SPACES])", RegexOption.IGNORE_CASE)

        /** Matches loadEmotes()'s sanitizeText, so map keys line up with the
            already-escaped message text the server sends. */
        private fun sanitize(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        private fun imgTag(e: Emote): String =
            """<img class="channel-emote" title="${sanitize(e.name)}" src="${sanitize(e.image)}">"""
    }
}

/**
 * The characters that separate one word from the next for emotes, as a
 * regex character class: exactly JavaScript's `\s`, which is what the
 * website's own emote code splits on (TAB, LF, VT, FF, CR, the space
 * separators — the non-breaking space among them — LS, PS and the BOM).
 * Java's `\s` leaves out the non-breaking space, and Kotlin's isWhitespace()
 * takes in more, so neither is used here: every split and test in this file
 * goes through this one definition (and [isEmoteSpace], its match).
 */
internal const val EMOTE_SPACES =
    """\t\n\x0B\f\r\x20\u00A0\u1680\u2000-\u200A\u2028\u2029\u202F\u205F\u3000\uFEFF"""

/** Whether [c] is one of [EMOTE_SPACES]. */
internal fun isEmoteSpace(c: Char): Boolean =
    c == ' ' || c in '\t'..'\r' || c == '\u00A0' || c == '\u1680' || c in '\u2000'..'\u200A' ||
        c == '\u2028' || c == '\u2029' || c == '\u202F' || c == '\u205F' || c == '\u3000' || c == '\uFEFF'
