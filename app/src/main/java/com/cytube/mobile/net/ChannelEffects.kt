package com.cytube.mobile.net

import android.content.Context
import android.util.Log
import com.cytube.mobile.di.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Extra CSS for channels, from channel-effects.json in the repo: a way to add
 * to or fix how channels' effects show without a new version of the app. The
 * file is a list of additions, each with the channel it's for ("all" for
 * every one), why it's there, when it was added and its CSS (lines of it):
 *
 *     {"channel": "somechannel", "why": "Its script sets its marquee moving,
 *      and the app never runs scripts.", "added": "2026-12-20",
 *      "css": [".marquee { position: relative }"]}
 *
 * The app reads the file at most twice a day, as it does youtube-clients.json,
 * keeping the last good copy on the phone, and adds the CSS (the additions for
 * every channel, then the channel's own, each in the file's order) after a
 * channel's stylesheets, read by the same code as theirs. So whatever that
 * code can draw, an addition can switch on.
 *
 * Only looks and motion are taken from it (see [lookAndMotionOnly]): nothing
 * in it can hide messages or pictures, place things over the page or load
 * anything, whatever it says.
 */
object ChannelEffects {

    private const val TAG = "CyTubeEffects"
    const val URL = "https://raw.githubusercontent.com/Hostu404/cytube-apk/main/channel-effects.json"
    private const val FILE_NAME = "channel-effects.json"
    private const val REFRESH_MS = 12 * 60 * 60_000L
    private const val RETRY_MS = 60 * 60_000L
    private const val MAX_BYTES = 256L * 1024
    private const val MAX_CSS_CHARS = 64 * 1024
    private const val MAX_EFFECTS = 1_000

    /** The file's CSS, taken in: for every channel, and by channel name
     *  (lower case). */
    data class Effects(val all: String = "", val channels: Map<String, String> = emptyMap()) {
        /** What to add after [channel]'s stylesheets; "" for nothing. */
        fun cssFor(channel: String): String {
            val own = channels[channel.lowercase()].orEmpty()
            return if (all.isEmpty()) own else if (own.isEmpty()) all else "$all\n$own"
        }
    }

    private val _current = MutableStateFlow(Effects())

    /** What the app has: the last good copy, until a newer one comes. */
    val current: StateFlow<Effects> = _current.asStateFlow()

    /** What to add after [channel]'s stylesheets (see [Effects.cssFor]). */
    fun cssFor(channel: String): String = _current.value.cssFor(channel)

    @Volatile private var saved: File? = null
    @Volatile private var nextLookAt = 0L
    private val looking = AtomicBoolean(false)

    /** As the app starts, off the main thread: the copy kept on the phone,
     *  then GitHub if it's due. */
    fun start(context: Context) {
        val file = File(context.filesDir, FILE_NAME)
        saved = file
        Graph.appScope.launch(Dispatchers.IO) {
            if (file.exists()) runCatching {
                parse(file.readText())?.let { _current.value = it }
                nextLookAt = file.lastModified() + REFRESH_MS
            }
            lookIfDue()
        }
    }

    /** Looks at GitHub if it's time, without waiting for it: as a channel's
     *  look is worked out, for an app left running for days. */
    fun refreshIfDue() {
        if (due(System.currentTimeMillis())) Graph.appScope.launch(Dispatchers.IO) { lookIfDue() }
    }

    /** Due, or the clock has gone back past a whole wait. */
    private fun due(now: Long): Boolean = now >= nextLookAt || nextLookAt - now > REFRESH_MS

    private fun lookIfDue() {
        val file = saved ?: return
        val now = System.currentTimeMillis()
        if (!due(now) || !looking.compareAndSet(false, true)) return
        try {
            val text = fetch()
            val effects = text?.let(::parse)
            if (text == null || effects == null) {
                if (text != null) Log.w(TAG, "channel-effects.json on GitHub doesn't check out; keeping what the app has")
                nextLookAt = now + RETRY_MS
                return
            }
            nextLookAt = now + REFRESH_MS
            _current.value = effects
            runCatching {
                val temp = File(file.path + ".new")
                temp.writeText(text)
                if (!temp.renameTo(file)) temp.delete()
            }
        } finally {
            looking.set(false)
        }
    }

    /** The file on GitHub, or null if it can't be had (offline, not there
     *  yet, too big). */
    private fun fetch(): String? = runCatching {
        Graph.http.newCall(Request.Builder().url(URL).build()).execute().use { r ->
            if (!r.isSuccessful) null else r.peekBody(MAX_BYTES + 1).string().takeIf { it.length <= MAX_BYTES }
        }
    }.getOrNull()

    /**
     * [text] taken in, or null if it isn't a good file: JSON whose "effects"
     * is a list of additions, each a "channel" (a name, or "all") and its
     * "css" (lines of it, or one string), kept to looks and motion. An
     * addition without either is skipped; "why", "added" and anything else
     * are for people.
     */
    internal fun parse(text: String): Effects? = runCatching {
        val list = JSONObject(text).getJSONArray("effects")
        val all = StringBuilder()
        val channels = LinkedHashMap<String, StringBuilder>()
        for (i in 0 until minOf(list.length(), MAX_EFFECTS)) {
            val effect = list.optJSONObject(i) ?: continue
            val channel = effect.optString("channel", "").trim()
            if (channel != "all" && !CHANNEL_NAME.matches(channel)) continue
            val lines = effect.optJSONArray("css")
            val raw = if (lines != null) (0 until lines.length()).joinToString("\n") { lines.optString(it, "") }
            else effect.optString("css", "")
            val css = lookAndMotionOnly(raw)
            if (css.isEmpty()) continue
            val into = if (channel == "all") all else channels.getOrPut(channel.lowercase()) { StringBuilder() }
            into.append(css)
        }
        Effects(all.toString(), channels.mapValues { it.value.toString() })
    }.getOrNull()

    /**
     * Of [css], only what changes how chat looks and moves: rules, and
     * @keyframes, with only the declarations in [LOOKS] (display as a box or a
     * line, position: relative), none with an address in it. Left out:
     * whatever hides (display: none, opacity, filters, sizes, a scale of
     * nothing), places things over the page, loads something (url(), @import)
     * or isn't a plain rule (other at-rules).
     */
    internal fun lookAndMotionOnly(css: String): String {
        val text = css.take(MAX_CSS_CHARS).replace(COMMENT, " ")
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val open = text.indexOf('{', i)
            if (open < 0) break
            // A statement before it (an @import ...;) is left out.
            val prelude = text.substring(i, open).substringAfterLast(';').substringAfterLast('}').trim()
            val close = matchingBrace(text, open)
            val body = text.substring(open + 1, close)
            when {
                KEYFRAMES.matches(prelude) -> {
                    val frames = StringBuilder()
                    var j = 0
                    while (j < body.length) {
                        val o = body.indexOf('{', j)
                        if (o < 0) break
                        val c = body.indexOf('}', o).let { if (it < 0) body.length else it }
                        val selector = body.substring(j, o).trim()
                        val decls = declarations(body.substring(o + 1, c), FRAME_LOOKS)
                        if (FRAME_SELECTOR.matches(selector) && decls.isNotEmpty()) frames.append(selector).append(" { ").append(decls).append(" } ")
                        j = c + 1
                    }
                    if (frames.isNotEmpty()) out.append(prelude).append(" { ").append(frames).append("}\n")
                }
                prelude.isEmpty() || prelude.startsWith("@") -> Unit
                else -> {
                    val decls = declarations(body, LOOKS)
                    if (decls.isNotEmpty()) out.append(prelude).append(" { ").append(decls).append(" }\n")
                }
            }
            i = close + 1
        }
        return out.toString()
    }

    /** Those of [body]'s declarations that are in [allowed], safe ones. */
    private fun declarations(body: String, allowed: Set<String>): String = body.split(';').mapNotNull { part ->
        val colon = part.indexOf(':')
        if (colon <= 0) return@mapNotNull null
        val property = part.substring(0, colon).trim().lowercase()
        val value = part.substring(colon + 1).trim()
        val bare = value.lowercase().replace(IMPORTANT, "").trim()
        val ok = when {
            value.isEmpty() || '\\' in value || "url(" in bare || "expression(" in bare -> false
            property !in allowed && !(allowed === LOOKS && ANIMATION.matches(property)) -> false
            property == "display" -> bare in DISPLAYS
            property == "position" -> bare == "relative"
            property == "color" || property == "background-color" -> "transparent" !in bare
            property.endsWith("transform") -> !NO_SCALE.containsMatchIn(bare)
            else -> true
        }
        if (ok) "$property: $value" else null
    }.joinToString("; ")

    private fun matchingBrace(text: String, open: Int): Int {
        var depth = 0
        for (j in open until text.length) {
            when (text[j]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return j
            }
        }
        return text.length
    }

    private val COMMENT = Regex("/\\*.*?(\\*/|$)", RegexOption.DOT_MATCHES_ALL)
    private val KEYFRAMES = Regex("@(-webkit-)?keyframes\\s+[\\w-]+", RegexOption.IGNORE_CASE)
    private val FRAME_SELECTOR = Regex("(?:from|to|\\d{1,3}(?:\\.\\d+)?%)(?:\\s*,\\s*(?:from|to|\\d{1,3}(?:\\.\\d+)?%))*", RegexOption.IGNORE_CASE)
    private val IMPORTANT = Regex("!\\s*important")
    private val ANIMATION = Regex("(-webkit-)?animation(-name|-duration|-delay|-timing-function|-iteration-count|-direction|-fill-mode)?")
    /** A transform that scales to nothing: scale(0), scaleX(0), scale(1, 0). */
    private val NO_SCALE = Regex("scale(?:x|y|z|3d)?\\(\\s*(?:[^,)]*,\\s*)*[-+]?0*(?:\\.0*)?\\s*[,)]")
    private val CHANNEL_NAME = Regex("[\\w-]{1,30}")
    private val DISPLAYS = setOf("inline", "inline-block", "block", "flex", "inline-flex")
    private val LOOKS = setOf(
        "transform", "-webkit-transform", "transform-origin", "-webkit-transform-origin",
        "display", "position", "left", "top", "right", "bottom",
        "color", "background-color", "text-shadow", "font-weight", "font-style", "font-variant",
        "font-family", "text-decoration", "text-transform"
    )
    /** In a keyframe: how it moves, and its colours. */
    private val FRAME_LOOKS = setOf(
        "transform", "-webkit-transform", "left", "top", "right", "bottom", "color", "text-shadow"
    )
}
