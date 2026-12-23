package com.cytube.mobile.ui.channel

import android.util.LruCache
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.StringAnnotation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.cytube.mobile.net.EmoteEffects
import com.cytube.mobile.net.EmoteLimit
import com.cytube.mobile.net.EmoteModifier
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.resolveMediaUrl
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.cytube.mobile.net.TextLook
import com.cytube.mobile.net.TextMotion
import com.cytube.mobile.net.TextShadow
import com.cytube.mobile.net.colorsOnly
import com.cytube.mobile.net.cssColor
import com.cytube.mobile.net.gradientColorAt
import com.cytube.mobile.net.inlineTextLook
import com.cytube.mobile.net.overArgb
import com.cytube.mobile.net.readableArgb
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.text.BreakIterator

/**
 * CyTube chat messages arrive as sanitized HTML, not plain text — chat
 * filters rewrite the body server-side (chat.js filterMessage). So we walk
 * the DOM and map the handful of tags CyTube's sanitizer permits.
 *
 * Emotes are substituted here first (EmoteSet.apply — the server doesn't do
 * it), which turns them into <img> tags. Rather than fall back to the alt
 * text, each emote <img> becomes an inline content placeholder that ChatRow
 * fills with the real image, so emotes render in the flow of the sentence
 * exactly as they do on the site. So does a picture from the folder the
 * channel keeps its emotes in (its scripts' pictures); any other <img> (a
 * posted picture) is shown as its link instead.
 */
object ChatHtml {

    const val LINK_TAG = "URL"
    /** Tags the span of an inline emote with the shortcode to insert on tap —
     *  e.g. ":smile:", not the image URL appendInlineContent keys on. */
    const val EMOTE_TAG = "EMOTE"
    /** Tags a picture from the channel's own image folder (see
     *  EmoteSet.inChannelImageFolder): drawn like an emote, but tapping it
     *  inserts nothing, as it has no code to type. */
    const val PICTURE_TAG = "PICTURE"
    /** Tags the span of a spoiler (CyTube's own `<span class="spoiler">`)
     *  with its 0-based index among this message's spoilers, in document
     *  order — see [render]'s revealedSpoilers and ChatRow's tap handling. */
    const val SPOILER_TAG = "SPOILER"

    /** Tags text whose colour changes over time (a channel's rainbow): its
     *  index in [Rendered.textFx]. See animatedChatText. */
    const val TEXT_FX_TAG = "TEXTFX"

    /** Marks text the channel's CSS moves (its index in RenderCtx.motions)
     *  while a message is read; then taken out into boxes (see boxMotions). */
    private const val MOTION_TAG = "MOTION"

    /** Starts the inline content id of a box of moving text (see
     *  [Rendered.motions]); never an address, as an emote's is. */
    internal const val MOTION_ID = "motion:"

    /** TV: marks text under a gradient (its index in RenderCtx.gradients)
     *  while a message is read; then its letters get their colours (see
     *  gradientLetters). */
    private const val GRADIENT_TAG = "GRADIENT"

    private val GREENTEXT = Color(0xFF789922)
    private val SPOILER = Color(0xFF444444)

    /** How a hidden spoiler is drawn: a solid blank run. Its letters aren't
     *  drawn at all. Drawn in the block's colour, they'd still show by their
     *  shadow, an emoji's own colours or an accent past the block's edge. */
    internal val HIDDEN_SPOILER = SpanStyle(background = SPOILER, color = Color.Transparent, shadow = UNSEEN_SHADOW)

    /** A message of nothing but emotes shows them big when there are at most
     *  this many (see [Rendered.soloEmoteCount]); more show at the usual
     *  size, so a long line of them doesn't take over the chat. How many a
     *  message shows at all is the channel's to say (see EmoteLimit). */
    private const val MAX_SOLO_EMOTES = 3

    /** Parsed messages kept (and, separately, link-coloured copies). The
     *  chat panel holds 300 messages, and a message can be parsed with
     *  different options (spoilers revealed, images dropped), so this keeps
     *  a full scrollback warm with room to spare. */
    private const val RENDER_CACHE_SIZE = 600

    /** Everything [walk]/[styled]/[spoiler] need for the lifetime of a single
     *  [render] call, bundled up so adding a new option (like the spoiler
     *  support below) doesn't mean growing every function's parameter list
     *  one more time. */
    private class RenderCtx(
        val showImages: Boolean,
        val dropImages: Boolean,
        val images: MutableList<String>,
        val revealSpoilers: Boolean,
        val revealedSpoilers: Set<Int>,
        val effects: EmoteEffects = EmoteEffects.NONE,
        val emotes: EmoteSet = EmoteSet.EMPTY
    ) {
        /** Emotes drawn with a channel modifier, by inline content id. */
        val fx = HashMap<String, EmoteFx>()

        /** Text whose colour changes over time, in TEXT_FX_TAG order. */
        val textFx = ArrayList<TextLook>()

        /** How the text the CSS moves moves, in MOTION_TAG order. */
        val motions = ArrayList<TextMotion>()

        /** TV: the gradients its text is under, in GRADIENT_TAG order. */
        val gradients = ArrayList<List<Int>>()

        /** Inside text that moves: what's in it moves with it (a box inside
         *  a moving box isn't moved again). */
        var inMotion = false

        /** A modifier emote ("/reverse") waiting for the emote it acts on:
         *  like the CSS `+` it's written with, the next emote after it,
         *  whatever text is in between. */
        var pendingModifier: EmoteModifier? = null
        var pendingModifierCode = ""

        /** A stacking modifier's first emote ("/overlay pepe hat": pepe),
         *  held until the one to draw on top of it turns up. */
        var stackBase: String? = null
        var stackBaseCode = ""
        /** Assigns each spoiler span encountered its index, in document
         *  order. */
        var spoilerIndex = 0

        /** The effect the classes of the text it's inside give its emotes
         *  (see EmoteEffects.classFx); null for none. */
        var classFx: EmoteModifier? = null

        /** Something shows on the current line (see startLine). */
        var lineHasContent = false

        /** The case its text is shown in, from the look of what it's in
         *  (TextLook.textCase); null for as written. */
        var textCase: String? = null

        /** Emotes drawn so far, for the channel script's limit (see
         *  EmoteEffects.emotesPerMessage). */
        var emotesDrawn = 0

        /** A box (a paragraph, a heading) just ended: whatever shows next
         *  starts a new line (see beforeContent). */
        var pendingBreak = false

        /** True once any emote has been left out for being past the
         *  channel's own limit (see EmoteLimit). */
        var droppedEmote = false

        /** Inside a spoiler that's still hidden: its links and emotes are
         *  plain (hidden) text until it's revealed, or they'd show through —
         *  a link in its colour, an emote as a picture. */
        var inHiddenSpoiler = false

        /** Set when an emote is left out, so the whitespace that separated it
         *  from the next word goes with it. Without this, "lol A B C D E ok"
         *  rendered as "lol A B C   ok" with a gap where D and E were. */
        var swallowLeadingSpace = false
    }

    data class Rendered(
        val text: AnnotatedString,
        val imageUrls: List<String>,
        /**
         * Nonzero when the message is ENTIRELY emotes — no other visible
         * text — so they can render big without the row taking over the
         * chat (only for [MAX_SOLO_EMOTES] of them or fewer). A ":smile:" typed
         * mid-sentence never sets this; only a message that is just emotes,
         * the case where making them bigger doesn't cost anything (there's
         * no surrounding text for a taller row to crowd).
         */
        val soloEmoteCount: Int = 0,
        /** Emotes drawn with a channel modifier, keyed by their inline
         *  content id in [imageUrls] — see [EmoteFx]. */
        val fx: Map<String, EmoteFx> = emptyMap(),
        /** Text whose colour changes over time (a channel's rainbow), by
         *  the index its TEXT_FX_TAG carries. */
        val textFx: List<TextLook> = emptyList(),
        /** Text the channel's CSS moves (a shake, a spin, a marquee), each
         *  a box drawn moving in its place, by its inline content id. */
        val motions: Map<String, MotionBox> = emptyMap(),
        /** [text] with those boxes in place of that text, for what draws
         *  them (ChatRow); null when nothing moves. [text] itself is the
         *  message as it always was, for everything else. */
        val movingText: AnnotatedString? = null
    )

    /** A box of text that moves, as on the website: [text] with its styles,
     *  emotes and colours, and how it moves. */
    @androidx.compose.runtime.Immutable
    data class MotionBox(val text: AnnotatedString, val motion: TextMotion)

    /**
     * An emote drawn with one of the channel's modifiers (see ChannelStyle):
     * [urls] is the emote the modifier acts on, plus, for a stacking one
     * ("/overlay"), the emote drawn on top of it.
     */
    @androidx.compose.runtime.Immutable
    data class EmoteFx(
        val modifier: EmoteModifier,
        val urls: List<String>,
        /** What the channel's CSS px values are measured against. */
        val baseEmotePx: Float
    )

    private data class RenderCacheKey(
        val raw: String,
        val greentext: Boolean,
        val showImages: Boolean,
        /** EmoteSet.id, or 0 when emotes don't come into it (neither shown
         *  nor dropped, nor the channel's text styles drawn), so an emote
         *  update doesn't re-parse plain text. */
        val emotesId: Long,
        val dropImages: Boolean,
        val revealSpoilers: Boolean,
        val revealedSpoilers: Set<Int>,
        val spoiler: Boolean
    )

    /** Parsed messages, always built with an unspecified link colour so the
     *  background prewarm and every on-screen caller share one parse. */
    private val renderCache = LruCache<RenderCacheKey, Rendered>(RENDER_CACHE_SIZE)

    private data class ColoredKey(val base: RenderCacheKey, val linkColor: Color)

    /** The same parses with a real link colour applied, so recomposing a
     *  chat row or Niconico comment that contains a link doesn't rebuild
     *  its AnnotatedString each time. */
    private val coloredCache = LruCache<ColoredKey, Rendered>(RENDER_CACHE_SIZE)

    /**
     * Pre-computes and caches message rendering on a background dispatcher (e.g. Dispatchers.Default)
     * so that heavy Jsoup parsing, regex matching, and tokenization occur off the main UI thread.
     */
    fun prewarm(
        raw: String,
        greentext: Boolean,
        showImages: Boolean,
        emotes: EmoteSet = EmoteSet.EMPTY,
        /** Must match what the chat panel will pass (true on TV) — it's part
         *  of the cache key, so a mismatch makes every prewarm a wasted
         *  parse and every row a fresh one on the main thread. */
        revealSpoilers: Boolean = false,
        /** See [render]; part of the key too. */
        spoiler: Boolean = false
    ): Rendered {
        // Pre-parse using Unspecified link color; ChatHtml.render will hit cache
        // or fast path with zero contention on UI layout passes.
        return render(
            raw = raw,
            greentext = greentext,
            linkColor = Color.Unspecified,
            showImages = showImages,
            emotes = emotes,
            revealSpoilers = revealSpoilers,
            spoiler = spoiler
        )
    }

    fun render(
        raw: String,
        greentext: Boolean,
        linkColor: Color,
        showImages: Boolean,
        emotes: EmoteSet = EmoteSet.EMPTY,
        /**
         * For content like the channel MOTD, which channels sometimes fill
         * with repeated emote codes as decoration: recognise emotes (so codes
         * get substituted the same way chat does) but discard every image
         * entirely instead of showing them or falling back to alt text. True
         * junk removal, not just "don't load images".
         */
        dropImages: Boolean = false,
        /**
         * Real CyTube hides a `[spoiler]` span by matching its text color to
         * the background and reveals it on :hover — there's no hover on a
         * touchscreen, so ChatRow implements tap-to-reveal instead (see
         * SPOILER_TAG below). On TV there's no tap either, and a D-pad has
         * no real equivalent of it, so this bypasses all of that and renders
         * spoilers as plain, already-visible text — same as CyTube's own
         * behavior on a platform with no hover/tap at all. Takes priority
         * over [revealedSpoilers].
         */
        revealSpoilers: Boolean = false,
        /**
         * Indices (0-based, document order) of this message's spoiler spans
         * the user has already tapped open — see ChatRow's per-message
         * reveal state. Ignored when [revealSpoilers] is true.
         */
        revealedSpoilers: Set<Int> = emptySet(),
        /** All of it is one spoiler, the first (0): a message sent with /sp. */
        spoiler: Boolean = false
    ): Rendered {
        val cacheKey = RenderCacheKey(
            raw = raw,
            greentext = greentext,
            showImages = showImages,
            emotesId = if (showImages || dropImages || emotes.effects.styledText) emotes.id else 0L,
            dropImages = dropImages,
            revealSpoilers = revealSpoilers,
            revealedSpoilers = revealedSpoilers,
            spoiler = spoiler
        )
        val base = renderBase(cacheKey, emotes)
        if (linkColor == Color.Unspecified) return base

        val coloredKey = ColoredKey(cacheKey, linkColor)
        synchronized(coloredCache) {
            coloredCache.get(coloredKey)?.let { return it }
        }
        val colored = base.withLinkColor(linkColor)
        synchronized(coloredCache) {
            coloredCache.put(coloredKey, colored)
        }
        return colored
    }

    /** The parse itself, link colour left unspecified — see [renderCache]. */
    private fun renderBase(key: RenderCacheKey, emotes: EmoteSet): Rendered {
        synchronized(renderCache) {
            renderCache.get(key)?.let { return it }
        }
        val raw = key.raw
        val greentext = key.greentext

        // Emote substitution happens here, exactly as the official client does
        // it on receipt (util.js:1508). Needed whenever emotes will be shown OR
        // dropped (dropImages still has to recognise them as emotes first);
        // skipped only when neither applies, which is the common chat case.
        val html = if ((key.showImages || key.dropImages) && emotes.mightMatch(raw)) emotes.apply(raw) else raw

        // Fast path. The large majority of chat lines are plain text with no
        // markup and no entities; running those through a full HTML parse is
        // pure overhead on the hottest path in the app. A spoiler always
        // arrives as a <span>, so plain text here can never contain one; it
        // can be one (/sp).
        if (!key.spoiler && html.indexOf('<') < 0 && html.indexOf('&') < 0) {
            val plain = buildAnnotatedString {
                if (greentext) pushStyle(greentextStyle(emotes.effects))
                appendLinkified(html.trim { it == ' ' || it == '\n' || it == '\r' || it == '\t' })
                if (greentext) pop()
            }
            val result = Rendered(plain, emptyList())
            synchronized(renderCache) {
                renderCache.put(key, result)
            }
            return result
        }

        val images = mutableListOf<String>()
        val body = Jsoup.parseBodyFragment(html).body()
        val ctx = RenderCtx(
            key.showImages, key.dropImages, images,
            key.revealSpoilers, key.revealedSpoilers, emotes.effects, emotes
        )

        var annotated = buildAnnotatedString {
            if (greentext) pushStyle(greentextStyle(emotes.effects))
            if (key.spoiler) spoiler(body, this, ctx) else walk(body, this, ctx)
            flushStack(this, ctx)
            if (greentext) pop()
        }.gradientLetters(ctx.gradients)
        // Emotes left out at the end of a message leave the space before the
        // first of them behind ("A B C " for "A B C D E"); drop it.
        if (ctx.droppedEmote) {
            val end = annotated.text.trimEnd().length
            if (end < annotated.length) annotated = annotated.subSequence(0, end)
        }
        // Breaks and spaces at either end of a message never show on the
        // site. A channel's filter often puts a <br> before a posted picture
        // so it sits on its own line there; shown here as its link, that
        // break was left as an empty line at the top of the message.
        annotated = annotated.trimEnds()
        val solo = soloEmoteCount(annotated, images)
        val (moving, boxes) = boxMotions(annotated, ctx.motions)
        val result = Rendered(
            annotated.withoutMotionMarks(), images, solo, ctx.fx.toMap(), ctx.textFx.toList(),
            boxes, moving.takeIf { boxes.isNotEmpty() }
        )
        synchronized(renderCache) {
            renderCache.put(key, result)
        }
        return result
    }

    /** Without line breaks, spaces and tabs at the start and end; the
     *  annotations (links, emotes) move with the text. A non-breaking space
     *  is kept, as the site keeps it. */
    private fun AnnotatedString.trimEnds(): AnnotatedString {
        fun blank(c: Char) = c == ' ' || c == '\n' || c == '\r' || c == '\t'
        var start = 0
        var end = length
        while (start < end && blank(text[start])) start++
        while (end > start && blank(text[end - 1])) end--
        return if (start == 0 && end == length) this else subSequence(start, end)
    }

    private fun Rendered.withLinkColor(linkColor: Color): Rendered {
        if (linkColor == Color.Unspecified) return this
        val shown = text.withLinkColor(linkColor)
        if (motions.isEmpty()) return if (shown === text) this else copy(text = shown)
        val boxes = motions.mapValues { (_, box) -> box.copy(text = box.text.withLinkColor(linkColor)) }
        return copy(text = shown, motions = boxes, movingText = movingText?.withLinkColor(linkColor))
    }

    /** Its links in [linkColor], underlined; itself when it has none. */
    private fun AnnotatedString.withLinkColor(linkColor: Color): AnnotatedString {
        if (!hasStringAnnotations(LINK_TAG, 0, length)) return this
        val link = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
        return styleTagged(this, LINK_TAG) { link }
    }

    /** [text] with each [tag] in it drawn as [styleFor] says for what the tag
     *  holds (null: as it is), over everything else but its hidden spoilers:
     *  a colour for all of a text would show what's in them. In a text with a
     *  gradient, each goes where its tag is instead, over what that's in and
     *  under what's in it, as on the page: a colour then shows in a gradient,
     *  and not over one (see ownColors). */
    internal fun styleTagged(text: AnnotatedString, tag: String, styleFor: (String) -> SpanStyle?): AnnotatedString {
        if (text.spanStyles.any { it.item.brush is TextGradient }) {
            return text.flatMapAnnotations { range ->
                val style = if (range.tag == tag) styleFor((range.item as StringAnnotation).value) else null
                if (style == null) listOf(range) else listOf(range, AnnotatedString.Range(style, range.start, range.end))
            }
        }
        return buildAnnotatedString {
            append(text)
            for (range in text.getStringAnnotations(tag, 0, text.length)) {
                styleFor(range.item)?.let { addStyle(it, range.start, range.end) }
            }
            for (span in text.spanStyles) if (span.item == HIDDEN_SPOILER) addStyle(HIDDEN_SPOILER, span.start, span.end)
        }
    }

    /** See [Rendered.soloEmoteCount]: nonzero only when every bit of visible
     *  text in the message is covered by an EMOTE_TAG span (i.e. nothing but
     *  emotes, no sentence around them) and there aren't too many of them. */
    private fun soloEmoteCount(annotated: AnnotatedString, images: List<String>): Int {
        if (images.isEmpty()) return 0
        val spans = annotated.getStringAnnotations(EMOTE_TAG, 0, annotated.text.length) +
            annotated.getStringAnnotations(PICTURE_TAG, 0, annotated.text.length)
        if (spans.isEmpty()) return 0
        val covered = BooleanArray(annotated.text.length)
        for (span in spans) for (i in span.start until span.end) covered[i] = true
        val hasOtherText = annotated.text.withIndex().any { (i, ch) -> !covered[i] && !ch.isWhitespace() }
        return if (hasOtherText || spans.size > MAX_SOLO_EMOTES) 0 else spans.size
    }

    /** Whether the channel's own limit on emotes in a message (see
     *  EmoteLimit) hides [img], by its place among what's beside it, as its
     *  CSS does on the website. */
    private fun limitHides(img: Element, limits: List<EmoteLimit>): Boolean {
        if (limits.isEmpty() || img.normalName() != "img") return false
        val emote = img.hasClass("channel-emote")
        return limits.any { limit ->
            fun Element.counts() = normalName() == "img" && (!limit.emotesOnly || hasClass("channel-emote"))
            if (limit.emotesOnly && !emote) return@any false
            val before = generateSequence(img.previousElementSibling()) { it.previousElementSibling() }
            val place = 1 + when (limit.counting) {
                EmoteLimit.Counting.OF_TYPE -> before.count { it.normalName() == "img" }
                EmoteLimit.Counting.CHILD -> img.elementSiblingIndex()
                EmoteLimit.Counting.FOLLOWING -> before.count { it.counts() }
                EmoteLimit.Counting.ADJACENT -> before.takeWhile { it.counts() }.count()
            }
            place >= limit.from
        }
    }

    private fun walk(node: Node, builder: AnnotatedString.Builder, ctx: RenderCtx) {
        for (child in node.childNodes()) {
            when (child) {
                is TextNode -> {
                    var text = child.text()
                    if (ctx.stackBase != null) {
                        // Only spaces between "/overlay pepe" and "hat";
                        // anything else and pepe is drawn on its own.
                        if (text.isBlank()) continue
                        flushStack(builder, ctx)
                    }
                    if (ctx.swallowLeadingSpace) {
                        text = text.trimStart()
                        if (text.isNotEmpty()) ctx.swallowLeadingSpace = false
                    }
                    // After a box: what's next starts a new line, without
                    // the space between the two.
                    if (ctx.pendingBreak) {
                        if (text.isBlank()) continue
                        text = text.trimStart()
                    }
                    // No spaces where the page shows none: at the start of a
                    // line, or at the end of one before a box (or of a box).
                    if (!ctx.lineHasContent) text = text.trimStart()
                    val next = child.nextSibling()
                    val endsLine = if (next == null) child.parent()?.let { isLineBox(it, ctx.effects) } == true
                    else next is Element && isLineBox(next, ctx.effects)
                    if (endsLine) text = text.trimEnd()
                    if (text.isEmpty()) continue
                    // In the case the channel shows it in; not an address,
                    // whose letters' case can matter.
                    ctx.textCase?.let { case ->
                        if (case != "none" && "://" !in text && "www." !in text) text = recased(text, case)
                    }
                    if (text.isNotBlank()) beforeContent(builder, ctx)
                    if (ctx.inHiddenSpoiler) builder.append(text)
                    else builder.appendLinkified(text)
                }
                is Element -> {
                    // Floating decoration (falling snow), which the website
                    // draws over the page, not in the text: left out.
                    if (ctx.effects.floating.isNotEmpty() && child.classNames().any { it in ctx.effects.floating }) continue
                    // A box on the page (a paragraph, a heading, a list item)
                    // is on lines of its own here too.
                    val box = isLineBox(child, ctx.effects)
                    if (box) startLine(builder, ctx)
                    // The channel's look for it (a filter's class, or the style
                    // and colour written on it), around whatever the tag does.
                    // Never inside a hidden spoiler: a colour would show it.
                    val look = if (ctx.inHiddenSpoiler || !ctx.effects.styledText) null else lookOf(child, ctx)
                    val pushed = look?.let { pushLook(it, builder, ctx) } ?: 0
                    val outerCase = ctx.textCase
                    look?.textCase?.let { ctx.textCase = it }
                    // What its classes do to the emotes inside it, as a
                    // chat filter's <span class="dogflip"> does on the page.
                    val outerFx = ctx.classFx
                    classFxOf(child, ctx.effects)?.let { ctx.classFx = it }
                    // Text the channel's CSS moves (a shake, a spin, a
                    // marquee): marked, then given a box of its own that
                    // moves (see boxMotions).
                    val motion = look?.motion?.takeIf { !ctx.inMotion }?.let { motionOf(child, it, box) }
                    if (motion != null) {
                        builder.pushStringAnnotation(MOTION_TAG, ctx.motions.size.toString())
                        ctx.motions.add(motion)
                        ctx.inMotion = true
                    }
                    when (child.tagName().lowercase()) {
                        "br" -> {
                            builder.append("\n")
                            ctx.lineHasContent = false
                            ctx.pendingBreak = false
                        }

                        // Never rendered, and never worth recursing into: their
                        // text content isn't meant to be read (script) or is
                        // formatting the site page itself has no business showing
                        // us verbatim (style).
                        "script", "style" -> Unit

                        "img" -> {
                            // resolveMediaUrl covers plain chat/MOTD <img> tags
                            // that never went through the Emote model at all
                            // (e.g. admin-authored MOTD HTML) — emote-sourced
                            // ones are already absolute by the time they get
                            // here (see Emote.from), so this is a no-op for those.
                            val src = resolveMediaUrl(child.attr("src"))
                            val alt = child.attr("alt").ifBlank { child.attr("title") }
                            val isEmote = child.hasClass("channel-emote")
                            val modifier = if (isEmote) ctx.effects.modifiers[child.attr("title")] else null
                            val drawsEffects = ctx.showImages && !ctx.dropImages && !ctx.inHiddenSpoiler
                            // Past the channel's own limit on emotes in a
                            // message, if it has one: left out, as there.
                            val limited = limitHides(child, ctx.effects.emoteLimits) ||
                                (isEmote && ctx.effects.emotesPerMessage?.let { ctx.emotesDrawn >= it } == true)
                            when {
                                ctx.dropImages -> Unit
                                // A picture the channel's CSS hides by its
                                // address (an emote it turned off, say): left
                                // out, as on the website, with the space after
                                // it. A modifier waiting for it acted on it.
                                src in ctx.effects.hiddenImages -> {
                                    flushStack(builder, ctx)
                                    if (isEmote) ctx.pendingModifier = null
                                    ctx.swallowLeadingSpace = true
                                }
                                // A modifier emote: hidden (if the channel hides
                                // it) and remembered for the emote after it,
                                // which it acts on even if the limit hides it.
                                modifier != null && drawsEffects -> {
                                    flushStack(builder, ctx)
                                    ctx.pendingModifier = modifier
                                    ctx.pendingModifierCode = alt
                                    if (modifier.hidden || limited) {
                                        if (limited) ctx.droppedEmote = true
                                        ctx.swallowLeadingSpace = true
                                    } else if (src.isNotBlank()) {
                                        appendEmote(builder, ctx, src, alt.ifBlank { "[emote]" })
                                    }
                                }
                                isEmote && drawsEffects && ctx.pendingModifier != null && src.isNotBlank() -> {
                                    val mod = ctx.pendingModifier!!
                                    val code = alt.ifBlank { "[emote]" }
                                    val base = ctx.stackBase
                                    when {
                                        limited -> {
                                            flushStack(builder, ctx)
                                            ctx.pendingModifier = null
                                            ctx.droppedEmote = true
                                            ctx.swallowLeadingSpace = true
                                        }
                                        mod.stacks && base == null -> {
                                            ctx.stackBase = src
                                            ctx.stackBaseCode = code
                                        }
                                        mod.stacks && base != null -> {
                                            appendFx(
                                                builder, ctx, mod, listOf(base, src),
                                                "${ctx.pendingModifierCode} ${ctx.stackBaseCode} $code"
                                            )
                                            ctx.stackBase = null
                                            ctx.pendingModifier = null
                                        }
                                        else -> {
                                            appendFx(builder, ctx, mod, listOf(src), "${ctx.pendingModifierCode} $code")
                                            ctx.pendingModifier = null
                                        }
                                    }
                                }
                                src.isBlank() -> if (alt.isNotBlank()) appendVisible(builder, ctx, alt)
                                // A picture from the channel's own image folder,
                                // where its emotes live: its scripts' (a rolled
                                // Pokémon, say), shown as a picture like before.
                                !isEmote && ctx.showImages && !ctx.inHiddenSpoiler &&
                                    ctx.emotes.inChannelImageFolder(src) -> {
                                    flushStack(builder, ctx)
                                    if (!limited) {
                                        beforeContent(builder, ctx)
                                        ctx.images.add(src)
                                        builder.pushStringAnnotation(PICTURE_TAG, src)
                                        builder.appendInlineContent(src, alt.ifBlank { "[image]" })
                                        builder.pop()
                                    } else {
                                        ctx.droppedEmote = true
                                        ctx.swallowLeadingSpace = true
                                    }
                                }
                                // Any other picture (a channel's chat filter
                                // turning a posted image link into an <img>) is
                                // shown as the link, never loaded.
                                !isEmote -> {
                                    flushStack(builder, ctx)
                                    // As posted: src has http made https.
                                    val link = child.attr("src").trim()
                                        .takeIf { it.startsWith("http:", ignoreCase = true) } ?: src
                                    when {
                                        // Inline bytes, not a link anyone could open.
                                        link.startsWith("data:", ignoreCase = true) -> appendVisible(builder, ctx, alt.ifBlank { "[image]" })
                                        ctx.inHiddenSpoiler -> appendVisible(builder, ctx, link)
                                        // Its <a> already makes it a link.
                                        child.parents().any { it.normalName() == "a" } -> appendVisible(builder, ctx, link)
                                        else -> {
                                            beforeContent(builder, ctx)
                                            builder.pushStringAnnotation(LINK_TAG, link)
                                            builder.append(link)
                                            builder.pop()
                                        }
                                    }
                                }
                                // Past the channel's limit: left out entirely
                                // (no alt-text placeholder either), with the
                                // space after it, as the website hides it. (With
                                // images off, emote codes aren't turned into
                                // images in the first place and stay as text.)
                                limited -> {
                                    ctx.droppedEmote = true
                                    ctx.swallowLeadingSpace = true
                                }
                                ctx.showImages && ctx.inHiddenSpoiler -> appendVisible(builder, ctx, alt.ifBlank { "[emote]" })
                                // Inside text whose class draws its emotes
                                // its own way.
                                drawsEffects && ctx.classFx != null ->
                                    appendFx(builder, ctx, ctx.classFx!!, listOf(src), alt.ifBlank { "[emote]" })
                                ctx.showImages -> appendEmote(builder, ctx, src, alt.ifBlank { "[emote]" })
                                else -> appendVisible(builder, ctx, alt.ifBlank { "[emote]" })
                            }
                        }

                        "a" -> if (ctx.inHiddenSpoiler) walk(child, builder, ctx) else {
                            flushStack(builder, ctx)
                            builder.pushStringAnnotation(LINK_TAG, child.attr("href"))
                            walk(child, builder, ctx)
                            builder.pop()
                        }

                        "strong", "b" -> styled(SpanStyle(fontWeight = FontWeight.Bold), child, builder, ctx)
                        "em", "i" -> styled(SpanStyle(fontStyle = FontStyle.Italic), child, builder, ctx)
                        "s", "strike", "del" -> styled(SpanStyle(textDecoration = TextDecoration.LineThrough), child, builder, ctx)
                        "u" -> styled(SpanStyle(textDecoration = TextDecoration.Underline), child, builder, ctx)
                        "code" -> styled(SpanStyle(fontFamily = FontFamily.Monospace), child, builder, ctx)

                        "h1", "h2", "h3", "h4", "h5", "h6" -> styled(
                            SpanStyle(fontWeight = FontWeight.Bold, fontSize = HEADING_SIZES[child.normalName()] ?: TextUnit.Unspecified),
                            child, builder, ctx
                        )

                        // As the page lists them: a bullet, or its number.
                        "li" -> {
                            val numbered = child.parent()?.normalName() == "ol"
                            appendVisible(builder, ctx, if (numbered) "${child.elementSiblingIndex() + 1}. " else "• ")
                            walk(child, builder, ctx)
                        }

                        "span", "div", "p" -> {
                            val cls = child.className()
                            when {
                                // The channel's own greentext is its look (above).
                                cls.contains("greentext") && greentextLook(ctx.effects) == null ->
                                    styled(SpanStyle(color = GREENTEXT), child, builder, ctx)
                                cls.contains("spoiler") -> spoiler(child, builder, ctx)
                                else -> walk(child, builder, ctx)
                            }
                        }

                        else -> walk(child, builder, ctx)
                    }
                    if (motion != null) {
                        builder.pop()
                        ctx.inMotion = false
                    }
                    ctx.classFx = outerFx
                    ctx.textCase = outerCase
                    repeat(pushed) { builder.pop() }
                    if (box && ctx.lineHasContent) ctx.pendingBreak = true
                }
            }
        }
    }

    /** How the channel draws [el]'s text: the looks of its classes (a later
     *  one over an earlier), then any style or colour written on it. */
    private fun lookOf(el: Element, ctx: RenderCtx): TextLook? {
        var look: TextLook? = null
        val looks = ctx.effects.textLooks
        val classes = el.className()
        if (looks.isNotEmpty() && classes.isNotEmpty()) {
            for (name in classes.split(' ')) {
                val l = looks[name] ?: continue
                look = look?.let { l.over(it) } ?: l
            }
        }
        val style = el.attr("style")
        if (style.isNotBlank()) inlineTextLook(style)?.let { l -> look = look?.let { l.over(it) } ?: l }
        val tag = el.tagName().lowercase()
        if (tag == "font") {
            cssColor(el.attr("color"))?.let { c -> look = TextLook(color = c).let { l -> look?.let { l.over(it) } ?: l } }
        }
        // A box's background colour (a .well in the notice) fills the box on
        // the page; behind its text here, it would highlight every line.
        if (tag in BLOCK_TAGS && look?.background != null) look = look.copy(background = null)
        // TV: a style written on it gives its colours alone too.
        return if (ctx.effects.textColorsOnly) look?.colorsOnly() else look
    }

    /** What of [motion] (its classes') moves [el], as the page shows it
     *  ([box]: on lines of its own): with the display and position its
     *  classes give it, or a style written on it does. */
    private fun motionOf(el: Element, motion: TextMotion, box: Boolean): TextMotion? {
        val style = el.attr("style")
        val display = styleValue(style, DISPLAY) ?: motion.display ?: if (box) "block" else "inline"
        val position = styleValue(style, POSITION) ?: motion.position
        return motion.applying(display, position)
    }

    private val DISPLAY = Regex("(?:^|;)\\s*display\\s*:\\s*([a-z-]+)", RegexOption.IGNORE_CASE)
    private val POSITION = Regex("(?:^|;)\\s*position\\s*:\\s*([a-z-]+)", RegexOption.IGNORE_CASE)

    private fun styleValue(style: String, property: Regex): String? =
        if (style.isBlank()) null else property.find(style)?.groupValues?.get(1)?.lowercase()

    /**
     * [text] with each run of text the channel's CSS moves (MOTION_TAG, see
     * [motions]) taken out into a box of its own, which ChatRow draws moving
     * in its place: one per line of it, without the spaces at its ends. The
     * box keeps the run's styles, emotes and changing colours; in its place,
     * its text stays (to copy, or find a mention in), with its links,
     * emotes and spoilers for taps.
     */
    internal fun boxMotions(text: AnnotatedString, motions: List<TextMotion>): Pair<AnnotatedString, Map<String, MotionBox>> {
        if (motions.isEmpty()) return text to emptyMap()
        val s = text.text
        val pieces = ArrayList<Triple<Int, Int, TextMotion>>()
        for (range in text.getStringAnnotations(MOTION_TAG, 0, text.length).sortedBy { it.start }) {
            val motion = range.item.toIntOrNull()?.let { motions.getOrNull(it) } ?: continue
            var from = range.start
            while (from < range.end) {
                val lineEnd = s.indexOf('\n', from).let { if (it < 0 || it > range.end) range.end else it }
                var a = from
                var b = lineEnd
                while (a < b && s[a].isWhitespace()) a++
                while (b > a && s[b - 1].isWhitespace()) b--
                if (a < b && (pieces.isEmpty() || a >= pieces.last().second)) pieces.add(Triple(a, b, motion))
                from = lineEnd + 1
            }
        }
        if (pieces.isEmpty()) return text to emptyMap()
        val boxes = LinkedHashMap<String, MotionBox>()
        val out = AnnotatedString.Builder(text.length)
        var at = 0
        for ((a, b, motion) in pieces) {
            if (a > at) out.append(text.subSequence(at, a))
            val id = MOTION_ID + boxes.size
            boxes[id] = MotionBox(text.subSequence(a, b), motion)
            val start = out.length
            out.appendInlineContent(id, s.substring(a, b))
            for (ann in text.getStringAnnotations(a, b)) {
                if (ann.tag !in KEPT_OVER_BOXES || ann.end <= a || ann.start >= b) continue
                out.addStringAnnotation(ann.tag, ann.item, start + maxOf(ann.start, a) - a, start + minOf(ann.end, b) - a)
            }
            at = b
        }
        if (at < text.length) out.append(text.subSequence(at, text.length))
        return out.toAnnotatedString() to boxes
    }

    /** Without the marks of moving text (MOTION_TAG): as it was before any
     *  text moved. */
    private fun AnnotatedString.withoutMotionMarks(): AnnotatedString {
        val annotations = getStringAnnotations(0, length)
        if (annotations.none { it.tag == MOTION_TAG }) return this
        val out = AnnotatedString.Builder(length)
        out.append(AnnotatedString(text, spanStyles, paragraphStyles))
        for (a in annotations) if (a.tag != MOTION_TAG) out.addStringAnnotation(a.tag, a.item, a.start, a.end)
        return out.toAnnotatedString()
    }

    /** What a tap on a box of moving text still finds there. */
    private val KEPT_OVER_BOXES = setOf(LINK_TAG, EMOTE_TAG, PICTURE_TAG, SPOILER_TAG)

    /** The emote effect of [el]'s classes (the last that has one), if any. */
    private fun classFxOf(el: Element, effects: EmoteEffects): EmoteModifier? {
        if (effects.classFx.isEmpty()) return null
        val classes = el.className()
        if (classes.isEmpty()) return null
        return classes.split(' ').lastOrNull { it in effects.classFx }?.let { effects.classFx[it] }
    }

    /** Elements the page draws as boxes rather than within a line. */
    private val BLOCK_TAGS = setOf("div", "p", "center", "section", "details", "summary", "h1", "h2", "marquee", "blockquote", "ul", "ol", "li", "table")

    /** Boxes, and the rest the page puts on lines of their own: what starts
     *  a new line here (see startLine). */
    private val LINE_TAGS = BLOCK_TAGS + setOf(
        "h3", "h4", "h5", "h6", "tr", "hr", "pre", "header", "footer", "article", "aside", "nav",
        "figure", "figcaption", "dl", "dt", "dd", "address", "main", "form", "fieldset", "caption"
    )

    /** [text] in [case] ("upper", "lower", "capitalize"). */
    private fun recased(text: String, case: String): String = when (case) {
        "upper" -> text.uppercase()
        "lower" -> text.lowercase()
        "capitalize" -> WORD_START.replace(text) { it.value.uppercase() }
        else -> text
    }

    private val WORD_START = Regex("(?<![\\p{L}\\p{N}'])\\p{L}")

    /** How a kind of message is drawn by the class CyTube gives it on the
     *  page ([addClass]: a /me action, a shout, a poll notice): as the
     *  channel's CSS says, and the website's own for the rest (see
     *  siteLookOf); null for as usual. Greentext has its own (see render). */
    fun kindLookOf(effects: EmoteEffects, addClass: String?, overVideo: Boolean = false): TextLook? {
        if (addClass == null || addClass == "greentext") return null
        val site = siteLookOf(addClass, overVideo)
        val channel = messageLook(effects, addClass) ?: return site
        return if (site == null) channel else channel.over(site)
    }

    /** Whether [el] is on lines of its own: a box by its tag (unless the
     *  CSS keeps its class within a line), or by its class's display. */
    private fun isLineBox(el: Element, effects: EmoteEffects): Boolean {
        val classes = if (effects.lineClasses.isEmpty() && effects.inlineClasses.isEmpty()) emptySet() else el.classNames()
        if (classes.any { it in effects.lineClasses }) return true
        return el.normalName() in LINE_TAGS && classes.none { it in effects.inlineClasses }
    }

    /** Headings a little bigger than the text around them, as on the page. */
    internal val HEADING_SIZES = mapOf("h1" to 1.25.em, "h2" to 1.15.em)

    /** A box begins: on a new line, if anything shows on this one. */
    private fun startLine(builder: AnnotatedString.Builder, ctx: RenderCtx) {
        if (ctx.lineHasContent) {
            builder.append("\n")
            ctx.lineHasContent = false
        }
        ctx.pendingBreak = false
    }

    /** Something is about to show: on a new line if a box just ended. */
    private fun beforeContent(builder: AnnotatedString.Builder, ctx: RenderCtx) {
        if (ctx.pendingBreak) {
            builder.append("\n")
            ctx.pendingBreak = false
        }
        ctx.lineHasContent = true
    }

    private fun appendVisible(builder: AnnotatedString.Builder, ctx: RenderCtx, text: String) {
        beforeContent(builder, ctx)
        builder.append(text)
    }

    /** Pushes [look]'s style (and, for a colour that changes over time, its
     *  TEXT_FX_TAG); returns how many to pop. */
    private fun pushLook(look: TextLook, builder: AnnotatedString.Builder, ctx: RenderCtx): Int {
        // A look that only moves its text has no style to give it.
        if (look.motion != null && look.copy(motion = null) == TextLook()) return 0
        // TV: a gradient, by the letter.
        val gradient = look.gradient?.takeIf { ctx.effects.textColorsOnly }
        builder.pushStyle(spanStyleOf(if (gradient == null) look else look.copy(gradient = null)))
        var pushed = 1
        if (gradient != null) {
            builder.pushStringAnnotation(GRADIENT_TAG, ctx.gradients.size.toString())
            ctx.gradients.add(gradient)
            pushed++
        }
        // (After its style: its colour as it changes is over the one it starts
        // with. See styleTagged.)
        if (look.animatesColor) {
            builder.pushStringAnnotation(TEXT_FX_TAG, ctx.textFx.size.toString())
            ctx.textFx.add(look)
            pushed++
        }
        return pushed
    }

    /**
     * TV: each letter under one of [gradients] (see GRADIENT_TAG) in a colour
     * of its own from along it, not one brush across them all as on a phone.
     * A brush paints the dark shadow under chat over the video as well, which
     * makes a glow of it.
     */
    private fun AnnotatedString.gradientLetters(gradients: List<List<Int>>): AnnotatedString {
        if (gradients.isEmpty()) return this
        return flatMapAnnotations { range ->
            if (range.tag != GRADIENT_TAG) return@flatMapAnnotations listOf(range)
            val colors = gradients[(range.item as StringAnnotation).value.toInt()].map { readableArgb(it, PAGE) }
            val under = text.substring(range.start, range.end)
            // Whole letters: never half an emoji, or a letter without its accent.
            val letters = BreakIterator.getCharacterInstance().apply { setText(under) }
            generateSequence(0) { letters.next().takeIf { it != BreakIterator.DONE } }.zipWithNext { from, to ->
                val color = Color(gradientColorAt(colors, (from + to) / 2f / under.length))
                AnnotatedString.Range(SpanStyle(color = color), range.start + from, range.start + to)
            }.toList()
        }
    }

    private fun greentextLook(effects: EmoteEffects): TextLook? =
        if (effects.styledText) messageLook(effects, "greentext") else null

    /** The channel's look for a whole message of kind [name]. On TV a
     *  gradient is its first colour here (see gradientLetters). */
    private fun messageLook(effects: EmoteEffects, name: String): TextLook? = effects.textLooks[name]?.let { look ->
        val gradient = look.gradient?.takeIf { effects.textColorsOnly } ?: return look
        look.copy(color = gradient.first(), gradient = null)
    }

    /** Greentext as the channel draws it, else CyTube's green. */
    internal fun greentextStyle(effects: EmoteEffects): SpanStyle {
        val look = greentextLook(effects) ?: return SpanStyle(color = GREENTEXT)
        return SpanStyle(color = GREENTEXT).merge(spanStyleOf(look))
    }

    /** What chat text is read against: the channel screen's page (Theme's
     *  SlatePage), and its own text colour (SlateText). */
    private const val PAGE = 0xFF1F2226.toInt()
    private const val PAGE_TEXT = 0xFFD4D7DA.toInt()

    /** What [look]'s text sits on: its highlight over the page, else the page. */
    private fun backgroundOf(look: TextLook): Int = look.background?.let { overArgb(it, PAGE) or (0xFF shl 24) } ?: PAGE

    /** [argb], one of [look]'s colours (or a moment of its animation), made
     *  readable on what it sits on (see readableArgb). */
    fun readableColor(look: TextLook, argb: Int): Int = readableArgb(argb, backgroundOf(look))

    /** The colour [look] draws text in (a gradient's first), readable here;
     *  null for the text's own. */
    fun colorOf(look: TextLook): Color? = (look.gradient?.first() ?: look.color)?.let { Color(readableColor(look, it)) }

    /** How [look] draws text (its colour made readable here): for text
     *  drawn outside a message, a name the channel styles, say. */
    fun styleOf(look: TextLook): SpanStyle = spanStyleOf(look)

    /** [style] as [look] draws a whole message in it. Its size is worked out
     *  here, against [style]'s: an em in a TextStyle goes by Android's own
     *  default size instead, far smaller than chat's. Its lines grow with it,
     *  as on the page. A colour of its own shows over a gradient under it too
     *  (see TextGradient). */
    fun styleOf(look: TextLook, style: TextStyle): TextStyle {
        val own = spanStyleOf(look)
        val covers = own.color.isSpecified && (style.brush as? TextGradient)?.overAll == false
        val styled = (if (covers) style.copy(brush = null) else style).merge(own)
        val scale = look.scale ?: return styled
        return styled.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale)
    }

    /** A channel's text-shadow, as Compose draws it. */
    fun shadowOf(shadow: TextShadow): Shadow =
        Shadow(Color(shadow.color), Offset(shadow.x * CSS_PX, shadow.y * CSS_PX), shadow.blur * CSS_PX)

    /** One of the channel's CSS px on screen. */
    private val CSS_PX: Float = runCatching { android.content.res.Resources.getSystem().displayMetrics.density }
        .getOrNull()?.takeIf { it > 0f } ?: 2.75f

    /** [look] as a text style. */
    private fun spanStyleOf(look: TextLook): SpanStyle {
        val lines = listOfNotNull(
            TextDecoration.Underline.takeIf { look.underline == true },
            TextDecoration.LineThrough.takeIf { look.strike == true }
        )
        val decoration = when {
            lines.isNotEmpty() -> TextDecoration.combine(lines)
            look.underline == false || look.strike == false -> TextDecoration.None
            else -> null
        }
        // Readable here: a colour (or highlight) picked for the website's
        // background can all but vanish on the app's. With a highlight and
        // no colour of its own, the chat's text has to read on it too.
        val color = look.color?.let { readableColor(look, it) }
            ?: if (look.background != null) readableColor(look, PAGE_TEXT) else null
        val style = SpanStyle(
            color = color?.let { Color(it) } ?: Color.Unspecified,
            fontSize = look.scale?.em ?: TextUnit.Unspecified,
            fontWeight = look.bold?.let { if (it) FontWeight.Bold else FontWeight.Normal },
            fontStyle = look.italic?.let { if (it) FontStyle.Italic else FontStyle.Normal },
            background = look.background?.let { Color(it) } ?: Color.Unspecified,
            textDecoration = decoration,
            shadow = look.shadow?.let { Shadow(Color(it.color), Offset(it.x * CSS_PX, it.y * CSS_PX), it.blur * CSS_PX) },
            letterSpacing = look.letterSpacingEm?.em ?: TextUnit.Unspecified,
            fontFeatureSettings = if (look.smallCaps == true) "smcp" else null,
            fontFamily = when (look.fontFamily) {
                "monospace" -> FontFamily.Monospace
                "serif" -> FontFamily.Serif
                "cursive" -> FontFamily.Cursive
                "sans-serif" -> FontFamily.SansSerif
                else -> null
            }
        )
        val gradient = look.gradient ?: return style
        // On no highlight, or label: Android draws that box with the text's
        // brush too, so the letters would be lost in it.
        return style.merge(
            SpanStyle(
                brush = TextGradient(gradient.map { Color(readableArgb(it, PAGE)) }, look.gradientOverAll),
                background = Color.Transparent
            )
        )
    }

    /** A plain emote. The id IS the url, so ChatRow can build the content
     *  map straight from imageUrls. EMOTE_TAG separately carries the
     *  shortcode so tapping the emote can insert the same text the emote
     *  picker would, not the image URL. */
    private fun appendEmote(builder: AnnotatedString.Builder, ctx: RenderCtx, src: String, code: String) {
        beforeContent(builder, ctx)
        ctx.emotesDrawn++
        ctx.images.add(src)
        builder.pushStringAnnotation(EMOTE_TAG, code)
        builder.appendInlineContent(src, code)
        builder.pop()
    }

    /** An emote (or two, stacked) drawn with a modifier. Tapping it inserts
     *  the whole thing, modifier included, as typed. */
    private fun appendFx(
        builder: AnnotatedString.Builder,
        ctx: RenderCtx,
        modifier: EmoteModifier,
        urls: List<String>,
        code: String
    ) {
        beforeContent(builder, ctx)
        ctx.emotesDrawn++
        val id = (listOf(FX_PREFIX + modifier.name) + urls).joinToString(FX_SEPARATOR)
        ctx.fx[id] = EmoteFx(modifier, urls, ctx.effects.baseEmotePx)
        ctx.images.add(id)
        builder.pushStringAnnotation(EMOTE_TAG, code)
        builder.appendInlineContent(id, code)
        builder.pop()
    }

    /** A stacking modifier's first emote that never got a second one to go
     *  on top of it: drawn on its own, with the modifier's style. */
    private fun flushStack(builder: AnnotatedString.Builder, ctx: RenderCtx) {
        val base = ctx.stackBase ?: return
        val mod = ctx.pendingModifier
        ctx.stackBase = null
        ctx.pendingModifier = null
        if (mod == null) appendEmote(builder, ctx, base, ctx.stackBaseCode)
        else appendFx(builder, ctx, mod.copy(stacks = false), listOf(base), "${ctx.pendingModifierCode} ${ctx.stackBaseCode}")
    }

    private const val FX_PREFIX = "fx:"
    private const val FX_SEPARATOR = "\u001F"

    /**
     * A `[spoiler]`/`<span class="spoiler">` span, or all of a message sent
     * with /sp. Always gets a SPOILER_TAG annotation carrying its own index,
     * whether hidden or not, so ChatRow can find "which spoiler is under this
     * tap" even for one that's already revealed (tapping its plain text again
     * re-hides it — see ChatRow).
     * Hidden: a solid blank run (see HIDDEN_SPOILER), with any links and
     * emotes inside as plain hidden text (see RenderCtx.inHiddenSpoiler).
     * Revealed: no special style at all.
     */
    private fun spoiler(child: Element, builder: AnnotatedString.Builder, ctx: RenderCtx) {
        val index = ctx.spoilerIndex++
        val hidden = !ctx.revealSpoilers && index !in ctx.revealedSpoilers
        builder.pushStringAnnotation(SPOILER_TAG, index.toString())
        builder.pushStyle(if (hidden) HIDDEN_SPOILER else SpanStyle())
        val outer = ctx.inHiddenSpoiler
        ctx.inHiddenSpoiler = outer || hidden
        walk(child, builder, ctx)
        ctx.inHiddenSpoiler = outer
        builder.pop(); builder.pop()
    }

    private fun styled(style: SpanStyle, child: Element, builder: AnnotatedString.Builder, ctx: RenderCtx) {
        builder.pushStyle(style)
        walk(child, builder, ctx)
        builder.pop()
    }

    /**
     * [rendered] with its links taken out (Niconico comments, which nobody
     * can tap), and the spaces either side of each closed up.
     */
    fun withoutLinks(rendered: Rendered): Rendered {
        val text = rendered.text
        val links = text.getStringAnnotations(LINK_TAG, 0, text.length)
        if (links.isEmpty()) return rendered
        val stripped = cutOut(text, links)
        return rendered.copy(
            text = stripped,
            soloEmoteCount = soloEmoteCount(stripped, rendered.imageUrls)
        )
    }

    /**
     * Just [rendered]'s text: its emotes and pictures left out, and the
     * spaces either side of each closed up (Niconico comments with "text
     * only" on). Blank when there's nothing else, so a message that's only
     * emotes doesn't fly.
     */
    fun textOnly(rendered: Rendered): Rendered {
        val text = rendered.text
        val images = text.getStringAnnotations(EMOTE_TAG, 0, text.length) +
            text.getStringAnnotations(PICTURE_TAG, 0, text.length)
        if (images.isEmpty()) return rendered
        return rendered.copy(text = cutOut(text, images), imageUrls = emptyList(), soloEmoteCount = 0, fx = emptyMap())
    }

    /** [text] without [spans], keeping everything else's styles, and the
     *  spaces either side of each closed up. */
    private fun cutOut(text: AnnotatedString, spans: List<AnnotatedString.Range<String>>): AnnotatedString {
        val cut = BooleanArray(text.length)
        for (span in spans) for (i in span.start until span.end) cut[i] = true
        // Left in: whatever isn't cut, minus a space after another space
        // (or at the start) once what was between them is gone.
        val keep = BooleanArray(text.length)
        var lastKeptIsSpace = true
        for (i in text.indices) {
            if (cut[i]) continue
            val space = text[i].isWhitespace()
            if (space && lastKeptIsSpace) continue
            keep[i] = true
            lastKeptIsSpace = space
        }
        var end = text.length
        while (end > 0 && (!keep[end - 1] || text[end - 1].isWhitespace())) end--
        return buildAnnotatedString {
            var i = 0
            while (i < end) {
                if (!keep[i]) { i++; continue }
                var j = i
                while (j < end && keep[j]) j++
                append(text.subSequence(i, j))
                i = j
            }
        }
    }

    /**
     * Just [rendered]'s emotes, a space apart, with everything else left out
     * (Niconico comments with "emotes only" on). Blank when it has none.
     */
    fun emotesOnly(rendered: Rendered): Rendered {
        val text = rendered.text
        val only = buildAnnotatedString {
            text.getStringAnnotations(EMOTE_TAG, 0, text.length).sortedBy { it.start }.forEachIndexed { i, emote ->
                if (i > 0) append(" ")
                append(text.subSequence(emote.start, emote.end))
            }
        }
        return rendered.copy(text = only, soloEmoteCount = soloEmoteCount(only, rendered.imageUrls))
    }

    fun linkAt(text: AnnotatedString, offset: Int): String? =
        text.getStringAnnotations(LINK_TAG, offset, offset).firstOrNull()?.item

    fun emoteAt(text: AnnotatedString, offset: Int): String? =
        text.getStringAnnotations(EMOTE_TAG, offset, offset).firstOrNull()?.item

    /** The tapped spoiler's own index (see SPOILER_TAG), after those of any
     *  it's within (a "[sp]" in a message sent with /sp), or none if the tap
     *  didn't land on one — ChatRow flips an index in or out of its
     *  per-message revealed set, which re-renders this same message with
     *  that one spoiler shown or hidden again. */
    fun spoilersAt(text: AnnotatedString, offset: Int): List<Int> =
        text.getStringAnnotations(SPOILER_TAG, offset, offset).mapNotNull { it.item.toIntOrNull() }.sorted()

    /**
     * Only bare http/https runs become links. Text CyTube already wrapped in an
     * <a> is handled by the "a" branch above; this covers everything the server
     * left as plain text, which is most of it.
     */
    private val URL_PATTERN = Regex("https?://[^\\s<>\"']+")

    /**
     * [link] less the punctuation at its end that's almost never part of it:
     * . , ! ? ; : and a ) or ] that closes nothing opened in it. One that does
     * close a bracket in the address stays, as in Wikipedia's ".../Foo_(bar)",
     * which used to lose it and open the wrong page.
     */
    internal fun trimLinkEnd(link: String): String {
        var end = link.length
        while (end > 0) {
            val drop = when (link[end - 1]) {
                '.', ',', '!', '?', ';', ':' -> true
                ')' -> unclosed(link, end, '(', ')')
                ']' -> unclosed(link, end, '[', ']')
                else -> false
            }
            if (!drop) break
            end--
        }
        return link.substring(0, end)
    }

    /** Whether the first [end] characters of [text] close more [close]
     *  brackets than they [open]. */
    private fun unclosed(text: String, end: Int, open: Char, close: Char): Boolean {
        var depth = 0
        for (i in 0 until end) {
            when (text[i]) {
                open -> depth++
                close -> depth--
            }
        }
        return depth < 0
    }

    /** A link is only marked here (LINK_TAG), not drawn as one: its colour
     *  and underline are added afterwards (see withLinkColor), so one parse
     *  serves every caller whatever its theme, and hybrid chat, which wants
     *  links as plain text, just leaves them off. */
    private fun AnnotatedString.Builder.appendLinkified(text: String) {
        if (!text.contains("http", ignoreCase = true)) {
            append(text)
            return
        }
        var last = 0
        for (m in URL_PATTERN.findAll(text)) {
            if (m.range.first > last) append(text.substring(last, m.range.first))
            val url = trimLinkEnd(m.value)
            pushStringAnnotation(LINK_TAG, url)
            append(url)
            pop()
            append(m.value.substring(url.length))
            last = m.range.last + 1
        }
        if (last < text.length) append(text.substring(last))
    }

}
