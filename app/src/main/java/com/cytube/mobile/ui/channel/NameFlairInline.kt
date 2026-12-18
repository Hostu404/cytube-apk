package com.cytube.mobile.ui.channel

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.cytube.mobile.net.FlairPart
import com.cytube.mobile.net.NameFlair
import kotlin.math.abs

/** How tall a flair picture is beside a name, in sp: about the name's own
 *  height, as the channel's small badges are on its page. */
internal const val FLAIR_HEIGHT_SP = 18f

/** [flair]'s pictures, to draw in the text [appendFlair] wrote them into,
 *  [heightSp] tall. Loaded as emotes are (see SharedEmotes). */
@Composable
internal fun rememberFlairInline(flair: NameFlair?, heightSp: Float = FLAIR_HEIGHT_SP): Map<String, InlineTextContent> {
    if (flair == null || (flair.before.none { it is FlairPart.Picture } && flair.after.none { it is FlairPart.Picture })) {
        return emptyMap()
    }
    val density = LocalDensity.current
    // Bumped when a picture turns out another shape than its space was made
    // for, so the line is laid out again (as inlineEmotes does).
    var version by remember(flair) { mutableIntStateOf(0) }
    return remember(flair, heightSp, density, version) {
        val heightPx = with(density) { heightSp.sp.roundToPx() }.coerceAtLeast(1)
        val out = HashMap<String, InlineTextContent>()
        fun add(parts: List<FlairPart>, side: Char) {
            parts.forEachIndexed { i, part ->
                if (part !is FlairPart.Picture) return@forEachIndexed
                fun ratio() = (part.aspect ?: EmoteAspect[part.url] ?: 1f).coerceIn(0.2f, 6f)
                val r = ratio()
                out[flairId(side, i)] = InlineTextContent(
                    Placeholder((heightSp * r).sp, heightSp.sp, PlaceholderVerticalAlign.TextCenter)
                ) {
                    Image(
                        painter = rememberSharedEmotePainter(part.url, heightPx) { shape, naturalHeightPx ->
                            EmoteAspect.record(part.url, shape, naturalHeightPx)
                            if (abs(ratio() - r) >= ASPECT_CHANGE) version++
                        },
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        add(flair.before, 'b')
        add(flair.after, 'a')
        out
    }
}

/** Writes [parts] (one side of a name's flair, [side] 'b' before or 'a'
 *  after it): text as it is, in its own colour if it has one (kept
 *  readable on [background]), pictures as places for rememberFlairInline's. */
internal fun AnnotatedString.Builder.appendFlair(parts: List<FlairPart>, side: Char, background: Color) {
    parts.forEachIndexed { i, part ->
        when (part) {
            is FlairPart.Text -> {
                if (part.color != null) {
                    withStyle(SpanStyle(color = readableOn(Color(part.color), background))) { append(part.text) }
                } else append(part.text)
            }
            is FlairPart.Picture -> appendInlineContent(flairId(side, i), "\uFFFD")
        }
    }
}

private fun flairId(side: Char, index: Int) = "cp-flair-$side$index"
