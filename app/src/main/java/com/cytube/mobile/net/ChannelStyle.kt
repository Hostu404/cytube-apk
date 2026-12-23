package com.cytube.mobile.net

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The parts of a channel's own CSS (Channel Settings > Edit > CSS, sent to
 * every viewer on joining as "channelCSSJS") that the app can honour:
 *
 *  - Emote modifiers. A channel adds emotes named like "/reverse" and CSS
 *    such as `[title="/reverse"] {display: none}` plus
 *    `[title="/reverse"] + .channel-emote {transform: scaleX(-1)}`: typing
 *    "/reverse pepe" hides the modifier and flips the emote after it. Read
 *    from the CSS itself, not a built-in list, so each channel's own
 *    modifiers (names, values, animations) work as they do on its page, and
 *    an emote that merely happens to be called "/flip" does nothing on a
 *    channel without a rule for it.
 *  - Staff name colours (.userlist_owner, .userlist_op, ...), honoured as
 *    the website honours them: see NameColors.websiteColor.
 *  - A colour filter it puts over the chat or the whole page, a channel
 *    going black and white for an event, say: see PageFilters.
 *  - What it adds to someone's name in chat, a cake on their birthday, say:
 *    see NameFlair.
 *  - How it draws chat text with a class: what a chat filter makes of
 *    "/red hello" (<span class="redtext">) — colour, size, glow, a rainbow.
 *  - The page's background picture, and one on the channel notice, drawn
 *    behind the top of the channel screen (see ChannelHeader), and the
 *    stylesheets it @imports, which may hold them instead.
 *
 * Everything else in the CSS is page layout for the website and is ignored.
 * Like the rest of net/, a channel's CSS is untrusted: parsing never throws
 * and only ever produces numbers, colours and https addresses.
 */
@Immutable
class ChannelStyle(
    val effects: EmoteEffects,
    val nameColors: NameColors,
    /** The picture the CSS puts behind the whole page: a full-page
     *  background layer it draws (a fixed, full-size element behind
     *  everything else, like v4c's #cv4_bg), which covers the page's own
     *  background, else the background of body, html, #wrap or #mainpage.
     *  Null for none. */
    val pageBackground: ChannelBackground? = null,
    /** The picture the CSS puts behind the channel notice (#motd, #motdwrap
     *  or #motdrow); null for none. */
    val motdBackground: ChannelBackground? = null,
    /** The stylesheets it @imports (https, not font or icon sets), which a
     *  channel's background can be in instead. */
    val imports: List<String> = emptyList(),
    /** Whose chat messages it hides (see HiddenMessages). */
    val hiddenMessages: HiddenMessages = HiddenMessages.NONE,
    /** The colour filters it sets on the page around the chat (see
     *  ChatFilters, which puts them together with the linked stylesheets'). */
    val pageFilters: PageFilters = PageFilters.NONE,
    /** What it adds to people's names in chat (see NameFlair). */
    val nameFlairs: NameFlairs = NameFlairs.NONE,
    /** How the classes it floats over the page move, by class (see
     *  Floater): falling snow, with the notice's flakes (see Snowfall). */
    val floaters: Map<String, Floater> = emptyMap(),
    /** What it adds to people's names in the user list, and how it draws
     *  them there (.userlist-Name, its ::after): see NameFlair. */
    val userListFlairs: NameFlairs = NameFlairs.NONE,
    /** Its @keyframes, by name, for the channel's other stylesheets to use
     *  (an animation can be in one and its keyframes in another). */
    val keyframes: Map<String, List<CssKeyframe>> = emptyMap(),
    /** Animations its rules name that it has no keyframes for: read again
     *  with another stylesheet's, they may (see parse). */
    val missingAnimations: Set<String> = emptySet()
) {
    companion object {
        val EMPTY = ChannelStyle(EmoteEffects.NONE, NameColors.NONE)

        /** CSS longer than this is cut off before parsing. */
        private const val MAX_CSS_CHARS = 200_000

        /** Everything the page's stylesheets come to, together. */
        private const val MAX_PAGE_CSS_CHARS = 1_000_000

        /**
         * The order a channel's stylesheets are in on its page, which decides
         * which of two rules wins a tie: its External CSS, then what its own
         * CSS @imports, its own CSS (null here), then what its script adds to
         * the page, each after what it imports in turn ([importsOf]). One
         * that's on the page twice (imported, and added by the script too)
         * counts where it's last: its later copy's rules win the tie.
         */
        fun pageOrder(
            external: String?,
            ownImports: List<String>,
            scriptSheets: List<String>,
            importsOf: (String) -> List<String>
        ): List<String?> {
            val order = ArrayList<String?>()
            fun add(url: String, depth: Int) {
                if (depth > MAX_IMPORT_DEPTH) return
                for (imported in importsOf(url)) add(imported, depth + 1)
                order.remove(url)
                order.add(url)
            }
            external?.let { add(it, 0) }
            for (url in ownImports) add(url, 0)
            order.add(null)
            for (url in scriptSheets) add(url, 0)
            return order
        }

        private const val MAX_IMPORT_DEPTH = 3

        /**
         * A channel's stylesheets read as one, as the browser reads the page:
         * [sheets] are each one's text and its own address, in the order the
         * page has them (the ones it links first, its own CSS last). Every
         * rule takes its place in one cascade, so two sheets styling the same
         * thing add up (a name's colour in one, its size in another) rather
         * than one replacing the other, and an animation can have its
         * keyframes in another sheet. Each sheet's relative addresses are
         * made absolute against its own first, and each is closed off (an
         * unclosed comment or rule ends with it, as in the browser), so one
         * can't swallow the next. [base] is the channel page's address.
         */
        fun parsePage(sheets: List<Pair<String, String?>>, base: String?): ChannelStyle {
            // Over the budget, the earliest sheets are left out, never the
            // latest: they win the cascade (the channel's own CSS, after its
            // linked ones, most of all). Whole sheets, so none is cut short.
            val kept = ArrayList<String>()
            var total = 0
            for ((css, sheetBase) in sheets.asReversed()) {
                val text = absoluteUrls(closedOff(stripComments(css.take(MAX_CSS_CHARS))), sheetBase)
                if (kept.isNotEmpty() && total + text.length + 1 > MAX_PAGE_CSS_CHARS) break
                kept += text
                total += text.length + 1
            }
            val text = kept.asReversed().joinToString("\n")
            return runCatching { CssReader(text.take(MAX_PAGE_CSS_CHARS), base).read() }.getOrDefault(EMPTY)
        }

        /** [base] is the address relative ones in it are relative to: the
         *  stylesheet's own, or the channel page's for the channel's CSS.
         *  [sharedKeyframes]: the channel's other stylesheets' @keyframes,
         *  for animations whose keyframes aren't in this one. */
        fun parse(css: String, base: String? = null, sharedKeyframes: Map<String, List<CssKeyframe>> = emptyMap()): ChannelStyle =
            runCatching { CssReader(css.take(MAX_CSS_CHARS), base, sharedKeyframes).read() }
            .getOrDefault(EMPTY)
    }
}

/** A picture a channel shows behind its page: an https address, how opaque
 *  its CSS draws it, whether it keeps pixel art's hard edges
 *  (image-rendering: pixelated) rather than being smoothed when enlarged,
 *  which part of it to keep when it's cropped to fit, from its
 *  background-position: -1 the left (or top) edge, 0 the middle, 1 the
 *  right (or bottom); null where the CSS doesn't say, for the app to pick
 *  the part with the most going on. And whether it
 *  repeats: drawn at its own size, tiled, as a pattern is, rather than
 *  sized to fill (CSS's default, unless it says no-repeat or a size such
 *  as cover). */
@Immutable
data class ChannelBackground(
    val url: String,
    val opacity: Float = 1f,
    val pixelated: Boolean = false,
    val alignX: Float? = null,
    val alignY: Float? = null,
    val repeat: Boolean = false
) {
    internal fun at(position: Pair<Float?, Float?>?): ChannelBackground =
        position?.let { copy(alignX = it.first, alignY = it.second) } ?: this

    /** As one line of text, for remembering it between visits ([decode]). */
    fun encode(): String = listOf(
        url, opacity.toString(), pixelated.toString(), alignX?.toString().orEmpty(),
        alignY?.toString().orEmpty(), repeat.toString()
    ).joinToString("\t")

    companion object {
        /** The background a rule's declarations draw, [url] being its picture. */
        internal fun from(url: String, decls: Map<String, String>): ChannelBackground =
            ChannelBackground(url, repeat = backgroundRepeats(decls) ?: true).at(backgroundPosition(decls))

        /** What [encode] wrote, or null for anything else. */
        fun decode(text: String): ChannelBackground? = runCatching {
            val parts = text.split('\t')
            if (parts.size != 6) return null
            ChannelBackground(
                url = webAddress(parts[0]) ?: return null,
                opacity = parts[1].toFloat().coerceIn(MIN_BACKGROUND_OPACITY, 1f),
                pixelated = parts[2].toBooleanStrict(),
                alignX = parts[3].toFloatOrNull()?.coerceIn(-1f, 1f),
                alignY = parts[4].toFloatOrNull()?.coerceIn(-1f, 1f),
                repeat = parts[5].toBooleanStrict()
            )
        }.getOrNull()
    }
}

/** Name colours by rank, as ARGB, from the channel's CSS; null where it
 *  sets none. Rank classes follow CyTube's getNameColor (util.js). */
@Immutable
data class NameColors(
    val siteAdmin: Int? = null,
    val owner: Int? = null,
    val moderator: Int? = null,
    val guest: Int? = null,
    /** .userlist_item: every name without a colour of its own. */
    val everyone: Int? = null,
    /** Which of the rank colours above the website shows over CyTube's own
     *  (see websiteColor): bits of [SITE_ADMIN], [OWNER], [MODERATOR] and
     *  [GUEST], for one its CSS sets !important, or on the name itself. */
    val overriding: Int = 0
) {
    fun forRank(rank: Double): Int? = ownForRank(rank) ?: everyone

    /** The colour for [rank]'s own class, without falling back to the one
     *  for everyone. */
    fun ownForRank(rank: Double): Int? = when (rankClass(rank)) {
        SITE_ADMIN -> siteAdmin
        OWNER -> owner
        MODERATOR -> moderator
        GUEST -> guest
        else -> null
    }

    /**
     * [rank]'s name colour as the website shows it: in the user list, and in
     * chat on a message that carries its sender's rank (ChatMessage.modFlair).
     * CyTube's own stylesheet sets the rank colours !important, so the
     * channel's colour only shows where its CSS sets it !important too (or
     * on the name itself); elsewhere it's the colour of cytu.be's default
     * theme ([CYTUBE]). Null for a rank CyTube doesn't colour (members and
     * leaders).
     */
    fun websiteColor(rank: Double): Int? {
        val cls = rankClass(rank)
        if (cls == 0) return null
        return (if ((overriding and cls) != 0) ownForRank(rank) else null) ?: CYTUBE.ownForRank(rank)
    }

    /** These colours with [later]'s (a stylesheet after this one on the
     *  page) over them: the later one's, but an overriding colour (see
     *  [overriding]) isn't undone by one that isn't, as with !important. */
    fun then(later: NameColors): NameColors {
        var bits = 0
        fun pick(mine: Int?, theirs: Int?, bit: Int): Int? {
            val mineWins = mine != null && (overriding and bit) != 0
            val theirsWin = theirs != null && (later.overriding and bit) != 0
            val keepMine = theirs == null || (mineWins && !theirsWin)
            if (if (keepMine) mineWins else theirsWin) bits = bits or bit
            return if (keepMine) mine else theirs
        }
        return NameColors(
            siteAdmin = pick(siteAdmin, later.siteAdmin, SITE_ADMIN),
            owner = pick(owner, later.owner, OWNER),
            moderator = pick(moderator, later.moderator, MODERATOR),
            guest = pick(guest, later.guest, GUEST),
            everyone = later.everyone ?: everyone,
            overriding = bits
        )
    }

    companion object {
        val NONE = NameColors()

        const val SITE_ADMIN = 1
        const val OWNER = 2
        const val MODERATOR = 4
        const val GUEST = 8

        /** cytu.be's own rank colours, as its default theme (slate) draws
         *  them: CyTube's stylesheet's (cytube.css), with the theme's orange
         *  for owners and admins. */
        val CYTUBE = NameColors(
            siteAdmin = 0xFFCC0000.toInt(),
            owner = 0xFFFF9900.toInt(),
            moderator = 0xFF00AA00.toInt(),
            guest = 0xFF888888.toInt()
        )

        /** Which rank class CyTube gives [rank] (getNameColor); 0 for none. */
        fun rankClass(rank: Double): Int = when {
            rank >= 255 -> SITE_ADMIN
            rank >= 3 -> OWNER
            rank >= 2 -> MODERATOR
            rank <= 0.0 -> GUEST
            else -> 0
        }

        /** The bit for a .userlist_ class's name (siteadmin, owner, op,
         *  guest); 0 for any other. */
        internal fun classBit(name: String): Int = when (name) {
            "siteadmin" -> SITE_ADMIN
            "owner" -> OWNER
            "op" -> MODERATOR
            "guest" -> GUEST
            else -> 0
        }
    }
}

/**
 * How the channel's CSS draws chat text with a class: what a chat filter
 * makes of "/red hello" (<span class="redtext">), or its own greentext.
 * Only what a line of chat can show; null for what the CSS leaves alone.
 * Colours are ARGB.
 */
@Immutable
data class TextLook(
    val color: Int? = null,
    /** Behind the text, like a highlighter. */
    val background: Int? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Boolean? = null,
    val strike: Boolean? = null,
    /** Its size against the text around it: 1.5 for 150%. */
    val scale: Float? = null,
    /** A glow or shadow round the letters (text-shadow). */
    val shadow: TextShadow? = null,
    /** Colours running across the text, left to right: a gradient the
     *  text is cut out of (background-clip: text). */
    val gradient: List<Int>? = null,
    /** Its colour changing over time (a rainbow): keyframes that set the
     *  colour, or turn its hue; or its glow moving (keyframes that set its
     *  text-shadow). */
    val animation: CssAnimation? = null,
    /** Space between its letters, in em (letter-spacing; px as a share of
     *  the page's 16px). */
    val letterSpacingEm: Float? = null,
    /** In small capitals (font-variant: small-caps, petite-caps). */
    val smallCaps: Boolean? = null,
    /** Its letters' case: "upper", "lower" or "capitalize" (text-transform);
     *  "none" for as written. */
    val textCase: String? = null,
    /** The kind of typeface it asks for, of those every phone has:
     *  "monospace", "serif" or "cursive"; "sans-serif" for the usual. No
     *  font is ever downloaded. */
    val fontFamily: String? = null,
    /** How it moves (a shake, a spin, a marquee): see TextMotion. Whether
     *  it does where it's drawn is up to how it's shown there (see
     *  TextMotion.applying). */
    val motion: TextMotion? = null,
    /** Its [gradient] is over the words in it that have a colour of their own
     *  too (a link, a red word): the text's fill is see-through
     *  (-webkit-text-fill-color), which goes before any colour. One made with
     *  a see-through colour only is under those. */
    val gradientOverAll: Boolean = false
) {
    /** These, with [under]'s for whatever these don't set. */
    fun over(under: TextLook): TextLook = TextLook(
        color ?: under.color,
        background ?: under.background,
        bold ?: under.bold,
        italic ?: under.italic,
        underline ?: under.underline,
        strike ?: under.strike,
        scale ?: under.scale,
        shadow ?: under.shadow,
        gradient ?: under.gradient,
        animation ?: under.animation,
        letterSpacingEm ?: under.letterSpacingEm,
        smallCaps ?: under.smallCaps,
        textCase ?: under.textCase,
        fontFamily ?: under.fontFamily,
        motion ?: under.motion,
        if (gradient != null) gradientOverAll else under.gradientOverAll
    )

    /** Whether its colour or glow changes over time (see [colorAt] and
     *  [shadowAt]). */
    val animatesColor: Boolean get() = animation != null

    private val shadowPoints by lazy { animation?.points({ it.shadow }, shadow ?: NO_SHADOW).orEmpty() }

    /** Its glow [elapsedMs] into its animation; null when it has none that
     *  moves its glow. */
    fun shadowAt(elapsedMs: Long): TextShadow? {
        val anim = animation ?: return null
        val progress = anim.progressAt(elapsedMs) ?: return null
        return anim.valueAt(progress, shadowPoints) { a, b, t ->
            TextShadow(lerpArgb(a.color, b.color, t), a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.blur + (b.blur - a.blur) * t)
        }
    }

    private val colorPoints by lazy { animation?.points({ it.color }, color ?: WHITE).orEmpty() }
    private val huePoints by lazy {
        animation?.points({ k -> k.filter?.firstOrNull { it.name == "hue-rotate" }?.let { it.args.firstOrNull()?.degrees() ?: 0f } }, 0f).orEmpty()
    }

    /** Its colour [elapsedMs] into its animation; null when it has none
     *  running. */
    fun colorAt(elapsedMs: Long): Int? {
        val anim = animation ?: return null
        val progress = anim.progressAt(elapsedMs) ?: return null
        anim.valueAt(progress, colorPoints, ::lerpArgb)?.let { return it }
        val base = color ?: return null
        val degrees = anim.valueAt(progress, huePoints) { a, b, t -> a + (b - a) * t } ?: return null
        return turnHue(base, degrees)
    }

    companion object {
        private const val WHITE = 0xFFFFFFFF.toInt()
        private val NO_SHADOW = TextShadow(0, 0f, 0f, 0f)
    }
}

/** text-shadow: [x], [y] and [blur] in CSS px. */
@Immutable
data class TextShadow(val color: Int, val x: Float, val y: Float, val blur: Float)

/** A channel's emote modifiers, by the modifier emote's name ("/reverse"). */
@Immutable
class EmoteEffects(
    val modifiers: Map<String, EmoteModifier>,
    /** The channel's own emote size cap (`.channel-emote {max-height}`):
     *  what its px values in transforms are measured against. */
    val baseEmotePx: Float = DEFAULT_EMOTE_PX,
    /** How it draws chat text with a class, by class name (see TextLook):
     *  kept with the emotes' effects so everything that draws chat gets
     *  them, and a change re-renders it. */
    val textLooks: Map<String, TextLook> = emptyMap(),
    /** Whether chat text is drawn the channel's way at all: with
     *  [textLooks], and the style and colour a filter writes into a
     *  message itself. */
    val styledText: Boolean = false,
    /** Pictures the CSS hides by address (`img[src="…"] {display: none}`,
     *  an emote a channel turned off, say), as resolveMediaUrl gives them:
     *  chat leaves them out, as the website does. */
    val hiddenImages: Set<String> = emptySet(),
    /** The channel's own limits on emotes in a message (see EmoteLimit);
     *  empty for none, and every emote shows. */
    val emoteLimits: List<EmoteLimit> = emptyList(),
    /** How emotes inside text with a class are drawn (`.dogflip img
     *  {animation: …}`: what a chat filter's `<span class="dogflip">` does
     *  to the emotes in it), by class, as modifiers. */
    val classFx: Map<String, EmoteModifier> = emptyMap(),
    /** Classes the CSS takes off the page and keeps moving (position:
     *  fixed, with an endless animation): falling snow and the like, which
     *  floats over the website rather than sitting in the text, so the
     *  notice and chat leave them out. */
    val floating: Set<String> = emptySet(),
    /** How many emotes a message shows at most, as the channel's script
     *  sets it (see ChannelScript.emotesPerMessage); null for no limit. */
    val emotesPerMessage: Int? = null
,
    /** Classes the CSS puts on lines of their own (display: block, flex,
     *  grid…): a notice's <span class="announce-line">. */
    val lineClasses: Set<String> = emptySet(),
    /** Classes the CSS keeps within a line though their tag is a box
     *  (display: inline, inline-block…). */
    val inlineClasses: Set<String> = emptySet(),
    /** Of [styledText], the colours alone (TV: see TextLook.colorsOnly). */
    val textColorsOnly: Boolean = false
) {
    /** The same, with chat text drawn the channel's way ([looks]) or not;
     *  with [colorsOnly], in its colours and otherwise as usual. */
    fun withTextLooks(looks: Map<String, TextLook>, styled: Boolean, colorsOnly: Boolean = false): EmoteEffects =
        if (looks == textLooks && styled == styledText && colorsOnly == textColorsOnly) this
        else copy(textLooks = looks, styledText = styled, textColorsOnly = colorsOnly)

    /** The same, with [limits] on emotes in a message. */
    fun withEmoteLimits(limits: List<EmoteLimit>): EmoteEffects =
        if (limits == emoteLimits) this else copy(emoteLimits = limits)

    /** The same, with [fx] for emotes inside text with a class. */
    fun withClassFx(fx: Map<String, EmoteModifier>): EmoteEffects =
        if (fx == classFx) this else copy(classFx = fx)

    /** The same, with [classes] left out as floating decoration. */
    fun withFloating(classes: Set<String>): EmoteEffects =
        if (classes == floating) this else copy(floating = classes)

    /** The same, with [mods] as its modifiers: the channel's own and those
     *  of the stylesheets it links. */
    fun withModifiers(mods: Map<String, EmoteModifier>): EmoteEffects =
        if (mods == modifiers) this else copy(modifiers = mods)

    /** The same, showing at most [limit] emotes a message (null for no limit). */
    fun withEmotesPerMessage(limit: Int?): EmoteEffects =
        if (limit == emotesPerMessage) this else copy(emotesPerMessage = limit)

    /** The same, with [line] and [inline] as the classes on lines of their
     *  own and within a line. */
    fun withLineClasses(line: Set<String>, inline: Set<String>): EmoteEffects =
        if (line == lineClasses && inline == inlineClasses) this else copy(lineClasses = line, inlineClasses = inline)

    private fun copy(
        modifiers: Map<String, EmoteModifier> = this.modifiers,
        textLooks: Map<String, TextLook> = this.textLooks,
        styledText: Boolean = this.styledText,
        emoteLimits: List<EmoteLimit> = this.emoteLimits,
        classFx: Map<String, EmoteModifier> = this.classFx,
        floating: Set<String> = this.floating,
        emotesPerMessage: Int? = this.emotesPerMessage,
        lineClasses: Set<String> = this.lineClasses,
        inlineClasses: Set<String> = this.inlineClasses,
        textColorsOnly: Boolean = this.textColorsOnly
    ) = EmoteEffects(
        modifiers, baseEmotePx, textLooks, styledText, hiddenImages, emoteLimits, classFx, floating,
        emotesPerMessage, lineClasses, inlineClasses, textColorsOnly
    )

    companion object {
        /** CyTube's own default cap for .channel-emote. */
        const val DEFAULT_EMOTE_PX = 200f
        val NONE = EmoteEffects(emptyMap())
    }
}

/**
 * Whose chat messages a channel's CSS hides, as the website does: a rule
 * hiding the message itself, `.chat-msg-Name {display: none}` for a name
 * ([names]) or `div[class^='chat-msg-Spam'] {display: none}` for every name
 * starting with it ([prefixes]), as channels hide a spam bot's many names.
 * As on the page, the name has to match exactly, capitals and all.
 */
@Immutable
data class HiddenMessages(
    val names: Set<String> = emptySet(),
    val prefixes: Set<String> = emptySet(),
    /** Kinds of message it hides by their class (`.server-whisper {display:
     *  none}`): a message's meta.addClass. */
    val classes: Set<String> = emptySet()
) {
    fun hides(username: String): Boolean =
        username in names || prefixes.any { username.startsWith(it) }

    /** Whether it hides messages of this kind (ChatMessage.addClass). */
    fun hidesKind(addClass: String?): Boolean = addClass != null && addClass in classes

    companion object {
        val NONE = HiddenMessages()
    }
}

/**
 * One modifier emote. [target] is how it changes the emote after it.
 * [stacks] (a negative margin-right, as "/overlay" uses) draws the emote
 * after that one on top of the target instead of beside it; [top] is any
 * style the CSS gives that second emote ("/fadeinto").
 */
@Immutable
data class EmoteModifier(
    val name: String,
    val hidden: Boolean,
    val stacks: Boolean,
    val target: EmoteStyle,
    val top: EmoteStyle = EmoteStyle()
)

/** A CSS number as written: 1.5, 20%, 4px, 90deg. */
data class CssValue(val number: Float, val unit: String) {
    fun degrees(): Float = when (unit) {
        "rad" -> Math.toDegrees(number.toDouble()).toFloat()
        "turn" -> number * 360f
        "grad" -> number * 0.9f
        else -> number
    }

    /** As a plain amount: 50% is 0.5. */
    fun amount(): Float = if (unit == "%") number / 100f else number
}

/** A CSS function call such as rotate(90deg) or hue-rotate(130deg). */
data class CssFn(val name: String, val args: List<CssValue>)

/** A CSS easing (animation-timing-function), applied per keyframe interval. */
sealed interface CssTiming {
    fun ease(x: Float): Float

    data object Linear : CssTiming {
        override fun ease(x: Float) = x
    }

    data class Bezier(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : CssTiming {
        override fun ease(x: Float): Float {
            if (x <= 0f) return 0f
            if (x >= 1f) return 1f
            // Find t with bezierX(t) = x by bisection (monotonic in x for
            // valid curves), then return bezierY(t).
            var lo = 0f
            var hi = 1f
            var t = x
            repeat(24) {
                val bx = curve(t, x1, x2)
                if (abs(bx - x) < 1e-4f) return curve(t, y1, y2)
                if (bx < x) lo = t else hi = t
                t = (lo + hi) / 2f
            }
            return curve(t, y1, y2)
        }

        private fun curve(t: Float, p1: Float, p2: Float): Float {
            val u = 1f - t
            return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t
        }
    }

    data class Steps(val count: Int, val jumpStart: Boolean) : CssTiming {
        override fun ease(x: Float): Float {
            val n = count.coerceAtLeast(1)
            val step = if (jumpStart) ceil(x * n) else floor(x * n)
            return (step / n).coerceIn(0f, 1f)
        }
    }
}

data class CssKeyframe(
    val offset: Float,
    val transform: List<CssFn>? = null,
    val filter: List<CssFn>? = null,
    val opacity: Float? = null,
    /** Its text colour (ARGB), for a chat text colour animation. */
    val color: Int? = null,
    /** Its text's glow or shadow (text-shadow), for a glow that moves. */
    val shadow: TextShadow? = null,
    /** Its offsets (left, top; right and bottom as negative ones), for
     *  text that moves from where it sits (see TextMotion). */
    val left: CssValue? = null,
    val top: CssValue? = null
)

data class CssAnimation(
    val keyframes: List<CssKeyframe>,
    val durationMs: Long,
    val delayMs: Long = 0L,
    val timing: CssTiming = CssTiming.Bezier(0.25f, 0.1f, 0.25f, 1f),
    /** Float.POSITIVE_INFINITY for `infinite`. */
    val iterations: Float = 1f,
    val fillForwards: Boolean = false,
    val alternate: Boolean = false
) {
    val isInfinite: Boolean get() = iterations.isInfinite()

    /** When it stops changing, from the start of the delay; null if never. */
    val endsAtMs: Long? get() = if (isInfinite) null else delayMs + (durationMs * iterations).toLong()

    /** Where in its keyframes it is (0..1) [elapsedMs] after it started, or
     *  null when it isn't running (before its delay, or finished without
     *  fill-mode forwards). */
    fun progressAt(elapsedMs: Long): Float? {
        if (durationMs <= 0L) return null
        val t = elapsedMs - delayMs
        if (t < 0L) return null
        val total = durationMs * iterations
        if (!isInfinite && t >= total) {
            if (!fillForwards) return null
            val lastIteration = ceil(iterations).toLong() - 1
            val end = (iterations - floor(iterations)).takeIf { it > 0f } ?: 1f
            return if (alternate && lastIteration % 2 == 1L) 1f - end else end
        }
        val iteration = t / durationMs
        val p = (t % durationMs).toFloat() / durationMs
        return if (alternate && iteration % 2 == 1L) 1f - p else p
    }

    /** The keyframes that set a property, as (offset, value), with [base]
     *  (the value outside the animation) at 0 and 1 where they don't. Empty
     *  when none set it. */
    fun <T : Any> points(get: (CssKeyframe) -> T?, base: T): List<Pair<Float, T>> {
        val points = keyframes.mapNotNull { k -> get(k)?.let { k.offset to it } }.toMutableList()
        if (points.isEmpty()) return points
        if (points.first().first > 0f) points.add(0, 0f to base)
        if (points.last().first < 1f) points.add(1f to base)
        return points
    }

    /** The value [points] give at [progress], eased between them as the
     *  animation's timing says; null for none. */
    fun <T : Any> valueAt(progress: Float, points: List<Pair<Float, T>>, lerp: (T, T, Float) -> T): T? {
        if (points.isEmpty()) return null
        for (i in 0 until points.size - 1) {
            val (o0, v0) = points[i]
            val (o1, v1) = points[i + 1]
            if (progress <= o1 || i == points.size - 2) {
                if (o1 <= o0) return v1
                val local = ((progress - o0) / (o1 - o0)).coerceIn(0f, 1f)
                return lerp(v0, v1, timing.ease(local))
            }
        }
        return points.last().second
    }
}

/** How a modifier draws an emote: CSS transform, filter, opacity, size and
 *  animation, as the channel's CSS gives them. */
@Immutable
data class EmoteStyle(
    val transform: List<CssFn> = emptyList(),
    val filter: List<CssFn> = emptyList(),
    val opacity: Float? = null,
    /** From a smaller max-height than the channel's usual ("/tiny"). */
    val sizeFactor: Float? = null,
    val originX: Float = 0.5f,
    val originY: Float = 0.5f,
    val animation: CssAnimation? = null
) {
    // Each property's keyframes, worked out once rather than on every frame
    // drawn (up to 30 a second per animated emote). Not part of equals: a
    // data class only compares its constructor's values.
    private val transformPoints by lazy { animation?.points({ it.transform }, transform).orEmpty() }
    private val filterPoints by lazy { animation?.points({ it.filter }, filter).orEmpty() }
    private val opacityPoints by lazy { animation?.points({ it.opacity }, opacity ?: 1f).orEmpty() }

    /**
     * How the emote looks [elapsedMs] after it appeared, for a box of
     * [width] x [height] px where one of the channel's CSS px is [pxScale]
     * px on screen.
     */
    fun frameAt(elapsedMs: Long, width: Float, height: Float, pxScale: Float): EmoteFrame {
        var transformNow = transform
        var filterNow = filter
        var opacityNow = opacity ?: 1f
        val anim = animation
        val progress = anim?.progressAt(elapsedMs)
        if (anim != null && progress != null) {
            transformNow = anim.valueAt(progress, transformPoints, ::lerpFns) ?: transform
            filterNow = anim.valueAt(progress, filterPoints, ::lerpFns) ?: filter
            opacityNow = anim.valueAt(progress, opacityPoints) { a, b, t -> a + (b - a) * t } ?: (opacity ?: 1f)
        }
        return buildFrame(transformNow, filterNow, opacityNow, width, height, pxScale)
    }
}

/** One moment of a styled emote, ready to draw. Translation and blur are in
 *  screen px; rotations in degrees; the origin as fractions of the box. */
class EmoteFrame(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationZ: Float = 0f,
    val rotationX: Float = 0f,
    val rotationY: Float = 0f,
    val alpha: Float = 1f,
    /** A 4x5 colour matrix (Android's layout, offsets 0..255), or null. */
    val colorMatrix: FloatArray? = null,
    val blurPx: Float = 0f,
    /** drop-shadow: x, y and blur, in screen px. */
    val shadow: FloatArray? = null
)

// ---- interpolation ----

private fun identityArgs(fn: CssFn): List<CssValue> = fn.args.map { v ->
    val one = when (fn.name) {
        "scale", "scalex", "scaley", "scale3d", "saturate", "brightness", "contrast", "opacity" -> 1f
        else -> 0f
    }
    CssValue(one, v.unit)
}

/** CSS interpolation of two transform or filter lists: function by function
 *  when they line up (a missing one counting as its identity), otherwise
 *  switching halfway. */
internal fun lerpFns(a: List<CssFn>, b: List<CssFn>, t: Float): List<CssFn> {
    if (a.isEmpty() && b.isEmpty()) return a
    val n = maxOf(a.size, b.size)
    val out = ArrayList<CssFn>(n)
    for (i in 0 until n) {
        val fa = a.getOrNull(i)
        val fb = b.getOrNull(i)
        val from = fa ?: CssFn(fb!!.name, identityArgs(fb))
        val to = fb ?: CssFn(fa!!.name, identityArgs(fa))
        if (from.name != to.name) return if (t < 0.5f) a else b
        val args = List(maxOf(from.args.size, to.args.size)) { j ->
            val va = from.args.getOrNull(j) ?: to.args.getOrNull(j)?.let { identityArgs(CssFn(to.name, listOf(it))).first() }
            val vb = to.args.getOrNull(j) ?: va
            CssValue(va!!.number + (vb!!.number - va.number) * t, vb.unit.ifEmpty { va.unit })
        }
        out.add(CssFn(from.name, args))
    }
    return out
}

// ---- turning a frame's CSS into numbers ----

private fun buildFrame(
    transform: List<CssFn>,
    filter: List<CssFn>,
    opacity: Float,
    width: Float,
    height: Float,
    pxScale: Float
): EmoteFrame {
    // Compose the 2D transform as an affine matrix [a c tx; b d ty], in the
    // order CSS applies the functions, then split it into what a graphics
    // layer takes (scale, rotation, translation about the origin).
    var a = 1f; var b = 0f; var c = 0f; var d = 1f; var tx = 0f; var ty = 0f
    var rotX = 0f; var rotY = 0f
    fun len(v: CssValue?, ref: Float): Float = when {
        v == null -> 0f
        v.unit == "%" -> v.number / 100f * ref
        else -> v.number * pxScale
    }
    fun translate(x: Float, y: Float) { tx += a * x + c * y; ty += b * x + d * y }
    fun linear(p: Float, q: Float, r: Float, s: Float) {
        // this = this * [p q; r s]
        val na = a * p + c * r; val nb = b * p + d * r
        val nc = a * q + c * s; val nd = b * q + d * s
        a = na; b = nb; c = nc; d = nd
    }
    fun rotate(deg: Float) {
        val rad = Math.toRadians(deg.toDouble())
        val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
        linear(cs, -sn, sn, cs)
    }
    for (fn in transform) {
        val args = fn.args
        when (fn.name) {
            "translate" -> translate(len(args.getOrNull(0), width), len(args.getOrNull(1), height))
            "translatex" -> translate(len(args.getOrNull(0), width), 0f)
            "translatey" -> translate(0f, len(args.getOrNull(0), height))
            "translate3d" -> translate(len(args.getOrNull(0), width), len(args.getOrNull(1), height))
            "scale", "scale3d" -> {
                val sx = args.getOrNull(0)?.amount() ?: 1f
                linear(sx, 0f, 0f, args.getOrNull(1)?.amount() ?: sx)
            }
            "scalex" -> linear(args.getOrNull(0)?.amount() ?: 1f, 0f, 0f, 1f)
            "scaley" -> linear(1f, 0f, 0f, args.getOrNull(0)?.amount() ?: 1f)
            "rotate", "rotatez" -> rotate(args.getOrNull(0)?.degrees() ?: 0f)
            "rotatex" -> rotX += args.getOrNull(0)?.degrees() ?: 0f
            "rotatey" -> rotY += args.getOrNull(0)?.degrees() ?: 0f
        }
    }
    var scaleX = hypot(a, b)
    var rotation: Float
    val scaleY: Float
    if (scaleX < 1e-6f) {
        scaleX = 0f; rotation = 0f; scaleY = d
    } else {
        rotation = Math.toDegrees(atan2(b, a).toDouble()).toFloat()
        // A mirror image reads as a turn of over 90 degrees plus a flip;
        // keep it as the flip it was written as (scaleX(-1)), which looks
        // the same but doesn't spin when animated.
        if (abs(rotation) > 90f) {
            scaleX = -scaleX
            rotation -= if (rotation > 0f) 180f else -180f
        }
        scaleY = (a * d - b * c) / scaleX
    }

    // Filters: CSS applies them left to right, so the combined colour matrix
    // is the last one's times ... times the first's.
    var matrix: FloatArray? = null
    var alpha = opacity
    var blur = 0f
    var shadow: FloatArray? = null
    for (fn in filter) {
        val v = fn.args.firstOrNull()
        val m: FloatArray? = when (fn.name) {
            "grayscale" -> grayscale((v?.amount() ?: 1f).coerceIn(0f, 1f))
            "sepia" -> sepia((v?.amount() ?: 1f).coerceIn(0f, 1f))
            "saturate" -> saturate(v?.amount() ?: 1f)
            "hue-rotate" -> hueRotate(v?.degrees() ?: 0f)
            "invert" -> invert((v?.amount() ?: 1f).coerceIn(0f, 1f))
            "brightness" -> scaleRgb(v?.amount() ?: 1f, 0f)
            "contrast" -> (v?.amount() ?: 1f).let { k -> scaleRgb(k, 127.5f * (1f - k)) }
            "opacity" -> { alpha *= (v?.amount() ?: 1f).coerceIn(0f, 1f); null }
            "blur" -> { blur = (v?.number ?: 0f) * pxScale; null }
            "drop-shadow" -> {
                val args = fn.args
                shadow = floatArrayOf(
                    (args.getOrNull(0)?.number ?: 0f) * pxScale,
                    (args.getOrNull(1)?.number ?: 0f) * pxScale,
                    (args.getOrNull(2)?.number ?: 0f) * pxScale
                )
                null
            }
            else -> null
        }
        if (m != null) matrix = if (matrix == null) m else multiply(m, matrix)
    }
    // Kept within reach of the emote's own place in the line: a channel's
    // CSS mustn't be able to cover the chat or the message box with an
    // image (scale(100), translate(5000px)), or hand the renderer values it
    // can't use (1e40, NaN).
    val reach = MAX_REACH * maxOf(width, height, 1f)
    fun finite(v: Float, default: Float) = if (v.isFinite()) v else default
    val safeMatrix = matrix?.takeIf { m -> m.all { it.isFinite() && abs(it) < 1e6f } }
    val safeShadow = shadow?.takeIf { sh -> sh.all { it.isFinite() } }?.let { sh ->
        floatArrayOf(sh[0].coerceIn(-height, height), sh[1].coerceIn(-height, height), sh[2].coerceIn(0f, height / 2f))
    }
    return EmoteFrame(
        translationX = finite(tx, 0f).coerceIn(-reach, reach),
        translationY = finite(ty, 0f).coerceIn(-reach, reach),
        scaleX = finite(scaleX, 1f).coerceIn(-MAX_SCALE, MAX_SCALE),
        scaleY = finite(scaleY, 1f).coerceIn(-MAX_SCALE, MAX_SCALE),
        rotationZ = finite(rotation, 0f) % 360f,
        rotationX = finite(rotX, 0f) % 360f,
        rotationY = finite(rotY, 0f) % 360f,
        alpha = finite(alpha, 1f).coerceIn(0f, 1f),
        colorMatrix = safeMatrix,
        blurPx = finite(blur, 0f).coerceIn(0f, height / 2f),
        shadow = safeShadow
    )
}

/** How far (in emote sizes) and how big an emote may be drawn. */
private const val MAX_REACH = 4f
private const val MAX_SCALE = 4f

// The filter matrices from the CSS Filter Effects spec, in Android's 4x5
// layout (rows R, G, B, A; columns R, G, B, A, offset 0..255).

private fun rgb3(m: FloatArray, offset: Float = 0f) = floatArrayOf(
    m[0], m[1], m[2], 0f, offset,
    m[3], m[4], m[5], 0f, offset,
    m[6], m[7], m[8], 0f, offset,
    0f, 0f, 0f, 1f, 0f
)

internal fun grayscale(amount: Float): FloatArray {
    val k = 1f - amount
    return rgb3(floatArrayOf(
        0.2126f + 0.7874f * k, 0.7152f - 0.7152f * k, 0.0722f - 0.0722f * k,
        0.2126f - 0.2126f * k, 0.7152f + 0.2848f * k, 0.0722f - 0.0722f * k,
        0.2126f - 0.2126f * k, 0.7152f - 0.7152f * k, 0.0722f + 0.9278f * k
    ))
}

internal fun sepia(amount: Float): FloatArray {
    val k = 1f - amount
    return rgb3(floatArrayOf(
        0.393f + 0.607f * k, 0.769f - 0.769f * k, 0.189f - 0.189f * k,
        0.349f - 0.349f * k, 0.686f + 0.314f * k, 0.168f - 0.168f * k,
        0.272f - 0.272f * k, 0.534f - 0.534f * k, 0.131f + 0.869f * k
    ))
}

internal fun saturate(s: Float) = rgb3(floatArrayOf(
    0.213f + 0.787f * s, 0.715f - 0.715f * s, 0.072f - 0.072f * s,
    0.213f - 0.213f * s, 0.715f + 0.285f * s, 0.072f - 0.072f * s,
    0.213f - 0.213f * s, 0.715f - 0.715f * s, 0.072f + 0.928f * s
))

internal fun hueRotate(deg: Float): FloatArray {
    val rad = Math.toRadians(deg.toDouble())
    val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
    return rgb3(floatArrayOf(
        0.213f + cs * 0.787f - sn * 0.213f, 0.715f - cs * 0.715f - sn * 0.715f, 0.072f - cs * 0.072f + sn * 0.928f,
        0.213f - cs * 0.213f + sn * 0.143f, 0.715f + cs * 0.285f + sn * 0.140f, 0.072f - cs * 0.072f - sn * 0.283f,
        0.213f - cs * 0.213f - sn * 0.787f, 0.715f - cs * 0.715f + sn * 0.715f, 0.072f + cs * 0.928f + sn * 0.072f
    ))
}

/** [argb] with its hue turned [degrees], as CSS's hue-rotate() turns it.
 *  An angle with no real value (hue-rotate(1e999deg) reads as infinity, and
 *  its cosine as NaN) leaves the colour as it is, rather than throwing on
 *  the main thread where a channel's rainbow text is drawn. */
internal fun turnHue(argb: Int, degrees: Float): Int {
    if (!degrees.isFinite()) return argb
    val m = hueRotate(degrees)
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    fun channel(row: Int) = (m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 4])
        .roundToInt().coerceIn(0, 255)
    return (argb and 0xFF000000.toInt()) or (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
}

/** [top] laid over [under], both ARGB: what shows through a see-through one. */
internal fun overArgb(top: Int, under: Int): Int {
    val a = (top ushr 24) / 255f
    if (a >= 1f) return top
    fun channel(shift: Int): Int {
        val t = (top ushr shift) and 0xFF
        val u = (under ushr shift) and 0xFF
        return (t * a + u * (1f - a)).roundToInt().coerceIn(0, 255) shl shift
    }
    val alpha = ((a + ((under ushr 24) / 255f) * (1f - a)) * 255f).roundToInt().coerceIn(0, 255)
    return (alpha shl 24) or channel(16) or channel(8) or channel(0)
}

/** An opaque ARGB colour's relative luminance (WCAG's), 0 to 1. */
internal fun luminanceOf(argb: Int): Float {
    fun linear(shift: Int): Float {
        val c = ((argb shr shift) and 0xFF) / 255f
        return if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    }
    return 0.2126f * linear(16) + 0.7152f * linear(8) + 0.0722f * linear(0)
}

/**
 * Text colour [argb] made readable on opaque [background]: lightened (on a
 * dark background) or darkened (on a light one) until it has [min] contrast
 * with it, WCAG's measure; as it is when it already has. A channel picks its
 * colours for its website's background, not the app's.
 */
internal fun readableArgb(argb: Int, background: Int, min: Float = 3f): Int {
    val bg = luminanceOf(background)
    fun contrast(c: Int): Float {
        val l = luminanceOf(c)
        return (maxOf(l, bg) + 0.05f) / (minOf(l, bg) + 0.05f)
    }
    val toward = if (bg < 0.18f) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    var c = overArgb(argb, background) or (0xFF shl 24)
    var steps = 0
    while (contrast(c) < min && steps < 12) {
        c = lerpArgb(c, toward, 0.15f)
        steps++
    }
    return c
}

/** [t] of the way from ARGB colour [a] to [b]; [a] for a [t] with no real
 *  value (an easing such as cubic-bezier(0.5, 1e999, 0.5, 1) can give
 *  one), which would otherwise make a NaN that can't be rounded. */
internal fun lerpArgb(a: Int, b: Int, t: Float): Int {
    if (!t.isFinite()) return a
    fun channel(shift: Int): Int {
        val x = (a ushr shift) and 0xFF
        val y = (b ushr shift) and 0xFF
        return (x + (y - x) * t).roundToInt().coerceIn(0, 255) shl shift
    }
    return channel(24) or channel(16) or channel(8) or channel(0)
}

private fun invert(amount: Float) = scaleRgb(1f - 2f * amount, 255f * amount)

private fun scaleRgb(k: Float, offset: Float) = floatArrayOf(
    k, 0f, 0f, 0f, offset,
    0f, k, 0f, 0f, offset,
    0f, 0f, k, 0f, offset,
    0f, 0f, 0f, 1f, 0f
)

/** [m] applied after [n]: the 4x5 product m * n. */
internal fun multiply(m: FloatArray, n: FloatArray): FloatArray {
    val out = FloatArray(20)
    for (row in 0 until 4) {
        for (col in 0 until 5) {
            var sum = if (col == 4) m[row * 5 + 4] else 0f
            for (k in 0 until 4) sum += m[row * 5 + k] * n[k * 5 + col]
            out[row * 5 + col] = sum
        }
    }
    return out
}

// ---- reading the CSS ----

private class CssReader(
    css: String,
    private val base: String?,
    private val shared: Map<String, List<CssKeyframe>> = emptyMap()
) {
    private val text = stripComments(css)
    private val keyframes = HashMap<String, List<CssKeyframe>>()
    private val rules = ArrayList<CssRule>()
    /** Rules inside @media and @supports: read only for the backgrounds,
     *  when the top-level rules set none. */
    private val nestedRules = ArrayList<CssRule>()
    private val imports = ArrayList<String>()
    /** Animations named that no keyframes here or [shared] have. */
    private val missing = HashSet<String>()

    /** [name]'s keyframes: this stylesheet's, else another's. */
    private fun framesOf(name: String): List<CssKeyframe>? =
        keyframes[name] ?: shared[name] ?: run { if (missing.size < 100) missing += name; null }

    private fun hasFrames(name: String) = name in keyframes || name in shared

    fun read(): ChannelStyle {
        collect()
        val self = LinkedHashMap<String, MutableMap<String, String>>()
        val next = LinkedHashMap<String, MutableMap<String, String>>()
        val nextNext = LinkedHashMap<String, MutableMap<String, String>>()
        // How strongly each one's hold (see cascadeInto).
        val selfRanks = HashMap<String, MutableMap<String, Int>>()
        val nextRanks = HashMap<String, MutableMap<String, Int>>()
        val nextNextRanks = HashMap<String, MutableMap<String, Int>>()
        // And the rank colours' (see NameColors).
        val colorRanks = HashMap<String, Int>()
        val colors = HashMap<String, Int>()
        var overriding = 0
        var baseEmotePx = EmoteEffects.DEFAULT_EMOTE_PX
        var baseEmoteRank = -1
        // Each hide's, and each class's laid out as a box or within a line,
        // display as the cascade leaves it: a later or stronger rule that
        // shows it again undoes the hide, as on the page.
        val imageDisplay = Cascaded<String>(MAX_HIDDEN)
        val nameDisplay = Cascaded<String>(MAX_HIDDEN)
        val prefixDisplay = Cascaded<String>(MAX_HIDDEN)
        val limitDisplay = Cascaded<EmoteLimit>(MAX_EMOTE_LIMITS)
        val kindDisplay = Cascaded<String>(MAX_HIDDEN)
        val lineDisplay = Cascaded<String>(MAX_LINE_CLASSES)
        // The rules of each class that might float, merged: fixed to the
        // screen in one rule and set moving in another floats too.
        val floatCandidates = floatCandidates()
        val floatDecls = LinkedHashMap<String, MutableMap<String, String>>()
        val floatRanks = HashMap<String, MutableMap<String, Int>>()
        val classEmotes = LinkedHashMap<String, MutableMap<String, String>>()
        val classEmotesRanks = HashMap<String, MutableMap<String, Int>>()
        val floating = LinkedHashSet<String>()
        val floaters = HashMap<String, Floater>()
        val pageFilters = PageFilterReader()
        val flairs = NameFlairReader()
        for ((selectors, decls, important) in rules) {
            (decls["filter"] ?: decls["-webkit-filter"])?.let { filter ->
                pageFilters.add(selectors, filter, "filter" in important || "-webkit-filter" in important)
            }
            val display = decls["display"]?.trim()?.lowercase()
            for (selector in selectors) {
                flairs.add(selector, decls, important)
                if (floatCandidates.isNotEmpty()) {
                    FLOAT_CLASS.matchEntire(selector)?.groupValues?.get(1)?.takeIf { it in floatCandidates }?.let { cls ->
                        cascadeInto(
                            floatDecls.getOrPut(cls) { LinkedHashMap() }, floatRanks.getOrPut(cls) { HashMap() },
                            decls, important, selectorSpecificity(selector)
                        )
                    }
                }
                CLASS_EMOTE.matchEntire(selector)?.groupValues?.get(1)?.let { cls ->
                    if (cls in NOT_TEXT_CLASSES || NOT_TEXT_PREFIXES.any { cls.startsWith(it) }) return@let
                    val into = classEmotes[cls] ?: if (classEmotes.size < MAX_CLASS_FX) LinkedHashMap<String, String>().also { classEmotes[cls] = it } else return@let
                    cascadeInto(into, classEmotesRanks.getOrPut(cls) { HashMap() }, decls, important, selectorSpecificity(selector))
                }
                if (display != null) {
                    val rank = selectorSpecificity(selector) + if ("display" in important) IMPORTANT_RANK else 0
                    // A class laid out as a box, or within a line, whatever its tag.
                    if (display in BOX_DISPLAYS || display in INLINE_DISPLAYS) {
                        LINE_CLASS.matchEntire(selector)?.groupValues?.get(1)?.let { lineDisplay.set(it, display, rank) }
                    }
                    HIDDEN_KIND.matchEntire(selector)?.groupValues?.get(1)?.let { cls ->
                        if (!cls.startsWith("chat-msg-")) kindDisplay.set(cls, display, rank)
                    }
                    emoteLimitOf(selector)?.let { limitDisplay.set(it, display, rank) }
                    HIDDEN_IMAGE.matchEntire(selector)?.let { m ->
                        resolveMediaUrl(m.groupValues[2]).takeIf { it.isNotEmpty() }?.let { imageDisplay.set(it, display, rank) }
                    }
                    HIDDEN_MESSAGES_FROM.matchEntire(selector)?.let { m -> nameDisplay.set(m.groupValues[1], display, rank) }
                    HIDDEN_MESSAGES_STARTING.matchEntire(selector)?.let { m ->
                        if (m.groupValues[2].isNotEmpty()) prefixDisplay.set(m.groupValues[2], display, rank)
                    }
                }
                MOD_SELF.matchEntire(selector)?.let {
                    val name = it.groupValues[1]
                    cascadeInto(self.getOrPut(name) { LinkedHashMap() }, selfRanks.getOrPut(name) { HashMap() }, decls, important, selectorSpecificity(selector))
                }
                MOD_NEXT.matchEntire(selector)?.let {
                    val name = it.groupValues[1]
                    cascadeInto(next.getOrPut(name) { LinkedHashMap() }, nextRanks.getOrPut(name) { HashMap() }, decls, important, selectorSpecificity(selector))
                }
                MOD_NEXT_NEXT.matchEntire(selector)?.let {
                    val name = it.groupValues[1]
                    cascadeInto(nextNext.getOrPut(name) { LinkedHashMap() }, nextNextRanks.getOrPut(name) { HashMap() }, decls, important, selectorSpecificity(selector))
                }
                NAME_CLASS.matchEntire(selector)?.let { m ->
                    decls["color"]?.let(::parseColor)?.let { color ->
                        // As the website's cascade: of the channel's rules,
                        // the one that holds most strongly (!important, then
                        // the more specific, then the later); it beats
                        // CyTube's own colour if !important too, or set on
                        // the name in chat itself.
                        val cls = m.groupValues[1]
                        val bit = NameColors.classBit(cls)
                        val wins = "color" in important || m.groupValues[2].isNotEmpty()
                        val rank = selectorSpecificity(selector) + if ("color" in important) IMPORTANT_RANK else 0
                        val now = colorRanks[cls]
                        if (now == null || rank >= now) {
                            colors[cls] = color
                            colorRanks[cls] = rank
                            overriding = if (wins) overriding or bit else overriding and bit.inv()
                        }
                    }
                }
                if (selector == ".channel-emote" || selector == "img.channel-emote") {
                    decls["max-height"]?.let(::px)?.takeIf { it > 0f }?.let {
                        val rank = selectorSpecificity(selector) + if ("max-height" in important) IMPORTANT_RANK else 0
                        if (rank >= baseEmoteRank) { baseEmotePx = it; baseEmoteRank = rank }
                    }
                }
            }
        }
        // Fixed to the screen and moving for ever: decoration, not text.
        for ((cls, decls) in floatDecls) {
            if (floating.size >= MAX_FLOATING) break
            val floats = decls["position"]?.trim()?.lowercase() == "fixed" &&
                FLOAT_ANIMATION_PROPS.any { decls[it]?.contains("infinite", ignoreCase = true) == true }
            if (!floats) continue
            floating += cls
            runCatching { floaterOf(decls) }.getOrNull()?.let { floaters[cls] = it }
        }
        val none: (String) -> Boolean = { it == "none" }
        val hiddenImages = imageDisplay.keysWhere(none)
        val hiddenNames = nameDisplay.keysWhere(none)
        val hiddenPrefixes = prefixDisplay.keysWhere(none)
        val emoteLimits = limitDisplay.keysWhere(none)
        val hiddenKinds = kindDisplay.keysWhere(none)
        val lineClasses = lineDisplay.keysWhere { it in BOX_DISPLAYS }
        val inlineClasses = lineDisplay.keysWhere { it in INLINE_DISPLAYS }
        val modifiers = HashMap<String, EmoteModifier>()
        for (name in self.keys + next.keys) {
            if (name in modifiers) continue
            if (modifiers.size >= MAX_MODIFIERS) break
            val hidden = self[name]?.get("display") == "none"
            val nextDecls = next[name].orEmpty()
            if (!hidden && nextDecls.isEmpty()) continue
            // Rules that move the emote out of the line altogether (a giant
            // faded backdrop behind the chat, say) have no sensible
            // equivalent inside a line of chat on a phone, so the target is
            // just drawn plainly; the modifier is still hidden.
            val unsupported = nextDecls.containsKey("z-index") || nextDecls.containsKey("bottom") ||
                nextDecls.containsKey("top") || nextDecls["position"].let { it == "absolute" || it == "fixed" }
            val stacks = !unsupported && (nextDecls["margin-right"]?.let(::px) ?: 0f) < 0f
            // A style that can't be read is drawn plainly, as an unsupported
            // one is: never the end of every other modifier, as it was when
            // anything thrown here lost the whole stylesheet.
            modifiers[name] = EmoteModifier(
                name = name,
                hidden = hidden,
                stacks = stacks,
                target = runCatching { if (unsupported) EmoteStyle() else style(nextDecls, baseEmotePx) }
                    .getOrDefault(EmoteStyle()),
                top = runCatching { if (stacks) style(nextNext[name].orEmpty(), baseEmotePx) else EmoteStyle() }
                    .getOrDefault(EmoteStyle())
            )
        }
        val nameColors = NameColors(
            siteAdmin = colors["siteadmin"],
            owner = colors["owner"],
            moderator = colors["op"],
            guest = colors["guest"],
            everyone = colors["item"],
            overriding = overriding
        )
        // CSS variables (--bg: url(…)), from anywhere: :root's, mostly.
        val vars = HashMap<String, String>()
        for ((_, decls) in rules + nestedRules) {
            for ((prop, value) in decls) if (prop.startsWith("--")) vars[prop] = value
        }
        // The backgrounds and the text looks each on their own too, so that
        // something in one that can't be read doesn't take the rest with it.
        val (page, motd) = runCatching { backgrounds(rules, vars) }.getOrDefault(null to null)
        val (nestedPage, nestedMotd) = if (page == null || motd == null) {
            runCatching { backgrounds(nestedRules, vars) }.getOrDefault(null to null)
        } else null to null
        val looks = runCatching { textLooks(vars) }.getOrDefault(emptyMap())
        return ChannelStyle(
            EmoteEffects(
                modifiers, baseEmotePx, looks, hiddenImages = hiddenImages, emoteLimits = emoteLimits.distinct(),
                classFx = classEmoteFx(classEmotes, baseEmotePx), floating = floating,
                lineClasses = lineClasses, inlineClasses = inlineClasses
            ),
            nameColors,
            pageBackground = page ?: nestedPage,
            motdBackground = motd ?: nestedMotd,
            imports = imports.toList(),
            hiddenMessages = HiddenMessages(hiddenNames, hiddenPrefixes, hiddenKinds),
            pageFilters = pageFilters.read(),
            // A person's name as the channel draws it, read as its other
            // text looks are (its animation from these keyframes).
            nameFlairs = flairs.read { decls -> runCatching { textLook(withVars(decls, vars)) }.getOrNull() },
            floaters = floaters,
            userListFlairs = flairs.readUserList { decls -> runCatching { textLook(withVars(decls, vars)) }.getOrNull() },
            keyframes = keyframes.toMap(),
            // Last: reading the rest above is what finds them.
            missingAnimations = missing.toSet()
        )
    }

    /**
     * How the CSS draws chat text with each class (see TextLook): rules for
     * a class on its own (.redtext, span.redtext), or inside the chat or the
     * notice (#messagebuffer .redtext). Later rules win, as on the page.
     */
    private fun textLooks(vars: Map<String, String>): Map<String, TextLook> {
        val byClass = LinkedHashMap<String, LinkedHashMap<String, String>>()
        val ranksByClass = HashMap<String, MutableMap<String, Int>>()
        for ((selectors, decls, important) in rules) {
            for (selector in selectors) {
                val name = TEXT_CLASS.matchEntire(selector)?.groupValues?.get(1) ?: continue
                if (name in NOT_TEXT_CLASSES || NOT_TEXT_PREFIXES.any { name.startsWith(it) }) continue
                val into = byClass[name] ?: if (byClass.size < MAX_TEXT_LOOKS) LinkedHashMap<String, String>().also { byClass[name] = it } else continue
                cascadeInto(into, ranksByClass.getOrPut(name) { HashMap() }, decls, important, selectorSpecificity(selector))
            }
        }
        val looks = HashMap<String, TextLook>()
        // Each class on its own: one that can't be read is left out alone.
        for ((name, decls) in byClass) {
            runCatching { textLook(withVars(decls, vars), moving = true) }.getOrNull()?.let { looks[name] = it }
        }
        return looks
    }

    /** How a floating class ([decls]: fixed, endlessly animated) moves, as
     *  snow: its slow animation the fall, one that moves it sideways or
     *  turns it the sway (see Floater). Within sensible bounds, whatever the
     *  CSS says. */
    /** Classes a rule fixes to the screen or sets moving for ever: those
     *  whose rules [read] merges to see whether they float. */
    private fun floatCandidates(): Set<String> {
        val out = HashSet<String>()
        for ((selectors, decls) in rules) {
            val fixed = decls["position"]?.trim()?.lowercase() == "fixed"
            if (!fixed && FLOAT_ANIMATION_PROPS.none { decls[it]?.contains("infinite", ignoreCase = true) == true }) continue
            for (selector in selectors) {
                if (out.size >= MAX_FLOAT_CANDIDATES) return out
                FLOAT_CLASS.matchEntire(selector)?.let { out += it.groupValues[1] }
            }
        }
        return out
    }

    private fun floaterOf(decls: Map<String, String>): Floater {
        // Its animations, by name and length: the shorthand's, or the
        // longhands' lists.
        val shorthand = decls["animation"] ?: decls["-webkit-animation"]
        val animations: List<Pair<String, Long>> = if (shorthand != null) {
            shorthand.split(TOP_LEVEL_COMMA).mapNotNull { part ->
                val tokens = part.trim().split(WHITESPACE)
                val name = tokens.firstOrNull(::hasFrames) ?: return@mapNotNull null
                name to (tokens.firstNotNullOfOrNull(::time) ?: 0L)
            }
        } else {
            val names = (decls["animation-name"] ?: decls["-webkit-animation-name"]).orEmpty().split(',').map { it.trim() }
            val times = (decls["animation-duration"] ?: decls["-webkit-animation-duration"]).orEmpty().split(',').map { time(it.trim()) ?: 0L }
            names.mapIndexedNotNull { i, n -> if (hasFrames(n)) n to (times.getOrNull(i) ?: times.lastOrNull() ?: 0L) else null }
        }
        var fallMs = 0L
        var swayMs = 0L
        var swayPx = 0f
        var tilt = 0f
        for ((name, ms) in animations) {
            var tx = 0f
            var turn = 0f
            for (frame in framesOf(name).orEmpty()) {
                for (fn in frame.transform.orEmpty()) {
                    val v = fn.args.firstOrNull() ?: continue
                    when (fn.name) {
                        "translatex", "translate", "translate3d" -> tx = maxOf(tx, abs(v.number))
                        "rotate", "rotatez" -> turn = maxOf(turn, abs(v.degrees()))
                    }
                }
            }
            if ((tx > 0f || turn > 0f) && swayMs == 0L) {
                swayMs = ms; swayPx = tx; tilt = turn
            } else if (ms > fallMs) {
                fallMs = ms
            }
        }
        return Floater(
            fallMs = (if (fallMs > 0L) fallMs else DEFAULT_FALL_MS).coerceIn(MIN_FALL_MS, MAX_FALL_MS),
            swayPx = swayPx.takeIf { it.isFinite() }?.coerceAtMost(MAX_SWAY_PX) ?: 0f,
            swayMs = if (swayMs > 0L) swayMs.coerceIn(MIN_SWAY_MS, MAX_SWAY_MS) else 0L,
            tiltDeg = tilt.takeIf { it.isFinite() }?.coerceAtMost(MAX_TILT_DEG) ?: 0f,
            color = decls["color"]?.let(::cssColor)
        )
    }

    /** How the emotes inside text with each class are drawn, as modifiers
     *  that act on them (see EmoteEffects.classFx): only what draws them
     *  differently, and not what moves them out of the line. */
    private fun classEmoteFx(byClass: Map<String, Map<String, String>>, baseEmotePx: Float): Map<String, EmoteModifier> {
        val out = HashMap<String, EmoteModifier>()
        for ((cls, decls) in byClass) {
            val outOfLine = decls.containsKey("z-index") || decls.containsKey("bottom") || decls.containsKey("top") ||
                decls["position"].let { it == "absolute" || it == "fixed" }
            if (outOfLine) continue
            val style = runCatching { style(decls, baseEmotePx) }.getOrNull() ?: continue
            if (style == EmoteStyle()) continue
            out[cls] = EmoteModifier(name = ".$cls", hidden = false, stacks = false, target = style)
        }
        return out
    }

    /** What of [decls] chat text can show, its colour animation included;
     *  null for nothing. */
    private fun textLook(decls: Map<String, String>, moving: Boolean = false): TextLook? {
        // A colour animation: one whose keyframes set the colour, or turn
        // the hue of one it has.
        val look = textLookOf(decls) ?: TextLook()
        val animation = animation(decls)
        val anim = animation?.takeIf { a ->
            a.keyframes.any { it.color != null || it.shadow != null } ||
                (look.color != null && a.keyframes.any { k -> k.filter?.any { it.name == "hue-rotate" } == true })
        }
        // Motion for chat text only ([moving]): a name or the user list is
        // drawn just as it was.
        val motion = if (moving) textMotion(decls, animation) else null
        return look.copy(animation = anim, motion = motion).takeIf { it != TextLook() }
    }

    /** How [decls] move text, with [animation] (theirs): a transform, still
     *  or animated, or offsets that are animated (see TextMotion); null if
     *  they don't. */
    private fun textMotion(decls: Map<String, String>, animation: CssAnimation?): TextMotion? {
        val position = decls["position"]?.trim()?.lowercase()
        // Taken out of the line (a decoration placed over the page), not
        // text that moves in it.
        if (position == "absolute" || position == "fixed") return null
        val transform = decls["transform"]?.let(::functions).orEmpty().takeUnless { isStill(it) }.orEmpty()
        val moving = animation?.takeIf { a -> a.keyframes.any { it.transform != null || it.left != null || it.top != null } }
        val left = (offsetValue(decls["left"]) ?: offsetValue(decls["right"])?.let { CssValue(-it.number, it.unit) })
            ?.takeIf { it.number != 0f }
        val top = (offsetValue(decls["top"]) ?: offsetValue(decls["bottom"])?.let { CssValue(-it.number, it.unit) })
            ?.takeIf { it.number != 0f }
        // Something that moves, or is turned: a nudge alone (position:
        // relative; top: 1px) stays part of its line, as it always was here.
        if (transform.isEmpty() && moving == null) return null
        val (ox, oy) = decls["transform-origin"]?.let(::origin) ?: (0.5f to 0.5f)
        return TextMotion(
            EmoteStyle(transform = transform, originX = ox, originY = oy, animation = moving),
            left = left, top = top,
            display = decls["display"]?.trim()?.lowercase()?.substringBefore(' '),
            position = position
        )
    }

    /** The page's background and the notice's, from [list], its CSS
     *  variables filled in from [vars]. */
    private fun backgrounds(
        list: List<CssRule>,
        vars: Map<String, String>
    ): Pair<ChannelBackground?, ChannelBackground?> {
        var page: String? = null
        var pagePosition: Pair<Float?, Float?>? = null
        var pageRepeats = true
        var motd: String? = null
        var motdPosition: Pair<Float?, Float?>? = null
        var motdRepeats = true
        // The first full-page background layer, and the selectors it was
        // set for, to find its image-rendering (which can be in another rule).
        var layer: ChannelBackground? = null
        var layerSelectors: List<String> = emptyList()
        // A background on a body with a class or the like (body.halloween),
        // which the channel's script may or may not have switched on: the
        // last resort for the page's.
        var qualified: ChannelBackground? = null
        val rendering = HashMap<String, String>()
        for ((selectors, rawDecls) in list) {
            val decls = withVars(rawDecls, vars)
            decls["image-rendering"]?.let { r -> selectors.forEach { rendering[it.lowercase()] = r.lowercase() } }
            if (layer == null) {
                backgroundLayer(decls, base)?.let { url ->
                    val opacity = decls["opacity"]?.let(::amount)?.coerceIn(MIN_BACKGROUND_OPACITY, 1f) ?: 1f
                    layer = ChannelBackground.from(url, decls).copy(opacity = opacity)
                    layerSelectors = selectors.map { it.lowercase() }
                }
            }
            for (selector in selectors) {
                // In order, so a later rule wins, as on the page. (Specificity
                // isn't weighed: these selectors all name one element.)
                val lower = selector.lowercase()
                if (qualified == null && lower !in PAGE_SELECTORS && QUALIFIED_PAGE.matches(lower)) {
                    backgroundUrl(decls, null, base)?.let { qualified = ChannelBackground.from(it, decls) }
                }
                if (lower in PAGE_SELECTORS) {
                    page = backgroundUrl(decls, page, base)
                    backgroundPosition(decls)?.let { pagePosition = it }
                    backgroundRepeats(decls)?.let { pageRepeats = it }
                }
                if (lower in MOTD_SELECTORS) {
                    motd = backgroundUrl(decls, motd, base)
                    backgroundPosition(decls)?.let { motdPosition = it }
                    backgroundRepeats(decls)?.let { motdRepeats = it }
                }
            }
        }
        // A layer is drawn over the page's own background, so it's the one seen.
        val pageBackground = layer?.let { l -> l.copy(pixelated = layerSelectors.any { rendering[it] in PIXELATED }) }
            ?: page?.let { ChannelBackground(it, repeat = pageRepeats).at(pagePosition) }
            ?: qualified
        return pageBackground to motd?.let { ChannelBackground(it, repeat = motdRepeats).at(motdPosition) }
    }

    /**
     * Splits the stylesheet (from [from] to [to]) into rules and @keyframes
     * blocks, noting its @imports. The rules inside an @media or @supports
     * block go to [nestedRules] instead (at the top level only).
     */
    private fun collect(from: Int = 0, to: Int = text.length, nested: Boolean = false) {
        val into = if (nested) nestedRules else rules
        var i = from
        while (i < to) {
            if (text[i].isWhitespace()) { i++; continue }
            if (text[i] == '@') {
                // An at-rule ends at whichever of ; or { comes first; found
                // by walking forward, so a run of them stays linear.
                var j = i
                while (j < to && text[j] != ';' && text[j] != '{') j++
                if (j >= to || text[j] == ';') {
                    if (!nested) importUrl(text.substring(i, j), base)?.let { if (imports.size < MAX_IMPORTS) imports.add(it) }
                    i = j + 1
                    continue
                }
                val brace = j
                val end = matchingBrace(brace).coerceAtMost(to)
                val prelude = text.substring(i, brace).trim()
                if (!nested && (prelude.startsWith("@keyframes") || prelude.startsWith("@-webkit-keyframes"))) {
                    val name = prelude.substringAfter(' ').trim()
                    if (name.isNotEmpty()) keyframes[name] = readKeyframes(text.substring(brace + 1, end))
                } else if (!nested && (prelude.startsWith("@media") || prelude.startsWith("@supports"))) {
                    collect(brace + 1, end, nested = true)
                }
                i = end + 1
                continue
            }
            val brace = text.indexOf('{', i)
            if (brace < 0 || brace >= to) break
            val close = text.indexOf('}', brace).let { if (it < 0 || it > to) to else it }
            val selectors = selectorList(text.substring(i, brace))
                .filter { it.length <= MAX_SELECTOR_CHARS }
                .map(::normalizeSelector).filter { it.isNotEmpty() }
            val (decls, important) = declarationsAndImportance(text.substring(brace + 1, close))
            into.add(CssRule(selectors, decls, important))
            i = close + 1
        }
    }

    private fun matchingBrace(open: Int): Int {
        var depth = 0
        for (j in open until text.length) {
            when (text[j]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return j
            }
        }
        return text.length
    }

    private fun readKeyframes(body: String): List<CssKeyframe> {
        val frames = ArrayList<CssKeyframe>()
        var pos = 0
        while (pos < body.length && frames.size < MAX_KEYFRAMES) {
            val open = body.indexOf('{', pos)
            if (open < 0) break
            val close = body.indexOf('}', open).let { if (it < 0) body.length else it }
            val selector = body.substring(pos, open)
            pos = close + 1
            if (selector.length > MAX_SELECTOR_CHARS) continue
            val decls = declarations(body.substring(open + 1, close))
            val transform = decls["transform"]?.let(::functions)
            val filter = decls["filter"]?.let(::functions)
            val opacity = decls["opacity"]?.let(::amount)
            val color = decls["color"]?.let(::parseColorAlpha)
            val shadow = decls["text-shadow"]?.let(::textShadow)
            val left = offsetValue(decls["left"]) ?: offsetValue(decls["right"])?.let { CssValue(-it.number, it.unit) }
            val top = offsetValue(decls["top"]) ?: offsetValue(decls["bottom"])?.let { CssValue(-it.number, it.unit) }
            for (sel in selector.split(',')) {
                val offset = when (val s = sel.trim().lowercase()) {
                    "from" -> 0f
                    "to" -> 1f
                    else -> s.removeSuffix("%").toFloatOrNull()?.div(100f)
                } ?: continue
                frames.add(CssKeyframe(offset.coerceIn(0f, 1f), transform, filter, opacity, color, shadow, left, top))
            }
        }
        return frames.sortedBy { it.offset }
    }

    private fun style(decls: Map<String, String>, baseEmotePx: Float): EmoteStyle {
        val maxHeight = (decls["max-height"] ?: decls["height"])?.let(::px)
        val (ox, oy) = decls["transform-origin"]?.let(::origin) ?: (0.5f to 0.5f)
        return EmoteStyle(
            transform = decls["transform"]?.let(::functions).orEmpty(),
            filter = decls["filter"]?.let(::functions).orEmpty(),
            opacity = decls["opacity"]?.let(::amount)?.coerceIn(0f, 1f),
            sizeFactor = maxHeight?.takeIf { it > 0f && it < baseEmotePx }?.let { it / baseEmotePx },
            originX = ox,
            originY = oy,
            animation = animation(decls)
        )
    }

    private fun animation(decls: Map<String, String>): CssAnimation? {
        var name: String? = null
        var duration: Long? = null
        var delay = 0L
        var easing: CssTiming = CssTiming.Bezier(0.25f, 0.1f, 0.25f, 1f)
        var iterations = 1f
        var forwards = false
        var alternate = false
        decls["animation"]?.let { shorthand ->
            // Several animations, comma separated: only the first is used.
            val first = shorthand.split(TOP_LEVEL_COMMA).first()
            for (token in ANIMATION_TOKEN.findAll(first).map { it.value }) {
                val ms = time(token)
                val tokenTiming = timing(token)
                when {
                    ms != null -> if (duration == null) duration = ms else delay = ms
                    token == "infinite" -> iterations = Float.POSITIVE_INFINITY
                    token.toFloatOrNull() != null -> iterations = token.toFloat()
                    token == "forwards" || token == "both" -> forwards = true
                    token == "alternate" || token == "alternate-reverse" -> alternate = true
                    token in IGNORED_ANIMATION_WORDS -> Unit
                    tokenTiming != null -> easing = tokenTiming
                    else -> name = token
                }
            }
        }
        decls["animation-name"]?.let { name = it.split(',').first().trim() }
        decls["animation-duration"]?.let { time(it.split(',').first().trim())?.let { t -> duration = t } }
        decls["animation-delay"]?.let { time(it.split(',').first().trim())?.let { t -> delay = t } }
        decls["animation-timing-function"]?.let { timing(it.trim())?.let { t -> easing = t } }
        decls["animation-iteration-count"]?.let {
            iterations = if (it.trim() == "infinite") Float.POSITIVE_INFINITY else it.trim().toFloatOrNull() ?: iterations
        }
        decls["animation-fill-mode"]?.let { forwards = it.contains("forwards") || it.contains("both") }
        decls["animation-direction"]?.let { alternate = it.contains("alternate") }
        val frames = name?.let(::framesOf) ?: return null
        val length = duration ?: return null
        if (frames.isEmpty() || length <= 0L) return null
        // Within reason: no faster than 20 changes a second, no longer than
        // an hour, a delay of at most a minute.
        return CssAnimation(
            frames,
            length.coerceIn(MIN_ANIMATION_MS, MAX_ANIMATION_MS),
            delay.coerceIn(0L, MAX_DELAY_MS),
            easing,
            if (iterations.isNaN() || iterations <= 0f) 1f else iterations,
            forwards,
            alternate
        )
    }
}

// ---- CSS value helpers ----

// Limits on what's read from a channel's CSS. Everything below walks the
// text once rather than through patterns that can backtrack, so CSS made to
// be slow to read (a long run of unclosed comments, say) still reads fast.
private const val MAX_SELECTOR_CHARS = 300
private const val MAX_VALUE_CHARS = 1_000
/** A value with its var()s filled in may be at most this long (see withVars). */
private const val MAX_EXPANDED_CHARS = 2 * MAX_VALUE_CHARS
private const val MAX_TOKEN_CHARS = 32
private const val MAX_FUNCTIONS = 16
private const val MAX_KEYFRAMES = 64
private const val MAX_MODIFIERS = 300

/** The most pictures, names and name prefixes read as hidden. */
private const val MAX_HIDDEN = 500
private const val MIN_ANIMATION_MS = 50L
private const val MAX_ANIMATION_MS = 3_600_000L
private const val MAX_DELAY_MS = 60_000L

/**
 * One rule's [decls] ([important]: those of them that are !important; its
 * selector's [specificity], see selectorSpecificity) added to [into], what
 * earlier rules said about the same thing, as the cascade adds them: each in
 * place of what was there unless that holds more strongly (!important, else
 * a more specific selector), moved to the end (a later shorthand or longhand
 * is the later one). [ranks] is how strongly each of [into]'s holds, kept up
 * to date.
 */
internal fun cascadeInto(
    into: MutableMap<String, String>,
    ranks: MutableMap<String, Int>,
    decls: Map<String, String>,
    important: Set<String>,
    specificity: Int
) {
    for ((prop, value) in decls) {
        val rank = specificity + if (prop in important) IMPORTANT_RANK else 0
        val now = ranks[prop]
        if (now != null && rank < now) continue
        into.remove(prop)
        into[prop] = value
        ranks[prop] = rank
    }
}

/** [css] with any rule or block it leaves open closed, so text after it
 *  isn't read as part of it. */
private fun closedOff(css: String): String {
    var depth = 0
    var quote = 0.toChar()
    for (c in css) {
        when {
            quote != 0.toChar() -> if (c == quote) quote = 0.toChar()
            c == '"' || c == '\'' -> quote = c
            c == '{' -> depth++
            c == '}' -> if (depth > 0) depth--
        }
    }
    if (depth == 0 && quote == 0.toChar()) return css
    return buildString {
        append(css)
        if (quote != 0.toChar()) append(quote)
        repeat(depth) { append('}') }
    }
}

/** [css]'s relative url(…)s made absolute against [base], its own address. */
private fun absoluteUrls(css: String, base: String?): String {
    if (base == null || "url(" !in css.lowercase()) return css
    val root = runCatching { java.net.URI(base) }.getOrNull() ?: return css
    return CSS_URL.replace(css) { m ->
        val raw = urlIn(m)
        val relative = raw.isNotEmpty() && !raw.startsWith("#") && !raw.startsWith("//") &&
            !URL_SCHEME.containsMatchIn(raw)
        if (!relative) m.value
        else runCatching { "url(\"" + root.resolve(raw).toString() + "\")" }.getOrDefault(m.value)
    }
}

/** The CSS with its comments taken out (an unclosed one runs to the end). */
private fun stripComments(css: String): String {
    val out = StringBuilder(css.length)
    var i = 0
    while (i < css.length) {
        val start = css.indexOf("/*", i)
        if (start < 0) { out.append(css, i, css.length); break }
        out.append(css, i, start).append(' ')
        val end = css.indexOf("*/", start + 2)
        if (end < 0) break
        i = end + 2
    }
    return out.toString()
}
private val NUMBER = Regex("^(-?\\d*\\.?\\d+(?:e-?\\d+)?)([a-z%]*)$")
private val ANIMATION_TOKEN = Regex("[a-zA-Z-]+\\([^)]*\\)|\\S+")
private val IGNORED_ANIMATION_WORDS = setOf(
    "normal", "reverse", "none", "backwards", "running", "paused"
)

private const val TITLE = """(?:img)?(?:\.channel-emote)?\[title="([^"]+)"]"""
private const val EMOTE = """(?:img)?\.channel-emote"""
private val MOD_SELF = Regex("^$TITLE$")
private val MOD_NEXT = Regex("^$TITLE\\+$EMOTE$")
private val MOD_NEXT_NEXT = Regex("^$TITLE\\+$EMOTE\\+$EMOTE$")
/** A rank's name colour: .userlist_op, span.userlist_op, #userlist
 *  .userlist_op; or on the name in a chat message itself (group 2), which
 *  beats CyTube's own colour as the class's own rule can't without
 *  !important: .userlist_op .username, .userlist_op strong. */
private val NAME_CLASS = Regex(
    "^(?:(?:html|body|#wrap|#mainpage|#main|#chatwrap|#userlist|#messagebuffer|div|span)[ >])*" +
        "(?:span|div)?\\.userlist_(siteadmin|owner|op|guest|item)" +
        "((?:[ >](?:strong|span)?\\.username|[ >]strong)?)$"
)

/** The emotes inside text with a class (group 1): .dogflip img,
 *  span.brody .channel-emote, #messagebuffer .x img.channel-emote. */
private val CLASS_EMOTE = Regex(
    "^(?:(?:#messagebuffer|#chatwrap|div|span|p)[ >])*(?:span|div|p|strong|b|em|i|font|marquee)?" +
        "\\.([\\w-]+)[ >](?:img\\.channel-emote|\\.channel-emote|img)$"
)

/** At most this many classes' emote effects are kept. */
private const val MAX_CLASS_FX = 300

/** A kind of chat message, by its class: .server-whisper. */
private val HIDDEN_KIND = Regex("^(?:#messagebuffer[ >])?(?:div|span)?\\.([\\w-]+)$")

/** A class on its own, in the notice or chat or anywhere. */
private val LINE_CLASS = Regex("^(?:(?:#motd|#motdwrap|#messagebuffer)[ >])?(?:div|span|a|p|li|ul|section)?\\.([\\w-]+)$")
private val BOX_DISPLAYS = setOf("block", "flex", "grid", "list-item", "table", "flow-root")
private val INLINE_DISPLAYS = setOf("inline", "inline-block", "inline-flex", "inline-grid", "inline-table")
private const val MAX_LINE_CLASSES = 300

/** A class on its own (.snowflake, div.snowflake2). */
private val FLOAT_CLASS = Regex("^(?:div|span|p|i)?\\.([\\w-]+)$")
private val FLOAT_ANIMATION_PROPS = listOf(
    "animation", "-webkit-animation", "animation-iteration-count", "-webkit-animation-iteration-count"
)
private const val MAX_FLOATING = 50
private const val MAX_FLOAT_CANDIDATES = 300
private const val DEFAULT_FALL_MS = 12_000L
private const val MIN_FALL_MS = 3_000L
private const val MAX_FALL_MS = 60_000L
private const val MIN_SWAY_MS = 1_000L
private const val MAX_SWAY_MS = 30_000L
private const val MAX_SWAY_PX = 200f
private const val MAX_TILT_DEG = 60f

/** A rule: its selectors, its declarations, and which of those are
 *  !important. */
private data class CssRule(
    val selectors: List<String>,
    val decls: Map<String, String>,
    val important: Set<String> = emptySet()
)

/** A picture by its address: img[src="…"], .channel-emote[src='…']. */
private val HIDDEN_IMAGE = Regex("""^(?:img)?(?:\.channel-emote)?\[src=(["'])(.+?)\1]$""")

/** A chat message by its sender's name, exactly: .chat-msg-Name,
 *  div.chat-msg-Name, #messagebuffer .chat-msg-Name. */
private val HIDDEN_MESSAGES_FROM = Regex("""^(?:#messagebuffer[ >])?(?:div)?\.chat-msg-([^\s.:#\[\]>+~(),]+)$""")

/** Chat messages from every name starting with one: div[class^='chat-msg-Spam']. */
private val HIDDEN_MESSAGES_STARTING = Regex("""^(?:#messagebuffer[ >])?(?:div)?\[class\^=(["'])chat-msg-(.*?)\1]$""")

/** Selectors that set the page's background on CyTube's channel page:
 *  body > #wrap > #mainpage. */
private val PAGE_SELECTORS = setOf(
    "body", "html", "html body", "html>body", "#wrap", "body #wrap", "body>#wrap", "#mainpage"
)

/** What of [decls] chat text can show, but for animation (a style written
 *  into a message has no keyframes to play); null for nothing. */
private fun textLookOf(decls: Map<String, String>): TextLook? {
    val clipped = (decls["-webkit-background-clip"] ?: decls["background-clip"])?.contains("text") == true
    val gradient = (if (clipped) (decls["background-image"] ?: decls["background"])?.let(::gradientColors) else null)
        ?.takeIf { it.size >= 2 }
    val decoration = (decls["text-decoration-line"] ?: decls["text-decoration"])?.lowercase()
    val look = TextLook(
        color = textColor(decls),
        background = if (clipped) null else backgroundColor(decls),
        bold = decls["font-weight"]?.let(::boldness),
        italic = decls["font-style"]?.trim()?.lowercase()?.let { it == "italic" || it.startsWith("oblique") },
        underline = decoration?.let { "underline" in it },
        strike = decoration?.let { "line-through" in it },
        scale = decls["font-size"]?.let(::fontScale),
        shadow = decls["text-shadow"]?.let(::textShadow),
        gradient = gradient,
        gradientOverAll = gradient != null && decls["-webkit-text-fill-color"]?.let(::parseColorAlpha)?.let { it ushr 24 == 0 } == true,
        letterSpacingEm = decls["letter-spacing"]?.let(::letterSpacing),
        smallCaps = (decls["font-variant-caps"] ?: decls["font-variant"])?.trim()?.lowercase()?.let {
            if (it == "normal") false else if ("small-caps" in it || "petite-caps" in it) true else null
        },
        textCase = decls["text-transform"]?.trim()?.lowercase()?.let {
            when (it) {
                "uppercase" -> "upper"
                "lowercase" -> "lower"
                "capitalize" -> "capitalize"
                "none" -> "none"
                else -> null
            }
        },
        fontFamily = (decls["font-family"] ?: decls["font"]?.let(::fontShorthandFamily))?.let(::genericFamily)
    )
    return look.takeIf { it != TextLook() }
}

/** letter-spacing in em: em as is, px as a share of the page's 16px;
 *  within reason. Null for normal or what can't be read. */
private fun letterSpacing(value: String): Float? {
    val v = cssValue(value.trim().split(WHITESPACE).first()) ?: return null
    val em = when (v.unit) {
        "em", "rem" -> v.number
        "px", "" -> v.number / 16f
        "pt" -> v.number * 4f / 3f / 16f
        else -> return null
    }
    return em.takeIf { it.isFinite() }?.coerceIn(-0.1f, 0.5f)
}

/** The family list in a font shorthand: what comes after its size
 *  ("bold 16px/1.2 Verdana, sans-serif"). */
private fun fontShorthandFamily(value: String): String? {
    val m = FONT_SIZE_IN_SHORTHAND.find(value) ?: return null
    return value.substring(m.range.last + 1).trim().takeIf { it.isNotEmpty() }
}

/** The first family in [list] the app can show: a generic one, or a
 *  well-known font of that kind. Null for one it can't (a font the page
 *  would download), or for the usual sans-serif. */
private fun genericFamily(list: String): String? {
    for (raw in list.split(',')) {
        val name = raw.trim().trim('"', '\'').lowercase()
        when {
            name == "monospace" || name in MONOSPACE_FONTS -> return "monospace"
            name == "serif" || name in SERIF_FONTS -> return "serif"
            name == "cursive" || name in CURSIVE_FONTS -> return "cursive"
            name == "sans-serif" || name in SANS_FONTS -> return "sans-serif"
        }
    }
    return null
}

/** The size in a font shorthand, for where it ends: the family comes after
 *  it. So the number's last digit is enough of it, and a long run of digits
 *  isn't gone over again from each one. */
private val FONT_SIZE_IN_SHORTHAND = Regex("\\d(?:px|pt|em|rem|%)(?:\\s*/\\s*\\S+)?|\\b(?:xx-small|x-small|small|medium|large|x-large|xx-large|smaller|larger)\\b")
private val MONOSPACE_FONTS = setOf("courier", "courier new", "consolas", "monaco", "lucida console", "menlo", "source code pro", "ubuntu mono", "dejavu sans mono", "fira code", "fira mono")
private val SERIF_FONTS = setOf("times", "times new roman", "georgia", "garamond", "palatino", "palatino linotype", "book antiqua", "cambria")
private val CURSIVE_FONTS = setOf("comic sans ms", "comic sans", "brush script mt", "lucida handwriting", "segoe script")
private val SANS_FONTS = setOf("arial", "helvetica", "verdana", "tahoma", "trebuchet ms", "segoe ui", "roboto", "open sans", "geneva")

/** What a style="…" written into a chat message (by a channel's filter)
 *  does to its text; null for nothing. */
fun inlineTextLook(style: String): TextLook? =
    if (style.length > MAX_VALUE_CHARS) null else runCatching { textLookOf(declarations(style)) }.getOrNull()

/** A colour as CSS writes it (a <font color>), ARGB; null if it isn't one. */
fun cssColor(value: String): Int? = parseColorAlpha(value)?.takeIf { it ushr 24 != 0 }

/** A class on its own, or inside the chat or the notice: what a chat
 *  filter's <span class="redtext"> takes its look from. */
private val TEXT_CLASS = Regex(
    """^(?:(?:#messagebuffer|#chatwrap|#motd|#motdwrap|body|div|span|p)[ >])*""" +
        """(?:span|font|strong|b|em|i|u|s|div|p|marquee|center|h1|h2|small|sup|sub)?\.([\w-]+)$"""
)
/** CyTube's own classes in chat, which the app draws itself. */
private val NOT_TEXT_CLASSES = setOf("timestamp", "username", "channel-emote", "spoiler", "chat-shadow", "linewrap", "nick-highlight", "server-whisper")
private val NOT_TEXT_PREFIXES = listOf("userlist_", "chat-msg-", "server-msg")
/** At most this many classes' looks are kept. */
private const val MAX_TEXT_LOOKS = 2_000

/** A rule's background colour, the last its background, background-color
 *  or background-image gives; a gradient's first colour. Null for none, or
 *  a see-through one. */
private fun backgroundColor(decls: Map<String, String>): Int? {
    var color: Int? = null
    var set = false
    for ((prop, value) in decls) {
        when (prop) {
            "background-color" -> { color = parseColorAlpha(value); set = true }
            "background" -> { color = shorthandColor(value); set = true }
            // A gradient alone (as Bootstrap themes draw their bars); a
            // picture leaves the colour under it as it was.
            "background-image" -> gradientColors(value)?.firstOrNull()?.let { color = it; set = true }
        }
    }
    return if (set) color?.takeIf { it ushr 24 != 0 } else null
}

/** The colour in a background shorthand: its own, else its gradient's first. */
private fun shorthandColor(value: String): Int? {
    val withoutPictures = CSS_URL.replace(value, " ")
    val plain = CSS_FUNCTION.replace(withoutPictures) { m ->
        if (m.value.lowercase().let { it.startsWith("rgb") || it.startsWith("hsl") }) m.value else " "
    }
    COLOR_TOKEN.findAll(plain).firstNotNullOfOrNull { parseColorAlpha(it.value) }?.let { return it }
    return gradientColors(withoutPictures)?.firstOrNull()
}

/** The colours of the first gradient in [value], in order. */
private fun gradientColors(value: String): List<Int>? {
    val start = value.lowercase().indexOf("gradient(")
    if (start < 0) return null
    val open = start + "gradient".length
    var depth = 0
    var end = -1
    for (i in open until value.length) {
        when (value[i]) {
            '(' -> depth++
            ')' -> if (--depth == 0) { end = i; break }
        }
    }
    if (end < 0) return null
    return value.substring(open + 1, end).split(TOP_LEVEL_COMMA)
        .mapNotNull { stop -> COLOR_TOKEN.findAll(stop).firstNotNullOfOrNull { parseColorAlpha(it.value) } }
        .take(MAX_GRADIENT_COLORS)
}

private const val MAX_GRADIENT_COLORS = 12
private val COLOR_TOKEN = Regex("""#[0-9a-fA-F]{3,8}\b|(?:rgba?|hsla?)\([^)]*\)|\b[a-zA-Z]+\b""")

private fun textColor(decls: Map<String, String>): Int? = decls["color"]?.let(::parseColorAlpha)?.takeIf { it ushr 24 != 0 }

private fun boldness(value: String): Boolean? = when (val v = value.trim().lowercase()) {
    "bold", "bolder" -> true
    "normal", "lighter" -> false
    else -> v.toIntOrNull()?.let { it >= 600 }
}

/** CyTube's chat text size, which px sizes are measured against. */
private const val CHAT_TEXT_PX = 14f

/** A font-size against the text around it; within 0.5 and 2.5 times. */
private fun fontScale(value: String): Float? {
    val v = value.trim().lowercase()
    val scale = when (v) {
        "xx-small" -> 0.6f
        "x-small" -> 0.75f
        "small" -> 0.89f
        "medium" -> 1f
        "large" -> 1.2f
        "x-large" -> 1.5f
        "xx-large" -> 2f
        "xxx-large" -> 3f
        "smaller" -> 0.83f
        "larger" -> 1.2f
        else -> {
            val n = cssValue(v) ?: return null
            when (n.unit) {
                "em", "rem" -> n.number
                "%" -> n.number / 100f
                "px" -> n.number / CHAT_TEXT_PX
                "pt" -> n.number * 4f / 3f / CHAT_TEXT_PX
                else -> return null
            }
        }
    }
    return scale.takeIf { it.isFinite() && it > 0f }?.coerceIn(0.5f, 2.5f)
}

/** The first shadow of a text-shadow: lengths in CSS px, and its colour
 *  (white, the chat's text, when it gives none). */
private fun textShadow(value: String): TextShadow? {
    val first = value.split(TOP_LEVEL_COMMA).first().trim()
    if (first.equals("none", ignoreCase = true)) return null
    var color: Int? = null
    val plain = CSS_FUNCTION.replace(first) { m -> color = color ?: parseColorAlpha(m.value); " " }
    val lengths = ArrayList<Float>()
    for (word in plain.split(WHITESPACE)) {
        if (word.isBlank()) continue
        val n = cssValue(word.lowercase())
        if (n != null && (n.unit == "px" || n.unit == "" || n.unit == "em")) {
            lengths.add(if (n.unit == "em") n.number * CHAT_TEXT_PX else n.number)
        } else {
            color = color ?: parseColorAlpha(word)
        }
    }
    if (lengths.size < 2) return null
    return TextShadow(
        color ?: 0xFFFFFFFF.toInt(),
        lengths[0].coerceIn(-MAX_SHADOW_PX, MAX_SHADOW_PX),
        lengths[1].coerceIn(-MAX_SHADOW_PX, MAX_SHADOW_PX),
        (lengths.getOrNull(2) ?: 0f).coerceIn(0f, MAX_SHADOW_PX)
    )
}

private const val MAX_SHADOW_PX = 20f

/** Selectors for the channel notice: #motdrow > … > #motdwrap > #motd. */
private val MOTD_SELECTORS = setOf(
    "#motd", "div#motd", "#motdwrap", "div#motdwrap", "#motdwrap #motd", "#motdrow"
)

/**
 * The picture a rule draws as a full-page background layer, or null: an
 * element fixed in place, covering the whole window, behind everything else
 * (a negative or zero z-index, or one that lets touches through), with a
 * background picture. Channels draw their backgrounds this way to fade or
 * animate them over the page's own; v4c's #cv4_bg is one.
 */
private fun backgroundLayer(decls: Map<String, String>, base: String?): String? {
    if (decls["position"]?.lowercase() != "fixed") return null
    if (decls["display"]?.lowercase() == "none") return null
    val behind = (decls["z-index"]?.trim()?.toIntOrNull()?.let { it <= 0 } ?: false) ||
        decls["pointer-events"]?.lowercase() == "none"
    if (!behind || !coversWindow(decls)) return null
    return backgroundUrl(decls, null, base)
}

private fun coversWindow(decls: Map<String, String>): Boolean {
    fun full(prop: String) = decls[prop]?.trim()?.lowercase() in FULL_SIZE
    fun zero(prop: String) = decls[prop]?.trim()?.lowercase().let { it == "0" || it == "0px" }
    val sized = (full("width") || full("min-width")) && (full("height") || full("min-height"))
    val pinned = zero("inset") || (zero("top") && zero("right") && zero("bottom") && zero("left"))
    return sized || pinned
}

private val FULL_SIZE = setOf("100%", "100vw", "100vh")
private val PIXELATED = setOf("pixelated", "crisp-edges", "-moz-crisp-edges", "optimizespeed")
/** A layer fainter than this would hardly show; it's drawn at least this. */
private const val MIN_BACKGROUND_OPACITY = 0.05f

/** At most this many @imported stylesheets are fetched. */
private const val MAX_IMPORTS = 4
private val IMPORT = Regex("""^@import\s+(?:url\(\s*)?['"]?([^'")\s;]+)""", RegexOption.IGNORE_CASE)
/** Font and icon sets: imported by many channels, never with a background. */
private val NOT_BACKGROUNDS = listOf("fonts.googleapis.com", "fonts.bunny.net", "fontawesome", "typekit.net", "cdnjs.cloudflare.com/ajax/libs/font")

/** The stylesheet an @import statement names, when it's one to look in. */
private fun importUrl(statement: String, base: String?): String? {
    val url = IMPORT.find(statement.trim())?.groupValues?.get(1)?.let { webAddress(it, base) } ?: return null
    return url.takeIf(::worthReading)
}

/** Whether a stylesheet at [url] may hold a background: not a font or icon set. */
internal fun worthReading(url: String): Boolean = NOT_BACKGROUNDS.none { url.contains(it, ignoreCase = true) }

/** body.halloween, body:not(.chatOnly), html.dark body: a body (or html)
 *  with a class or the like. */
private val QUALIFIED_PAGE = Regex("""^(?:html[^\s>]*[\s>])?body[^\s>+~]*$|^html[.:#\[][^\s>+~]*$""")

// Possessive (*+): on CSS with no closing bracket it gives up at once instead of
// trying every way to split the fallback (time growing with its length squared).
private val CSS_VAR = Regex("""var\(\s*+(--[\w-]++)\s*+(?:,\s*+([^()]*+(?:\([^()]*+\))?[^()]*+))?\)""")

/** [decls] with var(--name) filled in from [vars] (or the fallback given
 *  in it), a few levels deep. A value that would grow past
 *  [MAX_EXPANDED_CHARS] is left as written (its var()s unfilled, so it reads
 *  as nothing): variables that each name another several times grow a value
 *  exponentially, level by level, and a few hundred characters of CSS ran
 *  the app out of memory. */
private fun withVars(decls: Map<String, String>, vars: Map<String, String>): Map<String, String> {
    if (decls.values.none { it.contains("var(") }) return decls
    return decls.mapValues { (_, value) -> expandVars(value, vars) ?: value }
}

/** [value] with its var()s filled in, as [withVars] says; null if that
 *  would make it longer than [MAX_EXPANDED_CHARS]. Built a match at a time,
 *  so it stops as soon as it's too long rather than once the whole oversized
 *  value has been made. */
private fun expandVars(value: String, vars: Map<String, String>): String? {
    var v = value
    repeat(4) {
        if (!v.contains("var(")) return v
        val out = StringBuilder()
        var last = 0
        for (m in CSS_VAR.findAll(v)) {
            out.append(v, last, m.range.first)
            out.append(vars[m.groupValues[1].lowercase()] ?: m.groupValues[2])
            if (out.length > MAX_EXPANDED_CHARS) return null
            last = m.range.last + 1
        }
        out.append(v, last, v.length)
        if (out.length > MAX_EXPANDED_CHARS) return null
        v = out.toString()
    }
    return v
}

/** The layer of a (possibly layered) background value that holds its
 *  picture: the last one with a url(), the bottom layer, which is the
 *  picture itself, the ones above being overlays (scanlines, a tint). */
private fun pictureLayer(value: String): String? = value.split(TOP_LEVEL_COMMA).lastOrNull { CSS_URL.containsMatchIn(it) }

/**
 * Which part of the picture a rule keeps in view: its background-position,
 * or the position in its background shorthand, as (x, y) from -1 (left,
 * top) to 1 (right, bottom), null for an axis it doesn't give. Null when it
 * gives none.
 */
internal fun backgroundPosition(decls: Map<String, String>): Pair<Float?, Float?>? {
    var position: Pair<Float?, Float?>? = null
    for ((prop, value) in decls) {
        if (prop == "background-position" || prop == "background") positionOf(value)?.let { position = it }
    }
    return position
}

/** "right center", "50% 0%", "top", "url(…) right top / cover no-repeat"… */
private fun positionOf(value: String): Pair<Float?, Float?>? {
    // The picture's layer's, without its picture or colours, and not its
    // size (after the slash).
    val words = (pictureLayer(value) ?: value.split(TOP_LEVEL_COMMA).last())
        .replace(CSS_FUNCTION, " ")
        .substringBefore('/')
        .lowercase()
        .split(WHITESPACE)
    var x: Float? = null
    var y: Float? = null
    val inOrder = ArrayList<Float>()
    for (w in words) {
        when {
            w == "left" -> x = -1f
            w == "right" -> x = 1f
            w == "top" -> y = -1f
            w == "bottom" -> y = 1f
            w == "center" -> inOrder.add(0f)
            w.endsWith("%") -> w.dropLast(1).toFloatOrNull()?.let { inOrder.add((it / 50f - 1f).coerceIn(-1f, 1f)) }
            // A length: an offset from the left or top edge.
            NUMBER.matches(w) -> inOrder.add(-1f)
        }
    }
    if (x == null && y == null && inOrder.isEmpty()) return null
    for (v in inOrder) {
        if (x == null) x = v else if (y == null) y = v
    }
    return x to y
}

/**
 * Whether a rule's background repeats (tiles), or null when it doesn't say:
 * not with no-repeat, nor with a size that fills the box (cover, contain,
 * a percentage); the background shorthand on its own puts it back to
 * repeating, CSS's default.
 */
internal fun backgroundRepeats(decls: Map<String, String>): Boolean? {
    var repeats: Boolean? = null
    for ((prop, value) in decls) {
        val v = value.lowercase()
        when (prop) {
            "background-repeat" -> repeats = !v.split(TOP_LEVEL_COMMA).last().trim().startsWith("no-repeat")
            "background-size" -> if (fillsBox(v.split(TOP_LEVEL_COMMA).last())) repeats = false
            "background" -> {
                val first = (pictureLayer(v) ?: v.split(TOP_LEVEL_COMMA).last()).replace(CSS_FUNCTION, " ")
                repeats = when {
                    "no-repeat" in first.split(WHITESPACE) -> false
                    first.contains('/') && fillsBox(first.substringAfter('/')) -> false
                    else -> true
                }
            }
        }
    }
    return repeats
}

private fun fillsBox(size: String) = size.contains("cover") || size.contains("contain") || size.contains('%')

private val CSS_FUNCTION = Regex("[a-zA-Z-]+\\([^)]*\\)")

/**
 * A url(…), its address in quotes or not (see [urlIn]). It never goes back
 * over what it has read (the *+), so any stylesheet, however odd, is read in
 * one go. It used to look for the closing quote and bracket from every place
 * they could be: 900 spaces after one "url(" took most of a second on a fast
 * computer, and a channel's CSS made of those on purpose kept it busy for 20.
 */
private val CSS_URL = Regex(
    """url\(\s*+(?:"([^"\n\r]*+)"|'([^'\n\r]*+)'|([^()\n\r]*+))\s*+\)""",
    RegexOption.IGNORE_CASE
)

/** The address in one of [CSS_URL]'s matches. */
private fun urlIn(m: MatchResult): String = m.groupValues.let { it[1] + it[2] + it[3] }.trim()
private const val MAX_URL_CHARS = 2_000

/**
 * What a rule's background declarations leave [current] as: the picture
 * its last background or background-image names, or null where that one
 * names none (a plain colour or a gradient, which the background shorthand
 * replaces the picture with). [current] when the rule has neither.
 */
internal fun backgroundUrl(decls: Map<String, String>, current: String?, base: String? = null): String? {
    var url = current
    for ((prop, value) in decls) {
        if (prop == "background" || prop == "background-image") {
            url = pictureLayer(value)?.let { CSS_URL.find(it) }?.let { webAddress(urlIn(it), base) }
        }
    }
    return url
}

/**
 * [raw] as an address the app can load, or null. Only web addresses: http
 * is asked for over https, as browsers do for pictures on an https page (and
 * cleartext is off, see network_security_config), and a protocol-relative
 * one gets https. A relative one (img/bg.png, /bg.png) is taken from [base],
 * where it has one; data: and the like are left out.
 */
internal fun webAddress(raw: String, base: String? = null): String? {
    val s = raw.trim()
    if (s.isEmpty() || s.length > MAX_URL_CHARS || s.any { it.isWhitespace() || it == '"' || it == '\'' }) return null
    return when {
        s.startsWith("https://", ignoreCase = true) -> s
        s.startsWith("http://", ignoreCase = true) -> "https://" + s.substring("http://".length)
        s.startsWith("//") -> "https:$s"
        base == null || URL_SCHEME.containsMatchIn(s) -> null
        else -> runCatching { java.net.URI(base).resolve(s).toString() }.getOrNull()?.let { webAddress(it) }
    }
}

/** data:, javascript: and the like: an address with a scheme of its own. */
private val URL_SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

// Built once here rather than on every use: some run for every selector in
// the stylesheet, and a channel's can have thousands.
private val COMBINATOR_SPACE = Regex("\\s*([+>~])\\s*")
private val WHITESPACE = Regex("\\s+")
/** A comma not inside brackets: between animations, not in cubic-bezier(). */
private val TOP_LEVEL_COMMA = Regex(",(?![^()]*\\))")
private val COLOR_ARG_SEPARATOR = Regex("[,\\s/]+")

private fun normalizeSelector(s: String): String = s.trim()
    .replace('\'', '"')
    .replace(COMBINATOR_SPACE, "$1")
    .replace(WHITESPACE, " ")

internal fun declarations(body: String): Map<String, String> = declarationsAndImportance(body).first

/** [declarations], and which of them are !important ("! important" too).
 *  As on the page, a later plain one doesn't undo an !important one. */
internal fun declarationsAndImportance(body: String): Pair<Map<String, String>, Set<String>> {
    val out = LinkedHashMap<String, String>()
    var important: HashSet<String>? = null
    for (decl in declarationList(body)) {
        val colon = decl.indexOf(':')
        if (colon <= 0) continue
        val prop = decl.substring(0, colon).trim().lowercase()
        if (decl.length - colon > MAX_VALUE_CHARS) continue
        var value = decl.substring(colon + 1)
        val isImportant = value.indexOf('!') >= 0 && IMPORTANT.containsMatchIn(value)
        if (isImportant) value = value.replace(IMPORTANT, "")
        value = value.trim()
        if (prop.isEmpty() || value.isEmpty()) continue
        if (isImportant) {
            if (important == null) important = HashSet()
            important.add(prop)
        } else if (important != null && prop in important) continue
        out[prop] = value
    }
    return out to (important ?: emptySet())
}

private val IMPORTANT = Regex("!\\s*important", RegexOption.IGNORE_CASE)

/** [body]'s declarations: split at its semicolons, but not those in quotes
 *  or brackets (url(data:image/png;base64,…), content: ";)"). A string ends
 *  at the end of its line, as CSS ends an unclosed one. */
private fun declarationList(body: String): List<String> {
    if (body.indexOf('(') < 0 && body.indexOf('"') < 0 && body.indexOf('\'') < 0) return body.split(';')
    val out = ArrayList<String>()
    var depth = 0
    var quote = 0.toChar()
    var start = 0
    var j = 0
    while (j < body.length) {
        val c = body[j]
        when {
            quote != 0.toChar() -> when (c) {
                '\\' -> j++
                quote, '\n' -> quote = 0.toChar()
            }
            c == '"' || c == '\'' -> quote = c
            c == '(' -> depth++
            c == ')' -> if (depth > 0) depth--
            c == ';' && depth == 0 -> { out.add(body.substring(start, j)); start = j + 1 }
        }
        j++
    }
    out.add(body.substring(start))
    return out
}

/** scale(1.5, 0.8) rotate(90deg) and the like, read left to right. */
internal fun functions(value: String): List<CssFn> {
    if (value.trim() == "none") return emptyList()
    val out = ArrayList<CssFn>()
    var i = 0
    while (i < value.length && out.size < MAX_FUNCTIONS) {
        if (!value[i].isLetter()) { i++; continue }
        val start = i
        while (i < value.length && (value[i].isLetterOrDigit() || value[i] == '-')) i++
        if (i >= value.length || value[i] != '(') continue
        val close = value.indexOf(')', i)
        if (close < 0) break
        out.add(
            CssFn(
                value.substring(start, i).lowercase(),
                value.substring(i + 1, close).split(',', ' ', '\t', '\n').mapNotNull(::cssValue)
            )
        )
        i = close + 1
    }
    return out
}

private fun cssValue(token: String): CssValue? {
    if (token.length > MAX_TOKEN_CHARS) return null
    val m = NUMBER.matchEntire(token.trim().lowercase()) ?: return null
    return CssValue(m.groupValues[1].toFloatOrNull() ?: return null, m.groupValues[2])
}

private fun amount(token: String): Float? = cssValue(token)?.amount()

/** An offset (left, top) as written: -25%, 10px, 0; null for auto, a
 *  calc() or anything else. */
private fun offsetValue(value: String?): CssValue? {
    val token = value?.trim()?.lowercase()?.split(WHITESPACE)?.firstOrNull() ?: return null
    return cssValue(token)?.takeIf { it.number.isFinite() && it.unit in OFFSET_UNITS }
}

private val OFFSET_UNITS = setOf("", "px", "%", "em", "rem")

/** Whether [transform] leaves what it's on as it was: rotate(360deg),
 *  scale(1), translate(0) and the like. */
private fun isStill(transform: List<CssFn>): Boolean {
    if (transform.isEmpty()) return true
    val f = EmoteStyle(transform = transform).frameAt(0L, 100f, 100f, 1f)
    fun turnless(deg: Float) = abs(deg % 360f).let { it < 0.01f || it > 359.99f }
    return abs(f.translationX) < 0.01f && abs(f.translationY) < 0.01f &&
        abs(f.scaleX - 1f) < 0.001f && abs(f.scaleY - 1f) < 0.001f &&
        turnless(f.rotationZ) && turnless(f.rotationX) && turnless(f.rotationY)
}

private fun px(token: String): Float? = cssValue(token.trim().split(WHITESPACE).first())?.number

private fun time(token: String): Long? {
    val t = token.trim().lowercase()
    return when {
        t.endsWith("ms") -> t.removeSuffix("ms").toFloatOrNull()?.toLong()
        t.endsWith("s") -> t.removeSuffix("s").toFloatOrNull()?.times(1000f)?.toLong()
        else -> null
    }
}

private fun timing(token: String): CssTiming? = when (val t = token.trim().lowercase()) {
    "linear" -> CssTiming.Linear
    "ease" -> CssTiming.Bezier(0.25f, 0.1f, 0.25f, 1f)
    "ease-in" -> CssTiming.Bezier(0.42f, 0f, 1f, 1f)
    "ease-out" -> CssTiming.Bezier(0f, 0f, 0.58f, 1f)
    "ease-in-out" -> CssTiming.Bezier(0.42f, 0f, 0.58f, 1f)
    "step-start" -> CssTiming.Steps(1, jumpStart = true)
    "step-end" -> CssTiming.Steps(1, jumpStart = false)
    else -> when {
        t.startsWith("cubic-bezier(") -> {
            val n = t.substringAfter('(').substringBefore(')').split(',').mapNotNull { it.trim().toFloatOrNull() }
            if (n.size == 4) CssTiming.Bezier(n[0], n[1], n[2], n[3]) else null
        }
        t.startsWith("steps(") -> {
            val parts = t.substringAfter('(').substringBefore(')').split(',').map { it.trim() }
            parts.firstOrNull()?.toIntOrNull()?.let { n ->
                CssTiming.Steps(n, jumpStart = parts.getOrNull(1) in setOf("start", "jump-start"))
            }
        }
        else -> null
    }
}

private fun origin(value: String): Pair<Float, Float> {
    val parts = value.trim().lowercase().split(WHITESPACE)
    fun one(p: String?, horizontal: Boolean): Float = when (p) {
        null, "center" -> 0.5f
        "left" -> if (horizontal) 0f else 0.5f
        "right" -> if (horizontal) 1f else 0.5f
        "top" -> if (horizontal) 0.5f else 0f
        "bottom" -> if (horizontal) 0.5f else 1f
        else -> cssValue(p)?.let { if (it.unit == "%") it.number / 100f else null } ?: 0.5f
    }
    // "top left" style keyword order is accepted either way round.
    val swap = parts.firstOrNull() in setOf("top", "bottom")
    val x = one(if (swap) parts.getOrNull(1) else parts.getOrNull(0), true)
    val y = one(if (swap) parts.getOrNull(0) else parts.getOrNull(1), false)
    return x to y
}

/** CSS's colour names. */
private val NAMED_COLORS = mapOf(
    "aliceblue" to 0xF0F8FF, "antiquewhite" to 0xFAEBD7, "aqua" to 0x00FFFF,
    "aquamarine" to 0x7FFFD4, "azure" to 0xF0FFFF, "beige" to 0xF5F5DC, "bisque" to 0xFFE4C4,
    "black" to 0x000000, "blanchedalmond" to 0xFFEBCD, "blue" to 0x0000FF,
    "blueviolet" to 0x8A2BE2, "brown" to 0xA52A2A, "burlywood" to 0xDEB887,
    "cadetblue" to 0x5F9EA0, "chartreuse" to 0x7FFF00, "chocolate" to 0xD2691E,
    "coral" to 0xFF7F50, "cornflowerblue" to 0x6495ED, "cornsilk" to 0xFFF8DC,
    "crimson" to 0xDC143C, "cyan" to 0x00FFFF, "darkblue" to 0x00008B, "darkcyan" to 0x008B8B,
    "darkgoldenrod" to 0xB8860B, "darkgray" to 0xA9A9A9, "darkgreen" to 0x006400,
    "darkgrey" to 0xA9A9A9, "darkkhaki" to 0xBDB76B, "darkmagenta" to 0x8B008B,
    "darkolivegreen" to 0x556B2F, "darkorange" to 0xFF8C00, "darkorchid" to 0x9932CC,
    "darkred" to 0x8B0000, "darksalmon" to 0xE9967A, "darkseagreen" to 0x8FBC8F,
    "darkslateblue" to 0x483D8B, "darkslategray" to 0x2F4F4F, "darkslategrey" to 0x2F4F4F,
    "darkturquoise" to 0x00CED1, "darkviolet" to 0x9400D3, "deeppink" to 0xFF1493,
    "deepskyblue" to 0x00BFFF, "dimgray" to 0x696969, "dimgrey" to 0x696969,
    "dodgerblue" to 0x1E90FF, "firebrick" to 0xB22222, "floralwhite" to 0xFFFAF0,
    "forestgreen" to 0x228B22, "fuchsia" to 0xFF00FF, "gainsboro" to 0xDCDCDC,
    "ghostwhite" to 0xF8F8FF, "gold" to 0xFFD700, "goldenrod" to 0xDAA520, "gray" to 0x808080,
    "green" to 0x008000, "greenyellow" to 0xADFF2F, "grey" to 0x808080, "honeydew" to 0xF0FFF0,
    "hotpink" to 0xFF69B4, "indianred" to 0xCD5C5C, "indigo" to 0x4B0082, "ivory" to 0xFFFFF0,
    "khaki" to 0xF0E68C, "lavender" to 0xE6E6FA, "lavenderblush" to 0xFFF0F5,
    "lawngreen" to 0x7CFC00, "lemonchiffon" to 0xFFFACD, "lightblue" to 0xADD8E6,
    "lightcoral" to 0xF08080, "lightcyan" to 0xE0FFFF, "lightgoldenrodyellow" to 0xFAFAD2,
    "lightgray" to 0xD3D3D3, "lightgreen" to 0x90EE90, "lightgrey" to 0xD3D3D3,
    "lightpink" to 0xFFB6C1, "lightsalmon" to 0xFFA07A, "lightseagreen" to 0x20B2AA,
    "lightskyblue" to 0x87CEFA, "lightslategray" to 0x778899, "lightslategrey" to 0x778899,
    "lightsteelblue" to 0xB0C4DE, "lightyellow" to 0xFFFFE0, "lime" to 0x00FF00,
    "limegreen" to 0x32CD32, "linen" to 0xFAF0E6, "magenta" to 0xFF00FF, "maroon" to 0x800000,
    "mediumaquamarine" to 0x66CDAA, "mediumblue" to 0x0000CD, "mediumorchid" to 0xBA55D3,
    "mediumpurple" to 0x9370DB, "mediumseagreen" to 0x3CB371, "mediumslateblue" to 0x7B68EE,
    "mediumspringgreen" to 0x00FA9A, "mediumturquoise" to 0x48D1CC, "mediumvioletred" to 0xC71585,
    "midnightblue" to 0x191970, "mintcream" to 0xF5FFFA, "mistyrose" to 0xFFE4E1,
    "moccasin" to 0xFFE4B5, "navajowhite" to 0xFFDEAD, "navy" to 0x000080, "oldlace" to 0xFDF5E6,
    "olive" to 0x808000, "olivedrab" to 0x6B8E23, "orange" to 0xFFA500, "orangered" to 0xFF4500,
    "orchid" to 0xDA70D6, "palegoldenrod" to 0xEEE8AA, "palegreen" to 0x98FB98,
    "paleturquoise" to 0xAFEEEE, "palevioletred" to 0xDB7093, "papayawhip" to 0xFFEFD5,
    "peachpuff" to 0xFFDAB9, "peru" to 0xCD853F, "pink" to 0xFFC0CB, "plum" to 0xDDA0DD,
    "powderblue" to 0xB0E0E6, "purple" to 0x800080, "rebeccapurple" to 0x663399, "red" to 0xFF0000,
    "rosybrown" to 0xBC8F8F, "royalblue" to 0x4169E1, "saddlebrown" to 0x8B4513,
    "salmon" to 0xFA8072, "sandybrown" to 0xF4A460, "seagreen" to 0x2E8B57, "seashell" to 0xFFF5EE,
    "sienna" to 0xA0522D, "silver" to 0xC0C0C0, "skyblue" to 0x87CEEB, "slateblue" to 0x6A5ACD,
    "slategray" to 0x708090, "slategrey" to 0x708090, "snow" to 0xFFFAFA,
    "springgreen" to 0x00FF7F, "steelblue" to 0x4682B4, "tan" to 0xD2B48C, "teal" to 0x008080,
    "thistle" to 0xD8BFD8, "tomato" to 0xFF6347, "turquoise" to 0x40E0D0, "violet" to 0xEE82EE,
    "wheat" to 0xF5DEB3, "white" to 0xFFFFFF, "whitesmoke" to 0xF5F5F5, "yellow" to 0xFFFF00,
    "yellowgreen" to 0x9ACD32
)

/** As [parseColor], with the colour's alpha kept (transparent is 0). */
internal fun parseColorAlpha(value: String): Int? {
    val v = value.trim().lowercase()
    if (v == "transparent") return 0
    val rgb = parseColor(v) ?: return null
    val alpha: Float = when {
        v.startsWith("#") -> {
            // Every digit is hex by now (parseColor checks): never throws.
            val hex = v.drop(1)
            when (hex.length) {
                4 -> "${hex[3]}${hex[3]}".toIntOrNull(16)?.div(255f) ?: return null
                8 -> hex.substring(6, 8).toIntOrNull(16)?.div(255f) ?: return null
                else -> 1f
            }
        }
        v.startsWith("rgb") || v.startsWith("hsl") -> {
            val parts = v.substringAfter('(').substringBefore(')').split(COLOR_ARG_SEPARATOR).filter { it.isNotBlank() }
            parts.getOrNull(3)?.trim()?.let { a ->
                if (a.endsWith("%")) a.removeSuffix("%").toFloatOrNull()?.div(100f) else a.toFloatOrNull()
            } ?: 1f
        }
        else -> 1f
    }
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
    return (rgb and 0x00FFFFFF) or (a shl 24)
}

/** #rgb, #rgba, #rrggbb, #rrggbbaa, rgb()/rgba() (numbers or
 *  percentages), hsl()/hsla() or a colour name, as opaque ARGB; null for
 *  anything else. */
private fun parseColor(value: String): Int? {
    val v = value.trim().lowercase()
    if (v.startsWith("#")) {
        val hex = v.drop(1)
        // Every digit hex, or it's no colour at all, as in CSS: "#fffz" was
        // read as #fff, and its "z" then thrown on as the alpha, which (from
        // a <font color> in chat) crashed the app.
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
        val rgb = when (hex.length) {
            3, 4 -> hex.take(3).map { "$it$it" }.joinToString("")
            6, 8 -> hex.take(6)
            else -> return null
        }
        return rgb.toLongOrNull(16)?.let { (0xFF000000 or it).toInt() }
    }
    if (v.startsWith("rgb")) {
        val n = v.substringAfter('(').substringBefore(')').split(COLOR_ARG_SEPARATOR)
            .filter { it.isNotBlank() }
            .take(3)
            .mapNotNull { part ->
                val t = part.trim()
                // 100% is full strength, as 255 is.
                if (t.endsWith("%")) t.removeSuffix("%").toFloatOrNull()?.times(2.55f)
                else t.toFloatOrNull()
            }
        if (n.size < 3) return null
        val (r, g, b) = n.map { it.roundToInt().coerceIn(0, 255) }
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    if (v.startsWith("hsl")) {
        val n = v.substringAfter('(').substringBefore(')').split(COLOR_ARG_SEPARATOR)
            .filter { it.isNotBlank() }
            .take(3)
        if (n.size < 3) return null
        // A finite angle only: hsl(1e999, …) reads as infinity, whose
        // remainder is NaN, which can't be rounded (it threw).
        val h = n[0].removeSuffix("deg").toFloatOrNull()?.takeIf { it.isFinite() }
            ?.let { ((it % 360f) + 360f) % 360f } ?: return null
        val sat = n[1].removeSuffix("%").toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f) ?: return null
        val light = n[2].removeSuffix("%").toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f) ?: return null
        val a = sat * minOf(light, 1f - light)
        fun channel(k0: Int): Int {
            val k = (k0 + h / 30f) % 12f
            return ((light - a * maxOf(-1f, minOf(k - 3f, 9f - k, 1f))) * 255f).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(0) shl 16) or (channel(8) shl 8) or channel(4)
    }
    return NAMED_COLORS[v]?.let { (0xFF000000 or it.toLong()).toInt() }
}
