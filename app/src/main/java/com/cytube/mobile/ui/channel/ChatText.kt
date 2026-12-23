package com.cytube.mobile.ui.channel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em

/**
 * A chat message's text: Text as usual, but with what a channel's styles ask
 * for as the page shows it (see [asOnPage]), and over the video ([overVideo])
 * for one with a channel's gradient in it. Android draws a text's shadow with
 * the text's own brush, so there the dark shadow chat's letters have would be
 * a haze of the gradient's colours. Instead, the gradient's shadow is drawn
 * first, by itself, and then the text over it without that one: the same
 * colours in the same places, on the shadow the rest of chat has.
 */
@Composable
internal fun ChatText(
    text: AnnotatedString,
    style: TextStyle,
    inlineContent: Map<String, InlineTextContent>,
    overVideo: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: (TextLayoutResult) -> Unit = {}
) {
    val tallBox = inlineContent.any { (id, box) -> id.startsWith(ChatHtml.MOTION_ID) && box.placeholder.height.value > style.lineHeight.value }
    val shown = remember(text, style, softWrap, tallBox) { StyledText(text, style).asOnPage(wraps = softWrap, tallBox = tallBox) }
    val split = if (overVideo) remember(shown) { splitGradients(shown.text, shown.style) } else null
    if (split == null) {
        Text(
            shown.text, modifier, color, overflow = overflow, softWrap = softWrap, maxLines = maxLines,
            inlineContent = inlineContent, onTextLayout = onTextLayout, style = shown.style
        )
        return
    }
    // Each measured as the one Text would be, so they lie exactly on each other.
    Box(modifier, propagateMinConstraints = true) {
        // Its emotes' places, without the emotes.
        val places = remember(inlineContent) { inlineContent.mapValues { (_, content) -> InlineTextContent(content.placeholder) {} } }
        Text(
            split.shadows, Modifier.clearAndSetSemantics {}, overflow = overflow, softWrap = softWrap, maxLines = maxLines,
            inlineContent = places, style = split.shadowStyle
        )
        Text(
            split.text, color = color, overflow = overflow, softWrap = softWrap, maxLines = maxLines,
            inlineContent = inlineContent, onTextLayout = onTextLayout, style = shown.style
        )
    }
}

/** A [text] and the [style] it's drawn in. */
internal class StyledText(val text: AnnotatedString, val style: TextStyle)

/**
 * A gradient running across a text, left to right, as a channel's CSS cuts a
 * text out of one. [overAll]: over the words in it that have a colour of
 * their own too (see TextLook.gradientOverAll).
 */
internal data class TextGradient(val colors: List<Color>, val overAll: Boolean) : ShaderBrush() {
    override fun createShader(size: Size): Shader = LinearGradientShader(Offset.Zero, Offset(size.width, 0f), colors)
}

/** The same letters, with two things as the page has them that Android draws
 *  otherwise: see [ownColors] and, for a text that can go over several lines
 *  ([wraps]), [withRoom]. The same object when it has neither. [tallBox]: it
 *  has moving text in it, in a box taller than its lines (see inlineMotions). */
internal fun StyledText.asOnPage(wraps: Boolean = true, tallBox: Boolean = false): StyledText =
    ownColors().let { if (wraps) it.withRoom(tallBox) else it }

/** A gradient's brush paints over every colour in its text. So it's taken off
 *  the words with a colour of their own, a link or a red word in it, but for
 *  a gradient that's over those on the page too ([TextGradient.overAll]). */
private fun StyledText.ownColors(): StyledText {
    val whole = (style.brush as? TextGradient)?.takeIf { !it.overAll }
    val spans = text.spanStyles
    if (spans.none { it.item.color.isSpecified }) return this
    if (whole == null && spans.none { (it.item.brush as? TextGradient)?.overAll == false }) return this
    // What's left of a gradient without the coloured words in it. What's in
    // it comes after it in the list, as what's in a tag comes after the tag.
    fun left(start: Int, end: Int, inside: List<AnnotatedString.Range<SpanStyle>>): List<Pair<Int, Int>> {
        val left = ArrayList<Pair<Int, Int>>()
        var from = start
        for (word in inside.filter { it.item.color.isSpecified && it.end > start && it.start < end }.sortedBy { it.start }) {
            if (word.start > from) left.add(from to word.start)
            from = maxOf(from, word.end)
        }
        if (from < end) left.add(from to end)
        return left
    }
    var seen = 0
    val inText = text.flatMapAnnotations { range ->
        val span = range.item as? SpanStyle ?: return@flatMapAnnotations listOf(range)
        seen++
        val brush = (span.brush as? TextGradient)?.takeIf { !it.overAll } ?: return@flatMapAnnotations listOf(range)
        val left = left(range.start, range.end, spans.drop(seen))
        if (left.singleOrNull() == range.start to range.end) return@flatMapAnnotations listOf(range)
        listOf(AnnotatedString.Range(span.copy(brush = null), range.start, range.end)) +
            left.map { (start, end) -> AnnotatedString.Range(SpanStyle(brush = brush), start, end) }
    }
    // One that's the whole text's goes on what's left of the text instead.
    if (whole == null) return StyledText(inText, style)
    val under = buildAnnotatedString {
        for ((start, end) in left(0, text.length, spans)) addStyle(SpanStyle(brush = whole), start, end)
        append(inText)
    }
    return StyledText(under, style.copy(brush = null))
}

/**
 * With room for text that's bigger than the rest, or a [tallBox]. Every line
 * is as tall as the style says, whatever is on it, so words much bigger ran
 * into the lines above and below. Here the lines they're on are as tall as
 * they need; and where all of the text is bigger, its lines are that much
 * taller, as on the page (but not a heading's: those are close together there
 * too).
 */
private fun StyledText.withRoom(tallBox: Boolean): StyledText {
    val bigger = text.spanStyles.filter { it.item.fontSize.isEm && it.item.fontSize.value > 1f }
    if (bigger.isEmpty() && !tallBox) return this
    val all = bigger.filter { it.start == 0 && it.end == text.length && it.item.fontSize !in ChatHtml.HEADING_SIZES.values }
        .fold(1f) { scale, it -> scale * it.item.fontSize.value }
    // Android starts a line as tall as the last one, unless a stretch of text
    // in a style of its own starts there: so each word is one, in no style.
    // Not on a background, which would have a seam between each two.
    val whole = text.getStringAnnotations(INLINE_CONTENT_TAG, 0, text.length) + text.spanStyles.filter { it.item.background.alpha > 0f }
    val words = if (style.background.alpha > 0f) text else buildAnnotatedString {
        append(text)
        for (word in WORD.findAll(text.text)) {
            val end = word.range.last + 1
            if (whole.none { it.start < end && it.end > word.range.first }) addStyle(SAME_SIZE, word.range.first, end)
        }
    }
    val perLine = (style.lineHeightStyle ?: LineHeightStyle.Default).copy(mode = LineHeightStyle.Mode.PerLine)
    return StyledText(words, style.copy(lineHeight = style.lineHeight * all, lineHeightStyle = perLine))
}

/** A word, with the space after it: a line can only start with one. */
private val WORD = Regex("\\S+\\s*")
private val SAME_SIZE = SpanStyle(fontSize = 1.em)

/** A text in two: the [shadows] of the parts of it under a gradient, in
 *  [shadowStyle], with nothing else to be seen; and the [text], with no shadow
 *  on those parts. */
internal class SplitText(val shadows: AnnotatedString, val shadowStyle: TextStyle, val text: AnnotatedString)

/** [text], drawn in [style], split so (see [ChatText]); null when none of it
 *  is under a gradient. */
internal fun splitGradients(text: AnnotatedString, style: TextStyle): SplitText? {
    // A gradient in the style is over all of it.
    val parts = if (style.brush != null) listOf(0 to text.length) else {
        text.spanStyles.filter { it.item.brush != null }.map { it.start to it.end }.sortedBy { it.first }
    }
    if (parts.isEmpty()) return null
    val shadows = buildAnnotatedString {
        // The same letters in the same places, in no colours of their own.
        append(
            text.mapAnnotations { range ->
                val span = range.item as? SpanStyle ?: return@mapAnnotations range
                // Nothing may show a hidden spoiler's letters.
                val shadowOnly = if (span == ChatHtml.HIDDEN_SPOILER) UNSEEN else {
                    span.copy(brush = null, background = Color.Unspecified, shadow = span.shadow?.notSolid())
                }
                AnnotatedString.Range(shadowOnly, range.start, range.end, range.tag)
            }
        )
        var from = 0
        for ((start, end) in parts + (text.length to text.length)) {
            if (start > from) addStyle(UNSEEN, from, start)
            from = maxOf(from, end)
        }
    }
    val bare = buildAnnotatedString {
        append(text)
        for ((start, end) in parts) addStyle(SpanStyle(shadow = UNSEEN_SHADOW), start, end)
    }
    val shadowStyle = style.copy(color = BARELY_THERE, background = Color.Unspecified, shadow = style.shadow?.notSolid())
    return SplitText(shadows, shadowStyle, bare)
}

/** Up to Android 11 a solid shadow is as see-through as its text: gone under
 *  [BARELY_THERE] text. One a hair less than solid is drawn as it is. */
private fun Shadow.notSolid() = if (color.alpha < 1f) this else copy(color = color.copy(alpha = 254f / 255f))

/** A shadow with nothing to see. Not Shadow.None, which on a part of a text
 *  still draws one, thin and black. */
internal val UNSEEN_SHADOW = Shadow(Color.Transparent)

/** Text and shadow with nothing to see. */
private val UNSEEN = SpanStyle(color = Color.Transparent, shadow = UNSEEN_SHADOW)

/** Text that can't be seen, but whose shadow can: a text with no colour at
 *  all isn't drawn, nor its shadow. */
private val BARELY_THERE = Color(0x01FFFFFF)
